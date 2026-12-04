package com.oppositrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.Sizes

/** Ancho de ventana (dp) a partir del cual maestro y detalle caben juntos. */
const val TwoPaneBreakpointDp: Float = 840f

/** Proporción del ancho de ventana que ocupa el panel maestro. */
private const val MasterPaneWidthFraction = 0.32f

/** Límites del panel maestro: ni una columna ahogada ni un panel desproporcionado. */
private const val MasterPaneMinWidthDp = 360f
private const val MasterPaneMaxWidthDp = 420f

/**
 * V-05 · decide si una ventana tiene ancho suficiente para mostrar maestro y
 * detalle a la vez. Función pura para poder cubrir el umbral con tests.
 */
fun shouldUseTwoPane(widthDp: Float): Boolean = widthDp >= TwoPaneBreakpointDp

/**
 * Ancho del panel maestro para una ventana dada: proporcional al ancho, pero
 * siempre dentro de [360, 420] dp.
 */
fun masterPaneWidthDp(windowWidthDp: Float): Float =
    (windowWidthDp * MasterPaneWidthFraction)
        .coerceIn(MasterPaneMinWidthDp, MasterPaneMaxWidthDp)

/**
 * V-05 · layout maestro-detalle.
 *
 * A partir de [TwoPaneBreakpointDp] de ancho disponible pinta el maestro a la
 * izquierda (con un divisor hairline) y el detalle a la derecha. Por debajo del
 * umbral ejecuta [narrow] (o el propio maestro si no se indica), de modo que las
 * pantallas conservan exactamente su comportamiento de una columna.
 *
 * @param master Panel maestro, normalmente una lista.
 * @param detail Panel de detalle de la selección.
 * @param narrow Contenido alternativo en ventanas estrechas. Si es null solo se
 *   pinta el maestro.
 * @param useTwoPane Decisión ya calculada por el contenedor. Si es null se toma
 *   a partir del ancho medido por el propio layout.
 */
@Composable
fun TwoPaneLayout(
    master: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    narrow: (@Composable () -> Unit)? = null,
    useTwoPane: Boolean? = null
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Se captura fuera de los ámbitos de Row/Column: BoxWithConstraintsScope
        // es un scope marcado y no se puede usar como receptor implícito dentro.
        val windowWidth = maxWidth.value
        val twoPane = useTwoPane ?: shouldUseTwoPane(windowWidth)
        if (twoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(masterPaneWidthDp(windowWidth).dp)
                        .fillMaxHeight()
                        // Tinte suave para separar el maestro del detalle sin
                        // depender solo del divisor.
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    master()
                }
                VerticalDivider(
                    thickness = Sizes.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    detail()
                }
            }
        } else {
            (narrow ?: master)()
        }
    }
}
