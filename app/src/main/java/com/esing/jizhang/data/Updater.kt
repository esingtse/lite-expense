package com.esing.jizhang.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.esing.jizhang.BuildConfig
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val size: Long,
    val sha256: String,
    val notes: String
)

/** 解析更新清单；`apk` 可以是相对路径或完整地址。 */
object UpdateManifest {
    fun parse(json: String, baseUrl: String): UpdateInfo? {
        val raw = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val versionCode = raw.optInt("versionCode", 0)
        val versionName = raw.optString("versionName").trim()
        val apk = raw.optString("apk").ifBlank { raw.optString("apkUrl") }.trim()
        if (versionCode <= 0 || versionName.isBlank() || apk.isBlank()) return null
        val url = if (apk.startsWith("http://") || apk.startsWith("https://")) {
            apk
        } else {
            baseUrl.trimEnd('/') + "/" + apk.trimStart('/')
        }
        return UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = url,
            size = raw.optLong("size", 0L),
            sha256 = raw.optString("sha256").trim().lowercase(),
            notes = raw.optString("notes").trim()
        )
    }

    fun isNewer(info: UpdateInfo, currentVersionCode: Int): Boolean =
        info.versionCode > currentVersionCode
}

/**
 * 应用内更新：从同步服务器（或单独配置的更新站点）读取版本清单、下载 APK 并校验。
 * 网络操作全部在 IO 线程执行，返回 Result 由界面决定如何提示。
 */
object UpdateClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /** 更新站点地址：优先使用 update.server，未配置时复用同步服务器。 */
    fun serverUrl(context: Context): String {
        val configured = BuildConfig.UPDATE_SERVER.trim()
        val base = configured.ifBlank { SyncPreferences(context).load().serverUrl }
        return base.trimEnd('/')
    }

    suspend fun check(
        context: Context,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val base = serverUrl(context)
            if (base.isBlank()) error("请先在「同步服务器设置」里填写服务器地址")
            val info = UpdateManifest.parse(fetchManifest(base), base)
                ?: error("更新清单格式无法识别")
            info.takeIf { UpdateManifest.isNewer(it, currentVersionCode) }
        }
    }

    private fun fetchManifest(base: String): String {
        // 内置同步服务用 /api/version，纯静态站点可以放 /version.json
        for (path in listOf("/api/version", "/version.json")) {
            val request = Request.Builder().url(base + path).get().build()
            http.newCall(request).execute().use { response ->
                if (response.isSuccessful) return response.body?.string().orEmpty()
                if (response.code != 404) error("HTTP ${response.code}")
            }
        }
        error("服务器没有提供更新清单")
    }

    /**
     * 下载并校验 APK，返回本地文件；已下载且校验通过时直接复用。
     * onProgress 在 IO 线程回调，界面侧需自行切到主线程。
     */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "update").apply { mkdirs() }
            val target = File(dir, "jizhang-${info.versionCode}.apk")
            dir.listFiles()
                ?.filter { it != target }
                ?.forEach { it.delete() }
            if (target.length() > 0 && verify(target, info)) return@runCatching target

            val request = Request.Builder().url(info.apkUrl).get().build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("下载失败：HTTP ${response.code}")
                val body = response.body ?: error("下载失败：内容为空")
                val total = body.contentLength().takeIf { it > 0 } ?: info.size
                val temp = File(dir, "download.tmp")
                val digest = MessageDigest.getInstance("SHA-256")
                body.byteStream().use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            done += read
                            onProgress(done, total)
                        }
                    }
                }
                if (info.size > 0 && temp.length() != info.size) {
                    temp.delete()
                    error("安装包大小不一致，请稍后重试")
                }
                if (info.sha256.isNotBlank()) {
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actual.equals(info.sha256, ignoreCase = true)) {
                        temp.delete()
                        error("安装包校验失败，请稍后重试")
                    }
                }
                if (!temp.renameTo(target)) {
                    temp.delete()
                    error("保存安装包失败")
                }
                target
            }
        }
    }

    private fun verify(file: File, info: UpdateInfo): Boolean {
        if (info.size > 0 && file.length() != info.size) return false
        if (info.sha256.isBlank()) return true
        return file.sha256().equals(info.sha256, ignoreCase = true)
    }

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** 调起系统安装器；Android 8+ 需要用户先允许本应用安装未知来源应用。 */
object ApkInstaller {
    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun install(context: Context, apk: File): Result<Unit> = runCatching {
        if (!canInstall(context)) error("请先允许安装未知来源应用")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
