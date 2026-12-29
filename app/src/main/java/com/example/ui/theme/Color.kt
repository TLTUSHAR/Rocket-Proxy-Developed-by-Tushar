package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Rocket Blue palette
val RocketBlueLight = Color(0xFF1677FF)
val RocketBlueLightContainer = Color(0xFFDCEBFF)
val OnRocketBlueLightContainer = Color(0xFF002A66)

val RocketBlueDark = Color(0xFF4DA3FF)
val RocketBlueDarkContainer = Color(0xFF0E3363)
val OnRocketBlueDarkContainer = Color(0xFFD6E9FF)

// Light surfaces (clean cool instrument slate)
val SlateCanvasLight = Color(0xFFF2F5FA)
val SlateSurfaceLight = Color(0xFFFFFFFF)
val SlateSurfaceHighLight = Color(0xFFE8EEF7)
val SlateSurfaceHighestLight = Color(0xFFDEE6F2)
val SlateOutlineLight = Color(0xFFD3DCEB)
val SlateOutlineSubtleLight = Color(0xFFE4EBF5)
val InkPrimaryLight = Color(0xFF0F172A)
val InkSecondaryLight = Color(0xFF526077)

// Dark surfaces (obsidian radar navy)
val SlateCanvasDark = Color(0xFF0A0F1A)
val SlateSurfaceDark = Color(0xFF121A2B)
val SlateSurfaceHighDark = Color(0xFF1A2439)
val SlateSurfaceHighestDark = Color(0xFF23304A)
val SlateOutlineDark = Color(0xFF2B3A57)
val SlateOutlineSubtleDark = Color(0xFF1E2940)
val InkPrimaryDark = Color(0xFFF1F5F9)
val InkSecondaryDark = Color(0xFF94A3B8)

// Accent cyan
val CyanAccentLight = Color(0xFF0284C7)
val CyanAccentDark = Color(0xFF22D3EE)

// Semantic network status colors
@Immutable
data class RocketSemanticColors(
    val connected: Color,
    val connectedContainer: Color,
    val proxy: Color,
    val proxyContainer: Color,
    val direct: Color,
    val directContainer: Color,
    val reject: Color,
    val rejectContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val telemetryCyan: Color,
    val uploadSeries: Color,
    val downloadSeries: Color,
    val cardBorder: Color,
    val cardBorderSubtle: Color,
    val heroBackdrop: Color,
)

val LightSemanticColors = RocketSemanticColors(
    connected = Color(0xFF059669),
    connectedContainer = Color(0xFFD1FAE5),
    proxy = Color(0xFF1677FF),
    proxyContainer = Color(0xFFDCEBFF),
    direct = Color(0xFF059669),
    directContainer = Color(0xFFD1FAE5),
    reject = Color(0xFFDC2626),
    rejectContainer = Color(0xFFFEE2E2),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    telemetryCyan = Color(0xFF0891B2),
    uploadSeries = Color(0xFF0891B2),
    downloadSeries = Color(0xFF1677FF),
    cardBorder = SlateOutlineLight,
    cardBorderSubtle = SlateOutlineSubtleLight,
    heroBackdrop = Color(0xFF0B1426),
)

val DarkSemanticColors = RocketSemanticColors(
    connected = Color(0xFF34D399),
    connectedContainer = Color(0xFF0B3529),
    proxy = Color(0xFF60A5FA),
    proxyContainer = Color(0xFF102A4C),
    direct = Color(0xFF34D399),
    directContainer = Color(0xFF0B3529),
    reject = Color(0xFFF87171),
    rejectContainer = Color(0xFF3F161B),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3C2B0C),
    telemetryCyan = Color(0xFF22D3EE),
    uploadSeries = Color(0xFF22D3EE),
    downloadSeries = Color(0xFF4DA3FF),
    cardBorder = SlateOutlineDark,
    cardBorderSubtle = SlateOutlineSubtleDark,
    heroBackdrop = Color(0xFF070C17),
)

val LocalRocketColors = staticCompositionLocalOf { DarkSemanticColors }
