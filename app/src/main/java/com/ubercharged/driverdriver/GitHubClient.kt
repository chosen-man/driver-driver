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

class GitHubClient internal constructor(
    private val accessToken: String?, context: android.content.Context?,
    private val openApi: (String) -> HttpURLConnection,
) {
    constructor(accessToken: String? = null, context: android.content.Context? = null) :
        this(accessToken, context, { URL(it).openConnection() as HttpURLConnection })

    private val auth = context?.let { GitHubAuthStore(it.applicationContext) }
    private val quota = GitHubQuota(context)
    @Volatile var sessionExpired = false
        private set
    private val cache = context?.applicationContext?.getSharedPreferences("catalog_cache", android.content.Context.MODE_PRIVATE)
    var depth = 1
    var allowStale = true
    private var cachedOnly = false
    var loadMetadata = true
    private data class Response<T>(val data: T, val rateLimitRemaining: Int?)
    private data class SourceResult(
        val source: DriverSource,
        val releases: List<DriverRelease>,
        val rateLimitRemaining: Int?,
        val failure: Problem?,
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
        val active = sources.filterNot { DriverCatalog.retired(it.repo) }
        if (active.isEmpty()) return CatalogSnapshot()
        val executor = Executors.newFixedThreadPool(minOf(MAX_PARALLEL_SOURCES, active.size).coerceAtLeast(1))
        val results = try {
            executor.invokeAll(active.map { source ->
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
        if (source.repo == DriverCatalog.DROID) {
            val page = DroidDeckFeed.load(cache, cachedOnly, allowStale)
            return SourceResult(source, page.releases, null, page.failures[source.repo])
        }
        var remaining: Int? = null
        var hydrated = source
        val staleResponses = mutableListOf<Problem>()
        val releases = mutableListOf<DriverRelease>()
        var failure: Problem? = null
        try {
            val repoUrl = "https://api.github.com/repos/${source.repo}"
            // Prioritize driver data over optional star counts and descriptions, including
            // when the caller only has one request left. Old profile data is cosmetic.
            val releaseResponse = get("$repoUrl/releases?per_page=${6 * depth}", staleResponses) {
                parseReleases(hydrated, JSONArray(it))
            }
            remaining = releaseResponse.rateLimitRemaining ?: remaining
            releases += releaseResponse.data
            if (releases.none { !it.prerelease }) {
                try {
                    val stable = get("$repoUrl/releases/latest", staleResponses) {
                        parseReleases(hydrated, JSONArray().put(JSONObject(it)))
                    }
                    remaining = stable.rateLimitRemaining ?: remaining
                    releases += stable.data
                } catch (e: Exception) {
                    if (cachedOnly) staleResponses += Problem(msg(R.string.needs_refresh))
                    else if (e !is GitHubFailure || !e.noLatestRelease) throw e
                }
            }
            if (loadMetadata) {
                try {
                    val meta = get(repoUrl, if (cachedOnly) staleResponses else mutableListOf(),
                        reuseMetadata = true, parse = ::JSONObject)
                    remaining = meta.rateLimitRemaining ?: remaining
                    val repo = meta.data
                    val owner = repo.optJSONObject("owner")?.optString("login")?.takeIf { it.isNotBlank() }
                    hydrated = source.copy(
                        displayName = if (source.custom) owner ?: source.displayName else source.displayName,
                        description = repo.optString("description").takeUnless { repo.isNull("description") || it.isBlank() }
                            ?: source.description,
                        stars = repo.optInt("stargazers_count", source.stars),
                    )
                } catch (_: Exception) {
                    // Profile data is cosmetic. A missing profile must never hide usable releases.
                    if (cachedOnly) staleResponses += Problem(msg(R.string.needs_refresh))
                }
            }

            if (staleResponses.isNotEmpty()) {
                failure = staleResponses.first()
            }
        } catch (error: Exception) {
            failure = error.catalogProblem()
        }
        val distinct = releases.distinctBy { it.tag }
        return SourceResult(hydrated, if (source.displayName == hydrated.displayName) distinct else
            distinct.map { it.copy(sourceName = hydrated.displayName) }, remaining, failure)
    }

    fun release(repo:String, tag:String):DriverRelease {
        if (DriverCatalog.retired(repo)) fail(msg(R.string.archived_summary))
        require(DriverCatalog.isValidRepo(repo) && tag.matches(Regex("[a-zA-Z0-9_.+-]{1,160}")))
        val response = get("https://api.github.com/repos/$repo/releases/tags/$tag", parse = ::JSONObject)
        return parseReleases(DriverSource(repo,repo.substringBefore('/'),""),JSONArray().put(response.data)).singleOrNull()
            ?: fail(msg(R.string.no_archive))
    }

    private fun assetApi(asset: DriverAsset): String {
        val repo = asset.repository() ?: fail(msg(R.string.source_mismatch))
        if (DriverCatalog.retired(repo)) fail(msg(R.string.archived_summary))
        require(DriverCatalog.isValidRepo(repo) && asset.id > 0)
        return "https://api.github.com/repos/$repo/releases/assets/${asset.id}"
    }

    fun resolve(asset: DriverAsset): DriverAsset {
        if (asset.repository() == DriverCatalog.DROID) return DroidDeckFeed.resolve(asset)
        val result = parseAssets(JSONArray().put(get(assetApi(asset), parse = ::JSONObject).data)).singleOrNull()
        if (result == null || result.archiveKey != asset.archiveKey || result.name != asset.name)
            fail(msg(R.string.archive_changed))
        return result
    }

    internal fun openDownload(asset: DriverAsset): java.io.InputStream {
        // Without a published checksum, request the immutable asset ID, never a reused tag URL.
        val repo = asset.repository() ?: fail(msg(R.string.source_mismatch))
        if (DriverCatalog.retired(repo)) fail(msg(R.string.archived_summary))
        val byId = asset.sha256 == null
        if (byId) quota.until(false)?.let { throw GitHubFailure(429, asset = true, reset = it) }
        val url = if (byId) assetApi(asset) else asset.downloadUrl
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = repo != DriverCatalog.DROID
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = connection.responseCode
            val reset = if (byId) quota.observe(connection, code, signed = false) else null
            if (code != 200 && repo == DriverCatalog.DROID) fail(msg(R.string.download_http, code))
            if (code != 200) throw GitHubFailure(code, asset = true, reset = reset)
            return object : BufferedInputStream(connection.inputStream) {
                override fun close() {
                    try { super.close() } finally { connection.disconnect() }
                }
            }
        } catch (failure: Exception) {
            connection.disconnect()
            throw failure
        }
    }

    private fun parseReleases(source: DriverSource, json: JSONArray): List<DriverRelease> = buildList {
        for (index in 0 until json.length()) {
            val item = json.optJSONObject(index) ?: continue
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
            val asset = json.optJSONObject(index) ?: continue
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

    private fun <T> get(
        url: String,
        staleResponses: MutableList<Problem> = mutableListOf(),
        token: String? = accessToken?.takeUnless { sessionExpired || it.isBlank() },
        reuseMetadata: Boolean = false,
        revalidate: Boolean = true,
        parse: (String) -> T,
    ): Response<T> {
        val store = cache?.takeIf { cacheable(url) }
        fun discard() {
            store?.edit { remove("body:$url"); remove("etag:$url"); remove("time:$url") }
        }
        fun saved(): T? {
            val body = store?.getString("body:$url", null) ?: return null
            return try {
                parse(body)
            } catch (_: Exception) {
                discard()
                null
            }
        }
        if (cachedOnly || reuseMetadata) {
            val age = System.currentTimeMillis() - (store?.getLong("time:$url", 0) ?: 0)
            if (cachedOnly) {
                val value = saved() ?: error("Not cached")
                // A recent successful check can belong to a different set of creators.
                val ttl = if (reuseMetadata) METADATA_TTL else STARTUP_TTL
                if (age !in 0L until ttl) staleResponses += Problem(msg(R.string.needs_refresh))
                return Response(value, null)
            }
            if (age in 0L until METADATA_TTL) saved()?.let { return Response(it, null) }
        }
        fun fallback(error: Exception): Response<T> {
            // A fresh releases list followed by /latest returning 404 confirms that
            // no stable release remains. An offline list cannot establish that.
            if (error is GitHubFailure && error.noLatestRelease && staleResponses.isEmpty() &&
                !reuseMetadata && url.endsWith("/releases/latest")) {
                discard()
                throw error
            }
            if (!allowStale) throw error
            val cached = saved() ?: throw error
            staleResponses += error.catalogProblem()
            return Response(cached, null)
        }
        quota.until(token != null)?.let {
            return fallback(GitHubFailure(429, asset = "/releases/assets/" in url, reset = it))
        }
        val etag = if (revalidate && store?.contains("body:$url") == true) store.getString("etag:$url", null) else null
        val connection = openApi(url).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
            etag?.let { setRequestProperty("If-None-Match", it) }
            token?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        return try {
            val code = connection.responseCode
            val reset = quota.observe(connection, code, token != null)
            if (retryAsGuest(code, token != null)) {
                sessionExpired = true
                auth?.expireIfCurrent(requireNotNull(token))
                connection.disconnect()
                return get(url, staleResponses, token = null, reuseMetadata = reuseMetadata, revalidate = revalidate, parse = parse)
            }
            if (code == 304) {
                val cached = saved()
                if (cached == null) {
                    // A 304 has no body. Repair a missing or malformed cache once without
                    // If-None-Match. Never retry an unconditional 304 or bypass quota.
                    if (etag == null) fail(msg(R.string.needs_refresh))
                    connection.disconnect()
                    return get(url, staleResponses, token, reuseMetadata, revalidate = false, parse = parse)
                }
                store?.edit { putLong("time:$url", System.currentTimeMillis()) }
                return Response(cached, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
            }
            if (code !in 200..299) {
                throw GitHubFailure(code, asset = "/releases/assets/" in url, reset = reset)
            }
            val body = connection.inputStream.readApiText(if (store == null) 6 * 1024 * 1024 else 2 * 1024 * 1024)
            val parsed = parse(body)
            // Keep the normal six-release feed for offline launches. History pages
            // overlap one another and can be many megabytes in a preferences file.
            if (body.length > 1024 * 1024) {
                discard()
            } else if (store != null) {
                store.edit {
                    putString("body:$url", body)
                    putLong("time:$url", System.currentTimeMillis())
                    putString("etag:$url", connection.getHeaderField("ETag"))
                }
            }
            Response(parsed, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
        } catch (error: Exception) {
            fallback(error)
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

        internal fun cacheable(url: String) = !url.contains("/releases/assets/") && !url.contains("/releases/tags/") &&
            (!url.contains("/releases?per_page=") || url.endsWith("/releases?per_page=6"))

        private const val USER_AGENT = "DriverDriver-Android/" + BuildConfig.VERSION_NAME
        private const val MAX_PARALLEL_SOURCES = 4
    }
}
