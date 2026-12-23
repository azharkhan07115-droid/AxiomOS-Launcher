package com.axiomos.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.AppRepository
import com.axiomos.launcher.data.AxiomPreferences
import com.axiomos.launcher.data.DeviceTelemetry
import com.axiomos.launcher.data.OverlayScreen
import com.axiomos.launcher.data.WallpaperMode
import com.axiomos.launcher.data.WeatherClient
import com.axiomos.launcher.data.WeatherState
import com.axiomos.launcher.system.AxiomNotificationListener
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.controlcenter.ControlCenterScreen
import com.axiomos.launcher.ui.home.HomeScreen
import com.axiomos.launcher.ui.notifications.NotificationCenterScreen
import com.axiomos.launcher.ui.settings.SettingsScreen
import com.axiomos.launcher.ui.spotlight.AppLibraryScreen
import com.axiomos.launcher.ui.spotlight.SpotlightScreen
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.StatusBar27
import com.axiomos.launcher.wallpaper.Anime3DWallpaperLayer
import com.axiomos.launcher.wallpaper.rememberGyroTilt
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            AxiomOSLauncherRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun AxiomOSLauncherRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember { AxiomPreferences(context) }
    val appRepo = remember { AppRepository(context) }

    val prefs by prefsRepo.prefsFlow.collectAsState(initial = com.axiomos.launcher.data.AxiomPrefs())
    val notifications by AxiomNotificationListener.notifications.collectAsState()
    val mediaState by AxiomNotificationListener.mediaState.collectAsState()

    var currentScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var weather by remember { mutableStateOf(WeatherState()) }
    var telemetry by remember { mutableStateOf(DeviceTelemetry()) }

    val refreshTelemetry = remember {
        { telemetry = DeviceController.readTelemetry(context) }
    }

    // Load apps & badge counts off main thread
    LaunchedEffect(notifications) {
        val badgeMap = notifications.groupingBy { it.packageName }.eachCount()
        apps = appRepo.loadApps(badgeMap)
    }

    // Initial telemetry & live Open-Meteo weather
    LaunchedEffect(prefs.weatherCity) {
        refreshTelemetry()
        WeatherClient.fetchWeather(prefs.weatherCity)?.let { weather = it }
    }

    // Custom GIF/WebP/Photo wallpaper picker
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            scope.launch {
                prefsRepo.setWallpaperMode(WallpaperMode.CUSTOM_URI, uri.toString())
            }
        }
    }

    // Predictive Back returns smoothly to Home from any overlay
    BackHandler(enabled = currentScreen != OverlayScreen.NONE) {
        currentScreen = OverlayScreen.NONE
    }

    // Gyro 3D parallax (pauses automatically when screen is in background or battery saver on)
    val powerSave = remember(telemetry.batteryPercent) { DeviceController.isPowerSaveMode(context) }
    val (gyroX, gyroY) = rememberGyroTilt(enabled = prefs.gyroParallax && !powerSave)

    val glassState = remember(prefs, powerSave, gyroX, gyroY) {
        LiquidGlassState(
            intensity = prefs.glassIntensity,
            reduceTransparency = prefs.reduceTransparency,
            increaseContrast = prefs.increaseContrast,
            batterySaverActive = prefs.batteryAutoFrost && powerSave,
            ios26GyroGloss = prefs.useIos26GyroGloss,
            gyroOffsetX = gyroX,
            gyroOffsetY = gyroY,
        )
    }

    val blurDp = when (currentScreen) {
        OverlayScreen.NONE -> 0f
        OverlayScreen.NOTIFICATIONS, OverlayScreen.SPOTLIGHT -> 14f
        OverlayScreen.CONTROL_CENTER, OverlayScreen.SETTINGS, OverlayScreen.APP_LIBRARY -> 24f
    }
    val dimAlpha = when (currentScreen) {
        OverlayScreen.NONE -> 0f
        OverlayScreen.NOTIFICATIONS, OverlayScreen.SPOTLIGHT -> 0.30f
        OverlayScreen.CONTROL_CENTER, OverlayScreen.SETTINGS, OverlayScreen.APP_LIBRARY -> 0.54f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Default 3D Animated Anime Twilight Wallpaper GIF (or Custom / System)
        Anime3DWallpaperLayer(
            mode = prefs.wallpaperMode,
            customUriString = prefs.customWallpaperUri,
            gyroX = gyroX,
            gyroY = gyroY,
            blurRadiusDp = if (glassState.effectiveSolid) 0f else blurDp,
            dimAlpha = dimAlpha,
        )

        // 2. Main Edge-to-Edge UI Column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            StatusBar27(
                batteryPercent = telemetry.batteryPercent,
                isCharging = telemetry.isCharging,
                isPlaying = mediaState.isPlaying,
                onIslandClick = {
                    currentScreen = if (currentScreen == OverlayScreen.SPOTLIGHT) OverlayScreen.NONE else OverlayScreen.SPOTLIGHT
                },
            )

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        if (targetState == OverlayScreen.NONE) {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 1.04f)) togetherWith
                                (fadeOut(tween(160)) + slideOutVertically { it / 10 })
                        } else {
                            (fadeIn(tween(220)) + slideInVertically { -it / 12 } + scaleIn(initialScale = 0.96f)) togetherWith
                                (fadeOut(tween(150)) + scaleOut(targetScale = 0.97f))
                        }
                    },
                    label = "axiomScreenTransition",
                ) { screen ->
                    when (screen) {
                        OverlayScreen.NONE -> HomeScreen(
                            apps = apps,
                            prefs = prefs,
                            glassState = glassState,
                            mediaState = mediaState,
                            weather = weather,
                            dndEnabled = telemetry.dndEnabled,
                            onOpenApp = { DeviceController.launchApp(context, it.packageName) },
                            onOpenSettings = {
                                refreshTelemetry()
                                currentScreen = OverlayScreen.SETTINGS
                            },
                            onOpenSpotlight = { currentScreen = OverlayScreen.SPOTLIGHT },
                            onOpenNotifications = { currentScreen = OverlayScreen.NOTIFICATIONS },
                            onOpenControlCenter = {
                                refreshTelemetry()
                                currentScreen = OverlayScreen.CONTROL_CENTER
                            },
                            onOpenAppLibrary = { currentScreen = OverlayScreen.APP_LIBRARY },
                            onMediaPlayPause = { AxiomNotificationListener.instance?.togglePlayPause() },
                            onMediaPrev = { AxiomNotificationListener.instance?.skipPrev() },
                            onMediaNext = { AxiomNotificationListener.instance?.skipNext() },
                            onHideApp = { app -> scope.launch { prefsRepo.toggleHiddenPackage(app.packageName) } },
                            onAppInfo = { DeviceController.openAppInfo(context, it.packageName) },
                            onUninstallApp = { DeviceController.uninstallApp(context, it.packageName) },
                        )

                        OverlayScreen.NOTIFICATIONS -> NotificationCenterScreen(
                            notifications = notifications,
                            hasListenerAccess = telemetry.hasNotificationAccess,
                            mediaState = mediaState,
                            glassState = glassState,
                            onMediaPrev = { AxiomNotificationListener.instance?.skipPrev() },
                            onMediaPlayPause = { AxiomNotificationListener.instance?.togglePlayPause() },
                            onMediaNext = { AxiomNotificationListener.instance?.skipNext() },
                            onClose = { currentScreen = OverlayScreen.NONE },
                        )

                        OverlayScreen.CONTROL_CENTER -> ControlCenterScreen(
                            telemetry = telemetry,
                            mediaState = mediaState,
                            glassState = glassState,
                            onRefreshTelemetry = refreshTelemetry,
                            onMediaPrev = { AxiomNotificationListener.instance?.skipPrev() },
                            onMediaPlayPause = { AxiomNotificationListener.instance?.togglePlayPause() },
                            onMediaNext = { AxiomNotificationListener.instance?.skipNext() },
                            onClose = { currentScreen = OverlayScreen.NONE },
                            onOpenSettings = {
                                refreshTelemetry()
                                currentScreen = OverlayScreen.SETTINGS
                            },
                        )

                        OverlayScreen.SPOTLIGHT -> SpotlightScreen(
                            apps = apps,
                            iconStyle = prefs.iconStyle,
                            glassState = glassState,
                            onOpenApp = { DeviceController.launchApp(context, it.packageName) },
                            onOpenSettings = {
                                refreshTelemetry()
                                currentScreen = OverlayScreen.SETTINGS
                            },
                            onClose = { currentScreen = OverlayScreen.NONE },
                        )

                        OverlayScreen.APP_LIBRARY -> AppLibraryScreen(
                            apps = apps,
                            iconStyle = prefs.iconStyle,
                            glassState = glassState,
                            onOpenApp = { DeviceController.launchApp(context, it.packageName) },
                            onOpenSettings = {
                                refreshTelemetry()
                                currentScreen = OverlayScreen.SETTINGS
                            },
                            onClose = { currentScreen = OverlayScreen.NONE },
                        )

                        OverlayScreen.SETTINGS -> SettingsScreen(
                            prefs = prefs,
                            telemetry = telemetry,
                            glassState = glassState,
                            onIntensityChange = { v -> scope.launch { prefsRepo.setGlassIntensity(v) } },
                            onIconStyleChange = { s -> scope.launch { prefsRepo.setIconStyle(s) } },
                            onSwipeLayoutChange = { l -> scope.launch { prefsRepo.setSwipeLayout(l) } },
                            onWallpaperModeChange = { m -> scope.launch { prefsRepo.setWallpaperMode(m) } },
                            onPickCustomWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                            onReduceTransparencyChange = { b -> scope.launch { prefsRepo.setReduceTransparency(b) } },
                            onIncreaseContrastChange = { b -> scope.launch { prefsRepo.setIncreaseContrast(b) } },
                            onBatteryAutoFrostChange = { b -> scope.launch { prefsRepo.setBatteryAutoFrost(b) } },
                            onGyroParallaxChange = { b -> scope.launch { prefsRepo.setGyroParallax(b) } },
                            onIos26GlossChange = { b -> scope.launch { prefsRepo.setIos26GyroGloss(b) } },
                            onPerfHudChange = { b -> scope.launch { prefsRepo.setShowPerfHud(b) } },
                            onExportBackup = { prefsRepo.exportCompressedPreset(prefs) },
                            onOpenSpotlight = { currentScreen = OverlayScreen.SPOTLIGHT },
                            onClose = { currentScreen = OverlayScreen.NONE },
                        )
                    }
                }

                // Optional live Performance HUD badge
                if (prefs.showPerfHud) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 12.dp, top = 4.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA081426))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${telemetry.refreshRateHz} Hz • API ${telemetry.apiLevel} • ${if (glassState.effectiveSolid) "Solid" else "Glass27"}",
                            color = Color(0xFF34D36E),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}
