package com.ubercharged.driverdriver

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FieldBackground(modifier: Modifier, rail: Boolean) {
    val shade = Color(0xFF090B07)
    Box(modifier.background(shade)) {
        Image(painterResource(if (rail) R.drawable.field_valley else R.drawable.field_jungle),
            null,Modifier.matchParentSize(),contentScale=ContentScale.Crop,
            alignment=if(rail) androidx.compose.ui.BiasAlignment(-.55f,-.45f) else Alignment.TopCenter)
        val gradient = if (rail) androidx.compose.ui.graphics.Brush.horizontalGradient(
            0f to Color.Transparent, .19f to Color.Transparent, .31f to shade.copy(alpha=.73f),
            .6f to shade.copy(alpha=.56f), 1f to shade.copy(alpha=.32f)
        ) else androidx.compose.ui.graphics.Brush.verticalGradient(
            0f to shade.copy(alpha=.1f),.18f to shade.copy(alpha=.2f),.30f to shade.copy(alpha=.84f),1f to shade.copy(alpha=.9f)
        )
        Box(Modifier.matchParentSize().background(gradient))
    }
}

@Composable
fun FieldPatch() {
    Box(Modifier.size(44.dp).clip(CutCornerShape(7.dp)).background(Color(0xFF10160F)), contentAlignment=Alignment.Center) {
        Icon(painterResource(R.drawable.driver_mark), null, Modifier.size(37.dp), tint=Color(0xFFF9E9B2))
        Canvas(Modifier.matchParentSize()) {
            drawLine(Color(0xFFCA3928), Offset(0f, 11.dp.toPx()), Offset(size.width, 6.dp.toPx()), 4.dp.toPx())
            drawLine(Color(0xFFBBAE7D),Offset(5.dp.toPx(),size.height-5.dp.toPx()), Offset(size.width-5.dp.toPx(),size.height-5.dp.toPx()),
                1.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),2.dp.toPx())))
        }
        Image(painterResource(R.drawable.rambo_bullet_impact),null,Modifier.align(Alignment.BottomEnd).size(17.dp))
    }
}

@Composable
fun FieldPoster(modifier: Modifier, compact: Boolean, pins: Int, onPins: () -> Unit) {
    Box(modifier,contentAlignment=if(compact) Alignment.BottomStart else Alignment.BottomCenter) {
        TextButton(onClick=onPins, modifier=Modifier.padding(8.dp).background(Color(0xB5090B07),CutCornerShape(5.dp))) {
            Text(if (pins == 0) stringResource(R.string.loadout).uppercase() + "  ›"
                else "★  " + stringResource(R.string.pins).uppercase() + "  /  " + pins.toString().padStart(2, '0'),
                color=Color(0xFFFFE9C5),fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,letterSpacing=1.sp,fontSize=12.sp)
        }
    }
}
