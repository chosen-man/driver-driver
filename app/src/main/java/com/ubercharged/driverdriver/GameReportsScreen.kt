package com.ubercharged.driverdriver

import android.content.Intent
import android.net.Uri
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

@Composable
fun GameReportsScreen(gpu: String, releases: List<DriverRelease>, onDownload: (DriverRelease, DriverAsset) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { EmuReadyClient() }
    var query by rememberSaveable { mutableStateOf("") }
    var games by remember { mutableStateOf<List<CommunityGame>>(emptyList()) }
    var selected by remember { mutableStateOf<CommunityGame?>(null) }
    var reports by remember { mutableStateOf<List<CommunityReport>>(emptyList()) }
    var details by remember { mutableStateOf<Map<String, CommunityReport>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sameGpu by rememberSaveable { mutableStateOf(false) }
    fun request(work: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try { work() } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { error = failure.message ?: "Could not reach EmuReady" }
            finally { busy = false }
        }
    }
    fun open(url: String) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val matchingReports = reports.filter { !sameGpu || it.gpu.equals(gpu, true) }
        .sortedWith(compareByDescending<CommunityReport> { it.gpu.equals(gpu, true) }.thenByDescending { it.date })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Games", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Community reports from EmuReady. See the hardware, settings and driver someone tested before trying it yourself.")
            Text("Searching sends your search text to EmuReady. Your saved drivers and game notes stay on this device.", fontSize = 12.sp)
            TextButton(onClick = { open("https://www.emuready.com") }) { Text("Visit EmuReady ↗") }
        }
        item {
            OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(), label = { Text("Search a game") }, singleLine = true)
            Button(enabled = !busy && query.trim().length >= 2, onClick = { request {
                val result = withContext(Dispatchers.IO) { client.search(query) }
                games = result; selected = null; reports = emptyList(); searched = true
            } }) { Text("Find games") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (selected == null) {
            if (searched && games.isEmpty() && !busy) item { Text("No games found. Try a shorter title or a different spelling.") }
            items(games, key = { it.id }) { game ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(game.title, fontWeight = FontWeight.Bold)
                        Text("${game.system} • ${game.reports} reports")
                        TextButton(enabled = !busy, onClick = { request {
                            val result = withContext(Dispatchers.IO) { client.reports(game.id) }
                            selected = game; reports = result; details = emptyMap()
                        } }) { Text("View reports") }
                    }
                }
            }
        } else {
            item {
                TextButton(enabled = !busy, onClick = { selected = null }) { Text("Back to games") }
                Text(selected!!.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row {
                    Checkbox(sameGpu, { sameGpu = it })
                    Text("Same GPU only ($gpu)", Modifier.padding(top = 12.dp))
                }
                Text("${matchingReports.size} loaded reports. Same-GPU results appear first; device, Android version and emulator settings can still differ.", fontSize = 12.sp)
            }
            if (matchingReports.isEmpty()) item { Text("No matching reports returned. Try turning off Same GPU only or check EmuReady for more reports.") }
            items(matchingReports, key = { it.id }) { summary ->
                val report = details[summary.id] ?: summary
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(report.device, fontWeight = FontWeight.Bold)
                        Text("${report.gpu} • ${report.emulator}")
                        Text("Reported: ${report.performance} • ${report.date.take(10)}", color = MaterialTheme.colorScheme.primary)
                        Text("By ${report.author.ifBlank { "EmuReady contributor" }}", fontSize = 12.sp)
                        if (report.notes.isNotBlank()) Text(report.notes.take(3000))
                        if (report.id !in details) TextButton(enabled = !busy, onClick = { request {
                            val detail = withContext(Dispatchers.IO) { client.detail(report.id) }
                            details = details + (report.id to detail)
                        } }) { Text("Load driver & settings") }
                        else {
                            report.fields.forEach { (label, value) -> Text("$label: ${value.take(1000)}", fontSize = 12.sp) }
                            val matches = EmuReadyClient.matchingAssets(report.driver, releases)
                            if (matches.isEmpty()) Text("No exact driver archive match in the loaded GitHub releases. Check the original report; older releases may be needed.", fontSize = 12.sp)
                            matches.forEach { (release, asset) ->
                                Text("Exact filename match from ${release.sourceName}${if (release.prerelease) " (prerelease)" else ""}. Review the source before downloading.", fontSize = 12.sp)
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
