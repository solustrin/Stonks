package com.trin.stonks.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand & Surface Palette — Modern Fintech Emerald + Crisp Neutrals
val Emerald500 = Color(0xFF10B981)
val Emerald600 = Color(0xFF059669)
val Emerald400 = Color(0xFF34D399)
val Emerald100 = Color(0xFFD1FAE5)
val Emerald900 = Color(0xFF064E3B)
val Emerald950 = Color(0xFF0A2E25)

// Light Neutrals
val LightBackground = Color(0xFFF5F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEEF2F6)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF64748B)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

// Dark Neutrals
val DarkBackground = Color(0xFF0D1117)
val DarkSurface = Color(0xFF161B22)
val DarkSurfaceVariant = Color(0xFF21262D)
val DarkOnSurface = Color(0xFFF0F6FC)
val DarkOnSurfaceVariant = Color(0xFF8B949E)
val DarkOutline = Color(0xFF484F58)
val DarkOutlineVariant = Color(0xFF30363D)

// Semantic Finance Colors
@Immutable
data class StonksSemanticColors(
    val profit: Color,
    val profitContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val warning: Color,
    val warningContainer: Color
)

val LightStonksColors = StonksSemanticColors(
    profit = Color(0xFF15803D),
    profitContainer = Color(0xFFDCFCE7),
    expense = Color(0xFFDC2626),
    expenseContainer = Color(0xFFFEE2E2),
    info = Color(0xFF2563EB),
    infoContainer = Color(0xFFDBEAFE),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7)
)

val DarkStonksColors = StonksSemanticColors(
    profit = Color(0xFF34D399),
    profitContainer = Color(0xFF0D2F24),
    expense = Color(0xFFF87171),
    expenseContainer = Color(0xFF3B181B),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF172554),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3D2A0D)
)

val LocalStonksColors = staticCompositionLocalOf { LightStonksColors }
