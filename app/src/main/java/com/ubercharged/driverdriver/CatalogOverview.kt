package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

internal fun lastCheckedTime(value: String?, locale: java.util.Locale = java.util.Locale.getDefault()): String? = runCatching {
    val instant = Instant.parse(value)
    val today = instant.atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
    val format = if (today) DateFormat.getTimeInstance(DateFormat.SHORT, locale)
        else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
    format.format(Date.from(instant))
}.getOrNull()

@Composable
internal fun DeviceOverview(
    state: DriverUiState, folderReady: Boolean?, wide: Boolean, highlightFolder: Boolean,
    creatorCount: Int, onChoose: () -> Unit, onRefresh: () -> Unit, onDetails: () -> Unit,
) {
    val checking = state.loadingState == LoadingState.LOADING || state.loadingState == LoadingState.IDLE
    val locale = LocalConfiguration.current.locales[0]
    val lastCheck = remember(state.lastChecked, locale) { lastCheckedTime(state.lastChecked, locale) }
    val failed = state.loadingState == LoadingState.ERROR || state.sourceErrors.isNotEmpty()
    val refreshed = when {
        creatorCount == 0 && !checking -> stringResource(R.string.choose_creators)
        checking -> stringResource(R.string.reading_releases)
        state.loadingState == LoadingState.READY && state.sourceErrors.size in 1 until creatorCount ->
            stringResource(R.string.checked_partial, creatorCount - state.sourceErrors.size, creatorCount)
        failed -> state.sourceErrors.commonQuota()?.text() ?: stringResource(R.string.stale_overview)
        lastCheck == null -> stringResource(R.string.pending_check)
        else -> stringResource(R.string.checked_at, lastCheck)
    }
    val tint = if (failed) Warning else Muted
    val title = androidx.compose.ui.platform.LocalContext.current.displayGpu(state.deviceProfile)
    val shape = MaterialTheme.shapes.large
    Column(Modifier.fillMaxWidth().clip(shape).background(Panel)) {
        Box(Modifier.fillMaxWidth().background(lerp(Panel, Accent, .068f))) {
            if (wide) CircuitLines(Accent, Modifier.align(Alignment.TopEnd).size(135.dp, 82.dp))
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).focusOutline().clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.device_details), onClick = onDetails)
                    .heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Memory, null, Modifier.size(if (wide) 32.dp else 27.dp), tint = Accent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, color = OnSurface, style = if (wide) type.headlineSmall else type.titleLarge,
                            modifier = Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val android = "Android ${Build.VERSION.RELEASE}"
                        Text(if (wide) android else "$android · $refreshed", style = type.bodySmall, color = tint)
                    }
                    Icon(Icons.Outlined.Info, stringResource(R.string.device_details), Modifier.size(18.dp), tint = Muted)
                }
                if (!wide) IconButton(modifier = Modifier.focusOutline(), enabled = !checking, onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh_drivers), tint = Muted)
                }
            }
        }
        val setting = @Composable {
            val reconnect = folderReady == false && state.destinationName != null
            val label = when {
                reconnect -> stringResource(R.string.reconnect_folder)
                folderReady == true -> state.destinationName.orEmpty()
                state.ramboMode && !highlightFolder -> stringResource(R.string.landing_zone)
                else -> stringResource(R.string.choose_folder)
            }
            Row(Modifier.fillMaxWidth().focusOutline().guideTarget(highlightFolder).clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClick = onChoose).heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically) {
                val color = if (reconnect) Warning else if (folderReady == true) OnSurface else Accent
                Icon(Icons.Outlined.FolderOpen, null, Modifier.size(20.dp), tint = color)
                Column(Modifier.weight(1f)) {
                    if (wide) Text(stringResource(R.string.folder), style = type.bodySmall, color = Muted)
                    Text(label, color = color, style = type.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (reconnect) state.destinationProblem?.let { Text(it.text(), color = Warning, style = type.bodySmall) }
                }
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = Muted)
            }
        }
        if (wide) {
            Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.creators_count, creatorCount), color = OnSurface, style = type.titleSmall)
                    Text(refreshed, color = tint, style = type.bodySmall)
                }
                IconButton(modifier = Modifier.focusOutline(), onClick = onRefresh, enabled = !checking) {
                    Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh_drivers), tint = Muted)
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = Line)
            setting()
        } else if (folderReady == false || highlightFolder) setting()
        if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
internal fun CatalogIssues(
    state: DriverUiState, signingIn: Boolean, onSignIn: () -> Unit,
    retry: (Set<String>?) -> Unit, report: () -> Unit,
) {
    val errors = state.sourceErrors
    val enabled = state.loadingState != LoadingState.LOADING
    val global = errors.isEmpty() || state.loadingState == LoadingState.ERROR
    val quota = if (global) null else errors.commonQuota()
    var expanded by rememberSaveable(errors.keys) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (global) {
            Text(stringResource(R.string.check_creators_failed), style = type.titleSmall, color = OnSurface)
            Text(stringResource(R.string.check_connection), style = type.bodySmall, color = Muted)
        } else {
            val affected = if (errors.size <= 2) errors.keys.joinToString { repo ->
                state.sources.firstOrNull { it.repo == repo }?.takeUnless { it.custom }?.displayName
                    ?: DriverCatalog.displayRepo(repo)
            } else stringResource(R.string.affected_creators, errors.size)
            val reason = errors.values.map { it.message }.distinct().singleOrNull()
            if (reason == null) Text(stringResource(R.string.refresh_failures, affected),
                style = type.bodyMedium, color = OnSurface)
            else {
                Text(affected, style = type.titleSmall, color = OnSurface)
                Text(reason.text(), style = type.bodyMedium, color = OnSurface)
                if (reason.id != R.string.files_unverified && state.releases.any { it.sourceRepo in errors }) {
                    Text(stringResource(R.string.stale_overview), style = type.bodySmall, color = Muted)
                }
            }
            if (quota != null && state.githubUser == null) {
                Text(stringResource(R.string.signin_benefit), style = type.bodySmall, color = Muted)
            }
            if (expanded && quota == null) errors.forEach { (repo, failure) ->
                Text(DriverCatalog.displayRepo(repo) + " · " + failure.message.text(), style = type.bodySmall, color = OnSurface)
            }
        }
        FlowRow {
            TextButton(onClick = { retry(if (global) null else errors.keys) }, enabled = enabled,
                modifier = Modifier.focusOutline()) { Text(stringResource(R.string.try_again)) }
            if (!global && quota == null && errors.size > 1) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.focusOutline()) {
                    Text(stringResource(if (expanded) R.string.hide_details else R.string.details))
                }
            } else if (quota != null && state.githubUser == null) {
                TextButton(onClick = onSignIn, modifier = Modifier.focusOutline()) {
                    Text(stringResource(if (signingIn) R.string.view_code else R.string.github_signin))
                }
            }
            ReportButton(report)
        }
    }
}

@Composable
internal fun DeviceDetails(
    detected: DeviceProfile, profile: DeviceProfile, state: DriverUiState,
) {
    val sdk = Build.VERSION.SDK_INT
    Text("${Build.MANUFACTURER} ${Build.MODEL}", style = type.headlineSmall, color = OnSurface)
    Text("${detected.displayName()} · Android ${Build.VERSION.RELEASE} · API $sdk", style = type.titleMedium, color = Accent)
    val soc = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeUnless { it == Build.UNKNOWN } else null
    Text(listOfNotNull(soc, Build.SUPPORTED_ABIS.firstOrNull()).joinToString(" · "), style = type.bodyMedium, color = Muted)
    if (detected != profile) Text(stringResource(R.string.override_applies, profile.displayName()), color = Warning)
    Text(when {
        detected.hasArmModel -> stringResource(R.string.panvk_check)
        detected.otherGpu || detected.legacyAdreno || detected.label == "Virtual GPU" -> stringResource(R.string.no_confirmed_gpu)
        detected.adrenoGeneration == null -> stringResource(R.string.identify_manually)
        else -> stringResource(R.string.how_matching)
    }, style = type.bodyLarge, color = OnSurface)
    HorizontalDivider(color = Line)
    Text(stringResource(R.string.app_saves_archives),
        color = Muted, style = type.bodyMedium)
    lastCheckedTime(state.lastChecked, LocalConfiguration.current.locales[0])?.let { Text(stringResource(R.string.last_complete, it), color = Muted, style = type.bodySmall) }
}

@Composable
internal fun ArchiveDialog(
    request: ArchiveRequest, assessment: ArchiveReview, destination: String?, dismiss: () -> Unit,
    choose: () -> Unit, confirm: () -> Unit,
) {
    val context = LocalContext.current
    val asset = request.entry.asset
    AlertDialog(onDismissRequest = dismiss, title = {
        Text(if (assessment.blocked != null) stringResource(R.string.device_requirements) else stringResource(R.string.review_download))
    }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(asset.name, color = OnSurface, style = type.titleMedium)
            Text(listOfNotNull(assessment.repo?.let(DriverCatalog::displayRepo), formatBytes(asset.sizeBytes)).joinToString(" · "), color = Muted, style = type.bodySmall)
            HorizontalDivider(color = Line)
            if (assessment.blocked != null) Text(assessment.blocked.text(), color = Warning)
            else {
                if (assessment.reasons.isEmpty()) Text(assessment.match.reason.text(), style = type.bodyMedium)
                assessment.reasons.forEach { Text(it.text(), color = OnSurface, style = type.bodyMedium) }
                Text(assessment.checksum.text(), style = type.bodyMedium, color = Muted)
                if (destination != null) Text("$destination → ${request.entry.creator}", style = type.labelLarge, color = Accent)
            }
            val gitLab = assessment.repo == DriverCatalog.DROID || DriverCatalog.retired(assessment.repo)
            val url = if (gitLab) DroidDeckFeed.PAGE else request.release?.htmlUrl?.takeIf { it.startsWith("https://github.com/") }
                ?: assessment.repo?.let { "https://github.com/$it/releases" }
            if (url != null) ToolButton(stringResource(if (gitLab) R.string.creator_releases else R.string.view_github), Icons.AutoMirrored.Outlined.OpenInNew) { context.openWebLink(url) }
        }
    }, confirmButton = {
        if (assessment.blocked == null) Button(onClick = if (destination == null) choose else confirm,
            modifier = Modifier.focusOutline()) { Text(if (destination == null) stringResource(R.string.choose_folder) else stringResource(R.string.download)) }
    }, dismissButton = {
        TextButton(onClick = dismiss, modifier = Modifier.focusOutline()) { Text(if (assessment.blocked != null) stringResource(R.string.close) else stringResource(R.string.cancel)) }
    })
}
