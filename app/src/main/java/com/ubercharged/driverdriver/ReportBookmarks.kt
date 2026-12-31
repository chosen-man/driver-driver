package com.ubercharged.driverdriver

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saved EmuReady links use the original preferences so existing bookmarks stay intact.
 * A read in a second window must not see the temporary value of a failed commit. */
internal class ReportBookmarks(context: Context) {
    private val prefs by lazy { context.getSharedPreferences("reports", Context.MODE_PRIVATE) }

    data class Snapshot(val labels: Map<String, String>, val changed: Boolean)

    private fun labels(): Map<String, String> = buildMap {
        for ((key, value) in prefs.all) if (value is String) put(key, value)
    }

    suspend fun read() = withContext(Dispatchers.IO) { synchronized(lock) { labels() } }

    suspend fun change(id: String, expected: String?, label: String?) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            // A retry or Undo can arrive after a different window changed this bookmark.
            val changed = expected != label && prefs.all[id] == expected
            if (changed) prefs.commitStrings(R.string.report_bookmark_failed, id to label)
            Snapshot(labels(), changed)
        }
    }

    private companion object { val lock = Any() }
}
