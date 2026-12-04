package com.oppositrack.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.UserRole
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.rememberShareLauncher
import org.koin.compose.viewmodel.koinViewModel

/**
 * Profile screen showing user information and settings
 *
 * Features:
 * - User avatar (initials-based)
 * - Name, email, role badge
 * - Subscription information
 * - Role-specific actions
 * - Logout functionality
 *
 * @param viewModel ProfileViewModel
 * @param onLogout Callback when user logs out
 * @param onEditProfile Callback to navigate to edit profile
 * @param onManageGroups Callback to navigate to manage groups (TRAINER only)
 * @param onInviteClient Callback to navigate to invite client screen (TRAINER only)
 * @param onSelectOpposition Callback to navigate to opposition selection (CLIENT only)
 * @param onViewTrainer Callback to view assigned trainer info (CLIENT only)
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onLogout: (() -> Unit)? = null,
    onEditProfile: (() -> Unit)? = null,
    onNotifications: (() -> Unit)? = null,
    onAchievements: (() -> Unit)? = null,
    onCalls: (() -> Unit)? = null,
    onManageGroups: (() -> Unit)? = null,
    onSelectOpposition: (() -> Unit)? = null,
    onViewTrainer: (() -> Unit)? = null,
    // P-07 · historial de solicitudes de ajuste del cliente
    onAdjustmentRequests: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val share = rememberShareLauncher()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.onEvent(ProfileEvent.Refresh)
    }

    // When the ViewModel has a ready-to-share invitation code, open the native share sheet
    LaunchedEffect(state.pendingShareCode) {
        state.pendingShareCode?.let { code ->
            share(
                "¡${state.userName} te invita a Oppositrack!\n\n" +
                "Descarga la app:\n" +
                "• Android: https://play.google.com/store/apps/details?id=com.oppositrack\n" +
                "• iOS: https://apps.apple.com/app/id-oppositrack\n\n" +
                "Usa el siguiente código de invitación: $code\n" +
                "en el apartado \"Mi entrenador\" de la app."
            )
            viewModel.onEvent(ProfileEvent.ClearShareCode)
        }
    }

    // Show Snackbar when invitation creation fails
    LaunchedEffect(state.shareError) {
        state.shareError?.let { error ->
            snackbarHostState.showSnackbar(error)
            viewModel.onEvent(ProfileEvent.ClearShareError)
        }
    }

    // Auto-dismiss success state after a short delay
    LaunchedEffect(state.invitationSuccess) {
        if (state.invitationSuccess) {
            kotlinx.coroutines.delay(100)
            viewModel.onEvent(ProfileEvent.ClearInvitationSuccess)
        }
    }

    // Client: enter trainer invitation code dialog
    if (state.showInvitationDialog) {
        TrainerInvitationDialog(
            code = state.invitationCodeInput,
            error = state.invitationError,
            isLoading = state.isAcceptingInvitation,
            onCodeChange = { viewModel.onEvent(ProfileEvent.InvitationCodeChanged(it)) },
            onConfirm = { viewModel.onEvent(ProfileEvent.AcceptInvitation) },
            onDismiss = { viewModel.onEvent(ProfileEvent.DismissInvitationDialog) }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(ProfileEvent.Refresh) }
                    )
                }
                else -> {
                    ProfileContent(
                        state = state,
                        onEditProfile = onEditProfile,
                        onNotifications = onNotifications,
                        onAchievements = onAchievements,
                        onCalls = onCalls,
                        onManageGroups = onManageGroups,
                        onInviteClient = if (!state.isCreatingInvitation) {
                            { viewModel.onEvent(ProfileEvent.InviteClient) }
                        } else null,
                        onSelectOpposition = onSelectOpposition,
                        onViewTrainer = onViewTrainer,
                        onAdjustmentRequests = onAdjustmentRequests,
                        onEnterInvitationCode = { viewModel.onEvent(ProfileEvent.ShowInvitationDialog) },
                        onSettings = onSettings,
                        onLogout = onLogout
                    )
                }
            }
        }
    }
}

/**
 * Main profile content
 */
@Composable
private fun ProfileContent(
    state: ProfileState,
    onEditProfile: (() -> Unit)?,
    onNotifications: (() -> Unit)?,
    onAchievements: (() -> Unit)?,
    onCalls: (() -> Unit)?,
    onManageGroups: (() -> Unit)?,
    onInviteClient: (() -> Unit)?,
    onSelectOpposition: (() -> Unit)?,
    onViewTrainer: (() -> Unit)?,
    onAdjustmentRequests: (() -> Unit)?,
    onEnterInvitationCode: (() -> Unit)?,
    onSettings: (() -> Unit)?,
    onLogout: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        // Header with avatar and user info
        UserHeaderSection(
            userName = state.userName,
            userEmail = state.userEmail,
            userRole = state.userRole,
            profileImageUrl = state.user?.profileImageUrl
        )

        // Subscription info card
        SubscriptionCard(
            subscriptionType = state.subscriptionType,
            userRole = state.userRole
        )

        // Clientes: acceso al catálogo de logros (F-23)
        if (!state.isTrainer) {
            ModernCard {
                Text(
                    text = "Tu progreso",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = Spacing.sm)
                )

                SettingItem(
                    icon = Icons.Default.EmojiEvents,
                    title = "Logros",
                    subtitle = "Consulta los hitos que ya has conseguido",
                    onClick = onAchievements
                )
            }
        }

        // Role-specific actions
        if (state.isTrainer) {
            // TRAINER-specific options
            ModernCard {
                Text(
                    text = "Gestión de Clientes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = Spacing.sm)
                )

                SettingItem(
                    icon = Icons.Default.Groups,
                    title = "Mis Grupos",
                    subtitle = "Administra grupos y asigna clientes",
                    onClick = onManageGroups
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

                SettingItem(
                    icon = Icons.Default.PersonAdd,
                    title = "Invitar Cliente",
                    subtitle = if (state.isCreatingInvitation) "Generando código..." else "Comparte tu código de invitación",
                    onClick = onInviteClient
                )
            }
        } else {
            // CLIENT-specific options
            ModernCard {
                Text(
                    text = "Configuración",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = Spacing.sm)
                )

                SettingItem(
                    icon = Icons.Default.School,
                    title = "Mi Oposición",
                    subtitle = state.oppositionName ?: "Selecciona tu oposición objetivo",
                    onClick = onSelectOpposition
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

                SettingItem(
                    icon = Icons.Default.Person,
                    title = "Mi Entrenador",
                    subtitle = if (state.hasTrainerAssigned) state.trainerName else "Sin asignar",
                    onClick = if (state.hasTrainerAssigned) onViewTrainer else null
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

                // P-07 · historial de ajustes pedidos al entrenador
                SettingItem(
                    icon = Icons.Default.Tune,
                    title = "Mis solicitudes",
                    subtitle = "Ajustes que has pedido a tu entrenador",
                    onClick = onAdjustmentRequests
                )

                if (!state.hasTrainerAssigned) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

                    SettingItem(
                        icon = Icons.Default.QrCodeScanner,
                        title = "¿Tienes un código de invitación?",
                        subtitle = "Introduce el código que te ha enviado tu entrenador",
                        onClick = onEnterInvitationCode
                    )
                }
            }
        }

        // Account settings
        ModernCard {
            Text(
                text = "Cuenta",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = Spacing.sm)
            )

            SettingItem(
                icon = Icons.Default.Edit,
                title = "Editar Perfil",
                subtitle = "Actualiza tu información personal",
                onClick = onEditProfile
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

            SettingItem(
                icon = Icons.Default.Campaign,
                title = "Convocatorias",
                subtitle = "Fechas oficiales y plazos de inscripción",
                onClick = onCalls
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

            SettingItem(
                icon = Icons.Default.Settings,
                title = "Ajustes",
                subtitle = "Contraseña, términos y contacto",
                onClick = onSettings
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

            SettingItem(
                icon = Icons.Default.Notifications,
                title = "Notificaciones",
                subtitle = "Ver tus notificaciones",
                onClick = onNotifications
            )
        }

        // Logout button
        Button(
            onClick = { onLogout?.invoke() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = ButtonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = androidx.compose.ui.graphics.Color.White
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text(
                text = "Cerrar Sesión",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        // App version (optional)
        Text(
            text = "OpposiTrack v1.0.0 MVP",
            style = MaterialTheme.typography.bodySmall,
            // V-06 · opaco: con alpha 0.6 el contraste caía a ~2.9:1.
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.lg)
        )
    }
}

/**
 * User header section with avatar and basic info
 */
@Composable
private fun UserHeaderSection(
    userName: String,
    userEmail: String,
    userRole: UserRole,
    profileImageUrl: String?
) {
    ModernCard() {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Avatar: photo if available, otherwise initials
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (profileImageUrl != null) {
                    AsyncImage(
                        model = profileImageUrl,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = getInitials(userName),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // User name
            Text(
                text = userName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )

            // User email
            Text(
                text = userEmail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Role badge — informativo, no interactivo (antes era un chip pulsable sin acción)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = when (userRole) {
                    UserRole.CLIENT -> MaterialTheme.colorScheme.secondaryContainer
                    UserRole.TRAINER -> MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = when (userRole) {
                    UserRole.CLIENT -> MaterialTheme.colorScheme.onSecondaryContainer
                    UserRole.TRAINER -> MaterialTheme.colorScheme.onPrimaryContainer
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (userRole) {
                            UserRole.CLIENT -> Icons.Default.Person
                            UserRole.TRAINER -> Icons.Default.SportsKabaddi
                        },
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Text(
                        text = when (userRole) {
                            UserRole.CLIENT -> "Cliente"
                            UserRole.TRAINER -> "Entrenador"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Subscription information card
 */
@Composable
private fun SubscriptionCard(
    subscriptionType: SubscriptionType,
    userRole: UserRole
) {
    ModernCard(
        containerColor = when (subscriptionType) {
            SubscriptionType.FREE -> MaterialTheme.colorScheme.surfaceVariant
            SubscriptionType.TRAINER_BASIC -> MaterialTheme.colorScheme.primaryContainer
            SubscriptionType.TRAINER_PRO -> MaterialTheme.colorScheme.tertiaryContainer
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Suscripción",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = when (subscriptionType) {
                        SubscriptionType.FREE -> "Plan Gratuito"
                        SubscriptionType.TRAINER_BASIC -> "Trainer Básico"
                        SubscriptionType.TRAINER_PRO -> "Trainer Pro"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Icon(
                imageVector = when (subscriptionType) {
                    SubscriptionType.FREE -> Icons.Default.Star
                    SubscriptionType.TRAINER_BASIC, SubscriptionType.TRAINER_PRO -> Icons.Default.StarRate
                },
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = when (subscriptionType) {
                    SubscriptionType.FREE -> MaterialTheme.colorScheme.onSurfaceVariant
                    SubscriptionType.TRAINER_BASIC -> MaterialTheme.colorScheme.onPrimaryContainer
                    SubscriptionType.TRAINER_PRO -> MaterialTheme.colorScheme.onTertiaryContainer
                }
            )
        }

        // Upgrade hint for free users
        if (subscriptionType == SubscriptionType.FREE) {
            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.md))
            Text(
                text = "Mejora tu plan para acceder a funciones premium",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Individual setting item
 */
@Composable
private fun SettingItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = if (onClick != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                }
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (onClick != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onClick != null) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconLarge),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Error content with retry
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconExtraLarge),
            tint = MaterialTheme.colorScheme.error
        )

        Text(
            text = "Error al cargar perfil",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text("Reintentar")
        }
    }
}

/**
 * Get user initials from full name
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainerInvitationDialog(
    code: String,
    error: String?,
    isLoading: Boolean,
    onCodeChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.QrCodeScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Código de invitación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Introduce el código de invitación de 8 caracteres que te ha compartido tu entrenador para vincularte con él.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(Spacing.xs))
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    label = { Text("Código de invitación") },
                    placeholder = { Text("Ej: AB12CD34") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonShape,
                enabled = code.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Aceptar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Cancelar")
            }
        }
    )
}

private fun getInitials(name: String): String {
    if (name.isBlank()) return "?"

    val parts = name.trim().split(" ")
    return when {
        parts.size >= 2 -> {
            // First and last name initials
            "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        }
        else -> {
            // Just first letter (or first two if single word)
            val firstPart = parts.first()
            if (firstPart.length >= 2) {
                firstPart.take(2).uppercase()
            } else {
                firstPart.first().uppercaseChar().toString()
            }
        }
    }
}
