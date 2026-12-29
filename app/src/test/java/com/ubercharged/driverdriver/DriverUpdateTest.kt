package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException

class DriverUpdateTest {
    private val asset = DriverAsset(1, "turnip_a7xx.zip", "https://github.com/creator/drivers/a7.zip", 4, 2)
    private val release = DriverRelease("creator/drivers", "Creator", "unified", "Unified", "", "", false,
        listOf(asset, asset.copy(id = 2, name = "turnip_a8xx.zip")))

    @Test fun filtersEachArchiveInMixedGenerationReleases() {
        assertTrue(DeviceAdvisor.isAssetRecommended(release, asset, DeviceProfile("Adreno 740", 7)))
        assertFalse(DeviceAdvisor.isAssetRecommended(release, release.assets[1], DeviceProfile("Adreno 740", 7)))
    }

    @Test fun transferChecksExpectedBytes() {
        val output = ByteArrayOutputStream()
        assertEquals(4L, DownloadTransfer.copy(ByteArrayInputStream(byteArrayOf(1,2,3,4)), output, 4, { false }, {}))
        assertArrayEquals(byteArrayOf(1,2,3,4), output.toByteArray())
        assertThrows(IllegalStateException::class.java) {
            DownloadTransfer.copy(ByteArrayInputStream(byteArrayOf(1)), ByteArrayOutputStream(), 4, { false }, {})
        }
    }

    @Test fun transferChecksPublishedSha256WhenAvailable() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val expected = java.security.MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals(
            4L,
            DownloadTransfer.copy(
                ByteArrayInputStream(bytes),
                ByteArrayOutputStream(),
                4,
                { false },
                {},
                expected,
            ),
        )
        assertThrows(IllegalStateException::class.java) {
            DownloadTransfer.copy(
                ByteArrayInputStream(bytes),
                ByteArrayOutputStream(),
                4,
                { false },
                {},
                "0".repeat(64),
            )
        }
    }

    @Test fun cancellationStopsBeforeWriting() {
        val output = ByteArrayOutputStream()
        assertThrows(InterruptedIOException::class.java) {
            DownloadTransfer.copy(ByteArrayInputStream(byteArrayOf(1)), output, 1, { true }, {})
        }
        assertEquals(0, output.size())
    }

    @Test fun localNotesAndDocumentUriRoundTrip() {
        val entry = SavedDriver(asset.copy(sha256 = "0123456789abcdef"), "Creator", "Release", "https://github.com", "content://provider/file", "now",
            "Mario & Zelda", "Eden 0.2", "Works at 1x\nAvoid 2x", DriverVerdict.WORKS)
        assertEquals(entry, DriverLibrary.decode(DriverLibrary.encode(entry)))
        assertNull(DriverLibrary.decode(DriverLibrary.encode(entry.copy(documentUri = null))).documentUri)
    }

    @Test fun libraryExportRoundTripsAndRejectsUnsupportedVersions() {
        val entry = SavedDriver(asset, "Creator", "Release", "https://github.com", savedAt = "now", game = "Game")
        val json = org.json.JSONObject()
            .put("version", 1)
            .put("entries", org.json.JSONArray().put(DriverLibrary.encode(entry)))
            .toString()
        assertEquals(listOf(entry), DriverLibrary.decodeExport(json))
        assertThrows(IllegalStateException::class.java) {
            DriverLibrary.decodeExport("""{"version":2,"entries":[]}""")
        }
    }

    @Test fun libraryImportMergeKeepsExistingNotesForDuplicateArchives() {
        val existing = SavedDriver(asset, "Creator", "Release", "https://github.com", notes = "Keep this")
        val imported = existing.copy(notes = "Imported replacement")
        val additional = existing.copy(asset = asset.copy(id = 2, downloadUrl = "https://example.test/other.zip"))
        val merged = DriverLibrary.mergeEntries(listOf(existing), listOf(imported, additional))
        assertEquals(2, merged.size)
        assertEquals("Keep this", merged.first().notes)
        assertEquals(additional.asset.downloadUrl, merged.last().asset.downloadUrl)
    }

    @Test fun onlyMatchesAnExplicitFilename() {
        assertTrue(EmuReadyClient.matchingAssets("Turnip 26.3", listOf(release)).isEmpty())
        assertEquals(1, EmuReadyClient.matchingAssets("[Creator] Turnip|||turnip_a7xx.zip", listOf(release)).size)
        assertTrue(EmuReadyClient.matchingAssets("https://evil.test/turnip_a7xx.zip", listOf(release)).isEmpty())
    }

    @Test fun missingReportFieldsDoNotCreateFakeResults() {
        val report = EmuReadyClient.parseReport(JSONObject("""{"id":"report","notes":null,"device":{"modelName":"RP6"},"customFieldValues":[{"value":"driver.zip","customFieldDefinition":{"label":"Driver Version"}}]}"""))
        assertEquals("RP6", report.device)
        assertEquals("", report.notes)
        assertEquals("", report.performance)
        assertEquals("driver.zip", report.driver)
    }

    @Test fun interruptedReadNeverWritesAnotherBufferAfterCancellation() {
        val output = ByteArrayOutputStream()
        var stopped = false
        val input = object : ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)) {
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                stopped = true
                return super.read(b, off, len)
            }
        }
        assertThrows(InterruptedIOException::class.java) {
            DownloadTransfer.copy(input, output, 4, { stopped }, {})
        }
        assertEquals(0, output.size())
    }

    @Test fun aDownloadCannotSucceedWithoutAValidFileSize() {
        assertThrows(IllegalArgumentException::class.java) {
            DownloadTransfer.copy(ByteArrayInputStream(byteArrayOf()), ByteArrayOutputStream(), 0, { false }, {})
        }
    }
}
