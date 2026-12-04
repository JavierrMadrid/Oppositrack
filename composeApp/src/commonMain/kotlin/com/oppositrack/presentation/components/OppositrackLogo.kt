package com.oppositrack.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.oppositrack.presentation.theme.Cobalt
import com.oppositrack.presentation.theme.Ink
import com.oppositrack.presentation.theme.Sizes

/**
 * Marca de Oppositrack: anillo cobalto con un hueco en la parte superior
 * derecha y un chevron ascendente, sobre un círculo tinta.
 *
 * Es la misma marca del icono de la app (`ic_launcher_foreground.xml`), pero
 * dibujada en Compose para que sea nítida en cualquier tamaño y en ambas
 * plataformas. Se usa en el splash de arranque.
 *
 * @param contentDescription descripción accesible; null si el logo es
 *   decorativo porque el nombre de la app ya aparece al lado.
 */
@Composable
fun OppositrackLogo(
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Ink)
            .border(
                width = Sizes.hairline,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.54f)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.40f
            val stroke = size.minDimension * 0.115f

            // Hueco de ~45° centrado en la parte superior derecha (315°).
            drawArc(
                color = Cobalt,
                startAngle = 337.5f,
                sweepAngle = 315f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            // Chevron ascendente, proporcional al anillo del icono.
            val chevronHalfWidth = radius * 0.31f
            val chevronRise = radius * 0.155f
            val chevron = Path().apply {
                moveTo(center.x - chevronHalfWidth, center.y + chevronRise)
                lineTo(center.x, center.y - chevronRise)
                lineTo(center.x + chevronHalfWidth, center.y + chevronRise)
            }
            drawPath(
                path = chevron,
                color = Cobalt,
                style = Stroke(
                    width = stroke * 0.69f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
