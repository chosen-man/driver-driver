package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
private fun ArchiveArt() {
    val ink = Accent
    val fill = AccentDim
    val card = Panel
    Canvas(Modifier.size(116.dp, 100.dp)) {
        val u = size.width / 116f
        fun point(x: Int, y: Int) = Offset(x * u, y * u)
        val frame = Stroke(2.4f * u)
        val radius = CornerRadius(8f * u)
        drawRoundRect(ink, point(12, 29), Size(92f * u, 58f * u), radius)
        drawRoundRect(fill, point(22, 10), Size(62f * u, 50f * u), radius)
        drawRoundRect(ink, point(22, 10), Size(62f * u, 50f * u), radius, frame)
        drawRoundRect(card, point(32, 21), Size(62f * u, 44f * u), radius)
        drawRoundRect(ink, point(32, 21), Size(62f * u, 44f * u), radius, frame)
        val folder = Path().apply {
            moveTo(11f * u, 41f * u)
            lineTo(42f * u, 41f * u)
            lineTo(53f * u, 51f * u)
            lineTo(109f * u, 51f * u)
            lineTo(103f * u, 87f * u)
            lineTo(14f * u, 87f * u)
            close()
        }
        drawPath(folder, fill)
        drawPath(folder, ink, style = frame)
        for (i in 0..2) drawLine(ink, point(68 + i * 9, 74), point(74 + i * 9, 64), 4f * u)
        drawLine(ink, point(43, 33), point(81, 33), 3f * u)
        drawLine(ink, point(55, 40), point(76, 40), 2f * u)
    }
}

@Composable
internal fun EmptyLibrary(browse: () -> Unit, restore: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.extraLarge).padding(22.dp),
        contentAlignment = Alignment.Center) {
        val body = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.your_library), style = type.headlineMedium, color = OnSurface,
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.empty_library),
                    style = type.bodyLarge, color = Muted)
                FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(modifier = Modifier.focusOutline(), onClick = browse, shape = MaterialTheme.shapes.medium) {
                        Text(stringResource(R.string.browse_drivers))
                    }
                    ToolButton(stringResource(R.string.import_library), Icons.Outlined.Restore, action = restore)
                }
            }
        }
        if (maxWidth >= 550.dp * LocalDensity.current.fontScale) {
            Row(Modifier.widthIn(max = 744.dp), horizontalArrangement = Arrangement.spacedBy(34.dp),
                verticalAlignment = Alignment.CenterVertically) { ArchiveArt(); body() }
        } else Column(verticalArrangement = Arrangement.spacedBy(22.dp)) { ArchiveArt(); body() }
    }
}
