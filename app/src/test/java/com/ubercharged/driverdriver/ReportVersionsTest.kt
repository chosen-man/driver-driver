package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class ReportVersionsTest {
    private fun report(id: String, app: String, game: String) =
        CommunityReport(id, "", "", "Eden", "", "", "", "", emulatorVersion = app, gameVersion = game)
    private val list = listOf(report("a", "0.2.1", "1.0"), report("b", "0.2.1 PGO", "1.0"),
        report("c", "0.2.1", "1.0 + DLC"), report("d", "", ""), report("e", "0.2.1", ""))

    @Test fun unfilteredKeepsUnknownReportsAndDoesNotChangeTheExistingChipOrder() {
        val all = ReportVersions()
        assertSame(list, all.applyTo(list))
        assertFalse(all.filtered)
        assertEquals(listOf("a","b"), ReportVersions(game = "1.0").applyTo(list).map { it.id })
        assertEquals(listOf("a","c","e"), ReportVersions(eden = "0.2.1").applyTo(list).map { it.id })
    }

    @Test fun revisionsAreExactIncludingBuildAndDlcSuffixes() {
        val selected = ReportVersions(eden = "0.2.1", game = "1.0")
        assertEquals(listOf("a"), selected.applyTo(list).map { it.id })
        assertTrue(selected.applyTo(list.drop(1)).isEmpty())
        assertTrue(selected.filtered)
        val updated = list + report("z", "0.2.1", "1.0")
        assertEquals(listOf("a","z"), selected.applyTo(updated).map { it.id })
    }

    @Test fun unstructuredTextIsStillVisibleButNeverBecomesAFilter() {
        val rows = listOf(report("a", "Unknown 2026", "Example Game 8 Deluxe"), report("b", "v0.2.1-rc", "3.0.5"))
        val versions = ReportVersions()
        assertEquals(listOf("v0.2.1-rc" to 1), versions.options(rows).eden)
        assertEquals(listOf("3.0.5" to 1), versions.options(rows).games)
        assertEquals(rows, versions.applyTo(rows))
    }

    @Test fun countsUseOtherActiveFiltersWithoutExcludingAlternativesOnTheCurrentAxis() {
        val selected = ReportVersions(eden = "0.2.1", game = "1.0")
        val options = selected.options(list)
        assertEquals(mapOf("1.0" to 1, "1.0 + DLC" to 1), options.games.toMap())
        assertEquals(mapOf("0.2.1" to 1, "0.2.1 PGO" to 1), options.eden.toMap())
        assertEquals(listOf("0.2.1" to 3,"0.2.1 PGO" to 1), ReportVersions().options(list).eden)
        assertTrue(ReportVersions().options(listOf(list[3])).games.isEmpty())
    }
}
