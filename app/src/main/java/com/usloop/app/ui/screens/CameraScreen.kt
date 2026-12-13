package com.usloop.app.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.util.Range
import android.view.WindowManager
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.usloop.app.data.local.AppPreferences
import com.usloop.app.data.local.ClipDurationOption
import com.usloop.app.data.local.ClipEntity
import com.usloop.app.data.local.ClipRepository
import com.usloop.app.media.BoomerangProcessor
import com.usloop.app.ui.theme.DoodleArrowDown
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalChip
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.TinyCameraDoodle
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.ui.theme.UsloopDoodleLoader
import com.usloop.app.workers.BuildVlogWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun CameraScreen(
    clipRepository: ClipRepository,
    preferences: AppPreferences,
    onRecordingChanged: (Boolean) -> Unit,
    onClipRecorded: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val todayCount by clipRepository.observeTodayCount()
        .collectAsStateWithLifecycle(initialValue = 0)

    var selectedOption by remember {
        mutableStateOf(ClipDurationOption.fromSeconds(preferences.lastClipDurationSeconds))
    }
    var useFrontCamera by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var flashWarmth by remember { mutableFloatStateOf(preferences.frontFlashWarmth) }
    var flashIntensity by remember { mutableFloatStateOf(preferences.frontFlashIntensity) }
    var isRecording by remember { mutableStateOf(false) }
    var isProcessingBoomerang by remember { mutableStateOf(false) }
    var showSavedClipsDialog by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showFirstUseArrow by remember { mutableStateOf(!preferences.hasRecordedAnyClip) }

    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(isRecording) {
        onRecordingChanged(isRecording)
    }

    // Apply torch on back camera; white border + max brightness on front camera
    LaunchedEffect(boundCamera, useFrontCamera, flashEnabled) {
        if (!useFrontCamera) {
            runCatching { boundCamera?.cameraControl?.enableTorch(flashEnabled) }
        } else {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        }
    }

    val activity = context as? Activity
    val shouldBoostBrightness = useFrontCamera && flashEnabled && isRecording
    DisposableEffect(shouldBoostBrightness, lifecycleOwner) {
        val window = activity?.window
        fun restoreBrightness() {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }
        if (window != null && shouldBoostBrightness) {
            val lp = window.attributes
            lp.screenBrightness = 1.0f
            window.attributes = lp
        } else {
            restoreBrightness()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
                restoreBrightness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            restoreBrightness()
        }
    }

    // Bind CameraX whenever lens changes
    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null

        val listener = Runnable {
            runCatching {
                provider = cameraProviderFuture.get()
                val cameraProvider = provider ?: return@runCatching
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                if (!cameraProvider.hasCamera(selector)) {
                    errorMessage = "This camera is not available on your phone."
                    return@runCatching
                }

                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }

                val qualitySelector = QualitySelector.fromOrderedList(
                    listOf(Quality.HD, Quality.SD),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .build()

                val capture = VideoCapture.Builder(recorder)
                    .setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
                    .setTargetFrameRate(Range(24, 30))
                    .build()

                cameraProvider.unbindAll()
                val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                videoCapture = capture
                boundCamera = cam
                errorMessage = null
                if (!useFrontCamera) {
                    runCatching { cam.cameraControl.enableTorch(flashEnabled) }
                }
            }.onFailure {
                errorMessage = "Could not open camera. Check permissions and try again."
            }
        }
        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            activeRecording?.stop()
            activeRecording = null
            provider?.unbindAll()
        }
    }

    // Auto-stop recording timer when active
    LaunchedEffect(isRecording, selectedOption) {
        if (isRecording) {
            val start = System.currentTimeMillis()
            val limitMs = selectedOption.seconds * 1000L
            while (isRecording) {
                val now = System.currentTimeMillis()
                elapsedMs = (now - start).coerceAtMost(limitMs)
                if (now - start >= limitMs) {
                    activeRecording?.stop()
                    break
                }
                delay(50L)
            }
        } else {
            elapsedMs = 0L
        }
    }

    fun startOrStopRecording() {
        if (isRecording) {
            activeRecording?.stop()
            return
        }
        val capture = videoCapture ?: run {
            errorMessage = "Camera is still starting. Tap again in a moment."
            return
        }
        errorMessage = null
        showFirstUseArrow = false
        preferences.hasRecordedAnyClip = true

        scope.launch {
            val startedAt = System.currentTimeMillis()
            val pendingClip = clipRepository.createPendingClip(startedAt)
            val outputFile = File(pendingClip.path)
            val outputOptions = FileOutputOptions.Builder(outputFile).build()

            val recording = capture.output
                .prepareRecording(context, outputOptions)
                .withAudioEnabled()
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            isRecording = true
                        }
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            activeRecording = null
                            if (event.hasError()) {
                                scope.launch { clipRepository.deleteClip(pendingClip.id) }
                                errorMessage = "Recording did not save. Tap shutter to try again."
                            } else {
                                val recordedMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                                scope.launch {
                                    if (selectedOption.isBoomerang) {
                                        isProcessingBoomerang = true
                                        val boomMs = BoomerangProcessor.createBoomerangInPlace(outputFile)
                                        clipRepository.confirmClipPendingDuration(pendingClip.id, boomMs)
                                        isProcessingBoomerang = false
                                    } else {
                                        clipRepository.confirmClipPendingDuration(pendingClip.id, recordedMs)
                                    }
                                    onClipRecorded(pendingClip.id)
                                }
                            }
                        }
                    }
                }
            activeRecording = recording
        }
    }

    val totalLimitMs = selectedOption.seconds * 1000L
    val remainingSec = ((totalLimitMs - elapsedMs + 999L) / 1000L).coerceAtLeast(0L)
    val progress = if (isRecording && totalLimitMs > 0L) {
        (elapsedMs.toFloat() / totalLimitMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isRecording) {
                detectTapGestures(
                    onDoubleTap = {
                        if (!isRecording) {
                            useFrontCamera = !useFrontCamera
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Snapchat-style soft warm-white ring of light on front camera
        if (useFrontCamera && flashEnabled) {
            val ringColor = lerp(Color(0xFFFFFFFF), Color(0xFFFFD8A8), flashWarmth)
                .copy(alpha = (0.35f + 0.6f * flashIntensity).coerceIn(0f, 0.95f))
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxDim = size.maxDimension
                drawRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        0.82f to ringColor.copy(alpha = ringColor.alpha * 0.65f),
                        1.0f to ringColor,
                        center = center,
                        radius = maxDim * 0.62f
                    )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: flash, today counter, flip camera
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                JournalButton(
                    onClick = { flashEnabled = !flashEnabled },
                    containerColor = if (flashEnabled) UsloopColors.Butter else UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = if (flashEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                        contentDescription = "Flash",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (flashEnabled) "Flash on" else "Flash",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(HandDrawnChipShape)
                        .background(UsloopColors.Paper, HandDrawnChipShape)
                        .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                        .clickable(enabled = !isRecording) { showSavedClipsDialog = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    val label = if (todayCount == 1) "1 clip today" else "$todayCount clips today"
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                JournalButton(
                    onClick = {
                        useFrontCamera = !useFrontCamera
                    },
                    enabled = !isRecording,
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cameraswitch,
                        contentDescription = "Flip camera",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(text = "Flip", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(HandDrawnChipShape)
                        .background(UsloopColors.Rose, HandDrawnChipShape)
                        .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = errorMessage!!, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Bottom controls: chips + shutter
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isRecording) {
                    Box(
                        modifier = Modifier
                            .clip(HandDrawnChipShape)
                            .background(UsloopColors.Rose, HandDrawnChipShape)
                            .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = formatSeconds(remainingSec),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    if (useFrontCamera && flashEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.82f)
                                .clip(HandDrawnChipShape)
                                .background(UsloopColors.Paper.copy(alpha = 0.92f), HandDrawnChipShape)
                                .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Warmth",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(68.dp)
                                )
                                Slider(
                                    value = flashWarmth,
                                    onValueChange = {
                                        flashWarmth = it
                                        preferences.frontFlashWarmth = it
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = UsloopColors.Butter,
                                        activeTrackColor = UsloopColors.Ink
                                    ),
                                    modifier = Modifier.weight(1f).height(28.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Light",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(68.dp)
                                )
                                Slider(
                                    value = flashIntensity,
                                    onValueChange = {
                                        flashIntensity = it
                                        preferences.frontFlashIntensity = it
                                    },
                                    valueRange = 0.2f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = UsloopColors.Peach,
                                        activeTrackColor = UsloopColors.Ink
                                    ),
                                    modifier = Modifier.weight(1f).height(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ClipDurationOption.entries.forEach { option ->
                            JournalChip(
                                label = option.label,
                                selected = selectedOption == option,
                                enabled = !isRecording,
                                onClick = {
                                    selectedOption = option
                                    preferences.lastClipDurationSeconds = option.seconds
                                }
                            )
                        }
                    }
                    if (showFirstUseArrow) {
                        Spacer(Modifier.height(4.dp))
                        DoodleArrowDown(color = UsloopColors.Paper)
                    } else {
                        Spacer(Modifier.height(14.dp))
                    }
                }

                // Big shutter with ring progress
                val shutterInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clickable(
                            interactionSource = shutterInteraction,
                            indication = null,
                            onClick = { startOrStopRecording() }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(UsloopColors.Paper)
                            .border(2.dp, UsloopColors.Ink, CircleShape)
                    )
                    if (isRecording) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.size(90.dp),
                            color = UsloopColors.Rose,
                            trackColor = Color.Transparent,
                            strokeWidth = 5.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(HandDrawnChipShape)
                                .background(UsloopColors.Rose, HandDrawnChipShape)
                                .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(UsloopColors.Rose)
                                .border(2.dp, UsloopColors.Ink, CircleShape)
                        )
                    }
                }
            }
        }

        if (isProcessingBoomerang) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UsloopDoodleLoader()
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Making Boomerang...",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }
        }

        if (showSavedClipsDialog) {
            SavedClipsModal(
                clipRepository = clipRepository,
                onDismiss = { showSavedClipsDialog = false }
            )
        }
    }
}

@Composable
private fun SavedClipsModal(
    clipRepository: ClipRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allClips by clipRepository.observeAllSavedClips()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val grouped = remember(allClips) {
        allClips.groupBy { it.vlogDate }.toSortedMap(compareByDescending { it })
    }
    var playingClip by remember { mutableStateOf<ClipEntity?>(null) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(UsloopColors.Paper)
                .safeDrawingPadding()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Saved Clips", style = MaterialTheme.typography.headlineMedium)
                    JournalTextButton(
                        text = "Close",
                        onClick = onDismiss,
                        containerColor = UsloopColors.Paper
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (grouped.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        TinyCameraDoodle()
                        Spacer(Modifier.height(10.dp))
                        Text("No saved clips yet.", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        grouped.forEach { (date, dayClips) ->
                            item(key = "hdr_$date") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(UsloopColors.Butter.copy(alpha = 0.55f), HandDrawnChipShape)
                                        .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = date, style = MaterialTheme.typography.titleMedium)
                                    JournalTextButton(
                                        text = "Make vlog",
                                        onClick = {
                                            BuildVlogWorker.enqueue(context, date)
                                            onDismiss()
                                        },
                                        containerColor = UsloopColors.Peach
                                    )
                                }
                            }
                            items(dayClips.size, key = { idx -> dayClips[idx].id }) { idx ->
                                val c = dayClips[idx]
                                val timeStr = java.text.SimpleDateFormat("h:mm a", Locale.getDefault())
                                    .format(java.util.Date(c.startedAt))
                                val secStr = "${((c.durationMs + 500L) / 1000L).coerceAtLeast(1L)}s"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(HandDrawnCardShape)
                                        .background(UsloopColors.Paper, HandDrawnCardShape)
                                        .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
                                        .clickable { playingClip = c }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "$timeStr • $secStr", style = MaterialTheme.typography.bodyLarge)
                                    JournalTextButton(
                                        text = "Delete",
                                        onClick = { scope.launch { clipRepository.deleteClip(c.id) } },
                                        containerColor = UsloopColors.Rose
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    playingClip?.let { clip ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { playingClip = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UsloopColors.Paper, HandDrawnCardShape)
                    .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = java.text.SimpleDateFormat("h:mm a", Locale.getDefault())
                            .format(java.util.Date(clip.startedAt)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    JournalTextButton(
                        text = "Close",
                        onClick = { playingClip = null },
                        containerColor = UsloopColors.Paper
                    )
                }
            }
        }
    }
}

private fun formatSeconds(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
