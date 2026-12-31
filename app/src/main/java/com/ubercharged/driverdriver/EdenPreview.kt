package com.ubercharged.driverdriver

import android.app.Activity
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

@Composable
internal fun EdenButton(compact: Boolean, onClick: () -> Unit) {
    if (compact) {
        ToolButton(stringResource(R.string.eden_title), Icons.Outlined.SportsEsports, action = onClick)
        return
    }
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(AccentDim)
        .focusOutline().clickable(onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.SportsEsports, null, tint = Accent, modifier = Modifier.size(30.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.eden_title), style = type.titleMedium, color = OnSurface)
            Text(stringResource(R.string.eden_teaser), style = type.bodyMedium, color = Muted)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = Accent)
    }
}

private enum class Step(val report: ReportArea) {
    GAMES(ReportArea.GAMES), IDENTIFY(ReportArea.IDENTIFY), PICK(ReportArea.PICK),
    HANDOFF(ReportArea.HANDOFF), SAVED(ReportArea.SAVED),
}

@Composable
internal fun EdenDialog(initial: SavedDriver?, close: () -> Unit) {
    if (!edenProfilesAvailable) return
    val app = LocalContext.current.applicationContext
    val preferences = remember(app) { AppPreferences(app) }
    var started by rememberSaveable { mutableStateOf(preferences.autopilotStarted) }
    var report by rememberSaveable { mutableStateOf<ReportArea?>(null) }
    if (started) {
        EdenSetup(initial, close, reportOpen = report != null) { report = it }
    } else {
        AutopilotWelcome(
            start = { preferences.autopilotStarted = true; started = true },
            later = close, report = { report = ReportArea.INTRO },
        )
    }
    report?.let { area ->
        // Only the live, recognized model is offered. Never pass the Eden identity or a game.
        ReportDialog(area, Hardware.observedGpu()) { report = null }
    }
}

@Composable
internal fun AutopilotWelcome(start: () -> Unit, later: () -> Unit, report: () -> Unit) {
    Dialog(onDismissRequest = later, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), contentAlignment = Alignment.Center) {
            Card(Modifier.widthIn(max = 525.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                val state = rememberLazyListState()
                Box {
                    LazyColumn(Modifier.fillMaxWidth().testTag("autopilot-intro"), state = state,
                        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.SportsEsports, null, tint = Accent)
                                Text(stringResource(R.string.eden_title), color = Accent, style = type.titleMedium,
                                    modifier = Modifier.semantics { heading() })
                            }
                        }
                        item {
                            Text(stringResource(R.string.autopilot_welcome), style = type.titleLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.autopilot_scope), style = type.bodyMedium, color = Muted)
                        }
                        item {
                            Column(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium).padding(14.dp)) {
                                Text(stringResource(R.string.autopilot_feedback), style = type.bodyMedium)
                                ReportButton(report)
                            }
                        }
                        item {
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                itemVerticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = start, modifier = Modifier.focusOutline()) {
                                    Text(stringResource(R.string.autopilot_start))
                                }
                                TextButton(onClick = later, modifier = Modifier.focusOutline()) {
                                    Text(stringResource(R.string.autopilot_later))
                                }
                            }
                        }
                    }
                    Box(Modifier.matchParentSize()) { VisibleScrollIndicator(state, Modifier.align(Alignment.CenterEnd)) }
                }
            }
        }
    }
}

internal data class EdenGuideInspection(
    val label: String? = null,
    val sourceIssue: UiMessage? = null,
    val copyIssue: UiMessage? = null,
)

// The picker grant and the file it points to can both change while the game is open.
// Keep the source check independent so an invalid destination can be picked again.
@Composable
internal fun edenGuideInspection(
    entry: SavedDriver, device: EdenDevice, issue: FileCheck?, retry: Int, hasCopy: Boolean,
    inspect: suspend () -> String, checkCopy: suspend () -> Unit,
): EdenGuideInspection? {
    val generation = guideInspectionKey() ?: return null
    if (issue == FileCheck.DISCONNECTED) return EdenGuideInspection(sourceIssue = msg(R.string.storage_disconnected))
    val source = key(entry, device, issue, retry, generation) {
        produceState<EdenGuideInspection?>(null) {
            value = try {
                EdenGuideInspection(label = withContext(Dispatchers.IO) { inspect() })
            } catch (cancel: CancellationException) { throw cancel }
            catch (e: Exception) { EdenGuideInspection(sourceIssue = e.userMessage(R.string.unreadable_file)) }
        }.value
    }
    if (source?.label == null || !hasCopy) return source
    return key(entry, device, issue, retry, generation) {
        produceState<EdenGuideInspection?>(null) {
            value = try {
                withContext(Dispatchers.IO) { checkCopy() }
                source
            } catch (cancel: CancellationException) { throw cancel }
            catch (e: Exception) { source.copy(copyIssue = e.userMessage(R.string.eden_recheck_copy)) }
        }.value
    }
}

@Composable
private fun EdenSetup(initial: SavedDriver?, close: () -> Unit, reportOpen: Boolean, report: (ReportArea) -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val app = context.applicationContext as DriverDriverApp
    val library by app.library.entries.collectAsStateWithLifecycle()
    val store = remember { EdenHistory(app) }
    var history by remember { mutableStateOf(EdenTests()) }
    val records = history.recent
    var probe by remember { mutableIntStateOf(0) }
    val detected by produceState<EdenDevice?>(null, probe) {
        value = null
        // A large history should not hold up the dialog's first frame. Publish both parts
        // together so a returning picker or a fast tap never sees a partially loaded setup.
        val snapshot = withContext(Dispatchers.IO) { EdenBridge.detect(app) to store.snapshot() }
        history = snapshot.second
        value = snapshot.first
    }
    val device = detected
    var step by rememberSaveable { mutableStateOf(if (initial == null) Step.GAMES else Step.IDENTIFY) }
    var title by rememberSaveable { mutableStateOf("") }
    var program by rememberSaveable { mutableStateOf("") }
    var revision by rememberSaveable { mutableStateOf("") }
    var archive by rememberSaveable { mutableStateOf(initial?.asset?.archiveKey) }
    var system by rememberSaveable { mutableStateOf(false) }
    var verifiedCopy by rememberSaveable { mutableStateOf<String?>(null) }
    var existing by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("") }
    var forget by remember { mutableStateOf<EdenRecord?>(null) }
    var message by remember { mutableStateOf<UiMessage?>(null) }
    var checked by remember { mutableStateOf<EdenSelection?>(null) }
    var chosenKey by rememberSaveable { mutableStateOf<String?>(null) }
    var checks by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var retry by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var pickerKey by rememberSaveable { mutableStateOf<String?>(null) }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val game = remember(title, program, revision) { EdenTitle.create(title, program, revision) }
    val previous = remember(records, game) { game?.let { current -> records.singleOrNull { it.title.id == current.id } } }
    val working = remember(library, history, game, device) {
        if (device != null && game != null) history.workingSetup(game, device, library) else null
    }
    val lastFile = remember(library, previous, game, device) {
        if (device != null && game != null) previous?.lastFile(library, game, device) else null
    }
    val selected = remember(library, archive) { archive?.let { key -> library.singleOrNull { it.asset.archiveKey == key } } }
    // Only the picker needs to evaluate every archive. Drop old choices immediately when
    // the library changes. Opening Autopilot or typing game details does no bulk matching.
    val available = if (step == Step.PICK && device != null) key(library, device) {
        val entries = library
        produceState<List<SavedDriver>?>(null) {
            value = withContext(Dispatchers.Default) { entries.filter { edenCanReview(it, device) } }
        }.value
    } else null
    val query = filter.trim()
    val matches = remember(step, records, query) {
        if (step != Step.GAMES || query.isEmpty()) records
        else records.filter { it.title.name.contains(query, true) || it.title.id.contains(query, true) }
    }
    // Rank once for the current device and game. A search only narrows this list.
    val ranked = remember(available, working, initial, lastFile, previous) {
        available.orEmpty().filter { it != working?.file }.sortedByDescending { entry ->
            when {
                entry.asset.archiveKey == initial?.asset?.archiveKey -> 2
                entry == lastFile && previous?.verdict == DriverVerdict.WORKS -> 1
                else -> 0
            }
        }
    }
    val choices = remember(ranked, query) {
        if (query.isEmpty()) ranked else ranked.filter { it.matchesSearch(query, null) }
    }
    val requested = if (step == Step.HANDOFF && game != null && device != null)
        edenTestStatus(game, device, chosenKey, selected, system, checks, verifiedCopy) else EdenTestStatus.STALE
    val verified = if (!system && device != null && selected != null && requested != EdenTestStatus.STALE) {
        val issue = LocalArchiveChecks.current[selected.asset.archiveKey]?.takeIf { it.problem }
        edenGuideInspection(selected, device, issue, retry, requested != EdenTestStatus.NEEDS_COPY,
            inspect = { EdenBridge.inspect(app, selected, device) },
            checkCopy = { EdenBridge.checkCopy(app, selected, device) })
    } else null
    val test = if (verified?.copyIssue != null) EdenTestStatus.NEEDS_COPY else requested
    fun navigate(next: Step) {
        focus.clearFocus()
        message = null
        checked = null
        filter = ""
        state.requestScrollToItem(0)
        step = next
    }
    fun useGame(value: EdenTitle) {
        title = value.name
        program = value.id
        revision = value.revision
    }
    fun choose(file: SavedDriver?) {
        if (game == null || device == null || busy) return
        chosenKey = edenPickerKey(game, device, file, folder = false)
        system = file == null
        archive = file?.asset?.archiveKey
        verifiedCopy = null
        existing = false
        navigate(Step.HANDOFF)
    }
    fun back() {
        if (busy) return
        when (step) {
            Step.GAMES -> close()
            Step.IDENTIFY, Step.SAVED -> navigate(Step.GAMES)
            Step.PICK -> { manual = true; navigate(Step.IDENTIFY) }
            Step.HANDOFF -> navigate(Step.PICK)
        }
    }
    fun problem(issue: UiMessage) {
        message = issue
        state.requestScrollToItem(0)
    }
    fun runCheck(work: suspend () -> Unit) {
        if (busy) return
        message = null
        busy = true
        scope.launch {
            try { work() }
            catch (cancel: CancellationException) { throw cancel }
            catch (error: Exception) { problem(error.userMessage()) }
            finally { busy = false }
        }
    }
    fun openEden() {
        if (device == null) return
        try { EdenBridge.launch(context, device) }
        catch (e: Exception) { problem(e.userMessage(R.string.eden_unsupported)) }
    }

    // The picker can outlive this process. Consume its transient grant once, after loading the
    // actual device and the current library. Never transfer an approval to a different file.
    fun onPicked(result: androidx.activity.result.ActivityResult, folder: Boolean) {
        val expected = pickerKey
        pickerKey = null
        if (result.resultCode != Activity.RESULT_OK) return
        if (expected == null || step != Step.HANDOFF || game == null) {
            problem(msg(R.string.stale_entry))
            return
        }
        val uri = result.data?.data
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        if (folder && (uri == null || (result.data?.flags ?: 0) and access != access || !EdenBridge.isFolder(uri))) {
            problem(msg(R.string.eden_wrong_folder))
            return
        }
        if (uri == null || !folder && !EdenBridge.isSettings(uri, game)) {
            problem(msg(R.string.eden_wrong_ini, game.id))
            return
        }
        runCheck {
            val current = device ?: snapshotFlow { detected }.filterNotNull().first()
            val file = if (system) null else withContext(Dispatchers.IO) {
                app.library.all().singleOrNull { it.asset.archiveKey == archive }
            }
            val key = edenPickerKey(game, current, file, folder = false)
            if ((!system && file == null) || chosenKey != key || expected != edenPickerKey(game, current, file, folder))
                fail(msg(R.string.stale_entry))
            if (folder) {
                val copy = withContext(Dispatchers.IO) { EdenBridge.prepare(app, requireNotNull(file), current, uri) }
                verifiedCopy = key
                existing = copy.alreadyPresent
            } else {
                val selection = withContext(Dispatchers.IO) { EdenBridge.readSelection(app, current, game, uri) }
                checked = selection
                checks = selection.updateGameChecks(checks, game.id, file?.asset?.name, key)
            }
            state.requestScrollToItem(0)
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onPicked(it, true) }
    val config = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onPicked(it, false) }
    fun rememberResult(result: DriverVerdict) {
        if (device == null || game == null || result == DriverVerdict.UNTESTED ||
            edenTestStatus(game, device, chosenKey, selected, system, checks, verifiedCopy) != EdenTestStatus.READY ||
            (!system && (verified?.label == null || verified.copyIssue != null))) return
        runCheck {
            val row = EdenRecord(game, device, if (system) null else EdenChoice.of(requireNotNull(selected)),
                result, System.currentTimeMillis())
            if (!system) {
                try {
                    withContext(Dispatchers.IO) {
                        EdenBridge.inspect(app, requireNotNull(selected), device)
                        EdenBridge.checkCopy(app, selected, device)
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (error: Exception) {
                    verifiedCopy = null
                    retry++
                    throw error
                }
            }
            history = withContext(Dispatchers.IO) {
                if (EdenBridge.identity(app) != device.eden) fail(msg(R.string.eden_unsupported))
                store.remember(row, previous)
                store.snapshot()
            }
            navigate(Step.SAVED)
        }
    }

    Dialog(onDismissRequest = ::back,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center) {
            // With a landscape keyboard there may only be room for the focused field.
            val scale = LocalDensity.current.fontScale
            val gutter = if (maxWidth >= 560.dp) 24.dp else 16.dp
            @OptIn(ExperimentalLayoutApi::class)
            val typing = WindowInsets.isImeVisible && maxHeight < 235.dp * scale.coerceIn(1f, 1.6f)
            val stage = when (step) {
                Step.IDENTIFY -> 1
                Step.PICK -> 2
                Step.HANDOFF -> 3
                else -> null
            }
            val compactHeader = maxWidth < 315.dp * scale || maxHeight < 235.dp * scale
            Card(Modifier.widthIn(max = 620.dp).fillMaxWidth().padding(vertical = if (typing) 2.dp else 10.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                if (!typing) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (step != Step.GAMES) IconButton(onClick = ::back, enabled = !busy) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back_setup))
                        } else Icon(Icons.Outlined.SportsEsports, null,
                            Modifier.padding(horizontal = 12.dp), tint = Accent)
                        Text(stringResource(R.string.eden_title),
                            style = if (compactHeader) type.titleSmall else type.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading() })
                        IconButton(onClick = { report(step.report) }, modifier = Modifier.focusOutline()) {
                            Icon(Icons.Outlined.BugReport, stringResource(R.string.report_problem), tint = Accent)
                        }
                        IconButton(onClick = close, enabled = !busy) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.close))
                        }
                    }
                    if (busy || device == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (stage != null) LinearProgressIndicator(progress = { stage / 3f },
                        modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Line)
                    else HorizontalDivider(color = Line)
                }
                Box(Modifier.weight(1f, fill = false)) {
                    LazyColumn(Modifier.fillMaxWidth().testTag("eden-setup"), state = state,
                        contentPadding = PaddingValues(horizontal = gutter,
                            vertical = if (typing) 4.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        message?.let { item {
                            Text(it.text(), color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            ReportButton { report(step.report) }
                        } }
                        if (device == null) item { Text(stringResource(R.string.checking_setup)) }
                        else {
                            item {
                                Text(listOfNotNull(
                                    stage?.let { stringResource(R.string.step_three, it) },
                                    device.gpu.let(context::displayGpu),
                                    device.chip.takeUnless { it.isBlank() || it == "unknown" || device.gpu == "Virtual GPU" },
                                    if (device.eden.isNotBlank()) "Eden 0.2.1" else null).joinToString("  ·  "),
                                    style = type.labelLarge, color = Accent)
                            }
                            if (device.eden.isEmpty()) item {
                                Text(stringResource(R.string.eden_unsupported))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically) {
                                    ToolButton(stringResource(R.string.check_again), Icons.Outlined.Refresh, enabled = !busy) {
                                        message = null
                                        probe++
                                    }
                                    if (message == null) ReportButton { report(step.report) }
                                }
                            }
                            if (step == Step.GAMES) {
                                if (device.eden.isNotEmpty()) item {
                                    Text(stringResource(R.string.eden_intro), style = type.bodyMedium, color = Muted)
                                    Spacer(Modifier.height(14.dp))
                                    Button(onClick = {
                                        title = ""; program = ""; revision = ""; archive = null
                                        manual = false; navigate(Step.IDENTIFY)
                                    }, modifier = Modifier.fillMaxWidth().focusOutline()) {
                                        Icon(Icons.Outlined.Add, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.eden_new))
                                    }
                                }
                                if (device.eden.isNotEmpty() && message == null) item {
                                    ReportButton { report(step.report) }
                                }
                                if (records.isNotEmpty()) item {
                                    SectionTitle(stringResource(R.string.recent_games), Icons.Outlined.History)
                                    EdenFilter(records.size, 4, filter, R.string.search_games) { filter = it }
                                }
                                if (records.isNotEmpty() && matches.isEmpty()) item {
                                    Text(stringResource(R.string.no_games), color = Muted, style = type.bodyMedium)
                                }
                                items(matches, key = { it.title.id }) { row ->
                                    Row(Modifier.fillMaxWidth().background(Surface, MaterialTheme.shapes.medium),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                                            .clickable(enabled = device.eden.isNotBlank()) {
                                                useGame(row.title)
                                                manual = true
                                                navigate(Step.IDENTIFY)
                                            }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(row.title.name, style = type.titleMedium)
                                            Text(row.title.id + " · " + row.title.revision, style = type.bodySmall, color = Muted)
                                            Text(row.choice?.name ?: stringResource(R.string.eden_system), style = type.bodyMedium)
                                            Text(stringResource(row.verdict.label) + " · " + formatDate(Instant.ofEpochMilli(row.testedAt).toString()),
                                                style = type.labelMedium, color = if (row.verdict == DriverVerdict.WORKS) Accent else Warning)
                                        }
                                        IconButton(onClick = { forget = row }) {
                                            Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.forget) + " " + row.title.name)
                                        }
                                    }
                                }
                            } else if (device.eden.isNotBlank() && step == Step.IDENTIFY) {
                                item {
                                    Text(stringResource(if (previous != null) R.string.eden_edit else R.string.eden_new), style = type.titleLarge)
                                    Text(stringResource(R.string.eden_identify), style = type.bodyMedium, color = Muted)
                                }
                                item {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(onClick = {
                                            val data = runCatching {
                                                context.getSystemService(ClipboardManager::class.java)?.primaryClip
                                                    ?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text
                                                    ?.takeIf { it.length <= 8192 }?.toString()?.let(EdenTitle::parse)
                                            }.getOrNull()
                                            if (data == null) { manual = true; problem(msg(R.string.eden_bad_details)) }
                                            else { useGame(data); manual = true; message = null }
                                        }) {
                                            Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.eden_paste))
                                        }
                                        ToolButton(stringResource(R.string.open_named, "Eden"),
                                            Icons.AutoMirrored.Outlined.OpenInNew, action = ::openEden)
                                    }
                                }
                                if (manual) {
                                    item(key = "eden-game-fields") {
                                        fun editing() { if (message?.id == R.string.eden_bad_details) message = null }
                                        EdenGameFields(title, program, revision, { editing(); title = it },
                                            { editing(); program = it }, { editing(); revision = it })
                                    }
                                    if (previous != null) item { Text(stringResource(R.string.eden_confirm_version), color = Muted) }
                                    item { Button(onClick = {
                                        if (game != null) { useGame(game); navigate(Step.PICK) }
                                    }, enabled = game != null, modifier = Modifier.fillMaxWidth().focusOutline()) {
                                        Text(stringResource(R.string.continue_action))
                                    } }
                                } else item {
                                    TextButton(onClick = { manual = true }) { Text(stringResource(R.string.eden_manual)) }
                                }
                            } else if (device.eden.isNotBlank() && game != null) {
                                item {
                                    Text(game.name, style = type.titleLarge)
                                    Text(game.id + "  ·  " + game.revision, style = type.bodyMedium, color = Muted)
                                }
                                when (step) {
                                    Step.PICK -> {
                                        item {
                                            TextButton(onClick = { manual = true; navigate(Step.IDENTIFY) }) {
                                                Text(stringResource(R.string.eden_edit))
                                            }
                                            if (previous != null && (previous.verdict == DriverVerdict.ISSUES || working == null)) {
                                                val current = previous.title.revision == game.revision && previous.device == device
                                                val label = when {
                                                    !current -> R.string.eden_retest
                                                    previous.verdict == DriverVerdict.ISSUES -> R.string.logged_issue
                                                    lastFile != null && !edenEligible(lastFile, device) -> R.string.eden_manual_check
                                                    else -> R.string.eden_retest
                                                }
                                                Text(stringResource(label), color = Warning, style = type.bodyMedium)
                                                if (current) Text(previous.choice?.name ?: stringResource(R.string.eden_system),
                                                    style = type.titleSmall)
                                            }
                                        }
                                        if (working != null) item { EdenRecovery(working, ::choose) }
                                        item {
                                            if (working == null || working.file != null) {
                                                ToolButton(stringResource(R.string.eden_system), Icons.Outlined.PhoneAndroid) { choose(null) }
                                            }
                                            Text(stringResource(R.string.eden_local), color = Muted, style = type.bodyMedium)
                                            if (available == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                                            else if (available.isEmpty()) Text(stringResource(if (library.isEmpty()) R.string.empty_library else R.string.no_drivers), style = type.bodyMedium)
                                            else EdenFilter(ranked.size, 3, filter, R.string.search_drivers) { filter = it }
                                        }
                                        if (choices.isEmpty() && query.isNotEmpty() && !available.isNullOrEmpty()) item {
                                            Text(stringResource(R.string.no_drivers), color = Muted, style = type.bodyMedium)
                                        }
                                        items(choices, key = { it.asset.archiveKey }) { entry ->
                                            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Surface)
                                                .clickable { choose(entry) }.padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(entry.asset.name, style = type.titleSmall)
                                                    Text(entry.creator + " · " + formatBytes(entry.asset.sizeBytes),
                                                        color = Muted, style = type.bodySmall)
                                                }
                                                Icon(Icons.Outlined.ChevronRight, null, tint = Accent)
                                            }
                                        }
                                    }
                                    Step.HANDOFF -> {
                                        val result = verified
                                        val file = selected?.asset
                                        if (test == EdenTestStatus.STALE || !system && result?.label == null) item {
                                            val stale = test == EdenTestStatus.STALE
                                            val failure = if (stale) msg(R.string.stale_entry) else result?.sourceIssue
                                            if (failure == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                                            else EdenInspectionFailure(failure, stale, busy, retry = {
                                                message = null
                                                retry++
                                            }, pick = ::back, report = { report(step.report) })
                                        } else {
                                            item {
                                                EdenPanel(if (system) stringResource(R.string.eden_system) else requireNotNull(result?.label),
                                                    if (system) stringResource(R.string.runs_well) else requireNotNull(file).name) {
                                                    if (!system && file != null) {
                                                        Text("SHA-256  " + file.sha256.orEmpty().take(16) + "…", style = type.labelMedium)
                                                        if (!edenEligible(requireNotNull(selected), device))
                                                            Text(stringResource(R.string.eden_manual_check), style = type.bodySmall)
                                                        if (test != EdenTestStatus.NEEDS_COPY) Text(stringResource(if (existing) R.string.eden_existing else R.string.eden_ready),
                                                            style = type.titleSmall, color = Accent)
                                                    }
                                                }
                                            }
                                            if (test == EdenTestStatus.NEEDS_COPY) item {
                                                result?.copyIssue?.let {
                                                    Text(it.text(), color = Warning,
                                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                                }
                                                Text(stringResource(R.string.eden_directions), style = type.bodyMedium)
                                                FilledTonalButton(onClick = {
                                                    // A cancelled picker must not restore an old approval.
                                                    verifiedCopy = null
                                                    pickerKey = edenPickerKey(game, device, selected, true)
                                                    try { folder.launch(EdenBridge.chooseFolder()) }
                                                    catch (_: Exception) { pickerKey = null; problem(msg(R.string.picker_error)) }
                                                }, enabled = !busy) { Text(stringResource(R.string.eden_prepare)) }
                                                TextButton(onClick = ::back, enabled = !busy) { Text(stringResource(R.string.try_another_driver)) }
                                            }
                                            if (test != EdenTestStatus.NEEDS_COPY) item {
                                                Text(stringResource(R.string.eden_steps), style = type.bodyMedium)
                                                FlowRow {
                                                    ToolButton(stringResource(R.string.open_named, "Eden"),
                                                        Icons.AutoMirrored.Outlined.OpenInNew, enabled = !busy, action = ::openEden)
                                                    ToolButton(stringResource(R.string.eden_verify), Icons.AutoMirrored.Outlined.FactCheck, enabled = !busy) {
                                                        checked = null
                                                        pickerKey = edenPickerKey(game, device, selected, false)
                                                        try { config.launch(EdenBridge.chooseSettings()) }
                                                        catch (_: Exception) { pickerKey = null; problem(msg(R.string.file_picker_needed)) }
                                                    }
                                                }
                                                Text(stringResource(if (test == EdenTestStatus.MISMATCH) R.string.eden_recheck_note
                                                    else R.string.eden_check_note, game.id), style = type.bodySmall, color = Muted)
                                            }
                                            if (test != EdenTestStatus.NEEDS_COPY) item {
                                                EdenResultActions(test, busy, if (system) null else requireNotNull(file).name,
                                                    save = ::rememberResult, close = close, report = { report(ReportArea.LAUNCH) },
                                                    reportOpen = reportOpen)
                                            }
                                        }
                                    }
                                    Step.SAVED -> item {
                                        Text(stringResource(R.string.saved) + " · " + stringResource(previous?.verdict?.label ?: R.string.untested), style = type.titleLarge, color = Accent)
                                        Text(previous?.choice?.name ?: stringResource(R.string.eden_system))
                                        Text(if (previous?.verdict == DriverVerdict.ISSUES) stringResource(R.string.restore_driver)
                                            else stringResource(R.string.eden_next), color = Muted)
                                        if (previous?.verdict == DriverVerdict.ISSUES) {
                                            Text(stringResource(R.string.autopilot_local), style = type.bodyMedium, color = Muted)
                                            if (working != null) {
                                                Spacer(Modifier.height(12.dp))
                                                EdenRecovery(working, ::choose)
                                            }
                                            ReportButton { report(step.report) }
                                        }
                                        Button(onClick = { navigate(Step.GAMES) }) { Text(stringResource(R.string.back_games)) }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                    Box(Modifier.matchParentSize()) { VisibleScrollIndicator(state, Modifier.align(Alignment.CenterEnd)) }
                }
            }
        }
    }

    checked?.let { result ->
        val body = when (result.kind) {
            EdenSelection.Kind.INHERITED -> stringResource(R.string.eden_inherited)
            EdenSelection.Kind.SYSTEM -> stringResource(R.string.eden_system)
            EdenSelection.Kind.FILE -> result.filename.orEmpty()
            EdenSelection.Kind.UNKNOWN -> stringResource(R.string.eden_unknown)
        }
        AlertDialog(onDismissRequest = { checked = null }, title = { Text(stringResource(R.string.eden_selected)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(body)
                    when {
                        verified?.copyIssue != null -> Text(verified.copyIssue.text(), color = Warning)
                        verified?.sourceIssue != null -> Text(verified.sourceIssue.text(), color = Warning)
                        test == EdenTestStatus.MISMATCH -> Text(stringResource(R.string.eden_different), color = Warning)
                        test == EdenTestStatus.READY && (system || verified?.label != null) ->
                            Text(stringResource(R.string.eden_match), color = Accent)
                    }
                }
            }, confirmButton = {
                TextButton(onClick = { checked = null }) { Text(stringResource(R.string.close)) }
            })
    }
    forget?.let { row ->
        AlertDialog(onDismissRequest = { forget = null }, title = { Text(row.title.name) },
            text = { Text(stringResource(R.string.eden_forget)) }, confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    forget = null
                    runCheck {
                        history = withContext(Dispatchers.IO) {
                            store.forget(row)
                            store.snapshot()
                        }
                    }
                }) {
                    Text(stringResource(R.string.forget))
                }
            }, dismissButton = { TextButton(onClick = { forget = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
internal fun EdenRecovery(working: EdenWorkingSetup, review: (SavedDriver?) -> Unit) {
    EdenPanel(stringResource(R.string.working_driver), working.file?.asset?.name ?: stringResource(R.string.eden_system)) {
        Button(onClick = { review(working.file) }, modifier = Modifier.focusOutline()) { Text(stringResource(R.string.review)) }
    }
}

@Composable
private fun EdenPanel(label: String, body: String, actions: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.large).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, style = type.titleMedium)
        Text(body, style = type.bodyMedium)
        actions()
    }
}

@Composable
internal fun EdenFilter(count: Int, threshold: Int, query: String, hint: Int, update: (String) -> Unit) {
    // Removing a game or losing a ZIP while filtering must never strand the user with no results.
    if (count > threshold || query.isNotEmpty()) {
        SearchField(query, { update(it.take(100)) }, stringResource(hint), Modifier.fillMaxWidth())
    }
}

// Make overflow visible even if the cut falls in the middle of a long run of spaces.
// Keeping one non-space character beyond the limit prevents trim() accepting the prefix.
private fun String.boundedGameInput(limit: Int): String {
    if (length <= limit) return this
    val value = trim()
    if (value.length <= limit + 1) return value
    val prefix = value.take(limit)
    return if (prefix.last().isHighSurrogate()) value.take(limit + 1) else prefix + "…"
}

@Composable
internal fun EdenGameFields(
    title: String, program: String, revision: String,
    changeTitle: (String) -> Unit, changeProgram: (String) -> Unit, changeRevision: (String) -> Unit,
) {
    // Keep all three inputs composed so the keyboard's Next action also works in landscape.
    // Preserve one character beyond each limit, so pasted text is never silently accepted as
    // a different game or version. The validated, trimmed values are the only ones saved.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EdenField(title, R.string.game_title, EdenTitle.validName(title), R.string.eden_bad_name) {
            changeTitle(it.boundedGameInput(160))
        }
        EdenField(program, R.string.eden_id, EdenTitle.validId(program), R.string.eden_bad_id) {
            changeProgram(it.trim().boundedGameInput(16))
        }
        EdenField(revision, R.string.eden_version, EdenTitle.validRevision(revision), R.string.eden_bad_revision,
            last = true) { changeRevision(it.boundedGameInput(48)) }
    }
}

@Composable
private fun EdenField(
    value: String, label: Int, valid: Boolean, hint: Int, last: Boolean = false, update: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    val editingId = editing && label == R.string.eden_id
    val invalid = value.isNotEmpty() && !valid && (!editing || value.length >= when (label) {
        R.string.eden_id -> 16
        R.string.eden_version -> 48
        else -> 160
    })
    val errorText = if (invalid) stringResource(hint) else null
    OutlinedTextField(value, update, singleLine = true, label = { Text(stringResource(label)) },
        keyboardOptions = KeyboardOptions(
            capitalization = if (label == R.string.eden_id) KeyboardCapitalization.Characters else KeyboardCapitalization.None,
            autoCorrectEnabled = false, imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() },
            onNext = { focus.moveFocus(FocusDirection.Next) }),
        isError = invalid,
        supportingText = if (invalid || editingId) ({
            if (errorText != null) Text(errorText)
            else Text("${value.length} / 16", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End)
        }) else null,
        modifier = Modifier.fillMaxWidth().formNavigation(singleLine = true).onFocusChanged { editing = it.isFocused }.semantics {
            if (errorText != null) error(errorText)
        })
}
