package com.ubercharged.driverdriver

import android.content.Context
import androidx.annotation.StringRes
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.time.Instant
import java.util.Date

internal enum class BackgroundIssue(@StringRes val label: Int) {
    FOLDER(R.string.cannot_open_download),
    FULL(R.string.storage_full),
    READ_ONLY(R.string.storage_read_only),
    UNAVAILABLE(R.string.storage_unavailable),
    LIBRARY(R.string.restore_before),
    NETWORK(R.string.network_unavailable),
    OTHER(R.string.background_error),
}

/** Persist facts, not translated sentences, exception text or generated resource IDs. */
internal data class BackgroundCheck(
    val at: Instant?,
    val count: Int = 0,
    val review: Int = 0,
    val failed: List<String> = emptyList(),
    val failure: BackgroundIssue? = null,
    val legacyDate: String? = null,
) {
    fun encode(): String = JSONObject()
        .put("at", requireNotNull(at).toString())
        .put("count", count).put("review", review)
        .put("failed", JSONArray(failed)).put("failure", failure?.name).toString()

    companion object {
        private val iso = Regex("""Checked (\S+); downloaded (\d+) new files\.""")
        private val old = Regex("""Checked (.+?) • (\d+) new downloads\.(?: Review (\d+) in My drivers\.)?(?: \d+ sources need attention: (.+)\.)?""")

        fun read(value: String): BackgroundCheck? = runCatching {
            if (value.startsWith('{')) {
                val obj = JSONObject(value)
                val repos = obj.getJSONArray("failed")
                return BackgroundCheck(
                    Instant.parse(obj.getString("at")),
                    obj.getInt("count").also { require(it >= 0) },
                    obj.getInt("review").also { require(it >= 0) },
                    List(repos.length()) { repos.getString(it) }.filter { !DriverCatalog.retired(it) && (DriverCatalog.isValidRepo(it) || it == DriverCatalog.DROID) },
                    BackgroundIssue.entries.find { it.name == obj.optString("failure") },
                )
            }
            iso.matchEntire(value)?.destructured?.let { (date, count) ->
                return BackgroundCheck(Instant.parse(date), count.toInt())
            }
            old.matchEntire(value)?.destructured?.let { (date, count, review, failed) ->
                BackgroundCheck(null, count.toInt(), review.ifBlank { "0" }.toInt(),
                    failed.split(", ").filter { !DriverCatalog.retired(it) && (DriverCatalog.isValidRepo(it) || it == DriverCatalog.DROID) }, legacyDate = date)
            }
        }.getOrNull()
    }
}

internal fun Context.downloadSummary(value: String?): String {
    if (value == null) return getString(R.string.no_background_check)
    val check = BackgroundCheck.read(value) ?: return when {
        value.startsWith("{") || value.startsWith("Update could not finish:") -> getString(R.string.background_error)
        else -> value
    }
    val time = check.at?.let {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, resources.configuration.locales[0])
            .format(Date.from(it))
    } ?: check.legacyDate
    return buildList {
        add(getString(R.string.background_done, time, check.count))
        if (check.review > 0) add(getString(R.string.background_review, check.review))
        if (check.failed.isNotEmpty()) add(getString(R.string.background_failures, check.failed.joinToString(transform = DriverCatalog::displayRepo)))
        check.failure?.let { add(getString(it.label)) }
    }.joinToString("\n")
}
