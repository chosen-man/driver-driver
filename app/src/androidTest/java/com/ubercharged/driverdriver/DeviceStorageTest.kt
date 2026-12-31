package com.ubercharged.driverdriver

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest
import java.util.UUID

/** All preferences, storage names and test bytes are private to this fixture. No network or sign-in. */
@RunWith(AndroidJUnit4::class)
class DeviceStorageTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val creator = "DDTest-" + UUID.randomUUID().toString().take(12)
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int) = app.getSharedPreferences(creator + name, mode)
    }
    private val payload = ByteArray(140000) { (it % 251).toByte() }
    private val hash = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
    private val asset = DriverAsset(12, "build.zip",
        "https://github.com/$creator/files/releases/download/v1/build.zip", payload.size.toLong(), 1, hash)
    private val entry = SavedDriver(asset, creator, "Build", "", notes = "Keep this", pinned = false)
    private val cleanup = mutableListOf<Uri>()

    @After fun cleanFixture() {
        cleanup.forEach { app.contentResolver.delete(it, null, null) }
        app.deleteSharedPreferences(creator + "eden_results_v1")
        app.deleteSharedPreferences(creator + "driver_driver_auth")
        app.deleteSharedPreferences(creator + "driver_library")
        app.deleteSharedPreferences(creator + "driver_driver")
        app.deleteSharedPreferences(creator + "catalog_cache")
        app.deleteSharedPreferences(creator + "github_quota")
    }

    @Test fun workerAndUiSkipRetiredFeedsWithoutLosingOtherPreferencesOrTheLibrary() {
        val retired = setOf("winnative-Emu/DRIVERS", "Droid-Deck/Drivers")
        val custom = "Other/Drivers"
        val raw = context.getSharedPreferences("driver_driver", Context.MODE_PRIVATE)
        raw.edit().putStringSet("enabled_repos", retired + custom)
            .putStringSet("custom_repos", retired + custom).putString("rule:$custom", "Off").apply()
        val old = entry.copy(asset = asset.copy(downloadUrl =
            "https://github.com/Droid-Deck/Drivers/releases/download/v1/build.zip"), pinned = true)
        DriverLibrary(context).save(old)
        val prefs = AppPreferences(context)
        assertEquals(setOf(custom), prefs.enabledRepos) // WorkManager can start before MainActivity.
        repeat(2) { prefs.configureCreators(DeviceProfile("Adreno 740", 7)) }
        assertEquals(setOf(custom), prefs.enabledRepos)
        assertEquals(setOf(custom), prefs.customRepos)
        assertEquals(setOf(custom), raw.getStringSet("enabled_repos", null))
        assertEquals(setOf(custom), raw.getStringSet("custom_repos", null))
        assertEquals("Off", prefs.rule(custom))
        val saved = DriverLibrary(context).all().single()
        assertEquals(old.asset, saved.asset)
        assertTrue(saved.pinned)
        assertEquals(old.notes, saved.notes)
        raw.edit().putStringSet("enabled_repos", retired).apply()
        prefs.configureCreators(DeviceProfile("Adreno 740", 7))
        assertTrue(prefs.enabledRepos.isEmpty())
        assertTrue(GitHubClient(context = context).loadSavedCatalog(
            retired.map { DriverSource(it, "old") }).failures.isEmpty())
    }

    @Test fun edenGrantsAreNarrowAndHistoryIsIndependentOfBackupsAndOtherGames() {
        val a = EdenTitle("Test A", "01DD000000001000", "1.0")
        val b = EdenTitle("Test B", "01DD000000002000", "1.0")
        val authority = "dev.eden.eden_emulator.user"
        val tree = android.provider.DocumentsContract.buildTreeDocumentUri(authority, "root/gpu_drivers")
        val doc = android.provider.DocumentsContract.buildDocumentUri(authority, "root/config/custom/" + a.id + ".ini")
        assertTrue(EdenBridge.isFolder(tree))
        assertTrue(EdenBridge.isSettings(doc, a))
        assertFalse(EdenBridge.isSettings(doc, b))
        assertFalse(EdenBridge.isSettings(doc.buildUpon().fragment("other").build(), a))
        assertFalse(EdenBridge.isFolder(tree.buildUpon().authority("test.invalid").build()))
        assertFalse(EdenBridge.isFolder(android.provider.DocumentsContract.buildTreeDocumentUri(authority,"root")))
        assertFalse(EdenBridge.isFolder(doc))
        assertEquals(0, EdenBridge.chooseSettings().flags and android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertEquals(0, EdenBridge.chooseFolder().flags and android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        val history = EdenHistory(context)
        val device = EdenDevice("SM8550", "Adreno 740", "OS", "build", 33, 4096, true)
        val original = EdenRecord(a, device, EdenChoice.of(entry), DriverVerdict.WORKS, 1)
        val other = EdenRecord(b, device, null, DriverVerdict.WORKS, 2)
        history.remember(original)
        history.remember(other)
        val issue = original.copy(verdict = DriverVerdict.ISSUES, testedAt = 3)
        history.remember(issue)
        assertEquals(listOf(issue, other), EdenHistory(context).all())
        assertFalse(DriverLibrary.backup(listOf(entry)).contains(a.id))
        history.forget(original)
        assertEquals(listOf(issue, other), history.all())
        history.forget(issue)
        assertEquals(listOf(other), history.all())
        assertThrows(IllegalArgumentException::class.java) { history.remember(original.copy(verdict = DriverVerdict.UNTESTED)) }
    }

    @Test fun anOlderWorkingSetupSurvivesAnIssueAcrossReopensAndForgetRemovesBoth() {
        val game = EdenTitle("Test A", "01DD000000001000", "1.0")
        val device = EdenDevice("SM8550", "Adreno 740", "OS", "build", 33, 4096, true)
        val first = EdenRecord(game, device, null, DriverVerdict.WORKS, 100)
        val issue = first.copy(choice = EdenChoice.of(entry), verdict = DriverVerdict.ISSUES, testedAt = 101)
        val history = EdenHistory(context)
        // Seed a beta.3 record without a recovery entry.
        val preferences = context.getSharedPreferences("eden_results_v1", Context.MODE_PRIVATE)
        preferences.edit().putString(game.id, first.encode()).apply()
        history.remember(issue, first)
        val reader = EdenHistory(context)
        assertEquals(listOf(issue), reader.all())
        assertEquals(first, reader.snapshot().recovery[game.id])
        val stale = runCatching { history.remember(first.copy(testedAt = 102), first) }.exceptionOrNull()
        assertEquals(R.string.stale_entry, (stale as AppFailure).problem.message.id)
        reader.forget(first)
        assertEquals(issue, history.all().single())
        assertEquals(first, history.snapshot().recovery[game.id])
        reader.forget(issue)
        assertTrue(history.all().isEmpty())
        assertTrue(history.snapshot().recovery.isEmpty())
        assertTrue(preferences.all.isEmpty())
    }

    @Test fun walkthroughRetainsProgressByModeThenClearsOnlyFinishedMode() {
        val simple = AppMode.SIMPLE
        val advanced = AppMode.ADVANCED
        val prefs = AppPreferences(context)
        assertNull(prefs.initialMode())
        prefs.configureCreators(DeviceProfile("Mali-G715", null))
        assertNull(AppPreferences(context).initialMode())
        assertEquals(setOf(DriverCatalog.PANVK), prefs.enabledRepos)
        prefs.chooseMode(simple)
        val skips = listOf("https://github.com/a/b/releases/tag/2", "https://github.com/a/b/releases/tag/1")
        prefs.saveTour(simple, "FILE", "key", skips, SimpleReview.FOLDER)
        prefs.chooseMode(advanced)
        prefs.saveTour(advanced, "DONE", "other", verdict = DriverVerdict.ISSUES)
        val restored = AppPreferences(context)
        assertEquals(advanced, restored.initialMode())
        assertEquals(DriverVerdict.ISSUES, restored.tourVerdict(advanced))
        restored.finishTour(advanced)
        restored.chooseMode(simple)
        assertEquals(skips, restored.tourSkips(simple))
        assertEquals(SimpleReview.FOLDER, restored.tourReview(simple))
        assertEquals("key", restored.tourKey(simple))
        assertEquals(DriverVerdict.UNTESTED, restored.tourVerdict(advanced))
        restored.finishTour(simple)
        assertTrue(restored.tourSkips(simple).isEmpty())
        assertNull(restored.tourReview(simple))
        assertNull(restored.tourKey(simple))
    }

    @Test fun undoNeverOverwritesANewerNote() {
        val library = DriverLibrary(context)
        library.save(entry)
        library.forget(entry)
        library.undoForget(entry)
        library.forget(entry)
        library.save(entry.copy(notes = "Newer"))
        assertTrue(runCatching { library.undoForget(entry) }.isFailure)
        assertEquals("Newer", library.all().single().notes)
    }

    @Test fun brokenLibraryIsNotOverwrittenByAnotherSave() {
        val store = context.getSharedPreferences("driver_library", Context.MODE_PRIVATE)
        store.edit().putString("entries", "broken").apply()
        val library = DriverLibrary(context)
        assertTrue(library.all().isEmpty())
        assertNotNull(library.error())
        assertTrue(runCatching { library.save(entry) }.isFailure)
        assertEquals("broken", store.getString("entries", null))
        assertTrue(library.importJson(DriverLibrary.backup(listOf(entry))))
        assertNull(library.error())
        assertTrue(store.all.any { it.key.startsWith("recovery_") && it.value == "broken" })
        assertEquals(entry.notes, library.all().single().notes)
    }

    @Test fun storageChangesAffectOnlyTheRelevantFolderAndLinkedFiles() {
        val provider = "content://com.android.externalstorage.documents"
        val card = "$provider/tree/abcd-0123%3ADDTest".toUri()
        val linked = "$card/document/abcd-0123%3ADDTest%2Ffile.zip".toUri()
        val single = "$provider/document/abcd-0123%3Afile.zip".toUri()
        for (uri in listOf(card, linked, single)) {
            assertTrue(uri.affectedByStorageChange("ABCD-0123"))
            assertTrue(uri.affectedByStorageChange(null))
            assertFalse(uri.affectedByStorageChange("EFGH-4567"))
            assertFalse(uri.affectedByStorageChange("primary"))
        }
        val local = "$provider/tree/primary%3ADDTest".toUri()
        assertTrue(local.affectedByStorageChange("primary"))
        assertTrue("$provider/tree/home%3A".toUri().affectedByStorageChange("primary"))
        assertFalse(local.affectedByStorageChange("ABCD-0123"))
        val cloud = "content://third.party.provider/tree/abcd-0123%3ADDTest".toUri()
        assertFalse(cloud.affectedByStorageChange("abcd-0123"))
        assertFalse(cloud.affectedByStorageChange(null))
        assertFalse("$provider/tree/no-separator".toUri().affectedByStorageChange("primary"))
        assertFalse("$provider/document/".toUri().affectedByStorageChange(null))
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            assertTrue(downloadsFolder().affectedByStorageChange("primary"))
            assertFalse(downloadsFolder().affectedByStorageChange("ABCD-0123"))
        }
    }

    @Test fun aDisconnectedCardClearsOnlyItsStaleConfirmation() {
        val confirmed = context.getString(R.string.save_destination, "My SD")
        val old = DriverUiState(destinationName = "My SD", message = confirmed)
        val offline = msg(R.string.storage_unavailable)
        val now = context.withFolderStatus(old, false, offline)
        assertNull(now.message)
        assertEquals(offline, now.destinationProblem)
        assertEquals("My SD", now.destinationName)
        assertEquals(confirmed, context.withFolderStatus(old, true, null).message)
        val other = old.copy(message = "Unrelated notice")
        assertEquals(other.message, context.withFolderStatus(other, false, offline).message)
        assertNull(context.withFolderStatus(now.copy(message = context.render(offline)), true, null).message)
    }

    @Test fun realAndroidErrnosStayLocalAndDoNotGetRetriedAsNetworkFailures() {
        val expected = mapOf(
            android.system.OsConstants.EROFS to BackgroundIssue.READ_ONLY,
            android.system.OsConstants.ENOSPC to BackgroundIssue.FULL,
            android.system.OsConstants.EDQUOT to BackgroundIssue.FULL,
            android.system.OsConstants.EIO to BackgroundIssue.UNAVAILABLE,
            android.system.OsConstants.ENODEV to BackgroundIssue.UNAVAILABLE,
        )
        for ((code, issue) in expected) {
            val error = java.io.IOException("provider", android.system.ErrnoException("write", code))
            assertEquals(issue, error.destinationIssue())
            assertEquals(Problem(msg(issue.label)), downloadFailure(error))
            assertEquals(msg(issue.label), error.userMessage())
        }
        assertNull(android.system.ErrnoException("read", android.system.OsConstants.EINVAL).storageIssue())
        context.checkDestinationVolume("content://third.party.provider/tree/primary%3AFolder".toUri())
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun scopedDownloadsVerifyReuseRenameAndDeleteOnlyMatchingFiles() {
        val root = downloadsFolder()
        val dir = DownloadsDirectory(context, creator)
        val library = DriverLibrary(context)
        var calls = 0
        val downloader = DriverDownloader(context) { calls++; payload.inputStream() }
        val first = downloader.download(root, creator, asset)
        cleanup.add(first.uri.toUri())
        assertEquals("$creator/build.zip", first.path)
        assertEquals(first.uri, downloader.download(root, creator, asset).uri)
        assertEquals(1, calls)
        val copy = downloader.download(root, creator, asset, force = true)
        cleanup.add(copy.uri.toUri())
        assertEquals("$creator/12-build.zip", copy.path)
        assertNotEquals(first.uri, copy.uri)
        assertEquals(2, calls)
        val file = entry.copy(documentUri = first.uri)
        library.save(file)
        assertEquals(FileCheck.VERIFIED, checkArchive(context, file))
        assertEquals(FileCheck.BACKUP_MATCH, checkArchive(context, file.copy(fromBackup = true)))
        assertEquals(FileCheck.LOCAL_MATCH, checkArchive(context, file.copy(asset = asset.copy(sha256 = null), localSha256 = hash)))
        assertTrue(runCatching { dir.delete(file.copy(pinned = true)) }.isFailure)
        assertTrue(runCatching { dir.delete(file.copy(relinked = true)) }.isFailure)
        library.deleteArchive(file) { dir.delete(file) }
        cleanup.remove(first.uri.toUri())
        assertEquals(FileCheck.MISSING, checkArchive(context, file))
        val saved = DriverLibrary(context).all().single()
        assertEquals(entry.notes, saved.notes)
        assertNull(saved.documentUri)
        assertTrue(DownloadPolicy.skipSaved(asset, saved, emptySet()))
        assertEquals(FileCheck.VERIFIED, checkArchive(context, file.copy(documentUri = copy.uri)))
        app.contentResolver.openOutputStream(copy.uri.toUri(), "wt")!!.use { it.write(ByteArray(payload.size)) }
        assertTrue(runCatching { dir.delete(file.copy(documentUri = copy.uri)) }.isFailure)
        assertEquals(FileCheck.CHANGED, checkArchive(context, file.copy(documentUri = copy.uri)))
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun identicalCreatorFilesAcrossTagsStayIndependentlyDeletable() {
        val root = downloadsFolder()
        val dir = DownloadsDirectory(context, creator)
        val library = DriverLibrary(context)
        var calls = 0
        val downloader = DriverDownloader(context) { calls++; payload.inputStream() }
        val first = downloader.download(root, creator, asset)
        cleanup.add(first.uri.toUri())
        val original = entry.copy(documentUri = first.uri)
        library.save(original)
        assertEquals(first.uri, downloader.download(root, creator, asset).uri)
        val next = asset.copy(id = 13, downloadUrl = asset.downloadUrl.replace("/v1/", "/v2/"))
        val second = downloader.download(root, creator, next)
        if (second.uri != first.uri) cleanup.add(second.uri.toUri())
        assertNotEquals(first.uri, second.uri)
        assertEquals("$creator/13-build.zip", second.path)
        val updated = entry.copy(asset = next, documentUri = second.uri)
        library.save(updated, keepNotes = true)
        assertEquals(second.uri, downloader.download(root, creator, next).uri)
        assertEquals(2, calls)
        library.deleteArchive(original) { dir.delete(original) }
        cleanup.remove(first.uri.toUri())
        assertEquals(FileCheck.VERIFIED, checkArchive(context, updated))
        library.deleteArchive(updated) { dir.delete(updated) }
        cleanup.remove(second.uri.toUri())
        assertTrue(dir.files().isEmpty())
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun failedTransferLeavesNoVisibleOrPendingFile() {
        val downloader = DriverDownloader(context) { payload.inputStream() }
        val wrong = asset.copy(sha256 = "0".repeat(64))
        val outcome = runCatching { downloader.download(downloadsFolder(), creator, wrong) }
        assertEquals(msg(R.string.checksum_changed), (outcome.exceptionOrNull() as AppFailure).problem.message)
        val resolver = context.contentResolver
        val path = downloadsPath(creator)
        val columns = arrayOf(android.provider.MediaStore.MediaColumns._ID)
        resolver.query(downloadsFolder(), columns, "relative_path = ?", arrayOf(path), null)!!.use {
            assertEquals(0, it.count)
        }
    }

    @Test fun delayedRejectionCannotClearANewSessionOrACodeWaitingForApproval() {
        val store = GitHubAuthStore(context)
        try {
            store.finish("fixture-one", "test-user")
            store.finish("fixture-two", "test-user")
            val pending = PendingLogin(GitHubDeviceCode("sample-device", "sample", "", 900, 5), 900000, 1000)
            store.rememberPending(pending)
            assertFalse(GitHubAuthStore(context).expireIfCurrent("fixture-one"))
            assertEquals("test-user", store.userName)
            assertEquals("fixture-two", store.token())
            assertTrue(GitHubAuthStore(context).expireIfCurrent("fixture-two"))
            assertNull(store.userName)
            assertNull(store.token())
            assertEquals(pending.expires, store.pending()?.expires)
        } finally {
            app.deleteSharedPreferences(creator + "driver_driver_auth")
        }
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun scopedDownloadsKeepPackageExtensionForEmulatorImport() {
        val downloader = DriverDownloader(context) { payload.inputStream() }
        val dir = DownloadsDirectory(context, creator)
        for (name in listOf("turnip.adpkg", "driver.adpkg.zip")) {
            val variant = asset.copy(name = name)
            val file = downloader.download(downloadsFolder(), creator, variant)
            cleanup.add(file.uri.toUri())
            assertEquals("$creator/$name", file.path)
            assertTrue(dir.delete(entry.copy(asset = variant, documentUri = file.uri)))
            cleanup.remove(file.uri.toUri())
        }
    }

    @Test fun pinningUsesTheLatestRowAndNeverResurrectsAForgottenEntry() {
        val library = DriverLibrary(context)
        val newer = entry.copy(notes = "Updated", relinked = true, documentUri = "content://other/path")
        library.save(newer)
        library.setPinned(entry, true)
        assertEquals(newer.copy(pinned = true), library.all().single())
        library.setPinned(entry, false)
        library.forget(newer)
        assertTrue(runCatching { library.setPinned(entry, true) }.isFailure)
        assertTrue(library.all().isEmpty())
    }

    @Test fun customAndManualRulesDefaultToAlertsAndOnlyExplicitSupportedRulesCanDownload() {
        val prefs = AppPreferences(context)
        val custom = "$creator/graphics"
        assertEquals("Notify", prefs.rule(custom))
        prefs.rule(custom, "Download")
        assertEquals("Download", prefs.rule(custom))
        prefs.rule(custom, "Unknown")
        assertEquals("Notify", prefs.rule(custom))
        prefs.rule(DriverCatalog.MESA_LIBRARY, "Performance")
        assertEquals("Notify", prefs.rule(DriverCatalog.MESA_LIBRARY))
        prefs.rule(DriverCatalog.MESA_LIBRARY, "Off")
        assertEquals("Off", prefs.rule(DriverCatalog.MESA_LIBRARY))
    }

    @Test fun deviceLoginClipsAreMarkedSensitiveWithoutTouchingTheSystemClipboard() {
        val normal = textClip("Name", "file.zip", false)
        val secret = textClip("Device sign in", "test-only", true)
        val flag = "android.content.extra.IS_SENSITIVE"
        assertTrue(secret.description.extras?.getBoolean(flag) == true)
        assertFalse(normal.description.extras?.getBoolean(flag) == true)
    }

    private val baseUrl get() = "https://api.github.com/repos/$creator/files"
    private val feedUrl get() = "$baseUrl/releases?per_page=6"
    private val source get() = DriverSource("$creator/files", creator, stars = 42)
    private fun releaseJson() = """[{"tag_name":"v1","assets":[{"id":12,"name":"build.zip","size":1,
        "browser_download_url":"${asset.downloadUrl}","state":"uploaded"}]}]"""

    private fun response(url: String, code: Int, body: String = "", etag: String? = null) =
        object : java.net.HttpURLConnection(java.net.URL(url)) {
            override fun connect() {}
            override fun usingProxy() = false
            override fun disconnect() {}
            override fun getResponseCode() = code
            override fun getInputStream() = body.byteInputStream()
            override fun getHeaderField(name: String?) = if (name == "ETag") etag else null
        }

    private val latestUrl get() = "$baseUrl/releases/latest"
    private fun prereleaseFeed() = org.json.JSONArray(releaseJson().replace("/v1/", "/v2/")).apply {
        getJSONObject(0).put("tag_name", "v2").put("prerelease", true)
    }.toString()

    private fun seedStableFallback() {
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        val stable = org.json.JSONArray(releaseJson()).getJSONObject(0).toString()
        val now = System.currentTimeMillis()
        cache.edit().putString("body:$feedUrl", prereleaseFeed()).putLong("time:$feedUrl", now)
            .putString("body:$latestUrl", stable).putString("etag:$latestUrl", "old")
            .putLong("time:$latestUrl", now).apply()
    }

    @Test fun aConfirmedMissingLatestCannotReviveARemovedStableRelease() {
        seedStableFallback()
        val requested = mutableListOf<String>()
        val client = GitHubClient(null, context) { url ->
            requested += url
            when (url) {
                feedUrl -> response(url, 200, prereleaseFeed())
                latestUrl -> response(url, 404)
                else -> error("Unexpected request")
            }
        }.apply { loadMetadata = false }
        val page = client.loadCatalog(listOf(source))
        assertEquals(listOf("v2"), page.releases.map { it.tag })
        assertTrue(page.failures.isEmpty())
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        for (prefix in listOf("body", "etag", "time")) assertFalse(cache.contains("$prefix:$latestUrl"))
        assertEquals(page.releases, client.loadSavedCatalog(listOf(source)).releases)
        assertEquals(listOf(feedUrl, latestUrl), requested)
    }

    @Test fun offlineAndLimitedChecksPreserveTheStableFallback() {
        seedStableFallback()
        var latestCode = 503
        var feedCode = 200
        var requests = 0
        val client = GitHubClient(null, context) { url ->
            requests++
            when (url) {
                feedUrl -> response(url, feedCode, prereleaseFeed())
                latestUrl -> response(url, latestCode)
                else -> error("Unexpected request")
            }
        }.apply { loadMetadata = false }
        val sources = listOf(source)
        val saved = client.loadSavedCatalog(sources)
        assertEquals(setOf("v2", "v1"), saved.releases.map { it.tag }.toSet())
        assertEquals(0, requests)
        fun retained() {
            val page = client.loadCatalog(sources)
            assertEquals(saved.releases, page.releases)
            assertTrue(source.repo in page.failures)
        }
        retained()
        feedCode = 503
        latestCode = 404
        retained()
        feedCode = 200
        latestCode = 429
        retained()
        assertEquals(6, requests)
        retained()
        assertEquals(6, requests)
        assertEquals(saved.releases, client.loadSavedCatalog(sources).releases)
    }

    @Test fun missingHistoryPageDoesNotEraseTheCachedFeedOrLatestRelease() {
        seedStableFallback()
        val requested = mutableListOf<String>()
        val client = GitHubClient(null, context) { url ->
            requested += url
            response(url, 404)
        }.apply { loadMetadata = false; depth = 2 }
        val page = client.loadCatalog(listOf(source))
        assertTrue(page.releases.isEmpty())
        assertEquals(R.string.release_not_found, page.failures[source.repo]?.message?.id)
        client.depth = 1
        val saved = client.loadSavedCatalog(listOf(source))
        assertEquals(setOf("v2", "v1"), saved.releases.map { it.tag }.toSet())
        assertEquals(listOf("$baseUrl/releases?per_page=12"), requested)
    }

    @Test fun staleProfileDataCannotMarkAFreshVerifiedFeedAsFailed() {
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        cache.edit().putString("body:$baseUrl", """{"stargazers_count":77}""").apply()
        val requested = mutableListOf<String>()
        val client = GitHubClient(null, context) { url ->
            requested += url
            if (url == feedUrl) response(url, 200, releaseJson()) else response(url, 503)
        }
        val page = client.loadCatalog(listOf(source))
        assertTrue(page.failures.isEmpty())
        assertEquals("v1", page.releases.single().tag)
        assertEquals(77, page.sources.single().stars)
        assertEquals(listOf(feedUrl, baseUrl), requested)
    }

    @Test fun aCorruptCachedResponseGetsOneUnconditionalRefreshAndKeepsTheReplacement() {
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        cache.edit().putString("etag:$feedUrl", "old").putString("body:$feedUrl", "bad").apply()
        val calls = mutableListOf<java.net.HttpURLConnection>()
        val client = GitHubClient(null, context) { url ->
            check(url == feedUrl)
            if (calls.isEmpty()) response(url, 304).also { calls.add(it) }
            else response(url, 200, releaseJson(), "new").also { calls.add(it) }
        }.apply { loadMetadata = false }
        val page = client.loadCatalog(listOf(source))
        assertEquals("v1", page.releases.single().tag)
        assertTrue(page.failures.isEmpty())
        assertEquals(2, calls.size)
        assertEquals("old", calls.first().getRequestProperty("If-None-Match"))
        assertNull(calls.last().getRequestProperty("If-None-Match"))
        assertEquals("new", cache.getString("etag:$feedUrl", null))
        assertEquals(page.releases, client.loadSavedCatalog(listOf(source)).releases)
        assertEquals(2, calls.size)
    }

    @Test fun serverRepeatingNotModifiedNeverCreatesAnUnboundedRetry() {
        var calls = 0
        val client = GitHubClient(null, context) { url ->
            check(++calls <= 2)
            response(url, 304)
        }.apply { loadMetadata = false }
        val page = client.loadCatalog(listOf(source))
        assertTrue(page.releases.isEmpty())
        assertEquals(R.string.needs_refresh, page.failures.getValue(source.repo).message.id)
        assertTrue(calls in 1..2)
    }

    @Test fun brokenMetadataDoesNotHideAUsableCachedRelease() {
        val base = "https://api.github.com/repos/$creator/files"
        val feed = "$base/releases?per_page=6"
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        val assetJson = org.json.JSONObject().put("id", 1).put("size", 100).put("name", "Turnip.zip")
            .put("state", "uploaded").put("browser_download_url", asset.downloadUrl)
        val row = org.json.JSONObject().put("assets", org.json.JSONArray().put(assetJson)).put("tag_name", "v1")
        val now = System.currentTimeMillis()
        cache.edit().putString("body:$base", "<html>").putLong("time:$base", now)
            .putString("body:$feed", org.json.JSONArray().put(row).toString()).putLong("time:$feed", now).apply()
        val result = GitHubClient(context = context).loadSavedCatalog(listOf(DriverSource("$creator/files", creator, stars = 42)))
        assertEquals(1, result.releases.size)
        assertEquals(42, result.sources.single().stars)
        assertTrue(result.failures.isNotEmpty())
        assertFalse(cache.contains("body:$base"))
        assertTrue(cache.contains("body:$feed"))
    }

    @Test fun changingLanguageReusesFreshReleasesWithAnOlderCreatorProfile() {
        val base = "https://api.github.com/repos/$creator/files"
        val feed = "$base/releases?per_page=6"
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        val assetJson = org.json.JSONObject().put("id", 1).put("size", 100).put("name", "Turnip.zip")
            .put("state", "uploaded").put("browser_download_url", asset.downloadUrl)
        val row = org.json.JSONObject().put("assets", org.json.JSONArray().put(assetJson)).put("tag_name", "v1")
        val now = System.currentTimeMillis()
        cache.edit().putString("body:$base", "{}").putLong("time:$base", now - 3 * 60 * 60_000)
            .putString("body:$feed", org.json.JSONArray().put(row).toString()).putLong("time:$feed", now).apply()
        val client = GitHubClient(context = context)
        val sources = listOf(DriverSource("$creator/files", creator))
        val checked = java.time.Instant.ofEpochMilli(now).toString()
        fun reusable() = client.canReuseSavedCatalog(client.loadSavedCatalog(sources), checked)
        assertTrue(reusable())
        cache.edit().putLong("time:$feed", now - 301_000).apply()
        assertFalse(reusable())
        cache.edit().putLong("time:$feed", now).putLong("time:$base", now - 25 * 60 * 60_000).apply()
        assertFalse(reusable())
    }

    @Test fun aGuestLimitSurvivesRecreationAndDoesNotBlockSignInOrEraseSavedResults() {
        val base = "https://api.github.com/repos/$creator/files"
        val feed = "$base/releases?per_page=6"
        val cache = context.getSharedPreferences("catalog_cache", Context.MODE_PRIVATE)
        val assetJson = org.json.JSONObject().put("id", 1).put("size", 100).put("name", "Turnip.zip")
            .put("state", "uploaded").put("browser_download_url", asset.downloadUrl)
        val row = org.json.JSONObject().put("assets", org.json.JSONArray().put(assetJson)).put("tag_name", "v1")
        cache.edit().putString("body:$feed", org.json.JSONArray().put(row).toString()).apply()
        val pause = GitHubQuota(context)
        val now = System.currentTimeMillis() / 1000
        pause.remember(false, now + 1800)
        assertNull(pause.until(true))
        assertNull(pause.until(false, now + 1800))
        assertEquals(now + 1800, GitHubQuota(context).until(false))
        val source = DriverSource("$creator/files", creator)
        val result = GitHubClient(context = context).loadCatalog(listOf(source))
        assertEquals(1, result.releases.size)
        assertEquals(R.string.quota_reset, result.failures[source.repo]?.message?.id)
        val worker = GitHubClient(context = context).apply { allowStale = false; loadMetadata = false }
        assertTrue(worker.loadCatalog(listOf(source)).releases.isEmpty())
    }

    @Test fun previewAndRegularAppUseSeparateDownloadDirectoriesWithAccurateLabels() {
        val name = if (BuildConfig.IS_PREVIEW_BUILD) "Driver Driver Preview" else "Driver Driver"
        assertEquals("Download/$name/$creator/", downloadsPath(creator))
        assertTrue(context.folderDisplayName(DOWNLOADS_LABEL).replace('\u00a0', ' ').endsWith(" → $name"))
        assertEquals("My SD card", context.folderDisplayName("My SD card"))
    }

    @Test fun onlyPreviousFollowersGetAnOptionalMoveAndDismissingPersists() {
        val raw = context.getSharedPreferences("driver_driver", Context.MODE_PRIVATE)
        val device = DeviceProfile("Adreno 740", 7)
        val old = "WinNative-Emu/Drivers"
        val prefs = AppPreferences(context)
        prefs.configureCreators(device)
        assertFalse(prefs.showDroidDeckMove)
        raw.edit().putStringSet("custom_repos", setOf(old)).apply()
        prefs.configureCreators(device)
        assertFalse(prefs.showDroidDeckMove)
        raw.edit().putStringSet("enabled_repos", setOf(old)).apply()
        prefs.configureCreators(device)
        assertTrue(prefs.showDroidDeckMove)
        assertTrue(prefs.enabledRepos.isEmpty())
        prefs.dismissDroidDeckMove()
        prefs.configureCreators(device)
        assertFalse(AppPreferences(context).showDroidDeckMove)
        raw.edit().clear().putStringSet("seen_curated_repos", setOf(old)).apply()
        prefs.configureCreators(device)
        assertTrue(prefs.showDroidDeckMove)
        assertEquals(DriverCatalog.starter.map { it.repo }.toSet(), prefs.enabledRepos)
        prefs.dismissDroidDeckMove()
        prefs.configureCreators(device)
        assertFalse(prefs.showDroidDeckMove)
        assertFalse(DriverCatalog.DROID in prefs.enabledRepos)
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun oldPreviewDownloadsStayAtTheirOriginalLocationAndNeverBecomeNewDownloads() {
        if (!BuildConfig.IS_PREVIEW_BUILD) return
        val resolver = context.contentResolver
        val uri = requireNotNull(resolver.insert(downloadsFolder(), android.content.ContentValues().apply {
            put("relative_path", "Download/Driver Driver/$creator/")
            put("_display_name", asset.name)
            put("mime_type", "application/zip")
            put("is_pending", 1)
        }))
        cleanup.add(uri)
        requireNotNull(resolver.openOutputStream(uri)).use { it.write(payload) }
        val directory = DownloadsDirectory(context, creator)
        directory.publish(uri)
        val legacy = entry.copy(documentUri = uri.toString())
        assertTrue(directory.files().isEmpty())
        assertEquals("Driver Driver", directory.directoryFor(uri))
        assertNull(DownloadsDirectory(context, "Wrong").directoryFor(uri))
        assertTrue(runCatching { DownloadsDirectory(context, "Wrong").delete(legacy) }.isFailure)
        assertTrue(runCatching { directory.delete(legacy.copy(pinned = true)) }.isFailure)
        assertTrue(directory.delete(legacy))
        cleanup.remove(uri)
    }

    @Test fun anImportPreparedBeforeANoteEditPreservesTheEditOnConfirmation() {
        val library = DriverLibrary(context)
        val another = entry.copy(asset = asset.copy(id = asset.id + 10), notes = "from backup")
        val pending = DriverLibrary.prepareImport(DriverLibrary.backup(listOf(entry, another)))
        assertEquals(2, pending.countNew(library.all()))
        assertTrue(library.all().isEmpty())
        library.save(entry.copy(notes = "edited since preview"))
        assertEquals(1, pending.countNew(library.all()))
        assertFalse(library.mergeImport(pending))
        val restored = DriverLibrary(context).all()
        assertEquals(2, restored.size)
        assertEquals("edited since preview", restored.single { it.asset.id == asset.id }.notes)
        assertTrue(restored.single { it.asset.id == another.asset.id }.fromBackup)
    }
}
