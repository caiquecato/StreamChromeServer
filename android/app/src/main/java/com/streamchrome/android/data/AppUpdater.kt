package com.streamchrome.android.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val available: Boolean,
    val releaseUrl: String,
    val apkUrl: String,
    val assetName: String,
    val sha256: String,
    val reason: String,
)

object AppUpdater {

    private const val RELEASE_API = "https://api.github.com/repos/caiquecato/StreamChromeServer/releases/latest"
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    private const val MAX_JSON_BYTES = 2 * 1024 * 1024
    private val VERSION_REGEX = Regex("^v?(\\d+)\\.(\\d+)(?:\\.(\\d+))?$")
    private val APK_VERSION_REGEX = Regex("StreamChrome-android-v(\\d+\\.\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val SHA256_DIGEST_REGEX = Regex("^sha256:([0-9a-fA-F]{64})$")

    fun installedVersionName(context: Context): String {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.trim().orEmpty().ifEmpty { "1.0.0" }
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    fun isTrustedUrl(url: String): Boolean {
        val text = url.trim()
        if (text.isEmpty()) return false
        return try {
            val uri = URI(text)
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            scheme == "https" &&
                uri.rawUserInfo.isNullOrEmpty() &&
                (uri.port == -1 || uri.port == 443) &&
                host.isNotEmpty() &&
                (host == "api.github.com" ||
                    host == "github.com" ||
                    host == "release-assets.githubusercontent.com" ||
                    host.endsWith(".githubusercontent.com"))
        } catch (_: Exception) {
            false
        }
    }

    internal fun parseVersionTuple(value: String): Triple<Int, Int, Int>? {
        val m = VERSION_REGEX.matchEntire(value.trim()) ?: return null
        val major = m.groupValues[1].toIntOrNull() ?: return null
        val minor = m.groupValues[2].toIntOrNull() ?: return null
        val patch = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        return Triple(major, minor, patch)
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val c = parseVersionTuple(candidate) ?: return false
        val k = parseVersionTuple(current) ?: return false
        if (c.first != k.first) return c.first > k.first
        if (c.second != k.second) return c.second > k.second
        return c.third > k.third
    }

    fun extractApkVersion(assetName: String, tagName: String): String {
        val match = APK_VERSION_REGEX.find(assetName.trim())
        if (match != null) return match.groupValues[1]
        return tagName.trim().removePrefix("v").removePrefix("V")
    }

    fun parseReleaseJson(json: String, currentVersion: String): AppUpdateInfo {
        val root = JSONObject(json)
        val draft = root.optBoolean("draft", false)
        val prerelease = root.optBoolean("prerelease", false)
        val tagName = root.optString("tag_name", "").trim()
        val rawHtmlUrl = root.optString("html_url", "").trim()
        val releaseUrl = if (isTrustedUrl(rawHtmlUrl)) rawHtmlUrl else ""

        val assets = root.optJSONArray("assets")
        var preferredAsset: JSONObject? = null
        var fallbackAsset: JSONObject? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val item = assets.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                if (name.startsWith("StreamChrome-android-", ignoreCase = true) && preferredAsset == null) {
                    preferredAsset = item
                } else if (fallbackAsset == null) {
                    fallbackAsset = item
                }
            }
        }
        val asset = preferredAsset ?: fallbackAsset
        val assetName = asset?.optString("name", "")?.trim().orEmpty()
        val apkUrl = asset?.optString("browser_download_url", "")?.trim().orEmpty()
        val digestMatch = SHA256_DIGEST_REGEX.matchEntire(asset?.optString("digest", "")?.trim().orEmpty())
        val sha256 = digestMatch?.groupValues?.get(1)?.lowercase(Locale.ROOT).orEmpty()
        val latestVersion = extractApkVersion(assetName, tagName).ifEmpty { currentVersion }

        val reason = when {
            draft || prerelease -> "Only stable releases can be installed."
            asset == null || assetName.isEmpty() -> "This release does not include an Android APK package."
            !isNewerVersion(latestVersion, currentVersion) -> "The application is up to date."
            !isTrustedUrl(apkUrl) -> "The release download address is untrusted."
            else -> ""
        }

        return AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = latestVersion,
            available = reason.isEmpty(),
            releaseUrl = releaseUrl,
            apkUrl = apkUrl,
            assetName = assetName,
            sha256 = sha256,
            reason = reason,
        )
    }

    private fun verifyResponseChainTrusted(finalUrl: String, priorUrls: List<String>) {
        if (!isTrustedUrl(finalUrl) || priorUrls.any { !isTrustedUrl(it) }) {
            throw IOException("The update download redirected to an untrusted address.")
        }
    }

    suspend fun checkLatest(currentVersion: String): AppUpdateInfo = withContext(Dispatchers.IO) {
        if (!isTrustedUrl(RELEASE_API)) {
            throw IOException("Untrusted update address.")
        }
        val req = Request.Builder()
            .url(RELEASE_API)
            .header("User-Agent", "StreamChromeAndroid-Updater")
            .header("Accept", "application/vnd.github+json")
            .build()
        val body = StremioRepository.httpClient.newCall(req).execute().use { resp ->
            val priors = generateSequence(resp.priorResponse) { it.priorResponse }
                .map { it.request.url.toString() }
                .toList()
            verifyResponseChainTrusted(resp.request.url.toString(), priors)
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val bytes = resp.body?.bytes() ?: throw IOException("Empty update response.")
            if (bytes.size > MAX_JSON_BYTES) throw IOException("The release response exceeded the size limit.")
            bytes.toString(Charsets.UTF_8)
        }
        parseReleaseJson(body, currentVersion)
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        if (!info.available || !isTrustedUrl(info.apkUrl)) {
            throw IOException(info.reason.ifEmpty { "Untrusted update address." })
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val partFile = File(updatesDir, "StreamChrome-update.apk.part")
        val targetFile = File(updatesDir, "StreamChrome-update.apk")
        val req = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "StreamChromeAndroid-Updater")
            .build()
        try {
            val downloadClient = StremioRepository.httpClient.newBuilder()
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .build()
            downloadClient.newCall(req).execute().use { resp ->
                val priors = generateSequence(resp.priorResponse) { it.priorResponse }
                    .map { it.request.url.toString() }
                    .toList()
                verifyResponseChainTrusted(resp.request.url.toString(), priors)
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                val body = resp.body ?: throw IOException("Empty APK response.")
                val total = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IOException("The update package exceeded the size limit.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (total > 0L) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
                if (downloaded <= 0L) throw IOException("Empty update package.")
                if (info.sha256.isNotEmpty()) {
                    val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualHex.equals(info.sha256, ignoreCase = true)) {
                        throw IOException("The update package failed SHA-256 verification.")
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            onProgress(100)
            targetFile
        } catch (e: Exception) {
            partFile.delete()
            throw e
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(installIntent)
        return true
    }
}
