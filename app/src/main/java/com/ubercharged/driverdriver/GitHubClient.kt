package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL

class GitHubClient(private val accessToken: String? = null) {
    data class Response(val body: String, val rateLimitRemaining: Int?)

    fun loadCatalog(sources: List<DriverSource>): CatalogSnapshot {
        var remaining: Int? = null
        val hydrated = mutableListOf<DriverSource>()
        val releases = mutableListOf<DriverRelease>()

        sources.forEach { source ->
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
                hydrated += sourceWithStars

                val releaseResponse = get("https://api.github.com/repos/${source.repo}/releases?per_page=6")
                remaining = releaseResponse.rateLimitRemaining ?: remaining
                releases += parseReleases(sourceWithStars, JSONArray(releaseResponse.body))
            } catch (_: Exception) {
                hydrated += source
            }
        }

        return CatalogSnapshot(
            sources = hydrated.sortedByDescending { it.stars },
            releases = releases.sortedByDescending { it.publishedAt },
            rateLimitRemaining = remaining,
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
            accessToken?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        if (connection.responseCode !in 200..299) {
            connection.disconnect()
            error("Download failed with HTTP ${connection.responseCode}")
        }
        return connection to BufferedInputStream(connection.inputStream)
    }

    private fun parseReleases(source: DriverSource, json: JSONArray): List<DriverRelease> = buildList {
        for (index in 0 until json.length()) {
            val item = json.getJSONObject(index)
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
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
            accessToken?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("GitHub returned HTTP $code")
            Response(body, connection.getHeaderField("X-RateLimit-Remaining")?.toIntOrNull())
        } finally {
            connection.disconnect()
        }
    }

    companion object { private const val USER_AGENT = "DriverDriver-Android/0.1" }
}
