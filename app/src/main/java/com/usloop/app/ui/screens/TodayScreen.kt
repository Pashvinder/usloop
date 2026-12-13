package com.usloop.app.ui.screens

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.usloop.app.data.local.ClipEntity
import com.usloop.app.data.local.ClipRepository
import com.usloop.app.data.local.VlogDao
import com.usloop.app.data.local.VlogEntity
import com.usloop.app.data.remote.FriendSummary
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.media.GallerySaver
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.SquiggleUnderline
import com.usloop.app.ui.theme.TinyCameraDoodle
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.workers.BuildVlogWorker
import com.usloop.app.workers.ShareVlogWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(
    clipRepository: ClipRepository,
    vlogDao: VlogDao,
    socialRepository: SocialRepository,
    onGoToCamera: () -> Unit,
    onGoToFriends: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val todayDate = remember { ClipRepository.todayDateString() }

    val clips by clipRepository.observeClipsForDate(todayDate)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val todayVlog by vlogDao.observeVlogForDate(todayDate)
        .collectAsStateWithLifecycle(initialValue = null)

    val workInfos by remember(todayDate) {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(BuildVlogWorker.uniqueWorkName(todayDate))
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val shareWorkInfos by remember(todayDate) {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(ShareVlogWorker.uniqueWorkName(todayDate))
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val activeWork = workInfos.firstOrNull()
    val isBuilding = activeWork?.state == WorkInfo.State.RUNNING ||
        activeWork?.state == WorkInfo.State.ENQUEUED
    val buildProgress = activeWork?.progress?.getInt(BuildVlogWorker.KEY_PROGRESS, 0) ?: 0
    val buildError = if (activeWork?.state == WorkInfo.State.FAILED) {
        activeWork.outputData.getString(BuildVlogWorker.KEY_ERROR) ?: "Could not build vlog."
    } else {
        null
    }

    val activeShareWork = shareWorkInfos.firstOrNull()
    val isSharing = activeShareWork?.state == WorkInfo.State.RUNNING ||
        activeShareWork?.state == WorkInfo.State.ENQUEUED
    val shareProgress = activeShareWork?.progress?.getInt(ShareVlogWorker.KEY_PROGRESS, 0) ?: 0
    val shareError = if (activeShareWork?.state == WorkInfo.State.FAILED) {
        activeShareWork.outputData.getString(ShareVlogWorker.KEY_ERROR) ?: "Could not share vlog."
    } else {
        null
    }

    // Keep screen on while building and visible
    DisposableEffect(isBuilding) {
        if (isBuilding) {
            view.keepScreenOn = true
        }
        onDispose {
            view.keepScreenOn = false
        }
    }

    var playingClip by remember { mutableStateOf<ClipEntity?>(null) }
    var clipToDelete by remember { mutableStateOf<ClipEntity?>(null) }
    var savingGallery by remember { mutableStateOf(false) }

    var showShareConfirm by remember { mutableStateOf(false) }
    var loadingShareFriends by remember { mutableStateOf(false) }
    var shareFriends by remember { mutableStateOf<List<FriendSummary>>(emptyList()) }
    var shareFriendsError by remember { mutableStateOf<String?>(null) }

    val hasNewClipsSinceVlog = todayVlog != null && clips.any { it.startedAt > todayVlog!!.builtAt }

    // If an already-shared vlog was rebuilt by Remake vlog, automatically queue updating the shared copy
    LaunchedEffect(todayVlog?.builtAt, todayVlog?.needsReshare) {
        val v = todayVlog
        if (v != null && v.shared && v.needsReshare && !isSharing) {
            ShareVlogWorker.enqueue(context, v.vlogDate, emptyList())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = "Today", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(2.dp))
        SquiggleUnderline(modifier = Modifier.width(88.dp).height(8.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = formatHeaderDate(todayDate),
            style = MaterialTheme.typography.bodyMedium,
            color = UsloopColors.InkSoft
        )
        Spacer(Modifier.height(14.dp))

        if (clips.isEmpty() && todayVlog == null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                TinyCameraDoodle()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "No clips yet. Tap record.",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(16.dp))
                JournalTextButton(
                    text = "Open camera",
                    onClick = onGoToCamera,
                    containerColor = UsloopColors.Peach
                )
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isBuilding) {
                item {
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Butter.copy(alpha = 0.45f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Making today's vlog... $buildProgress%",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                JournalTextButton(
                                    text = "Cancel",
                                    onClick = { BuildVlogWorker.cancel(context, todayDate) },
                                    containerColor = UsloopColors.Paper
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (buildProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(HandDrawnChipShape),
                                color = UsloopColors.Ink,
                                trackColor = UsloopColors.Paper,
                                strokeCap = StrokeCap.Round
                            )
                            Text(
                                text = "Keep the app open",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UsloopColors.InkSoft
                            )
                        }
                    }
                }
            } else if (buildError != null) {
                item {
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Rose.copy(alpha = 0.35f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Vlog export failed",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = buildError,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            JournalTextButton(
                                text = "Retry",
                                onClick = { BuildVlogWorker.enqueue(context, todayDate) },
                                containerColor = UsloopColors.Peach
                            )
                        }
                    }
                }
            }

            // Vlog player card when made
            val vlog = todayVlog
            if (vlog != null && File(vlog.localPath).exists() && !isBuilding) {
                item {
                    VlogPlayerCard(
                        vlog = vlog,
                        savingGallery = savingGallery,
                        onSaveToGallery = {
                            savingGallery = true
                            scope.launch {
                                val res = GallerySaver.saveVideoToMovies(
                                    context = context,
                                    sourceFile = File(vlog.localPath),
                                    displayName = "USLOOP_${vlog.vlogDate}.mp4"
                                )
                                savingGallery = false
                                val msg = if (res.isSuccess) {
                                    "Saved to Movies/USLOOP"
                                } else {
                                    "Could not save vlog"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShare = {
                            showShareConfirm = true
                            loadingShareFriends = true
                            shareFriendsError = null
                            scope.launch {
                                socialRepository.getAcceptedFriends()
                                    .onSuccess { list ->
                                        shareFriends = list
                                        loadingShareFriends = false
                                    }
                                    .onFailure { err ->
                                        loadingShareFriends = false
                                        shareFriendsError = err.message ?: "Could not load friends."
                                    }
                            }
                        }
                    )
                }
            }

            if (isSharing) {
                item {
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Sky.copy(alpha = 0.45f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Sharing vlog... $shareProgress%",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LinearProgressIndicator(
                                progress = { (shareProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(HandDrawnChipShape),
                                color = UsloopColors.Ink,
                                trackColor = UsloopColors.Paper,
                                strokeCap = StrokeCap.Round
                            )
                            if (activeShareWork.state == WorkInfo.State.ENQUEUED) {
                                Text(
                                    text = "Queued. Will upload as soon as you are online.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = UsloopColors.InkSoft
                                )
                            }
                        }
                    }
                }
            } else if (shareError != null) {
                item {
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Rose.copy(alpha = 0.35f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(text = shareError, style = MaterialTheme.typography.bodyMedium)
                            JournalTextButton(
                                text = "Retry share",
                                onClick = {
                                    ShareVlogWorker.enqueue(
                                        context,
                                        todayDate,
                                        shareFriends.map { it.friendId }
                                    )
                                },
                                containerColor = UsloopColors.Peach
                            )
                        }
                    }
                }
            }

            // Make / Remake vlog button when clips exist
            if (clips.isNotEmpty() && !isBuilding) {
                item {
                    val label = when {
                        vlog == null -> "Make vlog"
                        hasNewClipsSinceVlog || vlog.needsReshare -> "Remake vlog"
                        else -> "Remake vlog"
                    }
                    val color = when {
                        vlog == null -> UsloopColors.Peach
                        hasNewClipsSinceVlog -> UsloopColors.Butter
                        else -> UsloopColors.Paper
                    }
                    JournalTextButton(
                        text = label,
                        onClick = { BuildVlogWorker.enqueue(context, todayDate) },
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = color
                    )
                }
            }

            if (clips.isNotEmpty()) {
                item {
                    Text(
                        text = "Clips (tap to play, hold to delete)",
                        style = MaterialTheme.typography.titleMedium,
                        color = UsloopColors.InkSoft
                    )
                }
            }

            items(clips, key = { it.id }) { clip ->
                ClipRowCard(
                    clip = clip,
                    onClick = { playingClip = clip },
                    onLongPress = { clipToDelete = clip }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    playingClip?.let { clip ->
        VideoDialogPlayer(
            filePath = clip.path,
            title = formatTime(clip.startedAt),
            onDismiss = { playingClip = null }
        )
    }

    clipToDelete?.let { clip ->
        AlertDialog(
            onDismissRequest = { clipToDelete = null },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Delete this clip?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Recorded at ${formatTime(clip.startedAt)}. This removes it from today's clips.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                JournalTextButton(
                    text = "Delete",
                    onClick = {
                        val target = clip
                        clipToDelete = null
                        scope.launch { clipRepository.deleteClip(target.id) }
                    },
                    containerColor = UsloopColors.Rose
                )
            },
            dismissButton = {
                JournalTextButton(
                    text = "Keep",
                    onClick = { clipToDelete = null },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }

    if (showShareConfirm) {
        AlertDialog(
            onDismissRequest = { showShareConfirm = false },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Share with friends", style = MaterialTheme.typography.titleLarge) },
            text = {
                when {
                    loadingShareFriends -> {
                        Text("Loading friends...", style = MaterialTheme.typography.bodyMedium)
                    }
                    shareFriendsError != null -> {
                        Text(
                            text = "${shareFriendsError!!}\nIf offline, you can queue sharing for later.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    shareFriends.isEmpty() -> {
                        Text(
                            text = "You have no accepted friends yet. Add a friend on the Friends tab first.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    else -> {
                        val names = shareFriends.joinToString(", ") { "@${it.username}" }
                        Text(
                            text = "Send today's vlog to: $names",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            },
            confirmButton = {
                if (!loadingShareFriends && (shareFriends.isNotEmpty() || shareFriendsError != null)) {
                    JournalTextButton(
                        text = if (shareFriendsError != null) "Queue share" else "Share",
                        onClick = {
                            showShareConfirm = false
                            ShareVlogWorker.enqueue(
                                context,
                                todayDate,
                                shareFriends.map { it.friendId }
                            )
                        },
                        containerColor = UsloopColors.Peach
                    )
                } else if (!loadingShareFriends && shareFriends.isEmpty()) {
                    JournalTextButton(
                        text = "Go to Friends",
                        onClick = {
                            showShareConfirm = false
                            onGoToFriends()
                        },
                        containerColor = UsloopColors.Peach
                    )
                }
            },
            dismissButton = {
                JournalTextButton(
                    text = "Cancel",
                    onClick = { showShareConfirm = false },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipRowCard(
    clip: ClipEntity,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = clip.path) {
        value = withContext(Dispatchers.IO) {
            extractSmallThumb(clip.path)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HandDrawnCardShape)
            .background(UsloopColors.Paper, HandDrawnCardShape)
            .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            )
            .padding(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 84.dp)
                    .clip(HandDrawnChipShape)
                    .background(UsloopColors.PaperBorderTint, HandDrawnChipShape)
                    .border(2.dp, UsloopColors.Ink, HandDrawnChipShape),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = "Clip thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatTime(clip.startedAt),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatDurationLabel(clip.durationMs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = UsloopColors.InkSoft
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VlogPlayerCard(
    vlog: VlogEntity,
    savingGallery: Boolean,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(vlog.durationMs.coerceAtLeast(1L)) }

    val player = remember(vlog.localPath, vlog.builtAt) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(vlog.localPath))))
            prepare()
            playWhenReady = false
        }
    }

    LaunchedEffect(isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0L) durationMs = d
            delay(200L)
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    JournalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = UsloopColors.Paper
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Today's vlog", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = formatDurationLabel(durationMs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = UsloopColors.InkSoft
                )
            }

            var showTapFeedback by remember { mutableStateOf(false) }
            LaunchedEffect(showTapFeedback) {
                if (showTapFeedback) {
                    delay(550L)
                    showTapFeedback = false
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 14f)
                    .clip(HandDrawnChipShape)
                    .background(Color.Black, HandDrawnChipShape)
                    .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                    .clickable {
                        if (player.isPlaying) player.pause() else player.play()
                        showTapFeedback = true
                    }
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

                if (showTapFeedback || !isPlaying) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                            .background(Color.Black.copy(alpha = 0.45f), HandDrawnChipShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 34.dp)
                        .size(40.dp)
                        .clip(HandDrawnChipShape)
                        .background(UsloopColors.Paper.copy(alpha = 0.85f), HandDrawnChipShape)
                        .border(1.5.dp, UsloopColors.Ink, HandDrawnChipShape)
                        .clickable { isMuted = !isMuted },
                    contentAlignment = Alignment.Center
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
                }
            }

            Slider(
                value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                onValueChange = { fraction ->
                    val target = (fraction * durationMs).toLong()
                    positionMs = target
                    player.seekTo(target)
                },
                colors = SliderDefaults.colors(
                    thumbColor = UsloopColors.Peach,
                    activeTrackColor = UsloopColors.Ink,
                    inactiveTrackColor = UsloopColors.PaperBorderTint
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                JournalButton(
                    onClick = onSaveToGallery,
                    enabled = !savingGallery,
                    modifier = Modifier.weight(1f),
                    containerColor = UsloopColors.Mint
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Save to gallery",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (savingGallery) "Saving" else "Save to gallery",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                JournalButton(
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                    containerColor = UsloopColors.Peach
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share with friends",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (vlog.shared) "Update share" else "Share with friends",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoDialogPlayer(
    filePath: String,
    title: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(filePath))))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Dialog(onDismissRequest = onDismiss) {
        JournalCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = UsloopColors.Paper
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleLarge)
                    JournalButton(
                        onClick = onDismiss,
                        containerColor = UsloopColors.Paper
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = UsloopColors.Ink,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 14f)
                        .clip(HandDrawnChipShape)
                        .background(Color.Black, HandDrawnChipShape)
                        .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

private fun extractSmallThumb(path: String): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val raw = retriever.getFrameAtTime(0L) ?: return null
        val targetW = 160
        val targetH = (raw.height * (targetW.toFloat() / raw.width.coerceAtLeast(1)))
            .toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
        if (scaled != raw) raw.recycle()
        scaled
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun formatTime(epochMs: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))

private fun formatHeaderDate(isoDate: String): String {
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
        if (parsed != null) SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault()).format(parsed)
        else isoDate
    }.getOrDefault(isoDate)
}

private fun formatDurationLabel(ms: Long): String {
    val totalSec = ((ms + 500L) / 1000L).coerceAtLeast(1L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
}
