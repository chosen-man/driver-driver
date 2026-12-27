package com.ubercharged.driverdriver

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ConsoleThemeTest {
    @Test fun themeNamesAreDistinctAndRememberedIndependentlyOfDisplayNames() {
        assertEquals("Boy with Sword", ConsoleTheme.valueOf("SWORD").label)
        assertEquals("Switch It Up", ConsoleTheme.valueOf("CARTRIDGE").label)
        assertEquals("PlayStaysOn", ConsoleTheme.valueOf("MEMORY").label)
        assertEquals("X in a Box", ConsoleTheme.valueOf("RING").label)
        assertEquals(ConsoleTheme.entries.size, ConsoleTheme.entries.map { it.label }.distinct().size)
        assertEquals(7, ConsoleTheme.entries.mapNotNull { it.palette(true)?.key }.distinct().size)
    }

    @Test fun styleAndBrightnessStayIndependent() {
        for (style in ConsoleTheme.entries) for (night in listOf(true, false)) {
            val display = if (night) ThemeMode.DARK else ThemeMode.LIGHT
            val auto = driverScheme(ThemeMode.AUTO, AccentColor.BLUE, night, false, style)
            val fixed = driverScheme(display, AccentColor.BLUE, !night, false, style)
            assertEquals(fixed.background, auto.background)
            assertEquals(fixed.primary, auto.primary)
            assertEquals(Color.Black, driverScheme(ThemeMode.BLACK, AccentColor.BLUE, night, false, style).background)
            if (style != ConsoleTheme.CLASSIC) {
                assertEquals(auto.primary, driverScheme(ThemeMode.AUTO, AccentColor.CORAL, night, false, style).primary)
            }
            val field = driverScheme(display, AccentColor.BLUE, night, true, style)
            val original = driverScheme(display, AccentColor.BLUE, night, true)
            assertEquals(original.primary, field.primary)
            assertEquals(original.surface, field.surface)
        }
    }

    @Test fun allConsolePalettesKeepLabelsReadable() {
        for (style in ConsoleTheme.entries) for (mode in ThemeMode.entries) {
            val colors = driverScheme(mode, AccentColor.LIME, false, false, style)
            fun check(fg: Color, bg: Color) {
                val a = fg.luminance()
                val b = bg.luminance()
                val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
                assertTrue("$style $mode $fg on $bg has contrast $ratio", ratio >= 4.5f)
            }
            with(colors) {
                for (fill in listOf(background, surface, surfaceContainerHigh, primaryContainer)) {
                    for (label in listOf(onSurface, onSurfaceVariant, primary, secondary, tertiary, error)) {
                        check(label, fill)
                    }
                }
                check(onPrimary, primary)
                check(onSecondary, secondary)
                check(onSecondaryContainer, secondaryContainer)
            }
        }
    }
}
