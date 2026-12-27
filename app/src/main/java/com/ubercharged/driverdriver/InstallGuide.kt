package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val emulators = listOf(
    "Eden" to "dev.eden.eden_emulator",
    "Dolphin" to "org.dolphinemu.dolphinemu",
    "Azahar" to "org.azahar_emu.azahar",
    "Vita3K" to "org.vita3k.emulator",
)

private fun folderLabel(entry: SavedDriver, file: String): String {
    val uri = entry.documentUri?.toUri() ?: return entry.creator
    if (uri.authority == "com.android.externalstorage.documents") {
        val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        if (id != null && id.endsWith("/$file")) {
            val storage = if (id.startsWith("primary:")) "Internal storage" else "External storage"
            return storage + " → " + id.substringAfter(':').substringBeforeLast('/').replace("/", " → ")
        }
    }
    return if (entry.relinked) "Your linked file" else "Your download folder → ${entry.creator}"
}

@Composable
internal fun InstallDialog(
    entry: SavedDriver, onDismiss: () -> Unit, onTest: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null, onAnother: (() -> Unit)? = null,
    onLaunched: (() -> Unit)? = null, onNotes: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val result by produceState<InstallCheck?>(null, entry.documentUri, entry.asset.archiveKey, entry.checksum) {
        value = null
        value = withContext(Dispatchers.IO) { checkForImport(context, entry) }
    }
    val apps by produceState(initialValue = emptyList<Pair<String, Intent>>()) {
        value = withContext(Dispatchers.IO) {
            emulators.mapNotNull { (name, pkg) -> context.packageManager.getLaunchIntentForPackage(pkg)?.let { name to it } }
        }
    }
    val checked = result
    Dialog(onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Card(Modifier.widthIn(max = 810.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    val stack = onSkip != null && maxWidth < 430.dp * LocalDensity.current.fontScale
                    val actions = @Composable {
                        if (onSkip != null) TextButton(onClick = onSkip) { Text("Skip") }
                        if (onTest != null && checked != null && checked.issue == null) {
                            Button(onClick = onTest) { Text("How did it run?") }
                        } else TextButton(onClick = onDismiss) { Text("Done") }
                    }
                    if (stack) Column {
                        Text("Install in your emulator", style = type.titleMedium, modifier = Modifier.padding(top = 6.dp))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { actions() }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (onSkip == null) "Use in your emulator" else "Install in your emulator",
                            Modifier.weight(1f), style = type.titleMedium)
                        actions()
                    }
                }
                HorizontalDivider(color = Line)
                BoxWithConstraints(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                    when {
                        checked == null -> Column {
                            Text("Checking the saved driver…")
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        checked.issue != null -> Column {
                            Text(checked.issue, color = Warning)
                            Text("Keep using System or Default. Review or replace this file in Advanced → My drivers.")
                            if (onAnother != null) ToolButton("Try another driver", Icons.Outlined.Refresh, action = onAnother)
                        }
                        else -> {
                            val wide = maxWidth >= 626.dp * LocalDensity.current.fontScale
                            val location = @Composable {
                                Text(folderLabel(entry, checked.file), color = Accent, style = type.labelLarge)
                                Text(checked.file, style = type.titleMedium)
                            }
                            val steps = @Composable {
                                GuideLine("1   Open your emulator", "Note the current driver. In the game’s settings or Graphics, find GPU driver or Driver manager.")
                                GuideLine("2   Choose Install, Import or +", "Pick the file shown here. Keep it zipped. If there’s no driver menu, leave System selected.")
                                GuideLine("3   Select the new driver", if (onTest == null)
                                    "Restart the game. If it crashes or looks worse, switch back to System or your previous driver and restart."
                                    else "Restart the game and return here. If you opened it yourself, tap How did it run? to continue.")
                            }
                            val links = @Composable {
                                FlowRow {
                                    ToolButton("Copy filename", Icons.Outlined.ContentCopy) {
                                        context.getSystemService(ClipboardManager::class.java)
                                            .setPrimaryClip(ClipData.newPlainText("Driver file", checked.file))
                                        if (android.os.Build.VERSION.SDK_INT < 33)
                                            Toast.makeText(context, "Filename copied", Toast.LENGTH_SHORT).show()
                                    }
                                    if (onNotes != null) ToolButton("Log a test", Icons.Outlined.EditNote, action = onNotes)
                                }
                                if (apps.isNotEmpty()) {
                                    HorizontalDivider(color = Line)
                                    Text("Open an emulator", style = type.titleMedium)
                                    Text(if (onLaunched != null) "Use a shortcut and we’ll ask how it went when you return."
                                        else "Shortcuts only. Driver support varies by version.", style = type.bodySmall)
                                    FlowRow {
                                        apps.forEach { (name, intent) ->
                                            ToolButton(name, Icons.AutoMirrored.Outlined.OpenInNew) {
                                                runCatching { context.startActivity(intent) }.onSuccess { onLaunched?.invoke() }.onFailure {
                                                    Toast.makeText(context, "Open $name from your home screen.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val gap = Arrangement.spacedBy(10.dp)
                            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                                Column(Modifier.weight(.47f), verticalArrangement = gap) { location(); links() }
                                Column(Modifier.weight(.53f), verticalArrangement = gap) { steps() }
                            } else Column(verticalArrangement = gap) { location(); steps(); links() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideLine(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = type.titleMedium, color = OnSurface)
        Text(body, style = type.bodyMedium, color = Muted)
    }
}

@Composable
internal fun SimpleHelp(dismiss: () -> Unit, replay: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text("Driver basics") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            GuideLine("Do I need a driver?", "Your device already has one. If a game flickers, crashes or shows missing textures, a different driver may help. If it runs well, keep System or Default.")
            GuideLine("What does Simple choose?", "One stable release from a creator you follow, based on your detected graphics chip. A model match comes first, then a family or unified build. Results vary by game.")
            GuideLine("How do I install it?", "Choose a folder, download the file, then tap Show install steps. Your emulator selects the driver. Android’s system driver stays unchanged.")
            GuideLine("Can I undo it?", "Choose System or Default in your emulator’s driver menu and restart the game. Keep your saves and your last working file.")
            GuideLine("Need more control?", "Switch to Advanced in Settings for game reports, creator choices, file repair and older releases.")
        }
    }, confirmButton = { TextButton(onClick = dismiss) { Text("Got it") } },
        dismissButton = { TextButton(onClick = replay) { Text("Start walkthrough") } })
}
