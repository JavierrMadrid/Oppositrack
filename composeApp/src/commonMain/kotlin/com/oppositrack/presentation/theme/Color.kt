package com.oppositrack.presentation.theme

import androidx.compose.ui.graphics.Color

/**
 * OpposiTrack palette.
 *
 * Brand direction: "ink & cobalt" — a deep blue-black base with a single
 * electric-blue accent. Surfaces are separated by tone and a hairline border
 * instead of heavy shadows, which keeps the UI calm and modern.
 */

// ── Brand ────────────────────────────────────────────────────────────────
val Cobalt = Color(0xFF5B8CFF)
val CobaltPressed = Color(0xFF4A7AF0)
val Ink = Color(0xFF0A0F17)

// ── Dark surfaces ────────────────────────────────────────────────────────
val DarkBackground = Color(0xFF080D14)
val DarkSurface = Color(0xFF101923)
val DarkSurfaceVariant = Color(0xFF1A2634)
val DarkOnBackground = Color(0xFFE9EFF6)
val DarkOnSurface = Color(0xFFE9EFF6)
val DarkOnSurfaceVariant = Color(0xFF9AAABB)

val DarkSurfaceDim = Color(0xFF080D14)
val DarkSurfaceBright = Color(0xFF22303F)
val DarkSurfaceContainerLowest = Color(0xFF060A10)
val DarkSurfaceContainerLow = Color(0xFF101923)
val DarkSurfaceContainer = Color(0xFF131E29)
val DarkSurfaceContainerHigh = Color(0xFF192533)
val DarkSurfaceContainerHighest = Color(0xFF223140)

// ── Dark roles ───────────────────────────────────────────────────────────
val DarkPrimary = Cobalt
val DarkOnPrimary = Color(0xFF06101F)
val DarkPrimaryContainer = Color(0xFF16294A)
val DarkOnPrimaryContainer = Color(0xFFEAF1FF)

val DarkSecondary = Color(0xFF8AD8FF)          // sky — simulations & info
val DarkOnSecondary = Color(0xFF04141D)
val DarkSecondaryContainer = Color(0xFF123244)
val DarkOnSecondaryContainer = Color(0xFFC4EEFF)

val DarkTertiary = Color(0xFF6FE8A8)           // mint — success / approved
val DarkOnTertiary = Color(0xFF04140B)
val DarkTertiaryContainer = Color(0xFF113A26)
val DarkOnTertiaryContainer = Color(0xFFB6F5D0)

val DarkError = Color(0xFFFF8A80)
val DarkOnError = Color(0xFF2A0503)
val DarkErrorContainer = Color(0xFF4A1512)
val DarkOnErrorContainer = Color(0xFFFFD6D2)

val DarkOutline = Color(0xFF2C3D4F)
val DarkOutlineVariant = Color(0xFF1D2A38)

// ── Light surfaces ───────────────────────────────────────────────────────
val LightBackground = Color(0xFFF6F7F1)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECEFE5)
val LightOnBackground = Color(0xFF131A12)
val LightOnSurface = Color(0xFF131A12)
val LightOnSurfaceVariant = Color(0xFF4A5545)

val LightSurfaceDim = Color(0xFFE1E5DA)
val LightSurfaceBright = Color(0xFFFFFFFF)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF1F3EB)
val LightSurfaceContainerHigh = Color(0xFFEBEEE4)
val LightSurfaceContainerHighest = Color(0xFFE5E9DE)

// ── Light roles ──────────────────────────────────────────────────────────
val LightPrimary = Color(0xFF2563EB)            // deep cobalt, readable with white text
val LightOnPrimary = Color.White
val LightPrimaryContainer = Color(0xFFDBEAFE)
val LightOnPrimaryContainer = Color(0xFF0B1F4D)

val LightSecondary = Color(0xFF00658A)
val LightOnSecondary = Color.White
val LightSecondaryContainer = Color(0xFFC9EEFF)
val LightOnSecondaryContainer = Color(0xFF001E2B)

val LightTertiary = Color(0xFF0B6B45)
val LightOnTertiary = Color.White
val LightTertiaryContainer = Color(0xFFC6F5DC)
val LightOnTertiaryContainer = Color(0xFF002114)

val LightError = Color(0xFFB3261E)
val LightOnError = Color.White
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)

val LightOutline = Color(0xFFC7CDBF)
val LightOutlineVariant = Color(0xFFE1E5DA)

// ── Semantic colours (used by status chips, charts and trends) ───────────
val Success = DarkTertiary
val Error = DarkError
val Warning = Color(0xFFFFC857)
val Info = DarkSecondary

val StatusScheduled = DarkSecondary
val StatusInProgress = Warning
val StatusCompleted = DarkTertiary
val StatusCancelled = Color(0xFF8A9BB0)

val TrendImproving = DarkTertiary
val TrendStable = DarkSecondary
val TrendDeclining = DarkError

val ChartColor1 = Cobalt
val ChartColor2 = DarkSecondary
val ChartColor3 = Warning
val ChartColor4 = DarkError
val ChartColor5 = Color(0xFFB79CFF)

// ── Training type colours (calendar dots + list badges) ──────────────────
// Keep these aligned across the monthly calendar legend and training cards.
val TrainingTypeFree = Color(0xFF8B7CFF)   // Violet — self-managed training
val TrainingTypeTest = ChartColor2        // Sky — physical test simulation
val TrainingTypeAssigned = ChartColor3    // Amber — assigned by trainer
val TrainingTypeNote = Color(0xFFF472B6)  // Pink — note fallback

// ── Legacy aliases ───────────────────────────────────────────────────────
// Kept so older screens keep compiling while they migrate to the roles above.
val Primary = Cobalt
val PrimaryVariant = CobaltPressed
val OnPrimary = DarkOnPrimary
val Secondary = DarkSecondary
val SecondaryVariant = Color(0xFF5CB8E6)
val OnSecondary = DarkOnSecondary
val Background = DarkBackground
val Surface = DarkSurface
val OnBackground = DarkOnBackground
val OnSurface = DarkOnSurface

val Gray50 = Color(0xFFF9FAFB)
val Gray100 = Color(0xFFF3F4F6)
val Gray200 = Color(0xFFE5E7EB)
val Gray300 = Color(0xFFD1D5DB)
val Gray400 = Color(0xFF9CA3AF)
val Gray500 = Color(0xFF6B7280)
val Gray600 = Color(0xFF4B5563)
val Gray700 = Color(0xFF374151)
val Gray800 = Color(0xFF1F2937)
val Gray900 = Color(0xFF111827)
