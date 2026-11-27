package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CampusZone
import com.example.data.model.CollaborationMessage
import com.example.data.model.FESC_COMMON_SUBJECTS
import com.example.data.model.FESC_PROGRAMS
import com.example.data.model.StudentProfile
import com.example.data.model.StudentStatusMode
import com.example.ui.theme.SynapseBorder
import com.example.ui.theme.SynapseCardSurface
import com.example.ui.theme.SynapseCoralSos
import com.example.ui.theme.SynapseCyan
import com.example.ui.theme.SynapseElevatedSurface
import com.example.ui.theme.SynapseEmerald
import com.example.ui.theme.SynapseObsidian
import com.example.ui.theme.SynapseSurface
import com.example.ui.theme.SynapseTextSecondary
import com.example.ui.theme.SynapseViolet
import com.example.ui.theme.SynapseVioletLight
import com.example.ui.theme.isSynapseColorblindMode
import com.example.ui.theme.isSynapseDarkMode
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateStudyTableScreen(
    initialZone: CampusZone,
    onDismiss: () -> Unit,
    onCreateTable: (
        subject: String,
        topic: String,
        campusZone: CampusZone,
        spotReference: String,
        studyVibe: String,
        maxSeats: Int
    ) -> Unit
) {
    BackHandler { onDismiss() }

    var subject by remember { mutableStateOf(FESC_COMMON_SUBJECTS.first()) }
    var topic by remember { mutableStateOf("") }
    var selectedZone by remember { mutableStateOf(initialZone) }
    var spotReference by remember { mutableStateOf("Mesa 3 junto al ventanal") }
    var studyVibe by remember { mutableStateOf("Resolución de taller") }
    var maxSeats by remember { mutableIntStateOf(5) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val vibes = listOf("Resolución de taller", "Simulacro de parcial", "Práctica en código", "Debate de teoría")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SynapseObsidian)
            .testTag("create_table_screen")
    ) {
        // Full-Screen Header Bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_create_table_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver al campus",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SynapseCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = SynapseCyan,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Abrir Mesa de Estudio",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Organiza un grupo colaborativo en el campus FESC",
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Scrollable Full-Screen Form Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Materia y Tema del Grupo
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.2.dp, SynapseCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. Materia y Tema de Estudio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Selecciona o escribe la materia:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FESC_COMMON_SUBJECTS.forEach { preset ->
                            FilterChip(
                                selected = subject == preset,
                                onClick = { subject = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = subject,
                        onValueChange = {
                            subject = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Materia de estudio") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("table_subject_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = topic,
                        onValueChange = {
                            topic = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Tema específico o taller del parcial") },
                        placeholder = { Text("Ej: Repaso de integrales por partes y ejercicios 1 al 10") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("table_topic_input"),
                        minLines = 3
                    )
                }
            }

            // Card 2: Ubicación Exacta en el Campus
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "2. Ubicación de la Mesa en el Campus",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Zona del Campus FESC:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CampusZone.entries.forEach { zone ->
                            FilterChip(
                                selected = selectedZone == zone,
                                onClick = { selectedZone = zone },
                                label = { Text(zone.shortName) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = spotReference,
                        onValueChange = {
                            spotReference = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Referencia exacta para encontrarte") },
                        placeholder = { Text("Ej: Piso 2, Mesa 4 cerca a los enchufes") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("table_spot_input"),
                        singleLine = true
                    )
                }
            }

            // Card 3: Dinámica y Cupos Disponibles
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. Dinámica y Capacidad del Grupo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Dinámica de la mesa:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vibes.forEach { v ->
                            FilterChip(
                                selected = studyVibe == v,
                                onClick = { studyVibe = v },
                                label = { Text(v, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Cupos totales en la mesa: $maxSeats estudiantes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = maxSeats.toFloat(),
                        onValueChange = { maxSeats = it.roundToInt().coerceIn(2, 10) },
                        valueRange = 2f..10f,
                        steps = 7
                    )
                }
            }
        }

        // Fixed Bottom Action Bar comfortably above the system navigation bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseCoralSos,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SynapseBorder),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp)
                    ) {
                        Text("Cancelar", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (subject.isBlank() || topic.isBlank() || spotReference.isBlank()) {
                                validationError = "Completa la materia, el tema del parcial y tu ubicación exacta."
                            } else {
                                onCreateTable(
                                    subject,
                                    topic,
                                    selectedZone,
                                    spotReference,
                                    studyVibe,
                                    maxSeats
                                )
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SynapseCyan,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(50.dp)
                            .testTag("confirm_create_table_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publicar Mesa", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LaunchSosAlertScreen(
    initialZone: CampusZone,
    onDismiss: () -> Unit,
    onLaunchSos: (
        subject: String,
        questionTitle: String,
        questionDetail: String,
        examUrgency: String,
        campusZone: CampusZone,
        spotReference: String,
        noteImageBase64: String
    ) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    var subject by remember { mutableStateOf(FESC_COMMON_SUBJECTS.first()) }
    var questionTitle by remember { mutableStateOf("") }
    var questionDetail by remember { mutableStateOf("") }
    var examUrgency by remember { mutableStateOf("Parcial en 1 hora") }
    var selectedZone by remember { mutableStateOf(initialZone) }
    var spotReference by remember { mutableStateOf("Biblioteca Piso 2 • Mesa 6") }
    var noteImageBase64 by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = encodeUriToCompressedBase64(context, uri)
            if (!encoded.isNullOrBlank()) {
                noteImageBase64 = encoded
            }
        }
    }

    val urgencyOptions = listOf("Parcial en 1 hora", "Parcial en 2 horas", "Parcial hoy 6:00 PM", "Parcial mañana")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SynapseObsidian)
            .testTag("launch_sos_screen")
    ) {
        // Full-Screen Header Bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_launch_sos_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver al campus",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SynapseCoralSos.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = SynapseCoralSos,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Emitir Alerta SOS de Parcial",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Comparte tu duda, adjunta tus apuntes y señala tu mesa",
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Scrollable Full-Screen Form Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Materia y Descripción de la Duda
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.2.dp, SynapseCoralSos.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. Materia y Detalle de tu Duda",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Selecciona la materia:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCoralSos
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FESC_COMMON_SUBJECTS.forEach { preset ->
                            FilterChip(
                                selected = subject == preset,
                                onClick = { subject = preset },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = questionTitle,
                        onValueChange = {
                            questionTitle = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("¿En qué tema o punto necesitas ayuda urgente?") },
                        placeholder = { Text("Ej: No me da el balance del flujo de caja en el taller") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sos_title_input"),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = questionDetail,
                        onValueChange = {
                            questionDetail = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Describe tu duda específica") },
                        placeholder = { Text("Explica qué intentaste hacer y en qué paso te bloqueaste...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sos_detail_input"),
                        minLines = 3
                    )
                }
            }

            // Card 2: Foto de tus Apuntes o Ejercicio
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "2. Foto de tus Apuntes o Ejercicio (Opcional)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sube una foto de tu cuaderno o pantalla para que tus compañeros entiendan tu procedimiento antes de llegar a tu mesa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseTextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SynapseCyan),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(44.dp)
                                .testTag("sos_pick_note_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = SynapseCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Subir Apuntes",
                                style = MaterialTheme.typography.labelMedium,
                                color = SynapseCyan,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                noteImageBase64 = generateSampleNoteImageBase64(
                                    headerTitle = "Apunte SOS • $subject",
                                    lines = listOf(
                                        "Tema: ${questionTitle.ifBlank { "Desarrollo del taller de parcial" }}",
                                        "1) Planteamiento inicial en el cuaderno:",
                                        "   f(x) = ∫ (2x · cos(x)) dx  [Por partes]",
                                        "2) u = 2x  => du = 2 dx | dv = cos(x)dx",
                                        "3) Duda en el signo del segundo término:",
                                        "   ¿Queda 2x·sen(x) + 2·cos(x) + C?"
                                    ),
                                    isMentorSolution = false
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SynapseBorder),
                            modifier = Modifier
                                .weight(0.95f)
                                .height(44.dp)
                                .testTag("sos_sample_note_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Apunte Demo",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    if (noteImageBase64.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        NoteImageAttachmentCard(
                            noteImageBase64 = noteImageBase64,
                            caption = "Vista previa de tus apuntes adjuntos",
                            onRemove = { noteImageBase64 = "" }
                        )
                    }
                }
            }

            // Card 3: Urgencia y Ubicación Exacta en el Campus
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. Urgencia y Ubicación en el Campus",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Nivel de urgencia del parcial:",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCoralSos
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        urgencyOptions.forEach { option ->
                            FilterChip(
                                selected = examUrgency == option,
                                onClick = { examUrgency = option },
                                label = { Text(option, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SynapseCoralSos.copy(alpha = 0.24f),
                                    selectedLabelColor = SynapseCoralSos
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "¿En qué zona del campus estás esperando?",
                        style = MaterialTheme.typography.labelMedium,
                        color = SynapseCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CampusZone.entries.forEach { zone ->
                            FilterChip(
                                selected = selectedZone == zone,
                                onClick = { selectedZone = zone },
                                label = { Text(zone.shortName) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = spotReference,
                        onValueChange = {
                            spotReference = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Mesa exacta o referencia para ubicarte") },
                        placeholder = { Text("Ej: Cubículo 2, tengo chaqueta gris y portátil") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sos_spot_input"),
                        singleLine = true
                    )
                }
            }
        }

        // Fixed Bottom Action Bar comfortably above the system navigation bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseCoralSos,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SynapseBorder),
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp)
                    ) {
                        Text("Cancelar", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (questionTitle.isBlank() || questionDetail.isBlank() || spotReference.isBlank()) {
                                validationError = "Por favor escribe el título de tu duda, el detalle y en qué mesa te encuentras."
                            } else {
                                onLaunchSos(
                                    subject,
                                    questionTitle,
                                    questionDetail,
                                    examUrgency,
                                    selectedZone,
                                    spotReference,
                                    noteImageBase64
                                )
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SynapseCoralSos,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(50.dp)
                            .testTag("confirm_launch_sos_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Emitir Señal SOS", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun CollaborationThreadScreen(
    title: String,
    subtitle: String,
    spotReference: String,
    parentType: String,
    detailDescription: String = "",
    parentNoteImageBase64: String = "",
    currentUserName: String = "Estudiante FESC",
    messages: List<CollaborationMessage>,
    onDismiss: () -> Unit,
    onSendMessage: (content: String, isGoingInPerson: Boolean, noteImageBase64: String) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val listState = rememberLazyListState()

    var draftText by remember { mutableStateOf("") }
    var draftNoteImageBase64 by remember { mutableStateOf("") }
    var isPinnedContextExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isKeyboardOpen) {
        if (isKeyboardOpen) {
            isPinnedContextExpanded = false
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val helperPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = encodeUriToCompressedBase64(context, uri)
            if (!encoded.isNullOrBlank()) {
                draftNoteImageBase64 = encoded
            }
        }
    }

    val accentColor = if (parentType == "SOS") SynapseCoralSos else SynapseCyan

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SynapseObsidian)
            .testTag("collaboration_thread_screen")
    ) {
        // Full-Screen Header Bar (compacts automatically when keyboard is open)
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 8.dp,
                        vertical = if (isKeyboardOpen) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_thread_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (parentType == "SOS") "CHAT SOS" else "CHAT MESA",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SynapseTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = title,
                        style = if (isKeyboardOpen) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (isKeyboardOpen) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!isKeyboardOpen) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = spotReference,
                                style = MaterialTheme.typography.bodySmall,
                                color = SynapseTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Compact WhatsApp-style Pinned Context Banner (collapsible so it never blocks chat messages)
        if (detailDescription.isNotBlank() || parentNoteImageBase64.isNotBlank()) {
            Surface(
                onClick = { isPinnedContextExpanded = !isPinnedContextExpanded },
                color = SynapseElevatedSurface,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pinned_thread_context_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (parentType == "SOS") "📌 Duda Fijada del SOS" else "📌 Tema Fijado de la Mesa",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                            if (detailDescription.isNotBlank()) {
                                Text(
                                    text = detailDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = if (isPinnedContextExpanded) 6 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = accentColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = if (isPinnedContextExpanded) {
                                    "Ocultar"
                                } else if (parentNoteImageBase64.isNotBlank()) {
                                    "Ver apuntes"
                                } else {
                                    "Ver más"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (isPinnedContextExpanded && parentNoteImageBase64.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        NoteImageAttachmentCard(
                            noteImageBase64 = parentNoteImageBase64,
                            caption = "Apuntes subidos en la alerta SOS"
                        )
                    }
                }
            }
        }

        // Full-Screen Scrollable Chat Bubbles Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item(key = "empty_messages_placeholder") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = SynapseElevatedSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SynapseBorder),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Text(
                                text = "Aún no hay mensajes en este chat. Envía una burbuja con tu explicación, sube foto de tus apuntes o avisa que vas en camino.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SynapseTextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderName.equals(currentUserName, ignoreCase = true) ||
                        msg.senderName.equals("Estudiante FESC", ignoreCase = true) ||
                        msg.userId == "local_campus_session"

                    WhatsAppStyleChatBubble(
                        msg = msg,
                        isMine = isMine
                    )
                }
            }
        }

        // Bottom Full-Screen Composer Bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 12.dp,
                        vertical = if (isKeyboardOpen) 8.dp else 10.dp
                    )
            ) {
                if (draftNoteImageBase64.isNotBlank()) {
                    NoteImageAttachmentCard(
                        noteImageBase64 = draftNoteImageBase64,
                        caption = "Foto de apuntes lista para enviar",
                        onRemove = { draftNoteImageBase64 = "" }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Quick actions row: In-person assist + Upload helper notes photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onSendMessage(
                                "¡Voy camino a $spotReference para estudiarlo juntos en persona!",
                                true,
                                ""
                            )
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .height(36.dp)
                            .testTag("quick_in_person_message_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SynapseEmerald),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsWalk,
                            contentDescription = null,
                            tint = SynapseEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "¡Voy en persona!",
                            color = SynapseEmerald,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            helperPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(0.95f)
                            .height(36.dp)
                            .testTag("thread_pick_note_photo_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SynapseCyan),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Subir foto de apuntes",
                            tint = SynapseCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Subir Apuntes",
                            color = SynapseCyan,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = {
                            draftNoteImageBase64 = generateSampleNoteImageBase64(
                                headerTitle = "Solución Paso a Paso • $subtitle",
                                lines = listOf(
                                    "1) Despejamos la variable auxiliar:",
                                    "   h = H · (1 - r / R)",
                                    "2) Reemplazamos en la función objetivo:",
                                    "   V(r) = π · H · (r² - r³ / R)",
                                    "3) Igualamos derivada a cero (dV/dr = 0):",
                                    "   r_óptimo = (2/3)·R  |  h_óptimo = (1/3)·H"
                                ),
                                isMentorSolution = true
                            )
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SynapseElevatedSurface)
                            .testTag("thread_sample_note_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Generar apunte de solución de ejemplo",
                            tint = SynapseCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text("Escribe un mensaje...") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("thread_message_input"),
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (draftText.isNotBlank() || draftNoteImageBase64.isNotBlank()) {
                                val finalMessage = draftText.trim().ifBlank {
                                    "Te comparto foto de mis apuntes con el desarrollo paso a paso."
                                }
                                onSendMessage(finalMessage, false, draftNoteImageBase64)
                                draftText = ""
                                draftNoteImageBase64 = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("send_thread_message_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentProfileScreen(
    profile: StudentProfile?,
    onDismiss: () -> Unit,
    onSaveProfile: (
        displayName: String,
        program: String,
        semester: Int,
        currentZone: CampusZone,
        statusMode: StudentStatusMode,
        enrolledSubjects: List<String>
    ) -> Unit,
    onReseedCampusDemo: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler { onDismiss() }

    var displayName by remember { mutableStateOf(profile?.displayName ?: "Estudiante FESC") }
    var selectedProgram by remember { mutableStateOf(profile?.program ?: FESC_PROGRAMS.first()) }
    var semester by remember { mutableIntStateOf((profile?.semester ?: 5L).toInt()) }
    var selectedZone by remember {
        mutableStateOf(CampusZone.fromId(profile?.currentZone ?: CampusZone.LIBRARY.id))
    }
    var selectedStatus by remember {
        mutableStateOf(StudentStatusMode.fromId(profile?.statusMode ?: StudentStatusMode.STUDYING.id))
    }
    var selectedSubjects by remember {
        mutableStateOf(
            profile?.enrolledSubjects?.takeIf { it.isNotEmpty() }
                ?: FESC_COMMON_SUBJECTS.take(3)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SynapseObsidian)
            .testTag("student_profile_screen")
    ) {
        // Full-Screen Header Bar
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_profile_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver al campus",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SynapseCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = SynapseCyan,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Perfil Sináptico FESC",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ajustes de cuenta, accesibilidad visual y estado en el campus",
                        style = MaterialTheme.typography.bodySmall,
                        color = SynapseTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Scrollable Full-Screen Profile Content
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Accesibilidad Visual y Esquema para Daltónicos
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(
                    1.2.dp,
                    if (isSynapseColorblindMode) SynapseCyan else SynapseBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_accessibility_section")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = SynapseCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Accesibilidad: Modo Daltónicos",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isSynapseColorblindMode) {
                                        "Activo • Paleta Okabe-Ito de alto contraste"
                                    } else {
                                        "Inactivo • Identidad Institucional FESC"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SynapseTextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = isSynapseColorblindMode,
                            onCheckedChange = { isSynapseColorblindMode = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = SynapseCyan
                            ),
                            modifier = Modifier.testTag("colorblind_mode_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Fixed 3-column horizontal Row so the badges NEVER stack vertically when toggling Colorblind Mode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AccessibilityLegendBadge(
                            modifier = Modifier.weight(1f),
                            roleTitle = "Principal",
                            colorName = if (isSynapseColorblindMode) "Azul Cobalto" else "Rojo FESC",
                            color = SynapseCyan
                        )
                        AccessibilityLegendBadge(
                            modifier = Modifier.weight(1f),
                            roleTitle = "Cupos / OK",
                            colorName = if (isSynapseColorblindMode) "Turquesa" else "Verde",
                            color = SynapseEmerald
                        )
                        AccessibilityLegendBadge(
                            modifier = Modifier.weight(1f),
                            roleTitle = "Alerta SOS",
                            colorName = if (isSynapseColorblindMode) "Naranja" else "Rojo Alerta",
                            color = SynapseCoralSos
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { isSynapseColorblindMode = !isSynapseColorblindMode },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSynapseColorblindMode) SynapseEmerald else SynapseCyan,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(44.dp)
                                .testTag("colorblind_mode_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isSynapseColorblindMode) Icons.Default.CheckCircle else Icons.Default.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSynapseColorblindMode) "Daltónico Activo" else "Modo Daltónico",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = { isSynapseDarkMode = !isSynapseDarkMode },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SynapseBorder),
                            modifier = Modifier
                                .weight(0.85f)
                                .height(44.dp)
                                .testTag("profile_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isSynapseDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSynapseDarkMode) "Modo Claro" else "Modo Oscuro",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Card 2: Datos Académicos FESC
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Datos Académicos en el Campus",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Tu nombre en el campus") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Programa Académico FESC:", style = MaterialTheme.typography.labelMedium, color = SynapseCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FESC_PROGRAMS.forEach { prog ->
                            FilterChip(
                                selected = selectedProgram == prog,
                                onClick = { selectedProgram = prog },
                                label = { Text(prog, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Semestre actual: $semester° Semestre",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = semester.toFloat(),
                        onValueChange = { semester = it.roundToInt().coerceIn(1, 10) },
                        valueRange = 1f..10f,
                        steps = 8
                    )
                }
            }

            // Card 3: Estado en Vivo, Ubicación y Materias
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                border = BorderStroke(1.dp, SynapseBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Estado Sináptico y Materias",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Tu Estado en el Campus:", style = MaterialTheme.typography.labelMedium, color = SynapseVioletLight)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudentStatusMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedStatus == mode,
                                onClick = { selectedStatus = mode },
                                label = { Text(mode.badgeText, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SynapseViolet.copy(alpha = 0.24f),
                                    selectedLabelColor = SynapseVioletLight
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Ubicación actual en el campus:", style = MaterialTheme.typography.labelMedium, color = SynapseEmerald)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CampusZone.entries.forEach { zone ->
                            FilterChip(
                                selected = selectedZone == zone,
                                onClick = { selectedZone = zone },
                                label = { Text(zone.shortName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Materias que estás preparando:", style = MaterialTheme.typography.labelMedium, color = SynapseCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FESC_COMMON_SUBJECTS.forEach { subj ->
                            val isPicked = subj in selectedSubjects
                            FilterChip(
                                selected = isPicked,
                                onClick = {
                                    selectedSubjects = if (isPicked && selectedSubjects.size > 1) {
                                        selectedSubjects - subj
                                    } else {
                                        (selectedSubjects + subj).distinct().take(6)
                                    }
                                },
                                label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Fixed Bottom Action Bar with generous padding
        Surface(
            color = SynapseSurface,
            border = BorderStroke(1.dp, SynapseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onReseedCampusDemo()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SynapseBorder),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(46.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Recargar Demo", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SynapseCoralSos),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(46.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Logout,
                            contentDescription = null,
                            tint = SynapseCoralSos,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salir", color = SynapseCoralSos, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        onSaveProfile(
                            displayName,
                            selectedProgram,
                            semester,
                            selectedZone,
                            selectedStatus,
                            selectedSubjects
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SynapseCyan,
                        contentColor = Color.White
                    )
                ) {
                    Text("Guardar Perfil y Estado en Vivo", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AccessibilityLegendBadge(
    modifier: Modifier = Modifier,
    roleTitle: String,
    colorName: String,
    color: Color
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = roleTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SynapseTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = colorName,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WhatsAppStyleChatBubble(
    msg: CollaborationMessage,
    isMine: Boolean
) {
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }

    val outgoingBubbleBg = if (isSynapseDarkMode) {
        SynapseEmerald.copy(alpha = 0.24f)
    } else {
        SynapseEmerald.copy(alpha = 0.14f)
    }
    val outgoingBubbleBorder = SynapseEmerald.copy(alpha = if (isSynapseDarkMode) 0.45f else 0.35f)

    val incomingBubbleBg = SynapseCardSurface
    val incomingBubbleBorder = SynapseBorder

    val senderInitials = remember(msg.senderName) {
        msg.senderName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "FE" }
    }

    val formattedTime = remember(msg.createdAt) {
        val date = msg.createdAt?.toDate()
        if (date != null) {
            java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(date)
        } else {
            "Ahora"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isMine) {
            Surface(
                color = SynapseCyan.copy(alpha = 0.16f),
                shape = CircleShape,
                border = BorderStroke(1.dp, SynapseCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = senderInitials,
                        style = MaterialTheme.typography.labelSmall,
                        color = SynapseCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Surface(
            color = if (isMine) outgoingBubbleBg else incomingBubbleBg,
            shape = bubbleShape,
            shadowElevation = if (isMine) 0.dp else 1.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (isMine) outgoingBubbleBorder else incomingBubbleBorder
            ),
            modifier = Modifier
                .widthIn(min = 120.dp, max = 305.dp)
                .testTag("chat_bubble_${msg.id}")
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 9.dp,
                    bottom = 7.dp
                )
            ) {
                // Header: Sender name & role for incoming messages, or compact "Tú" label for outgoing
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isMine) "Tú" else msg.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMine) SynapseEmerald else SynapseCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (msg.senderRole.isNotBlank()) {
                        Text(
                            text = "• ${msg.senderRole}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SynapseTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Optional in-person assistance chip inside the bubble
                if (msg.isGoingInPerson) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = SynapseEmerald.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, SynapseEmerald.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsWalk,
                                contentDescription = null,
                                tint = SynapseEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "En camino a la mesa",
                                style = MaterialTheme.typography.labelSmall,
                                color = SynapseEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Embedded Note Image inside the bubble (like WhatsApp photo message)
                if (msg.noteImageBase64.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    NoteImageAttachmentCard(
                        noteImageBase64 = msg.noteImageBase64,
                        caption = "Apuntes de ${if (isMine) "tu cuaderno" else msg.senderName}"
                    )
                }

                // Message text
                if (msg.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                // Bottom-right WhatsApp timestamp + read receipt double check
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = SynapseTextSecondary
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Enviado",
                            tint = SynapseEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}


