package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class GitHubResponseTest {
    @Test fun statusAndRetryPolicyAreIndependentOfLanguageAndDoNotLeakResponseBodies() {
        val auth = githubProblem(401)
        assertEquals(R.string.signin_again, auth.message.id)
        assertFalse(auth.retryable)
        assertEquals(R.string.release_not_found, githubProblem(404).message.id)
        assertEquals(R.string.file_unavailable, githubProblem(404, asset = true).message.id)
        assertFalse(githubProblem(404).retryable)
        assertFalse(githubProblem(403).retryable)
        assertEquals(R.string.github_limit, githubProblem(403).message.id)
        assertEquals(R.string.quota_reset, githubProblem(429, reset = 1_765_123_456L).message.id)
        assertEquals(R.string.github_limit, githubProblem(429, reset = Long.MAX_VALUE).message.id)
        assertTrue(githubProblem(503).retryable)
        assertEquals(listOf(503), githubProblem(503).message.arguments)
    }

    @Test fun invalidOrStaleSessionOnlyRetriesTheRejectedSignedRequestOnce() {
        assertTrue(retryAsGuest(401, signed = true))
        assertFalse(retryAsGuest(401, signed = false))
        assertFalse(retryAsGuest(403, signed = true))
        assertFalse(retryAsGuest(429, signed = true))
    }

    @Test fun missingLatestReleaseDistinctFromOtherRequestsAndErrors() {
        val missing = GitHubFailure(404)
        assertTrue(missing.noLatestRelease)
        assertFalse(GitHubFailure(404, asset = true).noLatestRelease)
        assertFalse(GitHubFailure(429).noLatestRelease)
        assertTrue(GitHubFailure(503).catalogProblem().retryable)
    }

    @Test fun onlyARealQuotaOrBackoffResponsePausesRequests() {
        val now = 1_800_000_000L
        assertEquals(now + 3600, retryTime(403, "0", now + 3600, null, now))
        assertEquals(now + 30, retryTime(429, "20", now + 3600, 30, now))
        assertEquals(now + 240, retryTime(403, "0", now + 240, 60, now))
        assertEquals(now + 60, retryTime(429, null, null, null, now))
        assertEquals(now + 60, retryTime(429, "0", Long.MAX_VALUE, Long.MAX_VALUE, now))
        assertEquals(now + 5, retryTime(200, "0", now + 5, null, now))
        assertNull(retryTime(403, "20", now + 3600, null, now))
        assertNull(retryTime(401, "0", now + 3600, null, now))
        assertNull(retryTime(200, null, null, null, now))
    }

    @Test fun combineIdenticalQuotaMessagesWithoutHidingOtherErrors() {
        val quota = githubProblem(429, reset = 1_800_000_000L)
        assertEquals(quota.message, mapOf("first" to quota, "second" to quota).commonQuota())
        assertNull(mapOf("first" to quota, "second" to githubProblem(500)).commonQuota())
        assertNull(mapOf("first" to githubProblem(404)).commonQuota())
        assertNull(emptyMap<String, Problem>().commonQuota())
    }
}
