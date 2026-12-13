package com.usloop.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.usloop.app.R
import com.usloop.app.ui.theme.JournalCard
import com.usloop.app.ui.theme.JournalTextButton
import com.usloop.app.ui.theme.SquiggleUnderline
import com.usloop.app.ui.theme.UsloopColors

data class PermissionState(
    val cameraGranted: Boolean,
    val micGranted: Boolean,
    val notificationsGranted: Boolean
) {
    val requiredGranted: Boolean
        get() = cameraGranted && micGranted
}

fun readPermissionState(context: android.content.Context): PermissionState {
    val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    val mic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    return PermissionState(cameraGranted = cam, micGranted = mic, notificationsGranted = notif)
}

@Composable
fun PermissionsGateScreen(
    onAllGranted: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permState by remember { mutableStateOf(readPermissionState(context)) }
    var askedOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val updated = readPermissionState(context)
                permState = updated
                if (updated.requiredGranted && (updated.notificationsGranted || askedOnce)) {
                    onAllGranted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        askedOnce = true
        val updated = readPermissionState(context)
        permState = updated
        if (updated.requiredGranted) {
            onAllGranted()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UsloopColors.Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.usloop_logo),
            contentDescription = "USLOOP",
            modifier = Modifier.size(84.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Before we record",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(4.dp))
        SquiggleUnderline(modifier = Modifier.fillMaxWidth(0.45f).height(8.dp))
        Spacer(Modifier.height(20.dp))

        PermissionCardRow(
            icon = Icons.Outlined.Videocam,
            title = "Camera",
            reason = "Needed to record your short video clips.",
            granted = permState.cameraGranted
        )
        Spacer(Modifier.height(12.dp))
        PermissionCardRow(
            icon = Icons.Outlined.Mic,
            title = "Microphone",
            reason = "Needed to capture the real sound in your clips.",
            granted = permState.micGranted
        )
        Spacer(Modifier.height(12.dp))
        PermissionCardRow(
            icon = Icons.Outlined.Notifications,
            title = "Notifications",
            reason = "Used for hourly clip reminders and friend messages.",
            granted = permState.notificationsGranted
        )

        Spacer(Modifier.height(24.dp))

        JournalTextButton(
            text = "Allow permissions",
            onClick = { launcher.launch(permissionsToRequest) },
            modifier = Modifier.fillMaxWidth(),
            containerColor = UsloopColors.Peach
        )

        if (askedOnce && !permState.requiredGranted) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Camera and microphone are needed to record clips. Open settings if the prompt did not appear.",
                style = MaterialTheme.typography.bodyMedium,
                color = UsloopColors.InkSoft
            )
            Spacer(Modifier.height(10.dp))
            JournalTextButton(
                text = "Open settings",
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = UsloopColors.Butter
            )
        }
    }
}

@Composable
private fun PermissionCardRow(
    icon: ImageVector,
    title: String,
    reason: String,
    granted: Boolean
) {
    JournalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (granted) UsloopColors.Mint.copy(alpha = 0.35f) else UsloopColors.Paper
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Outlined.CheckCircle else icon,
                contentDescription = title,
                tint = UsloopColors.Ink,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = UsloopColors.InkSoft
                )
            }
        }
    }
}
