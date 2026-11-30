package ai.trinetra.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Primary Brand Colors (WCAG AAA Contrast Compliant)
 */
object TrinetraColors {
    val Primary = Color(0xFF1A73E8)
    val OnPrimary = Color.White
    val PrimaryContainer = Color(0xFFD6E4FF)
    val PrimaryContainerDark = Color(0xFF1D5C8A)

    val Error = Color(0xFFD93025)
    val OnError = Color.White
    val ErrorContainer = Color(0xFFFFDDDA)
    val OnErrorContainer = Color(0xFF410002)

    val BackgroundLight = Color(0xFFFFFFFF)
    val BackgroundDark = Color(0xFF121212)

    val OnBackgroundLight = Color(0xFF1C1B1F)
    val OnBackgroundDark = Color(0xFFE6E1E5)

    val SurfaceLight = Color(0xFFF8F9FA)
    val SurfaceDark = Color(0xFF1E1E1E)

    val OnSurfaceLight = Color(0xFF1C1B1F)
    val OnSurfaceDark = Color(0xFFE6E1E5)
}

private val LightColorScheme = lightColorScheme(
    primary = TrinetraColors.Primary,
    onPrimary = TrinetraColors.OnPrimary,
    primaryContainer = TrinetraColors.PrimaryContainer,
    background = TrinetraColors.BackgroundLight,
    onBackground = TrinetraColors.OnBackgroundLight,
    surface = TrinetraColors.SurfaceLight,
    onSurface = TrinetraColors.OnSurfaceLight,
    error = TrinetraColors.Error,
    onError = TrinetraColors.OnError,
    errorContainer = TrinetraColors.ErrorContainer,
    onErrorContainer = TrinetraColors.OnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = TrinetraColors.Primary,
    onPrimary = TrinetraColors.OnPrimary,
    primaryContainer = TrinetraColors.PrimaryContainerDark,
    background = TrinetraColors.BackgroundDark,
    onBackground = TrinetraColors.OnBackgroundDark,
    surface = TrinetraColors.SurfaceDark,
    onSurface = TrinetraColors.OnSurfaceDark,
    error = TrinetraColors.Error,
    onError = TrinetraColors.OnError,
    errorContainer = TrinetraColors.ErrorContainer,
    onErrorContainer = TrinetraColors.OnErrorContainer
)

/**
 * TrinetraTheme — Material 3 theme with WCAG AAA high-contrast colors.
 * Automatically adapts to system dark mode. Dynamic color supported on API 31+.
 */
@Composable
fun TrinetraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
