package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class EdenProfileTest {
    private val title = EdenTitle("Test A", "01DD000000001000", "1.0.0")
    private val device = EdenDevice("SM8550", "Adreno 740", "os build", "eden #1", 33, 4096, true)
    private val repo = "K11MCH1/AdrenoToolsDrivers"
    private val file = "turnip-A740.zip"
    private val asset = DriverAsset(123, file, "https://github.com/$repo/releases/download/v1/$file", 1024, 1, "a".repeat(64))
    private val entry = SavedDriver(asset, "K11MCH1", "A740", "https://github.com/$repo/releases/tag/v1",
        documentUri = "content://media/1", savedAt = "2026-12-01T00:00:00Z", confirmedGpu = "Adreno 740")
    private val saved = EdenRecord(title, device, EdenChoice.of(entry), DriverVerdict.WORKS, 1000L)

    @Test fun aFailedAlternativeCanOfferThePreviousExactSetupWithoutCallingItTheLatestTest() {
        val system = saved.copy(choice = null, testedAt = 1001)
        val failed = system.copy(verdict = DriverVerdict.ISSUES)
        val backup = failed.recoveryFrom(saved, null)
        assertEquals(saved, backup)
        assertEquals(saved, failed.copy(testedAt = 1002).recoveryFrom(failed, backup))
        assertEquals(saved, system.recoveryFrom(saved, null))
        assertEquals(saved, failed.copy(testedAt = 1002).recoveryFrom(system, backup))
        assertEquals(system, saved.copy(verdict = DriverVerdict.ISSUES, testedAt = 1002).recoveryFrom(system, saved))
        assertNull(saved.copy(verdict = DriverVerdict.ISSUES).recoveryFrom(saved, null))
        assertNull(failed.recoveryFrom(null, saved))
        assertNull(failed.recoveryFrom(failed, null))
        assertNull(failed.recoveryFrom(failed, failed))
    }

    @Test fun noFallbackForNewBuildDifferentGameOrAReplacedCopyOfTheSameDriver() {
        val failure = saved.copy(verdict = DriverVerdict.ISSUES, testedAt = 1005)
        val system = saved.copy(choice = null)
        assertNull(failure.copy(title = title.copy(revision = "1.1.0")).recoveryFrom(system, null))
        assertNull(failure.copy(title = title.copy(id = "01DD000000002000")).recoveryFrom(system, null))
        assertNull(failure.copy(device = device.copy(eden = "other build")).recoveryFrom(system, null))
        assertNull(failure.copy(device = device.copy(chip = "QCS8550")).recoveryFrom(system, null))
        assertNull(failure.copy(choice = EdenChoice.of(entry.copy(savedAt = "new"))).recoveryFrom(saved, null))
        assertNull(failure.recoveryFrom(system.copy(testedAt = 2000), null))
        assertNull(failure.recoveryFrom(system.copy(verdict = DriverVerdict.ISSUES), null))
    }

    private fun otherRelease(digest: String?) = entry.copy(
        asset = asset.copy(id = 456, name = "repack-A740.zip",
            downloadUrl = "https://github.com/$repo/releases/download/v2/repack-A740.zip", sha256 = digest),
        documentUri = "content://media/2", savedAt = "2026-12-02T00:00:00Z",
    )

    @Test fun anIdenticalZipFromAnotherReleaseCannotRecoverFromItsOwnFailure() {
        val alias = otherRelease("A".repeat(64))
        val current = saved.copy(choice = EdenChoice.of(alias), verdict = DriverVerdict.ISSUES, testedAt = 1001)
        val failed = requireNotNull(EdenRecord.decode(current.encode()))
        assertNotEquals(saved.choice?.archive, failed.choice?.archive)
        assertNull(failed.recoveryFrom(saved, null))
        val tests = EdenTests(listOf(failed), mapOf(title.id to saved))
        assertNull(tests.workingSetup(title, device, listOf(entry, alias)))
    }

    @Test fun anOlderAliasOfTheLastFailedDriverCannotReappearAfterAnotherTest() {
        val failed = saved.copy(choice = EdenChoice.of(otherRelease(asset.sha256)),
            verdict = DriverVerdict.ISSUES, testedAt = 1001)
        val next = failed.copy(choice = null, testedAt = 1002)
        assertNull(next.recoveryFrom(failed, saved))
    }

    @Test fun recoveryDistinguishesSystemSameDownloadAndDifferentPublishedBytes() {
        val system = saved.copy(choice = null)
        val failed = saved.copy(verdict = DriverVerdict.ISSUES, testedAt = 1001)
        assertNull(failed.copy(choice = null).recoveryFrom(system, null))
        assertNull(failed.recoveryFrom(saved, null))
        assertEquals(system, failed.recoveryFrom(system, null))
        val different = otherRelease("b".repeat(64))
        val problem = failed.copy(choice = EdenChoice.of(different))
        assertEquals(saved, problem.recoveryFrom(saved, null))
        val tests = EdenTests(listOf(problem), mapOf(title.id to saved))
        assertEquals(EdenWorkingSetup(entry), tests.workingSetup(title, device, listOf(entry, different)))
        for (digest in listOf(null, "invalid", "g".repeat(64))) {
            val older = saved.copy(choice = EdenChoice.of(entry.copy(asset = asset.copy(sha256 = digest))))
            val issue = failed.copy(choice = EdenChoice.of(otherRelease(digest)))
            assertEquals(older, issue.recoveryFrom(older, null))
        }
    }

    @Test fun recoveryRequiresTheOriginalAvailableEligibleFileAndNeverSilentlyFallsBackToSystem() {
        val issue = saved.copy(choice = null, verdict = DriverVerdict.ISSUES, testedAt = 1003)
        val history = EdenTests(listOf(issue), mapOf(title.id to saved))
        fun pick(vararg rows: SavedDriver) = history.workingSetup(title, device, rows.toList())
        assertEquals(EdenWorkingSetup(entry), pick(entry))
        assertNull(pick())
        assertNull(pick(entry.copy(confirmedGpu = null)))
        assertNull(pick(entry.copy(removedByUser = true)))
        assertNull(pick(entry.copy(fromBackup = true)))
        assertNull(pick(entry.copy(savedAt = "today")))
        assertNull(pick(entry.copy(verdict = DriverVerdict.ISSUES)))
        assertNull(history.workingSetup(title.copy(revision = "9"), device, listOf(entry)))
        assertNull(history.workingSetup(title, device.copy(eden = "other"), listOf(entry)))
        assertNull(EdenTests(listOf(issue)).workingSetup(title, device, listOf(entry)))
        val priorSystem = saved.copy(choice = null)
        val failedCustom = saved.copy(verdict = DriverVerdict.ISSUES, testedAt = 1002)
        val system = EdenTests(listOf(failedCustom), mapOf(title.id to priorSystem))
        assertEquals(EdenWorkingSetup(null), system.workingSetup(title, device, emptyList()))
    }

    @Test fun invalidInputCannotTurnIntoADifferentValidGame() {
        // Uppercasing the ligature before checking the original input used to turn it into two F digits.
        assertNull(EdenTitle.create("A", "01DD0000000010ﬀ", "1"))
        assertNull(EdenTitle.create("A", "01DD000000001000", "1".repeat(49)))
        assertNull(EdenTitle.create("/storage/games/test.nsp", "01DD000000001000", "1"))
        assertEquals(title, EdenTitle.create(" Test A ", "  01dd000000001000 ", " 1.0.0 "))
    }

    @Test fun pasteKeepsOnlyTitleIdAndRevisionEvenWithTranslatedLabels() {
        val details = "Test A\nRuta - /private/games/file\nID del programa - 01dd000000001000\nDesarrollador - Example\nVersión - 1.0.0"
        assertEquals(title, EdenTitle.parse(details))
        assertEquals(title, EdenTitle.parse(details.replace("\n","\r\n")))
        assertNull(EdenTitle.parse(details.replace("01dd", "XXXX")))
        assertNull(EdenTitle.parse(details.replace("01dd000000001000", "0000000000000000")))
        assertNull(EdenTitle.parse(details + "\nExtra - ../../data"))
        assertNull(EdenTitle.parse(details.replace("1.0.0","unknown")))
        assertNull(EdenTitle.parse(details.replace("1.0.0","/storage/files")))
        assertNull(EdenTitle.parse(details.replace("Test A","content://example/rom")))
        val encoded = saved.encode()
        assertFalse(encoded.contains("content://"))
        assertEquals(saved, EdenRecord.decode(encoded))
        assertNull(EdenRecord.decode("{}"))
        assertNull(EdenRecord.decode(encoded.replace("WORKS", "NEW")))
    }

    @Test fun exactKnownResultNeverTransfersBetweenGamesVersionsDevicesOrBuilds() {
        assertTrue(saved.matches(title, device))
        assertFalse(saved.matches(title.copy(id = "01DD000000002000"), device))
        assertFalse(saved.matches(title.copy(revision = "1.0.1"), device))
        for (changed in listOf(device.copy(chip = "QCS8550"), device.copy(gpu = "Adreno 722"),
            device.copy(os = "OS patch"), device.copy(eden = "eden #2"), device.copy(page = 16384),
            device.copy(arm64 = false), device.copy(sdk = 34))) assertFalse(saved.matches(title, changed))
        assertFalse(saved.copy(verdict = DriverVerdict.ISSUES).matches(title, device))
        assertFalse(saved.copy(verdict = DriverVerdict.UNTESTED).matches(title, device))
        assertFalse(device.copy(gpu = "Adreno 7xx (manual)").supportsCustom)
        assertFalse(device.copy(chip = "unknown").supportsCustom)
        assertFalse(device.copy(gpu = "Virtual GPU").supportsCustom)
        assertFalse(device.copy(eden = "").supportsCustom)
        assertFalse(device.copy(gpu = "Mali-G715").supportsCustom)
        assertTrue(saved.copy(choice = null).matches(title, device))
        assertNull(saved.copy(choice = null).resolve(listOf(entry), title, device))
    }

    @Test fun twoStoredGamesKeepDifferentDriversAcrossReopensAndFailures() {
        val otherGame = EdenTitle("Test B", "01DD000000002000", "1.0.3")
        val other = entry.copy(asset = asset.copy(id = 125, name = "v863.1.zip",
            downloadUrl = "https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/download/v863.1/v863.1.zip",
            sha256 = "b".repeat(64)), creator = "StevenMXZ", releaseTitle = "Qualcomm Driver v863.1",
            releaseUrl = "https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/tag/v863.1")
        val second = saved.copy(title = otherGame, choice = EdenChoice.of(other))
        val downloads = listOf(other, entry)
        val history = listOf(saved, second).associate { it.title.id to it.encode() }.toMutableMap()
        fun select(game: EdenTitle) = history[game.id]?.let(EdenRecord::decode)?.resolve(downloads, game, device)
        assertEquals(entry, select(title))
        assertEquals(other, select(otherGame))
        assertEquals(entry, select(title))
        assertNull(select(otherGame.copy(revision = "1.0.4")))
        history[otherGame.id] = second.copy(verdict = DriverVerdict.ISSUES).encode()
        assertNull(select(otherGame))
        assertEquals(entry, select(title))
    }

    @Test fun aNewFileAtTheSameAddressCannotInheritSuccess() {
        val match = saved.resolve(listOf(entry), title, device)
        assertEquals(entry, match)
        assertEquals(entry.copy(pinned = true), saved.resolve(listOf(entry.copy(pinned = true)), title, device))
        val new = entry.copy(asset = asset.copy(id = 124))
        assertNull(saved.resolve(listOf(entry, new), title, device))
        for (changed in listOf(new, entry.copy(asset = asset.copy(sha256 = "b".repeat(64))),
            entry.copy(asset = asset.copy(sizeBytes = 999)), entry.copy(asset = asset.copy(name = "change.zip")),
            entry.copy(asset = asset.copy(sha256 = null)), entry.copy(asset = asset.copy(id = 0)),
            entry.copy(fromBackup = true), entry.copy(relinked = true), entry.copy(removedByUser = true),
            entry.copy(verdict = DriverVerdict.ISSUES), entry.copy(documentUri = null),
            entry.copy(savedAt = "2026-12-02T00:00:00Z"), entry.copy(documentUri = "file:///tmp/driver.zip"),
            entry.copy(results = listOf(GameResult("Test A", "Eden", "Adreno 740", DriverVerdict.ISSUES, "", "later"))))) {
            assertNull(saved.resolve(listOf(changed), title, device))
        }
        assertFalse(edenEligible(entry, device.copy(gpu = "Adreno 722")))
        assertFalse(edenEligible(entry.copy(asset = asset.copy(downloadUrl =
            asset.downloadUrl.replace(repo,"Other/Drivers"))), device))
        assertFalse(edenEligible(entry.copy(asset = asset.copy(downloadUrl =
            asset.downloadUrl.replace(repo,"Droid-Deck/Drivers"))), device))
    }

    @Test fun releaseMustHaveBeenEligibleAtDownloadAndBackupsCannotAttestIt() {
        val real = DriverRelease(repo, "KIMCHI", "v1", "A740", "", entry.releaseUrl, false, listOf(asset))
        val gpu = DeviceProfile("Adreno 740", 7)
        assertEquals("Adreno 740", confirmedGpuForEden(real, asset, gpu, 33))
        assertNull(confirmedGpuForEden(real.copy(prerelease = true), asset, gpu, 33))
        assertNull(confirmedGpuForEden(real.copy(tag = "v1-test"), asset, gpu, 33))
        assertNull(confirmedGpuForEden(real, asset.copy(id = 15), gpu, 33))
        assertNull(confirmedGpuForEden(real.copy(assets = listOf(asset, asset)), asset, gpu, 33))
        assertNull(confirmedGpuForEden(real, asset, DeviceProfile("Adreno 722", 7), 33))
        assertNull(confirmedGpuForEden(real, asset, DeviceProfile("Adreno 7xx", 7), 33))
        assertNull(confirmedGpuForEden(null, asset, gpu, 33))
        assertNull(saved.resolve(listOf(entry.copy(confirmedGpu = null)), title, device))
        assertTrue(edenCanReview(entry.copy(confirmedGpu = null), device))
        assertFalse(edenCanReview(entry, device.copy(gpu = "Adreno 722")))
        val stored = DriverLibrary.encode(entry)
        assertEquals(entry, DriverLibrary.decode(stored))
        val export = DriverLibrary.backup(listOf(entry))
        assertFalse(export.contains("confirmedGpu"))
        val bogus = org.json.JSONObject(export)
        bogus.getJSONArray("entries").getJSONObject(0).put("confirmedGpu","Adreno 740")
        assertNull(DriverLibrary.importRows(bogus.toString()).single().confirmedGpu)
    }

    @Test fun aManualFileCanBeReviewedWithoutTurningIntoASuggestion() {
        val manual = entry.copy(confirmedGpu = null)
        assertEquals(manual, saved.lastFile(listOf(manual), title, device))
        assertNull(saved.resolve(listOf(manual), title, device))
        assertNull(saved.lastFile(listOf(manual), title.copy(revision = "2.0"), device))
        assertNull(saved.lastFile(listOf(manual), title, device.copy(chip = "QCS8550")))
        assertFalse(device.copy(chip = "n/a").supportsCustom)
        assertFalse(device.copy(chip = "null").supportsCustom)
        assertFalse(device.copy(sdk = 30).supportsCustom)
    }

    @Test fun customResultsNeedAReadBackFromEdenEvenIfItsIniNamesTheRightZip() {
        val chosen = edenPickerKey(title, device, entry, false)
        val confirmed = EdenSelection(EdenSelection.Kind.FILE, file).updateGameChecks(emptyList(), title.id, file, chosen)
        assertEquals(EdenTestStatus.NEEDS_COPY, edenTestStatus(title, device, chosen, entry, false, emptyList()))
        assertEquals(EdenTestStatus.NEEDS_COPY, edenTestStatus(title, device, chosen, entry, false, confirmed))
        for (other in listOf(edenPickerKey(title.copy(revision = "2.0.0"), device, entry, false),
            edenPickerKey(title, device, entry.copy(savedAt = "later"), false),
            edenPickerKey(title, device, null, false), edenPickerKey(title, device, entry, true))) {
            assertEquals(EdenTestStatus.NEEDS_COPY, edenTestStatus(title, device, chosen, entry, false, confirmed, other))
        }
        assertEquals(EdenTestStatus.READY, edenTestStatus(title, device, chosen, entry, false, confirmed, chosen))
        assertEquals(EdenTestStatus.MISMATCH, edenTestStatus(title, device, chosen, entry, false, listOf(title.id + ":"), chosen))
        val system = edenPickerKey(title, device, null, false)
        assertEquals(EdenTestStatus.READY, edenTestStatus(title, device, system, null, true, emptyList()))
    }

    @Test fun aHandoffNeverFollowsAReplacementOrMistakesAMissingZipForSystem() {
        val chosen = edenPickerKey(title, device, entry, folder = false)
        fun status(file: SavedDriver?, system: Boolean = false, blocked: List<String> = emptyList()) =
            edenTestStatus(title, device, chosen, file, system, blocked, chosen)
        assertEquals(EdenTestStatus.READY, status(entry))
        assertEquals(EdenTestStatus.READY, status(entry.copy(notes = "other notes")))
        assertEquals(EdenTestStatus.STALE, status(entry.copy(savedAt = "new file")))
        assertEquals(EdenTestStatus.STALE, status(null))
        assertEquals(EdenTestStatus.STALE, status(null, system = true))
        assertEquals(EdenTestStatus.MISMATCH, status(entry, blocked = listOf(title.id + ":")))
        assertEquals(EdenTestStatus.READY, status(entry, blocked = listOf("another game")))
        assertEquals(EdenTestStatus.STALE, edenTestStatus(title, device.copy(eden = "new build"), chosen, entry, false, emptyList()))
        assertEquals(EdenTestStatus.STALE, edenTestStatus(title, device, null, entry, false, emptyList()))
    }

    @Test fun anInconclusiveSelectionBlocksAllResultsForThisGameUntilItIsRechecked() {
        val systemKey = edenPickerKey(title, device, null, folder = false)
        val zipKey = edenPickerKey(title, device, entry, folder = false)
        val other = "01DD000000002000:"
        for (kind in listOf(EdenSelection.Kind.UNKNOWN, EdenSelection.Kind.INHERITED, EdenSelection.Kind.SYSTEM)) {
            val mismatch = EdenSelection(kind).updateGameChecks(listOf(other), title.id, file, zipKey)
            assertEquals(listOf(other, title.id + ":"), mismatch)
            assertEquals(EdenTestStatus.MISMATCH, edenTestStatus(title, device, systemKey, null, true, mismatch))
            val confirmed = EdenSelection(EdenSelection.Kind.FILE, file).updateGameChecks(mismatch, title.id, file, zipKey)
            assertEquals(listOf(other, title.id + ":" + zipKey), confirmed)
            assertEquals(EdenTestStatus.READY, edenTestStatus(title, device, zipKey, entry, false, confirmed, zipKey))
            assertEquals(EdenTestStatus.MISMATCH, edenTestStatus(title, device, systemKey, null, true, confirmed))
            val system = EdenSelection(EdenSelection.Kind.SYSTEM).updateGameChecks(mismatch, title.id, null, systemKey)
            assertEquals(EdenTestStatus.READY, edenTestStatus(title, device, systemKey, null, true, system))
        }
    }

    @Test fun pickerApprovalCannotFollowChangesWhileDriverDriverIsInTheBackground() {
        val request = edenPickerKey(title, device, entry, folder = true)
        assertEquals(request, edenPickerKey(title.copy(), device.copy(), entry.copy(notes = "Updated"), true))
        assertNotEquals(request, edenPickerKey(title, device, entry, false))
        assertNotEquals(request, edenPickerKey(title, device, null, false))
        assertNotEquals(request, edenPickerKey(title.copy(id = "01DD000000002000"), device, entry, true))
        assertNotEquals(request, edenPickerKey(title.copy(revision = "1.1.0"), device, entry, true))
        assertNotEquals(request, edenPickerKey(title, device.copy(eden = "new install"), entry, true))
        assertNotEquals(request, edenPickerKey(title, device.copy(os = "new build"), entry, true))
        assertNotEquals(request, edenPickerKey(title, device, entry.copy(savedAt = "new download"), true))
        assertNotEquals(request, edenPickerKey(title, device, entry.copy(asset = asset.copy(id = 124)), true))
    }
}
