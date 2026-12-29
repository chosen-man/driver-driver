package com.ubercharged.driverdriver

import android.content.Context
import androidx.core.content.edit
import java.net.HttpURLConnection

private const val MAX_WAIT = 24L * 60 * 60
private fun epochSeconds() = System.currentTimeMillis() / 1000

/** GitHub gives primary quota resets as Unix seconds, but Retry-After as a delay. */
internal fun retryTime(
    status: Int, remaining: String?, reset: Long?, retryAfter: Long?, now: Long = epochSeconds(),
): Long? {
    val limited = status == 403 || status == 429
    if (!limited && status !in 200..299 && status != 304) return null
    val primary = reset?.takeIf { remaining == "0" && it in (now + 1)..(now + MAX_WAIT) }
    val secondary = retryAfter?.takeIf { limited && it in 1..MAX_WAIT }?.let { now + it }
    return maxOf(primary ?: 0, secondary ?: 0).takeIf { it > now }
        ?: if (limited && (status == 429 || remaining == "0")) now + 60 else null
}

/** Disabling guest calls must never prevent an explicitly signed-in refresh. No token is stored here. */
internal class GitHubQuota(context: Context?) {
    private val prefs = context?.applicationContext?.getSharedPreferences("github_quota", Context.MODE_PRIVATE)
    private fun name(signed: Boolean) = if (signed) "signed" else "guest"

    fun until(signed: Boolean, now: Long = epochSeconds()): Long? =
        prefs?.getLong(name(signed), 0)?.takeIf { it in (now + 1)..(now + MAX_WAIT) }

    fun remember(signed: Boolean, until: Long) = synchronized(lock) {
        if (until > (this.until(signed) ?: 0)) prefs?.edit { putLong(name(signed), until) }
    }

    fun observe(connection: HttpURLConnection, status: Int, signed: Boolean): Long? {
        val retry = retryTime(status, connection.getHeaderField("X-RateLimit-Remaining"),
            connection.getHeaderField("X-RateLimit-Reset")?.toLongOrNull(),
            connection.getHeaderField("Retry-After")?.toLongOrNull())
        if (retry != null) remember(signed, retry)
        return retry
    }

    private companion object { val lock = Any() }
}
