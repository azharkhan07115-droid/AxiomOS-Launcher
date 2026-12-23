package com.axiomos.launcher.ui.settings

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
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
import com.axiomos.launcher.ui.theme.GlassToggleSwitch
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import java.util.Locale

private enum class SettingsTab { DEVICE, GLASS, DISPLAY, ABOUT }

/**
 * FULL iOS 27-Style *DEVICE* Settings App (AxiomOS Settings).
 * Covers real Android Device settings (Wi-Fi, Bluetooth, Mobile Network, Hotspot,
 * Notifications, Sounds, Focus, General/About Device, Display & Brightness, Battery,
 * Storage, Accessibility, Privacy & Security, Apps & Default Home) PLUS the
 * dedicated iOS 27 Liquid Glass Intensity Slider & 3D Anime Wallpaper controls!
 */
@Composable
fun SettingsScreen(
    prefs: AxiomPrefs,
    telemetry: DeviceTelemetry,
    glassState: LiquidGlassState,
    onIntensityChange: (Float) -> Unit,
    onIconStyleChange: (IconStyle) -> Unit,
    onSwipeLayoutChange: (SwipeGestureLayout) -> Unit,
    onWallpaperModeChange: (WallpaperMode) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onReduceTransparencyChange: (Boolean) -> Unit,
    onIncreaseContrastChange: (Boolean) -> Unit,
    onBatteryAutoFrostChange: (Boolean) -> Unit,
    onGyroParallaxChange: (Boolean) -> Unit,
    onIos26GlossChange: (Boolean) -> Unit,
    onPerfHudChange: (Boolean) -> Unit,
    onExportBackup: () -> String,
    onOpenSpotlight: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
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

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Uniform iOS 27 Scroll-Edge Top Navigation Bar
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp).clickable {
                        if (activeTab != SettingsTab.DEVICE) activeTab = SettingsTab.DEVICE else onClose()
                    },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(16.dp).padding(start = 3.dp))
                    }
                }
                Text(pageTitle, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(36.dp))
            }

            if (activeTab == SettingsTab.DEVICE) {
                LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                                cursorBrush = SolidColor(Color(0xFF64D2FF)),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (activeTab) {
                    SettingsTab.DEVICE -> {
                        // Real Device Hero Banner
                        item {
                            LiquidGlassSurface(
                                state = glassState,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth().clickable { activeTab = SettingsTab.ABOUT },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                            .background(Brush.linearGradient(listOf(Color(0xFF4ADEDE), Color(0xFF4E65FF), Color(0xFFD65DB1)))),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Settings, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${telemetry.manufacturer} ${telemetry.model}".trim().ifBlank { "Android Device" }, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Android ${telemetry.androidVersion} (API ${telemetry.apiLevel}) • AxiomOS", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.55f))
                                }
                            }
                        }

                        // Connectivity Section (Real Android Device Settings)
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Airplane Mode", Icons.Rounded.AirplanemodeActive, Color(0xFFFF9F0A), if (telemetry.airplaneMode) "On" else "Off") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Wi-Fi", Icons.Rounded.Wifi, Color(0xFF0A84FF), telemetry.wifiLabel) {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_WIFI_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Bluetooth", Icons.Rounded.Bluetooth, Color(0xFF0A84FF), if (telemetry.bluetoothEnabled) "On" else "Off") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Mobile Network", Icons.Rounded.CellTower, Color(0xFF30D158), if (telemetry.cellularConnected) "Active" else "Off") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_DATA_ROAMING_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Personal Hotspot", Icons.Rounded.WifiTethering, Color(0xFF30D158), "") {
                                    DeviceController.openNfcOrHotspot(context)
                                }
                            }
                        }

                        // Alerts & Audio Section
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Notifications", Icons.Rounded.Notifications, Color(0xFFFF453A), if (telemetry.hasNotificationAccess) "Active" else "Setup") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Sounds & Haptics", Icons.AutoMirrored.Rounded.VolumeUp, Color(0xFFFF375F), "${telemetry.volumePercent}%") {
                                    DeviceController.openVolumePanel(context)
                                }
                                GroupDivider()
                                DeviceSettingRow("Focus / Do Not Disturb", Icons.Rounded.Bedtime, Color(0xFF5E5CE6), if (telemetry.dndEnabled) "On" else "Off") {
                                    DeviceController.openDndSettings(context)
                                }
                            }
                        }

                        // Device Core Section (Real Android Hardware Settings)
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("General & About Device", Icons.Rounded.Info, Color(0xFF8E8E93), "API ${telemetry.apiLevel}") {
                                    activeTab = SettingsTab.ABOUT
                                }
                                GroupDivider()
                                DeviceSettingRow("Display, Brightness & Wallpaper", Icons.Rounded.WbSunny, Color(0xFF0A84FF), "${telemetry.brightnessPercent}%") {
                                    activeTab = SettingsTab.DISPLAY
                                }
                                GroupDivider()
                                DeviceSettingRow("Liquid Glass & AxiomOS", Icons.Rounded.AutoAwesome, Color(0xFFBF5AF2), intensityLabel(prefs.glassIntensity)) {
                                    activeTab = SettingsTab.GLASS
                                }
                                GroupDivider()
                                DeviceSettingRow("Battery", Icons.Rounded.BatteryChargingFull, Color(0xFF30D158), "${telemetry.batteryPercent}%") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Storage", Icons.Rounded.Storage, Color(0xFF64D2FF), String.format(Locale.US, "%.0f / %.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb)) {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Accessibility", Icons.Rounded.AccessibilityNew, Color(0xFF0A84FF), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Privacy & Security", Icons.Rounded.Security, Color(0xFF0A84FF), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_PRIVACY_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Apps & Default Home", Icons.Rounded.Apps, Color(0xFFFF9F0A), if (telemetry.isDefaultLauncher) "AxiomOS" else "Set") {
                                    DeviceController.requestDefaultLauncher(context)
                                }
                                GroupDivider()
                                DeviceSettingRow("Open Full Android Settings", Icons.Rounded.Settings, Color(0xFF8E8E93), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_SETTINGS)
                                }
                            }
                        }
                    }

                    SettingsTab.GLASS -> {
                        // Live Preview Card (matches iOS 27 mockup!)
                        item {
                            LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LiquidGlassSurface(state = glassState, shape = CircleShape) {
                                        Text(
                                            text = "LiquidGlass 27 • ${intensityLabel(prefs.glassIntensity)}",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                        )
                                    }
                                    Text("frost 6 • refraction 0.7 • depth 30 • darkened rim", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                }
                            }
                        }
                        // Signature iOS 27 Continuous Intensity Slider
                        item {
                            SettingsGroupCard(glassState) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Intensity", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Slider(
                                        value = prefs.glassIntensity,
                                        onValueChange = onIntensityChange,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White.copy(alpha = 0.85f),
                                            inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                                        ),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Clear", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                                        Text("Default", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                                        Text("Tinted", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        // Icon Mode & Swipe Layout
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Icon Style", Icons.Rounded.Palette, Color(0xFFBF5AF2), prefs.iconStyle.label) {
                                    val next = IconStyle.entries[(prefs.iconStyle.ordinal + 1) % IconStyle.entries.size]
                                    onIconStyleChange(next)
                                }
                                GroupDivider()
                                DeviceSettingRow("Top-Edge Swipe Gestures", Icons.Rounded.Home, Color(0xFF0A84FF), prefs.swipeLayout.label) {
                                    val next = if (prefs.swipeLayout == SwipeGestureLayout.IOS_27) SwipeGestureLayout.CLASSIC else SwipeGestureLayout.IOS_27
                                    onSwipeLayoutChange(next)
                                }
                                GroupDivider()
                                DeviceSettingRow("Backup Preset (Rust CRC32)", Icons.Rounded.CloudUpload, Color(0xFF30D158), "Copy") {
                                    val code = onExportBackup()
                                    clipboard.setText(AnnotatedString(code))
                                    Toast.makeText(context, "AxiomOS preset copied!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        // Accessibility & Engine Toggles
                        item {
                            SettingsGroupCard(glassState) {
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
                    }

                    SettingsTab.DISPLAY -> {
                        item {
                            SettingsGroupCard(glassState) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Brightness", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("$brightness%", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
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
                                        Text("$volume%", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                                    }
                                    Slider(
                                        value = volume / 100f,
                                        onValueChange = {
                                            volume = (it * 100).toInt()
                                            DeviceController.setMediaVolumePercent(context, volume)
                                        },
                                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF0A84FF)),
                                    )
                                }
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Default 3D Anime GIF Wallpaper", Icons.Rounded.Wallpaper, Color(0xFFFF6D9F), if (prefs.wallpaperMode == WallpaperMode.ANIME_3D_GIF) "Active" else "Use") {
                                    onWallpaperModeChange(WallpaperMode.ANIME_3D_GIF)
                                }
                                GroupDivider()
                                DeviceSettingRow("Choose Custom GIF / Photo", Icons.Rounded.Wallpaper, Color(0xFFBF5AF2), if (prefs.wallpaperMode == WallpaperMode.CUSTOM_URI) "Active" else "Pick") {
                                    onPickCustomWallpaper()
                                }
                                GroupDivider()
                                DeviceSettingRow("Use Android System Wallpaper", Icons.Rounded.Wallpaper, Color(0xFF64D2FF), if (prefs.wallpaperMode == WallpaperMode.SYSTEM) "Active" else "Use") {
                                    onWallpaperModeChange(WallpaperMode.SYSTEM)
                                }
                                GroupDivider()
                                DeviceSettingRow("System Display Settings", Icons.Rounded.WbSunny, Color(0xFF0A84FF), "") {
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
                                InfoValueRow("Storage", String.format(Locale.US, "%.1f / %.1f GB", telemetry.storageUsedGb, telemetry.storageTotalGb))
                                GroupDivider()
                                InfoValueRow("Display", "${telemetry.screenResolution} @ ${telemetry.refreshRateHz} Hz")
                                GroupDivider()
                                InfoValueRow("Battery", "${telemetry.batteryPercent}% • ${telemetry.batteryTempC}°C")
                                GroupDivider()
                                InfoValueRow("Native Core", AxiomRustBridge.version())
                                GroupDivider()
                                InfoValueRow("16 KB Alignment", if (AxiomRustBridge.is16KbAlignedReady()) "Verified" else "Ready")
                            }
                        }
                        item {
                            SettingsGroupCard(glassState) {
                                DeviceSettingRow("Open System About Phone", Icons.Rounded.Info, Color(0xFF8E8E93), "") {
                                    DeviceController.openSettingsAction(context, Settings.ACTION_DEVICE_INFO_SETTINGS)
                                }
                                GroupDivider()
                                DeviceSettingRow("Software Updates", Icons.Rounded.Settings, Color(0xFF0A84FF), "") {
                                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Floating iOS 27 Capsule Tab Bar + Trailing Prominent Search Circle
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.weight(1f)) {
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
                modifier = Modifier.size(44.dp).clickable(onClick = onOpenSpotlight),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(glassState: LiquidGlassState, content: @Composable () -> Unit) {
    LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.10f), modifier = Modifier.padding(start = 52.dp))
}

@Composable
private fun DeviceSettingRow(
    title: String,
    icon: ImageVector,
    badgeColor: Color,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        }
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(value, color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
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
        Text(value, color = Color.White.copy(alpha = 0.68f), fontSize = 13.sp)
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.20f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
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
