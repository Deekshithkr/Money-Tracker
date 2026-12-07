package com.moneytracker.app.update

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateHelper {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/Deekshithkr/Money-Tracker/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/Deekshithkr/Money-Tracker/releases/latest"
    private const val PREFS_NAME = "money_tracker_update_prefs"
    private const val KEY_LAST_CHECK_TIME = "last_update_check_millis"

    fun getCurrentVersionName(context: Context): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.8.0"
        } catch (_: Exception) {
            "1.8.0"
        }
    }

    fun getCurrentVersionCode(context: Context): Long {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)
        } catch (_: Exception) {
            9L
        }
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    fun compareVersions(v1: String, v2: String): Int {
        val parts1 = normalizeVersion(v1).split(".", "-", "_")
            .mapNotNull { seg -> seg.takeWhile(Char::isDigit).toIntOrNull() }
        val parts2 = normalizeVersion(v2).split(".", "-", "_")
            .mapNotNull { seg -> seg.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLen) {
            val a = parts1.getOrElse(i) { 0 }
            val b = parts2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun parseLatestReleaseJson(jsonText: String): AppReleaseInfo? {
        return try {
            val obj = SimpleJson.parseObject(jsonText) ?: return null
            if (obj["draft"] as? Boolean == true) return null
            val tagName = (obj["tag_name"] as? String)?.trim().orEmpty()
            if (tagName.isBlank()) return null

            val assets = (obj["assets"] as? List<*>).orEmpty()
            var apkUrl = ""
            var apkSize = 0L
            for (item in assets) {
                val asset = item as? Map<*, *> ?: continue
                val assetName = asset["name"] as? String ?: ""
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset["browser_download_url"] as? String ?: ""
                    apkSize = (asset["size"] as? Number)?.toLong() ?: 0L
                    break
                }
            }
            if (apkUrl.isBlank()) return null

            AppReleaseInfo(
                tagName = tagName,
                versionName = normalizeVersion(tagName),
                releaseName = (obj["name"] as? String)?.ifBlank { tagName } ?: tagName,
                releaseNotes = (obj["body"] as? String).orEmpty(),
                apkUrl = apkUrl,
                apkSizeBytes = apkSize,
                htmlUrl = (obj["html_url"] as? String)?.ifBlank { RELEASES_PAGE_URL } ?: RELEASES_PAGE_URL
            )
        } catch (_: Exception) {
            null
        }
    }

    private object SimpleJson {
        fun parseObject(raw: String): Map<String, Any?>? {
            val parser = Parser(raw)
            parser.skipWs()
            return parser.readValue() as? Map<String, Any?>
        }

        private class Parser(private val src: String) {
            private var pos = 0

            fun skipWs() {
                while (pos < src.length && src[pos].isWhitespace()) pos++
            }

            fun readValue(): Any? {
                skipWs()
                if (pos >= src.length) return null
                return when (val c = src[pos]) {
                    '{' -> readObject()
                    '[' -> readArray()
                    '"' -> readString()
                    't' -> { pos += 4; true }
                    'f' -> { pos += 5; false }
                    'n' -> { pos += 4; null }
                    '-', in '0'..'9' -> readNumber()
                    else -> throw IllegalArgumentException("Unexpected char $c at $pos")
                }
            }

            private fun readObject(): Map<String, Any?> {
                val map = linkedMapOf<String, Any?>()
                pos++ // skip '{'
                skipWs()
                if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                }
                while (pos < src.length) {
                    skipWs()
                    val key = readString()
                    skipWs()
                    if (pos < src.length && src[pos] == ':') pos++
                    val value = readValue()
                    map[key] = value
                    skipWs()
                    if (pos < src.length && src[pos] == ',') {
                        pos++
                    } else {
                        if (pos < src.length && src[pos] == '}') pos++
                        break
                    }
                }
                return map
            }

            private fun readArray(): List<Any?> {
                val list = mutableListOf<Any?>()
                pos++ // skip '['
                skipWs()
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                }
                while (pos < src.length) {
                    list.add(readValue())
                    skipWs()
                    if (pos < src.length && src[pos] == ',') {
                        pos++
                    } else {
                        if (pos < src.length && src[pos] == ']') pos++
                        break
                    }
                }
                return list
            }

            private fun readString(): String {
                pos++ // skip '"'
                val sb = StringBuilder()
                while (pos < src.length) {
                    val ch = src[pos++]
                    if (ch == '"') return sb.toString()
                    if (ch == '\\' && pos < src.length) {
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                return sb.toString()
            }

            private fun readNumber(): Number {
                val start = pos
                if (src[pos] == '-') pos++
                while (pos < src.length && src[pos].isDigit()) pos++
                var isFloat = false
                if (pos < src.length && src[pos] == '.') {
                    isFloat = true
                    pos++
                    while (pos < src.length && src[pos].isDigit()) pos++
                }
                if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                    isFloat = true
                    pos++
                    if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                    while (pos < src.length && src[pos].isDigit()) pos++
                }
                val token = src.substring(start, pos)
                return if (isFloat) token.toDoubleOrNull() ?: 0.0 else token.toLongOrNull() ?: 0L
            }
        }
    }

    fun shouldAutoCheck(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK_TIME, 0L)
        return System.currentTimeMillis() - last > 6L * 3600L * 1000L
    }

    fun markCheckedNow(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECK_TIME, System.currentTimeMillis())
            .apply()
    }

    fun checkForUpdate(currentVersionName: String): UpdateCheckResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MoneyTracker-Android/$currentVersionName")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return UpdateCheckResult.Error("Unable to reach GitHub releases (HTTP $code). Check your internet connection.")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = parseLatestReleaseJson(body)
                ?: return UpdateCheckResult.Error("No installable APK asset found in the latest GitHub release.")

            if (compareVersions(release.versionName, currentVersionName) > 0) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate(currentVersionName)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Update check failed: ${e.localizedMessage ?: "Network unavailable"}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Writes an automatic pre-update JSON safety backup so user data has a local restore point
     * in addition to Android's in-place Room DB preservation.
     */
    fun createSafetyPreUpdateBackup(
        context: Context,
        jsonContent: String,
        currentVersionName: String
    ): String? {
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val fileName = "MoneyTracker_PreUpdate_v${normalizeVersion(currentVersionName)}_$ts.json"

        return try {
            val internalDir = File(context.filesDir, "backups").apply { mkdirs() }
            val internalFile = File(internalDir, fileName)
            FileOutputStream(internalFile).use { it.write(jsonContent.toByteArray(Charsets.UTF_8)) }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/MoneyTracker")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonContent.toByteArray(Charsets.UTF_8))
                    }
                    return "Downloads/MoneyTracker/$fileName"
                }
            }
            internalFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun downloadApk(
        context: Context,
        apkUrl: String,
        versionTag: String,
        expectedSize: Long,
        onProgress: (Int) -> Unit
    ): File? {
        return try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> old.delete() }
            val outFile = File(updatesDir, "MoneyTracker-${normalizeVersion(versionTag)}.apk")

            var currentUrl = apkUrl
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "MoneyTracker-Android")
                }
                val status = connection.responseCode
                if (status in listOf(
                        HttpURLConnection.HTTP_MOVED_PERM,
                        HttpURLConnection.HTTP_MOVED_TEMP,
                        HttpURLConnection.HTTP_SEE_OTHER,
                        307,
                        308
                    )
                ) {
                    val location = connection.getHeaderField("Location") ?: break
                    connection.disconnect()
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else {
                    break
                }
            }

            if (connection == null || connection.responseCode !in 200..299) {
                connection?.disconnect()
                return null
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: expectedSize
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastReportedPct = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }
            connection.disconnect()
            onProgress(100)
            if (outFile.exists() && outFile.length() > 100_000L) outFile else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildInstallPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
