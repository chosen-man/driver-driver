package com.ubercharged.driverdriver

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AppReleaseTest {
    private val base = "https://github.com/chosen-man/driver-driver/releases"
    private val apk = "Driver-Driver-v0.10.0.apk"
    private fun sample() = JSONObject().apply {
        put("draft", false)
        put("prerelease", false)
        put("tag_name", "v0.10.0")
        put("html_url", "$base/tag/v0.10.0")
        put("assets", JSONArray().put(JSONObject().apply {
            put("name", apk)
            put("size", 12000)
            put("state", "uploaded")
            put("browser_download_url", "$base/download/v0.10.0/$apk")
        }))
    }

    @Test fun comparesNumbersInsteadOfSortingVersionStrings() {
        val release = requireNotNull(AppRelease.fromGitHub(sample()))
        assertEquals("$base/tag/v0.10.0", release.page)
        assertTrue(release.newerThan("0.9.99"))
        assertFalse(release.newerThan("0.10.0"))
        assertFalse(release.newerThan("1.0.0"))
        assertFalse(release.newerThan("bad"))
        assertTrue(AppRelease.parse("1.0.10")!!.newerThan("1.0.9"))
    }

    @Test fun skipsDraftsPrereleasesAndMalformedTags() {
        for (flag in listOf("draft", "prerelease")) {
            assertNull(AppRelease.fromGitHub(sample().put(flag, true)))
            assertNull(AppRelease.fromGitHub(sample().apply { remove(flag) }))
        }
        listOf("v2.0", "v0.10.0-beta", "1.1.2", "v0.01.1", "v999999999999.1.0", "v1.2.3/other").forEach {
            assertNull(AppRelease.fromGitHub(sample().put("tag_name", it)))
        }
    }

    @Test fun requiresThePublishedAppApkAndOfficialUrls() {
        assertNull(AppRelease.fromGitHub(sample().put("assets", JSONArray())))
        assertNull(AppRelease.fromGitHub(sample().put("html_url", "https://example.org/")))
        for ((key, value) in mapOf("name" to "preview.apk", "state" to "starter",
            "size" to 0, "browser_download_url" to "$base/download/v0.9.2/$apk")) {
            val data = sample()
            data.getJSONArray("assets").getJSONObject(0).put(key, value)
            assertNull(AppRelease.fromGitHub(data))
        }
    }

    @Test fun alertRespectsPermissionOptOutAndDismissalPerVersion() {
        val release = AppRelease.fromGitHub(sample())
        val pending = AppUpdateState(available = release)
        assertEquals(release, pending.banner)
        assertFalse(pending.shouldNotify(null))
        val allowed = pending.copy(notificationsAllowed = true)
        assertTrue(allowed.shouldNotify(null))
        assertFalse(allowed.shouldNotify("0.10.0"))
        assertTrue(allowed.copy(dismissed = "0.9.1").shouldNotify("0.9.1"))
        assertFalse(allowed.copy(dismissed = "0.10.0").shouldNotify(null))
        assertNull(allowed.copy(automatic = false).banner)
        assertFalse(allowed.copy(automatic = false).shouldNotify(null))
        assertFalse(allowed.copy(available = null).shouldNotify(null))
    }

    @Test fun avoidsRepeatedChecksAndRecoversAfterFailuresAndClockChanges() {
        val state = AppUpdateState(checkedAt = 100)
        assertTrue(state.due(100, 0))
        assertFalse(state.due(200, 100))
        assertTrue(state.due(100 + 6 * 3600000, 100))
        assertFalse(state.due(250, 200))
        assertTrue(state.due(200 + 30 * 60000, 200))
        assertTrue(state.due(10, 100))
        assertFalse(state.copy(automatic = false).due(10, 0))
    }

    @Test fun updateErrorsHaveStableCodesAndDiscardOldFreeText() {
        assertNull(UpdateProblem.restore(null))
        UpdateProblem.entries.forEach { assertEquals(it, UpdateProblem.restore(it.name)) }
        assertEquals(UpdateProblem.UNAVAILABLE, UpdateProblem.restore("old error in another language"))
        assertEquals(UpdateProblem.OFFLINE, updateProblem(java.net.SocketTimeoutException()))
        assertEquals(UpdateProblem.LIMIT, updateProblem(ReleaseCheckFailure(UpdateProblem.LIMIT)))
        assertEquals(UpdateProblem.UNAVAILABLE, updateProblem(org.json.JSONException("unexpected response")))
    }
}
