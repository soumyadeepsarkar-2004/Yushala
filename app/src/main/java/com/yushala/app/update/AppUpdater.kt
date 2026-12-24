package com.yushala.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val version: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val releaseNotes: String
)

/**
 * Clean-room in-app updater backed by GitHub Releases.
 * Checks for newer signed APK releases, downloads into app cache, and launches Android's
 * native package installer via FileProvider so user data stays intact across upgrades.
 */
object AppUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/soumyadeepsarkar-2004/Yushala/releases/latest"

    fun currentVersionName(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    fun isNewerVersion(remoteTagOrVersion: String, currentVersion: String): Boolean {
        val remote = parseVersionParts(remoteTagOrVersion)
        val current = parseVersionParts(currentVersion)
        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    internal fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').map { part -> part.toIntOrNull() ?: 0 }
    }

    internal fun parseReleaseJson(jsonText: String, currentVersion: String): UpdateInfo? {
        val root = JSONObject(jsonText)
        val tag = root.optString("tag_name", "").trim()
        if (tag.isEmpty() || !isNewerVersion(tag, currentVersion)) return null
        val assets = root.optJSONArray("assets") ?: return null

        var chosenName = ""
        var chosenUrl = ""
        var chosenSize = 0L
        var fallbackName = ""
        var fallbackUrl = ""
        var fallbackSize = 0L

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            val size = asset.optLong("size", 0L)
            if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue
            if (name.contains("release", ignoreCase = true)) {
                chosenName = name; chosenUrl = url; chosenSize = size
                break
            } else if (fallbackUrl.isBlank()) {
                fallbackName = name; fallbackUrl = url; fallbackSize = size
            }
        }

        val finalUrl = chosenUrl.ifBlank { fallbackUrl }
        val finalName = chosenName.ifBlank { fallbackName }
        val finalSize = if (chosenUrl.isNotBlank()) chosenSize else fallbackSize
        if (finalUrl.isBlank()) return null

        return UpdateInfo(
            tagName = tag,
            version = tag.removePrefix("v").removePrefix("V"),
            apkUrl = finalUrl,
            apkName = finalName,
            apkSizeBytes = finalSize,
            releaseNotes = root.optString("body", "").take(800).trim()
        )
    }

    fun checkLatestRelease(currentVersion: String): Result<UpdateInfo?> {
        return try {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Yushala-Android/$currentVersion")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                Result.failure(Exception("GitHub API HTTP $code"))
            } else {
                Result.success(parseReleaseJson(body, currentVersion))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> {
        return try {
            val dir = File(context.cacheDir, "updates").apply {
                if (exists()) listFiles()?.forEach { it.delete() } else mkdirs()
            }
            val outFile = File(dir, "yushala-${info.version}.apk")
            var currentUrl = info.apkUrl
            var conn: HttpURLConnection? = null

            // Follow GitHub release asset redirects safely (up to 5 hops)
            for (hop in 0 until 5) {
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "Yushala-Android")
                }
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    if (loc.isNullOrBlank()) throw Exception("Redirect missing Location")
                    currentUrl = loc
                    continue
                }
                if (code !in 200..299) {
                    c.disconnect()
                    throw Exception("Download failed (HTTP $code)")
                }
                conn = c
                break
            }

            val activeConn = conn ?: throw Exception("Too many redirects while downloading APK")
            val total = if (activeConn.contentLengthLong > 0L) activeConn.contentLengthLong else info.apkSizeBytes
            var downloaded = 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            activeConn.disconnect()
            onProgress(1f)
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Triggers Android's native package installer. Returns false if the user still needs to grant
     * "Install unknown apps" permission (settings page is opened automatically).
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
