package com.ubercharged.driverdriver

import org.junit.Assert.assertEquals
import org.junit.Test

class SimpleStepsTest {
    @Test fun backFromSavedFileRevisitsTheSuggestionAndFolderWithoutRequestingAnotherDownload() {
        val saved = GuideAction.INSTALL
        assertEquals(SimpleBack.DRIVER, saved.previousStep(false))
        val review = saved.reviewing(SimpleReview.DRIVER)
        assertEquals(GuideAction.REVIEW_DRIVER, review)
        assertEquals(SimpleBack.FOLDER, review.previousStep(false))
        val folder = saved.reviewing(SimpleReview.FOLDER)
        assertEquals(GuideAction.REVIEW_FOLDER, folder)
        assertEquals(SimpleBack.MODES, folder.previousStep(false))
        assertEquals(GuideAction.INSTALL, saved.reviewing(null))
    }

    @Test fun selectingAnExistingFolderResumesTheSuggestion() {
        val suggestion = GuideAction.DOWNLOAD
        assertEquals(SimpleBack.FOLDER, suggestion.previousStep(false))
        assertEquals(GuideAction.REVIEW_FOLDER, suggestion.reviewing(SimpleReview.FOLDER))
        assertEquals(suggestion, suggestion.reviewing(SimpleReview.DRIVER))
        assertEquals(SimpleBack.MODES, GuideAction.FOLDER.previousStep(false))
    }

    @Test fun backAfterTryAnotherCanRestoreThePreviousSuggestionEvenAtTheEndOfTheList() {
        assertEquals(SimpleBack.PREVIOUS, GuideAction.DOWNLOAD.previousStep(true))
        assertEquals(SimpleBack.PREVIOUS, GuideAction.NO_MATCH.previousStep(true))
        assertEquals(SimpleBack.DRIVER, GuideAction.INSTALL.previousStep(true))
        assertEquals(SimpleBack.PREVIOUS, GuideAction.REVIEW_DRIVER.previousStep(true))
        assertEquals(SimpleBack.MODES, GuideAction.NO_MATCH.previousStep(false))
    }

    @Test fun reviewingCannotBypassChecksOnTheActualFolderOrFile() {
        for (action in listOf(GuideAction.NO_MATCH, GuideAction.CHECKING, GuideAction.FOLDER, GuideAction.RESULT)) {
            for (review in SimpleReview.entries) assertEquals(action, action.reviewing(review))
        }
        assertEquals(GuideAction.DOWNLOAD, GuideAction.DOWNLOAD.reviewing(SimpleReview.DRIVER))
        assertEquals(GuideAction.TRANSFER, GuideAction.TRANSFER.reviewing(SimpleReview.DRIVER))
    }
}
