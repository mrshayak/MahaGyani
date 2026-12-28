package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Midnight Indigo + Electric Saffron Design System (Light & Dark Mode)
 * MahaGyani by Lumopus — crafted for crisp Devanagari & Latin exam readability.
 */
@Immutable
data class MahaColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val primary: Color,
    val primaryLight: Color,
    val primaryDeep: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val saffron: Color,
    val saffronSoft: Color,
    val saffronText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val successTint: Color,
    val danger: Color,
    val dangerTint: Color,
    val reviewPurple: Color,
    val reviewTint: Color,
    val goldPodium: Color,
    val silverPodium: Color,
    val bronzePodium: Color,
    val headerGradientStart: Color,
    val headerGradientMid: Color,
    val headerGradientEnd: Color,
)

val MahaLightColors = MahaColors(
    isDark = false,
    background = Color(0xFFF5F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF0F8),
    outline = Color(0xFFDCE1EF),
    primary = Color(0xFF312E81),       // Midnight Indigo
    primaryLight = Color(0xFF4F46E5),  // Vivid Indigo
    primaryDeep = Color(0xFF1E1B4B),   // Deepest Indigo
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8EAFA),
    onPrimaryContainer = Color(0xFF1E1B4B),
    saffron = Color(0xFFF59E0B),       // Electric Saffron
    saffronSoft = Color(0xFFFEF3C7),
    saffronText = Color(0xFFB45309),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF94A3B8),
    success = Color(0xFF059669),
    successTint = Color(0xFFECFDF5),
    danger = Color(0xFFDC2626),
    dangerTint = Color(0xFFFEF2F2),
    reviewPurple = Color(0xFF7C3AED),
    reviewTint = Color(0xFFF5F3FF),
    goldPodium = Color(0xFFF59E0B),
    silverPodium = Color(0xFF94A3B8),
    bronzePodium = Color(0xFFD97706),
    headerGradientStart = Color(0xFF1E1B4B),
    headerGradientMid = Color(0xFF312E81),
    headerGradientEnd = Color(0xFF4338CA),
)

val MahaDarkColors = MahaColors(
    isDark = true,
    background = Color(0xFF0B1020),     // Deep Midnight
    surface = Color(0xFF131B33),        // Elevated Indigo Card
    surfaceVariant = Color(0xFF1C2747),
    outline = Color(0xFF28355C),
    primary = Color(0xFF818CF8),        // Luminous Indigo
    primaryLight = Color(0xFFA5B4FC),
    primaryDeep = Color(0xFF4F46E5),
    onPrimary = Color(0xFF0B1020),
    primaryContainer = Color(0xFF1E2952),
    onPrimaryContainer = Color(0xFFE0E7FF),
    saffron = Color(0xFFFBBF24),        // Warm Saffron Glow
    saffronSoft = Color(0xFF33260B),
    saffronText = Color(0xFFFCD34D),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    success = Color(0xFF34D399),
    successTint = Color(0xFF092A22),
    danger = Color(0xFFF87171),
    dangerTint = Color(0xFF341217),
    reviewPurple = Color(0xFFA78BFA),
    reviewTint = Color(0xFF231845),
    goldPodium = Color(0xFFFBBF24),
    silverPodium = Color(0xFFCBD5E1),
    bronzePodium = Color(0xFFF59E0B),
    headerGradientStart = Color(0xFF0F172A),
    headerGradientMid = Color(0xFF1E1B4B),
    headerGradientEnd = Color(0xFF312E81),
)

// Backwards-compatible token aliases aligned to Midnight Indigo + Electric Saffron.
// New & updated screens should prefer MahaTheme.colors.* so Dark Mode adapts live!
val CanvasBg = Color(0xFFF5F6FA)
val CardSurface = Color(0xFFFFFFFF)
val CardBorder = Color(0xFFDCE1EF)
val SoftTint = Color(0xFFE8EAFA)

val RoyalBlue = Color(0xFF312E81)
val RoyalBlueLight = Color(0xFF4F46E5)
val RoyalBlueDeep = Color(0xFF1E1B4B)
val RoyalMidnight = Color(0xFF0B1020)
val RoyalCyanGlow = Color(0xFF818CF8)
val RoyalIceGlow = Color(0xFFC7D2FE)
val GlassHighlight = Color(0x66FFFFFF)
val GlassStroke = Color(0x88FFFFFF)

val TextPrimary = Color(0xFF0F172A)
val TextSecondary = Color(0xFF475569)
val TextMuted = Color(0xFF94A3B8)

val SuccessGreen = Color(0xFF059669)
val SuccessTint = Color(0xFFECFDF5)
val DangerRed = Color(0xFFDC2626)
val DangerTint = Color(0xFFFEF2F2)
val WarningAmber = Color(0xFFF59E0B)
val WarningTint = Color(0xFFFEF3C7)
val WarningText = Color(0xFFB45309)

val GoldPodium = Color(0xFFF59E0B)
val SilverPodium = Color(0xFF94A3B8)
val BronzePodium = Color(0xFFD97706)
