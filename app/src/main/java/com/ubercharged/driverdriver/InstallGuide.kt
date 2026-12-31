package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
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
import androidx.compose.runtime.saveable.rememberSaveable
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

// Keep a guide that is already open in sync with a card being removed or reinserted.
// The actual check is repeated on return. A status alone never authorizes an import.
internal val LocalArchiveChecks = compositionLocalOf<Map<String, FileCheck>> { emptyMap() }

// A size-only scan on resume cannot detect a ZIP replaced with one of the same length.
// Drop the old inspection when the guide loses focus and check just this file on return.
@Composable
internal fun guideInspectionKey(): Int? {
    val owner = LocalLifecycleOwner.current
    var generation by remember(owner) { mutableIntStateOf(0) }
    // A quick app switch can deliver pause and resume between two Compose frames.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE, owner) { generation++ }
    val state by owner.lifecycle.currentStateAsState()
    return generation.takeIf { state == Lifecycle.State.RESUMED }
}

private val emulators = listOf(
    "Eden" to "dev.eden.eden_emulator",
    "Dolphin" to "org.dolphinemu.dolphinemu",
    "Azahar" to "org.azahar_emu.azahar",
    "Vita3K" to "org.vita3k.emulator",
)

@Composable
private fun folderLabel(entry: SavedDriver, check: InstallCheck): String {
    val file = check.file
    val uri = entry.documentUri?.toUri() ?: return entry.creator
    if (check.directory != null) return stringResource(R.string.downloads) + " → " + check.directory + " → " + entry.creator
    if (uri.authority == "com.android.externalstorage.documents") {
        val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        if (id != null && id.endsWith("/$file")) {
            val storage = when (id.substringBefore(':')) {
                "primary" -> stringResource(R.string.internal_storage)
                "home" -> stringResource(R.string.internal_storage) + " → " + stringResource(R.string.documents)
                else -> stringResource(R.string.external_storage)
            }
            return storage + " → " + id.substringAfter(':').substringBeforeLast('/').replace("/", " → ")
        }
    }
    return if (entry.relinked) stringResource(R.string.linked_file) else stringResource(R.string.download_folder_creator, entry.creator)
}

@Composable
internal fun InstallDialog(
    entry: SavedDriver, onDismiss: () -> Unit, onTest: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null, onAnother: (() -> Unit)? = null,
    onLaunched: (() -> Unit)? = null, onNotes: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val fileLabel = stringResource(R.string.driver_file)
    val problem = LocalArchiveChecks.current[entry.asset.archiveKey]?.takeIf { it.problem }
    val inspection = guideInspectionKey()
    val checked = if (problem != null) InstallCheck(entry.asset.name, problem.importMessage)
    else if (inspection == null) null
    else key(entry.documentUri, entry.asset.archiveKey, entry.checksum, inspection) {
        produceState<InstallCheck?>(null) {
            value = withContext(Dispatchers.IO) { checkForImport(context, entry) }
        }.value
    }
    val apps by produceState(initialValue = emptyList<Pair<String, Intent>>()) {
        value = withContext(Dispatchers.IO) {
            emulators.mapNotNull { (name, pkg) -> context.packageManager.getLaunchIntentForPackage(pkg)?.let { name to it } }
        }
    }
    // This state and dialog must remain outside the changing wide/compact content slot.
    var showEden by rememberSaveable(entry.asset.archiveKey) { mutableStateOf(false) }
    Dialog(onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Card(Modifier.widthIn(max = 810.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    val stack = onSkip != null && maxWidth < 430.dp * LocalDensity.current.fontScale
                    val actions = @Composable {
                        if (onSkip != null) TextButton(onClick = onSkip) { Text(stringResource(R.string.skip)) }
                        if (onTest != null && checked != null && checked.issue == null) {
                            Button(onClick = onTest) { Text(stringResource(R.string.how_ran)) }
                        } else TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
                    }
                    if (stack) Column {
                        Text(stringResource(R.string.install_emulator), style = type.titleMedium, modifier = Modifier.padding(top = 6.dp))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { actions() }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(when {
                            checked?.issue != null -> R.string.package_details
                            onSkip == null -> R.string.use_in_emulator
                            else -> R.string.install_emulator
                        }),
                            Modifier.weight(1f), style = type.titleMedium)
                        actions()
                    }
                }
                HorizontalDivider(color = Line)
                BoxWithConstraints(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                    when {
                        checked == null -> Column {
                            Text(stringResource(R.string.checking_saved))
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        checked.issue != null -> Column {
                            Text(stringResource(checked.issue), color = Warning)
                            if (checked.issue !in setOf(R.string.raw_import, R.string.newer_android,
                                    R.string.eden_page_size, R.string.storage_disconnected))
                                Text(stringResource(R.string.review_or_replace))
                            if (onAnother != null) ToolButton(stringResource(R.string.try_another_driver), Icons.Outlined.Refresh, action = onAnother)
                        }
                        else -> {
                            val wide = maxWidth >= 626.dp * LocalDensity.current.fontScale
                            val location = @Composable {
                                Text(folderLabel(entry, checked), color = Accent, style = type.labelLarge)
                                Text(checked.file, style = type.titleMedium)
                                if (entry.fromBackup) Text(stringResource(R.string.backup_confirm),
                                    color = Muted, style = type.bodySmall)
                            }
                            val steps = @Composable {
                                GuideLine(stringResource(R.string.open_emulator_step), stringResource(R.string.note_driver))
                                GuideLine(stringResource(R.string.import_step), stringResource(R.string.pick_zipped))
                                GuideLine(stringResource(R.string.select_new_driver), if (onTest == null)
                                    stringResource(R.string.restart_game)
                                    else stringResource(R.string.restart_return))
                            }
                            val links = @Composable {
                                FlowRow {
                                    ToolButton(stringResource(R.string.copy_filename), Icons.Outlined.ContentCopy) {
                                        context.copyText(fileLabel, checked.file, R.string.filename_copied)
                                    }
                                    if (onNotes != null) ToolButton(stringResource(R.string.log_test), Icons.Outlined.EditNote, action = onNotes)
                                }
                                if (edenProfilesAvailable && onSkip == null && edenLocalFile(entry))
                                    EdenButton(compact = true) { showEden = true }
                                if (apps.isNotEmpty()) {
                                    HorizontalDivider(color = Line)
                                    Text(stringResource(R.string.open_emulator), style = type.titleMedium)
                                    Text(if (onLaunched != null) stringResource(R.string.shortcut_result)
                                        else stringResource(R.string.shortcut_versions), style = type.bodySmall)
                                    FlowRow {
                                        apps.forEach { (name, intent) ->
                                            val fallback = stringResource(R.string.open_from_home, name)
                                            ToolButton(name, Icons.AutoMirrored.Outlined.OpenInNew) {
                                                runCatching { context.startActivity(intent) }.onSuccess { onLaunched?.invoke() }.onFailure {
                                                    Toast.makeText(context, fallback, Toast.LENGTH_SHORT).show()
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
    if (edenProfilesAvailable && showEden) EdenDialog(entry, close = { showEden = false })
}

@Composable
private fun GuideLine(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = type.titleMedium, color = OnSurface)
        Text(body, style = type.bodyMedium, color = Muted)
    }
}

@Composable
internal fun SimpleHelp(dismiss: () -> Unit, replay: () -> Unit, report: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.driver_basics)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ReportButton(report)
            GuideLine(stringResource(R.string.need_driver), stringResource(R.string.already_driver))
            GuideLine(stringResource(R.string.simple_selects), stringResource(R.string.simple_selection_method))
            GuideLine(stringResource(R.string.how_install), stringResource(R.string.simple_install))
            GuideLine(stringResource(R.string.can_undo), stringResource(R.string.undo_emulator))
            GuideLine(stringResource(R.string.need_control), stringResource(R.string.advanced_in_settings))
        }
    }, confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.got_it)) } },
        dismissButton = { TextButton(onClick = replay) { Text(stringResource(R.string.start_tour)) } })
}
