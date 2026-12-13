package com.usloop.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.ui.theme.UsloopColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

enum class AvatarDecor(val id: String, val label: String) {
    NONE("none", "None"),
    FLOWER_CROWN("flower_crown", "Flower crown"),
    CAT_EARS("cat_ears", "Cat ears"),
    STARS("stars", "Stars"),
    HEARTS("hearts", "Hearts"),
    LEAVES("leaves", "Leaves");

    companion object {
        fun fromId(id: String?): AvatarDecor = entries.firstOrNull { it.id == id } ?: NONE
    }
}

@Composable
fun AvatarView(
    userId: String,
    username: String,
    avatarPath: String?,
    decorId: String?,
    socialRepository: SocialRepository,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val avatarBmp by produceState<Bitmap?>(initialValue = null, key1 = userId, key2 = avatarPath) {
        val file: File? = socialRepository.getOrDownloadAvatar(userId, avatarPath)
        value = file?.let {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull()
            }
        }
    }

    val pastelBg = when ((username.firstOrNull()?.code ?: 0) % 4) {
        0 -> UsloopColors.Peach
        1 -> UsloopColors.Mint
        2 -> UsloopColors.Sky
        else -> UsloopColors.Butter
    }

    val inkColor = UsloopColors.Ink
    val decor = AvatarDecor.fromId(decorId)

    Box(
        modifier = modifier.size(size + 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(pastelBg, CircleShape)
                .border(2.dp, inkColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (avatarBmp != null) {
                Image(
                    bitmap = avatarBmp!!.asImageBitmap(),
                    contentDescription = "$username avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = UsloopColors.OnPastel
                )
            }
        }

        if (decor != AvatarDecor.NONE) {
            Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                val w = this.size.width
                val h = this.size.height
                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (decor) {
                    AvatarDecor.CAT_EARS -> {
                        val leftEar = Path().apply {
                            moveTo(w * 0.20f, h * 0.28f)
                            lineTo(w * 0.25f, h * 0.05f)
                            lineTo(w * 0.40f, h * 0.18f)
                        }
                        val rightEar = Path().apply {
                            moveTo(w * 0.80f, h * 0.28f)
                            lineTo(w * 0.75f, h * 0.05f)
                            lineTo(w * 0.60f, h * 0.18f)
                        }
                        drawPath(leftEar, color = UsloopColors.Peach)
                        drawPath(leftEar, color = inkColor, style = stroke)
                        drawPath(rightEar, color = UsloopColors.Peach)
                        drawPath(rightEar, color = inkColor, style = stroke)
                    }
                    AvatarDecor.FLOWER_CROWN -> {
                        val centers = listOf(
                            Offset(w * 0.28f, h * 0.16f) to UsloopColors.Peach,
                            Offset(w * 0.50f, h * 0.10f) to UsloopColors.Butter,
                            Offset(w * 0.72f, h * 0.16f) to UsloopColors.Rose
                        )
                        centers.forEach { (c, col) ->
                            drawCircle(color = col, radius = w * 0.065f, center = c)
                            drawCircle(color = inkColor, radius = w * 0.065f, center = c, style = stroke)
                        }
                    }
                    AvatarDecor.STARS -> {
                        val pts = listOf(Offset(w * 0.15f, h * 0.20f), Offset(w * 0.85f, h * 0.22f), Offset(w * 0.50f, h * 0.07f))
                        pts.forEach { c ->
                            val r = w * 0.06f
                            drawLine(inkColor, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(inkColor, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                    AvatarDecor.HEARTS -> {
                        val pts = listOf(Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.18f))
                        pts.forEach { c ->
                            val r = w * 0.055f
                            val p = Path().apply {
                                moveTo(c.x, c.y + r)
                                cubicTo(c.x - r * 1.5f, c.y - r * 0.2f, c.x - r * 0.5f, c.y - r * 1.2f, c.x, c.y - r * 0.3f)
                                cubicTo(c.x + r * 0.5f, c.y - r * 1.2f, c.x + r * 1.5f, c.y - r * 0.2f, c.x, c.y + r)
                            }
                            drawPath(p, color = UsloopColors.Rose)
                            drawPath(p, color = inkColor, style = stroke)
                        }
                    }
                    AvatarDecor.LEAVES -> {
                        val leftLeaf = Path().apply {
                            moveTo(w * 0.14f, h * 0.24f)
                            quadraticTo(w * 0.22f, h * 0.06f, w * 0.36f, h * 0.16f)
                            quadraticTo(w * 0.24f, h * 0.26f, w * 0.14f, h * 0.24f)
                        }
                        val rightLeaf = Path().apply {
                            moveTo(w * 0.86f, h * 0.24f)
                            quadraticTo(w * 0.78f, h * 0.06f, w * 0.64f, h * 0.16f)
                            quadraticTo(w * 0.76f, h * 0.26f, w * 0.86f, h * 0.24f)
                        }
                        drawPath(leftLeaf, color = UsloopColors.Mint)
                        drawPath(leftLeaf, color = inkColor, style = stroke)
                        drawPath(rightLeaf, color = UsloopColors.Mint)
                        drawPath(rightLeaf, color = inkColor, style = stroke)
                    }
                    AvatarDecor.NONE -> Unit
                }
            }
        }
    }
}

suspend fun compressAvatarToJpeg(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return@withContext null

        val side = min(raw.width, raw.height)
        val x = (raw.width - side) / 2
        val y = (raw.height - side) / 2
        val squared = Bitmap.createBitmap(raw, x, y, side, side)
        if (squared != raw) raw.recycle()

        val targetSize = min(side, 512)
        val scaled = if (side > 512) {
            Bitmap.createScaledBitmap(squared, targetSize, targetSize, true).also {
                if (it != squared) squared.recycle()
            }
        } else {
            squared
        }

        var quality = 90
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 300_000 && quality >= 30)

        scaled.recycle()
        bytes
    }.getOrNull()
}
