package com.ubercharged.driverdriver

import android.content.SharedPreferences
import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/** The one supported GitLab project. No GitHub credentials, quota or caller-supplied hosts. */
internal object DroidDeckFeed {
    const val PROJECT = "https://gitlab.com/droiddeck/Drivers"
    const val PAGE = "$PROJECT/-/releases"
    private const val API = "https://gitlab.com/api/v4/projects/90847668"
    private const val FILES = "$API/packages/generic/release-files"
    private const val CACHE = "droiddeck-v1"
    private val version = Regex("""DD-Turnip-v(\d{1,5}\.\d{1,5}\.\d{1,5})""")
    private fun name(tag: String) = version.matchEntire(tag)?.let { "DD-Turnip-Emu-v" + it.groupValues[1] + ".zip" }

    fun tagFor(asset: DriverAsset): String? {
        val tag = asset.downloadUrl.substringBeforeLast('/').substringAfterLast('/')
        return tag.takeIf {
            asset.id > 0 && asset.sizeBytes in 1L..(128L shl 20) && asset.sha256 != null &&
                DownloadPolicy.validDigest(asset) && name(tag) == asset.name &&
                asset.downloadUrl == "$FILES/$tag/" + asset.name
        }
    }

    private fun request(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "DriverDriver-Android/" + BuildConfig.VERSION_NAME)
            setRequestProperty("Accept-Encoding", "identity")
        }

    private fun read(path: String): String {
        val connection = request("$API/releases$path", "GET")
        try {
            if (connection.responseCode != 200) fail(msg(R.string.load_release_failure))
            return connection.inputStream.use { it.readApiText(512 * 1024) }
        } finally {
            connection.disconnect()
        }
    }

    private fun metadata(url: String): Pair<Long, String> {
        val connection = request(url, "HEAD")
        try {
            if (connection.responseCode != 200) fail(msg(R.string.file_unavailable))
            return connection.contentLengthLong to connection.getHeaderField("X-Checksum-Sha256").orEmpty()
        } finally {
            connection.disconnect()
        }
    }

    // Ignore the combined Linux/Android bundle, sources, checksums, future tags and external links.
    // Reconstruct the exact project path before making even a HEAD request.
    internal fun parse(row: JSONObject, inspect: (String) -> Pair<Long, String>): DriverRelease? {
        if (row.optBoolean("upcoming_release", true)) return null
        val tag = row.optString("tag_name")
        val filename = name(tag) ?: return null
        val url = "$FILES/$tag/$filename"
        val links = row.optJSONObject("assets")?.optJSONArray("links") ?: return null
        val link = (0 until links.length()).mapNotNull { links.optJSONObject(it) }
            .singleOrNull { it.optString("name") == filename } ?: return null
        if (link.optString("url") != url || link.optLong("id") <= 0 || link.optString("link_type") != "package") return null
        val published = Instant.parse(row.getString("released_at")).toString()
        val (size, digest) = inspect(url)
        val asset = DriverAsset(link.getLong("id"), filename, url, size, 0, digest.lowercase())
        if (tagFor(asset) == null) fail(msg(R.string.checksum_changed))
        return DriverRelease(DriverCatalog.DROID, "DroidDeck", tag, tag.replace('-', ' '), published,
            "$PAGE/$tag", false, listOf(asset), row.optString("description").take(4000))
    }

    fun resolve(asset: DriverAsset): DriverAsset {
        val tag = tagFor(asset) ?: fail(msg(R.string.source_mismatch))
        val current = parse(JSONObject(read("/$tag")), ::metadata)?.assets?.singleOrNull()
        if (current == null || current.archiveKey != asset.archiveKey) fail(msg(R.string.archive_changed))
        return current
    }

    // Verify each emulator link independently. A removed or broken historical ZIP cannot
    // suppress newer entries, and no partially validated row is ever offered or cached.
    internal fun page(
        array: JSONArray, verified: JSONArray? = null, inspect: (String) -> Pair<Long, String>,
    ): CatalogSnapshot {
        var failure: Problem? = null
        val releases = mutableListOf<DriverRelease>()
        for (i in 0 until minOf(array.length(), 6)) {
            try {
                val row = array.getJSONObject(i)
                val release = parse(row, inspect) ?: continue
                val asset = release.assets.single()
                verified?.put(row.put("size", asset.sizeBytes).put("digest", asset.sha256))
                releases += release
            } catch (cancelled: java.util.concurrent.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val problem = error.catalogProblem()
                if (failure == null || problem.retryable) failure = problem
            }
        }
        val issue = when {
            releases.isEmpty() -> failure ?: Problem(msg(R.string.no_archive))
            failure != null -> Problem(msg(R.string.files_unverified), failure.retryable)
            else -> null
        }
        // A failed historical HEAD request should not hide a fresh update notification.
        // Compare all timestamps as instants, including rejected rows. Missing, tied or
        // unparseable dates cannot prove which release is newest.
        val newest = if (failure != null && releases.isNotEmpty() && array.length() <= 6) {
            runCatching {
                val dates = List(array.length()) { Instant.parse(array.getJSONObject(it).getString("released_at")) }
                val latest = dates.maxOrNull()
                latest?.takeIf { time -> dates.count { it == time } == 1 }
            }.getOrNull()
        } else null
        val checked = releases.distinctBy { it.tag }.map { release ->
            if (newest != null && Instant.parse(release.publishedAt) == newest)
                release.copy(newestOnPartialPage = true) else release
        }
        return CatalogSnapshot(releases = checked,
            failures = issue?.let { mapOf(DriverCatalog.DROID to it) }.orEmpty())
    }

    fun load(cache: SharedPreferences?, savedOnly: Boolean, allowStale: Boolean): CatalogSnapshot {
        val key = DriverCatalog.DROID
        fun saved(issue: Problem? = null): CatalogSnapshot {
            val array = runCatching { JSONArray(cache?.getString(CACHE, null) ?: "[]") }.getOrNull()
            val rows = mutableListOf<DriverRelease>()
            var invalid = false
            if (array != null) for (i in 0 until minOf(array.length(), 6)) {
                val parsed = runCatching {
                    val row = array.getJSONObject(i)
                    parse(row) { row.getLong("size") to row.getString("digest") }
                }.getOrNull()
                if (parsed == null) invalid = true else rows += parsed
            }
            val age = System.currentTimeMillis() - (cache?.getLong("$CACHE-time", 0) ?: 0L)
            val failure = issue ?: if (invalid || rows.isEmpty() || age !in 0L until 300_000L) Problem(msg(R.string.needs_refresh)) else null
            return CatalogSnapshot(releases = rows.distinctBy { it.tag }, failures = failure?.let { mapOf(key to it) }.orEmpty())
        }
        if (savedOnly) return saved()
        return try {
            // Limit HEAD requests even when loading older GitHub pages.
            val array = JSONArray(read("?per_page=6"))
            val verified = JSONArray()
            val result = page(array, verified, ::metadata)
            if (result.releases.isEmpty()) return if (allowStale) saved(result.failures[key]) else result
            cache?.edit {
                putString(CACHE, verified.toString())
                // An interrupted page is useful offline but never qualifies as a complete check.
                putLong("$CACHE-time", if (result.failures.isEmpty()) System.currentTimeMillis() else 0L)
            }
            result
        } catch (cancelled: java.util.concurrent.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val problem = error.catalogProblem()
            if (allowStale) saved(problem) else CatalogSnapshot(failures = mapOf(key to problem))
        }
    }
}
