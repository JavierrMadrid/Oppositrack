package com.oppositrack.presentation.auth.register

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.UserRole
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormSection
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.CardShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/** El formulario no se estira en tablet: se mantiene a una columna legible. */
private val RegisterFormMaxWidth = 440.dp

/**
 * Register screen UI
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    state: RegisterState,
    onEvent: (RegisterEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToTerms: () -> Unit = {},
    onNavigateToPrivacy: () -> Unit = {}
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (state.awaitingEmailVerification) "Verifica tu correo" else "Registro")
                },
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

        if (state.awaitingEmailVerification) {
            // Email verification pending screen
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(Spacing.xxxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Email,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconExtraLarge),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(Spacing.xxl))

                Text(
                    text = "Revisa tu correo",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                Text(
                    text = "Hemos enviado un enlace de verificación a " +
                        "«${state.email}». Ábrelo para activar tu cuenta.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing.xxxl))

                Button(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .widthIn(max = RegisterFormMaxWidth)
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    shape = ButtonShape
                ) {
                    Text(
                        text = "Ir a inicio de sesión",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xxl, vertical = Spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = RegisterFormMaxWidth)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = "Crear cuenta",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Prepara tu oposición con un plan que se adapta a ti.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                AppTextField(
                    value = state.name,
                    onValueChange = { onEvent(RegisterEvent.NameChanged(it)) },
                    label = "Nombre completo",
                    supportingText = state.nameError,
                    isError = state.nameError != null,
                    enabled = !state.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )

                AppTextField(
                    value = state.email,
                    onValueChange = { onEvent(RegisterEvent.EmailChanged(it)) },
                    label = "Email",
                    supportingText = state.emailError,
                    isError = state.emailError != null,
                    enabled = !state.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                AppTextField(
                    value = state.password,
                    onValueChange = { onEvent(RegisterEvent.PasswordChanged(it)) },
                    label = "Contraseña",
                    supportingText = state.passwordError,
                    isError = state.passwordError != null,
                    enabled = !state.isLoading,
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    trailingContent = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (passwordVisible) {
                                    "Ocultar contraseña"
                                } else {
                                    "Mostrar contraseña"
                                }
                            )
                        }
                    }
                )

                AppTextField(
                    value = state.confirmPassword,
                    onValueChange = { onEvent(RegisterEvent.ConfirmPasswordChanged(it)) },
                    label = "Confirmar contraseña",
                    supportingText = state.confirmPasswordError,
                    isError = state.confirmPasswordError != null,
                    enabled = !state.isLoading,
                    singleLine = true,
                    visualTransformation = if (confirmPasswordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!state.isLoading) onEvent(RegisterEvent.RegisterClicked) }
                    ),
                    trailingContent = {
                        IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                            Icon(
                                imageVector = if (confirmPasswordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (confirmPasswordVisible) {
                                    "Ocultar contraseña"
                                } else {
                                    "Mostrar contraseña"
                                }
                            )
                        }
                    }
                )

                FormSection(label = "Tipo de cuenta") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        FilterChip(
                            selected = state.selectedRole == UserRole.CLIENT,
                            onClick = { onEvent(RegisterEvent.RoleSelected(UserRole.CLIENT)) },
                            label = { Text("Cliente") },
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = state.selectedRole == UserRole.TRAINER,
                            onClick = { onEvent(RegisterEvent.RoleSelected(UserRole.TRAINER)) },
                            label = { Text("Entrenador") },
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (state.selectedRole == UserRole.CLIENT) {
                    AppTextField(
                        value = state.invitationCode,
                        onValueChange = { onEvent(RegisterEvent.InvitationCodeChanged(it)) },
                        label = "Código de invitación",
                        placeholder = "8 para entrenador · 6 para grupo",
                        supportingText = state.invitationCodeError
                            ?: "Si tu entrenador te ha dado un código, pégalo aquí.",
                        isError = state.invitationCodeError != null,
                        enabled = !state.isLoading,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        )
                    )
                }

                // Consentimiento legal: un solo bloque legible, con el check y
                // los enlaces dentro de la misma tarjeta.
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        Sizes.hairline,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = state.acceptedLegal,
                                    enabled = !state.isLoading,
                                    role = Role.Checkbox,
                                    onValueChange = {
                                        onEvent(RegisterEvent.LegalAcceptedChanged(it))
                                    }
                                ),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = state.acceptedLegal,
                                onCheckedChange = null,
                                enabled = !state.isLoading
                            )
                            Text(
                                text = "He leído y acepto los términos y la política de " +
                                    "privacidad, incluido el tratamiento de mis datos físicos " +
                                    "para el seguimiento de mi entrenamiento.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Los enlaces arrancan bajo el texto, no bajo el check:
                        // el checkbox ocupa un objetivo táctil de 48 dp.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = Sizes.touchTarget + Spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            TextButton(
                                onClick = onNavigateToTerms,
                                enabled = !state.isLoading,
                                contentPadding = PaddingValues(horizontal = Spacing.sm)
                            ) {
                                Text(
                                    text = "Términos",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            TextButton(
                                onClick = onNavigateToPrivacy,
                                enabled = !state.isLoading,
                                contentPadding = PaddingValues(horizontal = Spacing.sm)
                            ) {
                                Text(
                                    text = "Privacidad",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xs))

                state.errorMessage?.let { error ->
                    FormError(text = error)
                }

                Button(
                    onClick = { onEvent(RegisterEvent.RegisterClicked) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    enabled = !state.isLoading,
                    shape = ButtonShape
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconLarge),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Crear cuenta",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

            }
        }
    }
}
