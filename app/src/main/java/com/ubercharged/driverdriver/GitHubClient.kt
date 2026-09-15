package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL

class GitHubClient(private val accessToken: String? = null, context: android.content.Context? = null) {
    private val cache = context?.applicationContext?.getSharedPreferences("catalog_cache", android.content.Context.MODE_PRIVATE)
    private val staleResponses = mutableListOf<String>()
    private var cachedOnly = false
    data class Response(val body: String, val rateLimitRemaining: Int?)

    fun loadSavedCatalog(sources: List<DriverSource>): CatalogSnapshot {
        cachedOnly = true
        return try { loadCatalog(sources) } finally { cachedOnly = false }
    }

    fun loadCatalog(sources: List<DriverSource>): CatalogSnapshot {
        var remaining: Int? = null
        val hydrated = mutableListOf<DriverSource>()
        val releases = mutableListOf<DriverRelease>()
        val failures = mutableMapOf<String, String>()

        sources.forEach { source ->
            var hydratedSource = source
            staleResponses.clear()
            try {
                val repoResponse = get("https://api.github.com/repos/${source.repo}")
                remaining = repoResponse.rateLimitRemaining ?: remaining
                val repoJson = JSONObject(repoResponse.body)
                val actualName = repoJson.optJSONObject("owner")?.optString("login")
                    ?.ifBlank { source.displayName } ?: source.displayName
                val sourceWithStars = source.copy(
                    displayName = if (source.custom) actualName else source.displayName,
                    description = repoJson.optString("description").ifBlank { source.description },
                    stars = repoJson.optInt("stargazers_count"),
                )
                hydratedSource = sourceWithStars

                val releaseResponse = get("https://api.github.com/repos/${source.repo}/releases?per_page=6")
                remaining = releaseResponse.rateLimitRemaining ?: remaining
                releases += parseReleases(sourceWithStars, JSONArray(releaseResponse.body))
                if (staleResponses.isNotEmpty()) failures[source.repo] = "Showing saved releases: ${staleResponses.first()}"
            } catch (error: Exception) {
                failures[source.repo] = error.message ?: "Could not load releases"
            }
            hydrated += hydratedSource
        }

        return CatalogSnapshot(
            sources = hydrated.sortedByDescending { it.stars },
            releases = releases.sortedByDescending { it.publishedAt },
            rateLimitRemaining = remaining,
            failures = failures,
        )
    }

    fun loadLatestAssets(repo: String): List<DriverAsset> {
        val response = get("https://api.github.com/repos/$repo/releases/latest")
        return parseAssets(JSONObject(response.body).optJSONArray("assets") ?: JSONArray())
    }

    fun openDownload(url: String): Pair<HttpURLConnection, BufferedInputStream> {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/octet-stream")
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            error("Download failed with HTTP $code")
        }
        return connection to BufferedInputStream(connection.inputStream)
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
                    title = item.optString("name").ifBlank { item.optString("tag_name") },
                    publishedAt = item.optString("published_at"),
                    htmlUrl = item.optString("html_url"),
                    prerelease = item.optBoolean("prerelease"),
                    assets = assets,
                    notes = item.optString("body").take(24000),
                )
            )
        }
    }

    private fun parseAssets(json: JSONArray): List<DriverAsset> = buildList {
        for (index in 0 until json.length()) {
            val asset = json.getJSONObject(index)
            val name = asset.optString("name")
            if (!DriverCatalog.isDriverAsset(name)) continue
            add(
                DriverAsset(
                    id = asset.optLong("id"),
                    name = name,
                    downloadUrl = asset.optString("browser_download_url"),
                    sizeBytes = asset.optLong("size"),
                    downloadCount = asset.optInt("download_count"),
                )
            )
        }
    }

    private fun get(url: String): Response {
        if (cachedOnly) return Response(cache?.getString("body:$url", null) ?: error("Not cached"), null)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
            cache?.getString("etag:$url", null)?.let { setRequestProperty("If-None-Match", it) }
            accessToken?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        return try {
            val code = connection.responseCode
            if (code == 304) {
                val saved = cache?.getString("body:$url", null) ?: error("Saved response missing; refresh again")
                return Response(saved, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
            }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error(when (code) {
                401 -> "GitHub sign-in expired. Sign out and sign in again."
                403, 429 -> "GitHub request limit or access restriction. Try later or sign in."
                404 -> "Repository or release not found. Check the source address."
                else -> "GitHub returned HTTP $code"
            })
            cache?.edit()?.putString("body:$url", body)
                ?.putString("etag:$url", connection.getHeaderField("ETag"))?.apply()
            Response(body, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
        } catch (error: Exception) {
            val saved = cache?.getString("body:$url", null) ?: throw error
            staleResponses += error.message ?: "Network unavailable"
            Response(saved, null)
        } finally {
            connection.disconnect()
        }
    }

    companion object { private const val USER_AGENT = "DriverDriver-Android/0.8" }
}
