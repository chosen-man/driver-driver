package com.ubercharged.driverdriver

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DroidDeckFeedTest {
    private val digest = "81f2a3a740b23e3fc7e9b0b4b3184967d2a43a31cffd96b49ab7c584e7dcc352"
    private val tag = "DD-Turnip-v1.9.0"
    private val file = "DD-Turnip-Emu-v1.9.0.zip"
    private val link = "https://gitlab.com/api/v4/projects/90847668/packages/generic/release-files/$tag/$file"
    private fun row() = JSONObject("""{"tag_name":"$tag","upcoming_release":false,"released_at":"2026-12-28T22:34:38.116Z",
        "assets":{"links":[{"id":13,"link_type":"package","name":"$tag.zip","url":"ignore"},
        {"id":19,"link_type":"package","name":"$file","url":"$link"}]}}""")
    private fun parse() = requireNotNull(DroidDeckFeed.parse(row()) { url ->
        assertEquals(link, url)
        2727825L to digest
    })

    @Test fun checksumLabelsDistinguishGitLabFromLookalikeGitHubProjects() {
        val asset = parse().assets.single()
        val github = asset.copy(downloadUrl = "https://github.com/DroidDeck/Drivers/releases/download/$tag/$file")
        assertEquals("SHA-256 · GitLab", asset.publishedChecksumLabel())
        assertEquals("SHA-256 · GitHub", github.publishedChecksumLabel())
        assertNull(github.copy(sha256 = null).publishedChecksumLabel())
        assertEquals("SHA-256", asset.copy(downloadUrl = "https://other.test/$file").publishedChecksumLabel())
    }

    @Test fun onlyVerifiedEmulatorArchiveIsEligibleForManualReviewAndBackup() {
        val release = parse()
        val asset = release.assets.single()
        assertEquals(file, asset.name)
        assertEquals(DriverCatalog.DROID, asset.repository())
        assertEquals(tag, DroidDeckFeed.tagFor(asset))
        assertFalse(DownloadPolicy.automatic(release, asset, DeviceAdvisor.Match.EXACT, 35))
        assertTrue(DeviceAdvisor.gpuMatches(listOf(release), DeviceProfile("Adreno 740", 7), 35).isEmpty())
        val row = SavedDriver(asset, "DroidDeck", tag, release.htmlUrl, notes = "Kept")
        val restored = DriverLibrary.importRows(DriverLibrary.backup(listOf(row))).single()
        assertTrue(restored.fromBackup)
        assertEquals(asset, restored.asset)
        assertEquals("DroidDeck", restored.creator)
        val device = DeviceProfile("Adreno 740", 7)
        val review = reviewArchive(ArchiveRequest(row, release, false), device, device, 35, true, false, false)
        assertNull(review.blocked)
        assertTrue(review.needsReview)
    }

    @Test fun unexpectedLinksAndAmbiguousReleasesNeverStartNetworkRequests() {
        val variants = listOf(
            row().put("upcoming_release", true), row().put("tag_name", "DD-Turnip-v1.9.0-rc"),
            row().apply { getJSONObject("assets").getJSONArray("links").remove(1) },
            row().apply { getJSONObject("assets").getJSONArray("links").apply { put(getJSONObject(1)) } },
        ) + listOf(link + "?x", link + "/more", link.replace("90847668", "1"), link.replace("gitlab.com","other.test"),
            link.replace("https:", "http:"), link.replace("Emu-", "")).map { url ->
            row().apply { getJSONObject("assets").getJSONArray("links").getJSONObject(1).put("url", url) }
        }
        variants.forEach { assertNull(DroidDeckFeed.parse(it) { error("unexpected request") }) }
        val asset = parse().assets.single()
        assertNull(asset.copy(downloadUrl = link + "#other").repository())
        assertNull(asset.copy(sha256 = null).repository())
        assertNull(asset.copy(name = "unrelated.zip").repository())
    }

    @Test fun retiredArchivesRemainReadableButCannotBeFetchedFromAReusedRepository() {
        val release = parse()
        val old = release.assets.single().copy(downloadUrl = "https://github.com/Droid-Deck/Drivers/releases/download/$tag/$file")
        val row = SavedDriver(old, "Droid-Deck", tag, "", notes = "Original", pinned = true)
        val backup = DriverLibrary.importRows(DriverLibrary.backup(listOf(row))).single()
        assertEquals(old.archiveKey, backup.asset.archiveKey)
        val device = DeviceProfile("Adreno 740", 7)
        assertEquals(R.string.archived_summary,
            reviewArchive(ArchiveRequest(row, null, true), device, device, 35, true, false, false).blocked?.id)
        val client = GitHubClient()
        assertThrows(AppFailure::class.java) { client.resolve(old) }
        assertThrows(AppFailure::class.java) { client.openDownload(old) }
        assertThrows(AppFailure::class.java) { client.release("WINNATIVE-EMU/Drivers", tag) }
    }

    private fun version(version: String) = JSONObject(row().toString().replace("1.9.0", version))

    @Test fun aFailedOldFileDoesNotHideANewerVerifiedDroidDeckRelease() {
        val rows = org.json.JSONArray().put(version("2.0.0")).put(row())
        val page = DroidDeckFeed.page(rows) { url ->
            if (url == link) throw java.io.IOException("private")
            12345L to digest
        }
        assertEquals("DD-Turnip-v2.0.0", page.releases.single().tag)
        assertEquals(R.string.files_unverified, page.failures.getValue(DriverCatalog.DROID).message.id)
        assertTrue(page.failures.getValue(DriverCatalog.DROID).retryable)
        val repos = setOf(DriverCatalog.DROID)
        assertEquals(page.releases, DriverCatalog.mergeReleases(listOf(parse()), page, repos, repos))
        assertFalse(page.failures.toString().contains("private"))
    }

    @Test fun notifyOnlyCanUseTheVerifiedNewestReleaseWhenAnOlderFileFails() {
        val latest = version("2.0.0").put("released_at", "2026-12-30T00:00:00Z")
        val page = DroidDeckFeed.page(org.json.JSONArray().put(latest).put(row())) { url ->
            if (url == link) throw java.io.IOException("older ZIP unavailable")
            12345L to digest
        }
        val candidate = page.releases.single()
        val issue = page.failures.getValue(DriverCatalog.DROID)
        assertTrue(candidate.checkInBackground("Notify", issue))
        for (rule in listOf("Off", "Download", "Balanced", "Performance"))
            assertFalse(candidate.checkInBackground(rule, issue))
        assertFalse(candidate.checkInBackground("Notify", Problem(msg(R.string.needs_refresh))))
        assertFalse(candidate.copy(sourceRepo = "other/project").checkInBackground("Notify", issue))
        assertTrue(parse().checkInBackground("Notify", null))
        assertFalse(parse().checkInBackground("Off", null))
    }

    @Test fun partialOrAmbiguousNewerDriverCannotTriggerAnOldUpdateNotification() {
        for (date in listOf("2026-12-30T00:00:00Z", "invalid", row().getString("released_at"))) {
            val unverified = version("2.0.0").put("released_at", date)
            val rows = org.json.JSONArray().put(row()).put(unverified)
            val page = DroidDeckFeed.page(rows) { url -> 12345L to if (url == link) digest else "missing" }
            assertFalse(page.releases.single().checkInBackground("Notify", page.failures.getValue(DriverCatalog.DROID)))
        }
    }

    @Test fun aDamagedRowNeverBypassesVerificationOrPoisonsItsNeighbors() {
        val broken = version("1.8.0").put("released_at", "invalid")
        val rows = org.json.JSONArray().put(broken).put(version("2.0.0")).put(row())
        var checks = 0
        val page = DroidDeckFeed.page(rows) { url ->
            checks++
            12345L to if (url == link) digest else "missing"
        }
        assertEquals(2, checks)
        assertEquals(tag, page.releases.single().tag)
        assertEquals(Problem(msg(R.string.files_unverified)), page.failures.getValue(DriverCatalog.DROID))
        val bad = DroidDeckFeed.page(org.json.JSONArray().put(row())) { 0L to digest }
        assertTrue(bad.releases.isEmpty())
        assertEquals(R.string.checksum_changed, bad.failures.getValue(DriverCatalog.DROID).message.id)
    }

    @Test fun metadataRequestsAreBoundedAndAnUnrelatedReleaseDoesNotCauseAnError() {
        var checks = 0
        val rows = org.json.JSONArray().put(row().put("tag_name", "unrelated"))
        repeat(12) { rows.put(version("3.0.$it")) }
        val page = DroidDeckFeed.page(rows) { checks++; 999L to digest }
        assertEquals(5, checks)
        assertEquals(5, page.releases.size)
        assertTrue(page.failures.isEmpty())
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            DroidDeckFeed.page(rows) { throw java.util.concurrent.CancellationException() }
        }
    }

    @Test fun sizeAndPublishedHashAreRequired() {
        listOf(1L to "", 0L to digest, Long.MAX_VALUE to digest, 2L to "z".repeat(64)).forEach { info ->
            assertThrows(AppFailure::class.java) { DroidDeckFeed.parse(row()) { info } }
        }
    }

    @Test fun anOlderReportCannotSilentlyReferToANewPublisherOrHost() {
        val release = parse()
        val file = release.assets.single()
        assertTrue(EmuReadyClient.matchingAssets("[DroidDeck] v1.9.0|||" + file.name, listOf(release)).isEmpty())
    }
}
