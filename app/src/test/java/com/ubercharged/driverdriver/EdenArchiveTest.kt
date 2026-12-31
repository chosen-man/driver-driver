package com.ubercharged.driverdriver

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EdenArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private fun binary() = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(0, 0x464c457f); put(4, 2); put(5, 1); put(6, 1)
        putShort(16, 3); putShort(18, 183); putInt(20, 1)
        putLong(32, 64); putShort(52, 64); putShort(54, 56); putShort(56, 1)
        putInt(64, 1); putInt(68, 5); putLong(96, 256); putLong(104, 256); putLong(112, 4096)
    }

    private fun sample(extra: String? = null, schema: Int = 1, elf: ByteArray = binary().array()): File {
        val file = folder.newFile()
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("meta.json"))
            out.write("""{"schemaVersion":$schema,"name":"Test","minApi":30,"libraryName":"test.so"}""".toByteArray())
            out.closeEntry()
            out.putNextEntry(ZipEntry("test.so")); out.write(elf); out.closeEntry()
            if (extra != null) { out.putNextEntry(ZipEntry(extra)); out.write(123); out.closeEntry() }
        }
        return file
    }

    @Test fun rejectWrongMachineEndianMissingSegmentsOversizedHeaderAndPageMismatch() {
        assertTrue(DriverElf.validElf(binary().array(), 256, 4096))
        assertTrue(DriverElf.validElf(binary().putLong(112, 16384).array(), 256, 16384))
        assertFalse(DriverElf.validElf(binary().array(), 256, 16384))
        assertFalse(DriverElf.validElf(ByteArray(0), 256, 4096))
        for (invalid in listOf(binary().put(4, 1), binary().put(5, 2), binary().putShort(16, 2),
            binary().putShort(18, 62), binary().putInt(68, 4), binary().putLong(112, 4097),
            binary().putLong(32, Long.MAX_VALUE), binary().putLong(96, 257), binary().putLong(80, 4097))) {
            assertFalse(DriverElf.validElf(invalid.array(), 256, 4096))
        }
    }

    @Test fun installGuideChecks16kDevicesWithoutChangingSupportFor4k() {
        val small = sample()
        assertEquals(R.string.eden_page_size, emulatorPackageIssue(small.inputStream(), 36, 16384))
        assertNull(emulatorPackageIssue(small.inputStream(), 36, 4096))
        val compatible = sample(elf = binary().putLong(112, 16384).array())
        assertNull(emulatorPackageIssue(compatible.inputStream(), 36, 16384))
    }

    private fun bundle(
        helper: String = "libdmabufheap.so",
        bytes: ByteArray = binary().array(),
        primary: String = "vulkan.ad0863.so",
        vendor: String = "Qualcomm",
        extra: String? = null,
    ): File {
        val file = folder.newFile()
        ZipOutputStream(file.outputStream()).use { out ->
            fun put(name: String, content: ByteArray) {
                out.putNextEntry(ZipEntry(name))
                out.write(content)
                out.closeEntry()
            }
            // Support objects can precede the manifest and main driver in the archive.
            put(helper, bytes)
            val info = """{"schemaVersion":1,"name":"Test","vendor":"$vendor","minApi":32,"libraryName":"$primary"}"""
            put("meta.json", info.toByteArray())
            put(primary, binary().putLong(112, 16384).array())
            extra?.let { put(it, binary().array()) }
        }
        return file
    }

    @Test fun checksTheNamedQualcommDriverAndItsSupportLibraries() {
        val helpers = listOf("notadreno_utils.so", "notgsl.so", "notllvm-qcom.so", "notllvm-qgl.so",
            "notllvm-glnext.so", "adrenoutils_extra.so", "libdmabufheap.so")
        helpers.forEach { assertEquals("Test", EdenArchive.inspect(bundle(helper = it), 33, 4096)) }
        assertEquals("Test", EdenArchive.inspect(bundle(extra = "notgsl.so"), 33, 4096))
        assertEquals("Test", EdenArchive.inspect(bundle(bytes = binary().putLong(112, 16384).array()), 35, 16384))
    }

    @Test fun qualcommAdrenoPackagesKeepTheSameHelperAndPageChecksAsNumberedDrivers() {
        // K11MCH1 v840 declares vulkan.adreno.so and uses four of the known support libraries.
        val name = "vulkan.adreno.so"
        for (helper in listOf("notadreno_utils.so", "notgsl.so", "notllvm-glnext.so", "notllvm-qgl.so")) {
            assertEquals("Test", EdenArchive.inspect(bundle(primary = name, helper = helper), 35, 4096))
        }
        val page = assertThrows(AppFailure::class.java) { EdenArchive.inspect(bundle(primary = name), 35, 16384) }
        assertEquals(R.string.eden_page_size, page.problem.message.id)
        for (file in listOf(bundle(primary = name, vendor = "Other"), bundle(primary = name, helper = "unknown.so"),
            bundle(primary = name, extra = "vulkan.ad0863.so"), bundle(primary = "vulkan.adreno2.so"),
            bundle(primary = name, bytes = binary().putShort(18, 62).array()))) {
            val issue = assertThrows(AppFailure::class.java) { EdenArchive.inspect(file, 35, 4096) }
            assertEquals(R.string.eden_format, issue.problem.message.id)
        }
    }

    @Test fun rejectsAmbiguousDriversAndUnrecognizedOrMalformedSupportObjects() {
        for (file in listOf(bundle("vulkan.ad0870.so"), bundle("other.so"), bundle("turnip.SO"),
            bundle(extra = "libdmabufheap.SO"), bundle(extra = "vulkan.ad0863.SO"), bundle("lib/libdmabufheap.so"),
            bundle(primary = "libother.so"), bundle(vendor = "Unknown"), bundle(bytes = ByteArray(256)),
            bundle(bytes = binary().putShort(18, 62).array()))) {
            val failure = assertThrows(AppFailure::class.java) { EdenArchive.inspect(file, 33, 4096) }
            assertEquals(R.string.eden_format, failure.problem.message.id)
        }
    }

    @Test fun aFourKHelperCannotPassOnASixteenKDeviceEvenWhenTheDriverIsCompatible() {
        val failure = assertThrows(AppFailure::class.java) { EdenArchive.inspect(bundle(), 35, 16384) }
        assertEquals(R.string.eden_page_size, failure.problem.message.id)
    }

    @Test fun rejectsAmbiguityAndDoesNotLoadCode() {
        assertEquals("Test", EdenArchive.inspect(sample("LICENSE"), 33, 4096))
        val page = assertThrows(AppFailure::class.java) { EdenArchive.inspect(sample(), 36, 16384) }
        assertEquals(R.string.eden_page_size, page.problem.message.id)
        assertEquals("Test", EdenArchive.inspect(sample(elf = binary().putLong(112, 16384).array()), 36, 16384))
        listOf("Meta.JSON", "meta.json.bak", "another.so", "folder/other.so", "../file").forEach {
            assertThrows(AppFailure::class.java) { EdenArchive.inspect(sample(it), 33, 4096) }
        }
        assertThrows(AppFailure::class.java) { EdenArchive.inspect(sample(schema = 99), 33, 4096) }
        assertThrows(AppFailure::class.java) { EdenArchive.inspect(sample(), 29, 4096) }
        assertThrows(AppFailure::class.java) { EdenArchive.inspect(sample(elf = ByteArray(20)), 33, 4096) }
    }
}
