package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class BackgroundCheckTest {
    @Test fun savedChecksContainFactsAndOnlyPublicRepositoryNames() {
        val checked = java.time.Instant.parse("2026-10-05T06:07:08Z")
        val result = BackgroundCheck(checked, 3, 1, listOf("creator/special", "test/release"))
        assertEquals(result, BackgroundCheck.read(result.encode()))
        val issue = result.copy(failure = BackgroundIssue.FOLDER)
        assertEquals(issue, BackgroundCheck.read(issue.encode()))
        assertFalse(issue.encode().contains("Checked"))
        assertNull(BackgroundCheck.read("not recorded"))
        assertNull(BackgroundCheck.read("""{"at":"2026-10-05T06:07:08Z","count":-1}"""))
    }

    @Test fun recognizedHistoricFormatsKeepCountsAndWarnings() {
        val first = BackgroundCheck.read("Checked 2026-09-15T00:46:20.368188Z; downloaded 1 new files.")
        assertEquals(1, first?.count)
        assertEquals(java.time.Instant.parse("2026-09-15T00:46:20.368188Z"), first?.at)
        val recent = BackgroundCheck.read("Checked Nov 15, 2026, 11:30 AM • 2 new downloads. Review 3 in My drivers. 2 sources need attention: dev/a, org/b.")
        assertEquals(2, recent?.count)
        assertEquals(3, recent?.review)
        assertEquals(listOf("dev/a", "org/b"), recent?.failed)
        assertEquals("Nov 15, 2026, 11:30 AM", recent?.legacyDate)
        assertNull(BackgroundCheck.read("Checked invalid; downloaded 1 new files."))
        assertNull(BackgroundCheck.read("Checked today • 2 new downloads. Another warning."))
    }

    @Test fun newFeedRetainsItsIdWhenReencodingAndObsoleteFailuresAreDropped() {
        val at = java.time.Instant.EPOCH
        val old = BackgroundCheck(at, failed = listOf("WINNative-Emu/Drivers","droid-Deck/Drivers", DriverCatalog.DROID))
        val once = requireNotNull(BackgroundCheck.read(old.encode()))
        assertEquals(listOf(DriverCatalog.DROID), once.failed)
        assertEquals(once, BackgroundCheck.read(once.encode()))
    }
}
