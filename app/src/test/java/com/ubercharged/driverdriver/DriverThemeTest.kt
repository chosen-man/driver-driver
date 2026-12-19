package com.ubercharged.driverdriver

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class DriverThemeTest {
    @Test fun recentGameSuggestionsAreUniqueAndOnlyUseRecordedGameNames() {
        fun record(title: String, day: Int) =
            GameResult(title, "Emulator", "GPU", DriverVerdict.ISSUES, "Private", "2026-12-1${day}T00:00:00Z")
        val first = SavedDriver(DriverAsset(1, "one.zip", "url", 10, 1), "A", "v1", "page",
            game = "Pending", results = listOf(record("   ", 9), record(" arcade ", 8), record("ARCADE", 2),
                record("Notes only", 9).copy(verdict = DriverVerdict.UNTESTED)))
        val second = first.copy(results = (1..7).map { record("Title $it", it) })
        assertEquals(listOf("arcade", "Title 7", "Title 6", "Title 5", "Title 4"),
            recentlyTestedGames(listOf(second, first)))
        assertEquals(listOf("arcade"), recentlyTestedGames(listOf(first)))
        assertTrue(recentlyTestedGames(emptyList()).isEmpty())
    }

    @Test fun oldDownloadChecksStayReadableWithoutChangingErrors() {
        val summary = downloadSummary("Checked 2026-09-15T00:46:20.368188Z; downloaded 1 new files.")
        assertFalse(summary.contains("T00:46"))
        assertTrue(summary.endsWith("1 new download"))
        assertTrue(downloadSummary(null).contains("No background update"))
        val warning = "Update could not finish. Open Downloads."
        assertEquals(warning, downloadSummary(warning))
    }

    @Test fun appearanceKeysRemainCompatibleWithExistingPreferences() {
        listOf("LIGHT", "DARK", "AUTO").forEach { assertEquals(it, ThemeMode.valueOf(it).name) }
        listOf("LIME", "CYAN", "CORAL", "VIOLET", "AMBER").forEach { assertEquals(it, AccentColor.valueOf(it).name) }
    }

    @Test fun autoFollowsTheSystemAndFixedChoicesIgnoreIt() {
        for (night in listOf(true, false)) {
            val fixed = if (night) ThemeMode.DARK else ThemeMode.LIGHT
            for (accent in AccentColor.entries) {
                val auto = driverScheme(ThemeMode.AUTO, accent, night, false)
                val explicit = driverScheme(fixed, accent, !night, false)
                assertEquals(explicit.background, auto.background)
                assertEquals(explicit.primary, auto.primary)
                assertEquals(Color.Black, driverScheme(ThemeMode.BLACK, accent, night, false).background)
                assertNotEquals(Color.Black, auto.background)
            }
        }
    }

    @Test fun fieldModeKeepsItsPaletteIndependentOfRegularPreferences() {
        val field = driverScheme(ThemeMode.AUTO, AccentColor.LIME, true, true)
        for (mode in ThemeMode.entries) for (accent in AccentColor.entries) {
            val actual = driverScheme(mode, accent, false, true)
            assertEquals(field.background, actual.background)
            assertEquals(field.primary, actual.primary)
            assertEquals(field.onSurface, actual.onSurface)
        }
    }

    @Test fun normalTextAndLabelsHaveAtLeastFourPointFiveToOneContrast() {
        val failures = mutableSetOf<String>()
        for (mode in ThemeMode.entries) for (accent in AccentColor.entries) {
            for (night in listOf(false, true)) for (field in listOf(false, true)) {
                val colors = driverScheme(mode, accent, night, field)
                fun check(fg: Color, bg: Color) {
                    val a = fg.luminance()
                    val b = bg.luminance()
                    val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
                    if (ratio < 4.5f) failures.add("$fg on $bg at $ratio")
                }
                with(colors) {
                    for (fill in listOf(background, surface, surfaceContainerHigh, primaryContainer)) {
                        for (label in listOf(onSurface, onSurfaceVariant, primary, tertiary, error)) check(label, fill)
                    }
                    check(onPrimary, primary)
                    check(onSecondary, secondary)
                    check(onTertiary, tertiary)
                    check(onPrimaryContainer, primaryContainer)
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
