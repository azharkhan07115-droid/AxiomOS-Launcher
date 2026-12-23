package com.axiomos.launcher.data

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

enum class IconStyle(val label: String) {
    DEFAULT("Layered Glass"),
    DARK("Dark Glass"),
    CLEAR("Clear Glass"),
    TINTED("Tinted Mono"),
}

enum class SwipeGestureLayout(val label: String) {
    IOS_27("iOS 27 (L/C/R)"),
    CLASSIC("Classic (L+C/R)"),
}

enum class WallpaperMode(val label: String) {
    ANIME_3D_GIF("3D Anime GIF"),
    CUSTOM_URI("Custom GIF / Photo"),
    SYSTEM("System Wallpaper"),
}

enum class OverlayScreen {
    NONE,
    NOTIFICATIONS,
    CONTROL_CENTER,
    SPOTLIGHT,
    APP_LIBRARY,
    SETTINGS,
}

@Immutable
data class AxiomPrefs(
    /** iOS 27 Continuous Slider: 0.0 (Ultra-Clear) -> 0.48 (Default) -> 1.0 (Fully Tinted) */
    val glassIntensity: Float = 0.48f,
    val iconStyle: IconStyle = IconStyle.DEFAULT,
    val swipeLayout: SwipeGestureLayout = SwipeGestureLayout.IOS_27,
    val wallpaperMode: WallpaperMode = WallpaperMode.ANIME_3D_GIF,
    val customWallpaperUri: String? = null,
    val animatedWallpaper: Boolean = false, // Static high-res WebP by default for zero-lag 4 GB RAM
    val lowRamLiteGlass: Boolean = false,   // Auto-enabled when totalMem <= 4.5 GB or isLowRamDevice
    val lowRamUserOverride: Boolean = false,
    val showCustomStatusBar: Boolean = false, // OFF by default: uses Android's real status bar
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val batteryAutoFrost: Boolean = true,
    val gyroParallax: Boolean = true,
    val showPerfHud: Boolean = false,
    val useIos26GyroGloss: Boolean = false,
    val gridColumns: Int = 4,
    val dockPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val weatherCity: String = "New Delhi",
    val dismissedHomeBanner: Boolean = false,
    val widgetIds: List<Int> = emptyList(),
)

@Immutable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: String,
    val isBuiltInSettings: Boolean = false,
    val badgeCount: Int = 0,
    val iconBitmap: Bitmap? = null,
) {
    val key: String get() = "$packageName/$activityName"
}

@Immutable
data class FolderEntry(
    val id: String,
    val title: String,
    val appKeys: List<String>,
)

@Immutable
sealed interface HomeItem {
    val id: String

    @Immutable
    data class AppSlot(val appKey: String) : HomeItem {
        override val id: String get() = "app:$appKey"
    }

    @Immutable
    data class FolderSlot(val folder: FolderEntry) : HomeItem {
        override val id: String get() = "folder:${folder.id}"
    }
}

@Immutable
data class HomeLayoutState(
    val pages: List<List<HomeItem>> = emptyList(),
    val dockKeys: List<String> = emptyList(),
)

@Immutable
data class NotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long,
    val groupKey: String,
    val isOngoing: Boolean = false,
)

@Immutable
data class MediaPlaybackState(
    val title: String = "Not Playing",
    val artist: String = "Axiom Media",
    val isPlaying: Boolean = false,
    val progress: Float = 0.0f,
    val artBitmap: Bitmap? = null,
    val isRealSession: Boolean = false,
)

@Immutable
data class WeatherState(
    val tempC: Int = 24,
    val condition: String = "Clear",
    val city: String = "New Delhi",
    val isLive: Boolean = false,
)

@Immutable
data class DeviceTelemetry(
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val apiLevel: Int = 31,
    val securityPatch: String = "",
    val batteryPercent: Int = 78,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 30.0f,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val isLowRamDevice: Boolean = false,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val wifiEnabled: Boolean = true,
    val wifiLabel: String = "Connected",
    val bluetoothEnabled: Boolean = true,
    val cellularConnected: Boolean = true,
    val airplaneMode: Boolean = false,
    val dndEnabled: Boolean = false,
    val darkMode: Boolean = true,
    val torchEnabled: Boolean = false,
    val brightnessPercent: Int = 55,
    val volumePercent: Int = 72,
    val screenResolution: String = "",
    val refreshRateHz: Int = 60,
    val isDefaultLauncher: Boolean = false,
    val hasNotificationAccess: Boolean = false,
)
