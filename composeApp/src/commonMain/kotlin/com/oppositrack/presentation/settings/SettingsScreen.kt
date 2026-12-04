package com.oppositrack.presentation.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.util.rememberShareLauncher
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToChangePassword: () -> Unit,
    onNavigateToTerms: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToContact: () -> Unit,
    onAccountDeleted: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val share = rememberShareLauncher()
    val snackbarHostState = remember { SnackbarHostState() }
    var showReminderTimeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.exportedData) {
        state.exportedData?.let { json ->
            share(json)
            viewModel.onEvent(SettingsEvent.ExportConsumed)
        }
    }

    LaunchedEffect(state.accountDeleted) {
        if (state.accountDeleted) onAccountDeleted()
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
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
            ModernCard {
                Text(
                    text = "Cuenta",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                SettingsItem(
                    icon = Icons.Default.Lock,
                    title = "Cambiar contraseña",
                    subtitle = "Actualiza tu contraseña de acceso",
                    onClick = onNavigateToChangePassword
                )
            }

            // P-20 · recordatorio diario local. Se programa/cancela al cambiar
            // el interruptor o la hora; el ViewModel persiste el ajuste.
            TrainingReminderSection(
                settings = state.reminder,
                onEnabledChange = {
                    viewModel.onEvent(SettingsEvent.SetReminderEnabled(it))
                },
                onChangeTime = { showReminderTimeDialog = true }
            )

            ModernCard {
                Text(
                    text = "Legal y Soporte",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                SettingsItem(
                    icon = Icons.Default.Description,
                    title = "Términos y condiciones",
                    subtitle = "Lee nuestros términos de uso",
                    onClick = onNavigateToTerms
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SettingsItem(
                    icon = Icons.Default.PrivacyTip,
                    title = "Política de privacidad",
                    subtitle = "Cómo tratamos y protegemos tus datos",
                    onClick = onNavigateToPrivacy
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SettingsItem(
                    icon = Icons.Default.SupportAgent,
                    title = "Contacto",
                    subtitle = "Consultas, sugerencias y soporte",
                    onClick = onNavigateToContact
                )
            }

            ModernCard {
                Text(
                    text = "Privacidad y datos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                SettingsItem(
                    icon = Icons.Default.Download,
                    title = "Exportar mis datos",
                    subtitle = "Descarga un JSON con toda tu información",
                    enabled = !state.isExporting,
                    onClick = { viewModel.onEvent(SettingsEvent.ExportData) },
                    trailing = {
                        if (state.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                SettingsItem(
                    icon = Icons.Default.DeleteForever,
                    title = "Eliminar cuenta",
                    subtitle = "Borra tu cuenta y todos tus datos",
                    tint = MaterialTheme.colorScheme.error,
                    titleColor = MaterialTheme.colorScheme.error,
                    enabled = !state.isDeleting,
                    onClick = { viewModel.onEvent(SettingsEvent.DeleteAccountClicked) }
                )
            }

            Text(
                text = "Responsable del tratamiento: Javier Madrid Alba · " +
                    "oppositrack.soporte@gmail.com",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (state.showDeleteDialog) {
        DeleteAccountDialog(
            state = state,
            onDismiss = { viewModel.onEvent(SettingsEvent.DismissDeleteDialog) },
            onConfirmationChanged = {
                viewModel.onEvent(SettingsEvent.DeleteConfirmationChanged(it))
            },
            onConfirm = { viewModel.onEvent(SettingsEvent.ConfirmDelete) }
        )
    }

    if (showReminderTimeDialog) {
        ReminderTimeDialog(
            initialHour = state.reminder.hour,
            initialMinute = state.reminder.minute,
            onDismiss = { showReminderTimeDialog = false },
            onConfirm = { hour, minute ->
                viewModel.onEvent(SettingsEvent.SetReminderTime(hour, minute))
                showReminderTimeDialog = false
            }
        )
    }
}

@Composable
private fun DeleteAccountDialog(
    state: SettingsState,
    onDismiss: () -> Unit,
    onConfirmationChanged: (String) -> Unit,
    onConfirm: () -> Unit
) {
    AppDialog(
        title = "Eliminar cuenta",
        subtitle = "Esta acción es permanente y no se puede deshacer.",
        icon = Icons.Default.Warning,
        onDismissRequest = { if (!state.isDeleting) onDismiss() },
        dismissible = !state.isDeleting,
        primaryAction = AppDialogAction(
            label = if (state.isDeleting) "Eliminando…" else "Eliminar cuenta",
            onClick = onConfirm,
            enabled = state.canConfirmDelete,
            loading = state.isDeleting,
            destructive = true
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss,
            enabled = !state.isDeleting
        )
    ) {
        Text(
            text = "Se borrarán tu perfil, entrenamientos, resultados, mensajes, " +
                "grupos y notificaciones.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AppTextField(
            value = state.deleteConfirmation,
            onValueChange = onConfirmationChanged,
            label = "Confirmación",
            placeholder = "ELIMINAR",
            supportingText = "Escribe ELIMINAR para confirmar.",
            enabled = !state.isDeleting,
            singleLine = true,
            isError = state.errorMessage != null
        )

        state.errorMessage?.let { FormError(text = it) }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = tint
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
