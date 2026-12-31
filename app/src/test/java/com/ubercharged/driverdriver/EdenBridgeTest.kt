package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class EdenBridgeTest {
    private val primary = "/storage/emulated/0"

    @Test fun readOnlySettingsDistinguishInheritedFromAnExplicitChoice() {
        val inherited = "[Other]\na=b\n[GpuDriver]\ndriver_path\\use_global=true\n"
        assertEquals(EdenSelection.Kind.INHERITED, EdenSelection.parse(inherited, primary).kind)
        val file = "DD-Turnip-Emu-v1.9.0.zip"
        val path = "/storage/emulated/0/Android/data/dev.eden.eden_emulator/files/gpu_drivers/$file"
        val prefix = "[GpuDriver]\ndriver_path\\use_global=false\ndriver_path\\default=false\ndriver_path="
        assertEquals(EdenSelection.Kind.SYSTEM, EdenSelection.parse(prefix + "\n", primary).kind)
        assertEquals(EdenSelection(EdenSelection.Kind.FILE, file), EdenSelection.parse(prefix + path + "\n[Next]\nx=1", primary))
        for (raw in listOf(prefix + "sdcard/$file", prefix + path.replace("eden_emulator","other"),
            prefix + path + "/../bad.zip", inherited + inherited, inherited + "driver_path=bad\n",
            prefix + path + "\ndriver_path=other", "[Other]\ndriver_path=bad", prefix + path + "\nextra=1")) {
            assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(raw, primary).kind)
        }
    }

    @Test fun settingsPreserveExactCaseAndUseTheSameArchiveNamesAsDownloads() {
        val prefix = "[GpuDriver]\ndriver_path\\use_global=false\ndriver_path\\default=false\ndriver_path=" +
            "/storage/emulated/0/Android/data/dev.eden.eden_emulator/files/gpu_drivers/"
        val selection = EdenSelection.parse(prefix + "Turnip-1.ZIP", primary)
        assertTrue(selection.confirms("Turnip-1.ZIP"))
        assertFalse(selection.confirms("turnip-1.zip"))
        for (bad in listOf(".secret.zip", "one..zip", "one.zip.bak", "a".repeat(181) + ".zip", "../A.ZIP")) {
            assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(prefix + bad, primary).kind)
        }
    }

    @Test fun inheritedAndUnknownSettingsNeverConfirmAnExplicitChoice() {
        for (kind in listOf(EdenSelection.Kind.INHERITED, EdenSelection.Kind.UNKNOWN)) {
            assertFalse(EdenSelection(kind).confirms(null))
            assertFalse(EdenSelection(kind).confirms("one.zip"))
        }
        assertTrue(EdenSelection(EdenSelection.Kind.SYSTEM).confirms(null))
        val file = EdenSelection(EdenSelection.Kind.FILE, "one.zip")
        assertTrue(file.confirms("one.zip"))
        assertFalse(file.confirms("other.zip"))
        assertFalse(file.confirms(null))
    }

    @Test fun restoredDriverPathMustMatchTheAndroidProfileBeingChecked() {
        val prefix = "[GpuDriver]\ndriver_path\\use_global=false\ndriver_path\\default=false\ndriver_path="
        fun setting(profile: String) = prefix + "/storage/emulated/$profile/Android/data/dev.eden.eden_emulator/files/gpu_drivers/Turnip.zip"
        val secondary = "/storage/emulated/10"
        assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(setting("10"), primary).kind)
        assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(setting("0"), secondary).kind)
        assertTrue(EdenSelection.parse(setting("10"), secondary).confirms("Turnip.zip"))
        assertTrue(EdenSelection.parse(setting("0"), primary).confirms("Turnip.zip"))
        assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(setting("00"), primary).kind)
        assertEquals(EdenSelection.Kind.UNKNOWN, EdenSelection.parse(setting("10"), "/sdcard").kind)
    }
}
