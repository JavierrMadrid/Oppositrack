package com.oppositrack.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

private object SkeletonDefaults {
    const val PulseDurationMillis = 1000
    const val MinAlpha = 0.35f
    const val MaxAlpha = 0.85f

    /** Alto de una línea de texto simulada. */
    val LineHeight = 12.dp

    /** Alto de un título de tarjeta simulado. */
    val TitleHeight = 18.dp

    /** Diámetro de los círculos (avatares, días de la racha). */
    val CircleSize = 40.dp

    /** Proporción del último renglón de un bloque de texto. */
    const val LastLineFraction = 0.6f
}

/**
 * Bloque gris con pulso de opacidad que ocupa el sitio del contenido mientras
 * carga.
 *
 * Es puramente decorativo: los lectores de pantalla lo ignoran
 * (`clearAndSetSemantics`). El contenedor de la pantalla se encarga de anunciar
 * "Cargando".
 *
 * @param modifier tamaño y posición del bloque.
 * @param shape forma del bloque; por defecto la pequeña del tema.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small
) {
    val pulse = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by pulse.animateFloat(
        initialValue = SkeletonDefaults.MinAlpha,
        targetValue = SkeletonDefaults.MaxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = SkeletonDefaults.PulseDurationMillis,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )

    Box(
        modifier = modifier
            .clearAndSetSemantics { }
            .clip(shape)
            .graphicsLayer { this.alpha = alpha }
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

/**
 * Línea de texto simulada. [widthFraction] va de 0 a 1 y se usa para que los
 * renglones no midan todos lo mismo.
 */
@Composable
fun SkeletonText(
    widthFraction: Float = 1f,
    modifier: Modifier = Modifier,
    height: Dp = SkeletonDefaults.LineHeight
) {
    SkeletonBox(
        modifier = modifier
            .fillMaxWidth(widthFraction.coerceIn(0f, 1f))
            .height(height),
        shape = MaterialTheme.shapes.extraSmall
    )
}

/**
 * Círculo simulado para avatares o tiras de días.
 */
@Composable
fun SkeletonCircle(
    modifier: Modifier = Modifier,
    size: Dp = SkeletonDefaults.CircleSize
) {
    SkeletonBox(
        modifier = modifier.size(size),
        shape = CircleShape
    )
}

/**
 * Tarjeta simulada con la misma silueta que [ModernCard]: un título opcional y
 * varias líneas de texto.
 *
 * @param lines número de renglones simulados.
 * @param showHeader si se dibuja la línea de título.
 */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 3,
    showHeader: Boolean = true
) {
    ModernCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (showHeader) {
                SkeletonText(
                    widthFraction = 0.45f,
                    height = SkeletonDefaults.TitleHeight
                )
            }
            repeat(lines.coerceAtLeast(0)) { index ->
                val isLastLine = lines > 1 && index == lines - 1
                SkeletonText(
                    widthFraction = if (isLastLine) SkeletonDefaults.LastLineFraction else 1f
                )
            }
        }
    }
}

/**
 * Fila de métricas simulada (valor + etiqueta), como el resumen de Estadísticas
 * o los totales de Inicio.
 */
@Composable
fun SkeletonMetricRow(
    modifier: Modifier = Modifier,
    count: Int = 3
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        repeat(count.coerceAtLeast(1)) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                SkeletonText(
                    widthFraction = 0.5f,
                    height = SkeletonDefaults.TitleHeight
                )
                SkeletonText(widthFraction = 0.7f)
            }
        }
    }
}
