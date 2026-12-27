package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CommunityGame(val id: String, val title: String, val system: String, val reports: Int)
data class CommunityReport(
    val id: String, val device: String, val gpu: String, val emulator: String,
    val performance: String, val notes: String, val date: String, val author: String,
    val fields: Map<String, String> = emptyMap(),
) {
    val url: String get() = "https://www.emuready.com/listings/$id"
    val driver: String get() = fields.entries.firstOrNull { it.key.contains("driver", true) }?.value.orEmpty()
}

/** Uses only EmuReady's documented public integration endpoints. No account tokens. */
class EmuReadyClient {
    fun search(query: String): List<CommunityGame> {
        val json = get("games.get", JSONObject().put("search", query.trim().take(100)).put("limit", 20))
        return objects(json.optJSONArray("games")).filter { !it.optBoolean("isErotic") }.map {
            CommunityGame(it.getString("id"), it.getString("title"), it.optJSONObject("system")?.optString("name").orEmpty(), it.optJSONObject("_count")?.optInt("listings") ?: 0)
        }.distinctBy { it.id }
    }

    data class Page(val rows:List<CommunityReport>, val total:Int, val more:Boolean)
    fun reports(gameId: String, page:Int = 1): Page {
        val data = get("listings.get", JSONObject().put("gameIds", JSONArray().put(gameId)).put("page",page).put("limit",50))
        val meta = data.getJSONObject("pagination")
        val approved = objects(data.getJSONArray("listings")).filter { it.optString("status") == "APPROVED" }
        return Page(readReports(approved, ::chipCatalog).distinctBy { it.id },
            meta.getInt("total"), meta.optBoolean("hasNextPage"))
    }

    fun detail(id: String): CommunityReport {
        val listing = get("listings.byId", JSONObject().put("id", id))
        return readReports(listOf(listing), ::chipCatalog).single()
    }

    // One shared public lookup, cached like the report pages. No device identifier is sent.
    private fun chipCatalog() = get("socs.get", JSONObject().put("limit", 500))

    private fun get(route: String, input: JSONObject): JSONObject {
        val key = route + input.toString()
        synchronized(cache) { cache[key]?.takeIf { System.currentTimeMillis() - it.first < 15 * 60 * 1000 }?.let { return JSONObject(it.second) } }
        val encoded = URLEncoder.encode(JSONObject().put("json", input).toString(), "UTF-8")
        val connection = URL("https://www.emuready.com/api/mobile/trpc/$route?input=$encoded").openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("User-Agent", "DriverDriver/0.9 (https://github.com/chosen-man/driver-driver)")
        connection.setRequestProperty("Accept", "application/json")
        return try {
            check(connection.responseCode in 200..299) { "EmuReady is unavailable (HTTP ${connection.responseCode}). Try again later or open EmuReady." }
            val data = JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getJSONObject("result").getJSONObject("data")
            val json = data.optJSONObject("json") ?: data
            synchronized(cache) {
                if (cache.size >= 40) cache.remove(cache.keys.first())
                cache[key] = System.currentTimeMillis() to json.toString()
            }
            json
        } finally { connection.disconnect() }
    }

    companion object {
        private val cache = linkedMapOf<String, Pair<Long, String>>()
        private fun objects(array: JSONArray?): List<JSONObject> = if (array == null) emptyList() else (0 until array.length()).map { array.getJSONObject(it) }
        private fun JSONObject.text(key: String) = optString(key).takeUnless { it == "null" }.orEmpty()
        // EmuReady may omit gpuModel from a listing even when its SoC has a known GPU.
        // Match only an exact catalog ID. A failed lookup must not hide the game reports.
        internal fun readReports(listings: List<JSONObject>, catalog: () -> JSONObject): List<CommunityReport> {
            val rows = listings.map(::parseReport)
            val ids = listings.map { it.optJSONObject("device")?.optJSONObject("soc")?.text("id").orEmpty() }
            if (rows.indices.none { rows[it].gpu.isBlank() && ids[it].isNotBlank() }) return rows
            val models = try {
                objects(catalog().optJSONArray("socs")).filter { it.text("id").isNotBlank() }
                    .associate { it.text("id") to it.text("gpuModel").trim() }
            } catch (cancelled: java.util.concurrent.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return rows
            }
            return rows.mapIndexed { index, row ->
                if (row.gpu.isNotBlank()) row else row.copy(gpu = models[ids[index]].orEmpty())
            }
        }

        fun parseReport(json: JSONObject): CommunityReport {
            val device = json.optJSONObject("device") ?: JSONObject()
            val fields = objects(json.optJSONArray("customFieldValues")).associate {
                val definition = it.optJSONObject("customFieldDefinition") ?: JSONObject()
                definition.text("label").ifBlank { definition.text("name") } to it.text("value")
            }.filterKeys { it.isNotBlank() }
            return CommunityReport(json.getString("id"),
                listOf(device.optJSONObject("brand")?.text("name").orEmpty(), device.text("modelName")).filter { it.isNotBlank() }.joinToString(" "),
                device.optJSONObject("soc")?.text("gpuModel").orEmpty(), json.optJSONObject("emulator")?.text("name").orEmpty(),
                json.optJSONObject("performance")?.text("label").orEmpty(), json.text("notes"), json.text("createdAt"),
                json.optJSONObject("author")?.text("name").orEmpty(), fields)
        }

        fun matchingAssets(driver: String, releases: List<DriverRelease>): List<Pair<DriverRelease, DriverAsset>> {
            if (driver.isBlank()) return emptyList()
            // Only an explicit archive filename is eligible. Never guess from version numbers.
            val filenames = driver.split("|||").map { it.trim() }.filter { DriverCatalog.isDriverAsset(it) }.toSet()
            val candidates = releases.flatMap { release -> release.assets.filter { it.name in filenames }.map { release to it } }
            val creator = driver.substringAfter("[","").substringBefore("]").trim()
            fun normalized(s:String) = s.lowercase().filter { it.isLetterOrDigit() }
            val named = candidates.filter {
                val name = normalized(it.first.sourceName)
                (name.isNotEmpty() && normalized(creator) in setOf(name,name+"turnip")) ||
                    creator.equals(it.first.sourceRepo.substringBefore('/'),true)
            }
            return (if (creator.isEmpty()) candidates else named).singleOrNull()?.let { listOf(it) }.orEmpty()
        }
    }
}
