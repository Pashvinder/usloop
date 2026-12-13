package com.usloop.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.usloop.app.R
import com.usloop.app.data.local.ClipEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class BuiltVlogResult(
    val videoFile: File,
    val thumbFile: File,
    val durationMs: Long
)

@OptIn(UnstableApi::class)
class VlogBuilder(private val context: Context) {

    private class HandwrittenLabelSpan(
        private val customTypeface: Typeface?,
        private val shadowColor: Int
    ) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) {
            if (customTypeface != null) tp.typeface = customTypeface
            tp.setShadowLayer(6f, 0f, 1.5f, shadowColor)
        }

        override fun updateMeasureState(textPaint: TextPaint) {
            if (customTypeface != null) textPaint.typeface = customTypeface
        }
    }

    suspend fun buildLocalVlog(
        vlogDate: String,
        clips: List<ClipEntity>,
        outputDir: File,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean
    ): BuiltVlogResult {
        val sorted = clips.sortedBy { it.startedAt }.filter { File(it.path).exists() }
        require(sorted.isNotEmpty()) { "No clips to build vlog." }

        outputDir.mkdirs()
        val tempFile = File(outputDir, "${vlogDate}.tmp.mp4")
        val finalFile = File(outputDir, "${vlogDate}.mp4")
        val thumbFile = File(outputDir, "thumb_${vlogDate}.jpg")
        if (tempFile.exists()) tempFile.delete()

        val composition = buildAnnotatedComposition(sorted)

        try {
            runTransformerOnMain(
                composition = composition,
                outputFile = tempFile,
                videoBitrate = null,
                audioBitrate = null,
                onProgress = onProgress,
                isCancelled = isCancelled
            )

            val verifiedDuration = verifyPlayableAndGetDuration(tempFile, sorted)
            createThumbnailJpeg(tempFile, thumbFile, targetWidthPx = 320)

            withContext(Dispatchers.IO) {
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
            }
            return BuiltVlogResult(
                videoFile = finalFile,
                thumbFile = thumbFile,
                durationMs = verifiedDuration
            )
        } catch (t: Throwable) {
            tempFile.delete()
            logError("Local vlog build failed for $vlogDate", t)
            throw t
        }
    }

    suspend fun exportShareParts(
        clips: List<ClipEntity>,
        workDir: File,
        maxPartDurationMs: Long = 150_000L,
        maxPartBytes: Long = 45L * 1024L * 1024L,
        onProgress: (Int) -> Unit = {}
    ): List<File> {
        val sorted = clips.sortedBy { it.startedAt }.filter { File(it.path).exists() }
        require(sorted.isNotEmpty()) { "No clips to export." }
        workDir.mkdirs()

        val groups = groupClipsIntoParts(sorted, maxPartDurationMs)
        val outputs = mutableListOf<File>()
        val bitrates = listOf(2_000_000, 1_200_000, 750_000)

        groups.forEachIndexed { index, group ->
            val partFile = File(workDir, "part${index + 1}.mp4")
            var succeeded = false
            var lastError: Throwable? = null

            for (bitrate in bitrates) {
                if (partFile.exists()) partFile.delete()
                val composition = buildAnnotatedComposition(group)
                try {
                    runTransformerOnMain(
                        composition = composition,
                        outputFile = partFile,
                        videoBitrate = bitrate,
                        audioBitrate = 96_000,
                        onProgress = { pct ->
                            val overall = ((index * 100 + pct) / groups.size).coerceIn(0, 100)
                            onProgress(overall)
                        },
                        isCancelled = { false }
                    )
                    if (partFile.exists() && partFile.length() in 1L..maxPartBytes) {
                        succeeded = true
                        break
                    }
                } catch (t: Throwable) {
                    lastError = t
                }
            }

            if (!succeeded) {
                outputs.forEach { it.delete() }
                partFile.delete()
                val err = lastError ?: IllegalStateException("Part ${index + 1} exceeded 45 MB limit.")
                logError("Share export failed at part ${index + 1}", err)
                throw err
            }
            outputs.add(partFile)
        }
        return outputs
    }

    suspend fun joinPartFilesToMp4(
        partFiles: List<File>,
        outputFile: File,
        onProgress: (Int) -> Unit = {}
    ): File {
        val existing = partFiles.filter { it.exists() && it.length() > 0L }
        require(existing.isNotEmpty()) { "No downloaded parts to join." }
        if (outputFile.exists()) outputFile.delete()

        val items = existing.map { file ->
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(file))).build()
        }
        val sequence = EditedMediaItemSequence.Builder(items).build()
        val composition = Composition.Builder(sequence)
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()

        runTransformerOnMain(
            composition = composition,
            outputFile = outputFile,
            videoBitrate = null,
            audioBitrate = null,
            onProgress = onProgress,
            isCancelled = { false }
        )
        return outputFile
    }

    private fun buildAnnotatedComposition(clips: List<ClipEntity>): Composition {
        val typeface = runCatching {
            ResourcesCompat.getFont(context, R.font.patrick_hand)
        }.getOrNull()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

        val editedItems = clips.map { clip ->
            val date = Date(clip.startedAt)
            val timeText = timeFmt.format(date)
            val dateText = dateFmt.format(date)

            val timeOverlay = TextOverlay.createStaticTextOverlay(
                styledLabel(timeText, typeface),
                StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(-0.92f, -0.92f)
                    .setOverlayFrameAnchor(-1f, -1f)
                    .build()
            )
            val dateOverlay = TextOverlay.createStaticTextOverlay(
                styledLabel(dateText, typeface),
                StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(0.92f, -0.92f)
                    .setOverlayFrameAnchor(1f, -1f)
                    .build()
            )

            val presentation = Presentation.createForWidthAndHeight(
                720,
                1280,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
            val fpsEffect = FrameDropEffect.createDefaultFrameDropEffect(30f)
            val overlayEffect = OverlayEffect(listOf(timeOverlay, dateOverlay))

            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(clip.path))))
                .setEffects(Effects(emptyList(), listOf(presentation, fpsEffect, overlayEffect)))
                .build()
        }

        val sequence = EditedMediaItemSequence.Builder(editedItems).build()
        return Composition.Builder(sequence)
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
    }

    private fun styledLabel(text: String, typeface: Typeface?): SpannableString {
        return SpannableString(text).apply {
            setSpan(ForegroundColorSpan(Color.WHITE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(AbsoluteSizeSpan(20, true), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(
                HandwrittenLabelSpan(typeface, Color.argb(235, 20, 18, 16)),
                0,
                length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private suspend fun runTransformerOnMain(
        composition: Composition,
        outputFile: File,
        videoBitrate: Int?,
        audioBitrate: Int?,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean
    ) = withContext(Dispatchers.Main.immediate) {
        val builder = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)

        if (videoBitrate != null || audioBitrate != null) {
            val encoderFactoryBuilder = DefaultEncoderFactory.Builder(context)
            if (videoBitrate != null) {
                encoderFactoryBuilder.setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(videoBitrate).build()
                )
            }
            if (audioBitrate != null) {
                encoderFactoryBuilder.setRequestedAudioEncoderSettings(
                    AudioEncoderSettings.Builder().setBitrate(audioBitrate).build()
                )
            }
            builder.setEncoderFactory(encoderFactoryBuilder.build())
        }

        var transformer: Transformer? = null
        try {
            suspendCancellableCoroutine<Unit> { cont ->
                val t = builder
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(
                            composition: Composition,
                            exportResult: ExportResult
                        ) {
                            onProgress(100)
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()
                transformer = t

                cont.invokeOnCancellation {
                    runCatching { t.cancel() }
                }

                t.start(composition, outputFile.absolutePath)

                // Poll progress on Main looper until completion or cancellation
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                val holder = ProgressHolder()
                val poll = object : Runnable {
                    override fun run() {
                        if (!cont.isActive) return
                        if (isCancelled()) {
                            runCatching { t.cancel() }
                            if (cont.isActive) {
                                cont.resumeWithException(IllegalStateException("Cancelled"))
                            }
                            return
                        }
                        val state = t.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(holder.progress.coerceIn(0, 99))
                        }
                        handler.postDelayed(this, 250L)
                    }
                }
                handler.postDelayed(poll, 250L)
            }
        } finally {
            delay(10L)
        }
    }

    private suspend fun verifyPlayableAndGetDuration(
        videoFile: File,
        sourceClips: List<ClipEntity>
    ): Long = withContext(Dispatchers.IO) {
        require(videoFile.exists() && videoFile.length() > 0L) {
            "Exported vlog file is empty."
        }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            require(frame != null) { "Exported vlog has no decodable video frame." }
            frame.recycle()

            val expectedMs = sourceClips.sumOf { it.durationMs.coerceAtLeast(500L) }
            val minAcceptable = (expectedMs * 0.65).toLong().coerceAtLeast(400L)
            require(durationMs >= minAcceptable) {
                "Exported vlog duration (${durationMs}ms) is shorter than expected (${expectedMs}ms)."
            }
            durationMs
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun createThumbnailJpeg(
        videoFile: File,
        thumbFile: File,
        targetWidthPx: Int
    ) = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val raw = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
                ?: error("Could not extract thumbnail frame.")
            val ratio = targetWidthPx.toFloat() / raw.width.coerceAtLeast(1)
            val targetH = (raw.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(raw, targetWidthPx, targetH, true)
            if (scaled != raw) raw.recycle()
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            scaled.recycle()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun logError(message: String, t: Throwable) {
        runCatching {
            val logDir = File(context.filesDir, "logs").apply { mkdirs() }
            val logFile = File(logDir, "vlog_errors.log")
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            logFile.appendText("[$stamp] $message: ${t.stackTraceToString()}\n")
        }
    }

    companion object {
        fun groupClipsIntoParts(
            clips: List<ClipEntity>,
            maxPartDurationMs: Long = 150_000L
        ): List<List<ClipEntity>> {
            val parts = mutableListOf<MutableList<ClipEntity>>()
            var current = mutableListOf<ClipEntity>()
            var currentDuration = 0L
            for (clip in clips) {
                val clipDur = clip.durationMs.coerceAtLeast(1000L)
                if (current.isNotEmpty() && currentDuration + clipDur > maxPartDurationMs) {
                    parts.add(current)
                    current = mutableListOf()
                    currentDuration = 0L
                }
                current.add(clip)
                currentDuration += clipDur
            }
            if (current.isNotEmpty()) parts.add(current)
            return parts
        }

        fun isFilePlayable(file: File): Boolean {
            if (!file.exists() || file.length() <= 0L) return false
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(file.absolutePath)
                val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val frame = retriever.getFrameAtTime(0L)
                val ok = dur > 0L && frame != null
                frame?.recycle()
                ok
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
