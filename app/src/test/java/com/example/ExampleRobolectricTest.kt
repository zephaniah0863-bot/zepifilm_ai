package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AiCharacter
import com.example.data.model.AspectRatioOption
import com.example.data.model.MovieProject
import com.example.data.model.MovieScene
import com.example.data.model.ResolutionOption
import com.example.data.model.StudioFormat
import com.example.data.model.StudioLibraryCatalog
import com.example.data.model.SupportedLanguages
import com.example.media.VideoExportEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app metadata and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ZepiFilm AI", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("Expected non-blank firestore_database_id", dbId.isNotBlank())
    }

    @Test
    fun `video export dimensions align to 16px macroblocks for all aspect ratios and resolutions`() {
        val (w16x9, h16x9) = VideoExportEngine.computeDimensions(
            AspectRatioOption.LANDSCAPE_16_9,
            ResolutionOption.P1080,
        )
        assertEquals(0, w16x9 % 16)
        assertEquals(0, h16x9 % 16)
        assertTrue(w16x9 > h16x9)

        val (w9x16, h9x16) = VideoExportEngine.computeDimensions(
            AspectRatioOption.VERTICAL_9_16,
            ResolutionOption.P720,
        )
        assertEquals(0, w9x16 % 16)
        assertEquals(0, h9x16 % 16)
        assertTrue(h9x16 > w9x16)

        val (w1x1, h1x1) = VideoExportEngine.computeDimensions(
            AspectRatioOption.SQUARE_1_1,
            ResolutionOption.P480,
        )
        assertEquals(w1x1, h1x1)
        assertEquals(0, w1x1 % 16)
    }

    @Test
    fun `srt and project bundle exports include sequential timestamps and scenes`() {
        val project = MovieProject(
            id = "proj_1",
            userId = "uid_1",
            title = "Kilimanjaro Dawn",
            format = StudioFormat.SHORT_FILM.id,
            language = "Kiswahili",
            aspectRatio = AspectRatioOption.LANDSCAPE_16_9.id,
            resolution = ResolutionOption.P720.id,
            scenes = listOf(
                MovieScene(
                    sceneId = "s1",
                    orderIndex = 0,
                    title = "EXT. ARUSHA - DAWN",
                    subtitleText = "Asubuhi njema imeanza.",
                    durationSeconds = 5,
                ),
                MovieScene(
                    sceneId = "s2",
                    orderIndex = 1,
                    title = "EXT. TRAIL - MORNING",
                    subtitleText = "Safari inaendelea.",
                    durationSeconds = 7,
                ),
            ),
        )

        val srt = VideoExportEngine.buildSrtContent(project)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:05,000"))
        assertTrue(srt.contains("00:00:05,000 --> 00:00:12,000"))
        assertTrue(srt.contains("Asubuhi njema imeanza."))

        val json = VideoExportEngine.buildProjectBundleJson(project)
        assertTrue(json.contains("Kilimanjaro Dawn"))
        assertTrue(json.contains("EXT. TRAIL - MORNING"))
    }

    @Test
    fun `firestore map serialization omits DocumentId id key and preserves required bounds`() {
        val project = MovieProject(
            id = "doc_123",
            userId = "user_abc",
            title = "Test Production",
            scenes = listOf(MovieScene(sceneId = "s1", title = "Opening")),
        )
        val map = project.toCreateMap("user_abc")
        assertFalse("toCreateMap must not write @DocumentId 'id' field", map.containsKey("id"))
        assertEquals("user_abc", map["userId"])

        val character = AiCharacter(
            id = "char_1",
            userId = "user_abc",
            name = "Amani",
            originalLikenessConfirmed = true,
        )
        val charMap = character.toCreateMap("user_abc")
        assertFalse("character map must not write 'id' field", charMap.containsKey("id"))
        assertEquals(true, charMap["originalLikenessConfirmed"])
    }

    @Test
    fun `studio covers all 13 creation formats, 6 durations, 8+ languages, and searchable library`() {
        assertEquals(13, StudioFormat.entries.size)
        assertEquals(listOf(1L, 5L, 10L, 30L, 60L, 90L), SupportedLanguages.durationsMinutes)
        assertTrue(SupportedLanguages.all.size >= 8)
        assertTrue(StudioLibraryCatalog.assets.isNotEmpty())
    }
}
