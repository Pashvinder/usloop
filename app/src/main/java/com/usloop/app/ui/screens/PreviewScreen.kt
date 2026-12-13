package com.usloop.app.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.usloop.app.data.local.ClipEntity
import com.usloop.app.data.local.ClipRepository
import com.usloop.app.media.GallerySaver
import com.usloop.app.notifications.ReminderScheduler
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.UsloopColors
import kotlinx.coroutines.launch
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun PreviewScreen(
    clipId: String,
    clipRepository: ClipRepository,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var clip by remember { mutableStateOf<ClipEntity?>(null) }
    var isMuted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isSavingGallery by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    LaunchedEffect(clipId) {
        clip = clipRepository.getClip(clipId)
    }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    LaunchedEffect(clip?.path) {
        val path = clip?.path ?: return@LaunchedEffect
        val file = File(path)
        if (file.exists()) {
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            player.prepare()
            player.playWhenReady = true
            isPlaying = true
        }
    }

    LaunchedEffect(isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }

    fun discardAndExit() {
        scope.launch {
            clipRepository.deleteClip(clipId)
            onDone()
        }
    }

    fun keepAndExit() {
        scope.launch {
            val measuredDuration = (clip?.durationMs ?: 0L).takeIf { it > 0L }
                ?: player.duration.takeIf { it > 0L }
                ?: 1000L
            clipRepository.confirmClipSaved(clipId, measuredDuration)
            ReminderScheduler.onClipSaved(context, System.currentTimeMillis())
            onDone()
        }
    }

    BackHandler {
        showDiscardDialog = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Controls row: mute/unmute, pause/play, save to gallery
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JournalButton(
                    onClick = { isMuted = !isMuted },
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isMuted) "Muted" else "Sound",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                JournalButton(
                    onClick = {
                        if (isPlaying) {
                            player.pause()
                            isPlaying = false
                        } else {
                            player.play()
                            isPlaying = true
                        }
                    },
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isPlaying) "Pause" else "Play",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                JournalButton(
                    onClick = {
                        val file = clip?.path?.let { File(it) } ?: return@JournalButton
                        isSavingGallery = true
                        scope.launch {
                            val res = GallerySaver.saveVideoToMovies(
                                context = context,
                                sourceFile = file,
                                displayName = "USLOOP_clip_${System.currentTimeMillis()}.mp4"
                            )
                            isSavingGallery = false
                            val msg = if (res.isSuccess) {
                                "Saved to Movies/USLOOP"
                            } else {
                                "Could not save clip"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !isSavingGallery && clip != null,
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Save to gallery",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isSavingGallery) "Saving" else "Save",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // X (Discard) on the left, Mint Tick (Keep) at shutter position
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                JournalButton(
                    onClick = { showDiscardDialog = true },
                    containerColor = UsloopColors.Rose
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Discard clip",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = "Discard", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.width(24.dp))

                JournalButton(
                    onClick = { keepAndExit() },
                    containerColor = UsloopColors.Mint
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Keep clip",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = "Keep", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = {
                Text(
                    text = "Discard this clip?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This clip will be deleted and cannot be recovered.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                JournalTextButton(
                    text = "Discard",
                    onClick = {
                        showDiscardDialog = false
                        discardAndExit()
                    },
                    containerColor = UsloopColors.Rose
                )
            },
            dismissButton = {
                JournalTextButton(
                    text = "Keep",
                    onClick = { showDiscardDialog = false },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }
}
