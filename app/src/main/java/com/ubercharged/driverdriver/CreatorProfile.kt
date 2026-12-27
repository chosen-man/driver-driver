package com.ubercharged.driverdriver

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal fun creatorSummary(source: DriverSource): String =
    DriverCatalog.curated.find { it.repo.equals(source.repo, true) }?.description
        ?: source.description.take(220).ifBlank { "Custom GitHub source" }

@Composable
internal fun CreatorProfileButton(source: DriverSource, state: DriverUiState, compact: Boolean = false) {
    var open by rememberSaveable(source.repo) { mutableStateOf(false) }
    val label = "View ${source.displayName} profile"
    if (compact) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.AccountCircle, label, tint = Accent)
        }
    } else {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = label }) {
            Icon(Icons.Outlined.AccountCircle, null, Modifier.size(19.dp))
            Spacer(Modifier.width(6.dp))
            Text("Profile")
        }
    }
    if (open) CreatorProfile(source, state) { open = false }
}

@Composable
private fun CreatorProfile(source: DriverSource, state: DriverUiState, close: () -> Unit) {
    val context = LocalContext.current
    val repo = source.repo
    val url = "https://github.com/$repo"
    val latest = remember(state.releases, repo) {
        state.releases.filter { it.sourceRepo.equals(repo, true) }.maxByOrNull { it.publishedAt }
    }
    val saved = remember(state.library, repo) {
        state.library.count { it.documentUri != null && it.asset.downloadUrl.startsWith("$url/releases/", ignoreCase = true) }
    }
    val faux = repo.equals(DriverCatalog.FAUX, true)
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(Modifier.safeDrawingPadding().padding(12.dp).widthIn(max = 608.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
            Row(Modifier.padding(start = 18.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreatorMark(source.displayName)
                Column(Modifier.weight(1f)) {
                    Text(source.displayName, style = type.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(repo, style = type.bodySmall, color = Muted)
                }
                IconButton(onClick = close) { Icon(Icons.Outlined.Close, "Close profile") }
            }
            HorizontalDivider(color = Line)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(creatorSummary(source), style = type.bodyLarge)
                Text(buildList {
                    add(if (source.enabled) "Following" else "Not following")
                    if (source.stars > 0) add("${source.stars} GitHub stars")
                    if (saved > 0) add("$saved saved")
                }.joinToString("  ·  "), color = Accent, style = type.labelLarge)
                if (source.enabled && latest != null) {
                    Column(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (latest.prerelease) "Latest in your catalog  ·  Prerelease" else "Latest in your catalog",
                            color = Accent, style = type.labelLarge)
                        Text(latest.title, style = type.titleMedium)
                        if (latest.publishedAt.isNotBlank()) Text(formatDate(latest.publishedAt), color = Muted, style = type.bodySmall)
                    }
                }
                if (repo in state.sourceErrors) Text("Couldn’t refresh this creator. Check GitHub for the latest release.", color = Warning)
                if (DriverCatalog.isManual(repo))
                    Text("Review each file before downloading. This source can notify you about releases, but won’t download them automatically.",
                        style = type.bodyMedium, color = Muted)
                if (DriverCatalog.isValidRepo(repo)) FlowRow {
                    ToolButton("Project", Icons.AutoMirrored.Outlined.OpenInNew) { context.openWebLink(url) }
                    ToolButton("Releases", Icons.Outlined.FolderZip) { context.openWebLink("$url/releases") }
                    ToolButton("GitHub profile", Icons.Outlined.PersonOutline) {
                        context.openWebLink("https://github.com/${repo.substringBefore('/')}")
                    }
                }
                if (faux) {
                    HorizontalDivider(color = Line)
                    Text("Device testing", style = type.titleMedium)
                    Text("The project lists tests on the Retroid Pocket Duo (722), Galaxy S23 (740) and AYN Odin 3 (830). Check the tested version, then compare it with your system driver using FauxVkTest.",
                        color = Muted, style = type.bodyMedium)
                    FlowRow {
                        ToolButton("Tested devices", Icons.Outlined.Devices) { context.openWebLink("$url/blob/main/MATRIX.md") }
                        ToolButton("FauxVkTest", Icons.Outlined.Speed) { context.openWebLink("https://play.google.com/store/apps/details?id=com.faux.vktest") }
                        ToolButton("FauxVkDB results", Icons.Outlined.Leaderboard) { context.openWebLink("https://fauxvkdb.canonspike.com/") }
                        ToolButton("r/faux123", Icons.Outlined.Forum) { context.openWebLink("https://www.reddit.com/r/faux123/") }
                        ToolButton("Sponsor faux123", Icons.Outlined.FavoriteBorder) { context.openWebLink("https://github.com/sponsors/faux123") }
                    }
                }
            }
        }
    }
}
