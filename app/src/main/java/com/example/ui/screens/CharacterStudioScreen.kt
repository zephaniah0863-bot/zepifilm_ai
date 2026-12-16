package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AiCharacter
import com.example.data.model.SupportedLanguages
import com.example.data.model.VoiceGender
import com.example.ui.viewmodel.ImageGenState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import java.io.File

@Composable
fun CharacterStudioScreen(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val charactersState by viewModel.charactersState.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    var editingCharacter by remember { mutableStateOf<AiCharacter?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCharacter = null
                    showCreateDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_character_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create AI Character")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "AI Characters & Voice Actors",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Design original fictional cast members with persistent appearance, wardrobe, personality, and multi-language voice profiles. Real people cannot be impersonated without documented consent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (imageGenState is ImageGenState.Error) {
                val err = imageGenState as ImageGenState.Error
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            when (val state = charactersState) {
                is UiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                is UiState.Success -> {
                    val list = state.data
                    if (list.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text("No characters created yet", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Tap + to design an original fictional actor, or generate a movie to auto-build your cast.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(list, key = { it.id }) { character ->
                            CharacterCard(
                                character = character,
                                isGeneratingPortrait = (imageGenState as? ImageGenState.Loading)?.targetId == character.id,
                                onAuditionVoice = {
                                    val sample = "Hello, I am ${character.name}. ${character.description.ifBlank { character.personality }}"
                                    viewModel.auditionVoice(
                                        text = sample,
                                        language = character.language,
                                        pitch = character.pitch.toFloat(),
                                        rate = character.speechRate.toFloat(),
                                    )
                                },
                                onGeneratePortrait = { viewModel.generateCharacterPortrait(character) },
                                onEdit = {
                                    editingCharacter = character
                                    showCreateDialog = true
                                },
                                onDelete = { viewModel.deleteCharacter(character.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CharacterEditorDialog(
            initial = editingCharacter,
            userId = viewModel.currentUserId,
            onDismiss = { showCreateDialog = false },
            onSave = { saved ->
                viewModel.saveCharacter(saved)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CharacterCard(
    character: AiCharacter,
    isGeneratingPortrait: Boolean,
    onAuditionVoice: () -> Unit,
    onGeneratePortrait: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val portraitBitmap = remember(character.localPortraitPath) {
        character.localPortraitPath.takeIf { it.isNotBlank() && File(it).exists() }?.let {
            BitmapFactory.decodeFile(it)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (portraitBitmap != null) {
                        Image(
                            bitmap = portraitBitmap.asImageBitmap(),
                            contentDescription = character.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_character_avatar_1797427262780),
                            contentDescription = character.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = character.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${character.role.ifBlank { "Actor" }} • ${character.ageGroup}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${character.voiceGender} • ${character.voiceStyle} • ${character.language}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete character",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (character.facialAppearance.isNotBlank() || character.clothingStyle.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        character.facialAppearance.takeIf { it.isNotBlank() }?.let { "Look: $it" },
                        character.clothingStyle.takeIf { it.isNotBlank() }?.let { "Wardrobe: $it" },
                    ).joinToString(" | "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAuditionVoice,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Voice Audition")
                }
                Button(
                    onClick = onGeneratePortrait,
                    enabled = !isGeneratingPortrait,
                    modifier = Modifier.weight(1f),
                ) {
                    if (isGeneratingPortrait) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isGeneratingPortrait) "Rendering..." else "AI Portrait")
                }
            }
        }
    }
}

@Composable
private fun CharacterEditorDialog(
    initial: AiCharacter?,
    userId: String,
    onDismiss: () -> Unit,
    onSave: (AiCharacter) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var role by remember { mutableStateOf(initial?.role.orEmpty()) }
    var ageGroup by remember { mutableStateOf(initial?.ageGroup ?: "Adult (25-40)") }
    var facial by remember { mutableStateOf(initial?.facialAppearance.orEmpty()) }
    var clothing by remember { mutableStateOf(initial?.clothingStyle.orEmpty()) }
    var personality by remember { mutableStateOf(initial?.personality.orEmpty()) }
    var voiceStyle by remember { mutableStateOf(initial?.voiceStyle ?: "Warm Cinematic") }
    var voiceGender by remember { mutableStateOf(VoiceGender.fromId(initial?.voiceGender ?: "FEMALE")) }
    var language by remember { mutableStateOf(initial?.language ?: "English") }
    var pitch by remember { mutableFloatStateOf((initial?.pitch ?: 1.0).toFloat()) }
    var speechRate by remember { mutableFloatStateOf((initial?.speechRate ?: 1.0).toFloat()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var consentConfirmed by remember { mutableStateOf(initial?.originalLikenessConfirmed ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Original AI Character" else "Edit AI Character") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(vertical = 4.dp)
                    .let { Modifier },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Character Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("character_name_input"),
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = role,
                                onValueChange = { role = it },
                                label = { Text("Role") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = ageGroup,
                                onValueChange = { ageGroup = it },
                                label = { Text("Age Group") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = facial,
                            onValueChange = { facial = it },
                            label = { Text("Facial Appearance (for scene consistency)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = clothing,
                            onValueChange = { clothing = it },
                            label = { Text("Clothing & Wardrobe") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = personality,
                            onValueChange = { personality = it },
                            label = { Text("Personality & Mannerisms") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = voiceStyle,
                            onValueChange = { voiceStyle = it },
                            label = { Text("Voice Style") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VoiceGender.entries.forEach { g ->
                                FilterChip(
                                    selected = voiceGender == g,
                                    onClick = { voiceGender = g },
                                    label = { Text(g.label) },
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SupportedLanguages.all.forEach { (langName, _) ->
                                FilterChip(
                                    selected = language == langName,
                                    onClick = { language = langName },
                                    label = { Text(langName) },
                                )
                            }
                        }
                    }
                    item {
                        Text("Voice Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)
                        Text("Speech Rate: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.6f..1.6f)
                    }
                    item {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Character Bio / Dialogue Sample") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { consentConfirmed = !consentConfirmed }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = consentConfirmed,
                                    onCheckedChange = { consentConfirmed = it },
                                    modifier = Modifier.testTag("character_consent_checkbox"),
                                )
                                Text(
                                    text = "I confirm this is an original fictional character and does not imitate any real person's likeness or voice without documented consent.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AiCharacter(
                            id = initial?.id.orEmpty(),
                            userId = userId,
                            name = name.trim(),
                            role = role.trim(),
                            ageGroup = ageGroup.trim(),
                            facialAppearance = facial.trim(),
                            clothingStyle = clothing.trim(),
                            personality = personality.trim(),
                            voiceStyle = voiceStyle.trim(),
                            voiceGender = voiceGender.id,
                            language = language,
                            pitch = pitch.toDouble(),
                            speechRate = speechRate.toDouble(),
                            description = description.trim(),
                            localPortraitPath = initial?.localPortraitPath.orEmpty(),
                            originalLikenessConfirmed = true,
                        )
                    )
                },
                enabled = name.isNotBlank() && consentConfirmed,
                modifier = Modifier.testTag("save_character_button"),
            ) {
                Text("Save Character")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
