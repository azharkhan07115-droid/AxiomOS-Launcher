package com.axiomos.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.AxiomPrefs
import com.axiomos.launcher.data.DeviceTelemetry
import com.axiomos.launcher.data.FolderEntry
import com.axiomos.launcher.data.HomeItem
import com.axiomos.launcher.data.HomeLayoutState
import com.axiomos.launcher.data.IconStyle
import com.axiomos.launcher.data.MediaPlaybackState
import com.axiomos.launcher.data.SwipeGestureLayout
import com.axiomos.launcher.data.WeatherState
import com.axiomos.launcher.system.AxiomWidgetHost
import com.axiomos.launcher.ui.theme.GlassHaptics
import com.axiomos.launcher.ui.theme.HollowGlassClock27
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import com.axiomos.launcher.ui.theme.LiveClockState
import kotlinx.coroutines.launch
import java.util.Locale

private sealed interface ContextMenuTarget {
    data class AppTarget(
        val app: AppEntry,
        val pageIndex: Int, // -1 if dock or app library
        val itemIndex: Int,
        val isDock: Boolean = false,
        val insideFolderId: String? = null,
    ) : ContextMenuTarget

    data class FolderTarget(
        val folder: FolderEntry,
        val pageIndex: Int,
        val itemIndex: Int,
    ) : ContextMenuTarget
}

/**
 * REAL Daily-Driver Paginated iOS 27 Home Screen:
 * - Page 0: Today View with Weather, Device Telemetry & real Android `AppWidgetHost` widgets
 * - Page 1: Main Home Page (Live ticking clock, Weather, Media Capsule, Default-Home banner, 4x2 grid)
 * - Pages 2..N: Full 4x5 (or 5x5) grids showing ALL installed apps & persistent Folders
 * - Page N+1: Real categorized scrollable App Library (zero gesture conflicts!)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    appsByKey: Map<String, AppEntry>,
    allApps: List<AppEntry>,
    layout: HomeLayoutState,
    prefs: AxiomPrefs,
    telemetry: DeviceTelemetry,
    clock: LiveClockState,
    glassState: LiquidGlassState,
    mediaState: MediaPlaybackState,
    weather: WeatherState,
    widgetHost: AxiomWidgetHost,
    pagerState: PagerState,
    openFolderId: String?,
    onOpenFolderChange: (String?) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onOpenApp: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSpotlight: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaNext: () -> Unit,
    onMoveItem: (pageIndex: Int, itemIndex: Int, delta: Int) -> Unit,
    onMoveItemToPage: (fromPage: Int, itemIndex: Int, toPage: Int) -> Unit,
    onPinToDock: (String) -> Unit,
    onUnpinFromDock: (String) -> Unit,
    onCreateFolder: (pageIndex: Int, itemIndex: Int) -> Unit,
    onAddAppToFolder: (appKey: String, folderId: String) -> Unit,
    onRemoveAppFromFolder: (folderId: String, appKey: String) -> Unit,
    onRenameFolder: (folderId: String, title: String) -> Unit,
    onDissolveFolder: (folderId: String) -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var editMode by remember { mutableStateOf(false) }
    var contextTarget by remember { mutableStateOf<ContextMenuTarget?>(null) }
    var pickFolderForAppKey by remember { mutableStateOf<String?>(null) }
    var showEmptyMenu by remember { mutableStateOf(false) }

    val homePages = remember(layout.pages) {
        if (layout.pages.isEmpty()) listOf(emptyList()) else layout.pages
    }
    val dockApps = remember(layout.dockKeys, appsByKey) {
        layout.dockKeys.mapNotNull { appsByKey[it] }.take(4)
    }
    val allFolders = remember(homePages) {
        homePages.flatten().filterIsInstance<HomeItem.FolderSlot>().map { it.folder }
    }
    val openFolder = remember(openFolderId, allFolders) {
        allFolders.firstOrNull { it.id == openFolderId }
    }

    val totalPages = homePages.size + 2 // [0 = Today, 1..homePages.size = Home Pages, last = App Library]
    val appLibraryPageIndex = totalPages - 1
    val gridCols = prefs.gridColumns.coerceIn(4, 5)

    // Header swipe-down zone (never conflicts with HorizontalPager or LazyColumn!)
    val topSwipeModifier = Modifier.pointerInput(prefs.swipeLayout) {
        var totalDy = 0f
        var startX = 0f
        detectVerticalDragGestures(
            onDragStart = { offset ->
                totalDy = 0f
                startX = offset.x
            },
            onVerticalDrag = { _, dragAmount -> totalDy += dragAmount },
            onDragEnd = {
                if (totalDy > 72f) {
                    val frac = (startX / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    GlassHaptics.tick(view)
                    if (prefs.swipeLayout == SwipeGestureLayout.IOS_27) {
                        when {
                            frac < 0.34f -> onOpenNotifications()
                            frac > 0.66f -> onOpenControlCenter()
                            else -> onOpenSpotlight()
                        }
                    } else {
                        if (frac > 0.60f) onOpenControlCenter() else onOpenNotifications()
                    }
                }
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // REAL Paginated HorizontalPager (Today View -> Main Home -> All App Pages -> App Library)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0, // Memory-friendly on 4 GB RAM devices!
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pagerIdx ->
                when (pagerIdx) {
                    0 -> TodayWidgetsPage(
                        telemetry = telemetry,
                        weather = weather,
                        widgetIds = prefs.widgetIds,
                        widgetHost = widgetHost,
                        glassState = glassState,
                        onAddWidget = onAddWidget,
                        onRemoveWidget = onRemoveWidget,
                        onOpenSettings = onOpenSettings,
                        onOpenNotifications = onOpenNotifications,
                        onOpenControlCenter = onOpenControlCenter,
                    )

                    appLibraryPageIndex -> EmbeddedAppLibraryPage(
                        apps = allApps,
                        iconStyle = prefs.iconStyle,
                        glassState = glassState,
                        onOpenApp = { app ->
                            if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                        },
                        onLongClickApp = { app ->
                            GlassHaptics.confirm(view)
                            contextTarget = ContextMenuTarget.AppTarget(app, pageIndex = -1, itemIndex = -1)
                        },
                        onOpenSpotlight = onOpenSpotlight,
                    )

                    else -> {
                        val homeIdx = (pagerIdx - 1).coerceIn(0, homePages.lastIndex)
                        val items = homePages[homeIdx]
                        if (homeIdx == 0) {
                            MainHomePage(
                                items = items,
                                appsByKey = appsByKey,
                                gridCols = gridCols,
                                prefs = prefs,
                                telemetry = telemetry,
                                clock = clock,
                                glassState = glassState,
                                mediaState = mediaState,
                                weather = weather,
                                editMode = editMode,
                                headerGestureMod = topSwipeModifier,
                                onDoneEdit = { editMode = false },
                                onRequestDefaultHome = onRequestDefaultHome,
                                onDismissHomeBanner = onDismissHomeBanner,
                                onOpenNotifications = onOpenNotifications,
                                onOpenControlCenter = onOpenControlCenter,
                                onOpenApp = { app ->
                                    if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                                },
                                onOpenFolder = { folder -> onOpenFolderChange(folder.id) },
                                onLongClickApp = { app, itemIdx ->
                                    GlassHaptics.confirm(view)
                                    contextTarget = ContextMenuTarget.AppTarget(app, pageIndex = 0, itemIndex = itemIdx)
                                },
                                onLongClickFolder = { folder, itemIdx ->
                                    GlassHaptics.confirm(view)
                                    contextTarget = ContextMenuTarget.FolderTarget(folder, pageIndex = 0, itemIndex = itemIdx)
                                },
                                onLongClickEmpty = {
                                    GlassHaptics.confirm(view)
                                    showEmptyMenu = true
                                },
                                onMediaPlayPause = onMediaPlayPause,
                                onMediaPrev = onMediaPrev,
                                onMediaNext = onMediaNext,
                            )
                        } else {
                            AppGridPage(
                                pageNumber = homeIdx + 1,
                                totalHomePages = homePages.size,
                                items = items,
                                appsByKey = appsByKey,
                                gridCols = gridCols,
                                iconStyle = prefs.iconStyle,
                                glassState = glassState,
                                editMode = editMode,
                                headerGestureMod = topSwipeModifier,
                                onDoneEdit = { editMode = false },
                                onOpenApp = { app ->
                                    if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                                },
                                onOpenFolder = { folder -> onOpenFolderChange(folder.id) },
                                onLongClickApp = { app, itemIdx ->
                                    GlassHaptics.confirm(view)
                                    contextTarget = ContextMenuTarget.AppTarget(app, pageIndex = homeIdx, itemIndex = itemIdx)
                                },
                                onLongClickFolder = { folder, itemIdx ->
                                    GlassHaptics.confirm(view)
                                    contextTarget = ContextMenuTarget.FolderTarget(folder, pageIndex = homeIdx, itemIndex = itemIdx)
                                },
                                onLongClickEmpty = {
                                    GlassHaptics.confirm(view)
                                    showEmptyMenu = true
                                },
                            )
                        }
                    }
                }
            }

            // Bottom Page Dots + Search Pill + Floating Dock (hidden on App Library for cleaner scrolling)
            if (pagerState.currentPage != appLibraryPageIndex) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp, top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Tappable Page Indicator Dots + Search Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            modifier = Modifier.clickable {
                                GlassHaptics.tick(view)
                                onOpenSpotlight()
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(13.dp))
                                Text("Search", color = Color.White.copy(alpha = 0.94f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        // Real interactive page dots: Today • Home pages • App Library
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x38050D1E))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            for (p in 0 until totalPages) {
                                val selected = pagerState.currentPage == p
                                val isToday = p == 0
                                val isLib = p == appLibraryPageIndex
                                if (isToday) {
                                    Icon(
                                        Icons.Rounded.Widgets,
                                        contentDescription = "Widgets",
                                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                    )
                                } else if (isLib) {
                                    Icon(
                                        Icons.Rounded.Apps,
                                        contentDescription = "App Library",
                                        tint = if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 7.dp else 5.5.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.42f))
                                            .clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                    )
                                }
                            }
                        }
                    }

                    // Floating iOS 27 Glass Dock (4 persistent customizable apps)
                    if (dockApps.isNotEmpty()) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = RoundedCornerShape(30.dp),
                            extraAlpha = 0.05f,
                            showShadow = !glassState.effectiveLite,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                dockApps.forEach { app ->
                                    GlassAppIconTile(
                                        app = app,
                                        iconStyle = prefs.iconStyle,
                                        glassState = glassState,
                                        jiggleMode = editMode,
                                        showLabel = false,
                                        iconSize = 54.dp,
                                        onClick = {
                                            GlassHaptics.tick(view)
                                            if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                                        },
                                        onLongClick = {
                                            GlassHaptics.confirm(view)
                                            contextTarget = ContextMenuTarget.AppTarget(app, pageIndex = -1, itemIndex = -1, isDock = true)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expanded iOS 27 Glass Folder Overlay (clock completely hidden behind pre-blurred backdrop!)
        AnimatedVisibility(
            visible = openFolder != null,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.90f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f),
        ) {
            val folder = openFolder
            if (folder != null) {
                ExpandedFolderModal(
                    folder = folder,
                    appsByKey = appsByKey,
                    iconStyle = prefs.iconStyle,
                    glassState = glassState,
                    editMode = editMode,
                    onRename = { newTitle -> onRenameFolder(folder.id, newTitle) },
                    onOpenApp = { app ->
                        onOpenFolderChange(null)
                        if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                    },
                    onRemoveFromFolder = { appKey -> onRemoveAppFromFolder(folder.id, appKey) },
                    onDissolve = {
                        onDissolveFolder(folder.id)
                        onOpenFolderChange(null)
                    },
                    onDismiss = { onOpenFolderChange(null) },
                )
            }
        }

        // Long-Press App / Folder Context Menu Overlay
        AnimatedVisibility(
            visible = contextTarget != null,
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.94f),
        ) {
            val target = contextTarget
            if (target != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88030A18))
                        .clickable { contextTarget = null },
                    contentAlignment = Alignment.Center,
                ) {
                    when (target) {
                        is ContextMenuTarget.AppTarget -> {
                            val app = target.app
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GlassAppIconTile(
                                    app = app,
                                    iconStyle = prefs.iconStyle,
                                    glassState = glassState,
                                    jiggleMode = false,
                                    showLabel = true,
                                    iconSize = 68.dp,
                                    onClick = { contextTarget = null },
                                    onLongClick = {},
                                )
                                LiquidGlassSurface(
                                    state = glassState,
                                    shape = RoundedCornerShape(24.dp),
                                    extraAlpha = 0.16f,
                                    showShadow = true,
                                    modifier = Modifier.width(248.dp),
                                ) {
                                    Column {
                                        if (target.pageIndex >= 0 && target.itemIndex >= 0) {
                                            val pageItems = homePages.getOrNull(target.pageIndex).orEmpty()
                                            if (target.itemIndex > 0) {
                                                ContextRow("Move Left", Icons.AutoMirrored.Rounded.ArrowBack) {
                                                    onMoveItem(target.pageIndex, target.itemIndex, -1)
                                                    contextTarget = null
                                                }
                                                MenuDivider()
                                            }
                                            if (target.itemIndex < pageItems.lastIndex) {
                                                ContextRow("Move Right", Icons.AutoMirrored.Rounded.ArrowForward) {
                                                    onMoveItem(target.pageIndex, target.itemIndex, +1)
                                                    contextTarget = null
                                                }
                                                MenuDivider()
                                            }
                                            if (target.pageIndex > 0) {
                                                ContextRow("Move to Prev Page", Icons.Rounded.Home) {
                                                    onMoveItemToPage(target.pageIndex, target.itemIndex, target.pageIndex - 1)
                                                    contextTarget = null
                                                }
                                                MenuDivider()
                                            }
                                            ContextRow("Move to Next Page", Icons.AutoMirrored.Rounded.ArrowForward) {
                                                onMoveItemToPage(target.pageIndex, target.itemIndex, target.pageIndex + 1)
                                                contextTarget = null
                                            }
                                            MenuDivider()
                                            ContextRow("Create Folder", Icons.Rounded.CreateNewFolder) {
                                                onCreateFolder(target.pageIndex, target.itemIndex)
                                                contextTarget = null
                                            }
                                            MenuDivider()
                                        }
                                        if (allFolders.isNotEmpty() && !target.isDock) {
                                            ContextRow("Add to Folder…", Icons.Rounded.FolderOpen) {
                                                pickFolderForAppKey = app.key
                                                contextTarget = null
                                            }
                                            MenuDivider()
                                        }
                                        if (target.isDock) {
                                            ContextRow("Move to Home", Icons.Rounded.Home) {
                                                onUnpinFromDock(app.key)
                                                contextTarget = null
                                            }
                                            MenuDivider()
                                        } else {
                                            ContextRow("Pin to Dock", Icons.Rounded.PushPin) {
                                                onPinToDock(app.key)
                                                contextTarget = null
                                            }
                                            MenuDivider()
                                        }
                                        ContextRow("Edit Home Screen", Icons.Rounded.GridView) {
                                            editMode = true
                                            contextTarget = null
                                        }
                                        MenuDivider()
                                        ContextRow("App Info", Icons.Rounded.Info) {
                                            contextTarget = null
                                            if (app.isBuiltInSettings) onOpenSettings() else onAppInfo(app)
                                        }
                                        if (!app.isBuiltInSettings) {
                                            MenuDivider()
                                            ContextRow("Hide App", Icons.Rounded.VisibilityOff) {
                                                contextTarget = null
                                                onHideApp(app)
                                            }
                                            MenuDivider()
                                            ContextRow("Uninstall", Icons.Rounded.Delete, tint = Color(0xFFFF6961)) {
                                                contextTarget = null
                                                onUninstallApp(app)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is ContextMenuTarget.FolderTarget -> {
                            val f = target.folder
                            val pageItems = homePages.getOrNull(target.pageIndex).orEmpty()
                            LiquidGlassSurface(
                                state = glassState,
                                shape = RoundedCornerShape(24.dp),
                                extraAlpha = 0.16f,
                                showShadow = true,
                                modifier = Modifier.width(240.dp),
                            ) {
                                Column {
                                    ContextRow("Open \"${f.title}\"", Icons.Rounded.FolderOpen) {
                                        onOpenFolderChange(f.id)
                                        contextTarget = null
                                    }
                                    if (target.itemIndex > 0) {
                                        MenuDivider()
                                        ContextRow("Move Left", Icons.AutoMirrored.Rounded.ArrowBack) {
                                            onMoveItem(target.pageIndex, target.itemIndex, -1)
                                            contextTarget = null
                                        }
                                    }
                                    if (target.itemIndex < pageItems.lastIndex) {
                                        MenuDivider()
                                        ContextRow("Move Right", Icons.AutoMirrored.Rounded.ArrowForward) {
                                            onMoveItem(target.pageIndex, target.itemIndex, +1)
                                            contextTarget = null
                                        }
                                    }
                                    MenuDivider()
                                    ContextRow("Ungroup Folder", Icons.Rounded.Close, tint = Color(0xFFFF9F0A)) {
                                        onDissolveFolder(f.id)
                                        contextTarget = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Folder Picker Modal when adding an app to an existing folder
        AnimatedVisibility(visible = pickFolderForAppKey != null, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            val appKey = pickFolderForAppKey
            if (appKey != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88030A18))
                        .clickable { pickFolderForAppKey = null },
                    contentAlignment = Alignment.Center,
                ) {
                    LiquidGlassSurface(
                        state = glassState,
                        shape = RoundedCornerShape(24.dp),
                        extraAlpha = 0.18f,
                        modifier = Modifier.width(250.dp),
                    ) {
                        Column {
                            Text(
                                "Choose Folder",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                            allFolders.forEach { folder ->
                                MenuDivider()
                                ContextRow(folder.title, Icons.Rounded.FolderOpen) {
                                    onAddAppToFolder(appKey, folder.id)
                                    pickFolderForAppKey = null
                                }
                            }
                        }
                    }
                }
            }
        }

        // Empty-Space Long-Press Quick Launcher Menu
        AnimatedVisibility(visible = showEmptyMenu, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x77030A18))
                    .clickable { showEmptyMenu = false },
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(24.dp),
                    extraAlpha = 0.18f,
                    modifier = Modifier.width(240.dp),
                ) {
                    Column {
                        ContextRow("Add Android Widget", Icons.Rounded.Widgets) {
                            showEmptyMenu = false
                            onAddWidget()
                        }
                        MenuDivider()
                        ContextRow(if (editMode) "Done Editing" else "Edit Home Screen", Icons.Rounded.GridView) {
                            editMode = !editMode
                            showEmptyMenu = false
                        }
                        MenuDivider()
                        ContextRow("Set Default Launcher", Icons.Rounded.Home) {
                            showEmptyMenu = false
                            onRequestDefaultHome()
                        }
                        MenuDivider()
                        ContextRow("Wallpaper & Glass Settings", Icons.Rounded.Tune) {
                            showEmptyMenu = false
                            onOpenSettings()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainHomePage(
    items: List<HomeItem>,
    appsByKey: Map<String, AppEntry>,
    gridCols: Int,
    prefs: AxiomPrefs,
    telemetry: DeviceTelemetry,
    clock: LiveClockState,
    glassState: LiquidGlassState,
    mediaState: MediaPlaybackState,
    weather: WeatherState,
    editMode: Boolean,
    headerGestureMod: Modifier,
    onDoneEdit: () -> Unit,
    onRequestDefaultHome: () -> Unit,
    onDismissHomeBanner: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (FolderEntry) -> Unit,
    onLongClickApp: (AppEntry, Int) -> Unit,
    onLongClickFolder: (FolderEntry, Int) -> Unit,
    onLongClickEmpty: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaNext: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = { if (editMode) onDoneEdit() },
                onLongClick = onLongClickEmpty,
            )
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Swipeable Live Clock Header (swiping down here opens Alerts / Search / Controls!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(headerGestureMod)
                .padding(top = 6.dp, start = 2.dp, end = 2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = clock.dateText,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (editMode) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            modifier = Modifier.clickable(onClick = onDoneEdit),
                        ) {
                            Text(
                                "Done",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    } else {
                        // Subtle quick-access pills for one-handed Control Center / Notifications
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            modifier = Modifier.size(30.dp).clickable(onClick = onOpenNotifications),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            modifier = Modifier.size(30.dp).clickable(onClick = onOpenControlCenter),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Control Center", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
            HollowGlassClock27(timeText = clock.timeText, glassState = glassState, fontSizeSp = 74f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Cloud, contentDescription = "Weather", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Text(
                        "${weather.tempC}° • ${weather.condition}",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (telemetry.dndEnabled) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = "Focus", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(15.dp))
                }
            }
        }

        // One-Tap Default Home Launcher Setup Banner (auto-hides once ROLE_HOME is held or dismissed)
        if (!telemetry.isDefaultLauncher && !prefs.dismissedHomeBanner) {
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(18.dp),
                tintOverride = Color(0xFF1E52A8),
                extraAlpha = 0.24f,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestDefaultHome),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        "Set AxiomOS as Default Home",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Enable", color = Color(0xFF8CD3FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp).clickable(onClick = onDismissHomeBanner),
                    )
                }
            }
        }

        // Compact Media Player Capsule
        MediaCapsule27(
            mediaState = mediaState,
            glassState = glassState,
            onPrev = onMediaPrev,
            onPlayPause = onMediaPlayPause,
            onNext = onMediaNext,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        // Real 4x2 (or 5x2) App + Folder Grid for Page 0
        HomeSlotGrid(
            items = items,
            appsByKey = appsByKey,
            columns = gridCols,
            iconStyle = prefs.iconStyle,
            glassState = glassState,
            editMode = editMode,
            onOpenApp = onOpenApp,
            onOpenFolder = onOpenFolder,
            onLongClickApp = onLongClickApp,
            onLongClickFolder = onLongClickFolder,
            modifier = Modifier.weight(1f).padding(top = 6.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridPage(
    pageNumber: Int,
    totalHomePages: Int,
    items: List<HomeItem>,
    appsByKey: Map<String, AppEntry>,
    gridCols: Int,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    editMode: Boolean,
    headerGestureMod: Modifier,
    onDoneEdit: () -> Unit,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (FolderEntry) -> Unit,
    onLongClickApp: (AppEntry, Int) -> Unit,
    onLongClickFolder: (FolderEntry, Int) -> Unit,
    onLongClickEmpty: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = { if (editMode) onDoneEdit() },
                onLongClick = onLongClickEmpty,
            )
            .padding(horizontal = 18.dp),
    ) {
        // Slim top swipe header for Alerts / Search / Control Center on every app page!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(headerGestureMod)
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Page $pageNumber of $totalHomePages",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            if (editMode) {
                LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.clickable(onClick = onDoneEdit)) {
                    Text("Done", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                }
            }
        }
        HomeSlotGrid(
            items = items,
            appsByKey = appsByKey,
            columns = gridCols,
            iconStyle = iconStyle,
            glassState = glassState,
            editMode = editMode,
            onOpenApp = onOpenApp,
            onOpenFolder = onOpenFolder,
            onLongClickApp = onLongClickApp,
            onLongClickFolder = onLongClickFolder,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HomeSlotGrid(
    items: List<HomeItem>,
    appsByKey: Map<String, AppEntry>,
    columns: Int,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    editMode: Boolean,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (FolderEntry) -> Unit,
    onLongClickApp: (AppEntry, Int) -> Unit,
    onLongClickFolder: (FolderEntry, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(items, columns) { items.chunked(columns) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        var flatIndex = 0
        for (rowItems in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in rowItems) {
                    val idx = flatIndex++
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        when (slot) {
                            is HomeItem.AppSlot -> {
                                val app = appsByKey[slot.appKey]
                                if (app != null) {
                                    GlassAppIconTile(
                                        app = app,
                                        iconStyle = iconStyle,
                                        glassState = glassState,
                                        jiggleMode = editMode,
                                        showLabel = true,
                                        iconSize = 56.dp,
                                        onClick = { onOpenApp(app) },
                                        onLongClick = { onLongClickApp(app, idx) },
                                    )
                                }
                            }
                            is HomeItem.FolderSlot -> {
                                GlassFolderTile(
                                    folder = slot.folder,
                                    appsByKey = appsByKey,
                                    glassState = glassState,
                                    jiggleMode = editMode,
                                    onClick = { onOpenFolder(slot.folder) },
                                    onLongClick = { onLongClickFolder(slot.folder, idx) },
                                )
                            }
                        }
                    }
                }
                // Fill remaining slots cleanly so icon spacing stays exact
                repeat((columns - rowItems.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TodayWidgetsPage(
    telemetry: DeviceTelemetry,
    weather: WeatherState,
    widgetIds: List<Int>,
    widgetHost: AxiomWidgetHost,
    glassState: LiquidGlassState,
    onAddWidget: () -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Today View", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.size(34.dp).clickable(onClick = onOpenNotifications)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Alerts", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.size(34.dp).clickable(onClick = onOpenControlCenter)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Controls", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Built-in Weather + Device Health Glass Widgets
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color(0xFF8CD3FF), modifier = Modifier.size(22.dp))
                        Text("${weather.tempC}°", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
                        Text(weather.condition, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
                        Text(weather.city, color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp, maxLines = 1)
                    }
                }
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenSettings),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color(0xFF34D36E), modifier = Modifier.size(16.dp))
                            Text("${telemetry.batteryPercent}%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Memory, null, tint = Color(0xFF64D2FF), modifier = Modifier.size(16.dp))
                            Text(String.format(Locale.US, "%.1f/%.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb), color = Color.White, fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Storage, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(16.dp))
                            Text(String.format(Locale.US, "%.0f/%.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb), color = Color.White, fontSize = 12.sp)
                        }
                        Text(if (glassState.lowRamMode) "Lite-Glass Active" else "Full Glass", color = Color(0xFF8CD3FF), fontSize = 10.sp)
                    }
                }
            }
        }

        // Real Android AppWidgetHost widgets
        items(widgetIds, key = { "widget_$it" }) { widgetId ->
            val hostView = remember(widgetId) { widgetHost.createHostView(context, widgetId) }
            if (hostView != null) {
                LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), horizontalArrangement = Arrangement.End) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove Widget",
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp).clickable { onRemoveWidget(widgetId) },
                            )
                        }
                        AndroidView(
                            factory = { hostView },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item {
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAddWidget),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Android Widget", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun EmbeddedAppLibraryPage(
    apps: List<AppEntry>,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    onOpenApp: (AppEntry) -> Unit,
    onLongClickApp: (AppEntry) -> Unit,
    onOpenSpotlight: () -> Unit,
) {
    val grouped = remember(apps) { apps.groupBy { it.category }.toSortedMap() }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("App Library", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("${apps.size} apps", color = Color.White.copy(alpha = 0.62f), fontSize = 13.sp)
        }
        LiquidGlassSurface(
            state = glassState,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clickable(onClick = onOpenSpotlight),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                Text("Search all apps…", color = Color.White.copy(alpha = 0.58f), fontSize = 14.sp)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            grouped.forEach { (category, list) ->
                item(key = "cat_$category") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(category, color = Color.White.copy(alpha = 0.78f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                        LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                list.chunked(4).forEach { rowApps ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowApps.forEach { app ->
                                            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                                GlassAppIconTile(
                                                    app = app,
                                                    iconStyle = iconStyle,
                                                    glassState = glassState,
                                                    jiggleMode = false,
                                                    showLabel = true,
                                                    iconSize = 52.dp,
                                                    onClick = { onOpenApp(app) },
                                                    onLongClick = { onLongClickApp(app) },
                                                )
                                            }
                                        }
                                        repeat((4 - rowApps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassFolderTile(
    folder: FolderEntry,
    appsByKey: Map<String, AppEntry>,
    glassState: LiquidGlassState,
    jiggleMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val previewApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }.take(4)
    }
    Column(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LiquidGlassSurface(
            state = glassState,
            shape = RoundedCornerShape(16.dp),
            extraAlpha = 0.14f,
            modifier = Modifier.size(56.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(7.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (r in 0..1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (c in 0..1) {
                            val app = previewApps.getOrNull(r * 2 + c)
                            if (app?.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)),
                                )
                            } else if (app != null) {
                                Box(
                                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(app.label.take(1).uppercase(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = folder.title,
            color = Color.White.copy(alpha = 0.96f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ExpandedFolderModal(
    folder: FolderEntry,
    appsByKey: Map<String, AppEntry>,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    editMode: Boolean,
    onRename: (String) -> Unit,
    onOpenApp: (AppEntry) -> Unit,
    onRemoveFromFolder: (String) -> Unit,
    onDissolve: () -> Unit,
    onDismiss: () -> Unit,
) {
    var titleDraft by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    val folderApps = remember(folder.appKeys, appsByKey) { folder.appKeys.mapNotNull { appsByKey[it] } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88030A18))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            BasicTextField(
                value = titleDraft,
                onValueChange = {
                    titleDraft = it
                    onRename(it)
                },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Color(0xFF64D2FF)),
                modifier = Modifier.fillMaxWidth(),
            )
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(32.dp),
                extraAlpha = 0.14f,
                showShadow = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = true, interactionSource = null, indication = null) {},
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    folderApps.chunked(3).forEach { rowApps ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowApps.forEach { app ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                    GlassAppIconTile(
                                        app = app,
                                        iconStyle = iconStyle,
                                        glassState = glassState,
                                        jiggleMode = editMode,
                                        showLabel = true,
                                        iconSize = 58.dp,
                                        onClick = { onOpenApp(app) },
                                        onLongClick = { onRemoveFromFolder(app.key) },
                                    )
                                }
                            }
                            repeat((3 - rowApps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Long-press app to move out",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                        )
                        Text(
                            "Ungroup",
                            color = Color(0xFFFF9F0A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onDissolve),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
}

@Composable
private fun ContextRow(
    label: String,
    icon: ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tint, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        Icon(icon, contentDescription = label, tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(17.dp))
    }
}

@Composable
fun MediaCapsule27(
    mediaState: MediaPlaybackState,
    glassState: LiquidGlassState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        state = glassState,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (mediaState.artBitmap != null) {
                    Image(
                        bitmap = mediaState.artBitmap.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFF7A33), Color(0xFF203864)))),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(mediaState.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(mediaState.artist, color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                    }
                    IconButton(onClick = onPlayPause, modifier = Modifier.size(34.dp)) {
                        Icon(if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                    }
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(mediaState.progress.coerceIn(0.02f, 1f))
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

/**
 * Lightweight, buttery-smooth App Icon Tile (ZERO per-tile shadows, ZERO double borders,
 * jiggle animation strictly OFF unless user activates Edit Mode!).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassAppIconTile(
    app: AppEntry,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    jiggleMode: Boolean,
    showLabel: Boolean,
    iconSize: Dp = 56.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jiggleAngle = if (jiggleMode && !glassState.lowRamMode) {
        val tr = rememberInfiniteTransition(label = "jiggle")
        val a by tr.animateFloat(-2f, 2f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "ang")
        a
    } else 0f

    val colorFilter = remember(iconStyle) {
        when (iconStyle) {
            IconStyle.DEFAULT -> null
            IconStyle.DARK -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.75f) })
            IconStyle.CLEAR -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            IconStyle.TINTED -> ColorFilter.tint(Color(0xFFD5EBFF))
        }
    }

    val tileTint = when (iconStyle) {
        IconStyle.DARK -> Color(0xFF0A101C)
        IconStyle.CLEAR -> Color.White.copy(alpha = 0.08f)
        IconStyle.TINTED -> Color(0xFF2B62A8)
        IconStyle.DEFAULT -> glassState.dominantTint
    }

    Column(
        modifier = modifier
            .graphicsLayer { rotationZ = jiggleAngle }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(15.dp),
                tintOverride = tileTint,
                showShadow = false,
                extraAlpha = if (iconStyle == IconStyle.DARK) 0.35f else 0.02f,
                modifier = Modifier.size(iconSize),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                    if (app.isBuiltInSettings) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFFCFD6E2), Color(0xFF7F8A9C)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color(0xFF1F2734), modifier = Modifier.size(iconSize * 0.5f))
                        }
                    } else if (app.iconBitmap != null) {
                        Image(
                            bitmap = app.iconBitmap.asImageBitmap(),
                            contentDescription = app.label,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            alpha = if (iconStyle == IconStyle.CLEAR) 0.85f else 1f,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(app.label.take(1).uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (app.badgeCount > 0 && !jiggleMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color(0xFFFF3B30))
                        .border(0.8.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .padding(horizontal = 4.5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (app.badgeCount > 99) "99+" else app.badgeCount.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (jiggleMode && !app.isBuiltInSettings) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xE63A3A3C))
                        .border(0.8.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                }
            }
        }

        if (showLabel) {
            Text(
                text = app.label,
                color = Color.White.copy(alpha = 0.96f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
