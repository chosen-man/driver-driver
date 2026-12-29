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
        app.deleteSharedPreferences(creator + "driver_library")
        app.deleteSharedPreferences(creator + "driver_driver")
        app.deleteSharedPreferences(creator + "catalog_cache")
        app.deleteSharedPreferences(creator + "github_quota")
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
}
