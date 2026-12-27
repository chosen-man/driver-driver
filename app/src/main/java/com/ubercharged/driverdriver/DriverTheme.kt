package com.ubercharged.driverdriver

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.background
internal val Panel: Color @Composable get() = MaterialTheme.colorScheme.surface
internal val Surface: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val Accent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val AccentDim: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Warning: Color @Composable get() = MaterialTheme.colorScheme.tertiary
internal val OnSurface: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val LocalFieldMode = staticCompositionLocalOf { false }

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val displayFace = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.space_grotesk, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
)

private fun title(size: Int, height: Int, weight: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = displayFace, fontSize = size.sp, lineHeight = height.sp,
        fontWeight = weight, letterSpacing = (-0.025f * size).sp)

private val driverType = Typography(
    headlineLarge = title(31, 38), headlineMedium = title(26, 32), headlineSmall = title(23, 29),
    titleLarge = title(20, 25), titleMedium = title(17, 22, FontWeight.SemiBold),
    titleSmall = title(15, 20, FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)
private val fieldShapes = Shapes(
    extraSmall = CutCornerShape(4.dp), small = CutCornerShape(5.dp), medium = CutCornerShape(8.dp),
    large = CutCornerShape(10.dp), extraLarge = CutCornerShape(14.dp)
)

internal fun driverScheme(
    mode: ThemeMode, accent: AccentColor, systemDark: Boolean, field: Boolean,
    console: ConsoleTheme = ConsoleTheme.CLASSIC,
): ColorScheme {
    val dark = field || mode.isDark(systemDark)
    val black = mode == ThemeMode.BLACK && !field
    fun tone(day: Long, night: Long, jungle: Long) = Color(if (field) jungle else if (dark) night else day)
    val palette = if (field) null else console.palette(dark)
    val key = palette?.key ?: tone(accent.lightArgb, accent.argb, 0xFFFFC576)
    val second = palette?.secondary ?: key
    val base = if (black) Color.Black else palette?.background ?: tone(0xFFF1F3F6, 0xFF0B0E12, 0xFF0D100A)
    val sheet = if (black) Color(0xFF0D0E10) else palette?.surface ?: tone(0xFFFFFFFF, 0xFF161A21, 0xFF191D15)
    val raised = if (black) Color(0xFF191B1D) else palette?.raised ?: tone(0xFFE7ECF1, 0xFF222831, 0xFF2C3024)
    val text = palette?.text ?: tone(0xFF151C25, 0xFFF4F6F9, 0xFFFFF2D9)
    val sub = palette?.muted ?: tone(0xFF515E6E, 0xFFAEB9C9, 0xFFD6CEB4)
    val warning = tone(0xFF8C4900, 0xFFFFBB72, 0xFFFF987C)
    val onKey = if (dark) Color(0xFF10160E) else Color.White
    val tint = if (dark) .13f else .095f
    val keySurface = lerp(sheet, key, tint)
    val outline = tone(0xFF788494, 0xFF758397, 0xFF9E9679)
    val divider = if (palette != null) lerp(sheet, sub, .24f) else tone(0xFFD7DEE6, 0xFF303844, 0xFF4D513D)
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = key, onPrimary = onKey, primaryContainer = keySurface, onPrimaryContainer = key,
        secondary = second, onSecondary = onKey, secondaryContainer = lerp(sheet, second, tint), onSecondaryContainer = second,
        tertiary = warning, onTertiary = onKey, tertiaryContainer = lerp(sheet, warning, .12f), onTertiaryContainer = warning,
        background = base, onBackground = text, surface = sheet, onSurface = text,
        surfaceVariant = raised, onSurfaceVariant = sub, outline = outline, outlineVariant = divider,
        surfaceTint = Color.Transparent, surfaceContainerLowest = base, surfaceContainerLow = sheet,
        surfaceContainer = sheet, surfaceContainerHigh = raised, surfaceContainerHighest = raised,
        surfaceDim = base, surfaceBright = raised, inverseSurface = text, inverseOnSurface = sheet,
        inversePrimary = (if (field) null else console.palette(!dark))?.key
            ?: if (dark) Color(accent.lightArgb) else Color(accent.argb),
        error = tone(0xFFAB2334, 0xFFFF9C9F, 0xFFFF9B81),
    )
}

@Composable
internal fun ComponentActivity.DriverDriverTheme(
    themeMode: ThemeMode,
    accentChoice: AccentColor,
    ramboMode: Boolean,
    console: ConsoleTheme,
    content: @Composable () -> Unit,
) {
    val system = isSystemInDarkTheme()
    val active = if (ramboMode) ConsoleTheme.CLASSIC else console
    val scheme = remember(themeMode, accentChoice, system, ramboMode, active) {
        driverScheme(themeMode, accentChoice, system, ramboMode, active)
    }
    val dark = ramboMode || themeMode.isDark(system)
    val view = LocalView.current
    DisposableEffect(view, dark, scheme.surface) {
        val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, scheme.onSurface.toArgb())
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }
    CompositionLocalProvider(LocalFieldMode provides ramboMode, LocalConsole provides active) {
        val corners = remember(ramboMode, active) { if (ramboMode) fieldShapes else active.corners ?: shapes }
        MaterialTheme(colorScheme = scheme, typography = driverType, shapes = corners, content = content)
    }
}
