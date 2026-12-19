package com.ubercharged.driverdriver

import androidx.core.content.edit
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
    val page = mutableStateOf(1)
    val total = mutableStateOf(0)
    val more = mutableStateOf(false)
    val searched = mutableStateOf(false)
    val sameGpu = mutableStateOf(false)
    var backup: String? = null
    val draft = mutableStateOf<SavedDriver?>(null)
    val list = androidx.compose.foundation.lazy.LazyListState()
}

@Composable
fun GameReportsScreen(session: GameSession, library: List<SavedDriver>, onRestore: (SavedDriver) -> Unit, gpu: String, releases: List<DriverRelease>, onSave:(String,String,DriverRelease,DriverAsset)->Unit, onDownload: (DriverRelease, DriverAsset) -> Unit) {
    val context = LocalContext.current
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
    androidx.activity.compose.BackHandler(selected!=null) { if(!busy) selected=null }
    var searched by session.searched
    var error by remember { mutableStateOf<String?>(null) }
    var sameGpu by session.sameGpu
    fun request(work: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try { work() } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { error = failure.message ?: "Could not reach EmuReady" }
            finally { busy = false }
        }
    }
    fun open(url: String) = context.openWebLink(url)
    LaunchedEffect(gpu) { if (!gpu.startsWith("Adreno ")) sameGpu = false }
    val setups = remember(library,selected,gpu) { workingSetups(library,selected?.title.orEmpty(),gpu) }
    val matchingReports = remember(reports, sameGpu, gpu) {
        reports.filter { !sameGpu || it.gpu.equals(gpu, true) }
            .sortedWith(compareByDescending<CommunityReport> { it.gpu.equals(gpu, true) }.thenByDescending { it.date })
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
    LazyColumn(Modifier.fillMaxSize(), state = session.list, contentPadding = PaddingValues(16.dp),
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
                                    Text("Game compatibility", style = type.headlineMedium, color = OnSurface)
                                    Text("See which drivers and emulator settings other players tried.",
                                        style = type.bodyMedium, color = Muted)
                                }
                                if (wide) Handheld()
                            }
                            val submit = @Composable { modifier: Modifier ->
                                Button(onClick = ::findGames, modifier = modifier.heightIn(min = 48.dp),
                                    enabled = !busy && query.trim().length >= 2) { Text("Find games") }
                            }
                            if (wide) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SearchField(query, ::editSearch, "Search by game title", Modifier.weight(1f), ::findGames)
                                    submit(Modifier)
                                }
                            } else {
                                SearchField(query, ::editSearch, "Search by game title", Modifier.fillMaxWidth(), ::findGames)
                                submit(Modifier.fillMaxWidth())
                            }
                            Text("Searching sends the title to EmuReady. Your notes stay on this device.", style = type.bodySmall, color = Muted)
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
            if (!searched && testedGames.isNotEmpty()) item {
                SectionTitle("Recently tested", Icons.Outlined.History)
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
                    SectionTitle("Saved reports", Icons.Outlined.Bookmarks)
                    bookmarks.forEach { (id, label) ->
                        ToolButton(label.toString(), Icons.AutoMirrored.Outlined.OpenInNew) {
                            open("https://www.emuready.com/listings/$id")
                        }
                    }
                }
                if (!searched) ToolButton("About EmuReady", Icons.AutoMirrored.Outlined.OpenInNew) {
                    open("https://www.emuready.com")
                }
            }
            if (searched && games.isEmpty() && !busy) item { Text("No games found. Try a shorter title or a different spelling.") }
            items(games, key = { it.id }) { game ->
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(game.title, style = type.titleLarge)
                        Text("${game.system} · ${game.reports} reports", color = Muted, style = type.bodyMedium)
                        TextButton(enabled = !busy, onClick = { request {
                            val result = withContext(Dispatchers.IO) { client.reports(game.id) }
                            session.list.scrollToItem(0); selected = game; reports = result.rows; total=result.total; more=result.more; page=1; details = emptyMap()
                        } }) { Text("View reports") }
                    }
                }
            }
        } else {
            item {
                TextButton(enabled = !busy, onClick = { selected = null }) { Text("Back to games") }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                Text(game.title, style = type.headlineSmall)
                Row(Modifier.toggleable(sameGpu, enabled = gpu.startsWith("Adreno "), role = Role.Checkbox) {
                    sameGpu = it
                }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(sameGpu, null, enabled = gpu.startsWith("Adreno "), modifier = Modifier.padding(12.dp))
                    Text("Same GPU only ($gpu)", style = type.labelLarge)
                }
                Text("${reports.size} of $total loaded • ${matchingReports.size} shown. Same-GPU results appear first. Check the device, Android version and emulator settings too.", fontSize = 12.sp)
            }
            items(setups, key={ "local:"+it.entry.asset.archiveKey+":"+it.result.emulator }) { setup ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Your last working driver • "+setup.result.emulator, fontWeight=FontWeight.Bold)
                        Text(setup.entry.asset.name)
                        Text(setup.result.gpu+" • "+setup.result.date.take(10), fontSize=12.sp)
                        TextButton(onClick={onRestore(setup.entry)}) {
                            Text(if(setup.entry.documentUri!=null) "Share working archive" else "Download working archive")
                        }
                    }
                }
            }
            if(more) item { OutlinedButton(enabled=!busy,onClick={ request {
                val id = game.id
                val result=withContext(Dispatchers.IO) { client.reports(id,page+1) }
                reports=(reports+result.rows).distinctBy { it.id }
                page++; more=result.more; total=result.total
            } }) { Text("Load more reports") } }
            if (matchingReports.isEmpty()) item { Text("No matching reports returned. Try turning off Same GPU only or check EmuReady for more reports.") }
            items(matchingReports, key = { it.id }) { summary ->
                val report = details[summary.id] ?: summary
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(report.device.ifBlank { "Device unspecified" }, style = type.titleLarge)
                        Text(listOf(report.gpu.ifBlank { "GPU unspecified" }, report.emulator)
                            .filter(String::isNotBlank).joinToString(" • "), style = type.bodyMedium, color = Muted)
                        Text(listOf(report.performance.ifBlank { "No rating" }, report.date.take(10))
                            .filter(String::isNotBlank).joinToString(" • "), color = Accent, style = type.labelLarge)
                        Text("By ${report.author.ifBlank { "EmuReady contributor" }}", fontSize = 12.sp)
                        if (report.notes.isNotBlank()) Text(report.notes.take(3000))
                        val bookmarks = remember { context.getSharedPreferences("reports", 0) }
                        var saved by remember(report.id) { mutableStateOf(bookmarks.contains(report.id)) }
                        TextButton(onClick={
                            saved = !saved
                            bookmarks.edit {
                                if (saved) putString(report.id, listOf(game.title, report.emulator, report.gpu)
                                    .filter(String::isNotBlank).joinToString(" • "))
                                else remove(report.id)
                            }
                        }) { Text(if(saved) "Remove saved report" else "Save report for this game") }
                        if (report.id !in details) TextButton(enabled = !busy, onClick = { request {
                            val detail = withContext(Dispatchers.IO) { client.detail(report.id) }
                            details = details + (report.id to detail)
                        } }) { Text("Load driver & settings") }
                        else {
                            report.fields.forEach { (label, value) -> Text("$label: ${value.substringBefore("|||").take(1000)}", fontSize = 12.sp) }
                            val matches = remember(report.driver, releases) { EmuReadyClient.matchingAssets(report.driver, releases) }
                            if (matches.isEmpty()) Text("No unique driver archive match in the loaded GitHub releases. Check the original report or load older releases.", fontSize = 12.sp)
                            matches.forEach { (release, asset) ->
                                Text("Exact filename match from ${release.sourceName}${if (release.prerelease) " (prerelease)" else ""}. Review the source before downloading.", fontSize = 12.sp)
                                TextButton(onClick={ onSave(game.title, report.emulator, release, asset) }) { Text("Save for this game") }
                                OutlinedButton(onClick = { onDownload(release, asset) }) { Text("Download ${asset.name}") }
                            }
                        }
                        ToolButton("Original report on EmuReady", Icons.AutoMirrored.Outlined.OpenInNew) { open(report.url) }
                    }
                }
            }
        }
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
