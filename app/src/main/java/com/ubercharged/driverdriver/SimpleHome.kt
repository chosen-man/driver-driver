package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun SimpleHeader(back: Boolean, home: () -> Unit, coffee: () -> Unit, help: () -> Unit, settings: () -> Unit,
                          refresh: () -> Unit, loading: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back) IconButton(modifier = Modifier.focusOutline(), onClick = home) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back_setup), tint = Accent)
        }
        AdaptiveBrand(Modifier.weight(1f))
        if (!back) IconButton(modifier = Modifier.focusOutline(), onClick = refresh, enabled = !loading) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh_drivers), tint = Muted)
        }
        CoffeeButton(coffee)
        IconButton(modifier = Modifier.focusOutline(), onClick = help) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.help), tint = Muted) }
        IconButton(modifier = Modifier.focusOutline(), onClick = settings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings), tint = OnSurface) }
    }
}

@Composable
internal fun SimpleHome(
    state: DriverUiState,
    live: LiveGuide?,
    detected: DeviceProfile,
    checks: Map<String, FileCheck>,
    folderReady: Boolean?,
    observersReady: Boolean,
    onFolder: () -> Unit,
    onRefresh: () -> Unit,
    onReport: () -> Unit,
    onDownload: (SimplePick) -> Unit,
    onSettings: () -> Unit,
    onDetails: (DriverRelease) -> Unit,
    onNotes: (SavedDriver) -> Unit,
    onChooseMode: () -> Unit,
) {
    var files by rememberSaveable { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf<String?>(null) }
    val downloads = remember(state.library) { state.library.filter { it.documentUri != null } }
    val hardware = SimpleAdvice.hardware(detected)
    val loading = state.loadingState == LoadingState.IDLE || state.loadingState == LoadingState.LOADING
    val enabled = remember(state.sources, state.sourceErrors) {
        state.sources.filter { it.enabled && it.repo !in state.sourceErrors }
    }
    var skipped by rememberSaveable(live != null) { mutableStateOf(listOf<String>()) }
    var review by rememberSaveable(live != null) { mutableStateOf<SimpleReview?>(null) }
    val pick = if (live != null || state.loadingState != LoadingState.READY) live?.pick
    else remember(state.releases, enabled, detected, state.library, skipped) {
        SimpleAdvice.recommend(state.releases.filterNot { it.htmlUrl in skipped }, enabled, detected, state.library)
    }
    val entry = downloads.firstOrNull { it.asset.archiveKey == pick?.asset?.archiveKey }
    val check = entry?.let { checks[it.asset.archiveKey] }
    val busy = pick != null && pick.asset.downloadUrl in state.downloadingUrls
    val folder = state.destinationName
    val screen = live?.action ?: guideAction(
        step = TourStep.FILE, folder = folderReady, ready = observersReady && !loading,
        supported = hardware == SimpleAdvice.Hardware.SUPPORTED, asset = pick?.asset,
        saved = entry, health = check, busy = busy, selected = null,
    ).reviewing(review)
    val step = when (screen) {
        GuideAction.FOLDER, GuideAction.REVIEW_FOLDER -> 1
        GuideAction.INSTALL, GuideAction.RESULT -> 3
        else -> 2
    }
    fun showReview(page: SimpleReview?) {
        if (live != null) live.review(page) else review = page
    }
    val hasPrevious = if (live == null) skipped.isNotEmpty() else live.previous != null
    val previous = screen.previousStep(hasPrevious)
    fun goBack() {
        when (previous) {
            SimpleBack.MODES -> onChooseMode()
            SimpleBack.FOLDER -> showReview(SimpleReview.FOLDER)
            SimpleBack.DRIVER -> showReview(SimpleReview.DRIVER)
            SimpleBack.PREVIOUS -> if (live != null) live.previous?.invoke() else {
                review = null
                skipped = skipped.dropLast(1)
            }
        }
    }
    fun another() {
        if (live != null) live.another() else if (pick != null) {
            review = null
            skipped = skipped + pick.release.htmlUrl
        }
    }
    val active = downloads.firstOrNull { it.asset.archiveKey == guide }
    if (active != null) {
        val suitable = remember(active, state.releases, detected) {
            SimpleAdvice.canGuide(active, state.releases, detected)
        }
        if (suitable) InstallDialog(active, { guide = null }) {
            guide = null
            onNotes(active)
        } else AlertDialog(
            onDismissRequest = { guide = null },
            title = { Text(stringResource(R.string.stay_system)) },
            text = { Text(stringResource(R.string.manual_only)) },
            confirmButton = { TextButton(onClick = { guide = null }) { Text(stringResource(R.string.close)) } },
            dismissButton = { TextButton(onClick = { guide = null; onNotes(active) }) { Text(stringResource(R.string.view_notes)) } },
        )
    }
    BackHandler {
        if (files && live == null) files = false else goBack()
    }
    if (files && live == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ToolButton(stringResource(R.string.back_setup), Icons.AutoMirrored.Outlined.ArrowBack) { files = false }
                SectionTitle(stringResource(R.string.my_downloads), Icons.Outlined.FolderOpen)
            }
            items(downloads, key = { it.asset.archiveKey }) { file ->
                val health = checks[file.asset.archiveKey]
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Panel)
                    .clickable(role = Role.Button) { guide = file.asset.archiveKey }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CreatorMark(file.creator)
                    Column(Modifier.weight(1f)) {
                        Text(file.asset.name, style = type.titleSmall, color = OnSurface)
                        Text(if (health?.problem == true) stringResource(health.label) else "${file.creator}  ·  ${stringResource(file.verdict.label)}",
                            style = type.bodyMedium, color = if (health?.problem == true) Warning else Muted)
                    }
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.install_guide), tint = Accent)
                }
            }
        }
        return
    }
    val canSuggest = live == null && hardware == SimpleAdvice.Hardware.SUPPORTED && pick != null
    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.Center) {
        val wide = maxWidth >= 635.dp * LocalDensity.current.fontScale
        val short = maxHeight < 450.dp
        val scroll = rememberScrollState()
        LaunchedEffect(step, pick?.asset?.archiveKey) { scroll.scrollTo(0) }
        val overview = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Memory, null, tint = Accent, modifier = Modifier.size(21.dp))
                    Text(detected.displayName(), color = Accent, style = type.titleSmall)
                }
                Text(if (step == 3) stringResource(R.string.use_driver) else stringResource(R.string.setup_driver), style = type.headlineMedium,
                    modifier = Modifier.semantics { heading() }, color = OnSurface)
                if (canSuggest) {
                    if (wide) {
                        listOf(stringResource(R.string.choose_folder), stringResource(R.string.get_a_driver), stringResource(R.string.use_in_game)).forEachIndexed { i, label ->
                            val tint = if (i + 1 <= step) Accent else Muted
                            Row(Modifier.heightIn(min = 33.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(28.dp).background(if (i + 1 <= step) AccentDim else Surface,
                                    androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                    if (i + 1 < step) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint)
                                    else Text((i + 1).toString(), style = type.labelLarge, color = tint)
                                }
                                Text(label, color = if (i + 1 == step) OnSurface else Muted, style = type.titleSmall)
                            }
                        }
                    } else {
                        LinearProgressIndicator(progress = { step / 3f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToolButton(stringResource(previous.label), Icons.AutoMirrored.Outlined.ArrowBack, action = ::goBack)
                    if (downloads.isNotEmpty() && live == null) {
                        ToolButton(stringResource(R.string.downloads_count, downloads.size), Icons.Outlined.FolderOpen) { files = true }
                    }
                }
            }
        }
        val action = @Composable {
            Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.extraLarge)
                .padding(if (short) 17.dp else 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    screen == GuideAction.CHECKING -> {
                        Text(if (entry != null && check == null) stringResource(R.string.finding_file) else stringResource(R.string.checking_setup), style = type.titleMedium, color = OnSurface)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    hardware != SimpleAdvice.Hardware.SUPPORTED -> {
                        Text(stringResource(R.string.stay_system), style = type.titleLarge, color = OnSurface)
                        Text(if (detected.mali)
                            stringResource(R.string.other_family)
                            else if (hardware == SimpleAdvice.Hardware.UNSUPPORTED)
                                stringResource(R.string.no_gpu_suggestion)
                            else stringResource(R.string.no_gpu_detected),
                            style = type.bodyLarge, color = Muted)
                        ToolButton(stringResource(R.string.open_settings), Icons.Outlined.Settings, action = onSettings)
                    }
                    screen == GuideAction.REVIEW_FOLDER && folder != null -> {
                        Text(stringResource(R.string.folder), style = type.titleLarge, color = OnSurface)
                        Text(folder, style = type.titleMedium, color = Accent)
                        Text(stringResource(R.string.folder_future), color = Muted, style = type.bodyMedium)
                        PrimaryAction(stringResource(R.string.keep_folder), Icons.Outlined.Check, guided = live != null) {
                            showReview(SimpleReview.DRIVER)
                        }
                        if (state.downloadingUrls.isEmpty()) {
                            ToolButton(stringResource(R.string.change_folder), Icons.Outlined.FolderOpen, action = onFolder)
                        } else Text(stringResource(R.string.wait_for_files), color = Muted)
                    }
                    step == 1 -> FolderPrompt(onFolder, guided = live != null, reconnect = folder != null, state.destinationProblem)
                    pick == null -> {
                        val failed = state.sourceErrors.isNotEmpty() || state.loadingState == LoadingState.ERROR
                        Text(if (failed) stringResource(R.string.check_creators_failed) else stringResource(R.string.no_match), style = type.titleLarge, color = OnSurface)
                        Text(state.sourceErrors.commonQuota()?.text() ?: when {
                            hasPrevious -> stringResource(R.string.seen_all)
                            failed -> stringResource(R.string.check_connection)
                            enabled.isEmpty() -> stringResource(R.string.enable_creator)
                            else -> stringResource(R.string.no_stable_match)
                        }, color = Muted, style = type.bodyMedium)
                        if (live != null) PrimaryAction(stringResource(R.string.check_again), Icons.Outlined.Replay, action = live.retry)
                        else if (skipped.isNotEmpty()) PrimaryAction(stringResource(R.string.start_over), Icons.Outlined.Replay) { skipped = emptyList() }
                        else if (failed) PrimaryAction(stringResource(R.string.try_again), Icons.Outlined.Refresh, action = onRefresh)
                        if (failed) ReportButton(onReport)
                        ToolButton(stringResource(R.string.open_settings), Icons.Outlined.Settings, action = onSettings)
                    }
                    else -> {
                        if (live == null) Text(stringResource(R.string.step_three, step), color = Accent, style = type.labelSmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        when {
                            busy -> {
                                val bytes = state.downloadProgress[pick.asset.downloadUrl] ?: 0
                                Text(stringResource(R.string.downloading_driver), style = type.titleLarge, color = OnSurface)
                                LinearProgressIndicator(progress = { (bytes.toFloat() / pick.asset.sizeBytes.coerceAtLeast(1)).coerceIn(0f,1f) },
                                    modifier = Modifier.fillMaxWidth())
                                Text(stringResource(R.string.progress_of, formatBytes(bytes), formatBytes(pick.asset.sizeBytes)), color = Muted)
                            }
                            entry != null && check == null -> {
                                Text(stringResource(R.string.finding_file), color = OnSurface)
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            step == 3 && entry != null -> {
                                Text(stringResource(R.string.downloaded), style = type.headlineSmall, color = OnSurface)
                                Text(entry.asset.name, color = Muted, style = type.bodyMedium)
                                Text(stringResource(R.string.keep_zipped), style = type.bodyMedium, color = OnSurface)
                                PrimaryAction(stringResource(R.string.show_steps), Icons.AutoMirrored.Outlined.MenuBook, guided = live != null) {
                                    if (live != null) live.install() else guide = entry.asset.archiveKey
                                }
                                ToolButton(stringResource(R.string.try_another_driver), Icons.Outlined.Refresh, action = ::another)
                            }
                            else -> {
                                Text(pick.asset.name, style = type.titleMedium, color = OnSurface)
                                Text("${pick.release.sourceName}  ·  ${formatBytes(pick.asset.sizeBytes)}", color = Accent, style = type.labelLarge)
                                Text(check?.takeIf { it.problem }?.let { stringResource(it.label) } ?: pick.reason.text(), style = type.bodyMedium,
                                    color = if (check?.problem == true) Warning else Muted)
                                if (screen == GuideAction.REVIEW_DRIVER) {
                                    PrimaryAction(stringResource(R.string.use_saved), Icons.Outlined.Check, guided = live != null) {
                                        showReview(null)
                                    }
                                } else {
                                    PrimaryAction(if (entry != null) stringResource(R.string.new_copy) else stringResource(R.string.download_driver),
                                        Icons.Outlined.Download, guided = live != null) {
                                        showReview(null)
                                        (live?.download ?: onDownload)(pick)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ToolButton(stringResource(R.string.driver_details), Icons.Outlined.Description) { onDetails(pick.release) }
                                    ToolButton(stringResource(R.string.try_another), Icons.Outlined.Refresh, action = ::another)
                                }
                            }
                        }
                    }
                }
            }
            if (state.autoUpdate) Text(stringResource(R.string.auto_enabled),
                Modifier.padding(top = 8.dp), style = type.bodySmall, color = Muted)
        }
        val layout = Modifier.widthIn(max = 900.dp).fillMaxWidth().verticalScroll(scroll)
            .padding(horizontal = if (wide) 30.dp else 16.dp, vertical = if (short) 12.dp else 22.dp)
        if (wide) Row(layout, horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(.40f)) { overview() }
            Column(Modifier.weight(.60f)) { action() }
        } else Column(layout, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            overview()
            action()
        }
    }
}

@Composable
private fun FolderPrompt(onFolder: () -> Unit, guided: Boolean, reconnect: Boolean, problem: UiMessage?) {
    Text(if (reconnect) stringResource(R.string.reconnect_folder) else stringResource(R.string.where_save), style = type.headlineSmall, color = OnSurface)
    Text(if (reconnect) problem?.text() ?: stringResource(R.string.previous_folder_failed)
        else if (android.os.Build.VERSION.SDK_INT >= 29) stringResource(R.string.choose_downloads)
        else stringResource(R.string.create_documents),
        style = type.bodyLarge, color = Muted)
    PrimaryAction(stringResource(R.string.choose_folder), Icons.Outlined.CreateNewFolder, guided = guided, action = onFolder)
    Text(stringResource(R.string.runs_well), color = Muted, style = type.bodySmall)
}

@Composable
internal fun PrimaryAction(label: String, icon: ImageVector, guided: Boolean = false, action: () -> Unit) {
    Button(onClick = action, modifier = Modifier.fillMaxWidth().focusOutline().guideTarget(guided).heightIn(min = 52.dp), shape = MaterialTheme.shapes.medium) {
        Icon(icon, null, Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = type.titleSmall)
    }
}
