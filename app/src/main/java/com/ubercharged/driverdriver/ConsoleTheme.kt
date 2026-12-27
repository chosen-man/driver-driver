package com.ubercharged.driverdriver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

enum class ConsoleTheme(val label: String) {
    CLASSIC("Classic"), CARTRIDGE("Switch It Up"), MEMORY("PlayStaysOn"), RING("X in a Box"),
    SWORD("Boy with Sword"), PIPE("Super Pipe Bros."), SPEED("Blue Blur"), BRICK("Game Brick")
}

internal val LocalConsole = staticCompositionLocalOf { ConsoleTheme.CLASSIC }

internal data class ConsolePalette(
    val key: Color, val secondary: Color, val background: Color, val surface: Color,
    val raised: Color, val text: Color, val muted: Color,
)

internal fun ConsoleTheme.palette(dark: Boolean): ConsolePalette? {
    fun tone(day: Long, night: Long) = Color(if (dark) night else day)
    return when (this) {
        ConsoleTheme.CLASSIC -> null
        ConsoleTheme.SWORD -> ConsolePalette(
            tone(0xFF005443, 0xFFFFD474), tone(0xFF754704, 0xFF71E7BF),
            tone(0xFFF2EFD6, 0xFF061C1B), tone(0xFFFFFCEF, 0xFF0D2A26),
            tone(0xFFEBE7D1, 0xFF183834), tone(0xFF143529, 0xFFFFF9DD), tone(0xFF465843, 0xFFBDD2BC),
        )
        ConsoleTheme.PIPE -> ConsolePalette(
            tone(0xFFAB1728, 0xFFFF9092), tone(0xFF166023, 0xFF98EB63),
            tone(0xFFD7F1FF, 0xFF0C1741), tone(0xFFFFFDF5, 0xFF162549),
            tone(0xFFE3EDF6, 0xFF22365A), tone(0xFF151B3D, 0xFFFFF9E9), tone(0xFF46546D, 0xFFC1D0DF),
        )
        ConsoleTheme.SPEED -> ConsolePalette(
            tone(0xFF1032AB, 0xFFFFDE42), tone(0xFF7A4300, 0xFF65DEFF),
            tone(0xFFD4F1FF, 0xFF04105A), tone(0xFFF9FFFF, 0xFF0D2274),
            tone(0xFFDAE9FF, 0xFF17368B), tone(0xFF06154D, 0xFFF7FDFF), tone(0xFF354E70, 0xFFBED4FF),
        )
        ConsoleTheme.BRICK -> ConsolePalette(
            tone(0xFF80133E, 0xFFFF8DB3), tone(0xFF344E14, 0xFFCEE86F),
            tone(0xFFD6E2B3, 0xFF101A0B), tone(0xFFF6F6E6, 0xFF202D16),
            tone(0xFFE2EBC6, 0xFF303C23), tone(0xFF1D2B14, 0xFFE8FFAC), tone(0xFF394F30, 0xFFC9DA99),
        )
        ConsoleTheme.CARTRIDGE -> ConsolePalette(
            tone(0xFFA51324, 0xFFFF8583), tone(0xFF00606D, 0xFF51DDE8),
            tone(0xFFFFF5E8, 0xFF191319), tone(0xFFFFFCF7, 0xFF261D23),
            tone(0xFFF5E8DC, 0xFF34252C), tone(0xFF2A1C23, 0xFFFFF7E9), tone(0xFF66515B, 0xFFC8BAC0),
        )
        ConsoleTheme.MEMORY -> ConsolePalette(
            tone(0xFF1942B3, 0xFF89B9FF), tone(0xFF006064, 0xFF53E3D6),
            tone(0xFFEBF1FF, 0xFF080F27), tone(0xFFFCFDFF, 0xFF121D3C),
            tone(0xFFE2EBFC, 0xFF1F2C50), tone(0xFF101F44, 0xFFF0F5FF), tone(0xFF485875, 0xFFB6C7EB),
        )
        ConsoleTheme.RING -> ConsolePalette(
            tone(0xFF12602D, 0xFF74F660), tone(0xFF006547, 0xFF3CE5B1),
            tone(0xFFECF4ED, 0xFF080E0D), tone(0xFFFCFFFB, 0xFF131E1C),
            tone(0xFFE3EEE7, 0xFF1D2D2A), tone(0xFF11211A, 0xFFEEFFF4), tone(0xFF465F54, 0xFFABC7BD),
        )
    }
}

private val cartridgeCorners = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(7.dp), medium = RoundedCornerShape(9.dp),
    large = RoundedCornerShape(12.dp), extraLarge = RoundedCornerShape(18.dp),
)
private val memoryCorners = Shapes(
    extraSmall = CutCornerShape(topEnd = 4.dp), small = CutCornerShape(topEnd = 6.dp),
    medium = CutCornerShape(topEnd = 9.dp), large = CutCornerShape(topEnd = 12.dp),
    extraLarge = CutCornerShape(topEnd = 16.dp),
)
private val ringCorners = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(30.dp),
)

internal val ConsoleTheme.corners: Shapes? get() = when (this) {
    ConsoleTheme.CLASSIC -> null
    ConsoleTheme.CARTRIDGE -> cartridgeCorners
    ConsoleTheme.MEMORY -> memoryCorners
    ConsoleTheme.RING -> ringCorners
    ConsoleTheme.SWORD -> Shapes(CutCornerShape(3.dp), CutCornerShape(5.dp), CutCornerShape(7.dp),
        CutCornerShape(9.dp), CutCornerShape(12.dp))
    ConsoleTheme.SPEED -> Shapes(RoundedCornerShape(6.dp), RoundedCornerShape(12.dp), RoundedCornerShape(18.dp),
        RoundedCornerShape(topStart = 26.dp, bottomEnd = 26.dp), RoundedCornerShape(22.dp))
    ConsoleTheme.PIPE -> Shapes(RoundedCornerShape(1.dp), RoundedCornerShape(3.dp), RoundedCornerShape(4.dp),
        RoundedCornerShape(6.dp), RoundedCornerShape(8.dp))
    ConsoleTheme.BRICK -> Shapes(RoundedCornerShape(2.dp), RoundedCornerShape(5.dp), RoundedCornerShape(6.dp),
        RoundedCornerShape(8.dp, 8.dp, 26.dp, 8.dp), RoundedCornerShape(12.dp, 12.dp, 32.dp, 12.dp))
}

// The illustration sits below the scrollable content. Keep pure black unlit.
@Composable
internal fun ConsoleBackground() {
    val style = LocalConsole.current
    val ink = Ink
    if (style == ConsoleTheme.CLASSIC || ink == Color.Black) {
        Box(Modifier.fillMaxSize().background(ink))
        return
    }
    val primary = Accent
    val second = MaterialTheme.colorScheme.secondary
    Canvas(Modifier.fillMaxSize().background(ink)) {
        val w = size.width
        val h = size.height
        when (style) {
            ConsoleTheme.CARTRIDGE -> {
                val block = 18.dp.toPx()
                for (i in 0 until 9) for (j in 0 until 9 - i) {
                    if ((i + j) % 2 == 0) {
                        drawRect(primary.copy(.065f), Offset(w - (i + 1) * block, h - (j + 1) * block), Size(block, block))
                        drawRect(second.copy(.045f), Offset(i * block, j * block), Size(block, block))
                    }
                }
            }
            ConsoleTheme.MEMORY -> {
                for (i in 0..6) {
                    val x = w * (.28f + i * .14f)
                    val ribbon = Path().apply {
                        moveTo(x, 0f)
                        lineTo(x - h * .85f, h)
                        lineTo(x - h * .70f, h)
                        close()
                    }
                    drawPath(ribbon, (if (i % 3 == 0) second else primary).copy(.052f))
                }
            }
            ConsoleTheme.RING -> {
                val center = Offset(w * .9f, h * .89f)
                val radius = size.minDimension * .82f
                drawRect(Brush.radialGradient(listOf(second.copy(.09f), Color.Transparent), center, radius))
                for (i in 1..5) {
                    drawCircle(primary.copy(.07f), radius * i / 5f, center, style = Stroke(if (i == 3) 5.dp.toPx() else 1.dp.toPx()))
                }
            }
            ConsoleTheme.SWORD, ConsoleTheme.PIPE, ConsoleTheme.BRICK, ConsoleTheme.SPEED ->
                retroBackdrop(style, primary, second)
            ConsoleTheme.CLASSIC -> Unit
        }
    }
}

@Composable
internal fun ConsoleHeaderStripe() {
    val style = LocalConsole.current
    if (style == ConsoleTheme.CLASSIC) HorizontalDivider(color = Line)
    else Canvas(Modifier.fillMaxWidth().height(13.dp)) { retroTrim(style) }
}

@Composable
internal fun ConsoleChoices(active: ConsoleTheme?, choose: (ConsoleTheme) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val font = LocalDensity.current.fontScale
        val columns = when {
            maxWidth >= 496.dp * font -> 4
            maxWidth >= 244.dp * font -> 2
            else -> 1
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ConsoleTheme.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { style ->
                        val selected = style == active
                        Column(Modifier.weight(1f).clip(shape)
                            .selectable(selected, role = Role.RadioButton) { choose(style) },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(68.dp).clip(shape)
                                .border(if (selected) 2.dp else 1.dp, if (selected) Accent else Line, shape)) {
                                ConsoleArt(style)
                                if (selected) Icon(Icons.Outlined.Check, null, Modifier.align(Alignment.TopEnd)
                                    .padding(5.dp).size(19.dp).background(Accent, CircleShape).padding(2.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary)
                            }
                            Text(style.label, Modifier.padding(top = 6.dp), style = type.labelLarge,
                                color = if (selected) Accent else OnSurface, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConsoleArt(style: ConsoleTheme, badge: Boolean = false) {
    if (style == ConsoleTheme.CLASSIC) {
        Box(Modifier.fillMaxSize().background(Color(0xFF191F27)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.driver_mark), null, Modifier.size(45.dp), tint = Color(0xFFB0F565))
        }
        return
    }
    Canvas(Modifier.fillMaxSize()) {
        val gradient = when (style) {
            ConsoleTheme.CARTRIDGE -> listOf(Color(0xFF720E26), Color(0xFFD7273C))
            ConsoleTheme.MEMORY -> listOf(Color(0xFF081843), Color(0xFF284DE8))
            ConsoleTheme.SWORD -> listOf(Color(0xFF012826), Color(0xFF087654))
            ConsoleTheme.PIPE -> listOf(Color(0xFF1045C4), Color(0xFF69C9FF))
            ConsoleTheme.SPEED -> listOf(Color(0xFF020453), Color(0xFF005AF7))
            ConsoleTheme.BRICK -> listOf(Color(0xFF37422A), Color(0xFF9DB553))
            else -> listOf(Color(0xFF04100C), Color(0xFF1A5133))
        }
        drawRect(Brush.linearGradient(gradient))
        // Center a compact, fixed-aspect illustration as preview tiles change width.
        val unit = minOf(size.width / (if (badge) 78f else 90f), size.height / 64f)
        translate(center.x, center.y) {
            scale(unit, pivot = Offset.Zero) {
                when (style) {
                    ConsoleTheme.CARTRIDGE -> joyArt()
                    ConsoleTheme.MEMORY -> saveArt()
                    ConsoleTheme.RING -> ringArt()
                    ConsoleTheme.SWORD -> swordArt()
                    ConsoleTheme.PIPE -> pipeArt()
                    ConsoleTheme.BRICK -> brickArt()
                    ConsoleTheme.SPEED -> speedArt()
                    ConsoleTheme.CLASSIC -> Unit
                }
            }
        }
    }
}

private fun DrawScope.joyArt() {
    val paper = Color(0xFFFFEFD4)
    val ink = Color(0xFF291E2B)
    drawRoundRect(ink, Offset(-33f, -17f), Size(66f, 34f), CornerRadius(8f))
    drawRoundRect(Color(0xFF16D3E4), Offset(-32f, -16f), Size(17f, 32f), CornerRadius(7f))
    drawRoundRect(Color(0xFFFF6065), Offset(15f, -16f), Size(17f, 32f), CornerRadius(7f))
    drawRect(paper, Offset(-17f, -12f), Size(34f, 24f))
    drawRect(ink, Offset(-30f, -7f), Size(11f, 3f))
    drawRect(ink, Offset(-26f, -11f), Size(3f, 11f))
    drawCircle(ink, 3.5f, Offset(-24.5f, 8f))
    drawCircle(ink, 3.5f, Offset(23.5f, -7f))
    drawCircle(ink, 2f, Offset(21f, 7f))
    drawCircle(ink, 2f, Offset(26f, 4f))
    listOf("0110110", "1111111", "0111110", "0011100", "0001000").forEachIndexed { y, row ->
        row.forEachIndexed { x, bit ->
            if (bit == '1') drawRect(Color(0xFFDD2034), Offset(x * 3f - 10.5f, y * 3f - 7.5f), Size(3f, 3f))
        }
    }
}

private fun DrawScope.saveArt() {
    val shell = Color(0xFFDFE5F0)
    val ink = Color(0xFF19233E)
    val gray = Color(0xFFB4BFD6)
    for (side in listOf(-1f, 1f)) {
        val x = side * 19f
        drawRoundRect(ink, Offset(x - 9f, -19f), Size(18f, 12f), CornerRadius(4f))
        drawLine(gray, Offset(x, -1f), Offset(side * 27f, 17f), 14f, cap = StrokeCap.Round)
        drawLine(shell, Offset(x, -1f), Offset(side * 27f, 15f), 14f, cap = StrokeCap.Round)
    }
    drawRect(shell, Offset(-20f, -12f), Size(40f, 18f))
    for (side in listOf(-1f, 1f)) {
        val center = Offset(side * 20f, -3f)
        drawCircle(shell, 14f, center)
        drawCircle(if (side > 0) ink else gray, 11.7f, center)
        drawCircle(gray, 8.5f, Offset(side * 10f, 9f))
        drawCircle(ink, 6.3f, Offset(side * 10f, 9f))
        drawCircle(Color(0xFF344362), 4.8f, Offset(side * 10f, 8f))
        drawRoundRect(ink, Offset(side * 4f - 2f, -4f), Size(4f, 2f), CornerRadius(1f))
    }
    drawRect(ink, Offset(-28f, -5.5f), Size(16f, 5f))
    drawRect(ink, Offset(-22.5f, -11f), Size(5f, 16f))
    val edge = Stroke(1.5f)
    drawCircle(Color(0xFFFF736E), 2.5f, Offset(26.5f, -3f), style = edge)
    drawRect(Color(0xFFFF9CDD), Offset(11.6f, -5.2f), Size(4.4f, 4.4f), style = edge)
    for (dy in listOf(-2.4f, 2.4f)) drawLine(Color(0xFF77B9FF), Offset(17.6f, 3.5f - dy), Offset(22.4f, 3.5f + dy), 1.7f)
    drawPath(Path().apply { moveTo(20f, -12f); lineTo(17.4f, -7.1f); lineTo(22.6f, -7.1f); close() },
        Color(0xFF69FBCE), style = edge)
}

private fun DrawScope.ringArt() {
    val green = Color(0xFF82FF6E)
    drawCircle(Brush.radialGradient(listOf(Color(0xFF4AF753).copy(.65f), Color.Transparent), Offset.Zero, 35f), 35f, Offset.Zero)
    drawCircle(Color(0xFF0D2922), 20f, Offset.Zero)
    for (i in 0..3) drawArc(green, 4f + i * 90f, 82f, false, Offset(-21f, -21f), Size(42f, 42f), style = Stroke(4f))
    drawCircle(Color(0xFF3F8765), 14f, Offset.Zero, style = Stroke(1f))
    drawCircle(Color(0xFFDAFFD8), 4f, Offset.Zero)
}
