package com.ubercharged.driverdriver

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Resolve at display time so a language change never alters detection, bookmarks or saved filenames. */
data class UiMessage(@StringRes val id: Int, val arguments: List<Any?> = emptyList())

internal fun msg(@StringRes id: Int, vararg arguments: Any?): UiMessage = UiMessage(id, arguments.asList())

internal fun Context.render(message: UiMessage): String {
    if (message.arguments.isEmpty()) return getString(message.id)
    val args = message.arguments.map {
        when (it) {
            is UiMessage -> render(it)
            is DeviceProfile -> displayGpu(it.label)
            else -> it
        }
    }
    return getString(message.id, *args.toTypedArray())
}

internal fun Context.displayGpu(label: String): String = when {
    label == "Virtual GPU" -> getString(R.string.virtual_gpu)
    label == "GPU unknown" -> getString(R.string.unknown_gpu)
    label == "Detecting device…" -> getString(R.string.detecting)
    label.startsWith("Adreno ") && label.endsWith("xx (manual)") ->
        getString(R.string.manual_adreno, label.removePrefix("Adreno ").removeSuffix("xx (manual)"))
    else -> label
}

@Composable
internal fun UiMessage.text() = LocalContext.current.render(this)

@Composable
internal fun DeviceProfile.displayName() = LocalContext.current.displayGpu(label)

/** Failures carry only app-owned copy and safe formatting arguments. Never display a server body. */
data class Problem(val message: UiMessage, val retryable: Boolean = false)
internal open class AppFailure(val problem: Problem) : IllegalStateException()
internal fun fail(message: UiMessage): Nothing = throw AppFailure(Problem(message))

// A provider error can include an absolute path or the contents of a request.
internal fun Exception.userMessage(@StringRes fallback: Int = R.string.operation_failed): UiMessage = when (this) {
    is AppFailure -> problem.message
    is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException ->
        msg(R.string.network_unavailable)
    is java.io.IOException -> msg(if (message?.contains("ENOSPC") == true) R.string.storage_full else fallback)
    else -> msg(fallback)
}

internal fun Context.forAppLanguage(): Context = androidx.core.content.ContextCompat.getContextForLanguage(this)
