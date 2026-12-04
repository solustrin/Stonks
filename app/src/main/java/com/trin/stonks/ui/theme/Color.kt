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

// Customizable App Accent Themes (also paired with dynamic launcher icon aliases)
enum class StonksAccentTheme(
    val id: String,
    val label: String,
    val swatchColor: Color,
    val lightPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val pdfAccentHex: String,
    val launcherAliasSuffix: String
) {
    EMERALD(
        id = "emerald",
        label = "Emerald",
        swatchColor = Color(0xFF10B981),
        lightPrimary = Color(0xFF059669),
        lightPrimaryContainer = Color(0xFFD1FAE5),
        lightOnPrimaryContainer = Color(0xFF064E3B),
        darkPrimary = Color(0xFF34D399),
        darkOnPrimary = Color(0xFF042218),
        darkPrimaryContainer = Color(0xFF0A2E25),
        darkOnPrimaryContainer = Color(0xFFA7F3D0),
        pdfAccentHex = "#059669",
        launcherAliasSuffix = ".LauncherEmerald"
    ),
    BLUE(
        id = "blue",
        label = "Ocean Blue",
        swatchColor = Color(0xFF3B82F6),
        lightPrimary = Color(0xFF2563EB),
        lightPrimaryContainer = Color(0xFFDBEAFE),
        lightOnPrimaryContainer = Color(0xFF1E3A8A),
        darkPrimary = Color(0xFF60A5FA),
        darkOnPrimary = Color(0xFF081B3A),
        darkPrimaryContainer = Color(0xFF172554),
        darkOnPrimaryContainer = Color(0xFFBFDBFE),
        pdfAccentHex = "#2563EB",
        launcherAliasSuffix = ".LauncherBlue"
    ),
    PURPLE(
        id = "purple",
        label = "Royal Purple",
        swatchColor = Color(0xFF8B5CF6),
        lightPrimary = Color(0xFF7C3AED),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF4C1D95),
        darkPrimary = Color(0xFFC084FC),
        darkOnPrimary = Color(0xFF240A3D),
        darkPrimaryContainer = Color(0xFF2E1065),
        darkOnPrimaryContainer = Color(0xFFE9D5FF),
        pdfAccentHex = "#7C3AED",
        launcherAliasSuffix = ".LauncherPurple"
    ),
    ROSE(
        id = "rose",
        label = "Synth Rose",
        swatchColor = Color(0xFFF43F5E),
        lightPrimary = Color(0xFFE11D48),
        lightPrimaryContainer = Color(0xFFFFE4E6),
        lightOnPrimaryContainer = Color(0xFF881337),
        darkPrimary = Color(0xFFFB7185),
        darkOnPrimary = Color(0xFF3B0714),
        darkPrimaryContainer = Color(0xFF4C0519),
        darkOnPrimaryContainer = Color(0xFFFECDD3),
        pdfAccentHex = "#E11D48",
        launcherAliasSuffix = ".LauncherRose"
    ),
    AMBER(
        id = "amber",
        label = "Amber Gold",
        swatchColor = Color(0xFFF59E0B),
        lightPrimary = Color(0xFFD97706),
        lightPrimaryContainer = Color(0xFFFEF3C7),
        lightOnPrimaryContainer = Color(0xFF78350F),
        darkPrimary = Color(0xFFFBBF24),
        darkOnPrimary = Color(0xFF331B02),
        darkPrimaryContainer = Color(0xFF451A03),
        darkOnPrimaryContainer = Color(0xFFFDE68A),
        pdfAccentHex = "#D97706",
        launcherAliasSuffix = ".LauncherAmber"
    );

    companion object {
        fun fromId(raw: String?): StonksAccentTheme {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == clean } ?: EMERALD
        }
    }
}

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
