package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class DriverHealthTest {
    private val asset = DriverAsset(123, "Turnip.zip", "https://github.com/One/Repo/releases/download/v1/Turnip.zip", 3, 1, "a".repeat(64))
    private val result = GameResult("Game", "Eden", "Adreno 740", DriverVerdict.WORKS, "fixed shadows", "2026-12-12")
    private val old = SavedDriver(asset, "One", "Version 1", "https://github.com/One/Repo/releases/tag/v1",
        "content://authority/original", pinned = true, notes = result.notes, verdict = result.verdict, results = listOf(result))
    private val replacement = asset.copy(id = 124)
    private val release = DriverRelease("One/Repo", "One", "v1", "Version 1", "", old.releaseUrl, false, listOf(replacement))
    private fun fresh(file: DriverAsset) = SavedDriver(file, "One", "Version 1", old.releaseUrl, "content://authority/new")

    @Test fun differentIdSizeOrChecksumNeverInheritsPinnedHistory() {
        for (new in listOf(replacement, asset.copy(sha256 = "b".repeat(64)), asset.copy(sizeBytes = 5), asset.copy(sha256 = null))) {
            val next = fresh(new)
            val saved = DriverLibrary.upsert(listOf(old), next, true)
            assertEquals(listOf(old, next), saved)
            assertEquals(saved, DriverLibrary.mergeEntries(listOf(old), listOf(next)))
            assertEquals(listOf(old), workingSetups(saved, "Game", result.gpu).map { it.entry })
            assertTrue(saved.last().currentSuccesses().isEmpty())
            assertFalse(saved.last().pinned)
            assertEquals(DriverVerdict.UNTESTED, saved.last().verdict)
        }
    }

    @Test fun countChangesAndChecksumCaseDoNotCreateNewVersions() {
        val same = asset.copy(downloadCount = 125, sha256 = "A".repeat(64))
        assertEquals(asset.archiveKey, same.archiveKey)
        val updated = DriverLibrary.upsert(listOf(old), fresh(same), true).single()
        assertEquals(old.results, updated.results)
        assertEquals(old.pinned, updated.pinned)
        assertEquals(fresh(same).documentUri, updated.documentUri)
        assertEquals(old, DriverLibrary.upsert(listOf(old), fresh(same).copy(documentUri = null), true).single())
    }

    @Test fun aSecondArchiveCannotTakeAFileClaimedDuringDownload() {
        val second = replacement.copy(downloadUrl = asset.downloadUrl.replace("/v1/", "/v2/"))
        val claimed = old.copy(relinked = true)
        val incoming = fresh(second).copy(documentUri = claimed.documentUri)
        val bookmark = incoming.copy(documentUri = null)
        for (before in listOf(listOf(claimed), listOf(claimed, bookmark))) {
            val error = assertThrows(AppFailure::class.java) { DriverLibrary.upsert(before, incoming, true) }
            assertEquals(msg(R.string.already_linked_elsewhere), error.problem.message)
        }
        assertEquals(listOf(old), DriverLibrary.upsert(listOf(old), old, true))
    }

    @Test fun legacySharedLinksDoNotBlockNotesOrRecoveryToASeparateFile() {
        val alias = fresh(replacement).copy(documentUri = old.documentUri)
        val before = listOf(old, alias)
        val edited = old.copy(notes = "edited")
        assertEquals(listOf(edited, alias), DriverLibrary.upsert(before, edited, false))
        assertEquals(listOf(old, fresh(replacement)), DriverLibrary.upsert(before, fresh(replacement), true))
        val unrelated = fresh(asset.copy(id = 125))
        assertEquals(before + unrelated, DriverLibrary.upsert(before, unrelated, true))
    }

    @Test fun manualEditsNeverUndoARecovery() {
        val recovered = old.copy(documentUri = "content://authority/new", relinked = true)
        val edited = DriverLibrary.upsert(listOf(recovered), old.copy(notes = "edit"), false).single()
        assertEquals(recovered.copy(notes = "edit"), edited)
    }

    @Test fun absentCatalogPageIsNotAReplacement() {
        assertTrue(replacements(listOf(old), emptyList()).isEmpty())
        assertTrue(replacements(listOf(old), listOf(release.copy(assets = listOf(asset)))).isEmpty())
        val changes = replacements(listOf(old, fresh(replacement)), listOf(release))
        assertEquals(setOf(asset.archiveKey), changes.keys)
        assertEquals(replacement, changes.getValue(asset.archiveKey).second)
    }

    @Test fun unattendedDownloadDoesNotRepairOrReplaceSilently() {
        assertTrue(requiresReview(replacement, listOf(old), null))
        assertTrue(requiresReview(replacement, listOf(old, fresh(replacement).copy(documentUri = null)), null))
        assertFalse(requiresReview(replacement, listOf(old, fresh(replacement)), FileCheck.PRESENT))
        assertFalse(requiresReview(asset, listOf(old), FileCheck.VERIFIED))
        assertFalse(requiresReview(asset.copy(downloadUrl = asset.downloadUrl + ".new"), listOf(old), null))
        for (problem in listOf(FileCheck.UNREADABLE, FileCheck.CHANGED, FileCheck.MISSING, FileCheck.DISCONNECTED)) {
            assertTrue(requiresReview(asset, listOf(old), problem))
        }
        assertFalse(FileCheck.NO_HASH.verified())
        assertFalse(FileCheck.PRESENT.verified())
    }

    @Test fun noPublishedDigestGetsIndependentLocalFingerprint() {
        var fingerprint = ""
        val data = "abc".toByteArray()
        DownloadTransfer.copy(data.inputStream(), ByteArrayOutputStream(), 3, { false }, {}) { fingerprint = it }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", fingerprint)
        val saved = old.copy(asset = asset.copy(sha256 = null), localSha256 = fingerprint, relinked = true)
        assertNull(saved.asset.sha256)
        assertEquals(fingerprint, saved.checksum)
        assertEquals(saved, DriverLibrary.decode(DriverLibrary.encode(saved)))
        assertThrows(IllegalStateException::class.java) {
            DownloadTransfer.copy("abd".byteInputStream(), ByteArrayOutputStream(), 3, { false }, {}, fingerprint)
        }
        assertThrows(IllegalStateException::class.java) {
            DriverLibrary.upsert(listOf(saved), saved.copy(localSha256 = "e".repeat(64)), true)
        }
    }

    @Test fun importPreservesDistinctVersionsButNeverRestoresDocumentAccess() {
        val entries = JSONArray().put(DriverLibrary.encode(old)).put(DriverLibrary.encode(old))
            .put(DriverLibrary.encode(fresh(replacement).copy(relinked = true)))
        val data = JSONObject().put("version", 1).put("entries", entries).toString()
        val restored = DriverLibrary.importRows(data)
        assertEquals(listOf(123L, 124L), restored.map { it.asset.id })
        assertTrue(restored.all { it.documentUri == null && !it.relinked })
        assertEquals(old.results, restored.first().results)
        assertTrue(restored.last().results.isEmpty())
    }

    @Test fun backupCloseToLimitRestoresWithoutDocumentPathsAndRejectsOversizeBeforeWriting() {
        val base = old.copy(notes = "x".repeat(3999), relinked = true)
        val rows = List(1000) { base.copy(asset = asset.copy(id = it + 10000L)) }
        val rowLength = DriverLibrary.backup(rows.take(2)).length - DriverLibrary.backup(rows.take(1)).length
        val count = (DriverLibrary.MAX_BACKUP_CHARS - 32) / rowLength
        val data = DriverLibrary.backup(rows.take(count))
        assertTrue(data.length > 3_990_000)
        assertFalse(data.contains("content:"))
        val restored = DriverLibrary.importRows(data)
        assertEquals(count, restored.size)
        assertEquals(base.notes, restored.last().notes)
        assertEquals(base.results, restored.first().results)
        assertNull(restored.last().documentUri)
        assertFalse(restored.last().relinked)
        assertThrows(IllegalStateException::class.java) { DriverLibrary.backup(rows.take(count + 1)) }
        assertThrows(IllegalArgumentException::class.java) { DriverLibrary.importRows(data.padEnd(4_000_001)) }
        assertThrows(IllegalStateException::class.java) { DriverLibrary.backup(List(10001) { old }) }
    }
}
