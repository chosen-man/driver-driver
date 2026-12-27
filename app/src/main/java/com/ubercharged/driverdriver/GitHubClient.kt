package com.ubercharged.driverdriver

import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class GitHubClient(private val accessToken: String? = null, context: android.content.Context? = null) {
    private val cache = context?.applicationContext?.getSharedPreferences("catalog_cache", android.content.Context.MODE_PRIVATE)
    var depth = 1
    var allowStale = true
    private var cachedOnly = false
    var loadMetadata = true
    data class Response(val body: String, val rateLimitRemaining: Int?)
    private data class SourceResult(
        val source: DriverSource,
        val releases: List<DriverRelease>,
        val rateLimitRemaining: Int?,
        val failure: String?,
    )

    fun loadSavedCatalog(sources: List<DriverSource>): CatalogSnapshot {
        cachedOnly = true
        return try { loadCatalog(sources) } finally { cachedOnly = false }
    }

    // Only used on launch. Manual refresh, sign-in changes and workers always go online.
    internal fun canReuseSavedCatalog(
        saved: CatalogSnapshot,
        lastCatalogCheck: String?,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (depth != 1 || saved.releases.isEmpty() || saved.failures.isNotEmpty()) return false
        val checked = lastCatalogCheck?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return false
        return isRecent(checked, now)
    }

    fun loadCatalog(sources: List<DriverSource>): CatalogSnapshot {
        // Old versions saved a new copy of the feed for every page size.
        if (cache != null && !cache.getBoolean("trimmed_history", false)) {
            val obsolete = cache.all.keys.filter(::obsoleteHistoryKey)
            cache.edit {
                obsolete.forEach { remove(it) }
                putBoolean("trimmed_history", true)
            }
        }
        if (sources.isEmpty()) return CatalogSnapshot()
        val executor = Executors.newFixedThreadPool(minOf(MAX_PARALLEL_SOURCES, sources.size).coerceAtLeast(1))
        val results = try {
            executor.invokeAll(sources.map { source ->
                Callable { loadSource(source) }
            }).map { it.get() }
        } finally {
            executor.shutdownNow()
        }
        return CatalogSnapshot(
            sources = results.map { it.source }.sortedByDescending { it.stars },
            releases = results.flatMap { it.releases }.sortedByDescending { it.publishedAt },
            rateLimitRemaining = results.mapNotNull { it.rateLimitRemaining }.minOrNull(),
            failures = results.mapNotNull { result ->
                result.failure?.let { result.source.repo to it }
            }.toMap(),
        )
    }

    private fun loadSource(source: DriverSource): SourceResult {
        var remaining: Int? = null
        var hydrated = source
        val staleResponses = mutableListOf<String>()
        val releases = mutableListOf<DriverRelease>()
        var failure: String? = null
        try {
            val repoUrl="https://api.github.com/repos/${source.repo}"
            val body=cache?.getString("body:$repoUrl",null)
            val repoResponse = if (!loadMetadata) Response("{}", null)
                else if(body!=null && System.currentTimeMillis()-cache.getLong("time:$repoUrl",0) in 0L until METADATA_TTL) Response(body,null)
                else runCatching { get(repoUrl, staleResponses) }.getOrElse {
                    if (cachedOnly) staleResponses += "Missing creator information"
                    Response("{}",null)
                }
            remaining = repoResponse.rateLimitRemaining ?: remaining
            val repoJson = JSONObject(repoResponse.body)
            val actualName = repoJson.optJSONObject("owner")?.optString("login")
                ?.ifBlank { source.displayName } ?: source.displayName
            hydrated = source.copy(
                displayName = if (source.custom) actualName else source.displayName,
                description = repoJson.optString("description").ifBlank { source.description },
                stars = repoJson.optInt("stargazers_count"),
            )

            val releaseResponse = get(
                "https://api.github.com/repos/${source.repo}/releases?per_page=${6*depth}",
                staleResponses,
            )
            remaining = releaseResponse.rateLimitRemaining ?: remaining
            releases += parseReleases(hydrated, JSONArray(releaseResponse.body))
            if (releases.none { !it.prerelease }) {
                try {
                    val stable=get("https://api.github.com/repos/${source.repo}/releases/latest",staleResponses)
                    releases += parseReleases(hydrated, JSONArray().put(JSONObject(stable.body)))
                } catch (e: Exception) {
                    if (cachedOnly) staleResponses += "Stable release not cached"
                    else if (e.message?.startsWith("Repository or release") != true) throw e
                }
            }
            if (staleResponses.isNotEmpty()) {
                failure = "Showing saved releases: ${staleResponses.first()}"
            }
        } catch (error: Exception) {
            failure = error.message ?: "Could not load releases"
        }
        return SourceResult(hydrated, releases.distinctBy { it.tag }, remaining, failure)
    }

    fun release(repo:String, tag:String):DriverRelease {
        require(DriverCatalog.isValidRepo(repo) && tag.matches(Regex("[a-zA-Z0-9_.+-]{1,160}")))
        val response = get("https://api.github.com/repos/$repo/releases/tags/$tag")
        return parseReleases(DriverSource(repo,repo.substringBefore('/'),""),JSONArray().put(JSONObject(response.body))).singleOrNull()
            ?: error("No driver archive in this release")
    }

    private fun assetApi(asset: DriverAsset): String {
        val path=java.net.URI(asset.downloadUrl).path.split('/')
        val repo=path[1]+"/"+path[2]
        require(DriverCatalog.isValidRepo(repo))
        return "https://api.github.com/repos/$repo/releases/assets/${asset.id}"
    }

    fun resolve(asset: DriverAsset): DriverAsset {
        val result = parseAssets(JSONArray().put(JSONObject(get(assetApi(asset)).body))).singleOrNull()
        check(result != null && result.archiveKey == asset.archiveKey && result.name == asset.name) {
            "Archive changed. Refresh and review this release."
        }
        return result
    }

    fun openDownload(asset: DriverAsset): Pair<HttpURLConnection, BufferedInputStream> {
        // Without a published checksum, request the immutable asset ID, never a reused tag URL.
        val url = if (asset.sha256 == null) assetApi(asset) else asset.downloadUrl
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = connection.responseCode
            check(code != 404) { "Original file unavailable. Refresh Drivers to review the latest release." }
            check(code == 200) { "Download failed with HTTP $code" }
            return connection to BufferedInputStream(connection.inputStream)
        } catch (failure: Exception) {
            connection.disconnect()
            throw failure
        }
    }

    private fun parseReleases(source: DriverSource, json: JSONArray): List<DriverRelease> = buildList {
        for (index in 0 until json.length()) {
            val item = json.getJSONObject(index)
            if (item.optBoolean("draft")) continue
            val assets = parseAssets(item.optJSONArray("assets") ?: JSONArray())
            if (assets.isEmpty()) continue
            add(
                DriverRelease(
                    sourceRepo = source.repo,
                    sourceName = source.displayName,
                    tag = item.optString("tag_name"),
                    title = item.optString("name").takeUnless { item.isNull("name") }.orEmpty().ifBlank { item.optString("tag_name") },
                    publishedAt = item.optString("published_at"),
                    htmlUrl = item.optString("html_url"),
                    prerelease = item.optBoolean("prerelease"),
                    assets = assets,
                    notes = if (item.isNull("body")) "" else item.optString("body").take(24000),
                )
            )
        }
    }

    private fun parseAssets(json: JSONArray): List<DriverAsset> = buildList {
        for (index in 0 until json.length()) {
            val asset = json.getJSONObject(index)
            val name = asset.optString("name")
            if (!DriverCatalog.isDriverAsset(name) || asset.optLong("size") <= 0 || asset.optLong("id") <= 0 ||
                asset.optString("state") != "uploaded" || !asset.optString("browser_download_url").startsWith("https://github.com/")) continue
            add(
                DriverAsset(
                    id = asset.optLong("id"),
                    name = name,
                    downloadUrl = asset.optString("browser_download_url"),
                    sizeBytes = asset.optLong("size"),
                    downloadCount = asset.optInt("download_count"),
                    sha256 = asset.optString("digest").takeIf { it.startsWith("sha256:") }
                        ?.removePrefix("sha256:"),
                )
            )
        }
    }

    private fun get(url: String, staleResponses: MutableList<String> = mutableListOf()): Response {
        val store = cache?.takeIf { cacheable(url) }
        if (cachedOnly) {
            val saved = store?.getString("body:$url", null) ?: error("Not cached")
            // A recent successful check can belong to a different set of creators.
            // Still render older rows immediately, but fetch fresh data before settling.
            if (!isRecent(store.getLong("time:$url", 0), System.currentTimeMillis())) {
                staleResponses += "Refresh needed"
            }
            return Response(saved, null)
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
            store?.getString("etag:$url", null)?.let { setRequestProperty("If-None-Match", it) }
            accessToken?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        return try {
            val code = connection.responseCode
            if (code == 304) {
                val saved = store?.getString("body:$url", null) ?: error("Saved response missing; refresh again")
                store.edit { putLong("time:$url", System.currentTimeMillis()) }
                return Response(saved, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
            }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error(when (code) {
                401 -> "GitHub sign-in expired. Sign out and sign in again."
                403, 429 -> "GitHub limit or access restriction. Try signing in." +
                    (connection.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()?.let {
                        " Quota resets at " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(it*1000))
                    } ?: "")
                404 -> if ("/releases/assets/" in url) "Original file unavailable. Refresh Drivers to review the latest release."
                    else "Repository or release not found. Check the source address."
                else -> "GitHub returned HTTP $code"
            })
            // Keep the normal six-release feed for offline launches. History pages
            // overlap one another and can be many megabytes in a preferences file.
            if (store != null) {
                store.edit {
                    putString("body:$url", body)
                    putLong("time:$url", System.currentTimeMillis())
                    putString("etag:$url", connection.getHeaderField("ETag"))
                }
            }
            Response(body, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
        } catch (error: Exception) {
            if (!allowStale) throw error
            val saved = store?.getString("body:$url", null) ?: throw error
            staleResponses += error.message ?: "Network unavailable"
            Response(saved, null)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val METADATA_TTL = TimeUnit.DAYS.toMillis(1)
        private val STARTUP_TTL = TimeUnit.MINUTES.toMillis(5)

        private fun isRecent(timestamp: Long, now: Long) =
            timestamp > 0 && now - timestamp in 0L until STARTUP_TTL

        internal fun obsoleteHistoryKey(key: String) =
            key.substringBefore(':') in setOf("time", "etag", "body") &&
                key.substringAfter(':').startsWith("https://api.github.com/repos/") &&
                key.substringAfterLast("/releases?per_page=", "").toIntOrNull()?.let { it > 6 } == true

        internal fun cacheable(url: String) = !url.contains("/releases?per_page=") ||
            url.endsWith("/releases?per_page=6")

        private const val USER_AGENT = "DriverDriver-Android/0.9"
        private const val MAX_PARALLEL_SOURCES = 4
    }
}
