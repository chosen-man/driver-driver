package com.ubercharged.driverdriver

import android.content.SharedPreferences
import androidx.annotation.StringRes

/**
 * SharedPreferences publishes an edit in memory even when commit reports a disk failure.
 * Restore only the affected string keys so a later read or unrelated edit cannot resurrect it.
 * Call under the owning store's lock. Never log preference values or provider exceptions.
 */
@Suppress("UseKtx") // The caller needs the result of the synchronous disk write.
internal fun SharedPreferences.commitStrings(@StringRes error: Int, vararg changes: Pair<String, String?>) {
    val previous = try {
        changes.map { (key, _) -> key to getString(key, null) }
    } catch (_: ClassCastException) {
        fail(msg(error))
    }
    fun write(entries: Iterable<Pair<String, String?>>): Boolean {
        val editor = edit()
        for ((key, value) in entries) editor.putString(key, value)
        return editor.commit()
    }
    if (!write(changes.asIterable())) {
        // Even if the disk is still full the restoring edit updates the in-memory view.
        write(previous)
        fail(msg(error))
    }
}
