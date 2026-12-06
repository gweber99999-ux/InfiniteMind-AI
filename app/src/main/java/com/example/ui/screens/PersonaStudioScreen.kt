package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AiPersonaEntity
import com.example.ui.ChatViewModel
import com.example.ui.components.PERSONA_ICON_OPTIONS
import com.example.ui.components.personaIconForKey
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonSurfaceVariant
import com.example.ui.theme.DimRose
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.SmokyGlassSurface
import com.example.ui.theme.UserCrimsonBubble
import com.example.ui.theme.WarmWhite
import kotlin.math.roundToInt

@Composable
fun PersonaStudioScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    val personas by viewModel.personas.collectAsStateWithLifecycle()
    val activePersona by viewModel.activePersona.collectAsStateWithLifecycle()

    var editingPersona by remember { mutableStateOf<AiPersonaEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = SmokyGlassSurface,
                border = BorderStroke(1.dp, CrimsonBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("persona_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück zum Chat",
                            tint = WarmWhite
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KI-Persönlichkeiten",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmWhite
                        )
                        Text(
                            text = "Eigene System-Prompts & Kreativität festlegen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ElectricCrimson,
                contentColor = WarmWhite,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("create_persona_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Neue KI-Persönlichkeit erstellen"
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(personas, key = { it.id }) { persona ->
                    val isActive = persona.id == activePersona?.id
                    PersonaCard(
                        persona = persona,
                        isActive = isActive,
                        canDelete = personas.size > 1,
                        onActivate = {
                            viewModel.selectPersona(persona.id)
                            onBack()
                        },
                        onEdit = { editingPersona = persona },
                        onDelete = { viewModel.deletePersona(persona.id) }
                    )
                }
            }
        }
    }

    if (showCreateDialog || editingPersona != null) {
        PersonaEditorDialog(
            initial = editingPersona,
            onDismiss = {
                showCreateDialog = false
                editingPersona = null
            },
            onSave = { name, tagline, prompt, iconKey, temperature ->
                viewModel.savePersona(
                    id = editingPersona?.id ?: 0L,
                    name = name,
                    tagline = tagline,
                    systemPrompt = prompt,
                    iconKey = iconKey,
                    temperature = temperature
                )
                showCreateDialog = false
                editingPersona = null
            }
        )
    }
}

@Composable
private fun PersonaCard(
    persona: AiPersonaEntity,
    isActive: Boolean,
    canDelete: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onActivate,
        shape = RoundedCornerShape(20.dp),
        color = if (isActive) UserCrimsonBubble else SmokyGlassSurface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) ElectricCrimson else CrimsonBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("persona_card_${persona.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonSurfaceVariant,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = personaIconForKey(persona.iconKey),
                            contentDescription = null,
                            tint = ElectricCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = persona.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Aktive Persönlichkeit",
                                tint = ElectricCrimson,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(
                        text = persona.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0x88090608),
                border = BorderStroke(1.dp, CrimsonBorder.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = persona.systemPrompt,
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSilver,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kreativität: ${((persona.temperature * 10).roundToInt() / 10f)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmberCoral
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_persona_${persona.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Persönlichkeit bearbeiten",
                            tint = WarmWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_persona_${persona.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Persönlichkeit löschen",
                                tint = MutedSilver,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonaEditorDialog(
    initial: AiPersonaEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, tagline: String, prompt: String, iconKey: String, temperature: Float) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var tagline by remember { mutableStateOf(initial?.tagline ?: "") }
    var systemPrompt by remember { mutableStateOf(initial?.systemPrompt ?: "") }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "spark") }
    var temperature by remember { mutableFloatStateOf(initial?.temperature ?: 0.7f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFA140B0E),
            border = BorderStroke(1.2.dp, ElectricCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "Neue KI-Persönlichkeit" else "Persönlichkeit bearbeiten",
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmWhite
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCrimson,
                    unfocusedBorderColor = CrimsonBorder,
                    focusedTextColor = WarmWhite,
                    unfocusedTextColor = WarmWhite,
                    cursorColor = ElectricCrimson,
                    focusedLabelColor = EmberCoral,
                    unfocusedLabelColor = MutedSilver
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("z. B. Cyber-Analyst", color = DimRose) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_name_input")
                )

                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Kurzbeschreibung") },
                    placeholder = { Text("Wofür ist diese KI spezialisiert?", color = DimRose) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_tagline_input")
                )

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("System-Prompt / Anweisung") },
                    placeholder = {
                        Text(
                            "Beschreibe Rolle, Tonfall, Fachwissen und Antwortstil…",
                            color = DimRose
                        )
                    },
                    minLines = 4,
                    maxLines = 7,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("persona_prompt_input")
                )

                Text(
                    text = "Symbol",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSilver
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PERSONA_ICON_OPTIONS, key = { it.key }) { option ->
                        val selected = iconKey == option.key
                        Surface(
                            onClick = { iconKey = option.key },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) UserCrimsonBubble else CrimsonSurfaceVariant,
                            border = BorderStroke(1.dp, if (selected) ElectricCrimson else CrimsonBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = if (selected) ElectricCrimson else MutedSilver,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmWhite
                                )
                            }
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Kreativität (Temperatur)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSilver
                        )
                        Text(
                            text = "${((temperature * 10).roundToInt() / 10f)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmberCoral
                        )
                    }
                    Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        valueRange = 0f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCrimson,
                            activeTrackColor = ElectricCrimson,
                            inactiveTrackColor = CrimsonSurfaceVariant
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Abbrechen", color = MutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val valid = name.isNotBlank() && systemPrompt.isNotBlank()
                    Button(
                        onClick = {
                            if (valid) {
                                onSave(name, tagline, systemPrompt, iconKey, temperature)
                            }
                        },
                        enabled = valid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCrimson,
                            contentColor = WarmWhite
                        ),
                        modifier = Modifier.testTag("save_persona_button")
                    ) {
                        Text("Speichern")
                    }
                }
            }
        }
    }
}
