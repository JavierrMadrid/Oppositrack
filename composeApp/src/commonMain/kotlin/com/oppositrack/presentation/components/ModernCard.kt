package com.oppositrack.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.CardShape

/**
 * Modern elevated card component with default styling
 *
 * Features:
 * - Rounded corners (16.dp by default)
 * - Soft shadow (elevation = 2.dp)
 * - White surface color
 * - Internal padding (16.dp by default)
 *
 * Usage:
 * ```
 * ModernCard {
 *     Text("Content here")
 * }
 * ```
 *
 * @param modifier Modifier to be applied to the card
 * @param shape Shape of the card (default: CardShape = RoundedCornerShape(16.dp))
 * @param containerColor Background color of the card
 * @param elevation Shadow elevation of the card
 * @param contentPadding Internal padding for the content
 * @param onClick Optional click handler (makes card clickable)
 * @param content Content to be displayed inside the card
 */
@Composable
fun ModernCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 2.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        ElevatedCard(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.elevatedCardColors(
                containerColor = containerColor
            ),
            elevation = CardDefaults.elevatedCardElevation(
                defaultElevation = elevation
            )
        ) {
            Column(
                modifier = Modifier.padding(contentPadding)
            ) {
                content()
            }
        }
    } else {
        ElevatedCard(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.elevatedCardColors(
                containerColor = containerColor
            ),
            elevation = CardDefaults.elevatedCardElevation(
                defaultElevation = elevation
            )
        ) {
            Column(
                modifier = Modifier.padding(contentPadding)
            ) {
                content()
            }
        }
    }
}
