package com.ubercharged.driverdriver

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// The strip above the content is always visible, even over a full release list.
internal fun DrawScope.retroTrim(style: ConsoleTheme) {
    val w = size.width
    val h = size.height
    val mid = w / 2
    when (style) {
        ConsoleTheme.CARTRIDGE -> {
            val red = Color(0xFFFA354C)
            val blue = Color(0xFF00BED5)
            drawRect(Color(0xFF151C24))
            val stroke = h * .55f
            drawLine(blue, Offset(0f, h / 2), Offset(mid - h * 2.2f, h / 2), stroke)
            drawLine(red, Offset(mid + h * 2.2f, h / 2), Offset(w, h / 2), stroke)
            drawLine(blue, Offset(mid - h * 1.5f, h / 2), Offset(mid - h * .8f, h / 2), h * .19f)
            drawLine(red, Offset(mid + h * 1.5f, h / 2), Offset(mid + h * .8f, h / 2), h * .19f)
            drawLine(red, Offset(mid + h * 1.15f, h * .15f), Offset(mid + h * 1.15f, h * .85f), h * .19f)
        }
        ConsoleTheme.MEMORY -> {
            drawRect(Color(0xFF10225B))
            val edge = h * .115f
            val start = mid - 2.5f * h
            for (side in listOf(-1, 1)) {
                drawLine(Color(0xFF548CFF), Offset(mid + side * h * 3.7f, h / 2), Offset(mid + side * w / 2, h / 2), edge)
            }
            drawPath(Path().apply {
                moveTo(start, h * .14f)
                lineTo(start - h * .39f, h * .81f)
                lineTo(start + h * .39f, h * .81f)
                close()
            }, Color(0xFF69FBCE), style = Stroke(edge))
            drawCircle(Color(0xFFFF736E), h * .34f, Offset(mid - h * .84f, h / 2), style = Stroke(edge))
            val x = mid + h * .84f
            for (dy in listOf(-.34f, .34f)) drawLine(Color(0xFF82C4FF),
                Offset(x - h * .34f, h * (.5f - dy)), Offset(x + h * .34f, h * (.5f + dy)), edge)
            drawRect(Color(0xFFFF9CDD), Offset(mid + h * 2.19f, h * .18f), Size(h * .64f, h * .64f), style = Stroke(edge))
        }
        ConsoleTheme.RING -> {
            val green = Color(0xFF86F455)
            drawRect(Color(0xFF06170F))
            for (side in listOf(-1, 1)) {
                drawLine(Color(0xFF329945), Offset(mid + side * h * 1.3f, h / 2), Offset(mid + side * w / 2, h / 2), h * .14f)
            }
            for (i in 0..3) drawArc(green, i * 90f + 9f, 72f, false,
                Offset(mid - h * .38f, h * .12f), Size(h * .76f, h * .76f), style = Stroke(h * .14f))
            drawCircle(green, h * .11f, Offset(mid, h / 2))
        }
        ConsoleTheme.SWORD -> {
            val gold = Color(0xFFEABF63)
            drawRect(Color(0xFF0A453B))
            drawLine(gold, Offset(0f, h / 2), Offset(w, h / 2), h * .09f)
            for (i in -3..3) {
                val x = mid + i * h * 1.3f
                val r = if (i == 0) h * .48f else h * .28f
                val lozenge = diamond(x, h / 2, r)
                drawPath(lozenge, if (i == 0) Color(0xFF67FABB) else Color(0xFF0A453B))
                drawPath(lozenge, gold, style = Stroke(h * .11f))
            }
        }
        ConsoleTheme.PIPE -> {
            drawRect(Color(0xFF6B2D25))
            val width = h * 1.8f
            for (row in 0..1) for (i in -1..(w / width).toInt()) {
                val p = Offset((i + row * .5f) * width, row * h / 2)
                drawRect(Color(0xFFD76533), p, Size(width - h * .10f, h * .42f))
                drawRect(Color(0xFFFFBE63), p, Size(width - h * .10f, h * .09f))
            }
            drawRect(Color(0xFF217A30), size = Size(w, h * .16f))
            drawRect(Color(0xFF8DDA35), size = Size(w, h * .09f))
        }
        ConsoleTheme.SPEED -> {
            drawRect(Color(0xFF003DC4))
            for (row in 0..1) for (i in 0..(w / h).toInt()) {
                drawRect(Color(0xFF137DF5), Offset((i + row * .5f) * h, row * h / 2), Size(h / 2, h / 2))
            }
            for (i in -1..1) drawCircle(Color(0xFFFFD423), h * .335f, Offset(mid + i * h * 1.28f, h / 2), style = Stroke(h * .16f))
        }
        ConsoleTheme.BRICK -> {
            drawRect(Color(0xFF44404D))
            for (i in 0..1) {
                val y = h * if (i == 0) .33f else .67f
                drawLine(if (i == 0) Color(0xFFE75A92) else Color(0xFF9799F7), Offset(0f, y), Offset(w, y), h * .13f)
            }
            drawRect(Color(0xFF44404D), Offset(w - 6 * h, 0f), Size(4 * h, h))
            for (i in 0..3) drawRect(Color(0xFFCEE86F), Offset(w - (5.4f - i * .75f) * h, h * .22f), Size(h * .53f, h * .53f))
        }
        ConsoleTheme.CLASSIC -> Unit
    }
}

private fun diamond(x: Float, y: Float, r: Float) = Path().apply {
    moveTo(x, y - r)
    lineTo(x + r, y)
    lineTo(x, y + r)
    lineTo(x - r, y)
    close()
}

internal fun DrawScope.retroBackdrop(style: ConsoleTheme, primary: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    when (style) {
        ConsoleTheme.SWORD -> {
            val side = 70.dp.toPx()
            val line = Stroke(1.dp.toPx())
            for (row in 0..(h / side).toInt() + 1) for (col in 0..(w / side).toInt() + 1) {
                val x = col * side
                val y = row * side
                drawPath(diamond(x, y, side / 2), primary.copy(.08f), style = line)
                drawPath(diamond(x, y, side / 11), secondary.copy(.14f))
            }
        }
        ConsoleTheme.PIPE -> {
            val pixel = 8.dp.toPx()
            for (i in 0..(w / (22 * pixel)).toInt()) for (j in 0..(h / (15 * pixel)).toInt()) {
                val x = (i * 22 + j % 2 * 9 - 4) * pixel
                val y = (j * 15 + i % 2 * 5 + 2) * pixel
                for (k in 0..2) drawRect(Color.White.copy(.12f), Offset(x - k * pixel * 2, y + k * pixel),
                    Size((4 + k * 4) * pixel, pixel))
            }
        }
        ConsoleTheme.SPEED -> {
            val step = 32.dp.toPx()
            for (i in 0..(h / step).toInt()) {
                val y = i * step
                drawLine(primary.copy(.065f), Offset(-w * .1f, y), Offset(w, y - step * 4), step * .14f)
            }
            for (i in 0..3) drawCircle(secondary.copy(.14f), step, Offset(w - step * (1 + 2.6f * i), h * .32f), style = Stroke(step * .17f))
        }
        ConsoleTheme.BRICK -> {
            val grid = 7.dp.toPx()
            val line = secondary.copy(.07f)
            for (i in 0..(w / grid).toInt()) drawLine(line, Offset(i * grid, 0f), Offset(i * grid, h))
            for (i in 0..(h / grid).toInt()) drawLine(line, Offset(0f, i * grid), Offset(w, i * grid))
        }
        else -> Unit
    }
}
