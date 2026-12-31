package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val GAME_VERSION = "game_version"
private const val EMULATOR_VERSION = "emulator_version"
private const val DRIVER_VERSION = "dynamic_driver_version"
private val driverLabels = setOf("driver", "driver version", "gpu driver", "gpu driver version")

data class CommunityGame(val id: String, val title: String, val system: String, val reports: Int, val platform: String = "")
data class CommunityReport(
    val id: String, val device: String, val gpu: String, val emulator: String,
    val performance: String, val notes: String, val date: String, val author: String,
    val fields: Map<String, String> = emptyMap(),
    val gameTitle: String = "",
    // Null means omitted. An explicit invalid driver must not fall back to a summary or label.
    val reportedDriver: String? = null,
    val socId: String = "",
    val socName: String = "",
    val emulatorVersion: String = "",
    val gameVersion: String = "",
    // Retain the display label for each supplied setting, including invalid or blank values.
    // A sparse detail may omit a setting entirely or use a different language for its label.
    internal val settingLabels: Map<String, String> = emptyMap(),
) {
    val url: String get() = "https://www.emuready.com/listings/$id"
    val systemDriver: Boolean get() = driver.trim() == "Default System Driver"
    val driver: String get() = reportedDriver ?: fields.entries.singleOrNull {
        it.key.trim().lowercase() in driverLabels
    }?.value.orEmpty()
}

// Match a detected model, never a manually selected family or an unknown renderer.
internal fun reportGpuKey(label: String): String? {
    val profile = Hardware.identify(label, null, null)
    return profile.label.takeIf { profile.adrenoGeneration != null || profile.hasArmModel }
}

internal class ReportGroups(val all: List<CommunityReport>, val sameGpu: List<CommunityReport>, val identified: Boolean)

// A page often repeats the same few GPU names. Classify each label once after applying
// detail corrections. Keep the cache local so it goes away with the current page.
internal fun groupReports(
    summaries: List<CommunityReport>, details: Map<String, CommunityReport>, gpu: String,
): ReportGroups {
    val key = reportGpuKey(gpu)
    val known = mutableMapOf<String, Boolean>()
    val same = mutableListOf<CommunityReport>()
    val others = mutableListOf<CommunityReport>()
    for (row in summaries) {
        val detail = details[row.id]
        val report = detail?.takeIf { it.id == row.id }?.run {
            // A corrected device has its own evidence. Borrowing a previous GPU or driver here
            // could create an exact chip match that neither response actually contained.
            if (socId.isNotBlank() && row.socId.isNotBlank() && socId != row.socId) return@run this
            if (this.gpu.isNotBlank() && row.gpu.isNotBlank() && this.gpu != row.gpu &&
                (reportGpuKey(this.gpu) == null || reportGpuKey(this.gpu) != reportGpuKey(row.gpu))) return@run this
            val superseded = settingLabels.keys.mapNotNull { row.settingLabels[it] }
            fun version(key: String, detail: String, summary: String) =
                if (detail.isNotBlank() || key in settingLabels) detail else summary
            copy(
                device = device.ifBlank { row.device }, gpu = this.gpu.ifBlank { row.gpu },
                emulator = emulator.ifBlank { row.emulator }, performance = performance.ifBlank { row.performance },
                date = date.ifBlank { row.date }, author = author.ifBlank { row.author },
                notes = notes.ifBlank { row.notes }, gameTitle = gameTitle.ifBlank { row.gameTitle },
                reportedDriver = reportedDriver ?: row.reportedDriver,
                emulatorVersion = version(EMULATOR_VERSION, emulatorVersion, row.emulatorVersion),
                gameVersion = version(GAME_VERSION, gameVersion, row.gameVersion),
                socId = socId.ifBlank { row.socId }, socName = socName.ifBlank { row.socName },
                fields = (row.fields - superseded) + fields.filterValues { it.isNotBlank() },
                settingLabels = row.settingLabels + settingLabels,
            )
        } ?: row
        if (key != null && known.getOrPut(report.gpu) { reportGpuKey(report.gpu) == key }) same.add(report)
        else others.add(report)
    }
    same.sortByDescending { it.date }
    others.sortByDescending { it.date }
    val all = when {
        same.isEmpty() -> others
        others.isEmpty() -> same
        else -> same + others
    }
    return ReportGroups(all, same, key != null)
}

internal fun reportsForGpu(
    summaries: List<CommunityReport>, details: Map<String, CommunityReport>, gpu: String, sameGpu: Boolean,
): List<CommunityReport> = groupReports(summaries, details, gpu).run {
    if (sameGpu && identified) this.sameGpu else all
}

/** Uses only EmuReady's documented public integration endpoints. No account tokens. */
class EmuReadyClient internal constructor(
    private val cache: ReportCache, private val fetch: (String, JSONObject) -> JSONObject,
) {
    constructor() : this(sharedCache, ::request)

    fun search(query: String): List<CommunityGame> =
        get("games.get", JSONObject().put("search", query.trim().take(100)).put("limit", 20)) {
            readGames(it.getJSONArray("games"))
        }

    data class Page(val rows: List<CommunityReport>, val total: Int, val more: Boolean)

    fun reports(gameId: String, page: Int = 1, edenOnly: Boolean = false): Page {
        val input = JSONObject().put("gameIds", JSONArray().put(gameId)).put("page", page).put("limit", 50)
        if (edenOnly) input.put("emulatorIds", JSONArray().put(EdenReports.EMULATOR))
        return get("listings.get", input) { data ->
            val meta = data.getJSONObject("pagination")
            val total = meta.opt("total") as? Int
            val more = meta.opt("hasNextPage") as? Boolean
            if (total == null || total < 0 || more == null || (meta.has("page") && meta.opt("page") != page))
                fail(msg(R.string.emuready_data))
            val approved = objects(data.getJSONArray("listings")).filter {
                approved(it, gameId) && (!edenOnly || EdenReports.accepts(it))
            }
            Page(readReports(approved, ::chipCatalog).distinctBy { it.id }, total, more)
        }
    }

    fun detail(id: String, gameId: String? = null, edenOnly: Boolean = false): CommunityReport =
        get("listings.byId", JSONObject().put("id", id)) { listing ->
            if (!approved(listing, gameId, id) || (edenOnly && !EdenReports.accepts(listing)))
                fail(msg(R.string.report_unavailable))
            readReports(listOf(listing), ::chipCatalog).single()
        }

    // One shared public lookup. No device identifier is sent.
    private fun chipCatalog() = get("socs.get", JSONObject().put("limit", 500)) {
        it.getJSONArray("socs")
        it
    }

    // Validate the response for this exact request before committing it to the 15-minute
    // cache. A temporary API failure should be recoverable on the user's very next retry.
    private fun <T> get(route: String, input: JSONObject, decode: (JSONObject) -> T): T {
        val key = route + input.toString()
        try {
            cache.get(key)?.let { return decode(JSONObject(it)) }
            val json = fetch(route, input)
            val result = decode(json)
            cache.put(key, json.toString())
            return result
        } catch (_: org.json.JSONException) {
            fail(msg(R.string.emuready_data))
        }
    }

    companion object {
        private val sharedCache = ReportCache()

        private fun request(route: String, input: JSONObject): JSONObject {
            val encoded = URLEncoder.encode(JSONObject().put("json", input).toString(), "UTF-8")
            val connection = URL("https://www.emuready.com/api/mobile/trpc/$route?input=$encoded").openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("User-Agent", "DriverDriver/${BuildConfig.VERSION_NAME} (https://github.com/chosen-man/driver-driver)")
            connection.setRequestProperty("Accept", "application/json")
            return try {
                if (connection.responseCode !in 200..299) fail(msg(R.string.emuready_http, connection.responseCode))
                val data = JSONObject(connection.inputStream.readApiText()).getJSONObject("result").getJSONObject("data")
                data.optJSONObject("json") ?: data
            } finally { connection.disconnect() }
        }

        private fun objects(array: JSONArray?): List<JSONObject> =
            if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }
        private fun JSONObject.text(key: String) = (opt(key) as? String)?.takeUnless { it == "null" }.orEmpty()
        private fun JSONObject.fieldValue(): String {
            val value = opt("value")
            if (value !is String && value !is Number && value !is Boolean) return ""
            return value.toString().takeUnless { it == "null" }.orEmpty()
        }
        internal fun readGames(games: JSONArray) = objects(games).mapNotNull { row ->
            val id = row.text("id")
            val title = row.text("title").trim()
            if (row.optBoolean("isErotic") || !publicId.matches(id) || title.isBlank()) return@mapNotNull null
            val system = row.optJSONObject("system")
            CommunityGame(id, title, system?.text("name").orEmpty(),
                (row.optJSONObject("_count")?.optInt("listings") ?: 0).coerceAtLeast(0), system?.text("key").orEmpty())
        }.distinctBy { it.id }
        private val versionLabel = Regex("""[\p{L}\p{N} ._+()-]{1,48}""")
        private val publicId = Regex("[a-zA-Z0-9_-]{1,100}")
        internal fun approved(row: JSONObject, gameId: String? = null, reportId: String? = null): Boolean {
            val id = row.text("id")
            val game = row.text("gameId")
            val nested = row.optJSONObject("game")?.text("id").orEmpty()
            return row.text("status") == "APPROVED" && publicId.matches(id) && publicId.matches(game) &&
                (nested.isBlank() || nested == game) && (gameId == null || gameId == game) &&
                (reportId == null || reportId == id)
        }

        // EmuReady may omit gpuModel from a listing even when its SoC has a known GPU.
        // Match only an exact catalog ID. A failed lookup must not hide the game reports.
        internal fun readReports(listings: List<JSONObject>, catalog: () -> JSONObject): List<CommunityReport> {
            val rows = listings.map(::parseReport)
            if (rows.none { it.gpu.isBlank() && it.socId.isNotBlank() }) return rows
            val models = try {
                objects(catalog().optJSONArray("socs")).filter { it.text("id").isNotBlank() }
                    .groupBy { it.text("id") }.mapValues { (_, rows) ->
                        rows.singleOrNull()?.text("gpuModel")?.trim().orEmpty()
                    }
            } catch (cancelled: java.util.concurrent.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return rows
            }
            return rows.map { row ->
                val model = models[row.socId]
                if (row.gpu.isNotBlank() || model.isNullOrBlank()) row else row.copy(gpu = model)
            }
        }

        fun parseReport(json: JSONObject): CommunityReport {
            val device = json.optJSONObject("device") ?: JSONObject()
            val values = objects(json.optJSONArray("customFieldValues"))
            val keyed = values.filter { !it.optJSONObject("customFieldDefinition")?.text("name").isNullOrBlank() }
            fun version(key: String): String {
                val item = keyed.singleOrNull { it.getJSONObject("customFieldDefinition").text("name") == key }
                    ?: return ""
                if (item.getJSONObject("customFieldDefinition").text("type") != "TEXT") return ""
                val text = (item.opt("value") as? String)?.trim().orEmpty()
                return text.takeIf { it.any(Char::isDigit) && versionLabel.matches(it) }.orEmpty()
            }
            val settingLabels = mutableMapOf<String, String>()
            val legacy = mutableListOf<JSONObject>()
            val fields = values.associate {
                val definition = it.optJSONObject("customFieldDefinition") ?: JSONObject()
                val name = definition.text("name")
                val label = definition.text("label").ifBlank { name }
                if (name == GAME_VERSION || name == EMULATOR_VERSION || name == DRIVER_VERSION)
                    settingLabels[name] = label
                if (label.trim().lowercase() in driverLabels) {
                    settingLabels[DRIVER_VERSION] = label
                    legacy += it
                }
                label to it.fieldValue()
            }.filterKeys { it.isNotBlank() }
            val driver = when {
                DRIVER_VERSION !in settingLabels -> null
                keyed.isEmpty() -> (legacy.singleOrNull()?.opt("value") as? String).orEmpty()
                else -> keyed.singleOrNull { it.getJSONObject("customFieldDefinition").text("name") == DRIVER_VERSION }
                    ?.takeIf { it.getJSONObject("customFieldDefinition").text("type") == "TEXT" }
                    ?.let { it.opt("value") as? String }.orEmpty()
            }
            return CommunityReport(json.getString("id"),
                listOf(device.optJSONObject("brand")?.text("name").orEmpty(), device.text("modelName")).filter { it.isNotBlank() }.joinToString(" "),
                device.optJSONObject("soc")?.text("gpuModel").orEmpty(), json.optJSONObject("emulator")?.text("name").orEmpty(),
                json.optJSONObject("performance")?.text("label").orEmpty(), json.text("notes"), json.text("createdAt"),
                json.optJSONObject("author")?.text("name").orEmpty(), fields,
                json.optJSONObject("game")?.text("title").orEmpty(), driver,
                device.optJSONObject("soc")?.text("id").orEmpty(), device.optJSONObject("soc")?.text("name").orEmpty(),
                version(EMULATOR_VERSION), version(GAME_VERSION), settingLabels)
        }

        fun matchingAssets(driver: String, releases: List<DriverRelease>): List<Pair<DriverRelease, DriverAsset>> =
            ReportAssets(releases).matchingAssets(driver)
    }
}

internal data class ReportDriverReview(
    val warning: Int? = null,
    val match: Pair<DriverRelease, DriverAsset>? = null,
)

/** Both the reported hardware and the local device matter. A matching filename alone
 * cannot make an incompatible driver suitable for either device. Preserve the report. */
internal fun CommunityReport.reviewDriver(localGpu: String, index: ReportAssets?): ReportDriverReview {
    val label = driver
    if (label.isBlank() || systemDriver) return ReportDriverReview()
    val reported = Hardware.identify(gpu, null, null)
    val local = Hardware.identify(localGpu, null, null)
    if (DeviceAdvisor.conflictsWithGpu(label, reported)) return ReportDriverReview(R.string.report_gpu_conflict)
    if (DeviceAdvisor.conflictsWithGpu(label, local)) return ReportDriverReview(R.string.different_gpu_warning)
    val match = index?.matchingAssets(label)?.singleOrNull() ?: return ReportDriverReview()
    val (release, asset) = match
    return when {
        !DeviceAdvisor.isAssetRecommended(release, asset, reported) -> ReportDriverReview(R.string.report_gpu_conflict)
        !DeviceAdvisor.isAssetRecommended(release, asset, local) -> ReportDriverReview(R.string.different_gpu_warning)
        else -> ReportDriverReview(match = match)
    }
}

/** Index one catalog snapshot on the first valid lookup. Keep duplicates so that ambiguous
 * filenames and creator names are still rejected, even across releases by the same author. */
internal class ReportAssets(releases: List<DriverRelease>) {
    private val byName by lazy {
        val map = mutableMapOf<String, MutableList<Pair<DriverRelease, DriverAsset>>>()
        for (release in releases) {
            if (DriverCatalog.retired(release.sourceRepo) || release.sourceRepo == DriverCatalog.DROID) continue
            for (asset in release.assets) map.getOrPut(asset.name) { mutableListOf() }.add(release to asset)
        }
        map
    }

    fun matchingAssets(driver: String): List<Pair<DriverRelease, DriverAsset>> {
        // A report is a link to review, never a download instruction. Accept one literal filename.
        if (driver.isBlank() || driver.length > 600 || unsupported.containsMatchIn(driver)) return emptyList()
        val parts = driver.trim().split("|||")
        val creator = when (parts.size) {
            1 -> ""
            2 -> {
                val label = creatorLabel.matchEntire(parts[0].trim())
                    ?: return emptyList()
                if (label.value.any { it in "<>/\\" } || "://" in label.value) return emptyList()
                val variant = archiveVariant.find(label.value)
                if (variant != null && variant.groupValues[1] != parts[1].trim()) return emptyList()
                label.groupValues[1].trim().ifBlank { return emptyList() }
            }
            else -> return emptyList()
        }
        val filename = parts.last().trim()
        if (!DriverCatalog.isDriverAsset(filename) || DriverCatalog.safeFileName(filename) != filename ||
            filename.length > 255 || ".." in filename) return emptyList()
        val candidates = byName[filename] ?: return emptyList()
        fun normalized(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val author = normalized(creator)
        val match = if (creator.isEmpty()) candidates.singleOrNull() else candidates.singleOrNull { (release, _) ->
            val name = normalized(release.sourceName)
            (name.isNotEmpty() && (author == name || author == name + "turnip")) ||
                creator.equals(release.sourceRepo.substringBefore('/'), true)
        }
        return match?.let { listOf(it) }.orEmpty()
    }

    private companion object {
        private val unsupported = Regex("""[\p{Cc}\p{Cf}]""")
        private val creatorLabel = Regex("""\[([^\[\]|]{1,80})](?: [^\[\]|]+)?""")
        private val archiveVariant = Regex("""(?i)\(([^()]+\.(?:zip|adpkg))\)$""")
    }
}
