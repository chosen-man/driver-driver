package com.ubercharged.driverdriver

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
        if (back) IconButton(onClick = home) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to setup", tint = Accent)
        }
        AdaptiveBrand(Modifier.weight(1f))
        if (!back) IconButton(onClick = refresh, enabled = !loading) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Icon(Icons.Outlined.Refresh, "Refresh drivers", tint = Muted)
        }
        CoffeeButton(coffee)
        IconButton(onClick = help) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, "Help", tint = Muted) }
        IconButton(onClick = settings) { Icon(Icons.Outlined.Settings, "Settings", tint = OnSurface) }
    }
}

@Composable
internal fun SimpleHome(
    state: DriverUiState,
    live: LiveGuide?,
    detected: DeviceProfile,
    checks: Map<String, FileCheck>,
    onFolder: () -> Unit,
    onRefresh: () -> Unit,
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
    val pick = if (live != null) live.pick else remember(state.releases, enabled, detected, state.library, skipped) {
        SimpleAdvice.recommend(state.releases.filterNot { it.htmlUrl in skipped }, enabled, detected, state.library)
    }
    val entry = downloads.firstOrNull { it.asset.archiveKey == pick?.asset?.archiveKey }
    val check = entry?.let { checks[it.asset.archiveKey] }
    val busy = pick != null && pick.asset.downloadUrl in state.downloadingUrls
    val folder = state.destinationName
    val screen = live?.action ?: when {
        loading && pick == null -> GuideAction.CHECKING
        pick == null -> GuideAction.NO_MATCH
        busy -> GuideAction.TRANSFER
        entry != null && check == null -> GuideAction.CHECKING
        entry?.checksum != null && TourStep.canImport(check, false) -> GuideAction.INSTALL
        folder == null -> GuideAction.FOLDER
        else -> GuideAction.DOWNLOAD
    }.reviewing(review)
    val step = when (screen) {
        GuideAction.FOLDER, GuideAction.REVIEW_FOLDER -> 1
        GuideAction.INSTALL -> 3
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
            title = { Text("Keep the system driver") },
            text = { Text("We can’t confirm this file is a good match for your device. Try a suggestion from Simple, or review the file in Advanced → My drivers.") },
            confirmButton = { TextButton(onClick = { guide = null }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { guide = null; onNotes(active) }) { Text("View notes") } },
        )
    }
    BackHandler {
        if (files && live == null) files = false else goBack()
    }
    if (files && live == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ToolButton("Back to setup", Icons.AutoMirrored.Outlined.ArrowBack) { files = false }
                SectionTitle("My downloads", Icons.Outlined.FolderOpen)
            }
            items(downloads, key = { it.asset.archiveKey }) { file ->
                val health = checks[file.asset.archiveKey]
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Panel)
                    .clickable(role = Role.Button) { guide = file.asset.archiveKey }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CreatorMark(file.creator)
                    Column(Modifier.weight(1f)) {
                        Text(file.asset.name, style = type.titleSmall, color = OnSurface)
                        Text(if (health?.problem == true) health.label else "${file.creator}  ·  ${file.verdict.label}",
                            style = type.bodyMedium, color = if (health?.problem == true) Warning else Muted)
                    }
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, "Install guide", tint = Accent)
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
                    Text(detected.label, color = Accent, style = type.titleSmall)
                }
                Text(if (step == 3) "Use your driver" else "Set up a driver", style = type.headlineMedium,
                    modifier = Modifier.semantics { heading() }, color = OnSurface)
                if (canSuggest) {
                    if (wide) {
                        listOf("Choose a folder", "Download a driver", "Use it in a game").forEachIndexed { i, label ->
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
                    ToolButton(previous.label, Icons.AutoMirrored.Outlined.ArrowBack, action = ::goBack)
                    if (downloads.isNotEmpty() && live == null) {
                        ToolButton("My downloads · ${downloads.size}", Icons.Outlined.FolderOpen) { files = true }
                    }
                }
            }
        }
        val action = @Composable {
            Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.extraLarge)
                .padding(if (short) 17.dp else 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    live?.action == GuideAction.CHECKING || state.loadingState == LoadingState.IDLE || (loading && pick == null) -> {
                        Text("Checking for a suitable driver…", style = type.titleMedium, color = OnSurface)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    hardware != SimpleAdvice.Hardware.SUPPORTED -> {
                        Text("Keep the system driver", style = type.titleLarge, color = OnSurface)
                        Text(if (hardware == SimpleAdvice.Hardware.UNSUPPORTED)
                            "These drivers are for other graphics chips. Leave your emulator’s driver set to System or Default."
                            else "We couldn’t identify a supported Adreno graphics chip. Leave your emulator on System or Default.",
                            style = type.bodyLarge, color = Muted)
                        ToolButton("Open settings", Icons.Outlined.Settings, action = onSettings)
                    }
                    screen == GuideAction.REVIEW_FOLDER && folder != null -> {
                        Text("Download folder", style = type.titleLarge, color = OnSurface)
                        Text(folder, style = type.titleMedium, color = Accent)
                        Text("Changing folders only affects future downloads.", color = Muted, style = type.bodyMedium)
                        PrimaryAction("Keep this folder", Icons.Outlined.Check, guided = live != null) {
                            showReview(SimpleReview.DRIVER)
                        }
                        if (state.downloadingUrls.isEmpty()) {
                            ToolButton("Change folder", Icons.Outlined.FolderOpen, action = onFolder)
                        } else Text("Wait for downloads to finish before changing folders.", color = Muted)
                    }
                    step == 1 -> FolderPrompt(onFolder, guided = live != null)
                    pick == null -> {
                        val failed = state.sourceErrors.isNotEmpty() || state.loadingState == LoadingState.ERROR
                        Text(if (failed) "Couldn’t check all creators" else "No clear match", style = type.titleLarge, color = OnSurface)
                        Text(when {
                            hasPrevious -> "You've seen all our suggestions. You can keep using the system driver."
                            failed -> "Check your connection and try again. Your existing downloads are still available."
                            enabled.isEmpty() -> "In Settings, switch to Advanced and turn on a creator under Drivers."
                            else -> "We couldn’t find a stable match from your selected creators. Keep System or Default, or review other builds in Advanced."
                        }, color = Muted, style = type.bodyMedium)
                        if (live != null) PrimaryAction("Check again", Icons.Outlined.Replay, action = live.retry)
                        else if (skipped.isNotEmpty()) PrimaryAction("Start over", Icons.Outlined.Replay) { skipped = emptyList() }
                        else if (failed) PrimaryAction("Try again", Icons.Outlined.Refresh, action = onRefresh)
                        ToolButton("Open settings", Icons.Outlined.Settings, action = onSettings)
                    }
                    else -> {
                        if (live == null) Text("STEP $step OF 3", color = Accent, style = type.labelSmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        when {
                            busy -> {
                                val bytes = state.downloadProgress[pick.asset.downloadUrl] ?: 0
                                Text("Downloading your driver", style = type.titleLarge, color = OnSurface)
                                LinearProgressIndicator(progress = { (bytes.toFloat() / pick.asset.sizeBytes.coerceAtLeast(1)).coerceIn(0f,1f) },
                                    modifier = Modifier.fillMaxWidth())
                                Text("${formatBytes(bytes)} of ${formatBytes(pick.asset.sizeBytes)}", color = Muted)
                            }
                            entry != null && check == null -> {
                                Text("Finding your saved file…", color = OnSurface)
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            step == 3 && entry != null -> {
                                Text("Downloaded", style = type.headlineSmall, color = OnSurface)
                                Text(entry.asset.name, color = Muted, style = type.bodyMedium)
                                Text("Keep the file zipped. Your emulator installs it and lets you switch back.", style = type.bodyMedium, color = OnSurface)
                                PrimaryAction("Show install steps", Icons.AutoMirrored.Outlined.MenuBook, guided = live != null) {
                                    if (live != null) live.install() else guide = entry.asset.archiveKey
                                }
                                ToolButton("Try another driver", Icons.Outlined.Refresh, action = ::another)
                            }
                            else -> {
                                Text(pick.asset.name, style = type.titleMedium, color = OnSurface)
                                Text("${pick.release.sourceName}  ·  ${formatBytes(pick.asset.sizeBytes)}", color = Accent, style = type.labelLarge)
                                Text(check?.takeIf { it.problem }?.label ?: pick.reason, style = type.bodyMedium,
                                    color = if (check?.problem == true) Warning else Muted)
                                if (screen == GuideAction.REVIEW_DRIVER) {
                                    PrimaryAction("Use saved file", Icons.Outlined.Check, guided = live != null) {
                                        showReview(null)
                                    }
                                } else {
                                    PrimaryAction(if (entry != null) "Download a new copy" else "Download driver",
                                        Icons.Outlined.Download, guided = live != null) {
                                        showReview(null)
                                        (live?.download ?: onDownload)(pick)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ToolButton("Driver details", Icons.Outlined.Description) { onDetails(pick.release) }
                                    ToolButton("Try another", Icons.Outlined.Refresh, action = ::another)
                                }
                            }
                        }
                    }
                }
            }
            if (state.autoUpdate) Text("Automatic downloads are on. Manage them in Settings → Downloads.",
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
private fun FolderPrompt(onFolder: () -> Unit, guided: Boolean) {
    Text("Where should we save it?", style = type.headlineSmall, color = OnSurface)
    Text(if (guided) "A driver helps your emulator draw the game. We’ll save each download in its creator’s folder."
        else "Open Documents, create a folder called Drivers, then tap Use this folder and Allow.",
        style = type.bodyLarge, color = Muted)
    PrimaryAction("Choose a folder", Icons.Outlined.CreateNewFolder, guided = guided, action = onFolder)
    Text("If your game already runs well, keep the system driver.", color = Muted, style = type.bodySmall)
}

@Composable
internal fun PrimaryAction(label: String, icon: ImageVector, guided: Boolean = false, action: () -> Unit) {
    Button(onClick = action, modifier = Modifier.fillMaxWidth().guideTarget(guided).heightIn(min = 52.dp), shape = MaterialTheme.shapes.medium) {
        Icon(icon, null, Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, style = type.titleSmall)
    }
}
