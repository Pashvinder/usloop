package com.usloop.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object BoomerangProcessor {
    private const val WIDTH = 720
    private const val HEIGHT = 1280
    private const val FPS = 20
    private const val FRAME_US = 1_000_000L / FPS

    suspend fun createBoomerangInPlace(sourceFile: File): Long = withContext(Dispatchers.IO) {
        val frames = extractFrames(sourceFile)
        if (frames.size < 2) {
            frames.forEach { it.recycle() }
            return@withContext 1800L
        }

        val forwardPlusReverse = frames + frames.asReversed().drop(1).dropLast(1)
        val sequence = buildList {
            repeat(3) { addAll(forwardPlusReverse) }
        }

        val tempOut = File(sourceFile.parentFile, "${sourceFile.nameWithoutExtension}_boom.mp4")
        if (tempOut.exists()) tempOut.delete()

        try {
            encodeFramesToMp4(sequence, tempOut)
            if (tempOut.exists() && tempOut.length() > 0L) {
                sourceFile.delete()
                if (!tempOut.renameTo(sourceFile)) {
                    tempOut.copyTo(sourceFile, overwrite = true)
                    tempOut.delete()
                }
            }
            (sequence.size * 1000L) / FPS
        } finally {
            frames.forEach { it.recycle() }
            if (tempOut.exists()) tempOut.delete()
        }
    }

    private fun extractFrames(file: File): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val list = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 1800L
            val maxMs = durationMs.coerceIn(500L, 2000L)
            val stepUs = 1_000_000L / FPS
            var tUs = 0L
            while (tUs <= maxMs * 1000L && list.size < 40) {
                val bmp = retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (bmp != null) list.add(bmp)
                tUs += stepUs
            }
        } finally {
            runCatching { retriever.release() }
        }
        return list
    }

    private fun encodeFramesToMp4(frames: List<Bitmap>, outFile: File) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()

        fun drain(endOfStream: Boolean) {
            if (endOfStream) encoder.signalEndOfInputStream()
            while (true) {
                val status = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    status >= 0 -> {
                        val encoded = encoder.getOutputBuffer(status)
                        if (encoded != null && bufferInfo.size > 0 && muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(status, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            frames.forEachIndexed { idx, bmp ->
                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)
                    val scale = minOf(WIDTH.toFloat() / bmp.width, HEIGHT.toFloat() / bmp.height)
                    val dw = bmp.width * scale
                    val dh = bmp.height * scale
                    val left = (WIDTH - dw) / 2f
                    val top = (HEIGHT - dh) / 2f
                    canvas.drawBitmap(bmp, null, RectF(left, top, left + dw, top + dh), null)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drain(false)
            }
            drain(true)
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }
}
