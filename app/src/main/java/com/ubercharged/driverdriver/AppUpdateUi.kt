package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date

// GitHub handles authentication and the actual Star button. Keep app sign-in read-only.
internal fun Context.openProjectOnGitHub() {
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build()
            .launchUrl(this, DRIVER_DRIVER_GITHUB.toUri())
    } catch (_: ActivityNotFoundException) {
        openWebLink(DRIVER_DRIVER_GITHUB)
    } catch (_: SecurityException) {
        openWebLink(DRIVER_DRIVER_GITHUB)
    }
}

internal fun Context.openWebLink(url: String) {
    try {
        val uri = url.toUri()
        require(uri.scheme == "https" && !uri.host.isNullOrBlank())
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: Exception) {
        Toast.makeText(this, getString(R.string.browser_required), Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun AppUpdateBanner(updates: AppUpdates) {
    val state by updates.state.collectAsStateWithLifecycle()
    val release = state.banner ?: return
    val context = LocalContext.current
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { context.openWebLink(release.page) }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.update_available, release.version), Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("GitHub")
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
        }
        IconButton(onClick = { updates.dismiss(release) }) {
            Icon(Icons.Outlined.Close, stringResource(R.string.dismiss_release))
        }
    }
}

@Composable
internal fun AppUpdateSettings(updates: AppUpdates, requestNotifications: () -> Unit) {
    if (BuildConfig.IS_PREVIEW_BUILD) {
        Text("Driver Driver Preview • " + BuildConfig.VERSION_NAME, style = type.titleMedium)
        Text(stringResource(R.string.eden_preview_updates), style = type.bodyMedium)
        return
    }
    val state by updates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(stringResource(R.string.app_updates), Icons.Outlined.SystemUpdate)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Driver Driver ${BuildConfig.VERSION_NAME}", color = colors.onSurface, fontWeight = FontWeight.Bold)
                Text(when {
                    state.checking -> stringResource(R.string.checking_github)
                    state.available != null -> stringResource(R.string.new_version, state.available?.version.orEmpty())
                    state.error != null || state.checkedAt == 0L -> stringResource(R.string.check_new_apk)
                    else -> stringResource(R.string.up_to_date)
                }, color = if (state.available != null) colors.primary else colors.onSurfaceVariant, fontSize = 13.sp)
            }
            OutlinedButton(enabled = !state.checking, onClick = { updates.refresh(manual = true) }) {
                Text(stringResource(R.string.check_now))
            }
        }
        state.available?.let { release ->
            Button(onClick = { context.openWebLink(release.page) }) {
                Text(stringResource(R.string.view_release, release.version))
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
            }
        }
        if (!state.checking) state.error?.let { Text(stringResource(it.message), color = colors.error, fontSize = 13.sp) }
        if (state.automatic && !state.notificationsAllowed) {
            TextButton(onClick = requestNotifications) { Text(stringResource(R.string.android_alerts)) }
        }
        if (state.checkedAt > 0L) {
            val checked = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).format(Date(state.checkedAt))
            Text(stringResource(R.string.last_app_check, checked), color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        HorizontalDivider(color = Line)
        CheckRow(stringResource(R.string.automatic_checks), stringResource(R.string.check_frequency),
            state.automatic, updates::setAutomatic)
        if (state.automatic) {
            Text(if (state.notificationsAllowed) stringResource(R.string.alerts_both) else stringResource(R.string.alerts_app),
                color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}
