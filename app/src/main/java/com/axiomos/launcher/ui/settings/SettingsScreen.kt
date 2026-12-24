package com.axiomos.launcher.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axiomos.launcher.data.AxiomPrefs
import com.axiomos.launcher.data.DeviceTelemetry
import com.axiomos.launcher.data.IconStyle
import com.axiomos.launcher.data.SwipeGestureLayout
import com.axiomos.launcher.data.WallpaperMode
import com.axiomos.launcher.nativecore.AxiomRustBridge
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.theme.AxiomMachinedSettingsIcon
import com.axiomos.launcher.ui.theme.ContinuousSquircleShape
import com.axiomos.launcher.ui.theme.GlassToggleSwitch
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import com.axiomos.launcher.ui.theme.PremiumTextShadow
import java.util.Locale

private enum class SettingsTab { DEVICE, GLASS, DISPLAY, ABOUT }

private data class SearchableRow(
    val title: String,
    val icon: ImageVector,
    val badgeTop: Color,
    val badgeBottom: Color,
    val value: String,
    val group: Int,
    val onClick: () -> Unit,
)

private val BadgeSquircle = ContinuousSquircleShape(0.24f)

/**
 * FULL iOS 27-Style *DEVICE* Settings Hub — Ultra-Premium Anodized Optics:
 * - Machined dual-tone anodized squircle icon badges with top specular lips
 * - Real brushed-titanium `AxiomMachinedSettingsIcon` inside the hero card & Live Glass Preview
 * - Optical micro-grain inset grouped cards & crisp 0.5 dp hairline dividers
 */
@Composable
fun SettingsScreen(
    prefs: AxiomPrefs,
    telemetry: DeviceTelemetry,
    glassState: LiquidGlassState,
    onRequestDefaultHome: () -> Unit,
    onIntensityChange: (Float) -> Unit,
    onIconStyleChange: (IconStyle) -> Unit,
    onSwipeLayoutChange: (SwipeGestureLayout) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onWallpaperModeChange: (WallpaperMode) -> Unit,
    onAnimatedWallpaperChange: (Boolean) -> Unit,
    onLowRamLiteGlassChange: (Boolean) -> Unit,
    onShowCustomStatusBarChange: (Boolean) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onReduceTransparencyChange: (Boolean) -> Unit,
    onIncreaseContrastChange: (Boolean) -> Unit,
    onBatteryAutoFrostChange: (Boolean) -> Unit,
    onGyroParallaxChange: (Boolean) -> Unit,
    onIos26GlossChange: (Boolean) -> Unit,
    onPerfHudChange: (Boolean) -> Unit,
    onResetHomeLayout: () -> Unit,
    onUnhideAllApps: () -> Unit,
    onExportBackup: () -> String,
    onOpenSpotlight: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(SettingsTab.DEVICE) }
    var search by remember { mutableStateOf("") }
    var brightness by remember(telemetry.brightnessPercent) { mutableIntStateOf(telemetry.brightnessPercent) }
    var volume by remember(telemetry.volumePercent) { mutableIntStateOf(telemetry.volumePercent) }

    val pageTitle = when (activeTab) {
        SettingsTab.DEVICE -> "Settings"
        SettingsTab.GLASS -> "Liquid Glass"
        SettingsTab.DISPLAY -> "Display & Wallpaper"
        SettingsTab.ABOUT -> "About This Device"
    }

    val deviceRows = remember(telemetry, prefs) {
        listOf(
            SearchableRow("Airplane Mode", Icons.Rounded.AirplanemodeActive, Color(0xFFFFB340), Color(0xFFEA7A00), if (telemetry.airplaneMode) "On" else "Off", 0) {
                DeviceController.openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            },
            SearchableRow("Wi-Fi", Icons.Rounded.Wifi, Color(0xFF42A5FF), Color(0xFF006AFF), telemetry.wifiLabel, 0) {
                DeviceController.openSettingsAction(context, Settings.ACTION_WIFI_SETTINGS)
            },
            SearchableRow("Bluetooth", Icons.Rounded.Bluetooth, Color(0xFF53A8FF), Color(0xFF0062E3), if (telemetry.bluetoothEnabled) "On" else "Off", 0) {
                DeviceController.openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS)
            },
            SearchableRow("Mobile Network", Icons.Rounded.CellTower, Color(0xFF4BE37A), Color(0xFF15A843), if (telemetry.cellularConnected) "Active" else "Off", 0) {
                DeviceController.openSettingsAction(context, Settings.ACTION_DATA_ROAMING_SETTINGS)
            },
            SearchableRow("Personal Hotspot", Icons.Rounded.WifiTethering, Color(0xFF4BE37A), Color(0xFF16A34A), "", 0) {
                DeviceController.openNfcOrHotspot(context)
            },
            SearchableRow("Notifications", Icons.Rounded.Notifications, Color(0xFFFF6860), Color(0xFFE02B20), if (telemetry.hasNotificationAccess) "Active" else "Setup", 1) {
                DeviceController.openSettingsAction(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            },
            SearchableRow("Sounds & Haptics", Icons.AutoMirrored.Rounded.VolumeUp, Color(0xFFFF5E84), Color(0xFFD61E48), "${telemetry.volumePercent}%", 1) {
                DeviceController.openVolumePanel(context)
            },
            SearchableRow("Focus / Do Not Disturb", Icons.Rounded.Bedtime, Color(0xFF817EFF), Color(0xFF4A47CC), if (telemetry.dndEnabled) "On" else "Off", 1) {
                DeviceController.openDndSettings(context)
            },
            SearchableRow("General & About Device", Icons.Rounded.Info, Color(0xFFA9B1C2), Color(0xFF636B7C), "API ${telemetry.apiLevel}", 2) {
                activeTab = SettingsTab.ABOUT
            },
            SearchableRow("Display, Brightness & Wallpaper", Icons.Rounded.WbSunny, Color(0xFF42A5FF), Color(0xFF006AFF), "${telemetry.brightnessPercent}%", 2) {
                activeTab = SettingsTab.DISPLAY
            },
            SearchableRow("Liquid Glass & Performance", Icons.Rounded.AutoAwesome, Color(0xFFD678FF), Color(0xFF8E2DE2), if (glassState.lowRamMode) "Lite" else intensityLabel(prefs.glassIntensity), 2) {
                activeTab = SettingsTab.GLASS
            },
            SearchableRow("Battery", Icons.Rounded.BatteryChargingFull, Color(0xFF4BE37A), Color(0xFF16A34A), "${telemetry.batteryPercent}%", 2) {
                DeviceController.openSettingsAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
            },
            SearchableRow("Storage", Icons.Rounded.Storage, Color(0xFF75DEFF), Color(0xFF0B9CE0), String.format(Locale.US, "%.0f / %.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb), 2) {
                DeviceController.openSettingsAction(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
            },
            SearchableRow("Accessibility", Icons.Rounded.AccessibilityNew, Color(0xFF4CA8FF), Color(0xFF0062E3), "", 2) {
                DeviceController.openSettingsAction(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            },
            SearchableRow("Privacy & Security", Icons.Rounded.Security, Color(0xFF4CA8FF), Color(0xFF0062E3), "", 2) {
                DeviceController.openSettingsAction(context, Settings.ACTION_PRIVACY_SETTINGS)
            },
            SearchableRow("Default Home Launcher", Icons.Rounded.Home, Color(0xFFFFB340), Color(0xFFEA7A00), if (telemetry.isDefaultLauncher) "AxiomOS" else "Set", 2) {
                onRequestDefaultHome()
            },
            SearchableRow("Open Full Android Settings", Icons.Rounded.Settings, Color(0xFF9EA6B8), Color(0xFF5A6272), "", 2) {
                DeviceController.openSettingsAction(context, Settings.ACTION_SETTINGS)
            },
        )
    }

    val filteredGroups = remember(deviceRows, search) {
        val q = search.trim().lowercase()
        val matching = if (q.isEmpty()) deviceRows else deviceRows.filter { it.title.lowercase().contains(q) }
        matching.groupBy { it.group }.toSortedMap()
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    extraAlpha = 0.04f,
                    modifier = Modifier.size(36.dp).clickable {
                        if (activeTab != SettingsTab.DEVICE) activeTab = SettingsTab.DEVICE else onClose()
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(15.dp).padding(start = 3.dp))
                    }
                }
                Text(
                    pageTitle,
                    style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, shadow = PremiumTextShadow),
                )
                Spacer(Modifier.size(36.dp))
            }

            if (activeTab == SettingsTab.DEVICE) {
                LiquidGlassSurface(state = glassState, shape = CircleShape, extraAlpha = 0.03f, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                        Box(Modifier.weight(1f)) {
                            if (search.isEmpty()) Text("Search Settings", color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp)
                            BasicTextField(
                                value = search,
                                onValueChange = { search = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                cursorBrush = SolidColor(Color(0xFF7CC8FF)),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (activeTab) {
                    SettingsTab.DEVICE -> {
                        if (search.isBlank()) {
                            item {
                                LiquidGlassSurface(
                                    state = glassState,
                                    shape = RoundedCornerShape(24.dp),
                                    showGrain = true,
                                    modifier = Modifier.fillMaxWidth().clickable { activeTab = SettingsTab.ABOUT },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(ContinuousSquircleShape(0.24f))
                                                .border(0.6.dp, Color.White.copy(alpha = 0.30f), ContinuousSquircleShape(0.24f)),
                                        ) {
                                            AxiomMachinedSettingsIcon()
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${telemetry.manufacturer} ${telemetry.model}".trim().ifBlank { "Android Device" },
                                                color = Color.White,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.2).sp,
                                            )
                                            Text(
                                                "Android ${telemetry.androidVersion}  ·  ${String.format(Locale.US, "%.1f GB RAM", telemetry.ramTotalGb)}",
                                                color = Color.White.copy(alpha = 0.65f),
                                                fontSize = 12.sp,
                                            )
                                        }
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.50f))
                                    }
                                }
                            }

                            if (!telemetry.isDefaultLauncher) {
                                item {
                                    LiquidGlassSurface(
                                        state = glassState,
                                        shape = RoundedCornerShape(22.dp),
                                        tintOverride = Color(0xFF143E86),
                                        extraAlpha = 0.28f,
                                        showGrain = true,
                                        modifier = Modifier.fillMaxWidth().clickable(onClick = onRequestDefaultHome),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(BadgeSquircle)
                                                    .background(Brush.verticalGradient(listOf(Color(0xFF53A8FF), Color(0xFF0A6BFF)))),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Home, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text("Set AxiomOS as Default Home", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                                Text("One-tap replacement for your stock launcher", color = Color.White.copy(alpha = 0.78f), fontSize = 11.5.sp)
                                            }
                                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.85f))
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredGroups.isEmpty()) {
                            item {
                                SettingsGroupCard(glassState) {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        Text("No settings match \"$search\"", color = Color.White.copy(alpha = 0.68f), fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            filteredGroups.forEach { (_, rows) ->
                                item {
                                    SettingsGroupCard(glassState) {
                                        rows.forEachIndexed { idx, r ->
                                            DeviceSettingRow(r.title, r.icon, r.badgeTop, r.badgeBottom, r.value, r.onClick)
                                            if (idx < rows.lastIndex) GroupDivider()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsTab.GLASS -> {
                        // Museum-grade Live Optical Preview Card reacting live to Intensity slider
                        item {
                            LiquidGlassSurface(
                                state = glassState,
                                shape = RoundedCornerShape(26.dp),
                                showGrain = true,
                                showShadow = !glassState.effectiveLite,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(46.dp).clip(ContinuousSquircleShape(0.228f))) {
                                            AxiomMachinedSettingsIcon(
                                                darkMode = prefs.iconStyle == IconStyle.DARK,
                                                clearGlass = prefs.iconStyle == IconStyle.CLEAR,
                                            )
                                        }
                                        LiquidGlassSurface(state = glassState, shape = CircleShape, extraAlpha = 0.06f) {
                                            Text(
                                                text = if (glassState.lowRamMode) "Lite-Glass (4 GB)" else intensityLabel(prefs.glassIntensity),
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        if (telemetry.isLowRamDevice) "≤ 4.5 GB RAM detected  ·  Optical 1/8-res frost active"
                                        else "Asymmetric caustics  ·  Micro-quartz grain  ·  Zero live blur pass",
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Optical Intensity", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Slider(
                                        value = prefs.glassIntensity,
                                        onValueChange = onIntensityChange,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White.copy(alpha = 0.90f),
                                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                        ),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Clear", color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                                        Text("Default", color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                                        Text("Tinted", color = Color.White.copy(alpha = 0.72f), fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                ToggleRow("Lite-Glass Mode (Best for 4 GB RAM)", glassState.lowRamMode, onLowRamLiteGlassChange)
                                GroupDivider()
                                ToggleRow("Show Custom Status Bar", prefs.showCustomStatusBar, onShowCustomStatusBarChange)
                                GroupDivider()
                                ToggleRow("Reduce Transparency", prefs.reduceTransparency, onReduceTransparencyChange)
                                GroupDivider()
                                ToggleRow("Increase Contrast", prefs.increaseContrast, onIncreaseContrastChange)
                                GroupDivider()
                                ToggleRow("Battery Auto-Frost", prefs.batteryAutoFrost, onBatteryAutoFrostChange)
                                GroupDivider()
                                ToggleRow("3D Gyro Parallax", prefs.gyroParallax, onGyroParallaxChange)
                                GroupDivider()
                                ToggleRow("iOS 26 Gloss Compare", prefs.useIos26GyroGloss, onIos26GlossChange)
                                GroupDivider()
                                ToggleRow("Performance HUD", prefs.showPerfHud, onPerfHudChange)
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Icon Style", Icons.Rounded.Palette, Color(0xFFD678FF), Color(0xFF8E2DE2), prefs.iconStyle.label) {
                                    val next = IconStyle.entries[(prefs.iconStyle.ordinal + 1) % IconStyle.entries.size]
                                    onIconStyleChange(next)
                                }
                                GroupDivider()
                                DeviceSettingRow("Home Grid Columns", Icons.Rounded.GridView, Color(0xFF75DEFF), Color(0xFF0B9CE0), "${prefs.gridColumns} cols") {
                                    onGridColumnsChange(if (prefs.gridColumns == 4) 5 else 4)
                                }
                                GroupDivider()
                                DeviceSettingRow("Top-Edge Swipe Gestures", Icons.Rounded.Speed, Color(0xFF42A5FF), Color(0xFF006AFF), prefs.swipeLayout.label) {
                                    val next = if (prefs.swipeLayout == SwipeGestureLayout.IOS_27) SwipeGestureLayout.CLASSIC else SwipeGestureLayout.IOS_27
                                    onSwipeLayoutChange(next)
                                }
                                if (prefs.hiddenPackages.isNotEmpty()) {
                                    GroupDivider()
                                    DeviceSettingRow("Restore Hidden Apps", Icons.Rounded.Visibility, Color(0xFFFFB340), Color(0xFFEA7A00), "${prefs.hiddenPackages.size}") {
                                        onUnhideAllApps()
                                        Toast.makeText(context, "Hidden apps restored!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                GroupDivider()
                                DeviceSettingRow("Reset Home Layout & Folders", Icons.Rounded.RestartAlt, Color(0xFFFF6860), Color(0xFFE02B20), "Reset") {
                                    onResetHomeLayout()
                                    Toast.makeText(context, "Home layout reset", Toast.LENGTH_SHORT).show()
                                }
                                GroupDivider()
                                DeviceSettingRow("Backup Preset (Rust CRC32)", Icons.Rounded.CloudUpload, Color(0xFF4BE37A), Color(0xFF16A34A), "Copy") {
                                    val code = onExportBackup()
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("AxiomOS Preset", code))
                                    Toast.makeText(context, "AxiomOS preset copied!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }

                    SettingsTab.DISPLAY -> {
                        item {
                            SettingsGroupCard(glassState) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Brightness", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("$brightness%", color = Color.White.copy(alpha = 0.68f), fontSize = 13.sp)
                                    }
                                    Slider(
                                        value = brightness / 100f,
                                        onValueChange = {
                                            brightness = (it * 100).toInt()
                                            DeviceController.setBrightnessPercent(context, brightness)
                                        },
                                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Media Volume", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("$volume%", color = Color.White.copy(alpha = 0.68f), fontSize = 13.sp)
                                    }
                                    Slider(
                                        value = volume / 100f,
                                        onValueChange = {
                                            volume = (it * 100).toInt()
                                            DeviceController.setMediaVolumePercent(context, volume)
                                        },
                                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF3EA0FF)),
                                    )
                                }
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Twilight Sanctuary Wallpaper", Icons.Rounded.Wallpaper, Color(0xFFFF88B5), Color(0xFFD63B7A), if (prefs.wallpaperMode == WallpaperMode.ANIME_3D_GIF) "Active" else "Use") {
                                    onWallpaperModeChange(WallpaperMode.ANIME_3D_GIF)
                                }
                                GroupDivider()
                                ToggleRow("Animated Shimmer GIF (uses more RAM)", prefs.animatedWallpaper, onAnimatedWallpaperChange)
                                GroupDivider()
                                DeviceSettingRow("Choose Custom GIF / Photo", Icons.Rounded.Wallpaper, Color(0xFFD678FF), Color(0xFF8E2DE2), if (prefs.wallpaperMode == WallpaperMode.CUSTOM_URI) "Active" else "Pick") {
                                    onPickCustomWallpaper()
                                }
                                GroupDivider()
                                DeviceSettingRow("Use Android System Wallpaper", Icons.Rounded.Wallpaper, Color(0xFF75DEFF), Color(0xFF0B9CE0), if (prefs.wallpaperMode == WallpaperMode.SYSTEM) "Active" else "Use") {
                                    onWallpaperModeChange(WallpaperMode.SYSTEM)
                                }
                                GroupDivider()
                                DeviceSettingRow("System Display Settings", Icons.Rounded.WbSunny, Color(0xFF42A5FF), Color(0xFF006AFF), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_DISPLAY_SETTINGS)
                                }
                            }
                        }
                    }

                    SettingsTab.ABOUT -> {
                        item {
                            SettingsGroupCard(glassState) {
                                InfoValueRow("Device Name", "${telemetry.manufacturer} ${telemetry.model}".trim())
                                GroupDivider()
                                InfoValueRow("Android Version", "${telemetry.androidVersion} (API ${telemetry.apiLevel})")
                                GroupDivider()
                                InfoValueRow("Security Patch", telemetry.securityPatch)
                                GroupDivider()
                                InfoValueRow("Memory (RAM)", String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb))
                                GroupDivider()
                                InfoValueRow("Performance Tier", if (telemetry.isLowRamDevice) "Lite-Glass (≤ 4.5 GB)" else "Full Optical")
                                GroupDivider()
                                InfoValueRow("Storage", String.format(Locale.US, "%.1f / %.1f GB", telemetry.storageUsedGb, telemetry.storageTotalGb))
                                GroupDivider()
                                InfoValueRow("Display", "${telemetry.screenResolution} @ ${telemetry.refreshRateHz} Hz")
                                GroupDivider()
                                InfoValueRow("Battery", "${telemetry.batteryPercent}%  ·  ${telemetry.batteryTempC}°C")
                                GroupDivider()
                                InfoValueRow("Launcher Version", "AxiomOS 3.0.0")
                                GroupDivider()
                                InfoValueRow("Native Core", AxiomRustBridge.version())
                                GroupDivider()
                                InfoValueRow("16 KB Alignment", if (AxiomRustBridge.is16KbAlignedReady()) "Verified" else "Ready")
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Open System About Phone", Icons.Rounded.Info, Color(0xFF9EA6B8), Color(0xFF5A6272), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_DEVICE_INFO_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Software Updates", Icons.Rounded.Settings, Color(0xFF42A5FF), Color(0xFF006AFF), "") {
                                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Floating Optical Capsule Tab Bar + Search Button
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassSurface(state = glassState, shape = CircleShape, showGrain = true, showShadow = true, modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                    TabChip("Device", activeTab == SettingsTab.DEVICE, Modifier.weight(1f)) { activeTab = SettingsTab.DEVICE }
                    TabChip("Glass", activeTab == SettingsTab.GLASS, Modifier.weight(1f)) { activeTab = SettingsTab.GLASS }
                    TabChip("Display", activeTab == SettingsTab.DISPLAY, Modifier.weight(1f)) { activeTab = SettingsTab.DISPLAY }
                    TabChip("About", activeTab == SettingsTab.ABOUT, Modifier.weight(1f)) { activeTab = SettingsTab.ABOUT }
                }
            }
            LiquidGlassSurface(
                state = glassState,
                shape = CircleShape,
                showShadow = true,
                modifier = Modifier.size(44.dp).clickable(onClick = onOpenSpotlight),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(glassState: LiquidGlassState, content: @Composable () -> Unit) {
    LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), showGrain = true, modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.11f), modifier = Modifier.padding(start = 54.dp))
}

@Composable
private fun DeviceSettingRow(
    title: String,
    icon: ImageVector,
    badgeTop: Color,
    badgeBottom: Color,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(BadgeSquircle)
                .background(Brush.verticalGradient(listOf(badgeTop, badgeBottom)))
                .border(0.6.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), Color.Transparent)), BadgeSquircle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.5.dp))
        }
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(value, color = Color.White.copy(alpha = 0.58f), fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.42f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 10.dp))
        GlassToggleSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun InfoValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(value, color = Color.White.copy(alpha = 0.66f), fontSize = 13.sp)
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                if (selected) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.14f)))
                else SolidColor(Color.Transparent),
            )
            .border(
                width = if (selected) 0.6.dp else 0.dp,
                color = if (selected) Color.White.copy(alpha = 0.30f) else Color.Transparent,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

private fun intensityLabel(v: Float): String = when {
    v < 0.25f -> "Ultra-Clear"
    v > 0.72f -> "Tinted"
    else -> "Default"
}
