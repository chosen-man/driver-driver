package com.ubercharged.driverdriver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun ModeWelcome(choose: (AppMode) -> Unit) {
    val glow = AccentDim
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(glow, Ink, Ink)))
        .safeDrawingPadding(), contentAlignment = Alignment.Center) {
        val wide = maxWidth >= 620.dp * LocalDensity.current.fontScale
        val gap = if (maxHeight < 490.dp) 12.dp else 24.dp
        Column(Modifier.widthIn(max = 790.dp).verticalScroll(rememberScrollState())
            .padding(horizontal = if (wide) 30.dp else 20.dp, vertical = gap),
            verticalArrangement = Arrangement.spacedBy(gap)) {
            Brand()
            Text("Choose your mode", style = type.headlineLarge, color = OnSurface,
                modifier = Modifier.semantics { heading() })
            if (wide) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppMode.entries.forEach { option ->
                        ModeChoice(option, Modifier.weight(1f).fillMaxHeight()) { choose(option) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppMode.entries.forEach { option ->
                        ModeChoice(option, Modifier.fillMaxWidth()) { choose(option) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp), tint = Muted)
                Text("Switch anytime in Settings. Your drivers and notes stay saved.", color = Muted, style = type.bodyMedium)
            }
        }
    }
}

@Composable
private fun ModeChoice(mode: AppMode, modifier: Modifier, choose: () -> Unit) {
    val simple = mode == AppMode.SIMPLE
    val recommended = mode == AppMode.ADVANCED
    val accent = if (recommended) Accent else OnSurface
    val shape = MaterialTheme.shapes.extraLarge
    Box(modifier.clip(shape).background(if (recommended) AccentDim else Panel)
        .border(1.dp, if (recommended) Accent.copy(alpha = .65f) else Line, shape)
        .clickable(role = Role.Button, onClick = choose)) {
        CircuitLines(accent, Modifier.align(Alignment.TopEnd).size(142.dp, 78.dp))
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (simple) Icons.Outlined.Explore else Icons.Outlined.Tune, null,
                    Modifier.size(40.dp).background(if (recommended) Accent else Surface, MaterialTheme.shapes.medium)
                        .padding(8.dp), tint = if (recommended) MaterialTheme.colorScheme.onPrimary else OnSurface)
                if (recommended) Text("Recommended", Modifier.padding(start = 10.dp), color = Accent, style = type.labelLarge)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mode.label, Modifier.weight(1f), style = type.headlineMedium, color = OnSurface)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = accent)
            }
            Text(if (simple) "New to downloading or using drivers? Get one suggestion and help at every step."
                else "Downloaded and used drivers before? Choose creators, compare builds and track games.",
                style = type.bodyLarge, color = Muted)
        }
    }
}

@Composable
internal fun CircuitLines(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 1.25.dp.toPx()
        for (i in 0..3) {
            val point = Offset(size.width * (.28f + i * .19f), size.height * (.23f + i * .17f))
            val bend = point + Offset(size.height * .24f, 0f)
            val tint = color.copy(alpha = .15f)
            drawCircle(tint, 2.8.dp.toPx(), point)
            drawLine(tint, point, bend, stroke)
            drawLine(tint, bend, bend + Offset(bend.y, -bend.y), stroke)
        }
    }
}

@Composable
internal fun ModeSetting(current: AppMode, select: (AppMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("App mode", Icons.Outlined.Tune)
        Row(Modifier.fillMaxWidth().background(Ink, MaterialTheme.shapes.medium).padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppMode.entries.forEach { mode ->
                val active = mode == current
                Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .background(if (active) AccentDim else Ink)
                    .selectable(active, role = Role.RadioButton) { if (!active) select(mode) }
                    .heightIn(min = 48.dp).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (active) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp).padding(end = 4.dp), tint = Accent)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(mode.label, style = type.titleSmall, color = if (active) Accent else Muted)
                        if (mode == AppMode.ADVANCED)
                            Text("Recommended", style = type.labelSmall, color = Accent)
                    }
                }
            }
        }
        Text(if (current == AppMode.SIMPLE) "Advanced adds the full catalog, game reports and creator controls."
            else "Simple guides you through one driver at a time. Switching keeps your files and settings.",
            color = Muted, style = type.bodySmall)
        HorizontalDivider(Modifier.padding(top = 6.dp), color = Line)
    }
}
