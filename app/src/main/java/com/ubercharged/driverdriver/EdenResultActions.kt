package com.ubercharged.driverdriver

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.History
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun EdenInspectionFailure(
    failure: UiMessage, stale: Boolean, busy: Boolean,
    retry: () -> Unit, pick: () -> Unit, report: () -> Unit,
) {
    Text(failure.text(), color = Warning)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!stale && failure.id != R.string.storage_disconnected) {
            FilledTonalButton(onClick = retry, enabled = !busy) { Text(stringResource(R.string.try_again)) }
        }
        OutlinedButton(onClick = pick, enabled = !busy) { Text(stringResource(R.string.review_driver)) }
        ReportButton(report)
    }
}

/** Saving a result and reporting a bug are independent. Neither closing the guide nor
 * opening a report should cause a failed launch to replace an earlier working setup. */
@Composable
internal fun EdenResultActions(
    test: EdenTestStatus, busy: Boolean, filename: String?,
    save: (DriverVerdict) -> Unit, close: () -> Unit, report: () -> Unit, reportOpen: Boolean,
) {
    var review by rememberSaveable(filename) { mutableStateOf(false) }
    val enabled = test == EdenTestStatus.READY && !busy
    Text(stringResource(R.string.how_ran), style = type.titleMedium)
    if (test == EdenTestStatus.READY) Text(stringResource(R.string.eden_record), style = type.bodySmall, color = Muted)
    else Text(stringResource(if (test == EdenTestStatus.MISMATCH) R.string.eden_different else R.string.stale_entry),
        color = Warning, style = type.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { save(DriverVerdict.WORKS) }, enabled = enabled) { Text(stringResource(R.string.worked)) }
        OutlinedButton(onClick = { review = true }, enabled = enabled) { Text(stringResource(R.string.had_issue)) }
        TextButton(onClick = close, enabled = !busy) { Text(stringResource(R.string.untested)) }
        if (test == EdenTestStatus.MISMATCH) {
            ToolButton(stringResource(R.string.eden_issue_review), Icons.AutoMirrored.Outlined.HelpOutline, enabled = !busy) { review = true }
        }
    }
    // The keyboard can cause the lazy list to create a new dialog over an open draft.
    // Keep the request to review, and show only the frontmost window until the draft closes.
    if (review && !reportOpen) EdenIssueReview(filename, enabled, dismiss = { review = false }, keep = {
        review = false
        close()
    }, confirm = {
        review = false
        save(DriverVerdict.ISSUES)
    }, report = report)
}

@Composable
private fun EdenIssueReview(
    filename: String?, enabled: Boolean, dismiss: () -> Unit, keep: () -> Unit,
    confirm: () -> Unit, report: () -> Unit,
) {
    Dialog(onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Card(Modifier.widthIn(max = 540.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.eden_issue_review), style = type.titleMedium,
                        modifier = Modifier.weight(1f).semantics { heading() })
                    IconButton(onClick = dismiss) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                }
                HorizontalDivider(color = Line)
                val state = rememberLazyListState()
                Box(Modifier.weight(1f, fill = false)) {
                    LazyColumn(Modifier.fillMaxWidth().testTag("eden-launch-help"), state = state,
                        contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { Text(filename ?: stringResource(R.string.eden_system), color = Accent, style = type.titleSmall) }
                        item { LaunchHint(Icons.Outlined.FolderOpen, stringResource(R.string.eden_launch_storage)) }
                        item { LaunchHint(Icons.Outlined.Refresh, stringResource(
                            if (filename == null) R.string.eden_restart else R.string.eden_launch_retry)) }
                        item { LaunchHint(Icons.Outlined.History,
                            stringResource(R.string.eden_keep_previous, stringResource(R.string.untested))) }
                        item {
                            FilledTonalButton(onClick = keep, modifier = Modifier.fillMaxWidth().focusOutline()) {
                                Text(stringResource(R.string.untested), textAlign = TextAlign.Center)
                            }
                        }
                        if (enabled) item {
                            OutlinedButton(onClick = confirm, modifier = Modifier.fillMaxWidth().focusOutline()) {
                                Text(stringResource(R.string.eden_save_issue), textAlign = TextAlign.Center)
                            }
                        }
                        item { ReportButton(report) }
                    }
                    Box(Modifier.matchParentSize()) { VisibleScrollIndicator(state, Modifier.align(Alignment.CenterEnd)) }
                }
            }
        }
    }
}

@Composable
private fun LaunchHint(icon: ImageVector, text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Accent, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Text(text, style = type.bodyMedium, modifier = Modifier.weight(1f))
    }
}
