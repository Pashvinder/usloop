package com.usloop.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.usloop.app.data.local.AppPreferences
import com.usloop.app.data.remote.AuthRepository
import com.usloop.app.data.remote.FriendSummary
import com.usloop.app.data.remote.PendingRequestSummary
import com.usloop.app.data.remote.SocialRepository
import com.usloop.app.ui.components.AvatarView
import com.usloop.app.ui.theme.HandDrawnCardShape
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.JournalButton
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.SquiggleUnderline
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.ui.theme.UsloopDoodleLoader
import kotlinx.coroutines.launch

@Composable
fun FriendsScreen(
    socialRepository: SocialRepository,
    authRepository: AuthRepository,
    preferences: AppPreferences,
    onOpenFriendChat: (FriendSummary) -> Unit,
    onOpenMyVlogs: () -> Unit,
    onRemindersChanged: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchUsername by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(false) }
    var addFeedback by remember { mutableStateOf<String?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var incoming by remember { mutableStateOf<List<PendingRequestSummary>>(emptyList()) }
    var friends by remember { mutableStateOf<List<FriendSummary>>(emptyList()) }
    var outgoing by remember { mutableStateOf<List<PendingRequestSummary>>(emptyList()) }

    var showSettings by remember { mutableStateOf(false) }

    // Instant local-first cache observation
    LaunchedEffect(Unit) {
        socialRepository.observeCachedFriends().collect { cached ->
            if (cached.isNotEmpty()) {
                friends = cached.filter { it.relationType == "accepted" }.map {
                    FriendSummary(
                        friendshipId = it.friendshipId,
                        friendId = it.friendId,
                        username = it.username,
                        nickname = it.nickname,
                        avatarPath = it.avatarPath,
                        avatarDecor = it.avatarDecor,
                        lastMessage = it.lastMessage,
                        lastMessageAt = it.lastMessageAt,
                        hasUnread = it.hasUnread
                    )
                }.sortedByDescending { it.lastMessageAt ?: "" }
                incoming = cached.filter { it.relationType == "incoming" }.map {
                    PendingRequestSummary(it.friendshipId, it.friendId, it.username)
                }
                outgoing = cached.filter { it.relationType == "outgoing" }.map {
                    PendingRequestSummary(it.friendshipId, it.friendId, it.username)
                }
                isLoading = false
            }
        }
    }

    suspend fun refresh() {
        if (friends.isEmpty() && incoming.isEmpty()) {
            isLoading = true
        }
        loadError = null
        socialRepository.syncFriendsToCache()
            .onSuccess { (inc, acc, out) ->
                incoming = inc
                friends = acc
                outgoing = out
                isLoading = false
            }
            .onFailure { err ->
                isLoading = false
                loadError = if ((err.message ?: "").contains("resolve", ignoreCase = true) ||
                    (err.message ?: "").contains("connect", ignoreCase = true)
                ) {
                    "You are offline. Connect to see friends and requests."
                } else {
                    err.message ?: "Could not load friends."
                }
            }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    // Live updates while Friends tab is open
    LaunchedEffect(Unit) {
        runCatching {
            socialRepository.subscribeSocialRealtime {
                refresh()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            scope.launch { socialRepository.unsubscribeRealtime() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header + Gear icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Friends", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(2.dp))
                SquiggleUnderline(modifier = Modifier.width(96.dp).height(8.dp))
            }

            JournalButton(
                onClick = { showSettings = true },
                containerColor = UsloopColors.Paper
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = UsloopColors.Ink,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(text = "Settings", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Add friend by exact username
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchUsername,
                onValueChange = {
                    searchUsername = it.lowercase()
                        .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }
                        .take(20)
                    addFeedback = null
                },
                placeholder = {
                    Text("Exact username", style = MaterialTheme.typography.bodyMedium)
                },
                singleLine = true,
                shape = HandDrawnChipShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = UsloopColors.Ink,
                    unfocusedBorderColor = UsloopColors.Ink,
                    focusedContainerColor = UsloopColors.Paper,
                    unfocusedContainerColor = UsloopColors.Paper,
                    cursorColor = UsloopColors.Ink
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.weight(1f)
            )

            JournalTextButton(
                text = if (isAdding) "..." else "Add",
                enabled = !isAdding && searchUsername.isNotBlank(),
                containerColor = UsloopColors.Peach,
                onClick = {
                    isAdding = true
                    addFeedback = null
                    scope.launch {
                        val res = socialRepository.sendFriendRequest(searchUsername)
                        isAdding = false
                        res.onSuccess { msg ->
                            addFeedback = msg
                            searchUsername = ""
                            refresh()
                        }.onFailure { err ->
                            addFeedback = err.message ?: "Could not send request."
                        }
                    }
                }
            )
        }

        if (addFeedback != null) {
            Spacer(Modifier.height(8.dp))
            JournalCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = UsloopColors.Butter.copy(alpha = 0.45f),
                contentPadding = 10.dp
            ) {
                Text(text = addFeedback!!, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        UsloopDoodleLoader()
                    }
                }
            } else if (loadError != null) {
                item {
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Rose.copy(alpha = 0.35f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(text = loadError!!, style = MaterialTheme.typography.bodyMedium)
                            JournalTextButton(
                                text = "Retry",
                                onClick = { scope.launch { refresh() } },
                                containerColor = UsloopColors.Peach
                            )
                        }
                    }
                }
            }

            if (incoming.isNotEmpty()) {
                item {
                    Text(text = "Friend requests", style = MaterialTheme.typography.titleMedium)
                }
                items(incoming, key = { it.friendshipId }) { req ->
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.Butter.copy(alpha = 0.35f),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "@${req.fromUsername}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                JournalButton(
                                    onClick = {
                                        scope.launch {
                                            socialRepository.acceptFriendRequest(req.friendshipId)
                                            refresh()
                                        }
                                    },
                                    containerColor = UsloopColors.Mint
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Accept",
                                        tint = UsloopColors.Ink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Accept", style = MaterialTheme.typography.labelMedium)
                                }
                                JournalButton(
                                    onClick = {
                                        scope.launch {
                                            socialRepository.removeOrDeclineFriendship(req.friendshipId)
                                            refresh()
                                        }
                                    },
                                    containerColor = UsloopColors.Rose
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Decline",
                                        tint = UsloopColors.Ink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Decline", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (!isLoading && loadError == null) {
                if (friends.isEmpty()) {
                    item {
                        JournalCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UsloopColors.Paper
                        ) {
                            Text(
                                text = "No friends yet. Enter their exact username above to connect.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UsloopColors.InkSoft
                            )
                        }
                    }
                } else {
                    items(friends, key = { it.friendshipId }) { friend ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clip(HandDrawnCardShape)
                                .background(UsloopColors.Paper, HandDrawnCardShape)
                                .border(2.dp, UsloopColors.Ink, HandDrawnCardShape)
                                .clickable { onOpenFriendChat(friend) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                AvatarView(
                                    userId = friend.friendId,
                                    username = friend.username,
                                    avatarPath = friend.avatarPath,
                                    decorId = friend.avatarDecor,
                                    socialRepository = socialRepository,
                                    size = 44.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = friend.displayName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = friend.lastMessage ?: "Tap to chat or see vlogs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = UsloopColors.InkSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (friend.hasUnread) {
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(UsloopColors.Rose)
                                            .border(2.dp, UsloopColors.Ink, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (outgoing.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Sent requests",
                        style = MaterialTheme.typography.labelLarge,
                        color = UsloopColors.InkSoft
                    )
                }
                items(outgoing, key = { it.friendshipId }) { req ->
                    JournalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UsloopColors.PaperBorderTint,
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "@${req.fromUsername} (waiting)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            JournalTextButton(
                                text = "Cancel",
                                onClick = {
                                    scope.launch {
                                        socialRepository.removeOrDeclineFriendship(req.friendshipId)
                                        refresh()
                                    }
                                },
                                containerColor = UsloopColors.Paper
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                JournalButton(
                    onClick = onOpenMyVlogs,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = UsloopColors.Sky
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "My vlogs",
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = "My vlogs", style = MaterialTheme.typography.labelLarge)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showSettings) {
        SettingsDialog(
            username = authRepository.currentUsername() ?: "you",
            preferences = preferences,
            onDismiss = { showSettings = false },
            onSaveReminders = { enabled, startH, endH ->
                preferences.remindersEnabled = enabled
                preferences.reminderStartHour = startH
                preferences.reminderEndHour = endH
                onRemindersChanged()
                Toast.makeText(context, "Reminder settings saved", Toast.LENGTH_SHORT).show()
            },
            onLogOut = {
                showSettings = false
                scope.launch {
                    authRepository.logOut()
                    onLoggedOut()
                }
            }
        )
    }
}

@Composable
private fun SettingsDialog(
    username: String,
    preferences: AppPreferences,
    onDismiss: () -> Unit,
    onSaveReminders: (Boolean, Int, Int) -> Unit,
    onLogOut: () -> Unit
) {
    var remindersOn by remember { mutableStateOf(preferences.remindersEnabled) }
    var startHour by remember { mutableIntStateOf(preferences.reminderStartHour) }
    var endHour by remember { mutableIntStateOf(preferences.reminderEndHour) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = UsloopColors.Paper,
        shape = HandDrawnCardShape,
        modifier = Modifier.border(2.dp, UsloopColors.Ink, HandDrawnCardShape),
        title = {
            Text(text = "Settings (@$username)", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Clip & vlog reminders", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = remindersOn,
                        onCheckedChange = { remindersOn = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = UsloopColors.Paper,
                            checkedTrackColor = UsloopColors.Mint,
                            uncheckedThumbColor = UsloopColors.Ink,
                            uncheckedTrackColor = UsloopColors.PaperBorderTint
                        )
                    )
                }

                if (remindersOn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Start: ${startHour}:00", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            JournalTextButton(
                                text = "-",
                                onClick = { startHour = (startHour - 1).coerceAtLeast(5) },
                                containerColor = UsloopColors.Paper
                            )
                            JournalTextButton(
                                text = "+",
                                onClick = { startHour = (startHour + 1).coerceAtMost(endHour - 1) },
                                containerColor = UsloopColors.Paper
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "End: ${endHour}:00", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            JournalTextButton(
                                text = "-",
                                onClick = { endHour = (endHour - 1).coerceAtLeast(startHour + 1) },
                                containerColor = UsloopColors.Paper
                            )
                            JournalTextButton(
                                text = "+",
                                onClick = { endHour = (endHour + 1).coerceAtMost(23) },
                                containerColor = UsloopColors.Paper
                            )
                        }
                    }
                }

                JournalTextButton(
                    text = "Log out",
                    onClick = onLogOut,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = UsloopColors.Rose
                )
            }
        },
        confirmButton = {
            JournalTextButton(
                text = "Save",
                onClick = {
                    onSaveReminders(remindersOn, startHour, endHour)
                    onDismiss()
                },
                containerColor = UsloopColors.Peach
            )
        },
        dismissButton = {
            JournalTextButton(
                text = "Close",
                onClick = onDismiss,
                containerColor = UsloopColors.Paper
            )
        }
    )
}
