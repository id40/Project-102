package com.trinetra.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * TRINETRA "Autonomous Guardian" design tokens extracted from Stitch.
 */
object TrinetraColors {
    val CanvasVoid = Color(0xFF080C16)
    val OledBlack = Color(0xFF000000)
    val SurfaceContainerLow = Color(0xFF101827)
    val SurfaceContainer = Color(0xFF141C2B)
    val SurfaceContainerHigh = Color(0xFF172235)
    val SurfaceContainerHighest = Color(0xFF1F2E47)

    val PrimaryIndigo = Color(0xFF6366F1)
    val PrimaryLight = Color(0xFFC0C1FF)
    val SecondaryCyan = Color(0xFF38BDF8)

    val SafeGreen = Color(0xFF22C55E)
    val WarningAmber = Color(0xFFFBBF24)
    val HighRiskOrange = Color(0xFFF97316)
    val CriticalRed = Color(0xFFEF4444)

    val OnSurface = Color(0xFFDBE2F8)
    val OnSurfaceMuted = Color(0xFF94A3B8)
    val OnSurfaceVariant = Color(0xFFC7C4D7)
    val BorderSubtle = Color(0x14FFFFFF) // ~8% white
    val BorderCyan = Color(0x3D38BDF8)   // ~24% cyan
    val BorderRed = Color(0x55EF4444)
}

data class TrinetraExtendedColors(
    val canvas: Color = TrinetraColors.CanvasVoid,
    val card: Color = TrinetraColors.SurfaceContainerLow,
    val cardElevated: Color = TrinetraColors.SurfaceContainerHigh,
    val cardOverlay: Color = TrinetraColors.SurfaceContainerHighest,
    val border: Color = TrinetraColors.BorderSubtle,
    val textPrimary: Color = TrinetraColors.OnSurface,
    val textMuted: Color = TrinetraColors.OnSurfaceMuted
)

val LocalTrinetraColors = staticCompositionLocalOf { TrinetraExtendedColors() }

private val GuardianDarkScheme = darkColorScheme(
    primary = TrinetraColors.PrimaryIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = TrinetraColors.PrimaryLight,
    secondary = TrinetraColors.SecondaryCyan,
    onSecondary = Color(0xFF00354A),
    tertiary = TrinetraColors.SafeGreen,
    onTertiary = Color(0xFF003915),
    background = TrinetraColors.CanvasVoid,
    onBackground = TrinetraColors.OnSurface,
    surface = TrinetraColors.SurfaceContainerLow,
    onSurface = TrinetraColors.OnSurface,
    surfaceVariant = TrinetraColors.SurfaceContainerHigh,
    onSurfaceVariant = TrinetraColors.OnSurfaceVariant,
    error = TrinetraColors.CriticalRed,
    onError = Color.White,
    outline = TrinetraColors.BorderSubtle
)

private fun scaledTypography(scale: Float): Typography {
    return Typography(
        displayLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (40 * scale).sp,
            lineHeight = (48 * scale).sp,
            letterSpacing = (-0.5).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (28 * scale).sp,
            lineHeight = (36 * scale).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (22 * scale).sp,
            lineHeight = (28 * scale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18 * scale).sp,
            lineHeight = (24 * scale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16 * scale).sp,
            lineHeight = (22 * scale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (15 * scale).sp,
            lineHeight = (22 * scale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * scale).sp,
            lineHeight = (19 * scale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (12 * scale).sp,
            lineHeight = (16 * scale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14 * scale).sp,
            lineHeight = (20 * scale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11.5f * scale).sp,
            lineHeight = (16 * scale).sp,
            letterSpacing = 0.4.sp
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (10.5f * scale).sp,
            lineHeight = (14 * scale).sp,
            letterSpacing = 0.8.sp
        )
    )
}

@Composable
fun TrinetraTheme(
    highContrastOled: Boolean = false,
    largeTextMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val extended = if (highContrastOled) {
        TrinetraExtendedColors(
            canvas = TrinetraColors.OledBlack,
            card = Color(0xFF0A0E17),
            cardElevated = Color(0xFF111827),
            cardOverlay = Color(0xFF1A2333),
            border = Color(0x28FFFFFF)
        )
    } else {
        TrinetraExtendedColors()
    }

    val colorScheme = GuardianDarkScheme.copy(
        background = extended.canvas,
        surface = extended.card,
        surfaceVariant = extended.cardElevated
    )

    val scale = if (largeTextMode) 1.15f else 1.0f

    CompositionLocalProvider(LocalTrinetraColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography(scale),
            content = content
        )
    }
}
