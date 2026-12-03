package com.oppositrack.presentation.theme

import androidx.compose.ui.unit.dp

/**
 * Spacing scale (4 dp base). Use these instead of scattering raw dp values
 * through feature screens and components.
 */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/**
 * Shared component sizes that are not part of the spacing rhythm.
 */
object Sizes {
    val touchTarget = 48.dp
    val iconSmall = 16.dp
    val iconMedium = 20.dp
    val iconLarge = 24.dp

    /** Icono de estados vacíos / de error, protagonista de la pantalla. */
    val iconExtraLarge = 64.dp
    val buttonMinHeight = 52.dp
    val hairline = 1.dp
}
