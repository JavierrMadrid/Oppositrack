package com.oppositrack.presentation.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.components.ModernCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPrivacy: (() -> Unit)? = null
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Términos y condiciones") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Términos y Condiciones de Uso",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Última actualización: 3 de diciembre de 2026",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "1. Aceptación de los términos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Al acceder y utilizar la aplicación Oppositrack, aceptas estar vinculado por estos Términos y Condiciones de Uso. Si no estás de acuerdo con alguno de estos términos, no debes utilizar la aplicación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "2. Descripción del servicio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Oppositrack es una aplicación de seguimiento de entrenamiento físico orientada a personas que se preparan oposiciones en España. La aplicación permite registrar sesiones de entrenamiento, consultar pruebas físicas y hacer un seguimiento del progreso.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "3. Información sobre oposiciones",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "La información sobre oposiciones, pruebas físicas y requisitos mínimos que se muestra en la aplicación se recopila a partir de fuentes oficiales de los organismos convocantes. Sin embargo, los procesos selectivos pueden actualizarse mediante nuevas órdenes ministeriales, resoluciones o circulares, por lo que Oppositrack no garantiza que la información esté completamente actualizada en todo momento. Te recomendamos verificar siempre los requisitos en la convocatoria oficial correspondiente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "4. Privacidad y datos personales",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Tus datos personales son tratados de acuerdo con la legislación vigente en materia de protección de datos (RGPD y LOPDGDD). Solo recopilamos los datos necesarios para el funcionamiento del servicio y no los compartimos con terceros sin tu consentimiento. Los datos físicos y de entrenamiento pueden revelar información sobre tu salud, por lo que los tratamos con tu consentimiento explícito y únicamente para hacer seguimiento de tu preparación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onNavigateToPrivacy != null) {
                        TextButton(onClick = onNavigateToPrivacy) {
                            Text("Ver política de privacidad completa")
                        }
                    }
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "5. Limitación de responsabilidad",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Oppositrack no se hace responsable de lesiones, daños físicos o cualquier otro perjuicio derivado del uso de la información o los planes de entrenamiento registrados en la aplicación. Siempre consulta con un profesional de la salud o del deporte antes de iniciar cualquier programa de entrenamiento.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "6. Cuenta, datos y supresión",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Puedes exportar todos tus datos en formato JSON desde Ajustes → Privacidad y datos. También puedes eliminar tu cuenta desde esa misma pantalla; la eliminación borra tu perfil, entrenamientos, resultados, mensajes, grupos y notificaciones, y no se puede deshacer. Las copias de seguridad pueden conservarse durante el plazo técnico necesario y se eliminan después.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "7. Edad y uso responsable",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Oppositrack está dirigida a personas mayores de 18 años. Si eres menor, necesitas la autorización de tu padre, madre o tutor legal. La app no ofrece consejo médico ni sustituye a un profesional sanitario o deportivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "8. Modificaciones",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Podemos actualizar estos términos para reflejar cambios en el servicio o en la normativa. La versión vigente estará disponible en la app y en la web. Si el cambio es relevante, lo comunicaremos dentro de la aplicación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "9. Contacto",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Para cualquier consulta sobre estos términos o sobre privacidad, puedes contactar con nosotros en: oppositrack.soporte@gmail.com",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
