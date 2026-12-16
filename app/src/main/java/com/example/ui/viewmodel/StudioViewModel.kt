package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminRecord
import com.example.data.model.AiCharacter
import com.example.data.model.AspectRatioOption
import com.example.data.model.ContentReport
import com.example.data.model.CreatorProfile
import com.example.data.model.FollowingEntry
import com.example.data.model.GenerationStatus
import com.example.data.model.MovieComment
import com.example.data.model.MovieProject
import com.example.data.model.MovieScene
import com.example.data.model.PublishedMovie
import com.example.data.model.StudioFormat
import com.example.data.model.UserAccount
import com.example.data.repository.AiDirectorRepository
import com.example.data.repository.StudioRepository
import com.example.media.ExportResult
import com.example.media.VideoExportEngine
import com.example.media.VoicePreviewManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Streaming(val statusText: String, val bytesReceived: Int) : GenerationUiState
    data class Success(val projectId: String, val title: String) : GenerationUiState
    data class Error(val message: String, val recoverableDraftId: String? = null) : GenerationUiState
}

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data class Loading(val targetId: String) : ImageGenState
    data class Success(val targetId: String, val filePath: String) : ImageGenState
    data class Error(val targetId: String, val message: String) : ImageGenState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

class StudioViewModel(
    private val appContext: Context,
    private val studioRepo: StudioRepository,
    private val aiRepo: AiDirectorRepository,
    private val voiceManager: VoicePreviewManager,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser?,
) : ViewModel() {

    val isAdmin: Boolean = studioRepo.isCurrentUserAdmin()
    val isEmailVerified: Boolean = firebaseUser?.isEmailVerified == true
    val userEmail: String = firebaseUser?.email.orEmpty()

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        studioRepo.observeUserAccount(currentUserId).toUiStateFlow("account")

    val projectsState: StateFlow<UiState<List<MovieProject>>> =
        studioRepo.observeProjects(currentUserId).toUiStateFlow("projects")

    val charactersState: StateFlow<UiState<List<AiCharacter>>> =
        studioRepo.observeCharacters(currentUserId).toUiStateFlow("characters")

    val publishedMoviesState: StateFlow<UiState<List<PublishedMovie>>> =
        studioRepo.observePublishedMovies(currentUserId).toUiStateFlow("community movies")

    val creatorsState: StateFlow<UiState<List<CreatorProfile>>> =
        studioRepo.observeCreatorProfiles(currentUserId).toUiStateFlow("creators")

    val followingState: StateFlow<UiState<List<FollowingEntry>>> =
        studioRepo.observeFollowing(currentUserId).toUiStateFlow("following")

    val myReportsState: StateFlow<UiState<List<ContentReport>>> =
        studioRepo.observeMyReports(currentUserId).toUiStateFlow("my reports")

    val adminReportsState: StateFlow<UiState<List<ContentReport>>> =
        if (isAdmin) studioRepo.observeAllReportsForAdmin(currentUserId).toUiStateFlow("admin reports")
        else flowOf(UiState.Success(emptyList<ContentReport>()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val adminRecordsState: StateFlow<UiState<List<AdminRecord>>> =
        if (isAdmin) studioRepo.observeAdminRecords(currentUserId).toUiStateFlow("admin records")
        else flowOf(UiState.Success(emptyList<AdminRecord>()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val adminMoviesState: StateFlow<UiState<List<PublishedMovie>>> =
        if (isAdmin) studioRepo.observeAllPublishedMoviesForAdmin(currentUserId).toUiStateFlow("admin movies")
        else flowOf(UiState.Success(emptyList<PublishedMovie>()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _studioPromptDraft = MutableStateFlow("")
    val studioPromptDraft: StateFlow<String> = _studioPromptDraft.asStateFlow()

    private val _studioFormatDraft = MutableStateFlow(StudioFormat.SHORT_FILM)
    val studioFormatDraft: StateFlow<StudioFormat> = _studioFormatDraft.asStateFlow()

    private val _activeMovieComments = MutableStateFlow<List<MovieComment>>(emptyList())
    val activeMovieComments: StateFlow<List<MovieComment>> = _activeMovieComments.asStateFlow()

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                studioRepo.ensureUserAccount(firebaseUser)
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    fun selectProject(projectId: String?) {
        _selectedProjectId.value = projectId
        _exportState.value = ExportUiState.Idle
    }

    fun applyStudioTemplate(promptSnippet: String, format: StudioFormat) {
        val current = _studioPromptDraft.value.trim()
        _studioPromptDraft.value = if (current.isBlank()) promptSnippet else "$current\n$promptSnippet"
        _studioFormatDraft.value = format
    }

    fun updateStudioDraft(prompt: String, format: StudioFormat) {
        _studioPromptDraft.value = prompt
        _studioFormatDraft.value = format
    }

    fun resetGenerationState() {
        _generationState.value = GenerationUiState.Idle
    }

    fun generateMovieWithAiDirector(
        prompt: String,
        format: StudioFormat,
        durationMinutes: Long,
        language: String,
        aspectRatio: AspectRatioOption,
        resolution: String,
        selectedCharacters: List<AiCharacter>,
        autoSaveCast: Boolean = true,
    ) {
        if (prompt.isBlank()) {
            _generationState.value = GenerationUiState.Error("Please enter a movie description first.")
            return
        }
        viewModelScope.launch {
            var draftId: String? = null
            _generationState.value = GenerationUiState.Streaming(
                statusText = "AI Director is structuring screenplay & scenes in $language...",
                bytesReceived = 0
            )
            try {
                // Save an interrupted-recovery checkpoint first so work is never lost on timeout/disconnect
                val checkpoint = MovieProject(
                    userId = currentUserId,
                    title = prompt.trim().take(48).ifBlank { "New Production" },
                    prompt = prompt.trim(),
                    format = format.id,
                    targetDurationMinutes = durationMinutes,
                    language = language,
                    aspectRatio = aspectRatio.id,
                    resolution = resolution,
                    generationStatus = GenerationStatus.SCRIPTING.id,
                    castCharacterIds = selectedCharacters.mapNotNull { it.id.takeIf(String::isNotBlank) },
                )
                draftId = studioRepo.saveProject(checkpoint).getOrNull()

                val plan = aiRepo.generateMovieBlueprint(
                    userId = currentUserId,
                    prompt = prompt.trim(),
                    format = format,
                    targetDurationMinutes = durationMinutes,
                    language = language,
                    aspectRatio = aspectRatio,
                    resolution = resolution,
                    selectedCharacters = selectedCharacters,
                    onStreamingBytes = { bytes ->
                        _generationState.value = GenerationUiState.Streaming(
                            statusText = "Streaming screenplay, dialogue, music cues & subtitles ($language)...",
                            bytesReceived = bytes,
                        )
                    }
                )

                val savedCastIds = mutableListOf<String>()
                savedCastIds.addAll(selectedCharacters.mapNotNull { it.id.takeIf(String::isNotBlank) })
                if (autoSaveCast && selectedCharacters.isEmpty()) {
                    plan.suggestedCharacters.forEach { character ->
                        studioRepo.saveCharacter(character).getOrNull()?.let { savedCastIds.add(it) }
                    }
                }

                val finalProject = plan.project.copy(
                    id = draftId.orEmpty(),
                    castCharacterIds = savedCastIds.distinct(),
                )
                val savedResult = studioRepo.saveProject(finalProject)
                val savedId = savedResult.getOrThrow()

                val creditCost = when {
                    durationMinutes >= 60L -> 15L
                    durationMinutes >= 30L -> 10L
                    durationMinutes >= 10L -> 5L
                    else -> 2L
                }
                studioRepo.spendCredits(currentUserId, creditCost)

                _selectedProjectId.value = savedId
                _generationState.value = GenerationUiState.Success(savedId, finalProject.title)
                _statusBanner.value = "Production '${finalProject.title}' generated & saved."
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI movie generation timed out", e)
                markDraftInterrupted(draftId, prompt, format, durationMinutes, language, aspectRatio, resolution)
                _generationState.value = GenerationUiState.Error(
                    "AI Director timed out after failover. A recoverable draft was saved to your project history.",
                    recoverableDraftId = draftId,
                )
            } catch (e: CancellationException) {
                markDraftInterrupted(draftId, prompt, format, durationMinutes, language, aspectRatio, resolution)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI movie generation failed", e)
                markDraftInterrupted(draftId, prompt, format, durationMinutes, language, aspectRatio, resolution)
                _generationState.value = GenerationUiState.Error(
                    e.localizedMessage ?: "AI Director generation failed.",
                    recoverableDraftId = draftId,
                )
            }
        }
    }

    private suspend fun markDraftInterrupted(
        draftId: String?,
        prompt: String,
        format: StudioFormat,
        durationMinutes: Long,
        language: String,
        aspectRatio: AspectRatioOption,
        resolution: String,
    ) {
        if (draftId.isNullOrBlank()) return
        studioRepo.saveProject(
            MovieProject(
                id = draftId,
                userId = currentUserId,
                title = prompt.trim().take(48).ifBlank { "Interrupted Project" },
                prompt = prompt.trim(),
                format = format.id,
                targetDurationMinutes = durationMinutes,
                language = language,
                aspectRatio = aspectRatio.id,
                resolution = resolution,
                generationStatus = GenerationStatus.INTERRUPTED.id,
            )
        )
    }

    fun resumeInterruptedProject(project: MovieProject) {
        generateMovieWithAiDirector(
            prompt = project.prompt.ifBlank { project.title },
            format = StudioFormat.fromId(project.format),
            durationMinutes = project.targetDurationMinutes,
            language = project.language,
            aspectRatio = AspectRatioOption.fromId(project.aspectRatio),
            resolution = project.resolution,
            selectedCharacters = emptyList(),
        )
    }

    fun generateSceneKeyframe(project: MovieProject, sceneIndex: Int) {
        val scene = project.scenes.getOrNull(sceneIndex) ?: return
        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading(scene.sceneId)
            try {
                val prompt = buildString {
                    append("Cinematic film still, ")
                    append(scene.visualPrompt.ifBlank { scene.title })
                    append(". Camera framing: ${scene.cameraFraming}. ")
                    append("Lighting: ${scene.lightingStyle}. ")
                    if (project.colorPalette.isNotBlank()) {
                        append("Color palette: ${project.colorPalette}. ")
                    }
                    append("No text or watermarks.")
                }
                val filePath = aiRepo.generateStoryboardFrame(
                    prompt = prompt,
                    aspectRatioOption = AspectRatioOption.fromId(project.aspectRatio),
                    fileNamePrefix = "scene_${project.id}_${scene.sceneId}",
                )
                val updatedScenes = project.scenes.toMutableList()
                updatedScenes[sceneIndex] = scene.copy(localImagePath = filePath)
                studioRepo.saveProject(project.copy(scenes = updatedScenes))
                _imageGenState.value = ImageGenState.Success(scene.sceneId, filePath)
                _statusBanner.value = "Generated storyboard keyframe for ${scene.title}."
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenState.Error(scene.sceneId, "Keyframe synthesis timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene keyframe generation failed", e)
                _imageGenState.value = ImageGenState.Error(
                    scene.sceneId,
                    e.localizedMessage ?: "Keyframe generation failed (check Blaze plan & App Check)."
                )
            }
        }
    }

    fun generateCharacterPortrait(character: AiCharacter) {
        viewModelScope.launch {
            val targetId = character.id.ifBlank { "new_char" }
            _imageGenState.value = ImageGenState.Loading(targetId)
            try {
                val prompt = buildString {
                    append("Original fictional film character studio portrait of ${character.name}, ")
                    append("${character.ageGroup}. ")
                    if (character.facialAppearance.isNotBlank()) {
                        append("Facial appearance: ${character.facialAppearance}. ")
                    }
                    if (character.clothingStyle.isNotBlank()) {
                        append("Clothing: ${character.clothingStyle}. ")
                    }
                    append("Cinematic studio rim lighting, dark backdrop, photorealistic, no text.")
                }
                val filePath = aiRepo.generateStoryboardFrame(
                    prompt = prompt,
                    aspectRatioOption = AspectRatioOption.SQUARE_1_1,
                    fileNamePrefix = "char_${character.name.take(16).replace(Regex("[^a-zA-Z0-9]"), "_")}",
                )
                if (character.id.isNotBlank()) {
                    studioRepo.saveCharacter(character.copy(localPortraitPath = filePath))
                }
                _imageGenState.value = ImageGenState.Success(targetId, filePath)
                _statusBanner.value = "Generated character portrait for ${character.name}."
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenState.Error(targetId, "Portrait generation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Portrait generation failed", e)
                _imageGenState.value = ImageGenState.Error(
                    targetId,
                    e.localizedMessage ?: "Portrait generation failed (requires Blaze plan & App Check)."
                )
            }
        }
    }

    fun updateProject(project: MovieProject, successMessage: String? = null) {
        viewModelScope.launch {
            val result = studioRepo.saveProject(project)
            result.onSuccess {
                if (successMessage != null) _statusBanner.value = successMessage
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save project"
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            studioRepo.deleteProject(projectId).onSuccess {
                if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
                _statusBanner.value = "Project deleted."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Delete failed."
            }
        }
    }

    fun saveCharacter(character: AiCharacter) {
        viewModelScope.launch {
            studioRepo.saveCharacter(character).onSuccess {
                _statusBanner.value = "Saved AI character '${character.name}'."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to save character."
            }
        }
    }

    fun deleteCharacter(characterId: String) {
        viewModelScope.launch {
            studioRepo.deleteCharacter(characterId).onSuccess {
                _statusBanner.value = "Character removed."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to remove character."
            }
        }
    }

    fun auditionVoice(text: String, language: String, pitch: Float = 1.0f, rate: Float = 1.0f) {
        val ok = voiceManager.speak(text, language, pitch, rate)
        if (!ok) {
            _statusBanner.value = "On-device TTS voice engine is initializing or lacks text for $language."
        }
    }

    fun stopVoice() {
        voiceManager.stop()
    }

    fun exportProject(project: MovieProject) {
        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0.05f)
            try {
                val result = VideoExportEngine.exportProjectPackage(
                    context = appContext,
                    project = project,
                    onProgress = { progress ->
                        _exportState.value = ExportUiState.Exporting(progress)
                    }
                )
                _exportState.value = ExportUiState.Success(result)
                _statusBanner.value = "Exported ${project.resolution} MP4, SRT subtitles, and project JSON."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _exportState.value = ExportUiState.Error(e.localizedMessage ?: "Video export failed.")
            }
        }
    }

    fun publishProject(
        project: MovieProject,
        authorName: String,
        logline: String,
        marketplaceTemplate: Boolean,
        templatePriceUsd: Double,
    ) {
        viewModelScope.launch {
            studioRepo.publishProjectToCommunity(
                project = project,
                authorName = authorName,
                logline = logline,
                marketplaceTemplate = marketplaceTemplate,
                templatePriceUsd = templatePriceUsd,
            ).onSuccess {
                _statusBanner.value = "Published '${project.title}' to Community & Marketplace!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to publish movie."
            }
        }
    }

    fun loadCommentsForMovie(movieId: String) {
        viewModelScope.launch {
            studioRepo.observeComments(currentUserId, movieId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _statusBanner.value = e.localizedMessage ?: "Failed to load comments."
                }
                .collect { comments ->
                    _activeMovieComments.value = comments
                }
        }
    }

    fun submitComment(movieId: String, authorName: String, text: String, rating: Long) {
        viewModelScope.launch {
            studioRepo.addCommentAndRating(movieId, authorName, text, rating)
                .onSuccess { _statusBanner.value = "Review & rating posted." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to post review." }
        }
    }

    fun toggleFollow(creator: CreatorProfile, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            studioRepo.toggleFollowCreator(creator, currentlyFollowing)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Action failed." }
        }
    }

    fun submitReport(targetId: String, targetType: String, reason: String, details: String) {
        viewModelScope.launch {
            studioRepo.submitReport(targetId, targetType, reason, details)
                .onSuccess { _statusBanner.value = "Content report submitted to moderation team." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Report failed." }
        }
    }

    fun submitAppeal(reportId: String, appealNote: String) {
        viewModelScope.launch {
            studioRepo.submitReportAppeal(reportId, appealNote)
                .onSuccess { _statusBanner.value = "Appeal submitted for review." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Appeal failed." }
        }
    }

    fun updateAccountSettings(
        displayName: String,
        preferredLanguage: String,
        lowBandwidthMode: Boolean,
        autoSaveEnabled: Boolean,
    ) {
        viewModelScope.launch {
            studioRepo.updateUserPreferences(
                userId = currentUserId,
                displayName = displayName,
                preferredLanguage = preferredLanguage,
                lowBandwidthMode = lowBandwidthMode,
                autoSaveEnabled = autoSaveEnabled,
            ).onSuccess {
                _statusBanner.value = "Account settings saved."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun adminModerateMovie(movieId: String, status: String) {
        viewModelScope.launch {
            studioRepo.adminModerateMovie(movieId, status)
                .onSuccess { _statusBanner.value = "Movie status updated to $status." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Moderation failed." }
        }
    }

    fun adminResolveReport(reportId: String, status: String) {
        viewModelScope.launch {
            studioRepo.adminResolveReport(reportId, status)
                .onSuccess { _statusBanner.value = "Report marked $status." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun adminCreateRecord(
        targetUserId: String,
        recordType: String,
        summary: String,
        amountUsd: Double,
        creditsDelta: Long,
    ) {
        viewModelScope.launch {
            studioRepo.adminCreateRecord(
                targetUserId = targetUserId,
                recordType = recordType,
                summary = summary,
                amountUsd = amountUsd,
                creditsDelta = creditsDelta,
                status = "COMPLETED",
            ).onSuccess {
                _statusBanner.value = "Admin record logged ($recordType)."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to create admin record."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.shutdown()
    }
}
