package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.view.InputDevice
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val type: Typography @Composable get() = MaterialTheme.typography

/** Keep controller and keyboard focus distinct from selection and the walkthrough hint. */
@Composable
internal fun Modifier.focusOutline(): Modifier {
    var focused by remember { mutableStateOf(false) }
    val ring = if (focused) Modifier.border(3.dp, Accent, MaterialTheme.shapes.medium) else Modifier
    return this.onFocusChanged { focused = it.isFocused }.then(ring)
}

/** Single-line fields use vertical arrows for navigation. In multiline notes keyboard
 * arrows still move the cursor. A controller and Tab can always leave the editor. */
@Composable
internal fun Modifier.formNavigation(singleLine: Boolean = false): Modifier {
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed)
            return@onPreviewKeyEvent false
        val vertical = singleLine || event.nativeKeyEvent.isFromSource(InputDevice.SOURCE_DPAD) ||
            event.nativeKeyEvent.isFromSource(InputDevice.SOURCE_GAMEPAD)
        when {
            event.key == Key.Tab -> focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
            vertical && event.key == Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
            vertical && event.key == Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
            else -> false
        }
    }
}

internal enum class Destination(@androidx.annotation.StringRes val label: Int, val icon: ImageVector) {
    DRIVERS(R.string.drivers, Icons.Outlined.Layers),
    LIBRARY(R.string.my_drivers, Icons.Outlined.FolderOpen),
    GAMES(R.string.games, Icons.Outlined.SportsEsports),
}

@Composable
internal fun headerBrandWidth(width: Dp): Dp? {
    if (width < 736.dp) return null
    val density = LocalDensity.current
    val measure = androidx.compose.ui.text.rememberTextMeasurer()
    val style = type.labelLarge
    val labels = Destination.entries.map { stringResource(it.label) }
    val total = remember(measure, labels, style) {
        labels.sumOf { measure.measure(it, style, softWrap = false).size.width }
    }
    // Reserve the actions, tabs, outside padding and breathing room. The wordmark
    // can shrink to the logo before navigation needs a second row.
    val reserved = 48.dp * 4 + 56.dp * 3 + 8.dp + 40.dp + 20.dp
    val available = width - reserved - with(density) { total.toDp() }
    return available.takeIf { it >= 60.dp }?.coerceAtMost(208.dp)
}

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
    IconButton(modifier = Modifier.focusOutline(), onClick = open) {
        Icon(Icons.Outlined.Coffee, stringResource(R.string.tip_accessible), tint = Muted, modifier = Modifier.size(21.dp))
    }
}

@Composable
internal fun DriverHeader(
    selected: Destination, brandWidth: Dp?, select: (Destination) -> Unit,
    star: () -> Unit, coffee: () -> Unit, help: () -> Unit, settings: () -> Unit, guideTab: Destination? = null,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        if (brandWidth != null) {
            AdaptiveBrand(Modifier.width(brandWidth))
            Spacer(Modifier.weight(1f))
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Destination.entries.forEach { destination ->
                    val active = destination == selected
                    val tint by animateColorAsState(if (active) Accent else Muted, tween(170), label = "Tab text")
                    val fill by animateColorAsState(if (active) AccentDim else Color.Transparent, tween(170), label = "Selected tab")
                    Box(Modifier.focusOutline().heightIn(min = 48.dp).guideTarget(destination == guideTab).clip(MaterialTheme.shapes.medium)
                        .selectable(active, role = Role.Tab, onClick = { select(destination) }), contentAlignment = Alignment.Center) {
                        Row(Modifier.background(fill, MaterialTheme.shapes.small).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(destination.icon, null, tint = tint, modifier = Modifier.size(20.dp))
                            Text(stringResource(destination.label), style = type.labelLarge, color = tint)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        } else {
            AdaptiveBrand(Modifier.weight(1f))
        }
        IconButton(modifier = Modifier.focusOutline(), onClick = star) {
            Icon(Icons.Outlined.StarOutline, stringResource(R.string.star_project), tint = Accent, modifier = Modifier.size(23.dp))
        }
        CoffeeButton(coffee)
        IconButton(modifier = Modifier.focusOutline(), onClick = help) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.help), tint = Muted, modifier = Modifier.size(22.dp)) }
        IconButton(modifier = Modifier.focusOutline(), onClick = settings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings), tint = OnSurface, modifier = Modifier.size(22.dp)) }
    }
}

@Composable
internal fun CompactDestinations(selected: Destination, select: (Destination) -> Unit, guideTab: Destination? = null) {
    NavigationBar(containerColor = Panel, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        Destination.entries.forEach { destination ->
            NavigationBarItem(selected = selected == destination, onClick = { select(destination) }, modifier = Modifier.focusOutline().guideTarget(destination == guideTab),
                icon = { Icon(destination.icon, null) }, label = { Text(stringResource(destination.label), style = type.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
    TextField(value, update, modifier.focusOutline().semantics { contentDescription = hint }, singleLine = true,
        textStyle = type.bodyLarge, placeholder = { Text(hint, style = type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(22.dp)) },
        trailingIcon = if (value.isEmpty()) null else ({
            IconButton(modifier = Modifier.focusOutline(), onClick = { update("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear_search), Modifier.size(20.dp)) }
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
    TextButton(onClick = action, enabled = enabled, shape = MaterialTheme.shapes.small, modifier = Modifier.focusOutline().guideTarget(guided),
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
        "winnative", "droiddeck" -> AccentColor.BLUE
        "kimchi" -> AccentColor.CORAL
        "mesa android" -> AccentColor.AMBER
        else -> AccentColor.LIME
    }
    val hue = if (LocalFieldMode.current) Accent else Color(if (scheme.onPrimary.red < .5f) accent.argb else accent.lightArgb)
    val initials = when (name.lowercase()) {
        "stevenmxz" -> "SM"
        "winnative" -> "WN"
        "droiddeck" -> "DD"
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
    Row(Modifier.fillMaxWidth().focusOutline().clip(MaterialTheme.shapes.small)
        .toggleable(checked, role = Role.Switch, onValueChange = change).heightIn(min = 52.dp).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = OnSurface, style = type.labelLarge)
            Text(detail, color = Muted, style = type.bodySmall)
        }
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
internal fun VisibleScrollIndicator(
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val trackColor = Line.copy(alpha = .7f)
    val thumbColor = Muted.copy(alpha = .75f)
    Canvas(modifier.width(3.dp).fillMaxHeight()) {
        val layout = listState.layoutInfo
        val totalItems = layout.totalItemsCount
        val visibleItems = layout.visibleItemsInfo
        if (visibleItems.isEmpty() || totalItems == 0 || (!listState.canScrollForward && !listState.canScrollBackward)) return@Canvas

        val visibleFraction = if (totalItems == 1) {
            (layout.viewportSize.height.toFloat() / visibleItems.single().size.coerceAtLeast(1)).coerceIn(.1f, 1f)
        } else (visibleItems.size.toFloat() / totalItems).coerceIn(.12f, .72f)
        val thumbHeight = (size.height * visibleFraction).coerceAtLeast(32.dp.toPx()).coerceAtMost(size.height)
        val firstItem = visibleItems.firstOrNull()
        val itemProgress = if (firstItem == null || firstItem.size == 0) 0f
            else (-firstItem.offset.toFloat() / firstItem.size).coerceIn(0f, 1f)
        val maxFirstIndex = (totalItems - visibleItems.size).coerceAtLeast(1)
        val progress = if (totalItems == 1 && firstItem != null) {
            (-firstItem.offset.toFloat() / (firstItem.size - layout.viewportSize.height).coerceAtLeast(1)).coerceIn(0f, 1f)
        } else ((listState.firstVisibleItemIndex + itemProgress) / maxFirstIndex).coerceIn(0f, 1f)
        val thumbTop = (size.height - thumbHeight) * progress

        drawRoundRect(color = trackColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f))
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(0f, thumbTop),
            size = Size(size.width, thumbHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f),
        )
    }
}
