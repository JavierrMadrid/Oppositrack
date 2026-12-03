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

private data class PrivacySection(
    val title: String,
    val body: String
)

private val privacySections = listOf(
    PrivacySection(
        title = "1. Responsable del tratamiento",
        body = "El responsable del tratamiento de tus datos es Javier Madrid Alba, " +
            "con correo de contacto oppositrack.soporte@gmail.com. Oppositrack es una " +
            "aplicación para preparar las pruebas físicas de oposiciones en España."
    ),
    PrivacySection(
        title = "2. Datos que recopilamos",
        body = "Tratamos los datos que nos facilitas al registrarte y usar la app: " +
            "nombre, correo electrónico, rol (cliente o entrenador), oposición, fecha de " +
            "examen, edad, género, información adicional que decidas escribir, foto de " +
            "perfil, entrenamientos, ejercicios, resultados de pruebas físicas, objetivos, " +
            "grupos, mensajes del chat, notificaciones y el token del dispositivo para " +
            "enviar push. También registramos datos técnicos básicos necesarios para la " +
            "seguridad y el funcionamiento del servicio."
    ),
    PrivacySection(
        title = "3. Finalidades y bases jurídicas",
        body = "Usamos tus datos para prestarte el servicio y gestionar tu cuenta " +
            "(ejecución de un contrato), para que el entrenador que elijas pueda seguir tu " +
            "progreso y asignarte entrenamientos (ejecución del contrato y consentimiento), " +
            "para enviarte notificaciones relacionadas con el servicio (ejecución del " +
            "contrato), para proteger la app frente a abusos y fraudes (interés legítimo) y " +
            "para cumplir obligaciones legales. No usamos tus datos para publicidad ni los " +
            "vendemos."
    ),
    PrivacySection(
        title = "4. Datos de salud y consentimiento",
        body = "Los datos físicos y de entrenamiento pueden revelar información sobre tu " +
            "salud. Al registrarlos, prestas tu consentimiento explícito para que los " +
            "tratemos con la finalidad de hacer seguimiento de tu preparación física. " +
            "Puedes retirar ese consentimiento en cualquier momento borrando los datos " +
            "correspondientes o tu cuenta. Oppositrack no es un servicio médico ni " +
            "sustituye el consejo de un profesional sanitario."
    ),
    PrivacySection(
        title = "5. Destinatarios y encargados",
        body = "Para prestar el servicio utilizamos proveedores que actúan como encargados " +
            "del tratamiento: Supabase (base de datos, autenticación y almacenamiento), " +
            "Google (inicio de sesión con Google) y Firebase (notificaciones push). Estos " +
            "proveedores solo acceden a los datos necesarios para prestar sus servicios y " +
            "están sujetos a sus propios términos y medidas de seguridad. No cedemos tus " +
            "datos a terceros salvo obligación legal."
    ),
    PrivacySection(
        title = "6. Transferencias internacionales",
        body = "Supabase aloja la base de datos en la región de Fráncfort (Unión Europea). " +
            "Google y Firebase pueden tratar datos fuera del Espacio Económico Europeo. " +
            "Cuando ocurre, se aplican las garantías previstas en el RGPD, como las " +
            "cláusulas contractuales tipo de la Comisión Europea."
    ),
    PrivacySection(
        title = "7. Conservación",
        body = "Conservamos los datos de tu cuenta mientras la mantengas activa. Las " +
            "notificaciones in-app se eliminan automáticamente a los 30 días. Cuando " +
            "borras tu cuenta, eliminamos tu perfil y los datos asociados; las copias de " +
            "seguridad pueden conservarse durante el plazo técnico necesario para " +
            "restaurar el servicio y se eliminan después. Los registros técnicos se " +
            "conservan el tiempo imprescindible para seguridad y diagnóstico."
    ),
    PrivacySection(
        title = "8. Tus derechos",
        body = "Puedes ejercer tus derechos de acceso, rectificación, supresión, " +
            "limitación, oposición y portabilidad, así como retirar tu consentimiento. " +
            "Desde Ajustes → Privacidad y datos puedes exportar todos tus datos en JSON y " +
            "eliminar tu cuenta. También puedes escribir a oppositrack.soporte@gmail.com. " +
            "Si consideras que no hemos atendido correctamente tu solicitud, puedes " +
            "reclamar ante la Agencia Española de Protección de Datos (www.aepd.es)."
    ),
    PrivacySection(
        title = "9. Seguridad",
        body = "Aplicamos medidas técnicas y organizativas para proteger tus datos: " +
            "conexiones cifradas HTTPS, control de acceso por filas (RLS) en la base de " +
            "datos, separación de roles y acceso restringido a los servicios de " +
            "administración. Ningún sistema es completamente infalible, pero revisamos " +
            "periódicamente la configuración y los permisos."
    ),
    PrivacySection(
        title = "10. Menores de edad",
        body = "Oppositrack está dirigida a personas mayores de 18 años. Si eres menor, " +
            "necesitas la autorización de tu padre, madre o tutor legal. Si detectamos una " +
            "cuenta de un menor sin autorización, la eliminaremos."
    ),
    PrivacySection(
        title = "11. Cambios y contacto",
        body = "Podemos actualizar esta política para reflejar cambios en el servicio o en " +
            "la normativa. Publicaremos la versión vigente en la app y en la web. Para " +
            "cualquier duda sobre privacidad, escribe a oppositrack.soporte@gmail.com."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Política de privacidad") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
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
                text = "Política de Privacidad",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Última actualización: 3 de diciembre de 2026",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            privacySections.forEach { section ->
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = section.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
