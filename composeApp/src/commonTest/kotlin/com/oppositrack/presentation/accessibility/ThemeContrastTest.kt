package com.oppositrack.presentation.accessibility

import androidx.compose.ui.graphics.Color
import com.oppositrack.presentation.theme.DarkBackground
import com.oppositrack.presentation.theme.DarkError
import com.oppositrack.presentation.theme.DarkOnBackground
import com.oppositrack.presentation.theme.DarkOnError
import com.oppositrack.presentation.theme.DarkOnPrimary
import com.oppositrack.presentation.theme.DarkOnPrimaryContainer
import com.oppositrack.presentation.theme.DarkOnSecondary
import com.oppositrack.presentation.theme.DarkOnSecondaryContainer
import com.oppositrack.presentation.theme.DarkOnSurface
import com.oppositrack.presentation.theme.DarkOnSurfaceVariant
import com.oppositrack.presentation.theme.DarkOnTertiary
import com.oppositrack.presentation.theme.DarkOnTertiaryContainer
import com.oppositrack.presentation.theme.DarkPrimary
import com.oppositrack.presentation.theme.DarkPrimaryContainer
import com.oppositrack.presentation.theme.DarkSecondary
import com.oppositrack.presentation.theme.DarkSecondaryContainer
import com.oppositrack.presentation.theme.DarkSurface
import com.oppositrack.presentation.theme.DarkSurfaceVariant
import com.oppositrack.presentation.theme.DarkTertiary
import com.oppositrack.presentation.theme.DarkTertiaryContainer
import com.oppositrack.presentation.theme.LightBackground
import com.oppositrack.presentation.theme.LightError
import com.oppositrack.presentation.theme.LightOnBackground
import com.oppositrack.presentation.theme.LightOnError
import com.oppositrack.presentation.theme.LightOnPrimary
import com.oppositrack.presentation.theme.LightOnPrimaryContainer
import com.oppositrack.presentation.theme.LightOnSecondary
import com.oppositrack.presentation.theme.LightOnSecondaryContainer
import com.oppositrack.presentation.theme.LightOnSurface
import com.oppositrack.presentation.theme.LightOnSurfaceVariant
import com.oppositrack.presentation.theme.LightOnTertiary
import com.oppositrack.presentation.theme.LightOnTertiaryContainer
import com.oppositrack.presentation.theme.LightPrimary
import com.oppositrack.presentation.theme.LightPrimaryContainer
import com.oppositrack.presentation.theme.LightSecondary
import com.oppositrack.presentation.theme.LightSecondaryContainer
import com.oppositrack.presentation.theme.LightSurface
import com.oppositrack.presentation.theme.LightSurfaceVariant
import com.oppositrack.presentation.theme.LightTertiary
import com.oppositrack.presentation.theme.LightTertiaryContainer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-06 · el texto normal de la app debe cumplir WCAG 2.2 AA (>= 4.5:1).
 *
 * Se comprueban los pares rol/on-rol del tema claro y oscuro. Si un token
 * cambia de valor, este test avisa antes de que el contraste se degrade.
 */
class ThemeContrastTest {

    @Test
    fun knownExtremesMatchTheWcagFormula() {
        assertEquals(21.0, contrastRatio(Color.White, Color.Black), 0.01)
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Color.White, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Color.Black, Color.Black), 0.01)
    }

    @Test
    fun relativeLuminanceOfPureColors() {
        assertEquals(1.0, relativeLuminance(Color.White), 0.0001)
        assertEquals(0.0, relativeLuminance(Color.Black), 0.0001)
    }

    @Test
    fun lightThemeTextPairsMeetWcagAa() {
        assertPairsMeetAa(LIGHT_PAIRS)
    }

    @Test
    fun darkThemeTextPairsMeetWcagAa() {
        assertPairsMeetAa(DARK_PAIRS)
    }

    private fun assertPairsMeetAa(pairs: List<TextPair>) {
        pairs.forEach { pair ->
            val ratio = contrastRatio(pair.foreground, pair.background)
            assertTrue(
                ratio >= MIN_NORMAL_TEXT_CONTRAST,
                "${pair.name}: ${ratio.format()} < $MIN_NORMAL_TEXT_CONTRAST"
            )
        }
    }

    private fun Double.format(): String {
        val rounded = (this * 100).toInt() / 100.0
        return rounded.toString()
    }

    private data class TextPair(
        val name: String,
        val foreground: Color,
        val background: Color
    )

    private companion object {
        /** WCAG 2.2 AA para texto normal. */
        const val MIN_NORMAL_TEXT_CONTRAST = 4.5

        val LIGHT_PAIRS = listOf(
            TextPair("onSurface/surface", LightOnSurface, LightSurface),
            TextPair("onBackground/background", LightOnBackground, LightBackground),
            TextPair("onSurfaceVariant/surface", LightOnSurfaceVariant, LightSurface),
            TextPair("onSurfaceVariant/background", LightOnSurfaceVariant, LightBackground),
            TextPair("onSurfaceVariant/surfaceVariant", LightOnSurfaceVariant, LightSurfaceVariant),
            TextPair("onPrimary/primary", LightOnPrimary, LightPrimary),
            TextPair("onSecondary/secondary", LightOnSecondary, LightSecondary),
            TextPair("onTertiary/tertiary", LightOnTertiary, LightTertiary),
            TextPair("onError/error", LightOnError, LightError),
            TextPair("onPrimaryContainer/primaryContainer", LightOnPrimaryContainer, LightPrimaryContainer),
            TextPair("onSecondaryContainer/secondaryContainer", LightOnSecondaryContainer, LightSecondaryContainer),
            TextPair("onTertiaryContainer/tertiaryContainer", LightOnTertiaryContainer, LightTertiaryContainer)
        )

        val DARK_PAIRS = listOf(
            TextPair("onSurface/surface", DarkOnSurface, DarkSurface),
            TextPair("onBackground/background", DarkOnBackground, DarkBackground),
            TextPair("onSurfaceVariant/surface", DarkOnSurfaceVariant, DarkSurface),
            TextPair("onSurfaceVariant/background", DarkOnSurfaceVariant, DarkBackground),
            TextPair("onSurfaceVariant/surfaceVariant", DarkOnSurfaceVariant, DarkSurfaceVariant),
            TextPair("onPrimary/primary", DarkOnPrimary, DarkPrimary),
            TextPair("onSecondary/secondary", DarkOnSecondary, DarkSecondary),
            TextPair("onTertiary/tertiary", DarkOnTertiary, DarkTertiary),
            TextPair("onError/error", DarkOnError, DarkError),
            TextPair("onPrimaryContainer/primaryContainer", DarkOnPrimaryContainer, DarkPrimaryContainer),
            TextPair("onSecondaryContainer/secondaryContainer", DarkOnSecondaryContainer, DarkSecondaryContainer),
            TextPair("onTertiaryContainer/tertiaryContainer", DarkOnTertiaryContainer, DarkTertiaryContainer)
        )
    }
}
