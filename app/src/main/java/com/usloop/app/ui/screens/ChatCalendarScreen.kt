package com.usloop.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.data.remote.CalendarDayVlogs
import com.usloop.app.data.remote.FriendSummary
import com.usloop.app.data.remote.MessageDto
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.data.remote.VlogDto
import com.usloop.app.data.remote.VlogItem
import com.usloop.app.ui.components.AvatarView
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalChip
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.ui.theme.UsloopDoodleLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val LeftHalfCircleShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width / 2f, 0f)
    lineTo(size.width / 2f, size.height)
    lineTo(0f, size.height)
    close()
}

private val RightHalfCircleShape = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(size.width / 2f, size.height)
    close()
}

@Composable
fun ChatCalendarScreen(
    friend: FriendSummary?, // null = My vlogs calendar only
    socialRepository: SocialRepository,
    authRepository: AuthRepository,
    onBack: () -> Unit,
    onOpenFriendProfile: (FriendSummary) -> Unit = {},
    onFriendRemoved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val myId = authRepository.currentUserId().orEmpty()
    val isMyVlogsOnly = friend == null

    var activeSubTab by remember { mutableStateOf(if (isMyVlogsOnly) 1 else 0) } // 0 = Chat, 1 = Calendar
    var messageLimit by remember { mutableStateOf(30) }
    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var chatLoading by remember { mutableStateOf(false) }
    var chatError by remember { mutableStateOf<String?>(null) }

    var calendarVlogs by remember { mutableStateOf<Map<String, CalendarDayVlogs>>(emptyMap()) }
    var calendarLoading by remember { mutableStateOf(true) }
    var calendarError by remember { mutableStateOf<String?>(null) }

    var replyVlog by remember { mutableStateOf<VlogItem?>(null) }
    var playingVlog by remember { mutableStateOf<VlogItem?>(null) }
    var dayChoiceVlogs by remember { mutableStateOf<CalendarDayVlogs?>(null) }
    var showRemoveFriendConfirm by remember { mutableStateOf(false) }

    // Instant local-first chat cache observation
    LaunchedEffect(friend?.friendId, messageLimit) {
        if (friend == null) return@LaunchedEffect
        socialRepository.observeCachedConversation(friend.friendId, messageLimit).collect { cached ->
            if (cached.isNotEmpty()) {
                messages = cached.reversed().map {
                    MessageDto(
                        id = it.serverId,
                        sender = it.sender,
                        receiver = it.receiver,
                        body = if (it.isPending) "${it.body} (sending...)" else it.body,
                        vlogId = it.vlogId,
                        createdAt = it.createdAt
                    )
                }
                chatLoading = false
            }
        }
    }

    suspend fun loadChat() {
        if (friend == null) return
        if (messages.isEmpty()) chatLoading = true
        chatError = null
        socialRepository.syncLatestMessagesToCache(friend.friendId, messageLimit)
            .onSuccess {
                chatLoading = false
            }
            .onFailure { err ->
                chatLoading = false
                if (messages.isEmpty()) {
                    chatError = err.message ?: "Could not load chat."
                }
            }
    }

    suspend fun loadCalendar() {
        calendarError = null
        socialRepository.loadCalendarVlogs(friend?.friendId)
            .onSuccess {
                calendarVlogs = it
                calendarLoading = false
            }
            .onFailure { err ->
                calendarLoading = false
                calendarError = err.message ?: "Could not load calendar."
            }
    }

    LaunchedEffect(friend?.friendId) {
        if (!isMyVlogsOnly) loadChat()
        loadCalendar()
    }

    LaunchedEffect(friend?.friendId) {
        if (!isMyVlogsOnly) {
            runCatching {
                socialRepository.subscribeSocialRealtime {
                    loadChat()
                    loadCalendar()
                }
            }
        }
    }

    DisposableEffect(friend?.friendId) {
        onDispose {
            if (!isMyVlogsOnly) {
                scope.launch { socialRepository.unsubscribeRealtime() }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JournalButton(
                    onClick = onBack,
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                if (friend != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onOpenFriendProfile(friend) }
                    ) {
                        AvatarView(
                            userId = friend.friendId,
                            username = friend.username,
                            avatarPath = friend.avatarPath,
                            decorId = friend.avatarDecor,
                            socialRepository = socialRepository,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = friend.displayName,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                } else {
                    Text(
                        text = "My vlogs",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }

            if (friend != null) {
                JournalButton(
                    onClick = { showRemoveFriendConfirm = true },
                    containerColor = UsloopColors.Paper
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = "Remove friend",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (!isMyVlogsOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                JournalChip(
                    label = "Chat",
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    selectedColor = UsloopColors.Peach,
                    modifier = Modifier.weight(1f)
                )
                JournalChip(
                    label = "Calendar",
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    selectedColor = UsloopColors.Butter,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (activeSubTab == 0 && friend != null) {
            ChatTabContent(
                myId = myId,
                friend = friend,
                messages = messages,
                isLoading = chatLoading,
                error = chatError,
                replyVlog = replyVlog,
                socialRepository = socialRepository,
                onClearReply = { replyVlog = null },
                onRetry = { scope.launch { loadChat() } },
                onOpenVlog = { playingVlog = it },
                onReplyToVlog = { replyVlog = it },
                onSend = { text, vlogId ->
                    scope.launch {
                        replyVlog = null
                        socialRepository.sendMessageOptimistic(friend.friendId, text, vlogId)
                    }
                }
            )
        } else {
            CalendarTabContent(
                friendUsername = friend?.displayName,
                calendarVlogs = calendarVlogs,
                isLoading = calendarLoading,
                error = calendarError,
                socialRepository = socialRepository,
                onRetry = { scope.launch { loadCalendar() } },
                onSelectDay = { day ->
                    when {
                        day.myVlog != null && day.friendVlog != null -> dayChoiceVlogs = day
                        day.friendVlog != null -> playingVlog = day.friendVlog
                        day.myVlog != null -> playingVlog = day.myVlog
                    }
                }
            )
        }
    }

    dayChoiceVlogs?.let { day ->
        AlertDialog(
            onDismissRequest = { dayChoiceVlogs = null },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Watch ${day.date}", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    day.myVlog?.let { mine ->
                        JournalTextButton(
                            text = "My vlog",
                            onClick = {
                                dayChoiceVlogs = null
                                playingVlog = mine
                            },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UsloopColors.Sky
                        )
                    }
                    day.friendVlog?.let { theirs ->
                        JournalTextButton(
                            text = "@${friend?.username ?: "friend"}'s vlog",
                            onClick = {
                                dayChoiceVlogs = null
                                playingVlog = theirs
                            },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UsloopColors.Peach
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                JournalTextButton(
                    text = "Close",
                    onClick = { dayChoiceVlogs = null },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }

    playingVlog?.let { vlog ->
        VlogPlayerDialog(
            vlog = vlog,
            canReply = friend != null,
            socialRepository = socialRepository,
            onReply = {
                playingVlog = null
                replyVlog = vlog
                activeSubTab = 0
            },
            onDismiss = { playingVlog = null }
        )
    }

    if (showRemoveFriendConfirm && friend != null) {
        AlertDialog(
            onDismissRequest = { showRemoveFriendConfirm = false },
            containerColor = UsloopColors.Paper,
            shape = HandDrawnCardShape,
            modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
            title = { Text("Remove @${friend.username}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "You will no longer see each other's shared vlogs or send messages.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                JournalTextButton(
                    text = "Remove",
                    onClick = {
                        showRemoveFriendConfirm = false
                        scope.launch {
                            socialRepository.removeOrDeclineFriendship(friend.friendshipId)
                            onFriendRemoved()
                        }
                    },
                    containerColor = UsloopColors.Rose
                )
            },
            dismissButton = {
                JournalTextButton(
                    text = "Keep",
                    onClick = { showRemoveFriendConfirm = false },
                    containerColor = UsloopColors.Paper
                )
            }
        )
    }
}

@Composable
private fun ChatTabContent(
    myId: String,
    friend: FriendSummary,
    messages: List<MessageDto>,
    isLoading: Boolean,
    error: String?,
    replyVlog: VlogItem?,
    socialRepository: SocialRepository,
    onClearReply: () -> Unit,
    onRetry: () -> Unit,
    onOpenVlog: (VlogItem) -> Unit,
    onReplyToVlog: (VlogItem) -> Unit,
    onSend: (String, String?) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)) {
            when {
                isLoading -> {
                    UsloopDoodleLoader(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                error != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = error, style = MaterialTheme.typography.bodyMedium)
                        JournalTextButton(text = "Retry", onClick = onRetry)
                    }
                }
                messages.isEmpty() -> {
                    Text(
                        text = "Say hello to @${friend.username}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UsloopColors.InkSoft,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item { Spacer(Modifier.height(6.dp)) }
                        items(messages, key = { it.id ?: it.hashCode().toLong() }) { msg ->
                            val isMine = msg.sender == myId
                            MessageBubble(
                                msg = msg,
                                isMine = isMine,
                                socialRepository = socialRepository,
                                onOpenVlog = onOpenVlog,
                                onReplyToVlog = onReplyToVlog
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }
            }
        }

        if (replyVlog != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .background(UsloopColors.Butter.copy(alpha = 0.5f), HandDrawnChipShape)
                    .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Replying to vlog (${replyVlog.vlogDate})",
                    style = MaterialTheme.typography.labelMedium
                )
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear reply",
                    tint = UsloopColors.Ink,
                    modifier = Modifier.size(20.dp).clickable { onClearReply() }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(1000) },
                placeholder = { Text("Write a note...", style = MaterialTheme.typography.bodyMedium) },
                shape = HandDrawnChipShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UsloopColors.Ink,
                    unfocusedBorderColor = UsloopColors.Ink,
                    focusedContainerColor = UsloopColors.Paper,
                    unfocusedContainerColor = UsloopColors.Paper,
                    cursorColor = UsloopColors.Ink
                ),
                modifier = Modifier.weight(1f),
                maxLines = 3
            )

            JournalButton(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty()) {
                        onSend(trimmed, replyVlog?.remoteId)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                containerColor = UsloopColors.Peach
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Send",
                    tint = UsloopColors.Ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    msg: MessageDto,
    isMine: Boolean,
    socialRepository: SocialRepository,
    onOpenVlog: (VlogItem) -> Unit,
    onReplyToVlog: (VlogItem) -> Unit
) {
    val vlogMeta by produceState<VlogDto?>(initialValue = null, key1 = msg.vlogId) {
        value = msg.vlogId?.let { socialRepository.fetchVlogById(it) }
    }
    val thumbBitmap by produceState<Bitmap?>(initialValue = null, key1 = vlogMeta?.id) {
        val v = vlogMeta ?: return@produceState
        val thumbFile = socialRepository.getOrDownloadThumb(v.owner, v.id)
        value = thumbFile?.let { decodeSampledBitmap(it) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clip(HandDrawnCardShape)
                .background(
                    if (isMine) UsloopColors.Sky else UsloopColors.Paper,
                    HandDrawnCardShape
                )
                .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val v = vlogMeta
                if (v != null) {
                    val item = VlogItem(
                        remoteId = v.id,
                        ownerId = v.owner,
                        vlogDate = v.vlogDate,
                        parts = v.parts,
                        durationMs = v.durationMs
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(HandDrawnChipShape)
                            .background(UsloopColors.Paper, HandDrawnChipShape)
                            .border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                            .clickable { onOpenVlog(item) }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(HandDrawnChipShape)
                                .background(UsloopColors.PaperBorderTint, HandDrawnChipShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap!!.asImageBitmap(),
                                    contentDescription = "Shared vlog thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = "Play vlog",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vlog • ${v.vlogDate}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier
                                    .clip(HandDrawnChipShape)
                                    .background(UsloopColors.Butter, HandDrawnChipShape)
                                    .border(1.5.dp, UsloopColors.Ink, HandDrawnChipShape)
                                    .clickable { onReplyToVlog(item) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Reply,
                                    contentDescription = "Reply",
                                    tint = UsloopColors.Ink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Reply", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text(text = msg.body, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun CalendarTabContent(
    friendUsername: String?,
    calendarVlogs: Map<String, CalendarDayVlogs>,
    isLoading: Boolean,
    error: String?,
    socialRepository: SocialRepository,
    onRetry: () -> Unit,
    onSelectDay: (CalendarDayVlogs) -> Unit
) {
    var month by remember { mutableStateOf(YearMonth.now()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Month switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            JournalButton(
                onClick = { month = month.minusMonths(1) },
                containerColor = UsloopColors.Paper
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = "Previous month",
                    tint = UsloopColors.Ink
                )
            }

            Text(
                text = "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                style = MaterialTheme.typography.titleLarge
            )

            JournalButton(
                onClick = { month = month.plusMonths(1) },
                containerColor = UsloopColors.Paper
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Next month",
                    tint = UsloopColors.Ink
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                UsloopDoodleLoader()
            }
            return
        }

        if (error != null) {
            JournalCard(modifier = Modifier.fillMaxWidth(), containerColor = UsloopColors.Rose.copy(alpha = 0.35f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = error, style = MaterialTheme.typography.bodyMedium)
                    JournalTextButton(text = "Retry", onClick = onRetry)
                }
            }
            return
        }

        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelMedium,
                    color = UsloopColors.InkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        val firstDay = month.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday=1 -> 0
        val totalDays = month.lengthOfMonth()
        val cells = leadingEmpty + totalDays
        val rows = (cells + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c
                        val dayNum = idx - leadingEmpty + 1
                        if (dayNum in 1..totalDays) {
                            val dateStr = LocalDate.of(month.year, month.month, dayNum).toString()
                            val dayEntry = calendarVlogs[dateStr]
                            CalendarDayCell(
                                dayNumber = dayNum,
                                dayVlogs = dayEntry,
                                socialRepository = socialRepository,
                                onClick = {
                                    if (dayEntry != null) onSelectDay(dayEntry)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).height(48.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = if (friendUsername != null) {
                "Tap a filled day to watch your vlog or $friendUsername's vlog."
            } else {
                "Tap any day with a thumbnail to watch your vlog."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = UsloopColors.InkSoft
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    dayVlogs: CalendarDayVlogs?,
    socialRepository: SocialRepository,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val myThumb by produceState<Bitmap?>(initialValue = null, key1 = dayVlogs?.myVlog) {
        val v = dayVlogs?.myVlog ?: return@produceState
        val localFile = v.localThumbPath?.let { File(it) }?.takeIf { it.exists() }
        val file = localFile ?: v.remoteId?.let { socialRepository.getOrDownloadThumb(v.ownerId, it) }
        value = file?.let { decodeSampledBitmap(it) }
    }

    val friendThumb by produceState<Bitmap?>(initialValue = null, key1 = dayVlogs?.friendVlog) {
        val v = dayVlogs?.friendVlog ?: return@produceState
        val file = v.remoteId?.let { socialRepository.getOrDownloadThumb(v.ownerId, it) }
        value = file?.let { decodeSampledBitmap(it) }
    }

    val hasAny = dayVlogs != null && (dayVlogs.myVlog != null || dayVlogs.friendVlog != null)
    val bothPosted = dayVlogs?.myVlog != null && dayVlogs.friendVlog != null

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .then(
                if (hasAny) {
                    Modifier
                        .border(2.dp, UsloopColors.Ink, CircleShape)
                        .clickable { onClick() }
                } else {
                    Modifier.background(UsloopColors.Paper, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bothPosted) {
            Row(modifier = Modifier.fillMaxSize().clip(CircleShape)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(LeftHalfCircleShape)
                        .background(UsloopColors.Sky.copy(alpha = 0.35f))
                ) {
                    if (myThumb != null) {
                        Image(
                            bitmap = myThumb!!.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().alpha(0.35f)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(UsloopColors.Ink)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RightHalfCircleShape)
                        .background(UsloopColors.Peach.copy(alpha = 0.35f))
                ) {
                    if (friendThumb != null) {
                        Image(
                            bitmap = friendThumb!!.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().alpha(0.35f)
                        )
                    }
                }
            }
        } else if (hasAny) {
            val singleThumb = myThumb ?: friendThumb
            val tint = if (dayVlogs.myVlog != null) UsloopColors.Sky else UsloopColors.Peach
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = 0.35f), CircleShape)
            )
            if (singleThumb != null) {
                Image(
                    bitmap = singleThumb.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape).alpha(0.35f)
                )
            }
        }

        Text(
            text = dayNumber.toString(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (hasAny) FontWeight.Bold else FontWeight.Normal
            ),
            color = UsloopColors.Ink
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VlogPlayerDialog(
    vlog: VlogItem,
    canReply: Boolean,
    socialRepository: SocialRepository,
    onReply: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var partFiles by remember { mutableStateOf<List<File>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(vlog) {
        loadError = null
        socialRepository.getOrDownloadVlogParts(vlog)
            .onSuccess { partFiles = it }
            .onFailure { loadError = it.message ?: "Could not load vlog." }
    }

    val player = remember(vlog.remoteId ?: vlog.vlogDate) {
        ExoPlayer.Builder(context).build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var partDurationsMs by remember { mutableStateOf<List<Long>>(emptyList()) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(vlog.durationMs.coerceAtLeast(1L)) }

    LaunchedEffect(partFiles) {
        val files = partFiles ?: return@LaunchedEffect
        val measured = withContext(Dispatchers.IO) {
            files.map { f ->
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(f.absolutePath)
                    mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 1000L
                } catch (_: Throwable) {
                    1000L
                } finally {
                    runCatching { mmr.release() }
                }
            }
        }
        partDurationsMs = measured
        val sum = measured.sum()
        if (sum > 0L) durationMs = sum

        val items = files.map { MediaItem.fromUri(Uri.fromFile(it)) }
        player.setMediaItems(items)
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(isMuted) {
        player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(player, partDurationsMs) {
        while (true) {
            isPlaying = player.isPlaying
            val idx = player.currentMediaItemIndex.coerceAtLeast(0)
            val prefixSum = partDurationsMs.take(idx).sum()
            positionMs = (prefixSum + player.currentPosition.coerceAtLeast(0L))
                .coerceAtMost(durationMs)
            delay(200L)
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        JournalCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            containerColor = UsloopColors.Paper
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Vlog • ${vlog.vlogDate}", style = MaterialTheme.typography.titleLarge)
                    JournalButton(onClick = onDismiss, containerColor = UsloopColors.Paper) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = UsloopColors.Ink)
                    }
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
                        .clickable(enabled = partFiles != null) {
                            if (player.isPlaying) player.pause() else player.play()
                            showTapFeedback = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadError != null -> {
                            Text(
                                text = loadError!!,
                                color = UsloopColors.Paper,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        partFiles == null -> {
                            UsloopDoodleLoader()
                        }
                        else -> {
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
                    }
                }

                Slider(
                    value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        val t = (frac * durationMs).toLong()
                        positionMs = t
                        if (partDurationsMs.size <= 1) {
                            player.seekTo(t)
                        } else {
                            var acc = 0L
                            var targetIdx = 0
                            var targetOffset = t
                            for ((i, dur) in partDurationsMs.withIndex()) {
                                if (t < acc + dur || i == partDurationsMs.lastIndex) {
                                    targetIdx = i
                                    targetOffset = (t - acc).coerceAtLeast(0L)
                                    break
                                }
                                acc += dur
                            }
                            player.seekTo(targetIdx, targetOffset)
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = UsloopColors.Peach,
                        activeTrackColor = UsloopColors.Ink,
                        inactiveTrackColor = UsloopColors.PaperBorderTint
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JournalButton(
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val res = socialRepository.saveVlogItemToGallery(vlog)
                                isSaving = false
                                val msg = if (res.isSuccess) {
                                    "Saved to Movies/USLOOP"
                                } else {
                                    "Could not save vlog"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isSaving && partFiles != null,
                        modifier = Modifier.weight(1f),
                        containerColor = UsloopColors.Mint
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "Save to gallery",
                            tint = UsloopColors.Ink,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSaving) "Saving" else "Save", style = MaterialTheme.typography.labelMedium)
                    }

                    if (canReply) {
                        JournalButton(
                            onClick = onReply,
                            modifier = Modifier.weight(1f),
                            containerColor = UsloopColors.Peach
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Reply,
                                contentDescription = "Reply",
                                tint = UsloopColors.Ink,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Reply", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun decodeSampledBitmap(file: File): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        BitmapFactory.decodeFile(file.absolutePath)
    }.getOrNull()
}
