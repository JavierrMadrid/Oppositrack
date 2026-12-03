package com.oppositrack.presentation.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import kotlinx.coroutines.launch

/** Ancho máximo del contenido: en tablet el onboarding sigue siendo legible. */
private val OnboardingMaxWidth = 480.dp

/** Alto a partir del cual reducimos el icono para que quepa en horizontal. */
private val CompactHeight = 420.dp

private data class OnboardingPage(
    val eyebrow: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

private val onboardingPages = listOf(
    OnboardingPage(
        eyebrow = "TU PLAN",
        title = "Tu oposición, con fecha",
        description = "Elige tu oposición y apunta la fecha del examen. " +
            "Tendrás la cuenta atrás siempre a la vista y un plan claro para llegar preparado.",
        icon = Icons.Rounded.EventAvailable
    ),
    OnboardingPage(
        eyebrow = "TU DÍA A DÍA",
        title = "Cada sesión cuenta",
        description = "Entrena con el modo sesión, registra cómo te has sentido con el RPE " +
            "y mira tu progreso crecer sesión a sesión.",
        icon = Icons.Rounded.FitnessCenter
    ),
    OnboardingPage(
        eyebrow = "EN EQUIPO",
        title = "Tu entrenador y tú",
        description = "Comparte grupos, habla por chat y recibe entrenamientos a tu medida " +
            "con plantillas que se reutilizan en segundos.",
        icon = Icons.Rounded.Groups
    )
)

/**
 * Onboarding de primer registro (F-22).
 *
 * Tres páginas sin imágenes externas; se muestra una sola vez tras crear la
 * cuenta y no se persiste ningún flag: los usuarios existentes nunca lo ven
 * porque solo se navega aquí desde el registro.
 *
 * @param onFinish se pulsa "Empezar" en la última página.
 * @param onSkip se pulsa "Saltar" en cualquier página.
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onSkip: () -> Unit
) {
    val pages = remember { onboardingPages }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    Scaffold(contentWindowInsets = WindowInsets(0)) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = OnboardingMaxWidth),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Oppositrack",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = onSkip) {
                    Text("Saltar")
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = OnboardingMaxWidth)
                    .fillMaxWidth(),
                pageSpacing = Spacing.lg
            ) { pageIndex ->
                OnboardingPageContent(page = pages[pageIndex])
            }

            PageIndicator(
                pagerState = pagerState,
                pageCount = pages.size,
                modifier = Modifier.padding(vertical = Spacing.md)
            )

            Button(
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .widthIn(max = OnboardingMaxWidth)
                    .fillMaxWidth()
                    .heightIn(min = Sizes.buttonMinHeight),
                shape = ButtonShape
            ) {
                Text(
                    text = if (isLastPage) "Empezar" else "Siguiente",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val iconSize = if (maxHeight < CompactHeight) 64.dp else 96.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            ModernCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentPadding = Spacing.xxxl
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    // Icono decorativo: el texto de la página ya explica el mensaje.
                    Icon(
                        imageVector = page.icon,
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = page.eyebrow,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = page.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PageIndicator(
    pagerState: PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.semantics {
            contentDescription = "Página ${pagerState.currentPage + 1} de $pageCount"
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val selected = pagerState.currentPage == index
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 8.dp,
                label = "onboardingPageIndicatorWidth"
            )
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
    }
}
