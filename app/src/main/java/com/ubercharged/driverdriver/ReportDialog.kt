package com.ubercharged.driverdriver

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri

@Composable
internal fun ReportButton(onClick: () -> Unit) {
    ToolButton(stringResource(R.string.report_problem), Icons.Outlined.BugReport, action = onClick)
}

@Composable
internal fun ReportDialog(
    area: ReportArea, gpu: String?, mode: AppMode? = null, copy: ((String) -> Boolean)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val label = stringResource(R.string.report_problem)
    val copyReport: (String) -> Boolean = copy ?: { text ->
        context.copyText(label, text, R.string.report_copied, sensitive = true)
    }
    val device = rememberSaveable {
        reportHardware(Build.VERSION.SDK_INT, gpu, if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null,
            Build.VERSION.RELEASE)
    }
    val info = listOfNotNull(
        "Driver Driver " + BuildConfig.VERSION_NAME,
        if (area.autopilot) stringResource(R.string.eden_title) else mode?.let { stringResource(it.label) },
        if (area != ReportArea.APP && area != ReportArea.INTRO) stringResource(area.label) else null,
    ).joinToString(" · ")
    var problem by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }
    var includeDevice by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val report = if (reviewing && problem.isNotBlank()) {
        val label = stringResource(R.string.report_steps)
        remember(problem, steps, info, label, area, includeDevice, device) {
            ProblemReport.create(area, problem, if (steps.isBlank()) "" else "$label\n" + steps.trim(),
                if (includeDevice) "$info\n$device" else info)
        }
    } else null

    fun close() {
        if (problem.isBlank() && steps.isBlank()) onDismiss() else discard = true
    }
    fun back() {
        if (reviewing) reviewing = false else close()
    }
    Dialog(onDismissRequest = ::back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val focus = LocalFocusManager.current
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center) {
            // With a landscape keyboard there may only be room for the focused field.
            @OptIn(ExperimentalLayoutApi::class)
            val typing = WindowInsets.isImeVisible && maxHeight < 190.dp && report == null
            Card(Modifier.widthIn(max = 570.dp).fillMaxWidth().padding(vertical = if (typing) 2.dp else 10.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                if (!typing) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (report == null) Icon(Icons.Outlined.BugReport, null, Modifier.padding(horizontal = 12.dp), tint = Accent)
                        else IconButton(onClick = ::back, modifier = Modifier.focusOutline()) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.report_edit))
                        }
                        Text(stringResource(if (report == null) R.string.report_problem else R.string.report_review),
                            Modifier.weight(1f).semantics { heading() }, style = type.titleMedium)
                        IconButton(onClick = ::close, modifier = Modifier.focusOutline()) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.close))
                        }
                    }
                    HorizontalDivider(color = Line)
                }
                key(reviewing) {
                    val scroll = rememberScrollState()
                    val thumb = Muted.copy(alpha = .7f)
                    Column(Modifier.fillMaxWidth().weight(1f, fill = false).drawWithContent {
                        drawContent()
                        if (scroll.maxValue > 0 && size.height > 0) {
                            val width = 3.dp.toPx()
                            val height = (size.height * size.height / (size.height + scroll.maxValue))
                                .coerceIn(minOf(30.dp.toPx(), size.height), size.height)
                            val top = (size.height - height) * scroll.value / scroll.maxValue
                            drawRoundRect(thumb, Offset(size.width - 6.dp.toPx(), top), Size(width, height), CornerRadius(width))
                        }
                    }.verticalScroll(scroll).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (report == null) {
                            Text(info, style = type.labelLarge, color = Accent)
                            Text(stringResource(R.string.report_thanks), style = type.bodyMedium, color = Muted)
                            ReportInput(R.string.report_what, problem, "report-problem", typing) { problem = it }
                            ReportInput(R.string.report_steps, steps, "report-steps", typing, R.string.report_steps_hint) { steps = it }
                            CheckRow(stringResource(R.string.report_include_device), device, includeDevice) { includeDevice = it }
                            Text(stringResource(R.string.report_privacy), style = type.bodySmall, color = Muted)
                            Button(enabled = problem.isNotBlank(), modifier = Modifier.fillMaxWidth().focusOutline(),
                                onClick = { focus.clearFocus(); reviewing = true }) {
                                Text(stringResource(R.string.report_review))
                            }
                        } else ReportReview(context, report, copyReport)
                    }
                }
            }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = {
        Text(stringResource(R.string.report_discard))
    }, confirmButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.report_discard_action)) }
    }, dismissButton = {
        TextButton(onClick = { discard = false }) { Text(stringResource(R.string.report_keep)) }
    })
}

@Composable
private fun ReportInput(
    label: Int, value: String, tag: String, typing: Boolean, hint: Int? = null, update: (String) -> Unit,
) {
    val limit = ProblemReport.FIELD_LIMIT
    OutlinedTextField(value, { update(limitDraft(it, limit)) },
        modifier = Modifier.fillMaxWidth().testTag(tag).formNavigation(), label = { Text(stringResource(label)) },
        minLines = if (typing) 1 else 2, maxLines = if (typing) 2 else 5,
        supportingText = if ((typing || hint == null) && value.length < limit - 200) null else ({
            Text(if (value.length >= limit - 200) "${value.length} / $limit" else stringResource(requireNotNull(hint)))
        }))
}

@Composable
private fun ReportReview(context: Context, report: ProblemReport, copy: (String) -> Boolean) {
    var failed by rememberSaveable { mutableStateOf(false) }
    val paste = report.needsPaste

    fun draft(email: Boolean) {
        if (paste && !copy(report.body)) return
        val intent = if (email) {
            val link = if (paste) report.emailTitleOnly else report.email
            Intent(Intent.ACTION_SENDTO, link.toUri()).apply {
                putExtra(Intent.EXTRA_SUBJECT, report.title)
                if (!paste) putExtra(Intent.EXTRA_TEXT, report.body)
            }
        } else {
            val link = if (paste) report.githubTitleOnly else report.github
            Intent(Intent.ACTION_VIEW, link.toUri())
        }
        failed = try { context.startActivity(intent); false } catch (_: RuntimeException) { true }
    }

    SelectionContainer {
        Column(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(report.title, style = type.titleMedium)
            Text(report.body, style = type.bodyMedium)
        }
    }
    Text(stringResource(R.string.report_notice, REPORT_EMAIL), color = Muted, style = type.bodyMedium)
    if (paste) Text(stringResource(R.string.report_long), color = Warning, style = type.bodyMedium)
    if (failed) Text(stringResource(R.string.report_failed),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
    Button(onClick = { draft(email = false) }, modifier = Modifier.fillMaxWidth().focusOutline()) {
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (paste) R.string.report_copy_github else R.string.github_review))
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToolButton(stringResource(if (paste) R.string.report_copy_email else R.string.report_email),
            Icons.Outlined.Email) { draft(email = true) }
        ToolButton(stringResource(R.string.report_copy), Icons.Outlined.ContentCopy) {
            copy(report.plainText)
        }
    }
}
