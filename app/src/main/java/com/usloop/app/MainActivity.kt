package com.usloop.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.usloop.app.data.remote.FriendSummary
import com.usloop.app.notifications.ReminderScheduler
import com.usloop.app.ui.screens.CameraScreen
import com.usloop.app.ui.screens.ChatCalendarScreen
import com.usloop.app.ui.screens.FriendsScreen
import com.usloop.app.ui.screens.LoginScreen
import com.usloop.app.ui.screens.PermissionsGateScreen
import com.usloop.app.ui.screens.PreviewScreen
import com.usloop.app.ui.screens.ProfileScreen
import com.usloop.app.ui.screens.TodayScreen
import com.usloop.app.ui.screens.readPermissionState
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.ui.theme.UsloopTheme
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

enum class MainTab(val label: String, val icon: ImageVector) {
    CAMERA("Camera", Icons.Outlined.Videocam),
    TODAY("Today", Icons.Outlined.Movie),
    FRIENDS("Friends", Icons.Outlined.Group),
    ME("Me", Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    private var initialTabState by mutableStateOf(MainTab.CAMERA)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        initialTabState = tabFromIntent(intent)
        val app = application as UsloopApplication

        setContent {
            val systemDark = isSystemInDarkTheme()
            var themeMode by remember { mutableStateOf(app.preferences.themeMode) }
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            UsloopTheme(darkTheme = isDark) {
                UsloopAppRoot(
                    app = app,
                    requestedTab = initialTabState,
                    isDarkTheme = isDark,
                    onToggleTheme = { dark ->
                        val next = if (dark) "dark" else "light"
                        app.preferences.themeMode = next
                        themeMode = next
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        initialTabState = tabFromIntent(intent)
    }

    private fun tabFromIntent(intent: Intent?): MainTab {
        return when (intent?.getStringExtra(ReminderScheduler.EXTRA_TARGET_TAB)) {
            "today" -> MainTab.TODAY
            "friends" -> MainTab.FRIENDS
            else -> MainTab.CAMERA
        }
    }
}

@Composable
fun UsloopAppRoot(
    app: UsloopApplication,
    requestedTab: MainTab,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val sessionStatus by app.authRepository.sessionStatus
        .collectAsStateWithLifecycle(initialValue = SessionStatus.Initializing)
    var forceLoggedIn by remember { mutableStateOf(false) }

    var permissionsReady by remember {
        mutableStateOf(readPermissionState(context).requiredGranted)
    }
    var isRecording by remember { mutableStateOf(false) }
    var previewClipId by remember { mutableStateOf<String?>(null) }

    var openedFriendChat by remember { mutableStateOf<FriendSummary?>(null) }
    var openedFriendProfile by remember { mutableStateOf<FriendSummary?>(null) }
    var openedMyVlogs by remember { mutableStateOf(false) }

    val isAuthenticated = forceLoggedIn || when (sessionStatus) {
        is SessionStatus.Authenticated -> true
        is SessionStatus.RefreshFailure -> app.preferences.cachedUsername != null
        is SessionStatus.Initializing -> {
            SplashScreen()
            return
        }
        is SessionStatus.NotAuthenticated -> false
    }

    if (!isAuthenticated) {
        LoginScreen(
            authRepository = app.authRepository,
            onAuthenticated = { forceLoggedIn = true }
        )
        return
    }

    if (!permissionsReady) {
        PermissionsGateScreen(
            onAllGranted = { permissionsReady = true }
        )
        return
    }

    val currentPreviewId = previewClipId
    if (currentPreviewId != null) {
        PreviewScreen(
            clipId = currentPreviewId,
            clipRepository = app.clipRepository,
            onDone = { previewClipId = null }
        )
        return
    }

    val friendProfile = openedFriendProfile
    if (friendProfile != null) {
        ProfileScreen(
            friend = friendProfile,
            socialRepository = app.socialRepository,
            authRepository = app.authRepository,
            preferences = app.preferences,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onBack = { openedFriendProfile = null },
            onNicknameChanged = { newNick ->
                val updated = friendProfile.copy(nickname = newNick)
                openedFriendProfile = updated
                if (openedFriendChat?.friendId == updated.friendId) {
                    openedFriendChat = updated
                }
            }
        )
        return
    }

    if (openedFriendChat != null || openedMyVlogs) {
        ChatCalendarScreen(
            friend = openedFriendChat,
            socialRepository = app.socialRepository,
            authRepository = app.authRepository,
            onBack = {
                openedFriendChat = null
                openedMyVlogs = false
            },
            onOpenFriendProfile = { f ->
                openedFriendProfile = f
            },
            onFriendRemoved = {
                openedFriendChat = null
                openedMyVlogs = false
            }
        )
        return
    }

    val showBottomBar = !isRecording
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = requestedTab.ordinal,
        pageCount = { MainTab.entries.size }
    )

    LaunchedEffect(requestedTab) {
        if (pagerState.currentPage != requestedTab.ordinal) {
            pagerState.animateScrollToPage(requestedTab.ordinal)
        }
    }

    val currentTab = MainTab.entries[pagerState.currentPage]

    Scaffold(
        containerColor = UsloopColors.Paper,
        bottomBar = {
            if (showBottomBar) {
                UsloopBottomBar(
                    selectedTab = currentTab,
                    onSelectTab = { tab ->
                        scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                    }
                )
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 3,
            userScrollEnabled = !isRecording,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
        ) { page ->
            when (MainTab.entries[page]) {
                MainTab.CAMERA -> CameraScreen(
                    clipRepository = app.clipRepository,
                    preferences = app.preferences,
                    onRecordingChanged = { isRecording = it },
                    onClipRecorded = { clipId ->
                        isRecording = false
                        previewClipId = clipId
                    }
                )
                MainTab.TODAY -> TodayScreen(
                    clipRepository = app.clipRepository,
                    vlogDao = app.database.vlogDao(),
                    socialRepository = app.socialRepository,
                    onGoToCamera = { scope.launch { pagerState.animateScrollToPage(MainTab.CAMERA.ordinal) } },
                    onGoToFriends = { scope.launch { pagerState.animateScrollToPage(MainTab.FRIENDS.ordinal) } }
                )
                MainTab.FRIENDS -> FriendsScreen(
                    socialRepository = app.socialRepository,
                    authRepository = app.authRepository,
                    preferences = app.preferences,
                    onOpenFriendChat = { openedFriendChat = it },
                    onOpenMyVlogs = { openedMyVlogs = true },
                    onRemindersChanged = {
                        app.applicationScope.launch {
                            val last = app.clipRepository.getLastSavedClipTime()
                            ReminderScheduler.rescheduleAll(context, last)
                        }
                    },
                    onLoggedOut = {
                        forceLoggedIn = false
                        openedFriendChat = null
                        openedFriendProfile = null
                        openedMyVlogs = false
                        scope.launch { pagerState.scrollToPage(MainTab.CAMERA.ordinal) }
                    }
                )
                MainTab.ME -> ProfileScreen(
                    friend = null,
                    socialRepository = app.socialRepository,
                    authRepository = app.authRepository,
                    preferences = app.preferences,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme
                )
            }
        }
    }
}

@Composable
private fun UsloopBottomBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(UsloopColors.Paper)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 2.dp, color = UsloopColors.Ink)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val bg = if (selected) UsloopColors.Peach else UsloopColors.Paper
                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
                        .clip(HandDrawnChipShape)
                        .background(bg, HandDrawnChipShape)
                        .then(
                            if (selected) {
                                Modifier.border(2.dp, UsloopColors.Ink, HandDrawnChipShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val fg = if (selected) UsloopColors.OnPastel else UsloopColors.Ink
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg
                    )
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.usloop_logo),
            contentDescription = "USLOOP",
            modifier = Modifier.size(120.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(text = "USLOOP", style = MaterialTheme.typography.displayLarge)
    }
}
