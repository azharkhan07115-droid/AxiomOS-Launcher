package com.axiomos.launcher.ui.controlcenter

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axiomos.launcher.data.DeviceTelemetry
import com.axiomos.launcher.data.MediaPlaybackState
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.theme.GlassHaptics
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface

/**
 * Ultra-clean symmetrical 4-column iOS 27 Control Center (ZERO orphan icons!).
 * Real connectivity panels, real torch, real brightness/volume vertical glass sliders,
 * and real MediaSession transport controls.
 */
@Composable
fun ControlCenterScreen(
    telemetry: DeviceTelemetry,
    mediaState: MediaPlaybackState,
    glassState: LiquidGlassState,
    onRefreshTelemetry: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var localBrightness by remember(telemetry.brightnessPercent) { mutableIntStateOf(telemetry.brightnessPercent) }
    var localVolume by remember(telemetry.volumePercent) { mutableIntStateOf(telemetry.volumePercent) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClick = onClose)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Top + and Power circular glass actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp).clickable {
                        GlassHaptics.tick(view)
                        onOpenSettings()
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Customize", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp).clickable {
                        GlassHaptics.tick(view)
                        DeviceController.openSettingsAction(context, Settings.ACTION_SETTINGS)
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "System", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Row 1–2: 2x2 Connectivity Pod + 2x2 Now Playing Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.weight(1f).aspectRatio(1f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ConnectivityCircle(Icons.Rounded.AirplanemodeActive, telemetry.airplaneMode, Color(0xFFFF9F0A)) {
                                DeviceController.openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                            }
                            ConnectivityCircle(Icons.Rounded.CellTower, telemetry.cellularConnected, Color(0xFF30D158)) {
                                DeviceController.openInternetPanel(context)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ConnectivityCircle(Icons.Rounded.Wifi, telemetry.wifiEnabled, Color(0xFF0A84FF)) {
                                DeviceController.openWifiPanel(context)
                            }
                            ConnectivityCircle(Icons.Rounded.Bluetooth, telemetry.bluetoothEnabled, Color(0xFF0A84FF)) {
                                DeviceController.openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                            }
                        }
                    }
                }

                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.weight(1f).aspectRatio(1f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (mediaState.artBitmap != null) {
                                Image(
                                    bitmap = mediaState.artBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.verticalGradient(listOf(Color(0xFFFF7A33), Color(0xFFFFB347), Color(0xFF1A2F58)))),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mediaState.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(mediaState.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onMediaPrev, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
                            }
                            IconButton(onClick = onMediaPlayPause, modifier = Modifier.size(36.dp)) {
                                Icon(if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            IconButton(onClick = onMediaNext, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Row 3–4: Rotate/Cast + DND Pill  |  Vertical Brightness & Volume Glass Sliders
            Row(
                modifier = Modifier.fillMaxWidth().height(152.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        CircleQuickTile(glassState, Icons.Rounded.ScreenLockRotation, false, Color(0xFFFF453A), Modifier.weight(1f).fillMaxHeight()) {
                            DeviceController.openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS)
                        }
                        CircleQuickTile(glassState, Icons.Rounded.Cast, false, Color.White, Modifier.weight(1f).fillMaxHeight()) {
                            DeviceController.openSettingsAction(context, Settings.ACTION_CAST_SETTINGS)
                        }
                    }
                    LiquidGlassSurface(
                        state = glassState,
                        shape = CircleShape,
                        tintOverride = if (telemetry.dndEnabled) Color(0xFF5E5CE6) else glassState.dominantTint,
                        modifier = Modifier.fillMaxWidth().weight(1f).clickable {
                            GlassHaptics.tick(view)
                            DeviceController.openDndSettings(context)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Bedtime, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Text("Do Not\nDisturb", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp)
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    VerticalGlassSlider(
                        valuePercent = localBrightness,
                        icon = Icons.Rounded.WbSunny,
                        glassState = glassState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onValueChange = { pct ->
                            localBrightness = pct
                            DeviceController.setBrightnessPercent(context, pct)
                        },
                    )
                    VerticalGlassSlider(
                        valuePercent = localVolume,
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        glassState = glassState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onValueChange = { pct ->
                            localVolume = pct
                            DeviceController.setMediaVolumePercent(context, pct)
                        },
                    )
                }
            }

            // Row 5: EXACTLY 4 Symmetrical Circular Glass Toggles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CircleQuickTile(glassState, Icons.Rounded.FlashlightOn, telemetry.torchEnabled, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.toggleTorch(context)
                    onRefreshTelemetry()
                }
                CircleQuickTile(glassState, Icons.Rounded.Timer, false, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_TIMERS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                CircleQuickTile(glassState, Icons.Rounded.Calculate, false, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    runCatching {
                        val calc = android.content.Intent.makeMainSelectorActivity(
                            android.content.Intent.ACTION_MAIN,
                            android.content.Intent.CATEGORY_APP_CALCULATOR,
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(calc)
                    }
                }
                CircleQuickTile(glassState, Icons.Rounded.PhotoCamera, false, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.launchCamera(context)
                }
            }

            // Row 6: EXACTLY 4 Symmetrical Circular Glass Toggles (ZERO orphans!)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CircleQuickTile(glassState, Icons.Rounded.Contrast, telemetry.darkMode, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS)
                }
                CircleQuickTile(glassState, Icons.Rounded.BatterySaver, false, Color(0xFF34D36E), Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.openSettingsAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
                }
                CircleQuickTile(glassState, Icons.Rounded.FiberManualRecord, false, Color(0xFFFF453A), Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.openSettingsAction(context, Settings.ACTION_CAST_SETTINGS)
                }
                CircleQuickTile(glassState, Icons.Rounded.WifiTethering, false, Color.White, Modifier.weight(1f).aspectRatio(1f)) {
                    DeviceController.openNfcOrHotspot(context)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ConnectivityCircle(
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(if (active) activeColor else Color.White.copy(alpha = 0.16f))
            .clickable {
                GlassHaptics.tick(view)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun CircleQuickTile(
    glassState: LiquidGlassState,
    icon: ImageVector,
    active: Boolean,
    activeTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    LiquidGlassSurface(
        state = glassState,
        shape = CircleShape,
        tintOverride = if (active) Color.White else glassState.dominantTint,
        extraAlpha = if (active) 0.72f else 0f,
        modifier = modifier.clickable {
            GlassHaptics.toggle(view, !active)
            onClick()
        },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (active) Color(0xFF0B162C) else activeTint.copy(alpha = 0.96f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun VerticalGlassSlider(
    valuePercent: Int,
    icon: ImageVector,
    glassState: LiquidGlassState,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit,
) {
    val fillFrac = (valuePercent / 100f).coerceIn(0.05f, 1f)
    LiquidGlassSurface(
        state = glassState,
        shape = RoundedCornerShape(28.dp),
        modifier = modifier.pointerInput(Unit) {
            detectVerticalDragGestures { change, _ ->
                change.consume()
                val frac = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                onValueChange((frac * 100).toInt())
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(fillFrac)
                    .background(Color.White.copy(alpha = 0.92f)),
            )
            Icon(
                icon,
                contentDescription = null,
                tint = if (fillFrac > 0.25f) Color(0xFF1F2B3F) else Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).size(26.dp),
            )
        }
    }
}
