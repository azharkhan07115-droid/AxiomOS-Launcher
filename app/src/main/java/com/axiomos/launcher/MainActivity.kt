package com.axiomos.launcher

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.AppRepository
import com.axiomos.launcher.data.AxiomLayoutStore
import com.axiomos.launcher.data.AxiomPreferences
import com.axiomos.launcher.data.AxiomPrefs
import com.axiomos.launcher.data.DeviceTelemetry
import com.axiomos.launcher.data.HomeLayoutState
import com.axiomos.launcher.data.LayoutEngine
import com.axiomos.launcher.data.OverlayScreen
import com.axiomos.launcher.data.WallpaperMode
import com.axiomos.launcher.data.WeatherClient
import com.axiomos.launcher.data.WeatherState
import com.axiomos.launcher.system.AxiomNotificationListener
import com.axiomos.launcher.system.AxiomWidgetHost
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.controlcenter.ControlCenterScreen
import com.axiomos.launcher.ui.home.HomeScreen
import com.axiomos.launcher.ui.notifications.NotificationCenterScreen
import com.axiomos.launcher.ui.settings.SettingsScreen
import com.axiomos.launcher.ui.spotlight.AppLibraryScreen
import com.axiomos.launcher.ui.spotlight.SpotlightScreen
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.StatusBar27
import com.axiomos.launcher.ui.theme.rememberLiveClock
import com.axiomos.launcher.wallpaper.Anime3DWallpaperLayer
import com.axiomos.launcher.wallpaper.rememberGyroTilt
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var homePressSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            AxiomOSLauncherRoot(homePressSignal = homePressSignal)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homePressSignal++
        }
    }
}

@Composable
private fun AxiomOSLauncherRoot(homePressSignal: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val prefsRepo = remember { AxiomPreferences(context) }
    val layoutStore = remember { AxiomLayoutStore(context) }
    val appRepo = remember { AppRepository(context) }
    val widgetHost = remember { AxiomWidgetHost(context) }

    val prefs by prefsRepo.prefsFlow.collectAsState(initial = AxiomPrefs())
    val storedLayout by layoutStore.layoutFlow.collectAsState(initial = HomeLayoutState())
    val notifications by AxiomNotificationListener.notifications.collectAsState()
    val mediaState by AxiomNotificationListener.mediaState.collectAsState()

    var currentScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var weather by remember { mutableStateOf(WeatherState()) }
    var telemetry by remember { mutableStateOf(DeviceController.readTelemetry(context)) }
    var packageEpoch by remember { mutableIntStateOf(0) }
    var pendingWidgetId by remember { mutableIntStateOf(AppWidgetManager.INVALID_APPWIDGET_ID) }
    var powerSave by remember { mutableStateOf(DeviceController.isPowerSaveMode(context)) }

    val clock = rememberLiveClock()

    val refreshTelemetry = remember {
        {
            telemetry = DeviceController.readTelemetry(context)
            powerSave = DeviceController.isPowerSaveMode(context)
        }
    }

    // Bind AppWidgetHost & refresh telemetry cleanly with lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> widgetHost.startListening()
                Lifecycle.Event.ON_RESUME -> refreshTelemetry()
                Lifecycle.Event.ON_STOP -> widgetHost.stopListening()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            widgetHost.startListening()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            widgetHost.stopListening()
        }
    }

    // Live package install/uninstall/change BroadcastReceiver
    DisposableEffect(context) {
        val pkgReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                packageEpoch++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, pkgReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(pkgReceiver) } }
    }

    // Load ALL installed apps & badge counts off main thread
    LaunchedEffect(notifications, packageEpoch) {
        val badgeMap = notifications.groupingBy { it.packageName }.eachCount()
        apps = appRepo.loadApps(badgeMap)
    }

    // Fetch live Open-Meteo weather when city changes
    LaunchedEffect(prefs.weatherCity) {
        WeatherClient.fetchWeather(prefs.weatherCity)?.let { weather = it }
    }

    val visibleApps = remember(apps, prefs.hiddenPackages) {
        apps.filter { it.isBuiltInSettings || it.packageName !in prefs.hiddenPackages }
    }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }

    // Real reconciled paginated layout (ALL installed apps, zero duplicates, zero missing apps!)
    val layout = remember(storedLayout, visibleApps, prefs.gridColumns) {
        LayoutEngine.reconcile(storedLayout, visibleApps, prefs.gridColumns)
    }

    // Persist reconciled layout updates cleanly
    fun commitLayout(next: HomeLayoutState) {
        scope.launch { layoutStore.save(next) }
    }

    // Total pager pages: [0 = Today Widgets, 1..pages = Home Pages, last = App Library]
    val totalPagerPages = (layout.pages.size.coerceAtLeast(1)) + 2
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { totalPagerPages })

    // Home button press closes overlays/folders and returns smoothly to Main Home (page 1)
    LaunchedEffect(homePressSignal) {
        if (homePressSignal > 0) {
            openFolderId = null
            currentScreen = OverlayScreen.NONE
            pagerState.animateScrollToPage(1.coerceAtMost(totalPagerPages - 1))
        }
    }

    // One-tap Real Default Home Launcher launcher (RoleManager.ROLE_HOME)
    val defaultHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val updated = DeviceController.readTelemetry(context)
        telemetry = updated
        powerSave = DeviceController.isPowerSaveMode(context)
        if (updated.isDefaultLauncher) {
            Toast.makeText(context, "AxiomOS is now your Default Home!", Toast.LENGTH_SHORT).show()
        }
    }

    val requestDefaultHome: () -> Unit = {
        val intent = DeviceController.buildDefaultHomeIntent(context)
        runCatching { defaultHomeLauncher.launch(intent) }.onFailure {
            DeviceController.openSettingsAction(context, Settings.ACTION_HOME_SETTINGS)
        }
    }

    // Real Android AppWidget pick / bind / configure flow
    val widgetConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val id = pendingWidgetId
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        if (res.resultCode == android.app.Activity.RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            scope.launch { prefsRepo.addWidgetId(id) }
        } else if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            widgetHost.deleteWidgetId(id)
        }
    }

    val widgetBindLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val id = pendingWidgetId
        if (res.resultCode == android.app.Activity.RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val info = widgetHost.getInfo(id)
            if (info?.configure != null) {
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                }
                runCatching { widgetConfigLauncher.launch(cfgIntent) }.onFailure {
                    pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                    scope.launch { prefsRepo.addWidgetId(id) }
                }
            } else {
                pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                scope.launch { prefsRepo.addWidgetId(id) }
            }
        } else if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            widgetHost.deleteWidgetId(id)
        }
    }

    val widgetPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val id = res.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: pendingWidgetId
        if (res.resultCode == android.app.Activity.RESULT_OK && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val info = widgetHost.getInfo(id)
            if (info != null) {
                if (info.configure != null) {
                    val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                        component = info.configure
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    }
                    runCatching { widgetConfigLauncher.launch(cfgIntent) }.onFailure {
                        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                        scope.launch { prefsRepo.addWidgetId(id) }
                    }
                } else {
                    pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                    scope.launch { prefsRepo.addWidgetId(id) }
                }
            } else {
                // Provider not bound yet: let user grant via ACTION_APPWIDGET_BIND if info is supplied
                @Suppress("DEPRECATION")
                val targetInfo = res.data?.getParcelableExtra<android.appwidget.AppWidgetProviderInfo>(
                    AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                )
                if (targetInfo != null) {
                    runCatching { widgetBindLauncher.launch(widgetHost.createBindIntent(id, targetInfo)) }
                } else {
                    pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                    widgetHost.deleteWidgetId(id)
                }
            }
        } else if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            widgetHost.deleteWidgetId(id)
        }
    }

    val launchAddWidget: () -> Unit = {
        val newId = widgetHost.allocateWidgetId()
        pendingWidgetId = newId
        runCatching {
            widgetPickLauncher.launch(widgetHost.createPickIntent(newId))
        }.onFailure {
            pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            widgetHost.deleteWidgetId(newId)
            Toast.makeText(context, "Widget picker unavailable on this device", Toast.LENGTH_SHORT).show()
        }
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

    // Predictive Back closes Folder first, then Overlay, then returns to Main Home page!
    BackHandler(enabled = openFolderId != null || currentScreen != OverlayScreen.NONE || pagerState.currentPage != 1) {
        when {
            openFolderId != null -> openFolderId = null
            currentScreen != OverlayScreen.NONE -> currentScreen = OverlayScreen.NONE
            else -> scope.launch { pagerState.animateScrollToPage(1.coerceAtMost(totalPagerPages - 1)) }
        }
    }

    // Auto-engage Lite-Glass mode on <= 4.5 GB RAM phones unless user explicitly toggled otherwise
    val effectiveLowRam = if (prefs.lowRamUserOverride) prefs.lowRamLiteGlass else telemetry.isLowRamDevice
    val (gyroX, gyroY) = rememberGyroTilt(
        enabled = prefs.gyroParallax && !powerSave && !effectiveLowRam && currentScreen == OverlayScreen.NONE && openFolderId == null,
    )

    val glassState = remember(prefs, powerSave, effectiveLowRam, gyroX, gyroY) {
        LiquidGlassState(
            intensity = prefs.glassIntensity,
            reduceTransparency = prefs.reduceTransparency,
            increaseContrast = prefs.increaseContrast,
            batterySaverActive = prefs.batteryAutoFrost && powerSave,
            lowRamMode = effectiveLowRam,
            ios26GyroGloss = prefs.useIos26GyroGloss,
            gyroOffsetX = gyroX,
            gyroOffsetY = gyroY,
        )
    }

    val isAppLibraryTab = currentScreen == OverlayScreen.NONE && pagerState.currentPage == totalPagerPages - 1
    val overlayBlurAmount = when {
        glassState.effectiveSolid -> 0f
        openFolderId != null -> 0.85f
        currentScreen == OverlayScreen.NOTIFICATIONS || currentScreen == OverlayScreen.SPOTLIGHT -> 0.68f
        currentScreen == OverlayScreen.CONTROL_CENTER || currentScreen == OverlayScreen.SETTINGS || currentScreen == OverlayScreen.APP_LIBRARY -> 0.92f
        isAppLibraryTab -> 0.58f
        else -> 0f
    }
    val dimAlpha = when {
        openFolderId != null -> 0.28f
        currentScreen == OverlayScreen.NOTIFICATIONS || currentScreen == OverlayScreen.SPOTLIGHT -> 0.24f
        currentScreen == OverlayScreen.CONTROL_CENTER || currentScreen == OverlayScreen.SETTINGS || currentScreen == OverlayScreen.APP_LIBRARY -> 0.36f
        isAppLibraryTab -> 0.24f
        else -> 0f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. High-FPS Wallpaper Layer (22 KB static WebP default + pre-blurred 1/8-res crossfade!)
        Anime3DWallpaperLayer(
            mode = prefs.wallpaperMode,
            customUriString = prefs.customWallpaperUri,
            animatedEnabled = prefs.animatedWallpaper,
            lowRamMode = effectiveLowRam,
            gyroX = gyroX,
            gyroY = gyroY,
            overlayBlurAmount = overlayBlurAmount,
            dimAlpha = dimAlpha,
            isHomeActive = currentScreen == OverlayScreen.NONE && openFolderId == null,
        )

        // 2. Main Edge-to-Edge UI (NO duplicate fake status bar by default — real Android status bar shows cleanly!)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            if (prefs.showCustomStatusBar) {
                StatusBar27(
                    timeText = clock.timeText,
                    batteryPercent = telemetry.batteryPercent,
                    isCharging = telemetry.isCharging,
                    isPlaying = mediaState.isPlaying,
                    onIslandClick = {
                        currentScreen = if (currentScreen == OverlayScreen.SPOTLIGHT) OverlayScreen.NONE else OverlayScreen.SPOTLIGHT
                    },
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        if (targetState == OverlayScreen.NONE) {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 1.03f)) togetherWith
                                (fadeOut(tween(130)) + slideOutVertically { it / 12 })
                        } else {
                            (fadeIn(tween(180)) + slideInVertically { -it / 14 } + scaleIn(initialScale = 0.97f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.98f))
                        }
                    },
                    label = "axiomScreenTransition",
                ) { screen ->
                    when (screen) {
                        OverlayScreen.NONE -> HomeScreen(
                            appsByKey = appsByKey,
                            allApps = visibleApps,
                            layout = layout,
                            prefs = prefs,
                            telemetry = telemetry,
                            clock = clock,
                            glassState = glassState,
                            mediaState = mediaState,
                            weather = weather,
                            widgetHost = widgetHost,
                            pagerState = pagerState,
                            openFolderId = openFolderId,
                            onOpenFolderChange = { openFolderId = it },
                            onRequestDefaultHome = requestDefaultHome,
                            onDismissHomeBanner = { scope.launch { prefsRepo.setDismissedHomeBanner(true) } },
                            onAddWidget = launchAddWidget,
                            onRemoveWidget = { id ->
                                widgetHost.deleteWidgetId(id)
                                scope.launch { prefsRepo.removeWidgetId(id) }
                            },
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
                            onMediaPlayPause = { AxiomNotificationListener.instance?.togglePlayPause() },
                            onMediaPrev = { AxiomNotificationListener.instance?.skipPrev() },
                            onMediaNext = { AxiomNotificationListener.instance?.skipNext() },
                            onMoveItem = { pIdx, iIdx, delta -> commitLayout(LayoutEngine.moveItem(layout, pIdx, iIdx, delta)) },
                            onMoveItemToPage = { from, iIdx, to ->
                                commitLayout(LayoutEngine.moveItemToPage(layout, from, iIdx, to, prefs.gridColumns))
                            },
                            onPinToDock = { key -> commitLayout(LayoutEngine.pinToDock(layout, key)) },
                            onUnpinFromDock = { key -> commitLayout(LayoutEngine.unpinFromDock(layout, key, prefs.gridColumns)) },
                            onCreateFolder = { pIdx, iIdx -> commitLayout(LayoutEngine.createFolderFromApp(layout, pIdx, iIdx)) },
                            onAddAppToFolder = { key, fid -> commitLayout(LayoutEngine.addAppToFolder(layout, key, fid)) },
                            onRemoveAppFromFolder = { fid, key -> commitLayout(LayoutEngine.removeAppFromFolder(layout, fid, key, prefs.gridColumns)) },
                            onRenameFolder = { fid, title -> commitLayout(LayoutEngine.renameFolder(layout, fid, title)) },
                            onDissolveFolder = { fid -> commitLayout(LayoutEngine.dissolveFolder(layout, fid)) },
                            onHideApp = { app -> scope.launch { prefsRepo.toggleHiddenPackage(app.packageName) } },
                            onAppInfo = { DeviceController.openAppInfo(context, it.packageName) },
                            onUninstallApp = { DeviceController.uninstallApp(context, it.packageName) },
                        )

                        OverlayScreen.NOTIFICATIONS -> NotificationCenterScreen(
                            notifications = notifications,
                            hasListenerAccess = telemetry.hasNotificationAccess,
                            clock = clock,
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
                            apps = visibleApps,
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
                            apps = visibleApps,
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
                            onRequestDefaultHome = requestDefaultHome,
                            onIntensityChange = { v -> scope.launch { prefsRepo.setGlassIntensity(v) } },
                            onIconStyleChange = { s -> scope.launch { prefsRepo.setIconStyle(s) } },
                            onSwipeLayoutChange = { l -> scope.launch { prefsRepo.setSwipeLayout(l) } },
                            onGridColumnsChange = { c -> scope.launch { prefsRepo.setGridColumns(c) } },
                            onWallpaperModeChange = { m -> scope.launch { prefsRepo.setWallpaperMode(m) } },
                            onAnimatedWallpaperChange = { b -> scope.launch { prefsRepo.setAnimatedWallpaper(b) } },
                            onLowRamLiteGlassChange = { b -> scope.launch { prefsRepo.setLowRamLiteGlass(b, userOverride = true) } },
                            onShowCustomStatusBarChange = { b -> scope.launch { prefsRepo.setShowCustomStatusBar(b) } },
                            onPickCustomWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                            onReduceTransparencyChange = { b -> scope.launch { prefsRepo.setReduceTransparency(b) } },
                            onIncreaseContrastChange = { b -> scope.launch { prefsRepo.setIncreaseContrast(b) } },
                            onBatteryAutoFrostChange = { b -> scope.launch { prefsRepo.setBatteryAutoFrost(b) } },
                            onGyroParallaxChange = { b -> scope.launch { prefsRepo.setGyroParallax(b) } },
                            onIos26GlossChange = { b -> scope.launch { prefsRepo.setIos26GyroGloss(b) } },
                            onPerfHudChange = { b -> scope.launch { prefsRepo.setShowPerfHud(b) } },
                            onResetHomeLayout = { scope.launch { layoutStore.reset() } },
                            onUnhideAllApps = { scope.launch { prefsRepo.clearHiddenPackages() } },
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
                            text = "${telemetry.refreshRateHz} Hz • ${String.format(java.util.Locale.US, "%.1f", telemetry.ramTotalGb)}GB • ${if (effectiveLowRam) "Lite" else "Full"}",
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
