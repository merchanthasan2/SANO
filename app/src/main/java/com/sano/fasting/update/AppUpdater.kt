package com.sano.fasting.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class ReleaseInfo(
    val version: String,
    val versionCode: Int? = null,
    val apkUrl: String? = null,
    val pageUrl: String,
    val title: String = "VitaSync $version",
    val notes: String = "",
    val sizeBytes: Long? = null,
    val publishedAt: String? = null,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val checkedVersion: String) : UpdateState
    data class Available(val info: ReleaseInfo) : UpdateState
    data class Downloading(val info: ReleaseInfo, val progress: Float, val bytesRead: Long, val totalBytes: Long) : UpdateState
    data class ReadyToInstall(val info: ReleaseInfo, val apkFile: File) : UpdateState
    data class Error(val message: String, val fallbackUrl: String? = null) : UpdateState
}

/**
 * Self-contained in-app updater supporting GitHub Releases API, GitHub repo/release web URLs,
 * custom JSON update manifests, or custom webpage download links — with zero third-party SDKs.
 */
object AppUpdater {
    const val DEFAULT_GITHUB_REPO_URL = "https://github.com/merchanthasan2/SANO/releases"
    const val DEFAULT_SOURCE_URL = "https://api.github.com/repos/merchanthasan2/SANO/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }
    private val githubWebRegex = Regex("""^https?://github\.com/([^/]+)/([^/?#]+?)(?:/releases(?:/latest|/tag/([^/?#]+))?)?/?$""", RegexOption.IGNORE_CASE)
    private val versionTokenRegex = Regex("""v?(\d+(?:\.\d+)+)""", RegexOption.IGNORE_CASE)
    private val apkHrefRegex = Regex("""href\s*=\s*["']([^"']+\.apk(?:\?[^"']*)?)["']""", RegexOption.IGNORE_CASE)
    private val metaVersionRegex = Regex("""<meta\s+name=["'](?:kairo-version|app-version)["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    /** Converts casual GitHub repo/release links to GitHub API `/releases/latest` while leaving custom URLs intact. */
    fun normalizeFeedUrl(raw: String): String {
        val trimmed = raw.trim().ifBlank { return DEFAULT_SOURCE_URL }
        val ghMatch = githubWebRegex.matchEntire(trimmed)
        if (ghMatch != null) {
            val owner = ghMatch.groupValues[1]
            val repo = ghMatch.groupValues[2].removeSuffix(".git")
            val tag = ghMatch.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }
            return if (tag != null) {
                "https://api.github.com/repos/$owner/$repo/releases/tags/$tag"
            } else {
                "https://api.github.com/repos/$owner/$repo/releases/latest"
            }
        }
        return trimmed
    }

    /** Human-friendly fallback webpage for opening in a browser if direct APK download isn't available. */
    fun fallbackPageUrl(rawSource: String): String {
        val trimmed = rawSource.trim().ifBlank { return DEFAULT_GITHUB_REPO_URL }
        if (trimmed.contains("api.github.com/repos/", ignoreCase = true)) {
            val repoPart = trimmed.substringAfter("api.github.com/repos/")
                .substringBefore("/releases")
                .trim('/')
            if (repoPart.count { it == '/' } == 1) {
                return "https://github.com/$repoPart/releases/latest"
            }
        }
        return trimmed
    }

    /** Returns true if [remoteVersion] / [remoteCode] is strictly newer than [currentVersion] / [currentCode]. */
    fun isNewerVersion(
        currentVersion: String,
        remoteVersion: String?,
        currentCode: Int = 1,
        remoteCode: Int? = null,
    ): Boolean {
        val curClean = cleanVersion(currentVersion)
        val remClean = remoteVersion?.let(::cleanVersion)?.takeIf { it.isNotEmpty() }
        if (remClean != null) {
            val cmp = compareVersionSegments(remClean, curClean)
            if (cmp != 0) return cmp > 0
        }
        if (remoteCode != null && currentCode > 0 && remoteCode > currentCode) {
            return true
        }
        return false
    }

    fun cleanVersion(raw: String): String {
        val noSuffix = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return versionTokenRegex.find(noSuffix)?.groupValues?.getOrNull(1) ?: noSuffix
    }

    private fun compareVersionSegments(a: String, b: String): Int {
        val aParts = a.split('.').map { it.toIntOrNull() ?: 0 }
        val bParts = b.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    /** Pure parser supporting GitHub Releases API JSON, custom JSON update manifests, or HTML pages linking `.apk`. */
    fun parseReleasePayload(rawBody: String, sourceUrl: String): ReleaseInfo? {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("{")) {
            val root = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull() ?: return null
            return parseJsonObject(root, sourceUrl)
        }
        if (trimmed.startsWith("[")) {
            val arr = runCatching { json.parseToJsonElement(trimmed) as? JsonArray }.getOrNull() ?: return null
            val firstObj = arr.firstOrNull() as? JsonObject ?: return null
            return parseJsonObject(firstObj, sourceUrl)
        }

        // Custom HTML / webpage parser: extracts meta version tag + first matching `.apk` link
        val apkMatch = apkHrefRegex.find(trimmed)
        val rawApkHref = apkMatch?.groupValues?.getOrNull(1)
        val resolvedApk = rawApkHref?.let { resolveRelativeUrl(sourceUrl, it) }
        val metaVersion = metaVersionRegex.find(trimmed)?.groupValues?.getOrNull(1)
        val fallbackVersion = resolvedApk?.let { versionTokenRegex.find(it)?.groupValues?.getOrNull(1) }
        val version = metaVersion ?: fallbackVersion ?: return null
        return ReleaseInfo(
            version = cleanVersion(version),
            apkUrl = resolvedApk,
            pageUrl = fallbackPageUrl(sourceUrl),
            title = "VitaSync ${cleanVersion(version)}",
            notes = "",
        )
    }

    private fun parseJsonObject(obj: JsonObject, sourceUrl: String): ReleaseInfo? {
        val rawVer = obj.str("tag_name")
            ?: obj.str("version")
            ?: obj.str("versionName")
            ?: obj.str("latestVersion")
            ?: obj.str("name")
        val versionCode = obj["versionCode"]?.jsonPrimitive?.intOrNull
            ?: obj["build"]?.jsonPrimitive?.intOrNull

        var apkUrl: String? = obj.str("apkUrl")
            ?: obj.str("downloadUrl")
            ?: obj.str("apk_url")
            ?: obj.str("url")?.takeIf { it.contains(".apk", ignoreCase = true) }
        var sizeBytes: Long? = obj["sizeBytes"]?.jsonPrimitive?.longOrNull

        val assets = obj["assets"] as? JsonArray
        if (assets != null && apkUrl == null) {
            val assetObjs = assets.mapNotNull { it as? JsonObject }
            val kairoApk = assetObjs.firstOrNull { a ->
                val n = a.str("name") ?: ""
                n.endsWith(".apk", ignoreCase = true) && !n.contains("debug", ignoreCase = true) && !n.contains("androidTest", ignoreCase = true)
            } ?: assetObjs.firstOrNull { a ->
                (a.str("name") ?: "").endsWith(".apk", ignoreCase = true)
            }
            if (kairoApk != null) {
                apkUrl = kairoApk.str("browser_download_url")
                sizeBytes = kairoApk["size"]?.jsonPrimitive?.longOrNull
            }
        }

        val verFromApk = apkUrl?.let { versionTokenRegex.find(it)?.groupValues?.getOrNull(1) }
        val resolvedVersion = (rawVer ?: verFromApk)?.let(::cleanVersion)?.takeIf { it.isNotEmpty() } ?: return null
        val pageUrl = obj.str("html_url")
            ?: obj.str("pageUrl")
            ?: obj.str("releaseUrl")
            ?: fallbackPageUrl(sourceUrl)
        val title = obj.str("name")?.takeIf { it.isNotBlank() } ?: "VitaSync $resolvedVersion"
        val notes = (obj.str("body") ?: obj.str("notes") ?: obj.str("changelog") ?: "").trim()
        val published = obj.str("published_at") ?: obj.str("publishedAt")

        return ReleaseInfo(
            version = resolvedVersion,
            versionCode = versionCode,
            apkUrl = apkUrl?.let { resolveRelativeUrl(sourceUrl, it) },
            pageUrl = pageUrl,
            title = title,
            notes = notes,
            sizeBytes = sizeBytes,
            publishedAt = published,
        )
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonElement)?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.takeIf { it.isNotBlank() }

    private fun resolveRelativeUrl(baseUrl: String, target: String): String {
        if (target.startsWith("http://", true) || target.startsWith("https://", true)) return target
        return runCatching { URI(baseUrl).resolve(target).toString() }.getOrElse { target }
    }

    /** Checks the configured feed/webpage URL on IO dispatcher and returns latest [ReleaseInfo] if found. */
    suspend fun checkForUpdate(
        sourceUrl: String,
        currentVersion: String,
        currentCode: Int,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val raw = sourceUrl.trim().ifBlank { DEFAULT_SOURCE_URL }
        if (raw.substringBefore('?').endsWith(".apk", ignoreCase = true)) {
            val ver = versionTokenRegex.find(raw)?.groupValues?.getOrNull(1)?.let(::cleanVersion) ?: currentVersion
            val info = ReleaseInfo(version = ver, apkUrl = raw, pageUrl = raw, title = "VitaSync $ver")
            return@withContext if (isNewerVersion(currentVersion, ver, currentCode, null)) {
                UpdateCheckResult.UpdateFound(info)
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        }

        val feedUrl = normalizeFeedUrl(raw)
        val fallback = fallbackPageUrl(raw)
        runCatching {
            val conn = openFollowingRedirects(
                feedUrl,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json, application/json, text/html",
                    "User-Agent" to "VitaSync-Android/$currentVersion",
                ),
            )
            val code = conn.responseCode
            val body = try {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.use { it.readText() } ?: ""
            } finally {
                conn.disconnect()
            }
            if (code !in 200..299) {
                error("Server returned HTTP $code")
            }
            val parsed = parseReleasePayload(body, feedUrl)
                ?: error("Could not read release version details from $fallback")
            if (isNewerVersion(currentVersion, parsed.version, currentCode, parsed.versionCode)) {
                UpdateCheckResult.UpdateFound(parsed)
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        }.getOrElse { err ->
            UpdateCheckResult.Failed(err.message ?: "Could not reach update source", fallback)
        }
    }

    /** Downloads the release APK with live byte/fraction callbacks into cache `updates/Kairo-update.apk`. */
    suspend fun downloadApk(
        context: Context,
        info: ReleaseInfo,
        currentVersion: String,
        onProgress: (Float, Long, Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: return@withContext Result.failure(IllegalStateException("No APK download link in release"))
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val part = File(dir, "VitaSync-update.apk.part")
            val dest = File(dir, "VitaSync-${cleanVersion(info.version)}.apk")
            // Keep cache tidy
            dir.listFiles()?.forEach { if (it != part) runCatching { it.delete() } }
            if (part.exists()) part.delete()

            val conn = openFollowingRedirects(
                url,
                headers = mapOf("User-Agent" to "VitaSync-Android/$currentVersion"),
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("Download failed (HTTP $code)")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: (info.sizeBytes ?: -1L)
                var readTotal = 0L
                val buf = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    part.outputStream().use { out ->
                        var lastEmit = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            readTotal += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 120L || (total > 0 && readTotal >= total)) {
                                lastEmit = now
                                val frac = if (total > 0) (readTotal.toFloat() / total).coerceIn(0f, 1f) else 0f
                                onProgress(frac, readTotal, total)
                            }
                        }
                    }
                }
                if (readTotal < 64 * 1024L) {
                    part.delete()
                    error("Downloaded file is smaller than an Android APK")
                }
                if (!part.renameTo(dest)) {
                    part.copyTo(dest, overwrite = true)
                    part.delete()
                }
                onProgress(1f, readTotal, total)
                dest
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openFollowingRedirects(initialUrl: String, headers: Map<String, String>): HttpURLConnection {
        var current = initialUrl
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 25_000
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val status = conn.responseCode
            if (status in listOf(HttpURLConnection.HTTP_MOVED_PERM, HttpURLConnection.HTTP_MOVED_TEMP, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) error("Redirect missing Location header")
                current = resolveRelativeUrl(current, loc)
            } else {
                return conn
            }
        }
        error("Too many redirects")
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.packageManager.canRequestPackageInstalls()
        else true

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkFile)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openExternalUrl(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

sealed interface UpdateCheckResult {
    data class UpdateFound(val info: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val version: String) : UpdateCheckResult
    data class Failed(val message: String, val fallbackUrl: String) : UpdateCheckResult
}
