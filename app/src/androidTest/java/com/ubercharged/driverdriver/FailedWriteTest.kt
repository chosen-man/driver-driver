package com.ubercharged.driverdriver

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Simulate Android publishing the new values in memory before reporting a disk failure.
 * The backing preferences belong only to this test. No network, device login or disk filling. */
@RunWith(AndroidJUnit4::class)
class FailedWriteTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "failed-write-" + UUID.randomUUID() + "-"
    private val stores = mutableSetOf<String>()
    private var reject = false
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            stores.add(prefix + name)
            val data = app.getSharedPreferences(prefix + name, mode)
            return object : SharedPreferences by data {
                override fun edit(): SharedPreferences.Editor {
                    val editor = data.edit()
                    return object : SharedPreferences.Editor by editor {
                        override fun putString(key: String, value: String?) = apply { editor.putString(key, value) }
                        override fun remove(key: String) = apply { editor.remove(key) }
                        override fun commit(): Boolean {
                            if (!reject) return editor.commit()
                            editor.apply()
                            return false
                        }
                    }
                }
            }
        }
    }
    private val entry = SavedDriver(DriverAsset(7L, "driver.zip",
        "https://github.com/example/files/releases/download/v1/driver.zip", 42, 1), "example", "Build", "", notes = "Old")

    @After fun clean() { stores.forEach { app.deleteSharedPreferences(it) } }

    private fun failsWith(id: Int, action: () -> Unit) {
        reject = true
        try {
            val error = assertThrows(AppFailure::class.java) { action() }
            assertEquals(id, error.problem.message.id)
        } finally { reject = false }
    }

    @Test fun anUnwrittenNoteIsNeverPublishedOnTheNextReadOrExport() {
        val library = DriverLibrary(context)
        library.save(entry)
        val before = library.exportJson()
        failsWith(R.string.library_write_failed) { library.save(entry.copy(notes = "Not saved")) }
        assertEquals("Old", library.all().single().notes)
        assertEquals("Old", library.entries.value.single().notes)
        assertEquals(before, DriverLibrary(context).exportJson())
        library.save(entry.copy(notes = "Retried"))
        assertEquals("Retried", DriverLibrary(context).all().single().notes)
    }

    @Test fun anUnwrittenImportStaysAbsentOnReload() {
        val library = DriverLibrary(context)
        val exported = DriverLibrary.backup(listOf(entry))
        failsWith(R.string.save_import_failed) { library.importJson(exported) }
        assertTrue(DriverLibrary(context).all().isEmpty())
        assertFalse(library.importJson(exported))
        assertEquals("Old", library.all().single().notes)
    }

    @Test fun anUnwrittenLoginDoesNotReplaceTheCurrentAccount() {
        val auth = GitHubAuthStore(context)
        auth.finish("one", "first")
        val code = PendingLogin(GitHubDeviceCode("sample-device", "sample", "", 900, 5), 900000, 1000)
        auth.rememberPending(code)
        failsWith(R.string.login_save_failed) { auth.finish("two", "second") }
        val again = GitHubAuthStore(context)
        assertEquals("first", again.userName)
        assertEquals("one", again.token())
        assertEquals(code.expires, again.pending()?.expires)
        again.finish("two", "second")
        assertFalse(again.hasPending())
        assertEquals("two", again.token())
    }

    @Test fun anUnwrittenResultOrForgetLeavesThePreviousResultAndFallbackTogether() {
        val title = EdenTitle("Test", "01DD000000001000", "1.0")
        val device = EdenDevice("SM8550", "Adreno 740", "OS", "build", 33, 4096, true)
        val old = EdenRecord(title, device, null, DriverVerdict.WORKS, 100)
        val issue = old.copy(choice = EdenChoice.of(entry), verdict = DriverVerdict.ISSUES, testedAt = 101)
        val history = EdenHistory(context)
        history.remember(old)
        failsWith(R.string.eden_save_failed) { history.remember(issue) }
        assertEquals(listOf(old), EdenHistory(context).all())
        history.remember(issue)
        failsWith(R.string.eden_save_failed) { history.forget(issue) }
        assertEquals(listOf(issue), history.all())
        assertEquals(old, EdenHistory(context).snapshot().recovery[title.id])
    }
}
