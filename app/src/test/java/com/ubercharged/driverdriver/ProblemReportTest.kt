package com.ubercharged.driverdriver

import java.net.URI
import java.net.URLDecoder
import org.junit.Assert.*
import org.junit.Test

class ProblemReportTest {
    private fun params(link: String) = link.substringAfter('?').split('&').map {
        it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
    }

    @Test fun destinationsCarryTheSameReviewedTextWithoutAdditionalParameters() {
        val message = "ZIP & #1 + 50% ? 🍀\nCafé 🎮 = yes &bcc=other@invalid.example"
        val draft = ProblemReport.create(ReportArea.HANDOFF, message, "한국어\n日本語", "Autopilot · Beta")
        val link = draft.github
        assertEquals("https://github.com/chosen-man/driver-driver/issues/new", link.substringBefore('?'))
        assertEquals(listOf("title" to draft.title, "body" to draft.body), params(link))
        assertNull(URI(link).fragment)
        assertEquals("mailto:hello@chosenman.studio", draft.email.substringBefore('?'))
        assertEquals(listOf("subject" to draft.title, "body" to draft.body), params(draft.email))
        assertTrue(draft.body.contains(message))
        assertTrue(draft.body.contains("한국어\n日本語"))
        assertTrue(draft.title.startsWith("[Autopilot beta]"))
        assertFalse(draft.title.contains('\n'))
        assertFalse(draft.title.contains('\r'))
    }

    @Test fun longReportsKeepAllTheTextAndOfferAnExplicitPasteRoute() {
        val body = "長い説明".repeat(450)
        val report = ProblemReport.create(ReportArea.APP, body, "", "Driver Driver")
        assertTrue(report.body.contains(body))
        assertTrue(report.github.length > ProblemReport.LINK_LIMIT)
        assertTrue(report.email.length > ProblemReport.LINK_LIMIT)
        assertEquals(listOf("title" to report.title), params(report.githubTitleOnly))
        assertTrue(report.githubTitleOnly.length < ProblemReport.LINK_LIMIT)
        assertFalse(report.title.contains("Autopilot"))
    }

    @Test fun noUserSuppliedHeaderAndNoBrokenSurrogates() {
        val draft = ProblemReport.create(ReportArea.APP, "x".repeat(67) + "🎮".repeat(240) + "\r\ncc:abc", "", "Driver Driver")
        assertFalse(draft.title.contains("cc:"))
        assertEquals(draft.title, params(draft.github).first().second)
        assertTrue(draft.title.length < 140)
        assertEquals("🎮", limitDraft("🎮🎮", 3))
        assertEquals("x", limitDraft("x🎮", 2))
    }

    @Test fun onlyRecognizedHardwareLabelsCanBeOfferedAndNothingIsAddedSilently() {
        assertEquals("Android API 33 · Adreno 740 · QCS8550", reportHardware(33, "Adreno 740", "QCS8550"))
        assertEquals("Android API 35 · Mali-G715", reportHardware(35, "Mali-G715", null))
        for (model in listOf("QCM6490", "Tensor", "Tensor G3", "Tensor G4")) {
            assertEquals("Android API 35 · $model", reportHardware(35, null, model))
        }
        for (raw in listOf("Tensor G5", "Tensor G3 - owner", "QCM6490 TEST", "My device", "https://somewhere", "Adreno 740 /private", "content://paths", "GPU unknown", "Adreno 7xx (manual)", "SMABCDEFG", "Adreno 740\nsecret")) {
            assertEquals("Android API 31", reportHardware(31, raw, raw))
        }
        val minimal = ProblemReport.create(ReportArea.APP, "Test", "", "Driver Driver 1.0")
        assertEquals("Test\n\nDriver Driver 1.0", minimal.body)
        assertFalse(minimal.body.contains("Android"))
    }
}
