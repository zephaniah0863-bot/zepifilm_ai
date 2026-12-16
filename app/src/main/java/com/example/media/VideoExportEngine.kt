package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.data.model.AspectRatioOption
import com.example.data.model.MovieProject
import com.example.data.model.MovieScene
import com.example.data.model.ResolutionOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class ExportResult(
    val mp4File: File,
    val srtFile: File,
    val projectJsonFile: File,
    val width: Int,
    val height: Int,
    val durationSeconds: Int,
)

object VideoExportEngine {

    fun computeDimensions(
        aspectRatio: AspectRatioOption,
        resolution: ResolutionOption,
    ): Pair<Int, Int> {
        val raw = when (aspectRatio) {
            AspectRatioOption.LANDSCAPE_16_9 -> {
                val h = resolution.baseShortSide
                val w = (h * 16) / 9
                w to h
            }
            AspectRatioOption.VERTICAL_9_16 -> {
                val w = resolution.baseShortSide
                val h = (w * 16) / 9
                w to h
            }
            AspectRatioOption.SQUARE_1_1 -> {
                val s = resolution.baseShortSide
                s to s
            }
        }
        // H.264 requires dimensions divisible by 16 for broad device MediaCodec compatibility
        val evenW = (raw.first / 16) * 16
        val evenH = (raw.second / 16) * 16
        return evenW.coerceAtLeast(256) to evenH.coerceAtLeast(256)
    }

    fun buildSrtContent(project: MovieProject): String {
        val sb = StringBuilder()
        var currentSec = 0L
        project.scenes.forEachIndexed { index, scene ->
            val dur = scene.durationSeconds.coerceIn(2L, 60L)
            val line = scene.subtitleText.ifBlank { scene.dialogue }.ifBlank { scene.voiceover }
            if (line.isNotBlank()) {
                sb.appendLine(index + 1)
                sb.appendLine("${formatSrtTime(currentSec)} --> ${formatSrtTime(currentSec + dur)}")
                sb.appendLine(line)
                sb.appendLine()
            }
            currentSec += dur
        }
        return sb.toString()
    }

    private fun formatSrtTime(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d,000", h, m, s)
    }

    private fun jsonQuote(value: String): String {
        val escaped = buildString(value.length + 8) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
        return "\"$escaped\""
    }

    fun buildProjectBundleJson(project: MovieProject): String = buildString {
        appendLine("{")
        appendLine("  \"app\": \"ZepiFilm AI\",")
        appendLine("  \"title\": ${jsonQuote(project.title)},")
        appendLine("  \"format\": ${jsonQuote(project.format)},")
        appendLine("  \"genre\": ${jsonQuote(project.genre)},")
        appendLine("  \"language\": ${jsonQuote(project.language)},")
        appendLine("  \"aspectRatio\": ${jsonQuote(project.aspectRatio)},")
        appendLine("  \"resolution\": ${jsonQuote(project.resolution)},")
        appendLine("  \"directorNotes\": ${jsonQuote(project.directorNotes)},")
        appendLine("  \"screenplaySummary\": ${jsonQuote(project.screenplaySummary)},")
        appendLine("  \"creditsText\": ${jsonQuote(project.creditsText)},")
        appendLine("  \"licenseType\": ${jsonQuote(project.licenseType)},")
        appendLine("  \"scenes\": [")
        project.scenes.forEachIndexed { idx, scene ->
            appendLine("    {")
            appendLine("      \"sceneId\": ${jsonQuote(scene.sceneId)},")
            appendLine("      \"orderIndex\": ${scene.orderIndex},")
            appendLine("      \"title\": ${jsonQuote(scene.title)},")
            appendLine("      \"visualPrompt\": ${jsonQuote(scene.visualPrompt)},")
            appendLine("      \"cameraFraming\": ${jsonQuote(scene.cameraFraming)},")
            appendLine("      \"lightingStyle\": ${jsonQuote(scene.lightingStyle)},")
            appendLine("      \"speakerName\": ${jsonQuote(scene.speakerName)},")
            appendLine("      \"dialogue\": ${jsonQuote(scene.dialogue)},")
            appendLine("      \"voiceover\": ${jsonQuote(scene.voiceover)},")
            appendLine("      \"musicCue\": ${jsonQuote(scene.musicCue)},")
            appendLine("      \"sfxCue\": ${jsonQuote(scene.sfxCue)},")
            appendLine("      \"subtitleText\": ${jsonQuote(scene.subtitleText)},")
            appendLine("      \"overlayText\": ${jsonQuote(scene.overlayText)},")
            appendLine("      \"transition\": ${jsonQuote(scene.transition)},")
            appendLine("      \"durationSeconds\": ${scene.durationSeconds}")
            append("    }")
            if (idx < project.scenes.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ]")
        append("}")
    }

    suspend fun exportProjectPackage(
        context: Context,
        project: MovieProject,
        onProgress: (Float) -> Unit = {},
    ): ExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeSlug = project.title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "zepifilm_movie" }
            .take(36)
        val stamp = System.currentTimeMillis()

        val srtFile = File(exportDir, "${safeSlug}_$stamp.srt")
        srtFile.writeText(buildSrtContent(project))

        val jsonFile = File(exportDir, "${safeSlug}_$stamp.zepifilm.json")
        jsonFile.writeText(buildProjectBundleJson(project))

        val aspect = AspectRatioOption.fromId(project.aspectRatio)
        val res = ResolutionOption.fromId(project.resolution)
        val (width, height) = computeDimensions(aspect, res)

        val mp4File = File(exportDir, "${safeSlug}_${res.id}_$stamp.mp4")
        val totalSeconds = renderAnimaticMp4(
            project = project,
            outputFile = mp4File,
            width = width,
            height = height,
            onProgress = onProgress,
        )

        ExportResult(
            mp4File = mp4File,
            srtFile = srtFile,
            projectJsonFile = jsonFile,
            width = width,
            height = height,
            durationSeconds = totalSeconds,
        )
    }

    private fun renderAnimaticMp4(
        project: MovieProject,
        outputFile: File,
        width: Int,
        height: Int,
        onProgress: (Float) -> Unit,
    ): Int {
        val fps = 10
        val scenes = project.scenes.ifEmpty {
            listOf(
                MovieScene(
                    sceneId = "title_card",
                    title = project.title,
                    subtitleText = project.screenplaySummary.take(140),
                    durationSeconds = 4L,
                )
            )
        }
        // Cap per-scene animatic preview duration at 4s during mobile H.264 encode so exports finish briskly
        val sceneFramesList = scenes.map { scene ->
            val sec = scene.durationSeconds.coerceIn(2L, 5L).toInt()
            scene to (sec * fps)
        }
        val creditsFrames = 2 * fps
        val totalFrames = sceneFramesList.sumOf { it.second } + creditsFrames

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, width * height * 4)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()

            val loadedBitmaps = scenes.associate { sc ->
                sc.sceneId to sc.localImagePath.takeIf { it.isNotBlank() && File(it).exists() }?.let {
                    BitmapFactory.decodeFile(it)
                }
            }

            var frameIndex = 0
            val frameDurationUs = 1_000_000L / fps

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    codec.signalEndOfInputStream()
                }
                while (true) {
                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        check(!muxerStarted) { "Format changed twice" }
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outputIndex >= 0) {
                        val encodedData = codec.getOutputBuffer(outputIndex)
                            ?: error("Encoder output buffer was null")
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size != 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            sceneFramesList.forEach { (scene, frameCount) ->
                val sceneBitmap = loadedBitmaps[scene.sceneId]
                for (localF in 0 until frameCount) {
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawSceneFrame(
                            canvas = canvas,
                            width = width,
                            height = height,
                            project = project,
                            scene = scene,
                            bitmap = sceneBitmap,
                            alphaFade = if (localF < 4) localF / 4f else 1f,
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(false)
                    frameIndex++
                    onProgress((frameIndex.toFloat() / totalFrames).coerceIn(0f, 1f))
                }
            }

            for (c in 0 until creditsFrames) {
                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawCreditsFrame(canvas, width, height, project)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(false)
                frameIndex++
                onProgress((frameIndex.toFloat() / totalFrames).coerceIn(0f, 1f))
            }

            drainEncoder(true)
            loadedBitmaps.values.forEach { it?.recycle() }
            return (totalFrames / fps).coerceAtLeast(1)
        } finally {
            try {
                codec.stop()
            } catch (_: Exception) {}
            try {
                codec.release()
            } catch (_: Exception) {}
            try {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {}
        }
    }

    private fun drawSceneFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: MovieProject,
        scene: MovieScene,
        bitmap: Bitmap?,
        alphaFade: Float,
    ) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#0A0D14"), Color.parseColor("#182133")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        if (bitmap != null) {
            val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val src = Rect(0, 0, bitmap.width, bitmap.height)
            val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (alphaFade * 255).toInt().coerceIn(40, 255)
            }
            canvas.drawBitmap(bitmap, src, dst, bmpPaint)
        }

        // Bottom cinema letterbox scrim for subtitles
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, height * 0.55f, 0f, height.toFloat(),
                Color.TRANSPARENT,
                Color.argb(225, 8, 11, 18),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, height * 0.55f, width.toFloat(), height.toFloat(), scrimPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = height * 0.032f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "${project.title.uppercase(Locale.US)}  •  ${scene.title}",
            width * 0.05f,
            height * 0.08f,
            badgePaint,
        )

        if (scene.overlayText.isNotBlank()) {
            val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22D3EE")
                textSize = height * 0.042f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(scene.overlayText, width * 0.05f, height * 0.14f, overlayPaint)
        }

        val subtitle = scene.subtitleText.ifBlank { scene.dialogue }.ifBlank { scene.visualPrompt }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = height * 0.040f
            textAlign = Paint.Align.CENTER
        }
        val wrapped = wrapLine(subtitle, 46)
        wrapped.take(2).forEachIndexed { idx, line ->
            val y = height * 0.84f + idx * (height * 0.055f)
            canvas.drawText(line, width / 2f, y, subPaint)
        }
    }

    private fun drawCreditsFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: MovieProject,
    ) {
        canvas.drawColor(Color.parseColor("#0A0D14"))
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = height * 0.055f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = height * 0.036f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(project.title, width / 2f, height * 0.34f, titlePaint)
        val credits = project.creditsText.ifBlank { "Created with ZepiFilm AI Studio" }
        wrapLine(credits, 44).take(4).forEachIndexed { idx, line ->
            canvas.drawText(line, width / 2f, height * 0.46f + idx * (height * 0.06f), bodyPaint)
        }
    }

    private fun wrapLine(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.length + w.length + 1 > maxChars && current.isNotEmpty()) {
                lines.add(current.toString())
                current = StringBuilder(w)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(w)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}
