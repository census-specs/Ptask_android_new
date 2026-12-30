package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val PtaskTypography = Typography(
    displaySmall = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp)
)

val PtaskShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class PtaskExtraColors(
    val prioHigh: Color,
    val prioMed: Color,
    val prioLow: Color,
    val okBg: Color,
    val okFg: Color,
    val warnBg: Color,
    val warnFg: Color,
    val isDark: Boolean,
    val success: Color
)

val LocalPtaskColors = staticCompositionLocalOf {
    PtaskExtraColors(
        prioHigh = Color(0xFFB3261E),
        prioMed = Color(0xFF8F5001),
        prioLow = Color(0xFF49454F),
        okBg = Color(0x80FFFFFF),
        okFg = Color(0xFF21005D),
        warnBg = Color(0x3D8F5001),
        warnFg = Color(0xFF1D1B20),
        isDark = false,
        success = Color(0xFF1F8A4C)
    )
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF65558F)): Color = runCatching {
    val clean = hex.removePrefix("#")
    Color(android.graphics.Color.parseColor("#$clean"))
}.getOrDefault(fallback)

private fun hexToHsl(hex: String): FloatArray {
    val c = parseHexColor(hex)
    val r = c.red
    val g = c.green
    val b = c.blue
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val l = (mx + mn) / 2f
    var h = 0f
    var s = 0f
    if (mx != mn) {
        val d = mx - mn
        s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
        h = when (mx) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f))
            g -> ((b - r) / d + 2f)
            else -> ((r - g) / d + 4f)
        } * 60f
    }
    return floatArrayOf(h, s * 100f, l * 100f)
}

private fun hslColor(h: Float, s: Float, l: Float): Color {
    val hn = ((h % 360f) + 360f) % 360f
    val sn = (s / 100f).coerceIn(0f, 1f)
    val ln = (l / 100f).coerceIn(0f, 1f)
    val c = (1f - abs(2f * ln - 1f)) * sn
    val x = c * (1f - abs((hn / 60f) % 2f - 1f))
    val m = ln - c / 2f
    val (r1, g1, b1) = when {
        hn < 60f -> Triple(c, x, 0f)
        hn < 120f -> Triple(x, c, 0f)
        hn < 180f -> Triple(0f, c, x)
        hn < 240f -> Triple(0f, x, c)
        hn < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f)
    )
}

/** Exact port of Ptask's dynamic Material You HSL palette generator (applyPalette in index.html). */
fun buildPtaskColorScheme(seedHex: String, dark: Boolean): ColorScheme {
    val (h, s0) = hexToHsl(seedHex)
    val s = max(24f, s0)
    val des = max(10f, s * 0.32f)
    val hs = max(16f, s * 0.65f)
    val h3 = (h + 60f) % 360f

    return if (!dark) {
        lightColorScheme(
            primary = hslColor(h, s, 40f),
            onPrimary = hslColor(h, s, 100f),
            primaryContainer = hslColor(h, s * 0.9f, 90f),
            onPrimaryContainer = hslColor(h, s, 18f),
            secondary = hslColor(h, des, 40f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(h, des, 91f),
            onSecondaryContainer = hslColor(h, des, 18f),
            tertiary = hslColor(h3, hs, 40f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(h3, hs, 90f),
            onTertiaryContainer = hslColor(h3, hs, 18f),
            background = hslColor(h, s * 0.3f, 98.5f),
            onBackground = hslColor(h, des, 12f),
            surface = hslColor(h, s * 0.3f, 98.5f),
            onSurface = hslColor(h, des, 12f),
            surfaceVariant = hslColor(h, s * 0.28f, 92.3f),
            onSurfaceVariant = hslColor(h, des, 32f),
            surfaceContainerLowest = hslColor(h, s * 0.2f, 100f),
            surfaceContainerLow = hslColor(h, s * 0.3f, 96.8f),
            surfaceContainer = hslColor(h, s * 0.3f, 94.5f),
            surfaceContainerHigh = hslColor(h, s * 0.28f, 92.3f),
            surfaceContainerHighest = hslColor(h, s * 0.26f, 90f),
            outline = hslColor(h, des, 50f),
            outlineVariant = hslColor(h, des, 80f),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B)
        )
    } else {
        darkColorScheme(
            primary = hslColor(h, s, 80f),
            onPrimary = hslColor(h, s, 18f),
            primaryContainer = hslColor(h, s, 33f),
            onPrimaryContainer = hslColor(h, s * 0.9f, 90f),
            secondary = hslColor(h, des, 78f),
            onSecondary = hslColor(h, des, 18f),
            secondaryContainer = hslColor(h, des, 30f),
            onSecondaryContainer = hslColor(h, des, 91f),
            tertiary = hslColor(h3, hs, 80f),
            onTertiary = hslColor(h3, hs, 18f),
            tertiaryContainer = hslColor(h3, hs, 32f),
            onTertiaryContainer = hslColor(h3, hs, 90f),
            background = hslColor(h, s * 0.3f, 7.5f),
            onBackground = hslColor(h, des, 90f),
            surface = hslColor(h, s * 0.3f, 7.5f),
            onSurface = hslColor(h, des, 90f),
            surfaceVariant = hslColor(h, s * 0.28f, 17.5f),
            onSurfaceVariant = hslColor(h, des, 78f),
            surfaceContainerLowest = hslColor(h, s * 0.3f, 5.5f),
            surfaceContainerLow = hslColor(h, s * 0.3f, 10.5f),
            surfaceContainer = hslColor(h, s * 0.3f, 13.5f),
            surfaceContainerHigh = hslColor(h, s * 0.28f, 17.5f),
            surfaceContainerHighest = hslColor(h, s * 0.26f, 21.5f),
            outline = hslColor(h, des, 58f),
            outlineVariant = hslColor(h, des, 30f),
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC)
        )
    }
}

@Composable
fun PtaskTheme(
    seedHex: String = "#65558F",
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(seedHex, darkTheme) { buildPtaskColorScheme(seedHex, darkTheme) }
    val extraColors = remember(colorScheme, darkTheme) {
        if (!darkTheme) {
            PtaskExtraColors(
                prioHigh = Color(0xFFB3261E),
                prioMed = Color(0xFF8F5001),
                prioLow = Color(0xFF49454F),
                okBg = Color.White.copy(alpha = 0.55f),
                okFg = colorScheme.onPrimaryContainer,
                warnBg = Color(0x3D8F5001),
                warnFg = colorScheme.onSurface,
                isDark = false,
                success = Color(0xFF1F8A4C)
            )
        } else {
            PtaskExtraColors(
                prioHigh = Color(0xFFF2B8B5),
                prioMed = Color(0xFFFFB895),
                prioLow = Color(0xFFCAC4D0),
                okBg = Color.Black.copy(alpha = 0.30f),
                okFg = colorScheme.onPrimaryContainer,
                warnBg = Color(0x47FFB895),
                warnFg = colorScheme.onSurface,
                isDark = true,
                success = Color(0xFF6FD39B)
            )
        }
    }

    CompositionLocalProvider(LocalPtaskColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PtaskTypography,
            shapes = PtaskShapes,
            content = content
        )
    }
}
