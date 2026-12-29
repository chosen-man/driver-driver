package com.ubercharged.driverdriver

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

private const val REPOSITORY = "chosen-man/driver-driver"
internal const val DRIVER_DRIVER_GITHUB = "https://github.com/$REPOSITORY"
private val versionPattern = Regex("""(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})""")

/** Only the production APK on the project's stable GitHub release is advertised. */
@ConsistentCopyVisibility
data class AppRelease private constructor(val version: String) {
    val page: String get() = "$DRIVER_DRIVER_GITHUB/releases/tag/v$version"

    fun newerThan(installed: String): Boolean {
        val local = parse(installed) ?: return false
        for ((remotePart, localPart) in version.split('.').zip(local.version.split('.'))) {
            val order = remotePart.toInt().compareTo(localPart.toInt())
            if (order != 0) return order > 0
        }
        return false
    }

    companion object {
        fun parse(version: String?): AppRelease? =
            version?.takeIf(versionPattern::matches)?.let(::AppRelease)

        fun fromGitHub(json: JSONObject): AppRelease? {
            if (json.optBoolean("draft", true) || json.optBoolean("prerelease", true)) return null
            val tag = json.optString("tag_name")
            if (!tag.startsWith('v')) return null
            val release = parse(tag.drop(1)) ?: return null
            if (json.optString("html_url") != release.page) return null
            val name = "Driver-Driver-$tag.apk"
            val assets = json.optJSONArray("assets") ?: return null
            return release.takeIf {
                (0 until assets.length()).any { i ->
                    val asset = assets.optJSONObject(i) ?: return@any false
                    asset.optString("name") == name && asset.optString("state") == "uploaded" &&
                        asset.optLong("size") > 0 &&
                        asset.optString("browser_download_url") == "$DRIVER_DRIVER_GITHUB/releases/download/$tag/$name"
                }
            }
        }

        // No device, catalog or sign-in data is needed to look up an app update.
        fun latest(context: android.content.Context? = null): AppRelease {
            val quota = GitHubQuota(context)
            if (quota.until(false) != null) throw ReleaseCheckFailure(UpdateProblem.LIMIT)
            val connection = URL("https://api.github.com/repos/$REPOSITORY/releases/latest")
                .openConnection() as HttpURLConnection
            return try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "DriverDriver-Android")
                val code = connection.responseCode
                quota.observe(connection, code, signed = false)
                when (code) {
                    200 -> fromGitHub(JSONObject(connection.inputStream.readApiText()))
                        ?: throw ReleaseCheckFailure(UpdateProblem.MISSING_APK)
                    403, 429 -> throw ReleaseCheckFailure(UpdateProblem.LIMIT)
                    else -> throw ReleaseCheckFailure(UpdateProblem.UNAVAILABLE)
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}

enum class UpdateProblem(@androidx.annotation.StringRes val message: Int) {
    MISSING_APK(R.string.update_no_apk),
    LIMIT(R.string.update_rate),
    UNAVAILABLE(R.string.update_failed),
    OFFLINE(R.string.update_offline);

    companion object {
        // Older releases stored an English exception message. Don't surface stale or untrusted text.
        fun restore(value: String?) = value?.let { code -> entries.find { it.name == code } ?: UNAVAILABLE }
    }
}

internal class ReleaseCheckFailure(val reason: UpdateProblem) : Exception()

internal fun updateProblem(failure: Exception) = when (failure) {
    is ReleaseCheckFailure -> failure.reason
    is java.io.IOException -> UpdateProblem.OFFLINE
    else -> UpdateProblem.UNAVAILABLE
}

data class AppUpdateState(
    val automatic: Boolean = true,
    val available: AppRelease? = null,
    val checkedAt: Long = 0,
    val dismissed: String? = null,
    val checking: Boolean = false,
    val error: UpdateProblem? = null,
    val notificationsAllowed: Boolean = false,
) {
    val banner get() = available?.takeIf { automatic && it.version != dismissed }
    fun shouldNotify(sent: String?) = notificationsAllowed && banner?.let { it.version != sent } == true

    fun due(now: Long, lastAttempt: Long): Boolean {
        // A clock correction must not prevent all future checks.
        val interval = if (lastAttempt > checkedAt) TimeUnit.MINUTES.toMillis(30) else TimeUnit.HOURS.toMillis(6)
        return automatic && (lastAttempt == 0L || now < lastAttempt || now - lastAttempt >= interval)
    }
}
