package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

internal enum class SettingsPage(@androidx.annotation.StringRes val title: Int, val icon: ImageVector) {
    LOOK(R.string.appearance, Icons.Outlined.Palette),
    UPDATES(R.string.app_updates, Icons.Outlined.SystemUpdate),
    FILES(R.string.downloads, Icons.Outlined.FileDownload),
    SOURCES(R.string.creators, Icons.Outlined.Group)
}

@Composable
internal fun SettingsPages(
    close: () -> Unit, report: () -> Unit,
    body: @Composable (SettingsPage) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.LOOK) }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        // A long translation should wrap at word boundaries, including with larger accessibility text.
        val density = LocalDensity.current
        val measure = androidx.compose.ui.text.rememberTextMeasurer()
        val labels = SettingsPage.entries.map { stringResource(it.title) }
        val style = type.labelLarge
        val wordWidth = remember(labels, measure, style) {
            labels.flatMap { it.split(' ') }.maxOf { measure.measure(it, style, softWrap = false).size.width }
        }
        val required = with(density) { wordWidth.toDp() } + 75.dp
        val railWidth = maxOf(196.dp, required)
        val twoPanes = maxWidth >= 660.dp && maxHeight >= 310.dp && railWidth < minOf(330.dp, maxWidth * .39f)
        val short = maxHeight < 500.dp
        val padding = if (short) 8.dp else 14.dp
        val width = (maxWidth - padding * 2).coerceIn(0.dp, if (twoPanes) 850.dp + (railWidth - 196.dp) else 550.dp)
        val height = (maxHeight - padding * 2).coerceIn(0.dp, if (twoPanes) 700.dp else 635.dp)
        Column(Modifier.size(width, height).clip(MaterialTheme.shapes.extraLarge).background(Panel)) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (short) 52.dp else 64.dp)
                .padding(start = 20.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings), Modifier.weight(1f), style = type.headlineSmall, color = OnSurface)
                if (width > 490.dp * density.fontScale) ReportButton(report)
                else IconButton(onClick = report, modifier = Modifier.focusOutline()) {
                    Icon(Icons.Outlined.BugReport, stringResource(R.string.report_problem), tint = Accent)
                }
                TextButton(onClick = close, modifier = Modifier.focusOutline()) { Text(stringResource(R.string.done)) }
            }
            HorizontalDivider(color = Line)
            if (!twoPanes) {
                if (short || width < required * 2) {
                    @OptIn(ExperimentalMaterial3Api::class)
                    PrimaryScrollableTabRow(page.ordinal, edgePadding = 10.dp, containerColor = Panel, contentColor = Accent,
                        divider = { HorizontalDivider(color = Line) }) {
                        SettingsPage.entries.forEach { option ->
                            Tab(page == option, { page = option }, modifier = Modifier.focusOutline(),
                                text = { Text(stringResource(option.title), style = type.labelLarge) },
                                selectedContentColor = Accent, unselectedContentColor = Muted)
                        }
                    }
                } else {
                    Column(Modifier.selectableGroup().padding(8.dp)) {
                        SettingsPage.entries.chunked(2).forEach { row ->
                            Row {
                                row.forEach { option ->
                                    PageLink(option, option == page, Modifier.weight(1f)) { page = option }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Line)
                }
            }
            Row(Modifier.weight(1f)) {
                if (twoPanes) {
                    Column(Modifier.fillMaxHeight().width(railWidth).background(Ink).verticalScroll(rememberScrollState())
                        .selectableGroup().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SettingsPage.entries.forEach { option ->
                            PageLink(option, option == page, Modifier.fillMaxWidth()) { page = option }
                        }
                        Text("Driver Driver ${BuildConfig.VERSION_NAME}", style = type.labelSmall,
                            color = Muted, modifier = Modifier.padding(12.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    key(page) { body(page) }
                }
            }
        }
    }
}

@Composable
private fun PageLink(option: SettingsPage, selected: Boolean, modifier: Modifier, select: () -> Unit) {
    Row(modifier.focusOutline().clip(MaterialTheme.shapes.small)
        .background(if (selected) AccentDim else Color.Transparent)
        .selectable(selected, role = Role.Tab, onClick = select)
        .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(option.icon, null, Modifier.size(20.dp), tint = if (selected) Accent else Muted)
        Text(stringResource(option.title), style = type.labelLarge, color = if (selected) Accent else OnSurface)
    }
}

@Composable
internal fun AppearanceOptions(
    mode: ThemeMode, accent: AccentColor, field: Boolean,
    setMode: (ThemeMode) -> Unit, setAccent: (AccentColor) -> Unit, setField: (Boolean) -> Unit,
    console: ConsoleTheme, setConsole: (ConsoleTheme) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.display), Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            Text(if (field) stringResource(R.string.rambo_mode) else if (mode == ThemeMode.AUTO) stringResource(R.string.follows_device) else stringResource(mode.label),
                style = type.bodySmall, color = Muted)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perLine = if (maxWidth < 60.dp + 214.dp * LocalDensity.current.fontScale) 2 else 4
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.chunked(perLine).forEach { modes ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        modes.forEach { option ->
                            val selected = !field && option == mode
                            val sample = remember(option, accent, systemDark, console) { driverScheme(option, accent, systemDark, false, console) }
                            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                                .selectable(selected, role = Role.RadioButton, onClick = {
                                    if (field) setField(false)
                                    setMode(option)
                                }), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height(72.dp).clip(MaterialTheme.shapes.medium)
                                    .background(sample.background)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) Accent else Line, MaterialTheme.shapes.medium)
                                    .padding(10.dp)) {
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (option == ThemeMode.AUTO) Icon(Icons.Outlined.BrightnessAuto, null, Modifier.size(18.dp), tint = sample.primary)
                                        else Icon(painterResource(R.drawable.driver_mark), null, Modifier.size(18.dp), tint = sample.primary)
                                        Row(Modifier.fillMaxWidth().background(sample.surface, MaterialTheme.shapes.extraSmall).padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Box(Modifier.fillMaxWidth(.95f).height(3.dp).background(sample.onSurface, CircleShape))
                                                Box(Modifier.fillMaxWidth(.6f).height(2.dp).background(sample.onSurfaceVariant, CircleShape))
                                            }
                                            Box(Modifier.width(14.dp).height(10.dp).background(sample.primary, MaterialTheme.shapes.extraSmall))
                                        }
                                    }
                                    if (selected) Icon(Icons.Outlined.CheckCircle, null, Modifier.align(Alignment.TopEnd).size(17.dp),
                                        tint = sample.primary)
                                }
                                Text(stringResource(option.label), Modifier.padding(top = 6.dp), style = type.labelMedium, color = if (selected) Accent else Muted)
                            }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.theme), Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            Text(if (field) stringResource(R.string.rambo_mode) else console.label, color = Accent, style = type.labelLarge)
        }
        ConsoleChoices(if (field) null else console) { style ->
            if (field) setField(false)
            setConsole(style)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.classic_accent), Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            if (console == ConsoleTheme.CLASSIC && !field) Text(stringResource(accent.label), color = Accent, style = type.labelLarge)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 288.dp) 3 else 6
            Column(Modifier.selectableGroup()) {
                AccentColor.entries.chunked(columns).forEach { colors ->
                    Row(Modifier.widthIn(max = 346.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        colors.forEach { choice ->
                            val selected = choice == accent && !field && console == ConsoleTheme.CLASSIC
                            val colorName = stringResource(choice.label)
                            val fill = Color(if (mode.isDark(systemDark)) choice.argb else choice.lightArgb)
                            Box(Modifier.size(48.dp).clip(CircleShape)
                                .selectable(selected, role = Role.RadioButton, onClick = {
                                    if (field) setField(false)
                                    if (console != ConsoleTheme.CLASSIC) setConsole(ConsoleTheme.CLASSIC)
                                    setAccent(choice)
                                }).semantics { contentDescription = colorName }, contentAlignment = Alignment.Center) {
                                Box(Modifier.size(40.dp).then(if (selected) Modifier.border(2.dp, fill, CircleShape) else Modifier)
                                    .padding(5.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                                    if (selected) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Line)
        CheckRow(stringResource(R.string.rambo_mode), stringResource(R.string.rambo_quote), field, setField)
        var license by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { license = true }) { Text(stringResource(R.string.font_license), style = type.labelMedium, color = Muted) }
        if (license) {
            val resources = LocalResources.current
            val terms = remember(resources) { resources.openRawResource(R.raw.space_grotesk_license).bufferedReader().use { it.readText() } }
            AlertDialog(onDismissRequest = { license = false }, title = { Text("Space Grotesk") },
                text = { Text(terms, Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { license = false }) { Text(stringResource(R.string.done)) } })
        }
    }
}
