package com.esing.jizhang.data

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.esing.jizhang.BuildConfig
import com.esing.jizhang.util.UserIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit

data class SyncConfig(
    val serverUrl: String,
    val token: String,
    val enabled: Boolean,
    val deviceId: String,
    val deviceName: String
)

data class SyncStatus(
    val lastSyncAt: Long = 0L,
    val lastOk: Boolean = false,
    val lastMessage: String = "",
    val syncing: Boolean = false
)

/** 同步配置保存在本机；设备 ID 优先使用用户绑定的手机号，未绑定时沿用旧的随机 ID。 */
class SyncPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): SyncConfig {
        val phone = UserIdentity.get(appContext)
        val storedId = prefs.getString(KEY_DEVICE_ID, null)
        val deviceId = phone ?: storedId ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
        if (phone != null && phone != storedId) {
            prefs.edit().putString(KEY_DEVICE_ID, phone).apply()
        }
        return SyncConfig(
            serverUrl = prefs.getString(KEY_SERVER, DEFAULT_SERVER).orEmpty(),
            token = prefs.getString(KEY_TOKEN, DEFAULT_TOKEN).orEmpty(),
            enabled = prefs.getBoolean(
                KEY_ENABLED,
                DEFAULT_SERVER.isNotBlank() && DEFAULT_TOKEN.isNotBlank()
            ),
            deviceId = deviceId,
            deviceName = prefs.getString(KEY_DEVICE_NAME, null)
                ?: "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        )
    }

    fun save(config: SyncConfig) {
        prefs.edit()
            .putString(KEY_SERVER, config.serverUrl.trim())
            .putString(KEY_TOKEN, config.token.trim())
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_DEVICE_ID, config.deviceId)
            .putString(KEY_DEVICE_NAME, config.deviceName.trim())
            .apply()
    }

    fun status(): SyncStatus = SyncStatus(
        lastSyncAt = prefs.getLong(KEY_LAST_AT, 0L),
        lastOk = prefs.getBoolean(KEY_LAST_OK, false),
        lastMessage = prefs.getString(KEY_LAST_MESSAGE, "").orEmpty()
    )

    fun saveStatus(status: SyncStatus) {
        prefs.edit()
            .putLong(KEY_LAST_AT, status.lastSyncAt)
            .putBoolean(KEY_LAST_OK, status.lastOk)
            .putString(KEY_LAST_MESSAGE, status.lastMessage)
            .apply()
    }

    companion object {
        private const val PREFS = "sync_prefs"
        private const val KEY_SERVER = "server"
        private const val KEY_TOKEN = "token"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_LAST_AT = "last_at"
        private const val KEY_LAST_OK = "last_ok"
        private const val KEY_LAST_MESSAGE = "last_message"

        const val DEFAULT_SERVER = BuildConfig.SYNC_SERVER
        const val DEFAULT_TOKEN = BuildConfig.SYNC_TOKEN
    }
}

/** updated 表示本机账本内容发生了变化，调用方据此决定是否刷新界面。 */
data class SyncResult(val ok: Boolean, val message: String, val updated: Boolean = false)

private data class RemoteBackup(
    val state: LedgerState,
    val revision: Long
)

/**
 * 同一个手机号在多台设备间同步完整快照。
 * 账单按条目合并（同一 ID 取较新的一条，删除用墓碑），分类、定时规则、主题取较新的一端。
 */
object SyncClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    /** 首次自动同步前探测服务器是否可达，不可达就不启动前台心跳。 */
    suspend fun isReachable(context: Context): Boolean = withContext(Dispatchers.IO) {
        val config = SyncPreferences(context).load()
        if (config.serverUrl.isBlank() || config.deviceId.isBlank()) return@withContext false
        runCatching {
            val request = Request.Builder()
                .url(config.serverUrl.trimEnd('/') + "/health")
                .get()
                .build()
            probeHttp.newCall(request).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    /**
     * force=false 用于前台心跳：内容与服务器一致时只拉不推，
     * 避免高频同步不断生成新快照，把服务器保留的历史轮转掉。
     */
    suspend fun sync(context: Context, force: Boolean = false): SyncResult = withContext(Dispatchers.IO) {
        val prefs = SyncPreferences(context)
        val config = prefs.load()
        if (config.serverUrl.isBlank()) return@withContext SyncResult(false, "请先填写服务器地址")
        if (UserIdentity.get(context) == null || config.deviceId.isBlank()) {
            return@withContext SyncResult(false, "请先绑定手机号码")
        }

        runCatching {
            val storage = LedgerStorage(context)
            // 原子补记定时账目，避免与 UI 线程的写入互相覆盖
            storage.update { RecurringEngine.materialize(it, LocalDate.now()).state }
            val local = storage.load()
            val remote = fetchLatest(storage, config)
                ?: return@runCatching push(storage, config, local, "已同步")

            // 新设备 / 空账本直接采用服务器备份，省去逐条合并
            val empty = local.records.isEmpty() && local.rules.isEmpty() &&
                local.deletedRecords.isEmpty() && local.updatedAt == 0L &&
                local.categories.none { it.custom }
            if (empty) {
                storage.save(remote.state)
                return@runCatching SyncResult(
                    true,
                    "已从服务器恢复 ${remote.state.records.size} 笔账单、" +
                        "${remote.state.familyRecords.size} 笔家庭账目",
                    updated = true
                )
            }

            // 合并期间用户可能又记了一笔，以磁盘上的最新状态为准
            val latest = storage.load()
            val remoteWins = remote.revision > LedgerRevision.of(latest)
            val (records, deleted) = RecordsMerge.merge(
                localRecords = latest.records,
                localDeleted = latest.deletedRecords,
                remoteRecords = remote.state.records,
                remoteDeleted = remote.state.deletedRecords
            )
            val merged = latest.copy(
                records = records,
                deletedRecords = deleted,
                rules = if (remoteWins) remote.state.rules else latest.rules,
                categories = if (remoteWins) remote.state.categories else latest.categories,
                theme = if (remoteWins) remote.state.theme else latest.theme,
                updatedAt = maxOf(latest.updatedAt, remote.state.updatedAt)
            )
            if (merged != latest) storage.save(merged)
            // 前台心跳在内容一致时不再上传，避免每分钟 20 份新快照
            if (!force && sameContent(merged, remote.state)) {
                return@runCatching SyncResult(true, "已同步", updated = merged != latest)
            }
            push(storage, config, merged, "已同步", updated = merged != latest)
        }.getOrElse { error ->
            SyncResult(false, "同步失败：${error.message ?: "网络异常"}")
        }
    }

    /** 比较两份账本的内容是否一致；顺序不同不算差异。 */
    private fun sameContent(a: LedgerState, b: LedgerState): Boolean =
        a.records.associateBy { it.id } == b.records.associateBy { it.id } &&
            a.deletedRecords == b.deletedRecords &&
            a.rules.associateBy { it.id } == b.rules.associateBy { it.id } &&
            a.categories.associateBy { it.id } == b.categories.associateBy { it.id } &&
            a.theme == b.theme

    /** 取服务器上该手机号的最新备份；没有备份或读取失败都返回 null。 */
    private fun fetchLatest(storage: LedgerStorage, config: SyncConfig): RemoteBackup? {
        val url = config.serverUrl.trimEnd('/') + "/api/backup/latest"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.token}")
            .header("X-Device-Id", config.deviceId)
            .get()
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = runCatching {
                JSONObject(response.body?.string().orEmpty())
            }.getOrNull() ?: return@use null
            val ledger = body.optJSONObject("ledger") ?: return@use null
            val state = storage.importJson(ledger.toString()) ?: return@use null
            if (state.records.isEmpty() && state.familyRecords.isEmpty() && state.rules.isEmpty()) {
                return@use null
            }
            RemoteBackup(
                state = state,
                // 老备份里没有这个字段，回退到账本条目里的最新时间
                revision = maxOf(body.optLong("ledgerUpdatedAt", 0L), LedgerRevision.of(state))
            )
        }
    }

    /** 上传本机快照，并顺带合并家庭账本。 */
    private fun push(
        storage: LedgerStorage,
        config: SyncConfig,
        state: LedgerState,
        summary: String,
        updated: Boolean = false
    ): SyncResult {
        val ledger = JSONObject(storage.exportJson(state))
        val payload = JSONObject().apply {
            put("deviceId", config.deviceId)
            put("deviceName", config.deviceName)
            put("exportedAt", ZonedDateTime.now().toString())
            put("ledgerUpdatedAt", LedgerRevision.of(state))
            put("ledger", ledger)
        }
        val url = config.serverUrl.trimEnd('/') + "/api/sync"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.token}")
            .header("X-Device-Id", config.deviceId)
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return SyncResult(false, "同步失败：HTTP ${response.code}")
            }
        }

        val familyMessage = runCatching {
            val familyUrl = config.serverUrl.trimEnd('/') + "/api/family"
            val familyRequest = Request.Builder()
                .url(familyUrl)
                .header("Authorization", "Bearer ${config.token}")
                .header("X-Device-Id", config.deviceId)
                .post(
                    FamilySyncCodec.encode(state.familyRecords, state.familyDeleted)
                        .toString()
                        .toRequestBody(jsonType)
                )
                .build()
            http.newCall(familyRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val remote = FamilySyncCodec.decode(JSONObject(body))
                // 只回写家庭账本字段，不覆盖同步期间用户刚改的账单
                var mergedCount = remote.records.size
                storage.update { latest ->
                    val merged = FamilyMerge.merge(
                        localRecords = latest.familyRecords,
                        localDeleted = latest.familyDeleted,
                        remoteRecords = remote.records,
                        remoteDeleted = remote.deleted
                    )
                    mergedCount = merged.records.size
                    latest.copy(
                        familyRecords = merged.records,
                        familyDeleted = merged.deleted
                    )
                }
                "家庭账本已同步 $mergedCount 笔"
            }
        }.getOrElse { error ->
            "家庭账本同步失败：${error.message ?: "网络异常"}"
        }

        return SyncResult(
            true,
            buildString {
                append("$summary，共 ${state.records.size} 笔账单")
                append(" · ")
                append(familyMessage)
            },
            updated = updated
        )
    }
}

class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = SyncPreferences(applicationContext)
        val config = prefs.load()
        if (!config.enabled) return@withContext Result.success()

        val result = SyncClient.sync(applicationContext, force = true)
        prefs.saveStatus(
            SyncStatus(
                lastSyncAt = System.currentTimeMillis(),
                lastOk = result.ok,
                lastMessage = result.message
            )
        )
        if (result.ok) Result.success() else Result.retry()
    }
}

object SyncScheduler {
    private const val PERIODIC_WORK = "jizhang-sync-daily"
    private const val MANUAL_WORK = "jizhang-sync-manual"
    private const val SYNC_HOUR = 22

    fun schedule(context: Context) {
        val now = ZonedDateTime.now()
        var next = now.withHour(SYNC_HOUR).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).coerceAtLeast(Duration.ofMinutes(1))

        val request = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun syncNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            MANUAL_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
    }
}
