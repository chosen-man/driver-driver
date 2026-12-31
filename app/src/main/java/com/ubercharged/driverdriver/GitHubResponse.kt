package com.ubercharged.driverdriver

import java.text.DateFormat
import java.util.Date

internal class GitHubFailure(status: Int, asset: Boolean = false, reset: Long? = null) :
    AppFailure(githubProblem(status, asset, reset)) {
    val noLatestRelease = status == 404 && !asset
}

internal fun retryAsGuest(status: Int, signed: Boolean) = status == 401 && signed

internal fun Map<String, Problem>.commonQuota(): UiMessage? =
    values.map { it.message }.distinct().singleOrNull()?.takeIf {
        it.id == R.string.quota_reset || it.id == R.string.github_limit
    }

internal fun githubProblem(status: Int, asset: Boolean = false, reset: Long? = null): Problem = when (status) {
    401 -> Problem(msg(R.string.signin_again))
    403, 429 -> {
        val time = reset?.takeIf { it in 1..253_402_300_799L }?.let {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it * 1000L))
        }
        Problem(if (time != null) msg(R.string.quota_reset, time) else msg(R.string.github_limit))
    }
    404 -> Problem(msg(if (asset) R.string.file_unavailable else R.string.release_not_found))
    else -> Problem(msg(if (asset) R.string.download_http else R.string.github_http, status), status >= 500 || status == 408)
}

internal fun Exception.catalogProblem(): Problem = when (this) {
    is AppFailure -> problem
    else -> storageIssue()?.let { Problem(msg(it.label)) } ?: if (this is java.io.IOException)
        Problem(msg(R.string.network_unavailable), retryable = true) else Problem(msg(R.string.load_release_failure))
}
