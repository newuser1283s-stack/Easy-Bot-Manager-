package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian Dark Neutrals
val ObsidianBg = Color(0xFF090E1A)
val ObsidianSurface = Color(0xFF0F172A)
val ObsidianSurfaceVariant = Color(0xFF162036)
val ObsidianSurfaceHigh = Color(0xFF1E2B47)
val ObsidianOutline = Color(0xFF2B3A57)
val ObsidianText = Color(0xFFF1F5F9)
val ObsidianMuted = Color(0xFF94A3B8)

// Core Porcelain Light Neutrals
val PorcelainBg = Color(0xFFF4F7FB)
val PorcelainSurface = Color(0xFFFFFFFF)
val PorcelainSurfaceVariant = Color(0xFFEAF0F7)
val PorcelainSurfaceHigh = Color(0xFFDDE6F2)
val PorcelainOutline = Color(0xFFCBD5E1)
val PorcelainText = Color(0xFF0F172A)
val PorcelainMuted = Color(0xFF475569)

// Semantic Status Colors
val StatusRunning = Color(0xFF10B981)
val StatusRunningBgDark = Color(0xFF062C22)
val StatusRunningBgLight = Color(0xFFD1FAE5)
val StatusStopped = Color(0xFFF59E0B)
val StatusStoppedBgDark = Color(0xFF2F2105)
val StatusStoppedBgLight = Color(0xFFFEF3C7)
val StatusError = Color(0xFFEF4444)
val StatusErrorBgDark = Color(0xFF310C10)
val StatusErrorBgLight = Color(0xFFFEE2E2)
val StatusInfo = Color(0xFF38BDF8)

// Admin-Customizable Accent Presets
data class AccentPalette(
  val key: String,
  val label: String,
  val primaryDark: Color,
  val primaryLight: Color,
  val secondaryDark: Color,
  val secondaryLight: Color,
  val containerDark: Color,
  val containerLight: Color,
)

val AccentPresets = listOf(
  AccentPalette(
    key = "cyan",
    label = "Electric Cyan",
    primaryDark = Color(0xFF22D3EE),
    primaryLight = Color(0xFF0891B2),
    secondaryDark = Color(0xFF818CF8),
    secondaryLight = Color(0xFF4F46E5),
    containerDark = Color(0xFF0B3545),
    containerLight = Color(0xFFCFFAFE),
  ),
  AccentPalette(
    key = "indigo",
    label = "Royal Indigo",
    primaryDark = Color(0xFF818CF8),
    primaryLight = Color(0xFF4F46E5),
    secondaryDark = Color(0xFF38BDF8),
    secondaryLight = Color(0xFF0284C7),
    containerDark = Color(0xFF1E2252),
    containerLight = Color(0xFFE0E7FF),
  ),
  AccentPalette(
    key = "emerald",
    label = "Signal Emerald",
    primaryDark = Color(0xFF34D399),
    primaryLight = Color(0xFF059669),
    secondaryDark = Color(0xFF2DD4BF),
    secondaryLight = Color(0xFF0D9488),
    containerDark = Color(0xFF08382B),
    containerLight = Color(0xFFD1FAE5),
  ),
  AccentPalette(
    key = "violet",
    label = "Pulse Violet",
    primaryDark = Color(0xFFA78BFA),
    primaryLight = Color(0xFF7C3AED),
    secondaryDark = Color(0xFFF472B6),
    secondaryLight = Color(0xFFDB2777),
    containerDark = Color(0xFF2A1B52),
    containerLight = Color(0xFFEDE9FE),
  ),
  AccentPalette(
    key = "amber",
    label = "Solar Amber",
    primaryDark = Color(0xFFFBBF24),
    primaryLight = Color(0xFFD97706),
    secondaryDark = Color(0xFFFB923C),
    secondaryLight = Color(0xFFEA580C),
    containerDark = Color(0xFF3D2807),
    containerLight = Color(0xFFFEF3C7),
  ),
)

fun accentPaletteFor(key: String): AccentPalette =
  AccentPresets.firstOrNull { it.key == key } ?: AccentPresets.first()

// Syntax Highlight Colors (PHP Editor)
val CodeKeyword = Color(0xFF38BDF8)
val CodeVariable = Color(0xFFA78BFA)
val CodeString = Color(0xFF34D399)
val CodeComment = Color(0xFF64748B)
val CodeFunction = Color(0xFFFBBF24)
val CodeTag = Color(0xFFF87171)
val CodeNumber = Color(0xFFFB923C)
