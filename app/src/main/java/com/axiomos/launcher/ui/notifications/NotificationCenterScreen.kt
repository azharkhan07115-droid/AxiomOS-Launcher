package com.axiomos.launcher.ui.notifications

import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axiomos.launcher.data.MediaPlaybackState
import com.axiomos.launcher.data.NotificationItem
import com.axiomos.launcher.system.AxiomNotificationListener
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.home.MediaCapsule27
import com.axiomos.launcher.ui.theme.GlassHaptics
import com.axiomos.launcher.ui.theme.HollowGlassClock27
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun NotificationCenterScreen(
    notifications: List<NotificationItem>,
    hasListenerAccess: Boolean,
    mediaState: MediaPlaybackState,
    glassState: LiquidGlassState,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val timeText = remember { LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm")) }
    val dateText = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(dateText, color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                HollowGlassClock27(timeText = timeText, glassState = glassState, fontSizeSp = 66f)
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notification Center", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp).clickable {
                        GlassHaptics.tick(view)
                        if (notifications.isNotEmpty()) AxiomNotificationListener.instance?.clearAll() else onClose()
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (!hasListenerAccess) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { DeviceController.openSettingsAction(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = Color(0xFF64D2FF), modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Live Notifications", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Tap to grant Notification Access for real grouped alerts and Media Controls.", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                        }
                    }
                }
            } else if (notifications.isEmpty()) {
                LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp), contentAlignment = Alignment.Center) {
                        Text("No Older Notifications", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(notifications, key = { it.key }) { n ->
                        LiquidGlassSurface(
                            state = glassState,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                AxiomNotificationListener.instance?.openNotification(n.key)
                                onClose()
                            },
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(n.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(formatAge(n.postTimeMs), color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
                                }
                                if (n.text.isNotBlank()) {
                                    Text(n.text, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(n.appName, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Live Activity + Flashlight/Camera corner buttons
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 12.dp)) {
            MediaCapsule27(
                mediaState = mediaState,
                glassState = glassState,
                onPrev = onMediaPrev,
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp).clickable {
                        GlassHaptics.tick(view)
                        DeviceController.toggleTorch(context)
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.FlashlightOn, contentDescription = "Flashlight", tint = Color.White)
                    }
                }
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp).clickable {
                        GlassHaptics.tick(view)
                        DeviceController.launchCamera(context)
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Camera", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun formatAge(postTimeMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - postTimeMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        else -> "${diffSec / 86400}d ago"
    }
}
