package com.oppositrack.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Shape system for OpposiTrack app
 * Modern rounded corners for cards and components
 */

val Shapes = Shapes(
    // Small components (chips, small buttons)
    small = RoundedCornerShape(8.dp),

    // Medium components (standard cards, dialogs)
    medium = RoundedCornerShape(16.dp),

    // Large components (full-screen modals, large cards)
    large = RoundedCornerShape(24.dp),

    // Extra large (hero cards, feature cards)
    extraLarge = RoundedCornerShape(28.dp)
)

// Custom shapes for specific components
val CardShape = RoundedCornerShape(16.dp)
val ButtonShape = RoundedCornerShape(50)  // Pill shape
val BottomSheetShape = RoundedCornerShape(
    topStart = 28.dp,
    topEnd = 28.dp,
    bottomStart = 0.dp,
    bottomEnd = 0.dp
)
val ChipShape = RoundedCornerShape(50)  // Pill shape
val TextFieldShape = RoundedCornerShape(12.dp)
