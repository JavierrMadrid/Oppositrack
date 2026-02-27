package com.oppositrack.presentation.theme

import androidx.compose.ui.graphics.Color

/**
 * Color palette for OpposiTrack app
 * Modern, clean design with vibrant accents
 */

// Primary Colors
val Primary = Color(0xFF2563EB)  // Electric Blue
val PrimaryVariant = Color(0xFF1D4ED8)  // Darker Blue
val OnPrimary = Color.White

// Secondary Colors
val Secondary = Color(0xFF10B981)  // Mint Green (for success/approved)
val SecondaryVariant = Color(0xFF059669)  // Darker Green
val OnSecondary = Color.White

// Background & Surface
val Background = Color(0xFFF8F9FA)  // Very light gray
val Surface = Color.White
val OnBackground = Color(0xFF1F2937)  // Dark gray for text
val OnSurface = Color(0xFF1F2937)

// Status Colors
val Success = Color(0xFF10B981)  // Same as Secondary (Green)
val Error = Color(0xFFEF4444)  // Red
val Warning = Color(0xFFF59E0B)  // Amber
val Info = Color(0xFF3B82F6)  // Blue

// Neutral Colors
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

// Training Status Colors
val StatusScheduled = Color(0xFF3B82F6)  // Blue
val StatusInProgress = Color(0xFFF59E0B)  // Amber
val StatusCompleted = Color(0xFF10B981)  // Green
val StatusCancelled = Color(0xFF6B7280)  // Gray

// Progress Trend Colors
val TrendImproving = Color(0xFF10B981)  // Green
val TrendStable = Color(0xFF3B82F6)  // Blue
val TrendDeclining = Color(0xFFEF4444)  // Red

// Chart Colors (for statistics)
val ChartColor1 = Color(0xFF2563EB)  // Electric Blue
val ChartColor2 = Color(0xFF10B981)  // Mint Green
val ChartColor3 = Color(0xFFF59E0B)  // Amber
val ChartColor4 = Color(0xFFEF4444)  // Red
val ChartColor5 = Color(0xFF8B5CF6)  // Purple

// =========================================================================
// LIGHT MODE — tonal containers (replace the old "dark navy as container")
// =========================================================================
val LightPrimaryContainer    = Color(0xFFDBEAFE)  // blue-100  — airy tint
val LightOnPrimaryContainer  = Color(0xFF1E3A8A)  // blue-900  — high contrast
val LightSecondaryContainer  = Color(0xFFD1FAE5)  // emerald-100
val LightOnSecondaryContainer = Color(0xFF065F46) // emerald-900

// =========================================================================
// DARK MODE PALETTE — Slate system (blue-gray, cohesive with Electric Blue)
// =========================================================================

// Surfaces (bigger delta between surface and background → cards are visible)
val DarkBackground      = Color(0xFF0F172A)  // slate-900
val DarkSurface         = Color(0xFF1E293B)  // slate-800  — clearly distinct
val DarkSurfaceVariant  = Color(0xFF334155)  // slate-700  — raised elements
val DarkOnBackground    = Color(0xFFE2E8F0)  // slate-200
val DarkOnSurface       = Color(0xFFE2E8F0)  // slate-200
val DarkOnSurfaceVariant = Color(0xFF94A3B8) // slate-400

// Primary
val DarkPrimary             = Color(0xFF93C5FD)  // blue-300  — visible on dark
val DarkOnPrimary           = Color(0xFF1E3A8A)  // blue-900
val DarkPrimaryContainer    = Color(0xFF1E40AF)  // blue-800  — rich, stands out
val DarkOnPrimaryContainer  = Color(0xFFBFDBFE)  // blue-200  — high contrast

// Secondary
val DarkSecondary              = Color(0xFF6EE7B7)  // emerald-300
val DarkOnSecondary            = Color(0xFF064E3B)  // emerald-900
val DarkSecondaryContainer     = Color(0xFF065F46)  // emerald-900
val DarkOnSecondaryContainer   = Color(0xFFA7F3D0)  // emerald-200

// Error
val DarkError              = Color(0xFFFF3B3B)  // vivid red — clearly visible on dark surfaces
val DarkErrorContainer     = Color(0xFF7F1D1D)  // red-900
val DarkOnErrorContainer   = Color(0xFFFCA5A5)  // red-300

// Outlines
val DarkOutline        = Color(0xFF475569)  // slate-600
val DarkOutlineVariant = Color(0xFF334155)  // slate-700

// Tonal surface containers (prevent M3 from computing bluish tints in dark mode)
val DarkSurfaceDim              = Color(0xFF0F172A)  // slate-900  — dimmest surface
val DarkSurfaceBright           = Color(0xFF334155)  // slate-700  — brightest surface
val DarkSurfaceContainerLowest  = Color(0xFF0A1122)  // darker than background
val DarkSurfaceContainerLow     = Color(0xFF1E293B)  // slate-800  — ElevatedCard default
val DarkSurfaceContainer        = Color(0xFF243040)  // between slate-800 and slate-700
val DarkSurfaceContainerHigh    = Color(0xFF334155)  // slate-700
val DarkSurfaceContainerHighest = Color(0xFF475569)  // slate-600
