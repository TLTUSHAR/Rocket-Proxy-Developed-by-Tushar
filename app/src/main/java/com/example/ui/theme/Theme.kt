package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val RocketDarkColorScheme = darkColorScheme(
    primary = RocketBlueDark,
    onPrimary = Color(0xFF001C3B),
    primaryContainer = RocketBlueDarkContainer,
    onPrimaryContainer = OnRocketBlueDarkContainer,
    secondary = CyanAccentDark,
    onSecondary = Color(0xFF002029),
    secondaryContainer = Color(0xFF0C3442),
    onSecondaryContainer = Color(0xFFB5F2FF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF002B1C),
    background = SlateCanvasDark,
    onBackground = InkPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SlateSurfaceHighDark,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = SlateSurfaceDark,
    surfaceContainer = SlateSurfaceHighDark,
    surfaceContainerHigh = SlateSurfaceHighestDark,
    surfaceContainerHighest = Color(0xFF2B3A57),
    outline = SlateOutlineDark,
    outlineVariant = SlateOutlineSubtleDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF3B080A),
    errorContainer = Color(0xFF3F161B),
    onErrorContainer = Color(0xFFFFDADA),
)

private val RocketLightColorScheme = lightColorScheme(
    primary = RocketBlueLight,
    onPrimary = Color.White,
    primaryContainer = RocketBlueLightContainer,
    onPrimaryContainer = OnRocketBlueLightContainer,
    secondary = CyanAccentLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F3FB),
    onSecondaryContainer = Color(0xFF003042),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = SlateCanvasLight,
    onBackground = InkPrimaryLight,
    surface = SlateSurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SlateSurfaceHighLight,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F9FD),
    surfaceContainer = SlateSurfaceHighLight,
    surfaceContainerHigh = SlateSurfaceHighestLight,
    surfaceContainerHighest = Color(0xFFD5DFEE),
    outline = SlateOutlineLight,
    outlineVariant = SlateOutlineSubtleLight,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

val RocketShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object RocketTheme {
    val colors: RocketSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRocketColors.current
}

@Composable
fun RocketProxyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RocketDarkColorScheme else RocketLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalRocketColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RocketTypography,
            shapes = RocketShapes,
            content = content,
        )
    }
}
