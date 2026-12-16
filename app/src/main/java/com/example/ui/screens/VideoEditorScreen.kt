package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AspectRatioOption
import com.example.data.model.LicenseOption
import com.example.data.model.MovieProject
import com.example.data.model.MovieScene
import com.example.data.model.ResolutionOption
import com.example.data.model.SceneTransition
import com.example.ui.viewmodel.ExportUiState
import com.example.ui.viewmodel.ImageGenState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun VideoEditorScreen(
    viewModel: StudioViewModel,
    onBackToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val accountState by viewModel.userAccountState.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val project = projects.firstOrNull { it.id == selectedId } ?: projects.firstOrNull()
    val account = (accountState as? UiState.Success)?.data

    if (project == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Text("No project selected for editing", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Generate or open a movie from the Studio tab to edit its timeline, subtitles, audio mix, and exports.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onBackToStudio) {
                    Text("Go to Studio")
                }
            }
        }
        return
    }

    var activeSceneIndex by remember(project.id) { mutableIntStateOf(0) }
    val safeSceneIndex = activeSceneIndex.coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))
    val activeScene = project.scenes.getOrNull(safeSceneIndex)

    var isPlaying by remember(project.id) { mutableStateOf(false) }
    var showPublishDialog by remember { mutableStateOf(false) }
    var showSceneEditDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    LaunchedEffect(isPlaying, safeSceneIndex, project.scenes.size) {
        if (isPlaying && project.scenes.isNotEmpty()) {
            val current = project.scenes[safeSceneIndex]
            val lineToSpeak = current.dialogue.ifBlank { current.voiceover }
            if (lineToSpeak.isNotBlank()) {
                viewModel.auditionVoice(lineToSpeak, project.language)
            }
            val durMs = (current.durationSeconds.coerceIn(2L, 12L)) * 1000L
            delay(durMs)
            if (safeSceneIndex < project.scenes.lastIndex) {
                activeSceneIndex = safeSceneIndex + 1
            } else {
                isPlaying = false
                viewModel.stopVoice()
            }
        }
    }

    val aspectOption = AspectRatioOption.fromId(project.aspectRatio)
    val previewRatio = when (aspectOption) {
        AspectRatioOption.LANDSCAPE_16_9 -> 16f / 9f
        AspectRatioOption.VERTICAL_9_16 -> 9f / 16f
        AspectRatioOption.SQUARE_1_1 -> 1f
    }.coerceAtLeast(0.85f) // Clamp tall 9:16 preview box height for comfortable mobile editing

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBackToStudio) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Studio")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${project.scenes.size} scenes • ${project.language} • ${project.resolution} • ${aspectOption.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { showPublishDialog = true },
                    modifier = Modifier.testTag("open_publish_dialog_button"),
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish")
                }
            }
        }

        // Storyboard Animatic Monitor
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(previewRatio),
                ) {
                    Crossfade(targetState = activeScene, label = "scene_preview") { scene ->
                        val bmp = remember(scene?.localImagePath) {
                            scene?.localImagePath?.takeIf { it.isNotBlank() && File(it).exists() }?.let {
                                BitmapFactory.decodeFile(it)
                            }
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = scene?.title ?: "Scene frame",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.background,
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                                )
                                            )
                                        )
                                )
                            }

                            // Top cinematography badge
                            if (scene != null) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = "SCENE ${safeSceneIndex + 1}/${project.scenes.size} • ${scene.cameraFraming}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (scene.overlayText.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = scene.overlayText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                // Subtitle burn-in preview
                                val subtitle = scene.subtitleText.ifBlank { scene.dialogue }.ifBlank { scene.visualPrompt }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.75f))
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Playback & Keyframe Synthesis Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (isPlaying) {
                            isPlaying = false
                            viewModel.stopVoice()
                        } else {
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("preview_play_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPlaying) "Pause" else "Play Animatic")
                }

                val isGenLoading = (imageGenState as? ImageGenState.Loading)?.targetId == activeScene?.sceneId
                OutlinedButton(
                    onClick = {
                        if (activeScene != null) {
                            viewModel.generateSceneKeyframe(project, safeSceneIndex)
                        }
                    },
                    enabled = activeScene != null && !isGenLoading,
                    modifier = Modifier.weight(1f).testTag("render_keyframe_button"),
                ) {
                    if (isGenLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isGenLoading) "Rendering..." else "AI Keyframe")
                }
            }

            if (imageGenState is ImageGenState.Error) {
                val err = imageGenState as ImageGenState.Error
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        // Timeline Track (reorder, select, trim, edit)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Timeline Track (${project.scenes.sumOf { it.durationSeconds }}s animatic)",
                    style = MaterialTheme.typography.titleMedium,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("timeline_track"),
                ) {
                    itemsIndexed(project.scenes, key = { idx, sc -> "${sc.sceneId}_$idx" }) { idx, scene ->
                        val selected = idx == safeSceneIndex
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .width(196.dp)
                                .clickable { activeSceneIndex = idx }
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp),
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${idx + 1} • ${scene.durationSeconds}s",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = SceneTransition.fromId(scene.transition).label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Text(
                                    text = scene.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = scene.dialogue.ifBlank { scene.visualPrompt },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Scene Inspector & Reordering
        if (activeScene != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Scene ${safeSceneIndex + 1}: ${activeScene.title}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        if (safeSceneIndex > 0) {
                                            val list = project.scenes.toMutableList()
                                            val moved = list.removeAt(safeSceneIndex)
                                            list.add(safeSceneIndex - 1, moved)
                                            activeSceneIndex = safeSceneIndex - 1
                                            viewModel.updateProject(project.copy(scenes = list), "Scene moved earlier")
                                        }
                                    },
                                    enabled = safeSceneIndex > 0,
                                ) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move scene earlier")
                                }
                                IconButton(
                                    onClick = {
                                        if (safeSceneIndex < project.scenes.lastIndex) {
                                            val list = project.scenes.toMutableList()
                                            val moved = list.removeAt(safeSceneIndex)
                                            list.add(safeSceneIndex + 1, moved)
                                            activeSceneIndex = safeSceneIndex + 1
                                            viewModel.updateProject(project.copy(scenes = list), "Scene moved later")
                                        }
                                    },
                                    enabled = safeSceneIndex < project.scenes.lastIndex,
                                ) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move scene later")
                                }
                            }
                        }

                        Text(
                            text = "Music Cue: ${activeScene.musicCue} | SFX: ${activeScene.sfxCue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        if (activeScene.dialogue.isNotBlank()) {
                            Text(
                                text = "${activeScene.speakerName}: \"${activeScene.dialogue}\"",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showSceneEditDialog = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Trim / Edit Text & FX")
                            }
                            OutlinedButton(
                                onClick = {
                                    val speech = activeScene.dialogue.ifBlank { activeScene.voiceover }
                                    viewModel.auditionVoice(speech, project.language)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Speak Line")
                            }
                        }
                    }
                }
            }
        }

        // Audio Mix, Cropping, Resolution & Real Export System
        item {
            var musicVol by remember(project.id) { mutableFloatStateOf(project.bgMusicVolume.toFloat()) }
            var sfxVol by remember(project.id) { mutableFloatStateOf(project.sfxVolume.toFloat()) }
            var voiceVol by remember(project.id) { mutableFloatStateOf(project.voiceoverVolume.toFloat()) }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Audio Mix, Crop & Export Settings", style = MaterialTheme.typography.titleMedium)
                    }

                    Text("Background Music: ${(musicVol * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = musicVol,
                        onValueChange = { musicVol = it },
                        onValueChangeFinished = {
                            viewModel.updateProject(project.copy(bgMusicVolume = musicVol.toDouble()))
                        }
                    )
                    Text("Sound Effects (SFX): ${(sfxVol * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = sfxVol,
                        onValueChange = { sfxVol = it },
                        onValueChangeFinished = {
                            viewModel.updateProject(project.copy(sfxVolume = sfxVol.toDouble()))
                        }
                    )
                    Text("Voiceover & Dialogue: ${(voiceVol * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = voiceVol,
                        onValueChange = { voiceVol = it },
                        onValueChangeFinished = {
                            viewModel.updateProject(project.copy(voiceoverVolume = voiceVol.toDouble()))
                        }
                    )

                    Text("Crop / Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AspectRatioOption.entries.forEach { ratio ->
                            FilterChip(
                                selected = project.aspectRatio == ratio.id,
                                onClick = {
                                    viewModel.updateProject(project.copy(aspectRatio = ratio.id), "Aspect ratio set to ${ratio.label}")
                                },
                                label = { Text(ratio.label) },
                            )
                        }
                    }

                    Text("Export Resolution", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ResolutionOption.entries.forEach { res ->
                            FilterChip(
                                selected = project.resolution == res.id,
                                onClick = {
                                    viewModel.updateProject(project.copy(resolution = res.id), "Resolution set to ${res.id}")
                                },
                                label = { Text(res.label) },
                            )
                        }
                    }

                    when (val exp = exportState) {
                        is ExportUiState.Exporting -> {
                            LinearProgressIndicator(
                                progress = { exp.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Encoding H.264 MP4 animatic (${(exp.progress * 100).toInt()}%)...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        is ExportUiState.Success -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Export Complete (${exp.result.width}x${exp.result.height} MP4 • ${exp.result.durationSeconds}s)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = "Generated MP4 video, SRT subtitles, and .zepifilm.json project file.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    exp.result.mp4File,
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "video/mp4"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Exported MP4"))
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Share MP4")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    exp.result.srtFile,
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share SRT Subtitles"))
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Share SRT")
                                        }
                                    }
                                }
                            }
                        }
                        is ExportUiState.Error -> {
                            Text(
                                text = exp.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        ExportUiState.Idle -> Unit
                    }

                    Button(
                        onClick = { viewModel.exportProject(project) },
                        enabled = exportState !is ExportUiState.Exporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_mp4_button"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export ${project.resolution} MP4 + SRT + Project File")
                    }
                }
            }
        }
    }

    if (showSceneEditDialog && activeScene != null) {
        SceneEditorDialog(
            scene = activeScene,
            onDismiss = { showSceneEditDialog = false },
            onSave = { updated ->
                val list = project.scenes.toMutableList()
                list[safeSceneIndex] = updated
                viewModel.updateProject(project.copy(scenes = list), "Scene updated")
                showSceneEditDialog = false
            }
        )
    }

    if (showPublishDialog) {
        PublishMovieDialog(
            project = project,
            authorName = account?.displayName ?: "ZepiFilm Creator",
            onDismiss = { showPublishDialog = false },
            onPublish = { logline, license, isTemplate, price ->
                viewModel.updateProject(project.copy(licenseType = license.id, consentConfirmed = true))
                viewModel.publishProject(
                    project = project.copy(licenseType = license.id, consentConfirmed = true),
                    authorName = account?.displayName ?: "ZepiFilm Creator",
                    logline = logline,
                    marketplaceTemplate = isTemplate,
                    templatePriceUsd = price,
                )
                showPublishDialog = false
            }
        )
    }
}

@Composable
private fun SceneEditorDialog(
    scene: MovieScene,
    onDismiss: () -> Unit,
    onSave: (MovieScene) -> Unit,
) {
    var title by remember { mutableStateOf(scene.title) }
    var dialogue by remember { mutableStateOf(scene.dialogue) }
    var subtitle by remember { mutableStateOf(scene.subtitleText) }
    var overlay by remember { mutableStateOf(scene.overlayText) }
    var musicCue by remember { mutableStateOf(scene.musicCue) }
    var sfxCue by remember { mutableStateOf(scene.sfxCue) }
    var duration by remember { mutableFloatStateOf(scene.durationSeconds.toFloat()) }
    var transition by remember { mutableStateOf(SceneTransition.fromId(scene.transition)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Scene Timeline Clip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Scene Heading") })
                OutlinedTextField(value = dialogue, onValueChange = { dialogue = it }, label = { Text("Dialogue") })
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle Text") })
                OutlinedTextField(value = overlay, onValueChange = { overlay = it }, label = { Text("Text Overlay") })
                OutlinedTextField(value = musicCue, onValueChange = { musicCue = it }, label = { Text("Music Cue") })
                OutlinedTextField(value = sfxCue, onValueChange = { sfxCue = it }, label = { Text("SFX Cue") })
                Text("Clip Duration: ${duration.toInt()}s", style = MaterialTheme.typography.labelSmall)
                Slider(value = duration, onValueChange = { duration = it }, valueRange = 2f..30f)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SceneTransition.entries.forEach { t ->
                        FilterChip(
                            selected = transition == t,
                            onClick = { transition = t },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        scene.copy(
                            title = title.trim(),
                            dialogue = dialogue.trim(),
                            subtitleText = subtitle.trim(),
                            overlayText = overlay.trim(),
                            musicCue = musicCue.trim(),
                            sfxCue = sfxCue.trim(),
                            durationSeconds = duration.toLong().coerceIn(2L, 30L),
                            transition = transition.id,
                        )
                    )
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PublishMovieDialog(
    project: MovieProject,
    authorName: String,
    onDismiss: () -> Unit,
    onPublish: (String, LicenseOption, Boolean, Double) -> Unit,
) {
    var logline by remember { mutableStateOf(project.screenplaySummary.take(240)) }
    var license by remember { mutableStateOf(LicenseOption.fromId(project.licenseType)) }
    var isMarketplaceTemplate by remember { mutableStateOf(false) }
    var priceText by remember { mutableStateOf("9.99") }
    var consent by remember { mutableStateOf(project.consentConfirmed) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish '${project.title}'") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Publishing as $authorName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                OutlinedTextField(
                    value = logline,
                    onValueChange = { logline = it },
                    label = { Text("Public Logline") },
                    minLines = 2,
                )
                Text("License & Ownership", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LicenseOption.entries.forEach { opt ->
                        FilterChip(
                            selected = license == opt,
                            onClick = { license = opt },
                            label = { Text(opt.label) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.clickable { isMarketplaceTemplate = !isMarketplaceTemplate },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = isMarketplaceTemplate, onCheckedChange = { isMarketplaceTemplate = it })
                    Text("List as licensed Marketplace template", style = MaterialTheme.typography.bodySmall)
                }
                if (isMarketplaceTemplate) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Template Price (USD)") },
                        singleLine = true,
                    )
                }
                Row(
                    modifier = Modifier.clickable { consent = !consent },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text("I own/hold rights and confirm no unauthorized real-person likenesses.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = if (isMarketplaceTemplate) priceText.toDoubleOrNull()?.coerceIn(0.0, 9999.0) ?: 0.0 else 0.0
                    onPublish(logline, license, isMarketplaceTemplate, price)
                },
                enabled = consent && logline.isNotBlank(),
                modifier = Modifier.testTag("confirm_publish_button"),
            ) {
                Text("Publish Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
