package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job

class GameSession : androidx.lifecycle.ViewModel() {
    val query = mutableStateOf("")
    val games = mutableStateOf<List<CommunityGame>>(emptyList())
    val selected = mutableStateOf<CommunityGame?>(null)
    val reports = mutableStateOf<List<CommunityReport>>(emptyList())
    val details = mutableStateOf<Map<String, CommunityReport>>(emptyMap())
    val page = mutableIntStateOf(1)
    val total = mutableIntStateOf(0)
    val more = mutableStateOf(false)
    val searched = mutableStateOf(false)
    val sameGpu = mutableStateOf(false)
    val edenOnly = mutableStateOf(false)
    val sameChip = mutableStateOf(false)
    internal val versions = mutableStateOf(ReportVersions())
    internal var pending by mutableStateOf<Job?>(null)
    internal fun cancelRequest() {
        pending?.cancel()
        pending = null
    }
    var backup: String? = null
    internal var pendingImport by mutableStateOf<DriverLibrary.ImportPreview?>(null)
    val draft = mutableStateOf<SavedDriver?>(null)
    val guide = mutableStateOf<SavedDriver?>(null)
    val gamesList = androidx.compose.foundation.lazy.LazyListState()
    val reportsList = androidx.compose.foundation.lazy.LazyListState()
    val isShared: Boolean get() = selected.value?.id == ""

    fun showShared(report: CommunityReport) {
        cancelRequest()
        edenOnly.value = false
        sameChip.value = false
        versions.value = ReportVersions()
        selected.value = CommunityGame("", report.gameTitle, "", 1)
        sameGpu.value = false
        reports.value = listOf(report)
        details.value = mapOf(report.id to report)
        more.value = false
        page.intValue = 1
        total.intValue = 1
        reportsList.requestScrollToItem(0)
    }

    fun closeShared() {
        if (!isShared) return
        selected.value = null
        reports.value = emptyList()
        details.value = emptyMap()
        total.intValue = 0
    }
}

// Only expanded report details can lead to a file. An old result must disappear as soon
// as the catalog, source health, GPU or filters change, even while the new pass is running.
@Composable
internal fun rememberGameFiles(
    session: GameSession, state: DriverUiState, profile: DeviceProfile, readOnly: Boolean,
): List<DriverRelease>? {
    if (readOnly || session.selected.value == null || session.details.value.isEmpty()) return emptyList()
    if (state.loadingState == LoadingState.LOADING) return null
    if (state.loadingState != LoadingState.READY || state.releases.isEmpty()) return emptyList()
    val snapshot = remember(state.releases, state.sources, profile, state.stableOnly,
        state.recommendedOnly, state.sourceErrors) { Any() }
    return key(snapshot) {
        produceState<List<DriverRelease>?>(null) {
            value = withContext(Dispatchers.Default) {
                val active = state.sources.filter { it.enabled && it.repo !in state.sourceErrors }
                    .mapTo(hashSetOf()) { it.repo }
                DeviceAdvisor.eligible(state.releases.filter { it.sourceRepo in active }, profile,
                    state.stableOnly, state.recommendedOnly, latest = false)
            }
        }.value
    }
}

@Composable
fun GameReportsScreen(
    session: GameSession, library: List<SavedDriver>, onRestore: (SavedDriver) -> Unit,
    gpu: String, releases: List<DriverRelease>?,
    onSave: (String, String, DriverRelease, DriverAsset) -> Unit,
    onDownload: (DriverRelease, DriverAsset) -> Unit, readOnly: Boolean = false,
    client: EmuReadyClient = remember { EmuReadyClient() },
) {
    val context = LocalContext.current
    var showEden by rememberSaveable { mutableStateOf(false) }
    val offline = stringResource(R.string.emuready_offline)
    val scope = rememberCoroutineScope()
    var query by session.query
    var games by session.games
    var selected by session.selected
    var reports by session.reports
    var details by session.details
    var page by session.page
    var total by session.total
    var more by session.more
    val busy = session.pending != null
    var searched by session.searched
    var error by remember(session.isShared) { mutableStateOf<String?>(null) }
    var requestAt by remember(session.isShared) { mutableStateOf<String?>(null) }

    // A report can be hundreds of rows below the header. Give feedback where the
    // user tapped, and leave the original button in place for an immediate retry.
    @Composable
    fun RequestFeedback(key: String) {
        if (requestAt != key) return
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = type.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
    var sameGpu by session.sameGpu
    var edenOnly by session.edenOnly
    var sameChip by session.sameChip
    var selections by session.versions
    val canFilterVersions = edenOnly && !readOnly && !session.isShared
    val versions = if (canFilterVersions) selections else ReportVersions()
    val bookmarks = remember(context) { ReportBookmarks(context) }
    var saved by remember(bookmarks) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var writing by remember(bookmarks) { mutableStateOf(true) }
    val undo = remember { SnackbarHostState() }
    val removedMessage = stringResource(R.string.report_removed)
    val failedMessage = stringResource(R.string.report_bookmark_failed)
    val undoLabel = stringResource(R.string.undo)
    val retryLabel = stringResource(R.string.retry)
    LaunchedEffect(bookmarks) {
        while (true) {
            try {
                saved = bookmarks.read()
                break
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (undo.showSnackbar(failedMessage, retryLabel, duration = SnackbarDuration.Indefinite) !=
                    SnackbarResult.ActionPerformed) break
            }
        }
        writing = false
    }
    fun changeReport(id: String, expected: String?, label: String?) {
        if (writing || saved[id] != expected) return
        writing = true
        undo.currentSnackbarData?.dismiss()
        scope.launch {
            val outcome = try { bookmarks.change(id, expected, label) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
            finally { writing = false }
            if (outcome == null) {
                val retry = undo.showSnackbar(failedMessage, retryLabel, duration = SnackbarDuration.Long)
                if (retry == SnackbarResult.ActionPerformed) changeReport(id, expected, label)
                return@launch
            }
            saved = outcome.labels
            if (outcome.changed && label == null && expected != null &&
                undo.showSnackbar(removedMessage, undoLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                changeReport(id, null, expected)
        }
    }
    fun toGames() {
        session.cancelRequest()
        edenOnly = false
        sameChip = false
        selections = ReportVersions()
        if (session.isShared) session.closeShared() else selected = null
        error = null
    }
    androidx.activity.compose.BackHandler(selected != null && !readOnly, onBack = ::toGames)
    fun request(key: String, work: suspend () -> Unit) {
        if (session.pending != null) return
        requestAt = key
        error = null
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try { work() } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: AppFailure) { error = context.render(failure.problem.message) }
            catch (_: Exception) { error = offline }
            finally {
                if (session.pending === coroutineContext[Job]) session.pending = null
            }
        }
        session.pending = task
        task.start()
    }
    DisposableEffect(session) { onDispose { session.cancelRequest() } }
    fun open(url: String) = context.openWebLink(url)
    val identified = remember(gpu) { reportGpuKey(gpu) != null }
    LaunchedEffect(identified) { if (!identified) sameGpu = false }
    val chip = remember(gpu, edenOnly) {
        // A board hint may be useful in the catalog but cannot confirm an exact report match.
        if (edenOnly && android.os.Build.VERSION.SDK_INT >= 31)
            Hardware.observedGpu()?.takeIf { it == gpu }?.let { EdenReports.chip(android.os.Build.SOC_MODEL, it) }
        else null
    }
    LaunchedEffect(chip) { if (chip == null) sameChip = false }
    val setups = remember(library, selected, gpu, readOnly, edenOnly, sameChip, versions.filtered) {
        // Library notes carry no structured game or emulator version.
        if (readOnly || !identified || sameChip || versions.filtered) emptyList() else
            workingSetups(library, selected?.title.orEmpty(), gpu).filter { !edenOnly || it.result.emulator.equals("Eden", true) }
    }
    // Build one merged list per page. Toggling a filter does not fetch, sort or parse reports again.
    val groups = remember(reports, details, gpu) { groupReports(reports, details, gpu) }
    val loaded = groups.all
    val gpuReports = groups.sameGpu
    val chipReports = remember(gpuReports, chip) {
        if (chip == null) emptyList() else gpuReports.filter { it.socId == chip.id }
    }
    val ordered = remember(loaded, chipReports) {
        if (chipReports.isEmpty()) loaded else {
            val first = chipReports.mapTo(hashSetOf()) { it.id }
            chipReports + loaded.filterNot { it.id in first }
        }
    }
    val hardwareMatches = when {
        readOnly -> loaded
        sameChip && chip != null -> chipReports
        sameGpu && identified -> gpuReports
        else -> ordered
    }
    val versionOptions = remember(hardwareMatches, versions, canFilterVersions) {
        if (canFilterVersions) versions.options(hardwareMatches) else null
    }
    val matchingReports = remember(hardwareMatches, versions) { versions.applyTo(hardwareMatches) }
    val gpuCount = remember(gpuReports, versions) { versions.applyTo(gpuReports).size }
    val chipCount = remember(chipReports, versions) { versions.applyTo(chipReports).size }
    val releaseIndex = remember(releases) { releases?.let(::ReportAssets) }
    val testedGames = remember(library) { recentlyTestedGames(library) }
    val focus = LocalFocusManager.current
    fun editSearch(value: String) {
        session.cancelRequest()
        query = value.take(100)
        games = emptyList()
        searched = false
        error = null
    }
    fun findGames() {
        val term = query.trim()
        if (term.length < 2 || busy) return
        focus.clearFocus()
        request("search") {
            val result = withContext(Dispatchers.IO) { client.search(term) }
            if (query.trim() == term) {
                session.gamesList.requestScrollToItem(0)
                games = result
                reports = emptyList()
                searched = true
            }
        }
    }
    fun showReports(target: CommunityGame, onlyEden: Boolean) = request("game:${target.id}") {
        val result = withContext(Dispatchers.IO) { client.reports(target.id, edenOnly = onlyEden) }
        session.reportsList.requestScrollToItem(0)
        selected = target
        edenOnly = onlyEden
        sameChip = false
        selections = ReportVersions()
        reports = result.rows
        total = result.total
        more = result.more
        page = 1
        details = emptyMap()
    }
    val game = selected
    val list = if (game == null) session.gamesList else session.reportsList
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().testTag("game-reports"), state = list, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (game == null) {
                if (edenProfilesAvailable && !readOnly) item {
                    EdenButton(compact = searched) { showEden = true }
                }
                item {
                    Column(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val wide = maxWidth >= 470.dp * LocalDensity.current.fontScale
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (!wide && !searched && testedGames.isEmpty()) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Handheld() }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(stringResource(R.string.game_compatibility), style = type.headlineMedium, color = OnSurface)
                                        Text(stringResource(R.string.games_intro),
                                            style = type.bodyMedium, color = Muted)
                                    }
                                    if (wide) Handheld()
                                }
                                val submit = @Composable { modifier: Modifier ->
                                    Button(onClick = ::findGames, modifier = modifier.heightIn(min = 48.dp),
                                        enabled = !busy && query.trim().length >= 2) { Text(stringResource(R.string.find_games)) }
                                }
                                if (wide) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SearchField(query, ::editSearch, stringResource(R.string.search_games), Modifier.weight(1f), ::findGames)
                                        submit(Modifier)
                                    }
                                } else {
                                    SearchField(query, ::editSearch, stringResource(R.string.search_games), Modifier.fillMaxWidth(), ::findGames)
                                    submit(Modifier.fillMaxWidth())
                                }
                                Text(stringResource(R.string.search_privacy), style = type.bodySmall, color = Muted)
                            }
                        }
                        RequestFeedback("search")
                    }
                }
                if (!searched && testedGames.isNotEmpty()) item {
                    SectionTitle(stringResource(R.string.recent_games), Icons.Outlined.History)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        testedGames.forEach { title ->
                            AssistChip(onClick = { editSearch(title) }, label = { Text(title) })
                        }
                    }
                }
                val filtered = saved.toList().filter { it.second.contains(query.trim(), true) }
                    .sortedBy { it.second.lowercase() }
                if (!readOnly && filtered.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.saved_reports), Icons.Outlined.Bookmarks) }
                    items(filtered, key = { "bookmark:" + it.first }) { (id, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                ToolButton(label, Icons.AutoMirrored.Outlined.OpenInNew) {
                                    open("https://www.emuready.com/listings/$id")
                                }
                            }
                            IconButton(enabled = !writing, onClick = { changeReport(id, label, null) }) {
                                Icon(Icons.Outlined.BookmarkRemove, stringResource(R.string.remove_report) + " · " + label)
                            }
                        }
                    }
                }
                item {
                    if (!searched) ToolButton(stringResource(R.string.about_emuready), Icons.AutoMirrored.Outlined.OpenInNew) {
                        open("https://www.emuready.com")
                    }
                }
                if (searched && games.isEmpty() && !busy) item { Text(stringResource(R.string.no_games)) }
                items(games, key = { it.id }) { game ->
                    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(game.title, style = type.titleLarge)
                            Text(stringResource(R.string.reports_count, game.system, game.reports).removePrefix(" · "), color = Muted, style = type.bodyMedium)
                            RequestFeedback("game:${game.id}")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(enabled = !busy, onClick = { showReports(game, false) }) {
                                    Text(stringResource(R.string.view_reports))
                                }
                                if (!readOnly && game.platform == EdenReports.PLATFORM)
                                    OutlinedButton(enabled = !busy, onClick = { showReports(game, true) }) {
                                        Text(stringResource(R.string.eden_only))
                                    }
                            }
                        }
                    }
                }
            } else {
                item {
                    if (!readOnly) TextButton(onClick = ::toGames) { Text(stringResource(R.string.back_games)) }
                    Text(game.title.ifBlank { stringResource(R.string.shared_report) }, style = type.headlineSmall)
                    if (readOnly) {
                        Text(stringResource(R.string.report_read_only),
                            color = Muted, style = type.bodyMedium)
                    } else {
                        if (edenOnly) {
                            FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.eden_only), Modifier.align(Alignment.CenterVertically), style = type.titleMedium, color = Accent)
                                if (edenProfilesAvailable) EdenButton(compact = true) { showEden = true }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (chip != null) Row(Modifier.focusOutline().toggleable(sameChip, role = Role.Checkbox) {
                                sameChip = it
                                if (it) sameGpu = false
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(sameChip, null, modifier = Modifier.padding(12.dp))
                                Text(stringResource(R.string.same_chip, chip.key) + " · " + chipCount, style = type.labelLarge)
                            }
                            if (identified && !session.isShared) Row(Modifier.focusOutline().toggleable(sameGpu, role = Role.Checkbox) {
                                sameGpu = it
                                if (it) sameChip = false
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(sameGpu, null, modifier = Modifier.padding(12.dp))
                                Text(stringResource(R.string.same_gpu, gpu) + " · " + gpuCount, style = type.labelLarge)
                            }
                        }
                        if (versionOptions != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ReportVersionPicker(stringResource(R.string.eden_build), versions.eden, versionOptions.eden) {
                                selections = versions.copy(eden = it)
                            }
                            ReportVersionPicker(stringResource(R.string.eden_version), versions.game, versionOptions.games) {
                                selections = versions.copy(game = it)
                            }
                        }
                        Text(stringResource(R.string.reports_loaded, reports.size, total, matchingReports.size) + " " +
                            if (identified && !session.isShared && chip == null && !sameGpu) stringResource(R.string.same_gpu_first)
                            else stringResource(R.string.compare_gpu),
                            style = type.bodySmall, color = Muted)
                    }
                }
                items(setups, key={ "local:"+it.entry.asset.archiveKey+":"+it.result.emulator }) { setup ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(listOf(stringResource(R.string.working_driver), setup.result.emulator)
                                .filter(String::isNotBlank).joinToString(" · "), fontWeight = FontWeight.Bold)
                            Text(setup.entry.asset.name)
                            Text(context.displayGpu(setup.result.gpu) + " • " + formatDate(setup.result.date), fontSize = 12.sp)
                            TextButton(onClick={onRestore(setup.entry)}) {
                                Text(if(setup.entry.documentUri!=null) stringResource(R.string.share_working) else stringResource(R.string.download_working))
                            }
                        }
                    }
                }
                if (more) item {
                    Column(Modifier.fillMaxWidth().testTag("report-more")) {
                        RequestFeedback("report-more")
                        OutlinedButton(enabled = !busy, onClick = {
                            request("report-more") {
                                val next = page + 1
                                val result = withContext(Dispatchers.IO) { client.reports(game.id, next, edenOnly) }
                                reports = (reports + result.rows).distinctBy { it.id }
                                page = next
                                more = result.more
                                total = result.total
                            }
                        }) { Text(stringResource(R.string.more_reports)) }
                    }
                }
                if (matchingReports.isEmpty()) item {
                    Text(when {
                        loaded.isEmpty() -> stringResource(R.string.no_reports)
                        versions.filtered -> stringResource(R.string.no_versions)
                        sameChip && chip != null -> stringResource(R.string.no_chip)
                        else -> stringResource(R.string.no_report_gpu)
                    })
                    if (loaded.isNotEmpty() && (sameChip || sameGpu || versions.filtered)) {
                        TextButton(onClick = {
                            sameChip = false
                            sameGpu = false
                            selections = ReportVersions()
                        }) { Text(stringResource(R.string.all_reports)) }
                    }
                }
                items(matchingReports, key = { it.id }) { report ->
                    val location = "report:${report.id}"
                    Card(Modifier.fillMaxWidth().testTag(location), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.device.ifBlank { stringResource(R.string.unspecified_device) }, style = type.titleLarge)
                            if (edenOnly && report.socName.isNotBlank())
                                Text(report.socName, style = type.bodyMedium, color = OnSurface)
                            val emulatorName = if (edenOnly)
                                listOf(report.emulator, report.emulatorVersion).filter(String::isNotBlank).joinToString(" ")
                            else report.emulator
                            Text(listOf(report.gpu.ifBlank { stringResource(R.string.unspecified_gpu) }, emulatorName,
                                if (edenOnly && report.gameVersion.isNotBlank())
                                    stringResource(R.string.eden_version) + " " + report.gameVersion else "")
                                .filter(String::isNotBlank).joinToString(" • "), style = type.bodyMedium, color = Muted)
                            Text(listOf(report.performance.ifBlank { stringResource(R.string.no_rating) }, formatDate(report.date))
                                .filter(String::isNotBlank).joinToString(" • "), color = Accent, style = type.labelLarge)
                            Text(stringResource(R.string.report_author, report.author.ifBlank { stringResource(R.string.report_contributor) }), fontSize = 12.sp)
                            val driverSummary = report.driver.substringBefore("|||").trim().take(220)
                            if (driverSummary.isNotBlank()) Text(
                                if (report.systemDriver) stringResource(R.string.eden_system) else driverSummary,
                                style = type.titleSmall, color = OnSurface)
                            val detailed = report.id in details
                            val review = remember(report.driver, report.gpu, gpu, detailed, readOnly, releaseIndex) {
                                report.reviewDriver(gpu, releaseIndex.takeIf { detailed && !readOnly })
                            }
                            review.warning?.let { Text(stringResource(it), color = Warning, style = type.bodyMedium) }
                            if (report.notes.isNotBlank()) Text(report.notes.take(3000))
                            val bookmarked = saved.containsKey(report.id)
                            if (!readOnly) TextButton(enabled = !writing, onClick = {
                                if (bookmarked) changeReport(report.id, saved[report.id], null)
                                else changeReport(report.id, null, listOf(game.title, report.device, report.emulator, report.gpu)
                                    .filter(String::isNotBlank).joinToString(" • "))
                            }) { Text(stringResource(if (bookmarked) R.string.remove_report else R.string.save_report)) }
                            var expanded by rememberSaveable(report.id) { mutableStateOf(session.isShared) }
                            RequestFeedback(location)
                            if (!detailed) TextButton(enabled = !busy, onClick = { request(location) {
                                val detail = withContext(Dispatchers.IO) {
                                    client.detail(report.id, game.id.takeIf { it.isNotBlank() }, edenOnly)
                                }
                                details = details + (report.id to detail)
                                expanded = true
                            } }) { Text(stringResource(R.string.report_details)) }
                            else {
                                if (!readOnly && !report.systemDriver && review.warning == null) {
                                    if (releaseIndex == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                                    else if (review.match == null) Text(stringResource(R.string.no_report_file), fontSize = 12.sp)
                                    else review.match.let { (release, asset) ->
                                        Text(stringResource(R.string.report_file, release.sourceName, if (release.prerelease) " (${stringResource(R.string.prerelease)})" else ""), fontSize = 12.sp)
                                        TextButton(onClick={ onSave(game.title, report.emulator, release, asset) }) { Text(stringResource(R.string.save_for_game)) }
                                        OutlinedButton(onClick = { onDownload(release, asset) }) { Text(stringResource(R.string.download_named, asset.name)) }
                                    }
                                }
                                if (report.fields.isNotEmpty()) {
                                    TextButton(onClick = { expanded = !expanded }) {
                                        Text(stringResource(if (expanded) R.string.hide_details else R.string.settings))
                                    }
                                    if (expanded) report.fields.forEach { (label, value) ->
                                        Text("$label: ${value.substringBefore("|||").take(1000)}", fontSize = 12.sp)
                                    }
                                }
                            }
                            ToolButton(stringResource(R.string.original_report), Icons.AutoMirrored.Outlined.OpenInNew) { open(report.url) }
                        }
                    }
                }
            }
        }
        VisibleScrollIndicator(list, Modifier.align(Alignment.CenterEnd))
        SnackbarHost(undo, Modifier.align(Alignment.BottomCenter))
    }
    if (edenProfilesAvailable && !readOnly && showEden && (game == null || edenOnly))
        EdenDialog(null, close = { showEden = false })
}

@Composable
private fun Handheld() {
    val color = Accent
    val body = AccentDim
    Canvas(Modifier.padding(horizontal = 12.dp).size(138.dp, 68.dp)) {
        val unit = size.width / 138f
        fun point(x: Int, y: Int) = Offset(x * unit, y * unit)
        fun rect(w: Int, h: Int) = Size(w * unit, h * unit)
        rotate(-6f) {
            drawRoundRect(body, point(2, 7), rect(134, 54), CornerRadius(14 * unit))
            drawRoundRect(color, point(2, 7), rect(134, 54), CornerRadius(14 * unit), Stroke(2 * unit))
            drawRoundRect(color, point(32, 12), rect(74, 44), CornerRadius(5 * unit), Stroke(2 * unit))
            drawCircle(color, 6 * unit, point(17, 23), style = Stroke(2 * unit))
            drawCircle(color, 6 * unit, point(121, 45), style = Stroke(2 * unit))
            drawLine(color, point(17, 37), point(17, 49), 4 * unit)
            drawLine(color, point(11, 43), point(23, 43), 4 * unit)
            listOf(point(115, 24), point(127, 24), point(121, 18), point(121, 30)).forEach {
                drawCircle(color, 2.5f * unit, it)
            }
            for (i in 0..2) {
                drawLine(color.copy(alpha = .35f + i * .32f), point(55 + i * 10, 44), point(63 + i * 10, 24), 6 * unit)
            }
        }
    }
}
