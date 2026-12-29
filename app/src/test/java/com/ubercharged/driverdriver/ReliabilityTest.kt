package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ReliabilityTest {
    private val file = DriverAsset(14, "android_a7xx.zip", "https://github.com/org/project/releases/download/v1/android_a7xx.zip", 1, 0)
    private val release = DriverRelease("org/project", "One", "v1", "Driver", "2026-12-10", "", false, listOf(file))
    private val saved = SavedDriver(file, "One", "Driver", "")
    private val ok = GameResult("Example", "Eden", "Adreno 740", DriverVerdict.WORKS, "fixed shadows", "2026-12-02")
    private val issue = ok.copy(game = " example ", emulator = "EDEN", verdict = DriverVerdict.ISSUES)

    @Test fun failureOverridesSuccessInBothLibraryAndGames() {
        val retest = saved.copy(results = listOf(ok, issue))
        assertTrue(retest.currentSuccesses().isEmpty())
        assertTrue(workingSetups(listOf(retest), "Example", ok.gpu).isEmpty())
        assertTrue(retest.matchesSearch("shadows"))
        assertFalse(retest.matchesSearch("GameResult("))
    }

    @Test fun retestsAreScopedAndUntestedNotesDoNotEraseSuccess() {
        val other = ok.copy(gpu = "Adreno 722")
        val another = ok.copy(emulator = "Other")
        val entry = saved.copy(results = listOf(other, ok, another, issue, another.copy(verdict = DriverVerdict.UNTESTED)))
        assertEquals(listOf(another, other), entry.currentSuccesses())
        assertEquals(listOf(ok), saved.copy(results = listOf(issue, ok)).currentSuccesses())
    }

    @Test fun knownGoodSearchDoesNotMatchAnUnrelatedFailedGame() {
        val failed = issue.copy(game = "Another title", notes = "crashes on start")
        val entry = saved.copy(game = failed.game, notes = failed.notes, results = listOf(ok, failed))
        val successes = entry.currentSuccesses()
        assertTrue(entry.matchesSearch("Another title"))
        assertFalse(entry.matchesSearch("Another title", successes))
        assertFalse(entry.matchesSearch("crashes", successes))
        assertTrue(entry.matchesSearch("Example", successes))
        assertTrue(entry.matchesSearch("shadows", successes))
        assertFalse(entry.matchesSearch("", emptyList()))
    }

    @Test fun migrationOnlyDropsObsoleteHistoryEntries() {
        val base = "https://api.github.com/repos/owner/repo/releases"
        for (prefix in listOf("body:", "time:", "etag:")) {
            assertTrue(GitHubClient.obsoleteHistoryKey("$prefix$base?per_page=96"))
            assertFalse(GitHubClient.obsoleteHistoryKey("$prefix$base?per_page=6"))
            assertFalse(GitHubClient.obsoleteHistoryKey("$prefix$base/latest"))
        }
        assertFalse(GitHubClient.obsoleteHistoryKey("other:$base?per_page=12"))
        assertFalse(GitHubClient.obsoleteHistoryKey("trimmed_history"))
    }

    @Test fun failedHistoryLoadKeepsPreviousAndDropsDisabledSources() {
        val other = release.copy(sourceRepo = "two/repo")
        val refreshed = other.copy(tag = "v2", publishedAt = "2026-12-12")
        val enabled = setOf(release.sourceRepo, other.sourceRepo)
        val snapshot = CatalogSnapshot(releases = listOf(refreshed), failures = mapOf(release.sourceRepo to Problem(msg(R.string.network_unavailable))))
        assertEquals(listOf(refreshed, release), DriverCatalog.mergeReleases(
            listOf(release, other, release.copy(sourceRepo = "disabled/repo")), snapshot, enabled, enabled
        ))
    }

    @Test fun selectiveRetryUpdatesOnlyRequestedSourcesAndRemovesDuplicates() {
        val other = release.copy(sourceRepo = "two/repo")
        val fresh = release.copy(title = "Updated", publishedAt = "2026-12-12")
        val enabled = setOf(release.sourceRepo, other.sourceRepo)
        val requested = setOf(release.sourceRepo)
        val response = CatalogSnapshot(releases = listOf(fresh, fresh))
        assertEquals(listOf(fresh, other), DriverCatalog.mergeReleases(listOf(release, other), response, requested, enabled))
        assertEquals(listOf(other), DriverCatalog.mergeReleases(listOf(release, other), CatalogSnapshot(), requested, enabled))
    }

    @Test fun historyDoesNotMultiplyTheDiskCache() {
        val base = "https://api.github.com/repos/owner/repo/releases"
        assertTrue(GitHubClient.cacheable("$base?per_page=6"))
        assertTrue(GitHubClient.cacheable("$base/latest"))
        for (size in listOf(12, 24, 48, 96)) assertFalse(GitHubClient.cacheable("$base?per_page=$size"))
    }

    @Test fun oversizedPayloadStopsBeforeWritingExcessBytes() {
        val output = ByteArrayOutputStream()
        assertThrows(IllegalStateException::class.java) {
            DownloadTransfer.copy(ByteArrayInputStream(ByteArray(70000)), output, 65536, { false }, {})
        }
        assertEquals(65536, output.size())
    }

    @Test fun staleTestEditorCannotUnpinOrDiscardAnAlreadySavedResult() {
        val pinned = saved.copy(results = listOf(ok), pinned = true, documentUri = "content://file")
        val edit = saved.copy(verdict = issue.verdict, notes = "New test", results = listOf(issue))
        val combined = DriverLibrary.upsert(listOf(pinned), edit, false).single()
        assertTrue(combined.pinned)
        assertEquals(pinned.documentUri, combined.documentUri)
        assertEquals(listOf(ok, issue), combined.results)
        assertEquals("New test", combined.notes)
        assertEquals(combined, DriverLibrary.upsert(listOf(combined), edit, false).single())
    }

    @Test fun onlyAppMessagesReachTheUserEvenWhenAProviderLeaksPrivateDetails() {
        val provider = SecurityException("content://provider/private")
        assertEquals(msg(R.string.choose_writable), provider.userMessage(R.string.choose_writable))
        assertEquals(msg(R.string.operation_failed), IllegalArgumentException("garbled response").userMessage())
        assertEquals(msg(R.string.storage_full), java.io.IOException("ENOSPC /data/private").userMessage())
        assertEquals(msg(R.string.checksum_changed), AppFailure(Problem(msg(R.string.checksum_changed))).userMessage())
        assertEquals(msg(R.string.network_unavailable), java.net.UnknownHostException("url").userMessage())
    }
}
