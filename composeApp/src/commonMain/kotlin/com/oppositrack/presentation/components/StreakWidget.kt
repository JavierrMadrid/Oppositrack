package com.oppositrack.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppositrack.presentation.home.DayStreak
import com.oppositrack.presentation.theme.tabular

/**
 * 7-day streak widget
 * Shows 7 circles representing the last 7 days
 * - Green filled circle: Training completed
 * - Gray border circle: No training / not completed
 * - Today is highlighted with a ring
 *
 * @param streak List of 7 days with completion status
 */
@Composable
fun StreakWidget(
    streak: List<DayStreak>,
    modifier: Modifier = Modifier
) {
    ModernCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tu Racha",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Últimos 7 días",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Streak count
                val completedCount = streak.count { it.isCompleted }
                Text(
                    text = "$completedCount/7",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = if (completedCount >= 5) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                )
            }

            // 7 circles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                streak.forEach { day ->
                    DayCircle(
                        dayOfWeek = day.dayOfWeek,
                        isCompleted = day.isCompleted,
                        isToday = day.isToday
                    )
                }
            }
        }
    }
}

/**
 * Single day circle in the streak
 */
@Composable
private fun DayCircle(
    dayOfWeek: String,
    isCompleted: Boolean,
    isToday: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Day label
        Text(
            text = dayOfWeek,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = if (isToday) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
        )

        // Circle
        Box(
            modifier = Modifier
                .size(40.dp)
                .then(
                    if (isToday) {
                        // Today: add outer ring
                        Modifier.border(
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            shape = CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(if (isToday) 4.dp else 0.dp)
                .clip(CircleShape)
                .then(
                    if (isCompleted) {
                        // Completed: green filled
                        Modifier.background(MaterialTheme.colorScheme.secondary)
                    } else {
                        // Not completed: muted border
                        Modifier.border(
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = CircleShape
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Checkmark if completed
            if (isCompleted) {
                Text(
                    text = "✓",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
