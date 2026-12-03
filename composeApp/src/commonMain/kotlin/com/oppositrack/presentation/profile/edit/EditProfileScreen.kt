package com.oppositrack.presentation.profile.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatExamDateShort
import com.oppositrack.presentation.util.rememberImagePickerLauncher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import oppositrack.composeapp.generated.resources.*
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    viewModel: EditProfileViewModel = koinViewModel(),
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Navigate back after successful save
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            viewModel.onEvent(EditProfileEvent.DismissSuccess)
            onBack()
        }
    }

    val imagePicker = rememberImagePickerLauncher { bytes ->
        viewModel.onEvent(EditProfileEvent.ImagePicked(bytes))
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Editar Perfil") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.onEvent(EditProfileEvent.Save) },
                        enabled = state.canSave
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Guardar", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                EditProfileContent(
                    state = state,
                    onEvent = viewModel::onEvent,
                    onPickImage = imagePicker
                )
            }

            // F-01: selector de fecha de examen
            if (state.showExamDatePicker) {
                ExamDatePickerDialog(
                    initialDate = state.examDate,
                    onDateSelected = { viewModel.onEvent(EditProfileEvent.ExamDateSelected(it)) },
                    onDismiss = { viewModel.onEvent(EditProfileEvent.CloseExamDatePicker) }
                )
            }

            // Error snackbar
            if (state.error != null) {
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { viewModel.onEvent(EditProfileEvent.DismissError) }) {
                            Text("OK")
                        }
                    }
                ) {
                    Text(state.error!!)
                }
            }
        }
    }
}

@Composable
private fun EditProfileContent(
    state: EditProfileState,
    onEvent: (EditProfileEvent) -> Unit,
    onPickImage: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile image
        ProfileImageSection(
            imageUrl = state.profileImageUrl,
            name = state.name,
            isUploading = state.isUploadingImage,
            onPickImage = onPickImage
        )

        // Required: Name
        ModernCard {
            Text(
                text = "Información básica",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = state.name,
                onValueChange = { onEvent(EditProfileEvent.NameChanged(it)) },
                label = { Text("Nombre *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                isError = state.name.isBlank(),
                supportingText = if (state.name.isBlank()) {
                    { Text("El nombre es obligatorio") }
                } else null
            )
        }

        // CLIENT: exam date (F-01)
        if (!state.isTrainer) {
            ExamDateSection(
                examDate = state.examDate,
                isDirty = state.isExamDateDirty,
                onEvent = onEvent
            )
        }

        // CLIENT: physical data
        if (!state.isTrainer) {
            ModernCard {
                Text(
                    text = "Datos físicos (opcional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = state.weight,
                        onValueChange = { value ->
                            if (value.isEmpty() || value.toFloatOrNull() != null || value.endsWith(".")) {
                                onEvent(EditProfileEvent.WeightChanged(value))
                            }
                        },
                        label = { Text("Peso (kg)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )
                    OutlinedTextField(
                        value = state.height,
                        onValueChange = { value ->
                            if (value.isEmpty() || value.toFloatOrNull() != null || value.endsWith(".")) {
                                onEvent(EditProfileEvent.HeightChanged(value))
                            }
                        },
                        label = { Text("Altura (cm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.location,
                    onValueChange = { onEvent(EditProfileEvent.LocationChanged(it)) },
                    label = { Text("Localidad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    )
                )
            }
        }

        // TRAINER: bio + location
        if (state.isTrainer) {
            ModernCard {
                Text(
                    text = "Perfil profesional (opcional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { onEvent(EditProfileEvent.DescriptionChanged(it)) },
                    label = { Text("Descripción") },
                    placeholder = { Text("Cuéntale a tus clientes sobre ti…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp),
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.location,
                    onValueChange = { onEvent(EditProfileEvent.LocationChanged(it)) },
                    label = { Text("Localidad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    )
                )
            }

            // TRAINER: Social links
            SocialLinksSection(
                links = state.socialLinks,
                onAdd = { url -> onEvent(EditProfileEvent.AddSocialLink(url)) },
                onRemove = { url -> onEvent(EditProfileEvent.RemoveSocialLink(url)) }
            )
        }

        // Additional info (both roles)
        ModernCard {
            Text(
                text = "Información adicional (opcional)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            OutlinedTextField(
                value = state.additionalInfo,
                onValueChange = { onEvent(EditProfileEvent.AdditionalInfoChanged(it)) },
                label = { Text("Información adicional") },
                placeholder = { Text("Lesiones, objetivos, notas para el entrenador…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp),
                maxLines = 8,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Default
                )
            )
        }

        // Save button at the bottom
        Button(
            onClick = { onEvent(EditProfileEvent.Save) },
            enabled = state.canSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = ButtonShape
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar cambios", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * F-01: fecha del examen dentro de "Editar perfil".
 *
 * El cambio se aplica con "Guardar cambios" (una sola acción primaria); por eso
 * se avisa con una pista cuando la fecha elegida aún no está guardada.
 */
@Composable
private fun ExamDateSection(
    examDate: LocalDate?,
    isDirty: Boolean,
    onEvent: (EditProfileEvent) -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(Sizes.iconMedium)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = "Tu examen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = examDate?.let { formatExamDateShort(it) } ?: "Sin fecha de examen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (examDate == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (examDate != null) {
                TextButton(
                    onClick = { onEvent(EditProfileEvent.ClearExamDate) },
                    modifier = Modifier.semantics {
                        contentDescription = "Quitar fecha de examen"
                    }
                ) {
                    Text("Quitar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(Spacing.xs))
                TextButton(
                    onClick = { onEvent(EditProfileEvent.OpenExamDatePicker) },
                    modifier = Modifier.semantics {
                        contentDescription = "Cambiar fecha de examen"
                    }
                ) {
                    Text("Cambiar")
                }
            } else {
                TextButton(
                    onClick = { onEvent(EditProfileEvent.OpenExamDatePicker) }
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Elegir fecha")
                }
            }
        }

        if (isDirty) {
            Text(
                text = "Cambio sin guardar. Pulsa «Guardar» para aplicarlo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Diálogo de Material 3 para elegir la fecha del examen.
 *
 * DatePicker trabaja en milisegundos UTC a medianoche; por eso la conversión
 * usa [TimeZone.UTC] en ambos sentidos y así no se desplaza un día en husos
 * con offset negativo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamDatePickerDialog(
    initialDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = (initialDate ?: today)
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onDateSelected(date)
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = "Fecha de tu examen",
                    modifier = Modifier.padding(start = Spacing.xxl, top = Spacing.lg)
                )
            }
        )
    }
}

@Composable
private fun ProfileImageSection(
    imageUrl: String?,
    name: String,
    isUploading: Boolean,
    onPickImage: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isUploading) {
                    CircularProgressIndicator(modifier = Modifier.size(40.dp))
                } else if (imageUrl != null) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Edit button overlay
            IconButton(
                onClick = onPickImage,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .offset(x = 4.dp, y = 4.dp)
            ) {
                Icon(
                    Icons.Default.CameraAlt,
                    contentDescription = "Cambiar foto",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onPickImage) {
            Text("Cambiar foto de perfil")
        }
    }
}

@Composable
private fun SocialLinksSection(
    links: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Redes sociales",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Añadir")
            }
        }

        if (links.isEmpty()) {
            Text(
                text = "Añade enlaces a tus perfiles sociales",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            links.forEach { url ->
                SocialLinkItem(url = url, onRemove = { onRemove(url) })
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }

    if (showAddDialog) {
        AddSocialLinkDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { url ->
                onAdd(url)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SocialLinkItem(url: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = socialIconPainter(url),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Eliminar enlace",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddSocialLinkDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    val isValidUrl = urlInput.trim().let { it.startsWith("http://") || it.startsWith("https://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir red social") },
        text = {
            Column {
                Text(
                    text = "Pega el enlace a tu perfil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL") },
                    placeholder = { Text("https://instagram.com/tuusuario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(painter = socialIconPainter(urlInput), contentDescription = null)
                    },
                    isError = urlInput.isNotEmpty() && !isValidUrl,
                    supportingText = if (urlInput.isNotEmpty() && !isValidUrl) {
                        { Text("La URL debe empezar con https://") }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(urlInput.trim()) },
                enabled = isValidUrl,
                shape = ButtonShape
            ) {
                Text("Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ============================================================================
// Social network icon detection from URL
// ============================================================================

@Composable
fun socialIconPainter(url: String): Painter {
    val lower = url.lowercase()
    return when {
        lower.contains("instagram.com") -> painterResource(Res.drawable.ic_instagram)
        lower.contains("twitter.com") || lower.contains("x.com") -> painterResource(Res.drawable.ic_x_twitter)
        lower.contains("facebook.com") || lower.contains("fb.com") -> painterResource(Res.drawable.ic_facebook)
        lower.contains("linkedin.com") -> painterResource(Res.drawable.ic_linkedin)
        lower.contains("youtube.com") || lower.contains("youtu.be") -> painterResource(Res.drawable.ic_youtube)
        lower.contains("tiktok.com") -> painterResource(Res.drawable.ic_tiktok)
        else -> painterResource(Res.drawable.ic_link_generic)
    }
}
