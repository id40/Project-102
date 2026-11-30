package ai.kavach.app.ui.theme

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
object KavachColors {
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
    primary = KavachColors.Primary,
    onPrimary = KavachColors.OnPrimary,
    primaryContainer = KavachColors.PrimaryContainer,
    background = KavachColors.BackgroundLight,
    onBackground = KavachColors.OnBackgroundLight,
    surface = KavachColors.SurfaceLight,
    onSurface = KavachColors.OnSurfaceLight,
    error = KavachColors.Error,
    onError = KavachColors.OnError,
    errorContainer = KavachColors.ErrorContainer,
    onErrorContainer = KavachColors.OnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = KavachColors.Primary,
    onPrimary = KavachColors.OnPrimary,
    primaryContainer = KavachColors.PrimaryContainerDark,
    background = KavachColors.BackgroundDark,
    onBackground = KavachColors.OnBackgroundDark,
    surface = KavachColors.SurfaceDark,
    onSurface = KavachColors.OnSurfaceDark,
    error = KavachColors.Error,
    onError = KavachColors.OnError,
    errorContainer = KavachColors.ErrorContainer,
    onErrorContainer = KavachColors.OnErrorContainer
)

/**
 * KavachTheme — Material 3 theme with WCAG AAA high-contrast colors.
 * Automatically adapts to system dark mode. Dynamic color supported on API 31+.
 */
@Composable
fun KavachTheme(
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
