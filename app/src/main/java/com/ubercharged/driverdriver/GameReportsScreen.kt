package com.ubercharged.driverdriver

import androidx.core.content.edit
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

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
    var backup: String? = null
    val draft = mutableStateOf<SavedDriver?>(null)
    val gamesList = androidx.compose.foundation.lazy.LazyListState()
    val reportsList = androidx.compose.foundation.lazy.LazyListState()
    val isShared: Boolean get() = selected.value?.id == ""

    fun showShared(report: CommunityReport) {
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

@Composable
fun GameReportsScreen(session: GameSession, library: List<SavedDriver>, onRestore: (SavedDriver) -> Unit, gpu: String, releases: List<DriverRelease>, onSave:(String,String,DriverRelease,DriverAsset)->Unit, onDownload: (DriverRelease, DriverAsset) -> Unit, readOnly: Boolean = false) {
    val context = LocalContext.current
    val offline = stringResource(R.string.emuready_offline)
    val scope = rememberCoroutineScope()
    val client = remember { EmuReadyClient() }
    var query by session.query
    var games by session.games
    var selected by session.selected
    var reports by session.reports
    var details by session.details
    var page by session.page
    var total by session.total
    var more by session.more
    var busy by remember { mutableStateOf(false) }
    var searched by session.searched
    var error by remember { mutableStateOf<String?>(null) }
    var sameGpu by session.sameGpu
    var pending by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun toGames() {
        pending?.cancel()
        if (session.isShared) session.closeShared() else selected = null
        error = null
    }
    androidx.activity.compose.BackHandler(selected != null && !readOnly, onBack = ::toGames)
    fun request(work: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        pending = scope.launch {
            try { work() } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: AppFailure) { error = context.render(failure.problem.message) }
            catch (_: Exception) { error = offline }
            finally { busy = false }
        }
    }
    fun open(url: String) = context.openWebLink(url)
    val identified = remember(gpu) { reportGpuKey(gpu) != null }
    LaunchedEffect(identified) { if (!identified) sameGpu = false }
    val setups = remember(library, selected, gpu, readOnly) {
        if (readOnly || !identified) emptyList() else workingSetups(library, selected?.title.orEmpty(), gpu)
    }
    val matchingReports = remember(reports, details, sameGpu, gpu, readOnly) {
        reportsForGpu(reports, details, gpu, sameGpu && !readOnly)
    }
    val testedGames = remember(library) { recentlyTestedGames(library) }
    val focus = LocalFocusManager.current
    fun editSearch(value: String) {
        query = value.take(100)
        games = emptyList()
        searched = false
        error = null
    }
    fun findGames() {
        val term = query.trim()
        if (term.length < 2 || busy) return
        focus.clearFocus()
        request {
            val result = withContext(Dispatchers.IO) { client.search(term) }
            if (query.trim() == term) {
                games = result
                reports = emptyList()
                searched = true
            }
        }
    }
    val game = selected
    val list = if (game == null) session.gamesList else session.reportsList
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (game == null) {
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
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                item {
                    val bookmarks = remember { context.getSharedPreferences("reports", 0).all }
                        .filterValues { it.toString().contains(query, true) }
                    if (bookmarks.isNotEmpty()) {
                        SectionTitle(stringResource(R.string.saved_reports), Icons.Outlined.Bookmarks)
                        bookmarks.forEach { (id, label) ->
                            ToolButton(label.toString(), Icons.AutoMirrored.Outlined.OpenInNew) {
                                open("https://www.emuready.com/listings/$id")
                            }
                        }
                    }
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
                            TextButton(enabled = !busy, onClick = { request {
                                val result = withContext(Dispatchers.IO) { client.reports(game.id) }
                                session.reportsList.requestScrollToItem(0)
                                selected = game
                                reports = result.rows
                                total = result.total
                                more = result.more
                                page = 1
                                details = emptyMap()
                            } }) { Text(stringResource(R.string.view_reports)) }
                        }
                    }
                }
            } else {
                item {
                    if (!readOnly) TextButton(onClick = ::toGames) { Text(stringResource(R.string.back_games)) }
                    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                    Text(game.title.ifBlank { stringResource(R.string.shared_report) }, style = type.headlineSmall)
                    if (readOnly) {
                        Text(stringResource(R.string.report_read_only),
                            color = Muted, style = type.bodyMedium)
                    } else {
                        if (identified && !session.isShared) Row(Modifier.focusOutline().toggleable(sameGpu, role = Role.Checkbox) {
                            sameGpu = it
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(sameGpu, null, modifier = Modifier.padding(12.dp))
                            Text(stringResource(R.string.same_gpu, gpu), style = type.labelLarge)
                        }
                        Text(stringResource(R.string.reports_loaded, reports.size, total, matchingReports.size) + " " +
                            if (identified && !session.isShared) stringResource(R.string.same_gpu_first)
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
                if(more) item { OutlinedButton(enabled=!busy,onClick={ request {
                    val id = game.id
                    val result=withContext(Dispatchers.IO) { client.reports(id,page+1) }
                    reports=(reports+result.rows).distinctBy { it.id }
                    page++; more=result.more; total=result.total
                } }) { Text(stringResource(R.string.more_reports)) } }
                if (matchingReports.isEmpty()) item {
                    Text(if (sameGpu && identified) stringResource(R.string.no_report_gpu)
                         else stringResource(R.string.no_reports))
                }
                items(matchingReports, key = { it.id }) { report ->
                    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.device.ifBlank { stringResource(R.string.unspecified_device) }, style = type.titleLarge)
                            Text(listOf(report.gpu.ifBlank { stringResource(R.string.unspecified_gpu) }, report.emulator)
                                .filter(String::isNotBlank).joinToString(" • "), style = type.bodyMedium, color = Muted)
                            Text(listOf(report.performance.ifBlank { stringResource(R.string.no_rating) }, formatDate(report.date))
                                .filter(String::isNotBlank).joinToString(" • "), color = Accent, style = type.labelLarge)
                            Text(stringResource(R.string.report_author, report.author.ifBlank { stringResource(R.string.report_contributor) }), fontSize = 12.sp)
                            if (report.notes.isNotBlank()) Text(report.notes.take(3000))
                            val bookmarks = remember { context.getSharedPreferences("reports", 0) }
                            var saved by remember(report.id) { mutableStateOf(bookmarks.contains(report.id)) }
                            if (!readOnly) TextButton(onClick={
                                saved = !saved
                                bookmarks.edit {
                                    if (saved) putString(report.id, listOf(game.title, report.device, report.emulator, report.gpu)
                                        .filter(String::isNotBlank).joinToString(" • "))
                                    else remove(report.id)
                                }
                            }) { Text(if(saved) stringResource(R.string.remove_report) else stringResource(R.string.save_report)) }
                            if (report.id !in details) TextButton(enabled = !busy, onClick = { request {
                                val detail = withContext(Dispatchers.IO) { client.detail(report.id) }
                                details = details + (report.id to detail)
                            } }) { Text(stringResource(R.string.report_details)) }
                            else {
                                report.fields.forEach { (label, value) -> Text("$label: ${value.substringBefore("|||").take(1000)}", fontSize = 12.sp) }
                                if (!readOnly) {
                                    val matches = remember(report.driver, releases) { EmuReadyClient.matchingAssets(report.driver, releases) }
                                    if (matches.isEmpty()) Text(stringResource(R.string.no_report_file), fontSize = 12.sp)
                                    matches.forEach { (release, asset) ->
                                        Text(stringResource(R.string.report_file, release.sourceName, if (release.prerelease) " (${stringResource(R.string.prerelease)})" else ""), fontSize = 12.sp)
                                        TextButton(onClick={ onSave(game.title, report.emulator, release, asset) }) { Text(stringResource(R.string.save_for_game)) }
                                        OutlinedButton(onClick = { onDownload(release, asset) }) { Text(stringResource(R.string.download_named, asset.name)) }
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
    }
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
