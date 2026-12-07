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

/** 同步配置保存在本机，设备 ID 首次生成后固定，服务端按它分目录。 */
class SyncPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): SyncConfig {
        val deviceId = prefs.getString(KEY_DEVICE_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
        return SyncConfig(
            serverUrl = prefs.getString(KEY_SERVER, DEFAULT_SERVER).orEmpty(),
            token = prefs.getString(KEY_TOKEN, DEFAULT_TOKEN).orEmpty(),
            enabled = prefs.getBoolean(KEY_ENABLED, false),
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

        const val DEFAULT_SERVER = ""
        const val DEFAULT_TOKEN = ""
    }
}

data class SyncResult(val ok: Boolean, val message: String)

/** 把完整账本快照 POST 到家里的同步服务。 */
object SyncClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun upload(context: Context): SyncResult = withContext(Dispatchers.IO) {
        val prefs = SyncPreferences(context)
        val config = prefs.load()
        if (config.serverUrl.isBlank()) return@withContext SyncResult(false, "请先填写服务器地址")

        runCatching {
            val storage = LedgerStorage(context)
            val materialized = RecurringEngine.materialize(storage.load(), LocalDate.now())
            if (materialized.created > 0) storage.save(materialized.state)
            val state = materialized.state

            val ledger = JSONObject(storage.exportJson(state))
            val payload = JSONObject().apply {
                put("deviceId", config.deviceId)
                put("deviceName", config.deviceName)
                put("exportedAt", ZonedDateTime.now().toString())
                put("ledger", ledger)
            }
            val url = config.serverUrl.trimEnd('/') + "/api/sync"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${config.token}")
                .header("X-Device-Id", config.deviceId)
                .post(payload.toString().toRequestBody(jsonType))
                .build()

            val saved = http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext SyncResult(false, "同步失败：HTTP ${response.code}")
                }
                runCatching { JSONObject(body) }.getOrNull()?.optString("file").orEmpty()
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
                    // 上传期间本地可能又有改动，合并时以磁盘上的最新状态为准
                    val latest = storage.load()
                    val merged = FamilyMerge.merge(
                        localRecords = latest.familyRecords,
                        localDeleted = latest.familyDeleted,
                        remoteRecords = remote.records,
                        remoteDeleted = remote.deleted
                    )
                    storage.save(
                        latest.copy(
                            familyRecords = merged.records,
                            familyDeleted = merged.deleted
                        )
                    )
                    "家庭账本已同步 ${merged.records.size} 笔"
                }
            }.getOrElse { error ->
                "家庭账本同步失败：${error.message ?: "网络异常"}"
            }

            val configMessage = runCatching {
                val configUrl = config.serverUrl.trimEnd('/') + "/api/config"
                val configRequest = Request.Builder()
                    .url(configUrl)
                    .header("Authorization", "Bearer ${config.token}")
                    .header("X-Device-Id", config.deviceId)
                    .post(
                        ConfigSyncCodec.encode(
                            rules = state.rules,
                            rulesDeleted = state.rulesDeleted,
                            categories = state.categories,
                            categoriesDeleted = state.categoriesDeleted
                        ).toString().toRequestBody(jsonType)
                    )
                    .build()
                http.newCall(configRequest).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    val remote = ConfigSyncCodec.decode(JSONObject(body))
                    val latest = storage.load()
                    val merged = ConfigMerge.merge(
                        localRules = latest.rules,
                        localRulesDeleted = latest.rulesDeleted,
                        remoteRules = remote.rules,
                        remoteRulesDeleted = remote.rulesDeleted,
                        localCategories = latest.categories,
                        localCategoriesDeleted = latest.categoriesDeleted,
                        remoteCategories = remote.categories,
                        remoteCategoriesDeleted = remote.categoriesDeleted
                    )
                    storage.save(
                        latest.copy(
                            rules = merged.rules,
                            rulesDeleted = merged.rulesDeleted,
                            categories = latest.categories.filter { !it.custom } + merged.categories,
                            categoriesDeleted = merged.categoriesDeleted
                        )
                    )
                    "配置已同步：定时 ${merged.rules.size} 条 · 自定义分类 ${merged.categories.size} 个"
                }
            }.getOrElse { error ->
                "配置同步失败：${error.message ?: "网络异常"}"
            }

            SyncResult(
                true,
                buildString {
                    append(if (saved.isNotBlank()) "已同步到 $saved" else "同步成功")
                    append(" · ")
                    append(familyMessage)
                    append(" · ")
                    append(configMessage)
                }
            )
        }.getOrElse { error ->
            SyncResult(false, "同步失败：${error.message ?: "网络异常"}")
        }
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

        val result = SyncClient.upload(applicationContext)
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
