package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiCharacter
import com.example.data.model.AspectRatioOption
import com.example.data.model.GenerationStatus
import com.example.data.model.MovieProject
import com.example.data.model.MovieScene
import com.example.data.model.SceneTransition
import com.example.data.model.StudioFormat
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "AiDirectorRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedDirectorPlan(
    val project: MovieProject,
    val suggestedCharacters: List<AiCharacter>,
)

class AiDirectorRepository(private val appContext: Context) {

    private val screenplaySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Cinematic movie or video title"),
            "genre" to Schema.string(description = "Genre label"),
            "directorNotes" to Schema.string(description = "AI Director guidance covering camera framing, pacing, continuity, and visual style"),
            "screenplaySummary" to Schema.string(description = "Full multi-act screenplay treatment and story summary"),
            "musicStyle" to Schema.string(description = "Recommended score instrumentation and mood"),
            "colorPalette" to Schema.string(description = "Cinematic color grading palette"),
            "creditsText" to Schema.string(description = "Formatted end credits block"),
            "characters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Original fictional character name"),
                        "role" to Schema.string(description = "Story role"),
                        "ageGroup" to Schema.string(description = "Age bracket such as Adult (30s)"),
                        "facialAppearance" to Schema.string(description = "Distinctive facial traits for visual consistency"),
                        "clothingStyle" to Schema.string(description = "Signature wardrobe"),
                        "personality" to Schema.string(description = "Core personality traits"),
                        "voiceStyle" to Schema.string(description = "Vocal tone and delivery style"),
                        "voiceGender" to Schema.enumeration(listOf("FEMALE", "MALE", "NEUTRAL")),
                    )
                ),
                description = "2 to 4 original fictional characters created for this production"
            ),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Scene heading e.g. EXT. HARBOR - DUSK"),
                        "visualPrompt" to Schema.string(description = "Detailed visual generation prompt maintaining character and wardrobe consistency"),
                        "cameraFraming" to Schema.string(description = "Camera shot and movement e.g. Slow Dolly In, Medium Close-Up"),
                        "lightingStyle" to Schema.string(description = "Lighting mood"),
                        "speakerName" to Schema.string(description = "Primary speaker or Narrator"),
                        "dialogue" to Schema.string(description = "Spoken character dialogue in the target language"),
                        "voiceover" to Schema.string(description = "Optional narrator line in the target language"),
                        "musicCue" to Schema.string(description = "Music cue for this scene"),
                        "sfxCue" to Schema.string(description = "Sound effects cue"),
                        "subtitleText" to Schema.string(description = "Clean subtitle text in the target language"),
                        "overlayText" to Schema.string(description = "On-screen title or lower-third text"),
                        "transition" to Schema.enumeration(listOf("CUT", "CROSSFADE", "DIP_TO_BLACK", "WHIP_PAN", "SLIDE")),
                        "durationSeconds" to Schema.integer(description = "Scene clip duration in seconds between 4 and 20"),
                    )
                ),
                description = "4 to 8 sequential scenes assembling the movie narrative"
            ),
        )
    )

    private fun directorConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = screenplaySchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = directorConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are the ZepiFilm AI Director and Screenwriter. " +
                        "Convert natural-language film descriptions into structured, production-ready screenplays, " +
                        "camera framing guides, original fictional characters (never real celebrities or living people), " +
                        "scene-by-scene visual prompts with character continuity, dialogue, voiceover narration, " +
                        "music/SFX cues, end credits, and subtitles in the requested language."
                )
            }
        )
    }

    private val fallbackDirectorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = directorConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are the ZepiFilm AI Director and Screenwriter. " +
                        "Convert natural-language film descriptions into structured, production-ready screenplays, " +
                        "original fictional characters, scene-by-scene visual prompts, dialogue, music/SFX cues, and subtitles."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryDirectorModel,
        fallback: GenerativeModel = fallbackDirectorModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateMovieBlueprint(
        userId: String,
        prompt: String,
        format: StudioFormat,
        targetDurationMinutes: Long,
        language: String,
        aspectRatio: AspectRatioOption,
        resolution: String,
        selectedCharacters: List<AiCharacter>,
        onStreamingBytes: (Int) -> Unit = {},
    ): GeneratedDirectorPlan {
        val castPrompt = if (selectedCharacters.isEmpty()) {
            "Create 2 to 3 original fictional characters suited to this story."
        } else {
            "Incorporate these existing original cast characters consistently across scenes: " +
                selectedCharacters.joinToString("; ") {
                    "${it.name} (${it.role}, appearance: ${it.facialAppearance}, wardrobe: ${it.clothingStyle}, voice: ${it.voiceStyle})"
                }
        }

        val fullPrompt = buildString {
            appendLine("Create a complete ZepiFilm AI production package:")
            appendLine("- Format: ${format.label} (${format.description})")
            appendLine("- Target Runtime: $targetDurationMinutes minutes")
            appendLine("- Output Language for dialogue, voiceover, titles, and subtitles: $language")
            appendLine("- Aspect Ratio: ${aspectRatio.label}")
            appendLine("- Cast Instructions: $castPrompt")
            appendLine("- Creator Story Description: $prompt")
            appendLine("Ensure scene visualPrompts remain in crisp cinematic English for storyboard image synthesis while dialogue, voiceover, and subtitleText are written natively in $language.")
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingBytes(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI Director returned an empty response.")
        }

        val root = JSONObject(jsonString)
        val title = root.optString("title", "Untitled Production").take(120)
        val genre = root.optString("genre", "Cinematic").take(50)
        val directorNotes = root.optString("directorNotes", "").take(2000)
        val screenplaySummary = root.optString("screenplaySummary", "").take(4000)
        val musicStyle = root.optString("musicStyle", "Cinematic Score").take(120)
        val colorPalette = root.optString("colorPalette", "Amber & Cyan").take(120)
        val creditsText = root.optString("creditsText", "Produced with ZepiFilm AI").take(1000)

        val charactersArray = root.optJSONArray("characters")
        val suggestedCharacters = buildList {
            if (charactersArray != null) {
                for (i in 0 until charactersArray.length()) {
                    val obj = charactersArray.optJSONObject(i) ?: continue
                    add(
                        AiCharacter(
                            userId = userId,
                            name = obj.optString("name", "Character ${i + 1}").take(80),
                            role = obj.optString("role", "Lead").take(80),
                            ageGroup = obj.optString("ageGroup", "Adult").take(40),
                            facialAppearance = obj.optString("facialAppearance", "").take(500),
                            clothingStyle = obj.optString("clothingStyle", "").take(500),
                            personality = obj.optString("personality", "").take(500),
                            voiceStyle = obj.optString("voiceStyle", "Warm Cinematic").take(80),
                            voiceGender = obj.optString("voiceGender", "NEUTRAL"),
                            language = language,
                            description = "${obj.optString("role")} — ${obj.optString("personality")}".take(1000),
                            originalLikenessConfirmed = true,
                        )
                    )
                }
            }
        }

        val scenesArray = root.optJSONArray("scenes")
        val scenes = buildList {
            if (scenesArray != null) {
                for (i in 0 until scenesArray.length()) {
                    val obj = scenesArray.optJSONObject(i) ?: continue
                    val transitionRaw = obj.optString("transition", "CROSSFADE")
                    val transition = SceneTransition.fromId(transitionRaw).id
                    add(
                        MovieScene(
                            sceneId = "sc_${UUID.randomUUID().toString().take(8)}",
                            orderIndex = i.toLong(),
                            title = obj.optString("title", "Scene ${i + 1}").take(120),
                            visualPrompt = obj.optString("visualPrompt", prompt).take(800),
                            cameraFraming = obj.optString("cameraFraming", "Wide Establishing").take(100),
                            lightingStyle = obj.optString("lightingStyle", "Cinematic Key").take(100),
                            dialogue = obj.optString("dialogue", "").take(600),
                            voiceover = obj.optString("voiceover", "").take(600),
                            speakerName = obj.optString("speakerName", "Narrator").take(80),
                            musicCue = obj.optString("musicCue", musicStyle).take(120),
                            sfxCue = obj.optString("sfxCue", "Ambient Tone").take(120),
                            subtitleText = obj.optString("subtitleText", obj.optString("dialogue", "")).take(400),
                            overlayText = obj.optString("overlayText", "").take(120),
                            transition = transition,
                            durationSeconds = obj.optLong("durationSeconds", 6L).coerceIn(3L, 30L),
                            localImagePath = "",
                        )
                    )
                }
            }
        }

        val project = MovieProject(
            userId = userId,
            title = title,
            prompt = prompt,
            format = format.id,
            genre = genre,
            targetDurationMinutes = targetDurationMinutes,
            language = language,
            aspectRatio = aspectRatio.id,
            resolution = resolution,
            generationStatus = GenerationStatus.READY.id,
            directorNotes = directorNotes,
            screenplaySummary = screenplaySummary,
            musicStyle = musicStyle,
            colorPalette = colorPalette,
            creditsText = creditsText,
            castCharacterIds = selectedCharacters.mapNotNull { it.id.takeIf(String::isNotBlank) },
            scenes = scenes,
        )

        return GeneratedDirectorPlan(project = project, suggestedCharacters = suggestedCharacters)
    }

    suspend fun generateStoryboardFrame(
        prompt: String,
        aspectRatioOption: AspectRatioOption,
        fileNamePrefix: String,
    ): String {
        val ratio = when (aspectRatioOption) {
            AspectRatioOption.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
            AspectRatioOption.VERTICAL_9_16 -> AspectRatio.PORTRAIT_9x16
            AspectRatioOption.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
        }
        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .build()
            }
        )

        val bitmap: Bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("No image was returned by Gemini Nano Banana 2.1.")
        }

        val dir = File(appContext.filesDir, "storyboards").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        return file.absolutePath
    }
}
