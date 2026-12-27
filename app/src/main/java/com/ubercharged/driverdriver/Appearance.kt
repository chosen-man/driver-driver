package com.ubercharged.driverdriver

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

internal enum class SettingsPage(val title: String, val icon: ImageVector) {
    LOOK("Appearance", Icons.Outlined.Palette),
    UPDATES("App updates", Icons.Outlined.SystemUpdate),
    FILES("Downloads", Icons.Outlined.FileDownload),
    SOURCES("Creators", Icons.Outlined.Group)
}

@Composable
internal fun SettingsPages(
    close: () -> Unit,
    body: @Composable (SettingsPage) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.LOOK) }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val twoPanes = maxWidth >= 660.dp && maxHeight >= 310.dp
        val short = maxHeight < 500.dp
        val padding = if (short) 8.dp else 14.dp
        val width = (maxWidth - padding * 2).coerceIn(0.dp, if (twoPanes) 850.dp else 550.dp)
        val height = (maxHeight - padding * 2).coerceIn(0.dp, if (twoPanes) 700.dp else 635.dp)
        Column(Modifier.size(width, height).clip(MaterialTheme.shapes.extraLarge).background(Panel)) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (short) 52.dp else 64.dp)
                .padding(start = 20.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", Modifier.weight(1f), style = type.headlineSmall, color = OnSurface)
                TextButton(onClick = close) { Text("Done") }
            }
            HorizontalDivider(color = Line)
            if (!twoPanes) {
                if (short) {
                    @OptIn(ExperimentalMaterial3Api::class)
                    PrimaryScrollableTabRow(page.ordinal, edgePadding = 10.dp, containerColor = Panel, contentColor = Accent,
                        divider = { HorizontalDivider(color = Line) }) {
                        SettingsPage.entries.forEach { option ->
                            Tab(page == option, { page = option }, text = { Text(option.title, style = type.labelLarge) },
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
                    Column(Modifier.fillMaxHeight().width(196.dp).background(Ink).verticalScroll(rememberScrollState())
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
    Row(modifier.clip(MaterialTheme.shapes.small)
        .background(if (selected) AccentDim else Color.Transparent)
        .selectable(selected, role = Role.Tab, onClick = select)
        .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(option.icon, null, Modifier.size(20.dp), tint = if (selected) Accent else Muted)
        Text(option.title, style = type.labelLarge, color = if (selected) Accent else OnSurface)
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
            Text("Display", Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            Text(if (field) "Rambo Mode" else if (mode == ThemeMode.AUTO) "Follows device" else mode.label,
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
                                Text(option.label, Modifier.padding(top = 6.dp), style = type.labelMedium, color = if (selected) Accent else Muted)
                            }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Theme", Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            Text(if (field) "Rambo Mode" else console.label, color = Accent, style = type.labelLarge)
        }
        ConsoleChoices(if (field) null else console) { style ->
            if (field) setField(false)
            setConsole(style)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Classic accent", Modifier.weight(1f), style = type.titleMedium, color = OnSurface)
            if (console == ConsoleTheme.CLASSIC && !field) Text(accent.label, color = Accent, style = type.labelLarge)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if (maxWidth < 288.dp) 3 else 6
            Column(Modifier.selectableGroup()) {
                AccentColor.entries.chunked(columns).forEach { colors ->
                    Row(Modifier.widthIn(max = 346.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        colors.forEach { choice ->
                            val selected = choice == accent && !field && console == ConsoleTheme.CLASSIC
                            val fill = Color(if (mode.isDark(systemDark)) choice.argb else choice.lightArgb)
                            Box(Modifier.size(48.dp).clip(CircleShape)
                                .selectable(selected, role = Role.RadioButton, onClick = {
                                    if (field) setField(false)
                                    if (console != ConsoleTheme.CLASSIC) setConsole(ConsoleTheme.CLASSIC)
                                    setAccent(choice)
                                }).semantics { contentDescription = choice.label }, contentAlignment = Alignment.Center) {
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
        CheckRow("Rambo Mode", "“They drew first blood, not me.”", field, setField)
        var license by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { license = true }) { Text("Font license", style = type.labelMedium, color = Muted) }
        if (license) {
            val resources = LocalResources.current
            val terms = remember(resources) { resources.openRawResource(R.raw.space_grotesk_license).bufferedReader().use { it.readText() } }
            AlertDialog(onDismissRequest = { license = false }, title = { Text("Space Grotesk") },
                text = { Text(terms, Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { license = false }) { Text("Done") } })
        }
    }
}
