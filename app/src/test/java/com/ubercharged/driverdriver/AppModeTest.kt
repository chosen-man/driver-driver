package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class AppModeTest {
    @Test fun seeingOneTourDoesNotHideTheOtherAndBothCanReplay() {
        val done = setOf(AppMode.SIMPLE.name)
        assertTrue(AppMode.SIMPLE.showTour(emptySet()))
        assertFalse(AppMode.SIMPLE.showTour(done))
        assertTrue(AppMode.ADVANCED.showTour(done))
        assertTrue(AppMode.SIMPLE.showTour(done, replay = true))
        assertFalse(AppMode.ADVANCED.showTour(done + AppMode.ADVANCED.name))
    }

    @Test fun guidedDownloadMustBeCompleteBeforeEmulatorSteps() {
        assertFalse(TourStep.CREATORS in TourStep.forMode(AppMode.SIMPLE))
        assertTrue(TourStep.CREATORS in TourStep.forMode(AppMode.ADVANCED))
        assertEquals(TourStep.FILE, TourStep.resume("FILE", AppMode.SIMPLE))
        assertEquals(TourStep.RECOVERY, TourStep.resume("RECOVERY", AppMode.SIMPLE))
        assertEquals(TourStep.NO_MENU, TourStep.resume("NO_MENU", AppMode.SIMPLE))
        assertEquals(TourStep.FOLDER, TourStep.resume(null, AppMode.SIMPLE))
        assertEquals(TourStep.CREATORS, TourStep.resume("INTRO", AppMode.ADVANCED))
        assertEquals(TourStep.FOLDER, TourStep.resume("CREATORS", AppMode.SIMPLE))
        assertEquals(TourStep.CREATORS, TourStep.resume("unrecognized", AppMode.ADVANCED))
        assertFalse(TourStep.canImport(null, false))
        assertFalse(TourStep.canImport(FileCheck.CHANGED, false))
        assertFalse(TourStep.canImport(FileCheck.NO_HASH, false))
        assertFalse(TourStep.canImport(FileCheck.PRESENT, true))
        assertTrue(TourStep.canImport(FileCheck.PRESENT, false))
    }

    private val asset = DriverAsset(101, "Turnip-A740.zip", "https://github.com/test/test/releases/download/v1/test.zip", 4096, 7, "a".repeat(64))
    private val file = SavedDriver(asset, "test", "Turnip", "v1", documentUri = "content://file")
    private fun action(
        step: TourStep = TourStep.FILE, folder: Boolean? = true, saved: SavedDriver? = file,
        health: FileCheck? = FileCheck.PRESENT, busy: Boolean = false, available: Boolean = true,
        ready: Boolean = true, supported: Boolean = true, selected: String? = null,
    ) = guideAction(step, folder, ready, supported, if (available) asset else null, saved, health, busy, selected)

    @Test fun liveGuideWaitsForActualCreatorChoiceAndWritableFolder() {
        assertEquals(GuideAction.CREATORS, action(TourStep.CREATORS, folder = false))
        assertEquals(GuideAction.CHECKING, action(folder = null))
        assertEquals(GuideAction.FOLDER, action(folder = false, saved = null))
        assertEquals(GuideAction.FOLDER, action(TourStep.IMPORT, folder = false))
        assertEquals(GuideAction.DOWNLOAD, action(TourStep.FOLDER, saved = null))
        assertEquals(GuideAction.NO_MATCH, action(supported = false, folder = false))
        assertEquals(GuideAction.NO_MATCH, action(available = false))
    }

    @Test fun liveGuideOnlyFollowsTheExactArchiveAndWaitsForBothObservers() {
        assertEquals(GuideAction.CHECKING, action(ready = false))
        assertEquals(GuideAction.CHECKING, action(health = null))
        assertEquals(GuideAction.TRANSFER, action(busy = true))
        assertEquals(GuideAction.DOWNLOAD, action(saved = file.copy(documentUri = null)))
        assertEquals(GuideAction.DOWNLOAD, action(saved = file.copy(asset = asset.copy(id = 102))))
        assertEquals(GuideAction.DOWNLOAD, action(health = FileCheck.CHANGED))
        assertEquals(GuideAction.NO_MATCH, action(selected = "another upload"))
        assertEquals(GuideAction.INSTALL, action(selected = asset.archiveKey))
        assertEquals(GuideAction.INSTALL, action(TourStep.FOLDER))
    }

    @Test fun openingInstallStepsDoesNotRecordOrAssumeAnEmulatorResult() {
        assertEquals(GuideAction.INSTALL, action(TourStep.IMPORT))
        assertEquals(GuideAction.RESULT, action(TourStep.TEST, folder = null, ready = false))
        assertEquals(GuideAction.RESULT, action(TourStep.RECOVERY))
        assertEquals(GuideAction.RESULT, action(TourStep.NO_MENU))
    }

    @Test fun onlyAnExplicitEmulatorLaunchResumesAtTheQuestion() {
        assertEquals(TourStep.IMPORT, TourStep.resume("IMPORT", AppMode.SIMPLE))
        assertEquals(TourStep.TEST, TourStep.resume("HANDOFF", AppMode.SIMPLE))
        assertEquals(TourStep.TEST, TourStep.resume("HANDOFF", AppMode.ADVANCED))
        assertEquals(TourStep.FILE, TourStep.resume("FILE", AppMode.SIMPLE))
    }

    @Test fun firstRunSurvivesRestartAndUpgradesKeepTheirControls() {
        assertNull(AppMode.restore(null, existingInstall = false))
        assertNull(AppMode.restore("CHOOSING", existingInstall = true))
        assertEquals(AppMode.ADVANCED, AppMode.restore(null, existingInstall = true))
        assertEquals(AppMode.SIMPLE, AppMode.restore("SIMPLE", existingInstall = true))
        assertEquals(AppMode.ADVANCED, AppMode.restore("ADVANCED", existingInstall = false))
        assertNull(AppMode.restore("invalid", existingInstall = true))
    }
}
