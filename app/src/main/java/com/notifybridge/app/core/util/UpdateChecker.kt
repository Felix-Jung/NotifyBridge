package com.notifybridge.app.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.notifybridge.app.core.push.executeSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long = 0L,
)

object UpdateChecker {

    const val GITHUB_REPO = "Felix-Jung/NotifyBridge"
    const val REPO_URL = "https://github.com/$GITHUB_REPO"
    const val RELEASES_PAGE_URL = "$REPO_URL/releases"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L

    private val jsonParser = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(
        httpClient: OkHttpClient,
        currentVersion: String,
        apiUrl: String = LATEST_RELEASE_API_URL,
    ): Result<ReleaseInfo?> {
        val request = Request.Builder()
            .url(apiUrl)
            .get()
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NotifyBridge/$currentVersion")
            .build()

        return runCatching {
            val snapshot = httpClient.executeSnapshot(request)
            if (snapshot.code !in 200..299) {
                error("检查更新失败（HTTP ${snapshot.code}）")
            }
            val info = parseLatestReleaseJson(snapshot.body).getOrThrow()
            if (isNewerVersion(info.tagName, currentVersion)) info else null
        }
    }

    fun parseLatestReleaseJson(jsonText: String): Result<ReleaseInfo> = runCatching {
        val root = jsonParser.parseToJsonElement(jsonText) as? JsonObject
            ?: error("返回内容不是有效的 JSON")
        val tagName = (root["tag_name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        require(tagName.isNotEmpty()) { "Release 缺少版本号（tag_name）" }

        val title = (root["name"] as? JsonPrimitive)?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "NotifyBridge $tagName"
        val body = (root["body"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val htmlUrl = (root["html_url"] as? JsonPrimitive)?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() } ?: RELEASES_PAGE_URL

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L

        val assets = root["assets"] as? JsonArray
        if (assets != null) {
            for (elem in assets) {
                val obj = elem as? JsonObject ?: continue
                val name = (obj["name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                val url = (obj["browser_download_url"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotEmpty()) {
                    apkName = name
                    apkUrl = url
                    apkSize = (obj["size"] as? JsonPrimitive)?.longOrNull ?: 0L
                    break
                }
            }
        }

        ReleaseInfo(
            tagName = tagName,
            title = title,
            releaseNotes = body,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize,
        )
    }

    /** 语义化版本对比：支持 v1.2.0 / 1.2.0 / 1.2.0-beta.1。仅当 remoteTag 严格高于 currentVersion 时返回 true。 */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSemVer(remoteTag) ?: return false
        val current = parseSemVer(currentVersion) ?: return false

        val maxLen = maxOf(remote.numbers.size, current.numbers.size)
        for (i in 0 until maxLen) {
            val r = remote.numbers.getOrElse(i) { 0 }
            val c = current.numbers.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        // 主版本号相同：正式版 > 预发布版
        return when {
            remote.preRelease == null && current.preRelease != null -> true
            remote.preRelease != null && current.preRelease == null -> false
            remote.preRelease != null && current.preRelease != null -> remote.preRelease > current.preRelease
            else -> false
        }
    }

    private data class SemVer(
        val numbers: List<Int>,
        val preRelease: String?,
    )

    private fun parseSemVer(raw: String): SemVer? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isEmpty()) return null
        val dashIdx = cleaned.indexOf('-')
        val corePart = if (dashIdx >= 0) cleaned.substring(0, dashIdx) else cleaned
        val prePart = if (dashIdx >= 0) cleaned.substring(dashIdx + 1).ifBlank { null } else null
        val nums = corePart.split('.').map { it.toIntOrNull() ?: return null }
        if (nums.isEmpty()) return null
        return SemVer(nums, prePart)
    }

    suspend fun downloadApk(
        context: Context,
        httpClient: OkHttpClient,
        downloadUrl: String,
        fileName: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.applicationContext.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.endsWith(".apk", ignoreCase = true)) {
                    old.delete()
                }
            }
            val safeName = fileName.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .ifBlank { "NotifyBridge-update.apk" }
            val targetFile = File(updatesDir, safeName)

            val request = Request.Builder()
                .url(downloadUrl)
                .get()
                .header("User-Agent", "NotifyBridge-Updater")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("下载失败（HTTP ${response.code}）")
                }
                val body = response.body ?: error("下载响应体为空")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
            }
            require(targetFile.exists() && targetFile.length() > 0L) { "下载的安装包为空" }
            onProgress(1f)
            targetFile
        }
    }

    /**
     * 调起系统安装器安装已下载的 APK。
     * 返回 true 表示已调起安装界面；返回 false 表示缺少「安装未知应用」权限并已引导至授权页。
     */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(permIntent) }
            return false
        }

        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(installIntent)
        return true
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format("%.2f MB", mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
