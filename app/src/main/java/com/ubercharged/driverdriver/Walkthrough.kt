package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal enum class GuideAction { CREATORS, CHECKING, FOLDER, NO_MATCH, DOWNLOAD, TRANSFER, INSTALL, RESULT, REVIEW_FOLDER, REVIEW_DRIVER }

// Reconcile against the live folder, WorkManager and library. A bookmark, an unrelated
// worker's success, or an old file behind a reused GitHub link cannot advance the guide.
internal fun guideAction(
    step: TourStep, folder: Boolean?, ready: Boolean, supported: Boolean,
    asset: DriverAsset?, saved: SavedDriver?, health: FileCheck?, busy: Boolean, selected: String?,
): GuideAction = when {
    step in listOf(TourStep.TEST, TourStep.NO_MENU, TourStep.RECOVERY, TourStep.DONE) -> GuideAction.RESULT
    step == TourStep.CREATORS -> GuideAction.CREATORS
    !ready || folder == null -> GuideAction.CHECKING
    !supported -> GuideAction.NO_MATCH
    !folder -> GuideAction.FOLDER
    asset == null || selected != null && selected != asset.archiveKey -> GuideAction.NO_MATCH
    busy -> GuideAction.TRANSFER
    saved?.asset?.archiveKey != asset.archiveKey || saved.documentUri == null -> GuideAction.DOWNLOAD
    health == null -> GuideAction.CHECKING
    saved.checksum == null || !TourStep.canImport(health, false) -> GuideAction.DOWNLOAD
    else -> GuideAction.INSTALL
}

// Keep the old names readable for people who started the previous walkthrough.
internal enum class TourStep {
    INTRO, CREATORS, FOLDER, FILE, IMPORT, HANDOFF, TEST, RECOVERY, NO_MENU, DONE;

    companion object {
        fun forMode(mode: AppMode) = entries.filter { it != CREATORS || mode == AppMode.ADVANCED }
        fun resume(step: String?, mode: AppMode) = when (val saved = forMode(mode).find { it.name == step }) {
            null, INTRO -> if (mode == AppMode.SIMPLE) FOLDER else CREATORS
            HANDOFF -> TEST
            else -> saved
        }
        fun canImport(check: FileCheck?, busy: Boolean) = !busy && check != null && !check.problem && check != FileCheck.NO_HASH
    }
}

internal class LiveGuide(
    val action: GuideAction,
    val pick: SimplePick?,
    val file: SavedDriver?,
    val creatorsDone: () -> Unit,
    val download: (SimplePick) -> Unit,
    val install: () -> Unit,
    val another: () -> Unit,
    val retry: () -> Unit,
    val skip: () -> Unit,
    val review: (SimpleReview?) -> Unit,
    val previous: (() -> Unit)?,
) {
    val needsDownload get() = action == GuideAction.DOWNLOAD || action == GuideAction.TRANSFER
    val needsLibrary get() = action == GuideAction.INSTALL || action == GuideAction.RESULT
}

@Composable
internal fun rememberLiveGuide(
    mode: AppMode, preferences: AppPreferences, state: DriverUiState, detected: DeviceProfile,
    checks: Map<String, FileCheck>, folderReady: Boolean?, observersReady: Boolean, paused: Boolean,
    onFinish: () -> Unit, onRetry: () -> Unit, onNotes: (SavedDriver) -> Unit,
    onDownload: (SimplePick) -> Unit, onDrivers: () -> Unit,
): LiveGuide {
    var step by remember(mode) { mutableStateOf(TourStep.resume(preferences.tourStep(mode), mode)) }
    var target by remember(mode) { mutableStateOf(preferences.tourKey(mode)) }
    var skipped by remember(mode) { mutableStateOf(preferences.tourSkips(mode)) }
    var review by remember(mode) { mutableStateOf(preferences.tourReview(mode)) }
    var verdict by remember(mode) { mutableStateOf(preferences.tourVerdict(mode)) }
    val selectedHealth = checks[target]
    val pick = if (state.loadingState != LoadingState.READY) null else remember(
        state.releases, state.sources, state.sourceErrors, detected, state.library, skipped, target, selectedHealth
    ) {
        SimpleAdvice.forWalkthrough(state.releases.filterNot { it.htmlUrl in skipped }, state.sources, detected,
            state.library, state.sourceErrors, target, selectedHealth)
    }
    val entry = state.library.find { it.asset.archiveKey == (target ?: pick?.asset?.archiveKey) }
    val loading = state.loadingState == LoadingState.IDLE || state.loadingState == LoadingState.LOADING
    val action = guideAction(step, folderReady, observersReady && !loading,
        SimpleAdvice.hardware(detected) == SimpleAdvice.Hardware.SUPPORTED, pick?.asset, entry,
        checks[entry?.asset?.archiveKey], pick?.asset?.downloadUrl in state.downloadingUrls, target).reviewing(review)
    fun persist() = preferences.saveTour(mode, step.name, target, skipped, review, verdict)
    fun go(next: TourStep, selected: String? = target) {
        review = null
        if (selected != target || next == TourStep.TEST) verdict = DriverVerdict.UNTESTED
        target = selected
        step = next
        persist()
    }
    fun another() {
        (pick?.release?.htmlUrl ?: entry?.releaseUrl)?.let { skipped = skipped + it }
        go(TourStep.FILE, null)
        onDrivers()
    }
    // An existing download goes straight to the highlighted install control. Never
    // run a transfer or launch another app as a side effect of entering the guide.
    if (!paused) LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (step == TourStep.HANDOFF) go(TourStep.TEST)
    }
    if (!paused && (step == TourStep.IMPORT || step == TourStep.HANDOFF) && action == GuideAction.INSTALL && entry != null) {
        key(entry.asset.archiveKey, entry.documentUri, entry.checksum) {
            InstallDialog(entry, onDismiss = { go(TourStep.FILE) }, onTest = { go(TourStep.TEST) },
                onSkip = onFinish, onAnother = ::another, onLaunched = { go(TourStep.HANDOFF) })
        }
    }
    if (!paused && action == GuideAction.RESULT) {
        OutcomeDialog(step, entry != null && verdict != DriverVerdict.UNTESTED,
            onBack = { go(if (step == TourStep.TEST) TourStep.IMPORT else TourStep.TEST) },
            onOutcome = { next, result -> verdict = result; go(next) },
            onAnother = ::another, onSkip = onFinish, onLog = {
                entry?.let { onFinish(); onNotes(it.copy(verdict = verdict)) }
            })
    }
    // SimpleHome handles Back one step at a time. Skip remains explicit in the guide.
    BackHandler(mode == AppMode.ADVANCED && !paused) { onFinish() }
    return LiveGuide(action, pick, entry, creatorsDone = { if (step == TourStep.CREATORS) go(TourStep.FOLDER) },
        download = { choice ->
            if (action == GuideAction.DOWNLOAD && choice.asset.archiveKey == pick?.asset?.archiveKey) {
                go(TourStep.FILE, choice.asset.archiveKey)
                onDownload(choice)
            }
        },
        install = { if (action == GuideAction.INSTALL && entry != null) go(TourStep.IMPORT, entry.asset.archiveKey) },
        another = ::another,
        retry = {
            skipped = emptyList()
            go(TourStep.FILE, null)
            onDrivers()
            onRetry()
        },
        skip = onFinish,
        review = { review = it; persist() },
        previous = if (skipped.isEmpty()) null else ({
            skipped = skipped.dropLast(1)
            go(TourStep.FILE, null)
        }),
    )
}

@Composable
internal fun Modifier.guideTarget(active: Boolean): Modifier {
    if (!active) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(requester) { requester.bringIntoView() }
    val shape = MaterialTheme.shapes.medium
    val prompt = stringResource(R.string.guide_next)
    return this.bringIntoViewRequester(requester)
        .semantics { stateDescription = prompt }
        .border(2.dp, Accent, shape).background(AccentDim, shape).padding(4.dp)
}

@Composable
internal fun GuideBar(guide: LiveGuide, mode: AppMode, currentTab: Destination, device: String, field: Boolean) {
    val advanced = mode == AppMode.ADVANCED
    val creators = if (field) stringResource(R.string.crew) else stringResource(R.string.creators)
    val (number, title, detail) = when (guide.action) {
        GuideAction.CREATORS -> Triple(1, stringResource(R.string.open_named, creators), stringResource(R.string.who_to_follow))
        GuideAction.CHECKING -> Triple(2, stringResource(R.string.checking_setup_title), stringResource(R.string.finding_suitable))
        GuideAction.FOLDER -> Triple(2, stringResource(R.string.choose_folder), if (android.os.Build.VERSION.SDK_INT >= 29) stringResource(R.string.quick_folder) else stringResource(R.string.guide_documents))
        GuideAction.REVIEW_FOLDER -> Triple(2, stringResource(R.string.review_folder), stringResource(R.string.keep_or_change))
        GuideAction.REVIEW_DRIVER -> Triple(3, stringResource(R.string.review_driver), stringResource(R.string.saved_continue))
        GuideAction.NO_MATCH -> Triple(3, stringResource(R.string.stay_system), stringResource(R.string.skip_keep))
        GuideAction.DOWNLOAD -> Triple(3, if (guide.file?.documentUri == null) stringResource(R.string.download_highlighted) else stringResource(R.string.new_copy),
            if (advanced) stringResource(R.string.guide_suggestion, device) else stringResource(R.string.unchanged_android))
        GuideAction.TRANSFER -> Triple(3, stringResource(R.string.saving_driver), stringResource(R.string.wait_file_check))
        GuideAction.INSTALL -> when {
            advanced && currentTab != Destination.LIBRARY -> Triple(4, stringResource(R.string.open_library), stringResource(R.string.find_highlighted))
            advanced -> Triple(5, stringResource(R.string.tap_guide), stringResource(R.string.find_in_emulator))
            else -> Triple(5, stringResource(R.string.tap_steps), stringResource(R.string.choose_in_emulator))
        }
        GuideAction.RESULT -> Triple(6, stringResource(R.string.check_game), stringResource(R.string.check_picture))
    }
    val count = if (advanced) 6 else 4
    val index = if (advanced) number else if (number >= 5) number - 2 else number - 1
    Column(Modifier.fillMaxWidth().background(AccentDim)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { index / count.toFloat() }, strokeWidth = 3.dp,
                    modifier = Modifier.fillMaxSize(), color = Accent, trackColor = Accent.copy(alpha = .16f))
                Text("$index/$count", style = type.labelSmall, color = Accent)
            }
            Column(Modifier.weight(1f).heightIn(max = 102.dp).verticalScroll(rememberScrollState())
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(title, style = type.titleSmall, color = OnSurface)
                Text(detail, style = type.bodySmall, color = Muted)
            }
            TextButton(onClick = guide.skip) { Text(stringResource(R.string.skip)) }
        }
    }
}

@Composable
internal fun OutcomeDialog(
    step: TourStep, canLog: Boolean, onBack: () -> Unit, onOutcome: (TourStep, DriverVerdict) -> Unit,
    onAnother: () -> Unit, onSkip: () -> Unit, onLog: () -> Unit,
) {
    val title = when (step) {
        TourStep.NO_MENU -> stringResource(R.string.no_driver_menu)
        TourStep.RECOVERY -> stringResource(R.string.switch_back)
        TourStep.DONE -> stringResource(R.string.all_set)
        else -> stringResource(R.string.how_ran)
    }
    AlertDialog(onDismissRequest = onBack, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (step) {
                TourStep.NO_MENU -> Text(stringResource(R.string.menu_help))
                TourStep.RECOVERY -> {
                    Text(stringResource(R.string.restore_driver))
                    ToolButton(stringResource(R.string.try_another_driver), Icons.Outlined.Refresh, action = onAnother)
                }
                TourStep.DONE -> Text(stringResource(R.string.find_steps_again))
                else -> {
                    Text(stringResource(R.string.check_again_game))
                    ToolButton(stringResource(R.string.worked), Icons.Outlined.CheckCircle) { onOutcome(TourStep.DONE, DriverVerdict.WORKS) }
                    ToolButton(stringResource(R.string.had_issue), Icons.Outlined.Restore) { onOutcome(TourStep.RECOVERY, DriverVerdict.ISSUES) }
                    ToolButton(stringResource(R.string.no_menu_found), Icons.Outlined.Search) { onOutcome(TourStep.NO_MENU, DriverVerdict.UNTESTED) }
                }
            }
            if (canLog && (step == TourStep.RECOVERY || step == TourStep.DONE)) {
                ToolButton(stringResource(R.string.log_test), Icons.Outlined.EditNote, action = onLog)
            }
        }
    }, confirmButton = {
        if (step == TourStep.TEST) TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_steps)) }
        else Button(onClick = onSkip) { Text(stringResource(R.string.finish)) }
    }, dismissButton = {
        if (step == TourStep.TEST) TextButton(onClick = onSkip) { Text(stringResource(R.string.skip)) }
    })
}
