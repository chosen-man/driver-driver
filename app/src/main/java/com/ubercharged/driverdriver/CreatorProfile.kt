package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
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

@Composable
internal fun creatorSummary(source: DriverSource): String {
    val summary = source.summary ?: DriverCatalog.curated.find { it.repo.equals(source.repo, true) }?.summary
    return if (summary != null) stringResource(summary)
    else source.description.take(220).ifBlank { stringResource(R.string.custom_driver_source) }
}

@Composable
internal fun CreatorProfileButton(source: DriverSource, state: DriverUiState, compact: Boolean = false) {
    var open by rememberSaveable(source.repo) { mutableStateOf(false) }
    val label = stringResource(R.string.view_creator, source.displayName)
    if (compact) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.AccountCircle, label, tint = Accent)
        }
    } else {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = label }) {
            Icon(Icons.Outlined.AccountCircle, null, Modifier.size(19.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.profile))
        }
    }
    if (open) CreatorProfile(source, state) { open = false }
}

@Composable
private fun CreatorProfile(source: DriverSource, state: DriverUiState, close: () -> Unit) {
    val context = LocalContext.current
    val repo = source.repo
    val url = DriverCatalog.projectUrl(repo)
    val gitLab = repo == DriverCatalog.DROID
    val latest = remember(state.releases, repo) {
        state.releases.filter { it.sourceRepo.equals(repo, true) }.maxByOrNull { it.publishedAt }
    }
    val saved = remember(state.library, repo) {
        state.library.count { it.documentUri != null && it.asset.repository().equals(repo, true) }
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
                    Text(DriverCatalog.displayRepo(repo), style = type.bodySmall, color = Muted)
                }
                IconButton(onClick = close) { Icon(Icons.Outlined.Close, stringResource(R.string.close_profile)) }
            }
            HorizontalDivider(color = Line)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(creatorSummary(source), style = type.bodyLarge)
                Text(buildList {
                    add(if (source.enabled) stringResource(R.string.following) else stringResource(R.string.not_following))
                    if (source.stars > 0) add(stringResource(R.string.repo_stars, source.stars))
                    if (saved > 0) add(stringResource(R.string.saved_count, saved))
                }.joinToString("  ·  "), color = Accent, style = type.labelLarge)
                if (source.enabled && latest != null) {
                    Column(Modifier.fillMaxWidth().background(AccentDim, MaterialTheme.shapes.medium).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.latest_catalog) + if (latest.prerelease) " · " + stringResource(R.string.prerelease) else "",
                            color = Accent, style = type.labelLarge)
                        Text(latest.title, style = type.titleMedium)
                        if (latest.publishedAt.isNotBlank()) Text(formatDate(latest.publishedAt), color = Muted, style = type.bodySmall)
                    }
                }
                if (repo in state.sourceErrors) Text(stringResource(R.string.creator_refresh_failed), color = Warning)
                if (DriverCatalog.isManual(repo))
                    Text(stringResource(R.string.manual_creator_note),
                        style = type.bodyMedium, color = Muted)
                if (gitLab || DriverCatalog.isValidRepo(repo)) FlowRow {
                    ToolButton(stringResource(R.string.creator_project), Icons.AutoMirrored.Outlined.OpenInNew) { context.openWebLink(url) }
                    ToolButton(stringResource(R.string.creator_releases), Icons.Outlined.FolderZip) { context.openWebLink(if (gitLab) DroidDeckFeed.PAGE else "$url/releases") }
                    if (!gitLab) ToolButton(stringResource(R.string.github_profile), Icons.Outlined.PersonOutline) {
                        context.openWebLink("https://github.com/${repo.substringBefore('/')}")
                    }
                }
                if (faux) {
                    HorizontalDivider(color = Line)
                    Text(stringResource(R.string.device_testing), style = type.titleMedium)
                    Text(stringResource(R.string.device_testing_body),
                        color = Muted, style = type.bodyMedium)
                    FlowRow {
                        ToolButton(stringResource(R.string.tested_devices), Icons.Outlined.Devices) { context.openWebLink("$url/blob/main/MATRIX.md") }
                        ToolButton("FauxVkTest", Icons.Outlined.Speed) { context.openWebLink("https://play.google.com/store/apps/details?id=com.faux.vktest") }
                        ToolButton(stringResource(R.string.test_results), Icons.Outlined.Leaderboard) { context.openWebLink("https://fauxvkdb.canonspike.com/") }
                        ToolButton("r/faux123", Icons.Outlined.Forum) { context.openWebLink("https://www.reddit.com/r/faux123/") }
                        ToolButton(stringResource(R.string.sponsor_faux), Icons.Outlined.FavoriteBorder) { context.openWebLink("https://github.com/sponsors/faux123") }
                    }
                }
            }
        }
    }
}
