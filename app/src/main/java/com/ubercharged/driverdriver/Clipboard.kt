package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.annotation.StringRes

internal fun textClip(label: String, text: String, sensitive: Boolean): ClipData =
    ClipData.newPlainText(label, text).apply {
        if (sensitive) {
            description.extras = PersistableBundle().apply {
                val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE
                    else "android.content.extra.IS_SENSITIVE"
                putBoolean(key, true)
            }
        }
    }

// Some TV and managed-device builds deny clipboard access. Keep the original text visible.
internal fun Context.copyText(
    label: String, text: String, @StringRes copied: Int? = null,
    @StringRes unavailable: Int = R.string.copy_unavailable, sensitive: Boolean = false,
): Boolean {
    val success = try {
        val clipboard = getSystemService(ClipboardManager::class.java)
        if (clipboard == null) false else {
            clipboard.setPrimaryClip(textClip(label, text, sensitive))
            true
        }
    } catch (_: RuntimeException) {
        false
    }
    if (!success) Toast.makeText(this, unavailable, Toast.LENGTH_LONG).show()
    else if (Build.VERSION.SDK_INT < 33 && copied != null) Toast.makeText(this, copied, Toast.LENGTH_SHORT).show()
    return success
}
