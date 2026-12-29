package com.ubercharged.driverdriver

import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogStartupTest {
    private val client = GitHubClient()
    private val now = Instant.parse("2026-12-27T07:00:00Z")
    private val source = DriverCatalog.starter.first()
    private val asset = DriverAsset(1L, "android.zip", "https://github.com/one/driver/releases/download/v1/android.zip", 99, 1)
    private val release = DriverRelease(source.repo, source.displayName, "v1", "Android", "", "", false, listOf(asset))
    private val saved = CatalogSnapshot(listOf(source), listOf(release))

    private fun reuse(snapshot: CatalogSnapshot = saved, checked: String? = now.toString()) =
        client.canReuseSavedCatalog(snapshot, checked, now.toEpochMilli())

    @Test fun aRecentCompleteStartupCanSkipAnotherRefresh() {
        assertTrue(reuse(checked = now.minusSeconds(299).toString()))
        assertFalse(reuse(checked = now.minusSeconds(300).toString()))
        assertFalse(reuse(checked = now.plusSeconds(1).toString()))
        assertFalse(reuse(checked = null))
        assertFalse(reuse(checked = "invalid timestamp"))
    }

    @Test fun aRecentCheckCannotHideIncompleteResultsOrSkipHistory() {
        assertFalse(reuse(saved.copy(releases = emptyList())))
        assertFalse(reuse(saved.copy(failures = mapOf(source.repo to Problem(msg(R.string.needs_refresh))))))
        client.depth = 2
        assertFalse(reuse())
    }
}
