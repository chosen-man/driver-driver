package com.ubercharged.driverdriver

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.common.BitMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DEVELOPER_NAME = "Josh"

private enum class SupportPage { THANKS, TIP_QR, PROFILE }

@Composable
internal fun TipJar(onDismiss: () -> Unit) {
    val checkout = remember { SupportLink.from(BuildConfig.DONATION_URL) }
    var page by rememberSaveable { mutableStateOf(SupportPage.THANKS) }
    val back = { if (page == SupportPage.THANKS) onDismiss() else page = SupportPage.THANKS }
    val profile = page == SupportPage.PROFILE
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.safeDrawingPadding().padding(12.dp)) {
            val compact = maxWidth < 380.dp * LocalDensity.current.fontScale
            val short = maxHeight < 370.dp
            Card(Modifier.widthIn(max = if (profile) 640.dp else 572.dp).fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Panel, contentColor = OnSurface)) {
                Row(Modifier.fillMaxWidth().padding(start = if (page == SupportPage.THANKS) 18.dp else 6.dp,
                    end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (page == SupportPage.THANKS) CoffeeMark()
                    else IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to thank-you note")
                    }
                    val title = when (page) {
                        SupportPage.THANKS -> "Thanks for using Driver Driver"
                        SupportPage.TIP_QR -> "Tip via ${checkout?.provider.orEmpty()}"
                        SupportPage.PROFILE -> "Chosen Man Studio"
                    }
                    Text(title, Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
                        style = if (compact) type.titleLarge else type.headlineSmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, "Close", tint = Muted)
                    }
                }
                key(page) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = if (compact) 16.dp else 22.dp, vertical = if (short) 8.dp else 16.dp)) {
                        if (page == SupportPage.THANKS) {
                            TipNote(checkout, { page = SupportPage.PROFILE }, { page = SupportPage.TIP_QR })
                        } else {
                            val link = if (profile) SupportLink.linkedIn else checkout
                            if (link != null) LinkCard(link, profile)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TipNote(checkout: SupportLink?, profile: () -> Unit, onTip: () -> Unit) {
    val context = LocalContext.current
    Text("I built this to spend less time hunting down drivers on GitHub and more time playing. " +
        "It’s been great seeing other people get some use out of it too. I really appreciate all the feedback.",
        style = type.bodyLarge)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(AccentDim)
        .clickable(role = Role.Button, onClickLabel = "View business card", onClick = profile)
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(DEVELOPER_NAME, style = type.titleMedium)
            Text("Chosen Man Studio", style = type.bodySmall, color = Muted)
        }
        Icon(Icons.Outlined.Badge, "LinkedIn business card", tint = Accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Accent)
    }
    Spacer(Modifier.height(12.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ToolButton("Star on GitHub", Icons.Outlined.StarOutline) { context.openProjectOnGitHub() }
        if (checkout != null) ToolButton("Leave a tip", Icons.Outlined.Coffee, action = onTip)
    }
    Text(if (checkout == null) "Tipping is unavailable in this build." else "Tips are optional. Every feature is free.",
        Modifier.fillMaxWidth().padding(top = 2.dp), color = Muted, textAlign = TextAlign.Center, style = type.bodySmall)
}

@Composable
private fun LinkCard(link: SupportLink, profile: Boolean) {
    val context = LocalContext.current
    val code by produceState<BitMatrix?>(null, link) {
        value = withContext(Dispatchers.Default) { link.qr() }
    }
    val actions = @Composable {
        Column {
            if (profile) {
                BusinessCard()
            } else {
                Text("Thank you, genuinely.", style = type.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text("I built Driver Driver to make my own life a little easier. Hearing that it’s helped someone else get back to playing is the best part. " +
                    "The fact you’d even think of buying me a coffee means a lot.\n\nCheers, Josh",
                    style = type.bodyMedium, color = Muted)
                Spacer(Modifier.height(12.dp))
                FlowRow(verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { context.openWebLink(link.url) },
                        modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) {
                        Text("Open ${link.provider}", modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(17.dp))
                    }
                    CopyLink(link, "Copy tip link")
                }
            }
        }
    }
    val qr = @Composable {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            code?.let { PhoneCode(it, link.provider) }
            if (profile) {
                Spacer(Modifier.height(4.dp))
                CopyLink(link, "Copy profile link")
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 440.dp * LocalDensity.current.fontScale) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f)) { actions() }
                qr()
            }
        } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            actions()
            qr()
        }
    }
    if (profile) {
        FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            ToolButton("chosenman.studio", Icons.Outlined.Language) { context.openWebLink(STUDIO_URL) }
            Text("Scan with LinkedIn signed in to connect.", color = Muted, style = type.bodySmall)
        }
    }
}

@Composable
private fun BusinessCard() {
    // Keep the card readable at larger font sizes and independent of LinkedIn.
    Box(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
        .background(Color(0xFF111111)).semantics(mergeDescendants = true) {}) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val line = Stroke(1.dp.toPx())
            for (i in 1..17) {
                val r = i / 14f
                val x = w * (.37f + r * .09f)
                val y = h * .40f
                val dx = w * r * .62f
                val dy = h * r * .59f
                val path = Path().apply {
                    moveTo(x - dx, y)
                    cubicTo(x - dx, y - dy * .7f, x - dx * .18f, y - dy * .74f, x + dx * .13f, y - dy)
                    cubicTo(x + dx * .79f, y - dy * 1.36f, x + dx * .54f, y - dy * .28f, x + dx, y + dy * .16f)
                    cubicTo(x + dx * 1.40f, y + dy * .78f, x + dx * .47f, y + dy * 1.10f, x, y + dy * .76f)
                    cubicTo(x - dx * .44f, y + dy * .53f, x - dx, y + dy * .91f, x - dx, y)
                    close()
                }
                drawPath(path, Color(0xFF292929), style = line)
            }
        }
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Icon(painterResource(R.drawable.driver_mark), null, Modifier.size(35.dp), tint = Color.White)
            Spacer(Modifier.height(24.dp))
            Text(DEVELOPER_NAME, color = Color.White, style = type.headlineLarge.copy(fontFamily = FontFamily.Monospace))
            Spacer(Modifier.height(6.dp))
            Text("Former – Army Intelligence | NSA Embed & Liaison | CIA\u00a0Officer", color = Color.White, style = type.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("Washington DC–Baltimore Area", color = Color(0xFFD0D0D0), style = type.bodySmall)
        }
    }
}

@Composable
private fun CopyLink(link: SupportLink, label: String) {
    val context = LocalContext.current
    ToolButton(label, Icons.Outlined.ContentCopy) {
        try {
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(link.provider, link.url))
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, "Can’t copy the link. Try scanning the code instead.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun PhoneCode(code: BitMatrix, label: String) {
    Column(Modifier.width(158.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(132.dp).clip(MaterialTheme.shapes.small).background(Color.White)) {
            // Draw whole, unfiltered modules. Preserve ZXing’s white border in every theme.
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "QR code for the $label link" }) {
                val unit = (size.minDimension / code.width).toInt().toFloat()
                val offset = ((size.minDimension - unit * code.width) / 2).toInt().toFloat()
                for (y in 0 until code.height) for (x in 0 until code.width) {
                    if (code[x, y]) drawRect(Color.Black, Offset(offset + x * unit, offset + y * unit), Size(unit, unit))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(if (label == "LinkedIn") "Connect on LinkedIn" else "Scan for $label", style = type.labelMedium, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CoffeeMark() {
    val color = Accent
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 56f, pivot = Offset.Zero) {
                drawRoundRect(color, Offset(33f, 21f), Size(18f, 16f), CornerRadius(7f), style = Stroke(4f))
                drawPath(Path().apply {
                    moveTo(6f, 17f); lineTo(42f, 17f); lineTo(42f, 31f)
                    quadraticTo(42f, 44f, 29f, 44f); lineTo(19f, 44f)
                    quadraticTo(6f, 44f, 6f, 31f); close()
                }, color)
                drawLine(color, Offset(5f, 49f), Offset(45f, 49f), 3f, StrokeCap.Round)
                for (x in listOf(16f, 24f, 32f)) {
                    drawPath(Path().apply {
                        moveTo(x, 12f); cubicTo(x + 4f, 8f, x - 4f, 7f, x, 3f)
                    }, color, style = Stroke(2.4f, cap = StrokeCap.Round))
                }
            }
        }
        Icon(painterResource(R.drawable.driver_mark), null, Modifier.offset(x = (-4).dp, y = 2.dp).size(25.dp),
            tint = MaterialTheme.colorScheme.onPrimary)
    }
}
