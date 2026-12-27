package com.ubercharged.driverdriver

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

internal val type: Typography @Composable get() = MaterialTheme.typography

private val destinations = listOf(
    "Drivers" to Icons.Outlined.Layers,
    "My drivers" to Icons.Outlined.FolderOpen,
    "Games" to Icons.Outlined.SportsEsports,
)

@Composable
private fun BrandMark(modifier: Modifier, label: String? = null) {
    val style = LocalConsole.current
    when {
        LocalFieldMode.current -> FieldPatch()
        style == ConsoleTheme.CLASSIC -> Icon(painterResource(R.drawable.driver_mark), label, modifier, tint = Accent)
        else -> Box(modifier.clip(MaterialTheme.shapes.small).semantics {
            if (label != null) contentDescription = label
        }) { ConsoleArt(style, badge = true) }
    }
}

@Composable
internal fun Brand(modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BrandMark(Modifier.size(if (compact) 36.dp else 43.dp))
        Spacer(Modifier.width(if (compact) 6.dp else 9.dp))
        Text(buildAnnotatedString {
            append("Driver")
            withStyle(SpanStyle(color = Accent)) { append(" Driver") }
        }, color = OnSurface, style = if (compact) type.titleMedium else type.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun AdaptiveBrand(modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val scale = LocalDensity.current.fontScale
        if (maxWidth >= 62.dp + 132.dp * scale) Brand()
        else if (maxWidth >= 52.dp + 102.dp * scale) Brand(compact = true)
        else BrandMark(Modifier.size(44.dp), "Driver Driver")
    }
}

@Composable
internal fun CoffeeButton(open: () -> Unit) {
    IconButton(onClick = open) {
        Icon(Icons.Outlined.Coffee, "Buy me a coffee, optional tips", tint = Muted, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun DriverHeader(
    selected: String, inline: Boolean, select: (String) -> Unit,
    star: () -> Unit, coffee: () -> Unit, help: () -> Unit, settings: () -> Unit, guideTab: String? = null,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        if (inline) {
            Brand(Modifier.widthIn(max = 215.dp))
            Spacer(Modifier.weight(1f))
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                destinations.forEach { (title, icon) ->
                    val active = title == selected
                    val tint by animateColorAsState(if (active) Accent else Muted, tween(170), label = "Tab text")
                    val fill by animateColorAsState(if (active) AccentDim else Color.Transparent, tween(170), label = "Selected tab")
                    Box(Modifier.heightIn(min = 48.dp).guideTarget(title == guideTab).clip(MaterialTheme.shapes.medium)
                        .selectable(active, role = Role.Tab, onClick = { select(title) }), contentAlignment = Alignment.Center) {
                        Row(Modifier.background(fill, MaterialTheme.shapes.small).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                            Text(title, style = type.labelLarge, color = tint)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        } else {
            AdaptiveBrand(Modifier.weight(1f))
        }
        IconButton(onClick = star) {
            Icon(Icons.Outlined.StarOutline, "Star Driver Driver on GitHub", tint = Accent, modifier = Modifier.size(23.dp))
        }
        CoffeeButton(coffee)
        IconButton(onClick = help) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, "Help", tint = Muted, modifier = Modifier.size(22.dp)) }
        IconButton(onClick = settings) { Icon(Icons.Outlined.Settings, "Settings", tint = OnSurface, modifier = Modifier.size(22.dp)) }
    }
}

@Composable
internal fun CompactDestinations(selected: String, select: (String) -> Unit, guideTab: String? = null) {
    NavigationBar(containerColor = Panel, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        destinations.forEach { (title, icon) ->
            NavigationBarItem(selected = selected == title, onClick = { select(title) }, modifier = Modifier.guideTarget(title == guideTab),
                icon = { Icon(icon, null) }, label = { Text(title, style = type.labelMedium) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, selectedTextColor = Accent,
                    indicatorColor = AccentDim, unselectedIconColor = Muted, unselectedTextColor = Muted))
        }
    }
}

@Composable
internal fun SearchField(
    value: String, update: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    submit: (() -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    TextField(value, update, modifier.semantics { contentDescription = hint }, singleLine = true,
        textStyle = type.bodyLarge, placeholder = { Text(hint, style = type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(22.dp)) },
        trailingIcon = if (value.isEmpty()) null else ({
            IconButton(onClick = { update("") }) { Icon(Icons.Outlined.Close, "Clear search", Modifier.size(20.dp)) }
        }),
        keyboardOptions = KeyboardOptions(imeAction = if (submit == null) ImeAction.Done else ImeAction.Search),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }, onSearch = {
            focus.clearFocus()
            submit?.invoke()
        }),
        shape = MaterialTheme.shapes.medium,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Surface, unfocusedContainerColor = Surface, focusedLeadingIconColor = Accent,
            unfocusedLeadingIconColor = Muted, focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent, unfocusedPlaceholderColor = Muted, focusedPlaceholderColor = Muted
        ))
}

@Composable
internal fun ToolButton(
    label: String, icon: ImageVector, selected: Boolean = false, enabled: Boolean = true,
    guided: Boolean = false, action: () -> Unit,
) {
    val color = when { !enabled -> Muted.copy(.55f); selected -> Accent; else -> OnSurface }
    TextButton(onClick = action, enabled = enabled, shape = MaterialTheme.shapes.small, modifier = Modifier.guideTarget(guided),
        colors = ButtonDefaults.textButtonColors(contentColor = color,
            containerColor = if (selected) AccentDim else Color.Transparent),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = if (selected) color else Muted)
        Spacer(Modifier.width(7.dp))
        Text(label, style = type.labelLarge)
    }
}

@Composable
internal fun CreatorMark(name: String) {
    val scheme = MaterialTheme.colorScheme
    val accent = when (name.lowercase()) {
        "stevenmxz" -> AccentColor.CYAN
        "mr purple" -> AccentColor.VIOLET
        "winnative" -> AccentColor.BLUE
        "kimchi" -> AccentColor.CORAL
        "mesa android" -> AccentColor.AMBER
        else -> AccentColor.LIME
    }
    val hue = if (LocalFieldMode.current) Accent else Color(if (scheme.onPrimary.red < .5f) accent.argb else accent.lightArgb)
    val initials = when (name.lowercase()) {
        "stevenmxz" -> "SM"
        "winnative" -> "WN"
        "kimchi" -> "K"
        else -> name.split(" ").filter(String::isNotBlank).take(2).joinToString("") { it.first().uppercase() }
    }
    Box(Modifier.size(39.dp).clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
        .background(lerp(Panel, hue, .13f)), contentAlignment = Alignment.Center) {
        Text(initials, style = type.titleSmall, fontWeight = FontWeight.Bold, color = hue, maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
internal fun SectionTitle(text: String, icon: ImageVector) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(icon, null, Modifier.size(21.dp), tint = Accent)
        Text(text, color = OnSurface, style = type.titleLarge)
    }
}

@Composable
internal fun CheckRow(title: String, detail: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
        .toggleable(checked, role = Role.Switch, onValueChange = change).heightIn(min = 52.dp).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = OnSurface, style = type.labelLarge)
            Text(detail, color = Muted, style = type.bodySmall)
        }
        Switch(checked, onCheckedChange = null)
    }
}
