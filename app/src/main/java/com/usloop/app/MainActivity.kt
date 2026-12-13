package com.usloop.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.usloop.app.ui.screens.CameraScreen
import com.usloop.app.ui.screens.LoginScreen
import com.usloop.app.ui.screens.PermissionsGateScreen
import com.usloop.app.ui.screens.PreviewScreen
import com.usloop.app.ui.screens.TodayScreen
import com.usloop.app.ui.screens.readPermissionState
import com.usloop.app.ui.theme.HandDrawnChipShape
import com.usloop.app.ui.theme.TinyCameraDoodle
import com.usloop.app.ui.theme.UsloopColors
import com.usloop.app.ui.theme.UsloopTheme
import io.github.jan.supabase.auth.status.SessionStatus

enum class MainTab(val label: String, val icon: ImageVector) {
    CAMERA("Camera", Icons.Outlined.Videocam),
    TODAY("Today", Icons.Outlined.Movie),
    FRIENDS("Friends", Icons.Outlined.Group)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as UsloopApplication

        setContent {
            UsloopTheme {
                UsloopAppRoot(app = app)
            }
        }
    }
}

@Composable
fun UsloopAppRoot(app: UsloopApplication) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sessionStatus by app.authRepository.sessionStatus
        .collectAsStateWithLifecycle(initialValue = SessionStatus.Initializing)
    var forceLoggedIn by remember { mutableStateOf(false) }

    var permissionsReady by remember {
        mutableStateOf(readPermissionState(context).requiredGranted)
    }
    var selectedTab by remember { mutableStateOf(MainTab.CAMERA) }
    var isRecording by remember { mutableStateOf(false) }
    var previewClipId by remember { mutableStateOf<String?>(null) }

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
            onDone = {
                previewClipId = null
            }
        )
        return
    }

    val showBottomBar = !isRecording

    Scaffold(
        containerColor = UsloopColors.Paper,
        bottomBar = {
            if (showBottomBar) {
                UsloopBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
        ) {
            when (selectedTab) {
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
                    onGoToCamera = { selectedTab = MainTab.CAMERA },
                    onShareVlog = {
                        Toast.makeText(
                            context,
                            "Sharing with friends is enabled once signed in.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                MainTab.FRIENDS -> SimplePlaceholderTab(
                    title = "Friends",
                    message = "Friends, chat and calendar are coming next."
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
                        .defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)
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
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = UsloopColors.Ink,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge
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

@Composable
private fun SimplePlaceholderTab(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TinyCameraDoodle()
        Spacer(Modifier.height(12.dp))
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = UsloopColors.InkSoft
        )
    }
}
