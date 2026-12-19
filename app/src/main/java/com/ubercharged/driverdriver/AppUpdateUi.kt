package com.ubercharged.driverdriver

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
        Toast.makeText(this, "Couldn’t open the link. Check that a browser is installed.", Toast.LENGTH_LONG).show()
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
            Text("Driver Driver ${release.version} available", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("GitHub")
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
        }
        IconButton(onClick = { updates.dismiss(release) }) {
            Icon(Icons.Outlined.Close, "Dismiss this version")
        }
    }
}

@Composable
internal fun AppUpdateSettings(updates: AppUpdates, requestNotifications: () -> Unit) {
    val state by updates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("App updates", Icons.Outlined.SystemUpdate)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Driver Driver ${BuildConfig.VERSION_NAME}", color = colors.onSurface, fontWeight = FontWeight.Bold)
                Text(when {
                    state.checking -> "Checking GitHub…"
                    state.available != null -> "Version ${state.available?.version} available"
                    state.error != null || state.checkedAt == 0L -> "Check for a new APK on GitHub"
                    else -> "You’re up to date"
                }, color = if (state.available != null) colors.primary else colors.onSurfaceVariant, fontSize = 13.sp)
            }
            OutlinedButton(enabled = !state.checking, onClick = { updates.refresh(manual = true) }) {
                Text("Check now")
            }
        }
        state.available?.let { release ->
            Button(onClick = { context.openWebLink(release.page) }) {
                Text("View ${release.version} on GitHub")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
            }
        }
        if (!state.checking) state.error?.let { Text(it, color = colors.error, fontSize = 13.sp) }
        if (state.automatic && !state.notificationsAllowed) {
            TextButton(onClick = requestNotifications) { Text("Enable Android alerts") }
        }
        if (state.checkedAt > 0L) {
            val checked = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(state.checkedAt))
            Text("Last checked $checked", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        HorizontalDivider(color = Line)
        CheckRow("Automatic app checks", "Checks GitHub about twice a day. You choose when to install.",
            state.automatic, updates::setAutomatic)
        if (state.automatic) {
            Text(if (state.notificationsAllowed) "In-app and Android alerts are on." else "You’ll see updates in the app.",
                color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}
