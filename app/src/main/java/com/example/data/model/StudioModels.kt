package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudioFormat(
    val id: String,
    val label: String,
    val defaultMinutes: Long,
    val defaultAspectRatio: AspectRatioOption,
    val description: String,
) {
    FULL_MOVIE("FULL_MOVIE", "Full-Length Movie", 90L, AspectRatioOption.LANDSCAPE_16_9, "Feature film multi-act narrative"),
    SHORT_FILM("SHORT_FILM", "Short Film", 10L, AspectRatioOption.LANDSCAPE_16_9, "Festival-ready dramatic short"),
    YOUTUBE_VIDEO("YOUTUBE_VIDEO", "YouTube Video", 10L, AspectRatioOption.LANDSCAPE_16_9, "Widescreen creator deep-dive"),
    YOUTUBE_SHORTS("YOUTUBE_SHORTS", "YouTube Shorts", 1L, AspectRatioOption.VERTICAL_9_16, "Punchy 60s vertical story"),
    MUSIC_VIDEO("MUSIC_VIDEO", "Music Video", 5L, AspectRatioOption.LANDSCAPE_16_9, "Beat-synced visual choreography"),
    DOCUMENTARY("DOCUMENTARY", "Documentary", 30L, AspectRatioOption.LANDSCAPE_16_9, "Narrated archival & interview arc"),
    EDUCATIONAL("EDUCATIONAL", "Educational", 10L, AspectRatioOption.LANDSCAPE_16_9, "Structured visual explainer"),
    ADVERTISEMENT("ADVERTISEMENT", "Advertisement", 1L, AspectRatioOption.LANDSCAPE_16_9, "High-conversion commercial spot"),
    TRAILER("TRAILER", "Movie Trailer", 1L, AspectRatioOption.LANDSCAPE_16_9, "High-tempo theatrical teaser"),
    ANIMATED_FILM("ANIMATED_FILM", "Animated Film", 30L, AspectRatioOption.LANDSCAPE_16_9, "Stylized 3D/2D animated cinema"),
    CHILDRENS_STORY("CHILDRENS_STORY", "Children's Story", 5L, AspectRatioOption.LANDSCAPE_16_9, "Warm illustrated bedtime fable"),
    BUSINESS_PROMO("BUSINESS_PROMO", "Business Promo", 1L, AspectRatioOption.SQUARE_1_1, "Brand pitch & product showcase"),
    SOCIAL_MEDIA("SOCIAL_MEDIA", "Social Media", 1L, AspectRatioOption.VERTICAL_9_16, "Multi-platform social reel");

    companion object {
        fun fromId(raw: String): StudioFormat =
            entries.firstOrNull { it.id == raw } ?: SHORT_FILM
    }
}

enum class AspectRatioOption(val id: String, val label: String, val widthRatio: Int, val heightRatio: Int) {
    LANDSCAPE_16_9("LANDSCAPE_16_9", "16:9 Landscape", 16, 9),
    VERTICAL_9_16("VERTICAL_9_16", "9:16 Vertical", 9, 16),
    SQUARE_1_1("SQUARE_1_1", "1:1 Square", 1, 1);

    companion object {
        fun fromId(raw: String): AspectRatioOption =
            entries.firstOrNull { it.id == raw } ?: LANDSCAPE_16_9
    }
}

enum class ResolutionOption(val id: String, val label: String, val baseShortSide: Int) {
    P480("480p", "480p (Low-Bandwidth)", 480),
    P720("720p", "720p HD", 720),
    P1080("1080p", "1080p Full HD", 1080);

    companion object {
        fun fromId(raw: String): ResolutionOption =
            entries.firstOrNull { it.id == raw } ?: P720
    }
}

enum class GenerationStatus(val id: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    SCRIPTING("SCRIPTING", "Scripting"),
    STORYBOARDING("STORYBOARDING", "Storyboarding"),
    READY("READY", "Ready"),
    INTERRUPTED("INTERRUPTED", "Interrupted (Recoverable)");

    companion object {
        fun fromId(raw: String): GenerationStatus =
            entries.firstOrNull { it.id == raw } ?: DRAFT
    }
}

enum class VisibilityOption(val id: String, val label: String) {
    PRIVATE("PRIVATE", "Private"),
    UNLISTED("UNLISTED", "Unlisted Link"),
    PUBLIC("PUBLIC", "Public Community");

    companion object {
        fun fromId(raw: String): VisibilityOption =
            entries.firstOrNull { it.id == raw } ?: PRIVATE
    }
}

enum class LicenseOption(val id: String, val label: String) {
    ALL_RIGHTS_RESERVED("ALL_RIGHTS_RESERVED", "All Rights Reserved"),
    CC_BY("CC_BY", "Creative Commons (CC-BY)"),
    COMMERCIAL_LICENSE("COMMERCIAL_LICENSE", "Commercial Template License");

    companion object {
        fun fromId(raw: String): LicenseOption =
            entries.firstOrNull { it.id == raw } ?: ALL_RIGHTS_RESERVED
    }
}

enum class VoiceGender(val id: String, val label: String) {
    FEMALE("FEMALE", "Female"),
    MALE("MALE", "Male"),
    NEUTRAL("NEUTRAL", "Neutral");

    companion object {
        fun fromId(raw: String): VoiceGender =
            entries.firstOrNull { it.id == raw } ?: NEUTRAL
    }
}

enum class SceneTransition(val id: String, val label: String) {
    CUT("CUT", "Hard Cut"),
    CROSSFADE("CROSSFADE", "Crossfade"),
    DIP_TO_BLACK("DIP_TO_BLACK", "Dip to Black"),
    WHIP_PAN("WHIP_PAN", "Whip Pan"),
    SLIDE("SLIDE", "Slide");

    companion object {
        fun fromId(raw: String): SceneTransition =
            entries.firstOrNull { it.id == raw } ?: CROSSFADE
    }
}

object SupportedLanguages {
    val all = listOf(
        "English" to "en",
        "Kiswahili" to "sw",
        "Arabic" to "ar",
        "French" to "fr",
        "Spanish" to "es",
        "Portuguese" to "pt",
        "Hindi" to "hi",
        "Chinese" to "zh",
    )

    val durationsMinutes = listOf(1L, 5L, 10L, 30L, 60L, 90L)
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val preferredLanguage: String = "English",
    val lowBandwidthMode: Boolean = false,
    val autoSaveEnabled: Boolean = true,
    val subscriptionTier: String = "FREE",
    val creditsBalance: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MovieScene(
    val sceneId: String = "",
    val orderIndex: Long = 0L,
    val title: String = "",
    val visualPrompt: String = "",
    val cameraFraming: String = "Wide Establishing",
    val lightingStyle: String = "Golden Hour",
    val dialogue: String = "",
    val voiceover: String = "",
    val speakerName: String = "Narrator",
    val musicCue: String = "Atmospheric Score",
    val sfxCue: String = "Ambient Room Tone",
    val subtitleText: String = "",
    val overlayText: String = "",
    val transition: String = SceneTransition.CROSSFADE.id,
    val durationSeconds: Long = 6L,
    val localImagePath: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "sceneId" to sceneId.take(64),
        "orderIndex" to orderIndex,
        "title" to title.take(120),
        "visualPrompt" to visualPrompt.take(800),
        "cameraFraming" to cameraFraming.take(100),
        "lightingStyle" to lightingStyle.take(100),
        "dialogue" to dialogue.take(600),
        "voiceover" to voiceover.take(600),
        "speakerName" to speakerName.take(80),
        "musicCue" to musicCue.take(120),
        "sfxCue" to sfxCue.take(120),
        "subtitleText" to subtitleText.take(400),
        "overlayText" to overlayText.take(120),
        "transition" to transition,
        "durationSeconds" to durationSeconds.coerceIn(2L, 60L),
        "localImagePath" to localImagePath.take(300),
    )
}

@Keep
@IgnoreExtraProperties
data class MovieProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val prompt: String = "",
    val format: String = StudioFormat.SHORT_FILM.id,
    val genre: String = "Drama",
    val targetDurationMinutes: Long = 5L,
    val language: String = "English",
    val aspectRatio: String = AspectRatioOption.LANDSCAPE_16_9.id,
    val resolution: String = ResolutionOption.P720.id,
    val generationStatus: String = GenerationStatus.DRAFT.id,
    val directorNotes: String = "",
    val screenplaySummary: String = "",
    val musicStyle: String = "",
    val colorPalette: String = "",
    val creditsText: String = "",
    val visibility: String = VisibilityOption.PRIVATE.id,
    val licenseType: String = LicenseOption.ALL_RIGHTS_RESERVED.id,
    val consentConfirmed: Boolean = true,
    val bgMusicVolume: Double = 0.55,
    val sfxVolume: Double = 0.65,
    val voiceoverVolume: Double = 0.90,
    val scenes: List<MovieScene> = emptyList(),
    val castCharacterIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.ifBlank { "Untitled Film" }.take(120),
        "prompt" to prompt.take(2000),
        "format" to format.take(50),
        "genre" to genre.take(50),
        "targetDurationMinutes" to targetDurationMinutes.coerceIn(1L, 90L),
        "language" to language.ifBlank { "English" }.take(40),
        "aspectRatio" to aspectRatio,
        "resolution" to resolution,
        "generationStatus" to generationStatus,
        "directorNotes" to directorNotes.take(2000),
        "screenplaySummary" to screenplaySummary.take(4000),
        "musicStyle" to musicStyle.take(120),
        "colorPalette" to colorPalette.take(120),
        "creditsText" to creditsText.take(1000),
        "visibility" to visibility,
        "licenseType" to licenseType,
        "consentConfirmed" to consentConfirmed,
        "bgMusicVolume" to bgMusicVolume.coerceIn(0.0, 1.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 1.0),
        "voiceoverVolume" to voiceoverVolume.coerceIn(0.0, 1.0),
        "scenes" to scenes.take(30).mapIndexed { idx, s -> s.copy(orderIndex = idx.toLong()).toMap() },
        "castCharacterIds" to castCharacterIds.take(20),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.ifBlank { "Untitled Film" }.take(120),
        "prompt" to prompt.take(2000),
        "format" to format.take(50),
        "genre" to genre.take(50),
        "targetDurationMinutes" to targetDurationMinutes.coerceIn(1L, 90L),
        "language" to language.ifBlank { "English" }.take(40),
        "aspectRatio" to aspectRatio,
        "resolution" to resolution,
        "generationStatus" to generationStatus,
        "directorNotes" to directorNotes.take(2000),
        "screenplaySummary" to screenplaySummary.take(4000),
        "musicStyle" to musicStyle.take(120),
        "colorPalette" to colorPalette.take(120),
        "creditsText" to creditsText.take(1000),
        "visibility" to visibility,
        "licenseType" to licenseType,
        "consentConfirmed" to consentConfirmed,
        "bgMusicVolume" to bgMusicVolume.coerceIn(0.0, 1.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 1.0),
        "voiceoverVolume" to voiceoverVolume.coerceIn(0.0, 1.0),
        "scenes" to scenes.take(30).mapIndexed { idx, s -> s.copy(orderIndex = idx.toLong()).toMap() },
        "castCharacterIds" to castCharacterIds.take(20),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AiCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val role: String = "",
    val ageGroup: String = "Adult (25-40)",
    val facialAppearance: String = "",
    val clothingStyle: String = "",
    val personality: String = "",
    val voiceStyle: String = "Warm Cinematic",
    val voiceGender: String = VoiceGender.FEMALE.id,
    val language: String = "English",
    val pitch: Double = 1.0,
    val speechRate: Double = 1.0,
    val description: String = "",
    val localPortraitPath: String = "",
    val originalLikenessConfirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.ifBlank { "Original Character" }.take(80),
        "role" to role.take(80),
        "ageGroup" to ageGroup.ifBlank { "Adult" }.take(40),
        "facialAppearance" to facialAppearance.take(500),
        "clothingStyle" to clothingStyle.take(500),
        "personality" to personality.take(500),
        "voiceStyle" to voiceStyle.ifBlank { "Warm Cinematic" }.take(80),
        "voiceGender" to voiceGender,
        "language" to language.ifBlank { "English" }.take(40),
        "pitch" to pitch.coerceIn(0.5, 2.0),
        "speechRate" to speechRate.coerceIn(0.5, 2.0),
        "description" to description.take(1000),
        "localPortraitPath" to localPortraitPath.take(300),
        "originalLikenessConfirmed" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.ifBlank { "Original Character" }.take(80),
        "role" to role.take(80),
        "ageGroup" to ageGroup.ifBlank { "Adult" }.take(40),
        "facialAppearance" to facialAppearance.take(500),
        "clothingStyle" to clothingStyle.take(500),
        "personality" to personality.take(500),
        "voiceStyle" to voiceStyle.ifBlank { "Warm Cinematic" }.take(80),
        "voiceGender" to voiceGender,
        "language" to language.ifBlank { "English" }.take(40),
        "pitch" to pitch.coerceIn(0.5, 2.0),
        "speechRate" to speechRate.coerceIn(0.5, 2.0),
        "description" to description.take(1000),
        "localPortraitPath" to localPortraitPath.take(300),
        "originalLikenessConfirmed" to true,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class PublishedMovie(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val sourceProjectId: String = "",
    val title: String = "",
    val logline: String = "",
    val format: String = StudioFormat.SHORT_FILM.id,
    val genre: String = "Drama",
    val language: String = "English",
    val durationMinutes: Long = 5L,
    val aspectRatio: String = AspectRatioOption.LANDSCAPE_16_9.id,
    val resolution: String = ResolutionOption.P720.id,
    val licenseType: String = LicenseOption.CC_BY.id,
    val marketplaceTemplate: Boolean = false,
    val templatePriceUsd: Double = 0.0,
    val consentConfirmed: Boolean = true,
    val moderationStatus: String = "APPROVED",
    val ratingSum: Double = 0.0,
    val ratingCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val averageRating: Double
        get() = if (ratingCount > 0L) ratingSum / ratingCount.toDouble() else 0.0
}

@Keep
@IgnoreExtraProperties
data class MovieComment(
    @DocumentId val id: String = "",
    val movieId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val rating: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bio: String = "",
    val specialty: String = "AI Director",
    val followersCount: Long = 0L,
    val publishedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowingEntry(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetId: String = "",
    val targetType: String = "MOVIE",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val appealNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val recordType: String = "CREDIT_ADJUSTMENT",
    val summary: String = "",
    val amountUsd: Double = 0.0,
    val creditsDelta: Long = 0L,
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class LibraryCategory(val label: String) {
    ALL("All"),
    ENVIRONMENTS("Environments"),
    MUSIC_SFX("Music & SFX"),
    TEMPLATES("Templates"),
    EFFECTS("Video Effects"),
}

data class LibraryAsset(
    val id: String,
    val category: LibraryCategory,
    val title: String,
    val subtitle: String,
    val tag: String,
    val promptSnippet: String,
    val suggestedFormat: StudioFormat = StudioFormat.SHORT_FILM,
)

object StudioLibraryCatalog {
    val assets = listOf(
        LibraryAsset("env_1", LibraryCategory.ENVIRONMENTS, "Nairobi Neo-Skyline Dusk", "Golden sunset reflections over glass towers & bustling streets", "4K Environment", "Set in a vibrant futuristic Nairobi skyline at golden dusk with warm amber streetlights and atmospheric mist."),
        LibraryAsset("env_2", LibraryCategory.ENVIRONMENTS, "Orbital Command Bridge", "Holographic telemetry, cool cyan rim lighting & starfield", "Sci-Fi Set", "Inside an orbital starship command bridge illuminated by cyan holographic displays and distant starlight."),
        LibraryAsset("env_3", LibraryCategory.ENVIRONMENTS, "Enchanted Lantern Forest", "Fireflies, volumetric fog & painterly watercolor canopy", "Animation Set", "A whimsical glowing forest filled with floating paper lanterns, soft moss, and warm fireflies."),
        LibraryAsset("env_4", LibraryCategory.ENVIRONMENTS, "Minimalist Studio Cyclorama", "Clean softbox key light for product & brand promos", "Commercial Set", "Crisp minimalist architectural studio with soft key lighting and sleek dark slate surfaces."),
        LibraryAsset("mus_1", LibraryCategory.MUSIC_SFX, "Anamorphic Horizon Score", "Warm cello swells + analog synth pulse (92 BPM)", "Orchestral Synth", "Score cue: Warm emotional cello swells layered with subtle analog synth pulse."),
        LibraryAsset("mus_2", LibraryCategory.MUSIC_SFX, "High-Impact Trailer Percussion", "Taiko hits, sub-bass risers & brass stings", "Trailer Audio", "Score cue: Cinematic taiko percussion hits with dramatic sub-bass risers."),
        LibraryAsset("mus_3", LibraryCategory.MUSIC_SFX, "Afrobeat Groove & City Ambience", "Syncopated percussion, marimba & warm street texture", "Upbeat Groove", "Score cue: Energetic Afrobeat marimba groove with soft urban street ambience."),
        LibraryAsset("mus_4", LibraryCategory.MUSIC_SFX, "Documentary Piano & Wind", "Intimate felt piano with delicate nature foley", "Documentary", "Score cue: Intimate felt piano motif with gentle wind and room tone foley."),
        LibraryAsset("tpl_1", LibraryCategory.TEMPLATES, "90-Min Feature 3-Act Blueprint", "Opening hook, midpoint twist, climax & end credits", "Feature Template", "Three-act theatrical feature structure with character arcs, rising tension, and emotional finale.", StudioFormat.FULL_MOVIE),
        LibraryAsset("tpl_2", LibraryCategory.TEMPLATES, "Viral 60s Vertical Hook", "3-second visual hook, kinetic subtitles & CTA", "Shorts Template", "Fast-paced 60-second vertical story opening with an immediate visual hook and punchy narration.", StudioFormat.YOUTUBE_SHORTS),
        LibraryAsset("tpl_3", LibraryCategory.TEMPLATES, "Brand Commercial 30s Spot", "Problem-solution framing with hero product close-ups", "Ad Template", "Crisp 30-second commercial spot highlighting customer transformation and clear brand callout.", StudioFormat.ADVERTISEMENT),
        LibraryAsset("tpl_4", LibraryCategory.TEMPLATES, "Kids Illustrated Bedtime Fable", "Gentle narrator, whimsical creatures & moral closing", "Kids Template", "Heartwarming children's story with colorful friendly characters and gentle rhythmic narration.", StudioFormat.CHILDRENS_STORY),
        LibraryAsset("fx_1", LibraryCategory.EFFECTS, "Anamorphic Amber Lens Flare", "2.39:1 cinematic streak with subtle film grain", "Color & Lens", "Cinematography: Anamorphic 40mm lens with warm amber horizontal flares and 35mm film grain."),
        LibraryAsset("fx_2", LibraryCategory.EFFECTS, "Noir Teal-and-Orange Grade", "Deep obsidian shadows with warm skin highlights", "Color Grade", "Color grading: High-contrast teal shadows paired with warm golden amber highlights."),
        LibraryAsset("fx_3", LibraryCategory.EFFECTS, "Dynamic Whip-Pan Transition", "Kinetic camera motion blur between rapid cuts", "Transition FX", "Transition: Energetic whip-pan camera sweep connecting consecutive action beats."),
    )
}
