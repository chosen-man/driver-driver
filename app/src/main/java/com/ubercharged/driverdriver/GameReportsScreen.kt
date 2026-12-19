package com.ubercharged.driverdriver

import androidx.core.content.edit
import androidx.compose.foundation.layout.*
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
    val game = selected
    LazyColumn(Modifier.fillMaxSize(), state=session.list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if(game==null) item {
            Text("Search sends your query to EmuReady. Your test notes stay on this device.",fontSize=12.sp)
            OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(), label = { Text("Search a game") }, singleLine = true)
            Button(enabled = !busy && query.trim().length >= 2, onClick = { request {
                val term = query
                val result = withContext(Dispatchers.IO) { client.search(term) }
                games = result; selected = null; reports = emptyList(); searched = true
            } }) { Text("Find games") }
            if (!searched) TextButton(onClick={open("https://www.emuready.com")}) { Text("About EmuReady ↗") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (game == null) {
            item {
                val bookmarks = context.getSharedPreferences("reports",0).all
                bookmarks.filterValues { it.toString().contains(query,true) }.forEach { (id, label) ->
                    TextButton(onClick={open("https://www.emuready.com/listings/$id")}) { Text("★ $label ↗") }
                }
            }
            if (searched && games.isEmpty() && !busy) item { Text("No games found. Try a shorter title or a different spelling.") }
            items(games, key = { it.id }) { game ->
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(game.title, fontWeight = FontWeight.Bold)
                        Text("${game.system} • ${game.reports} reports")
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
                Text(game.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row {
                    Checkbox(sameGpu, { sameGpu = it }, enabled=gpu.startsWith("Adreno "))
                    Text("Same GPU only ($gpu)", Modifier.padding(top = 12.dp))
                }
                Text("${reports.size} of $total loaded • ${matchingReports.size} shown. Same-GPU results appear first; device, Android version and emulator settings can still differ.", fontSize = 12.sp)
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
                        Text(report.device, fontWeight = FontWeight.Bold)
                        Text("${report.gpu} • ${report.emulator}")
                        Text("Reported: ${report.performance} • ${report.date.take(10)}", color = MaterialTheme.colorScheme.primary)
                        Text("By ${report.author.ifBlank { "EmuReady contributor" }}", fontSize = 12.sp)
                        if (report.notes.isNotBlank()) Text(report.notes.take(3000))
                        val bookmarks = remember { context.getSharedPreferences("reports", 0) }
                        var saved by remember(report.id) { mutableStateOf(bookmarks.contains(report.id)) }
                        TextButton(onClick={
                            saved = !saved
                            bookmarks.edit {
                                if (saved) putString(report.id, game.title + " • " + report.emulator + " • " + report.gpu)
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
                            if (matches.isEmpty()) Text("No unique driver archive match in the loaded GitHub releases. Check the original report; older releases may be needed.", fontSize = 12.sp)
                            matches.forEach { (release, asset) ->
                                Text("Exact filename match from ${release.sourceName}${if (release.prerelease) " (prerelease)" else ""}. Review the source before downloading.", fontSize = 12.sp)
                                TextButton(onClick={ onSave(game.title, report.emulator, release, asset) }) { Text("Save for this game") }
                                OutlinedButton(onClick = { onDownload(release, asset) }) { Text("Download ${asset.name}") }
                            }
                        }
                        TextButton(onClick = { open(report.url) }) { Text("Original report on EmuReady ↗") }
                    }
                }
            }
        }
    }
}
