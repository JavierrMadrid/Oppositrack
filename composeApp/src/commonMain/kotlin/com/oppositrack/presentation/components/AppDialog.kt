package com.oppositrack.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.CardShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * Acción de un [AppDialog].
 *
 * La principal se pinta como botón lleno a ancho completo; la secundaria, como
 * acción de texto debajo. [destructive] usa el error del tema y [loading]
 * bloquea el botón mientras muestra el progreso.
 */
@Immutable
data class AppDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val loading: Boolean = false,
    val destructive: Boolean = false
)

private object AppDialogDefaults {
    val maxWidth = 440.dp
    val iconContainerSize = 44.dp
}

/**
 * Contenedor de diálogo de Oppositrack.
 *
 * Sustituye al [androidx.compose.material3.AlertDialog] en formularios y
 * avisos con contenido propio: cabecera con jerarquía (antetítulo, título y
 * descripción), cuerpo desplazable con ritmo vertical amplio y acciones
 * apiladas donde solo hay un botón lleno. En tablet se limita a 440 dp para
 * que no se estire como una pantalla.
 *
 * Las acciones no esconden el estado: si [AppDialogAction.loading] está
 * activo, el botón se deshabilita y muestra el progreso junto a la etiqueta.
 *
 * @param dismissible si es false, ni el fondo ni el gesto de atrás cierran el
 *   diálogo y no se pinta la X de la cabecera.
 */
@Composable
fun AppDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    dismissible: Boolean = true,
    primaryAction: AppDialogAction? = null,
    secondaryAction: AppDialogAction? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = AppDialogDefaults.maxWidth)
                .padding(vertical = Spacing.xl)
                .imePadding(),
            shape = CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(Sizes.hairline, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxl)
            ) {
                DialogHeader(
                    title = title,
                    eyebrow = eyebrow,
                    subtitle = subtitle,
                    icon = icon,
                    dismissible = dismissible,
                    onDismissRequest = onDismissRequest
                )

                if (content != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xl)
                    ) {
                        content()
                    }
                }

                if (primaryAction != null || secondaryAction != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        primaryAction?.let { DialogPrimaryAction(it) }
                        secondaryAction?.let { DialogSecondaryAction(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeader(
    title: String,
    eyebrow: String?,
    subtitle: String?,
    icon: ImageVector?,
    dismissible: Boolean,
    onDismissRequest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top
    ) {
        if (icon != null) {
            Surface(
                modifier = Modifier.size(AppDialogDefaults.iconContainerSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconLarge),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            eyebrow?.let {
                Text(
                    text = it.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs)
                )
            }
        }

        if (dismissible) {
            IconButton(
                onClick = onDismissRequest,
                modifier = Modifier.size(Sizes.touchTarget)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DialogPrimaryAction(action: AppDialogAction) {
    Button(
        onClick = action.onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.buttonMinHeight),
        enabled = action.enabled && !action.loading,
        shape = ButtonShape,
        colors = if (action.destructive) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors()
        }
    ) {
        if (action.loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Sizes.iconSmall),
                strokeWidth = 2.dp,
                color = if (action.destructive) {
                    MaterialTheme.colorScheme.onError
                } else {
                    MaterialTheme.colorScheme.onPrimary
                }
            )
            Text(
                text = action.label,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = Spacing.sm)
            )
        } else {
            Text(
                text = action.label,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun DialogSecondaryAction(action: AppDialogAction) {
    TextButton(
        onClick = action.onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
        enabled = action.enabled && !action.loading
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
