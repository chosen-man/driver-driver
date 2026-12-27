package com.ubercharged.driverdriver

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

// The preview canvas supplies the background and centers these illustrations at (0, 0).
private fun DrawScope.glint(x: Float, y: Float, r: Float) {
    drawPath(Path().apply {
        moveTo(x, y - r)
        quadraticTo(x, y, x + r * .8f, y)
        quadraticTo(x, y, x, y + r)
        quadraticTo(x, y, x - r * .8f, y)
        quadraticTo(x, y, x, y - r)
        close()
    }, Color.White)
}

internal fun DrawScope.swordArt() {
    val gold = Color(0xFFFFCE59)
    val shade = Color(0xFF072A41)
    for (side in listOf(-1f, 1f)) {
        for (i in 0..2) {
            val y = 11f - i * 8f
            val x = 14f + i * 1.5f
            drawPath(Path().apply {
                moveTo(side * x, y)
                quadraticTo(side * (x + 10f), y, side * (x + 14f), y - 10f)
                quadraticTo(side * (x + 4f), y - 9f, side * x, y)
                close()
            }, if (i == 1) Color(0xFFA7DD65) else Color(0xFF61C985))
        }
    }
    val shield = Path().apply {
        moveTo(0f, -21f)
        lineTo(18f, -14f)
        lineTo(17f, 1f)
        quadraticTo(16f, 13f, 0f, 21f)
        quadraticTo(-16f, 13f, -17f, 1f)
        lineTo(-18f, -14f)
        close()
    }
    drawPath(shield, Brush.horizontalGradient(listOf(Color(0xFF16988F), Color(0xFF064657)), -18f, 18f))
    drawPath(shield, gold, style = Stroke(2f))
    rotate(45f, Offset.Zero) {
        val blade = Path().apply {
            moveTo(0f, -33f)
            lineTo(4.5f, -23f)
            lineTo(4.5f, 12f)
            lineTo(-4.5f, 12f)
            lineTo(-4.5f, -23f)
            close()
        }
        drawPath(blade, shade, style = Stroke(2f))
        drawPath(blade, Color(0xFFF8FFFF))
        drawPath(Path().apply {
            moveTo(0f, -33f)
            lineTo(4.5f, -23f)
            lineTo(4.5f, 12f)
            lineTo(0f, 12f)
            close()
        }, Color(0xFF9AC4E4))
        drawRect(shade, Offset(-4f, 12f), Size(8f, 17f))
        drawRect(Color(0xFF4B76F4), Offset(-2.5f, 12f), Size(5f, 16f))
        for (y in 18..24 step 3) drawLine(Color(0xFF25449F), Offset(-3f, y + 1f), Offset(3f, y - 1f), 1.3f)
        drawRoundRect(gold, Offset(-12f, 10f), Size(24f, 5f), CornerRadius(2f))
        drawCircle(gold, 4.8f, Offset(0f, 12f))
        drawCircle(Color(0xFF2755BD), 2.4f, Offset(0f, 12f))
        drawCircle(gold, 3.8f, Offset(0f, 29f))
    }
    glint(-9f, -10f, 5f)
}

internal fun DrawScope.speedArt() {
    val cyan = Color(0xFF59DAFF)
    val center = Offset(9f, 0f)
    fun trail(x: Float, y: Float, width: Float, color: Color) {
        drawPath(Path().apply {
            moveTo(x, y)
            lineTo(7f, y - width)
            lineTo(2f, y + width)
            close()
        }, color)
    }
    trail(-26f, -13f, 2.3f, cyan)
    trail(-35f, -6f, 2.1f, Color.White)
    trail(-23f, 1f, 2.5f, cyan)
    trail(-35f, 8f, 2f, Color.White)
    trail(-24f, 15f, 1.6f, cyan)
    drawCircle(Color(0xFF0A399F), 17f, center)
    drawCircle(Color(0xFF803513), 17f, center + Offset(0f, 1.3f), style = Stroke(8f))
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFF4AE), Color(0xFFFFB60D),
        Color(0xFFE77D0A), Color(0xFFFFE24B)), -18f, 18f), 17f, center, style = Stroke(6.8f))
    drawArc(Color(0xFFFFFFD2), 195f, 98f, false, Offset(-10f, -19f), Size(38f, 38f), style = Stroke(1.7f))
    drawArc(Color(0xFFFFF394), 19f, 60f, false, Offset(-5f, -14f), Size(28f, 28f), style = Stroke(1.4f))
    glint(22f, -13f, 7f)
    glint(31f, -8f, 3f)
    glint(-6f, 11f, 3.5f)
}

internal fun DrawScope.pipeArt() {
    val ink = Color(0xFF10362E)
    val lime = Color(0xFFAEF34D)
    drawRect(Color(0xFF692D29), Offset(-29f, 14f), Size(58f, 11f))
    for (row in 0..1) {
        val y = 14f + 5.5f * row
        for (i in -2..2) {
            val x = i * 14f - row * 7f
            val left = maxOf(-28f, x)
            val right = minOf(28f, x + 12.5f)
            if (right <= left) continue
            drawRect(Color(0xFFE57037), Offset(left, y), Size(right - left, 4f))
            drawRect(Color(0xFFFFBC61), Offset(left, y), Size(right - left, 1.25f))
        }
    }
    fun pipe(radius: Float, y: Float, h: Float) {
        drawRect(ink, Offset(-radius, y), Size(radius * 2, h))
        val bands = Brush.horizontalGradient(0f to Color(0xFF288B4E), .23f to Color(0xFF6CDD37),
            .74f to Color(0xFF2FC344), 1f to Color(0xFF087444), startX = -radius, endX = radius)
        drawRect(bands, Offset(-radius + 1.5f, y + 1.5f), Size(radius * 2 - 3f, h - 3f))
        drawRect(lime, Offset(-radius + 4f, y + 1.5f), Size(3f, h - 3f))
    }
    pipe(13f, -1f, 15f)
    pipe(16f, -9f, 11f)
    drawLine(Color(0xFF83D054), Offset(0f, -10f), Offset(0f, -16f), 3f)
    drawPath(Path().apply {
        moveTo(0f, -14f)
        quadraticTo(-11f, -12f, -15f, -22f)
        quadraticTo(-2f, -24f, 0f, -14f)
    }, lime)
    drawPath(Path().apply {
        moveTo(0f, -14f)
        quadraticTo(1f, -25f, 14f, -25f)
        quadraticTo(12f, -12f, 0f, -14f)
    }, Color(0xFF6BDF6A))
    glint(23f, -6f, 4.5f)
    glint(-23f, 3f, 3f)
}

internal fun DrawScope.brickArt() {
    val plastic = Color(0xFFFFF4D6)
    val ink = Color(0xFF363542)
    rotate(-9f, Offset.Zero) {
        drawRoundRect(Color(0xFF8F8276), Offset(-17f, -21f), Size(34f, 45f), CornerRadius(4.5f))
        drawRoundRect(plastic, Offset(-17f, -23f), Size(34f, 45f), CornerRadius(4.5f))
        drawRoundRect(ink, Offset(-14f, -19f), Size(28f, 21f), CornerRadius(2.5f))
        drawCircle(Color(0xFFF45D54), 1f, Offset(-12f, -11f))
        drawRect(Color(0xFFA7C663), Offset(-9f, -17f), Size(19f, 16f))
        val blocks = Color(0xFF365333)
        listOf("001110", "000100", "000000", "100011", "110111").forEachIndexed { y, row ->
            row.forEachIndexed { x, bit ->
                if (bit == '1') drawRect(blocks, Offset(x * 3f - 8f, y * 3f - 16f), Size(2.55f, 2.55f))
            }
        }
        drawRect(ink, Offset(-14f, 8f), Size(10f, 3.5f))
        drawRect(ink, Offset(-10.75f, 4.75f), Size(3.5f, 10f))
        for (center in listOf(Offset(5f, 11f), Offset(11f, 8f))) {
            drawCircle(Color(0xFF962344), 2.8f, center)
            drawCircle(Color(0xFFE45872), .9f, center + Offset(-.6f, -.9f))
        }
        for (x in -5..1 step 6) drawLine(Color(0xFF887E7D), Offset(x.toFloat(), 18f),
            Offset(x + 3f, 17f), 1.6f, StrokeCap.Round)
    }
}
