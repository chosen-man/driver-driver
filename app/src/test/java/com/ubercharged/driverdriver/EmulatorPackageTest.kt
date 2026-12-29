package com.ubercharged.driverdriver

import java.io.ByteArrayOutputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import org.junit.Assert.*
import org.junit.Test

class EmulatorPackageTest {
    private fun archive(vararg names: String, minApi: Int = 30, library: String = "turnip.so"): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            for (file in names) {
                out.putNextEntry(ZipEntry(file))
                out.write(if (file.endsWith("meta.json"))
                    """{"libraryName":"$library","minApi":$minApi}""".toByteArray()
                    else byteArrayOf(127, 69, 76, 70))
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Test fun requiresBothFilesAtRootAndCompatibleAndroidVersion() {
        val emulator = archive("turnip.so", "meta.json")
        assertNull(emulatorPackageIssue(emulator.inputStream(), 30))
        assertNotNull(emulatorPackageIssue(emulator.inputStream(), 29))
        assertNotNull(emulatorPackageIssue(archive("android/turnip.so", "android/meta.json").inputStream(), 36))
        assertNotNull(emulatorPackageIssue(archive("meta.json", "other.so").inputStream(), 36))
        assertNotNull(emulatorPackageIssue("not a zip".byteInputStream(), 36))
    }

    @Test fun aStandaloneLibraryIsIdentifiedSeparatelyFromDamagedPackages() {
        assertEquals(R.string.raw_import, emulatorPackageIssue(archive("libvulkan_freedreno.so").inputStream(), 35))
        assertEquals(R.string.invalid_package, emulatorPackageIssue(archive("meta.json", "other.so").inputStream(), 35))
        assertEquals(R.string.invalid_package, emulatorPackageIssue(archive("sources.txt").inputStream(), 35))
    }
}
