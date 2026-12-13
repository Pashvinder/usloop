package com.usloop.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.usloop.app.data.local.AppPreferences
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.data.remote.FriendSummary
import com.usloop.app.data.remote.ProfileDto
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.data.remote.VlogItem
import com.usloop.app.ui.components.AvatarDecor
import com.usloop.app.ui.components.AvatarView
import com.usloop.app.ui.components.compressAvatarToJpeg
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalChip
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.SquiggleUnderline
import com.usloop.app.ui.theme.TinyCameraDoodle
import com.usloop.app.ui.theme.UsloopColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class VlogFilterMode { ALL, DATE, RANGE }

@Composable
fun ProfileScreen(
    friend: FriendSummary?, // null = Me tab
    socialRepository: SocialRepository,
    authRepository: AuthRepository,
    preferences: AppPreferences,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onBack: (() -> Unit)? = null,
    onNicknameChanged: ((String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMe = friend == null
    val targetUserId = friend?.friendId ?: authRepository.currentUserId().orEmpty()
    val realUsername = friend?.username ?: authRepository.currentUsername() ?: "me"

    var profile by remember { mutableStateOf<ProfileDto?>(null) }
    var vlogs by remember { mutableStateOf<List<VlogItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var filterMode by remember { mutableStateOf(VlogFilterMode.ALL) }
    var singleDate by remember { mutableStateOf("") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }

    var playingVlog by remember { mutableStateOf<VlogItem?>(null) }
    var currentNickname by remember(friend?.friendId) { mutableStateOf(friend?.nickname) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showDecorPicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = compressAvatarToJpeg(context, uri)
                if (bytes == null) {
                    Toast.makeText(context, "Could not read photo.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                socialRepository.uploadMyAvatar(bytes)
                    .onSuccess { path ->
                        profile = (profile ?: ProfileDto(targetUserId, realUsername)).copy(avatarPath = path)
                        Toast.makeText(context, "Profile photo updated", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, "Upload failed. Try again.", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    LaunchedEffect(targetUserId) {
        isLoading = true
        profile = if (targetUserId.isNotBlank()) socialRepository.getProfile(targetUserId) else null
        if (!isMe && friend != null) {
            currentNickname = socialRepository.getNickname(friend.friendId)
        }
        socialRepository.loadCalendarVlogs(friend?.friendId)
            .onSuccess { map ->
                val list = map.values
                    .mapNotNull { day -> if (isMe) day.myVlog else day.friendVlog }
                    .sortedByDescending { it.vlogDate }
                vlogs = list
                isLoading = false
            }
            .onFailure {
                isLoading = false
            }
    }

    val filteredVlogs = remember(vlogs, filterMode, singleDate, fromDate, toDate) {
        when (filterMode) {
            VlogFilterMode.ALL -> vlogs
            VlogFilterMode.DATE -> {
                val q = singleDate.trim()
                if (q.isEmpty()) vlogs else vlogs.filter { it.vlogDate == q }
            }
            VlogFilterMode.RANGE -> {
                val from = fromDate.trim()
                val to = toDate.trim()
                vlogs.filter { v ->
                    (from.isEmpty() || v.vlogDate >= from) && (to.isEmpty() || v.vlogDate <= to)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                JournalButton(onClick = onBack, containerColor = UsloopColors.Paper) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = UsloopColors.Ink)
                }
            } else {
                Column {
                    Text(text = "Me", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(2.dp))
                    SquiggleUnderline(modifier = Modifier.width(52.dp).height(8.dp))
                }
            }

            if (isMe) {
                JournalButton(
                    onClick = { onToggleTheme(!isDarkTheme) },
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Theme",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isDarkTheme) "Light" else "Dark",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Profile header
        JournalCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = UsloopColors.Paper
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.then(
                        if (isMe) Modifier.clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } else Modifier
                    )
                ) {
                    AvatarView(
                        userId = targetUserId,
                        username = realUsername,
                        avatarPath = profile?.avatarPath ?: friend?.avatarPath,
                        decorId = profile?.avatarDecor ?: friend?.avatarDecor,
                        socialRepository = socialRepository,
                        size = 86.dp
                    )
                }

                Text(text = "@$realUsername", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (vlogs.size == 1) "1 vlog" else "${vlogs.size} vlogs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UsloopColors.InkSoft
                )

                if (isMe) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JournalTextButton(
                            text = "Photo",
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            containerColor = UsloopColors.Peach
                        )
                        JournalTextButton(
                            text = "Doodle",
                            onClick = { showDecorPicker = true },
                            containerColor = UsloopColors.Butter
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val nickLabel = currentNickname?.takeIf { it.isNotBlank() }
                            ?: "No nickname"
                        Text(
                            text = "Nickname: $nickLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UsloopColors.InkSoft
                        )
                        JournalButton(
                            onClick = { showNicknameDialog = true },
                            containerColor = UsloopColors.Paper
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit nickname",
                                tint = UsloopColors.Ink,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (currentNickname.isNullOrBlank()) "Set" else "Edit",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Filter row: All | Date | Range + Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JournalChip(
                label = "All",
                selected = filterMode == VlogFilterMode.ALL,
                onClick = { filterMode = VlogFilterMode.ALL }
            )
            JournalChip(
                label = "Date",
                selected = filterMode == VlogFilterMode.DATE,
                onClick = { filterMode = VlogFilterMode.DATE }
            )
            JournalChip(
                label = "Range",
                selected = filterMode == VlogFilterMode.RANGE,
                onClick = { filterMode = VlogFilterMode.RANGE }
            )
            if (filterMode != VlogFilterMode.ALL || singleDate.isNotBlank() || fromDate.isNotBlank() || toDate.isNotBlank()) {
                JournalTextButton(
                    text = "Clear",
                    onClick = {
                        filterMode = VlogFilterMode.ALL
                        singleDate = ""
                        fromDate = ""
                        toDate = ""
                    },
                    containerColor = UsloopColors.Paper
                )
            }
        }

        if (filterMode == VlogFilterMode.DATE) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = singleDate,
                onValueChange = { singleDate = it.take(10) },
                placeholder = { Text("YYYY-MM-DD", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                shape = HandDrawnChipShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UsloopColors.Ink,
                    unfocusedBorderColor = UsloopColors.Ink,
                    focusedContainerColor = UsloopColors.Paper,
                    unfocusedContainerColor = UsloopColors.Paper,
                    cursorColor = UsloopColors.Ink
                ),
                modifier = Modifier.fillMaxWidth()
            )
        } else if (filterMode == VlogFilterMode.RANGE) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fromDate,
                    onValueChange = { fromDate = it.take(10) },
                    placeholder = { Text("From YYYY-MM-DD", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    shape = HandDrawnChipShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UsloopColors.Ink,
                        unfocusedBorderColor = UsloopColors.Ink,
                        focusedContainerColor = UsloopColors.Paper,
                        unfocusedContainerColor = UsloopColors.Paper,
                        cursorColor = UsloopColors.Ink
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = toDate,
                    onValueChange = { toDate = it.take(10) },
                    placeholder = { Text("To YYYY-MM-DD", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    shape = HandDrawnChipShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UsloopColors.Ink,
                        unfocusedBorderColor = UsloopColors.Ink,
                        focusedContainerColor = UsloopColors.Paper,
                        unfocusedContainerColor = UsloopColors.Paper,
                        cursorColor = UsloopColors.Ink
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Vertical stack of vlogs, newest on top
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = UsloopColors.Ink)
            }
        } else if (filteredVlogs.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                TinyCameraDoodle()
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (vlogs.isEmpty()) "No vlogs yet." else "No vlogs match this filter.",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredVlogs, key = { "${it.ownerId}_${it.vlogDate}" }) { vlog ->
                    ProfileVlogCard(
                        vlog = vlog,
                        socialRepository = socialRepository,
                        onClick = { playingVlog = vlog }
                    )
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    playingVlog?.let { vlog ->
        VlogPlayerDialog(
            vlog = vlog,
            canReply = false,
            socialRepository = socialRepository,
            onReply = {},
            onDismiss = { playingVlog = null }
        )
    }

    if (showDecorPicker) {
        val currentDecor = AvatarDecor.fromId(profile?.avatarDecor)
        AlertDialog(
            onDismissRequest = { showDecorPicker = false },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Profile doodle", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarDecor.entries.forEach { decor ->
                        JournalChip(
                            label = decor.label,
                            selected = currentDecor == decor,
                            onClick = {
                                showDecorPicker = false
                                scope.launch {
                                    socialRepository.updateMyAvatarDecor(decor.id)
                                        .onSuccess {
                                            profile = (profile ?: ProfileDto(targetUserId, realUsername))
                                                .copy(avatarDecor = decor.id.takeIf { it != "none" })
                                        }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                JournalTextButton(
                    text = "Close",
                    onClick = { showDecorPicker = false },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }

    if (showNicknameDialog && friend != null) {
        var draft by remember(currentNickname) { mutableStateOf(currentNickname.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Nickname for @${friend.username}", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(30) },
                    placeholder = { Text("Only you see this", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    shape = HandDrawnChipShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UsloopColors.Ink,
                        unfocusedBorderColor = UsloopColors.Ink,
                        focusedContainerColor = UsloopColors.Paper,
                        unfocusedContainerColor = UsloopColors.Paper,
                        cursorColor = UsloopColors.Ink
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                JournalTextButton(
                    text = "Save",
                    onClick = {
                        showNicknameDialog = false
                        scope.launch {
                            socialRepository.setNickname(friend.friendId, draft)
                                .onSuccess {
                                    val saved = draft.trim().takeIf { it.isNotEmpty() }
                                    currentNickname = saved
                                    onNicknameChanged?.invoke(saved)
                                }
                        }
                    },
                    containerColor = UsloopColors.Peach
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!currentNickname.isNullOrBlank()) {
                        JournalTextButton(
                            text = "Remove",
                            onClick = {
                                showNicknameDialog = false
                                scope.launch {
                                    socialRepository.setNickname(friend.friendId, "")
                                        .onSuccess {
                                            currentNickname = null
                                            onNicknameChanged?.invoke(null)
                                        }
                                }
                            },
                            containerColor = UsloopColors.Rose
                        )
                    }
                    JournalTextButton(
                        text = "Cancel",
                        onClick = { showNicknameDialog = false },
                        containerColor = UsloopColors.Paper
                    )
                }
            }
        )
    }
}

@Composable
private fun ProfileVlogCard(
    vlog: VlogItem,
    socialRepository: SocialRepository,
    onClick: () -> Unit
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = vlog) {
        val local = vlog.localThumbPath?.let { File(it) }?.takeIf { it.exists() }
        val file = local ?: vlog.remoteId?.let { socialRepository.getOrDownloadThumb(vlog.ownerId, it) }
        value = file?.let {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull()
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HandDrawnCardShape)
            .background(UsloopColors.Paper, HandDrawnCardShape)
            .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 96.dp)
                .clip(HandDrawnChipShape)
                .background(UsloopColors.PaperBorderTint, HandDrawnChipShape)
                .border(2.dp, UsloopColors.Ink, HandDrawnChipShape),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb!!.asImageBitmap(),
                    contentDescription = "Vlog thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(text = vlog.vlogDate, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            val secs = ((vlog.durationMs + 500L) / 1000L).coerceAtLeast(1L)
            val mins = secs / 60L
            val rem = secs % 60L
            Text(
                text = if (mins > 0L) "${mins}m ${rem}s" else "${rem}s",
                style = MaterialTheme.typography.bodyMedium,
                color = UsloopColors.InkSoft
            )
        }
    }
}
