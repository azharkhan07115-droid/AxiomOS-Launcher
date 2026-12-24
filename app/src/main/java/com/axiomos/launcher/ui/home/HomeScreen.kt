package com.axiomos.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.axiomos.launcher.ui.theme.AxiomMachinedSettingsIcon
import com.axiomos.launcher.ui.theme.AxiomMediaDiscArt
import com.axiomos.launcher.ui.theme.ContinuousSquircleShape
import com.axiomos.launcher.ui.theme.GlassHaptics
import com.axiomos.launcher.ui.theme.HollowGlassClock27
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import com.axiomos.launcher.ui.theme.LiveClockState
import com.axiomos.launcher.ui.theme.PremiumTextShadow
import com.axiomos.launcher.ui.theme.axiomPressScale
import com.axiomos.launcher.ui.theme.createSquirclePath
import kotlinx.coroutines.launch
import java.util.Locale

private val AppSquircleShape = ContinuousSquircleShape(0.228f)
private val MiniSquircleShape = ContinuousSquircleShape(0.24f)

private sealed interface ContextMenuTarget {
    data class AppTarget(
        val app: AppEntry,
        val pageIndex: Int,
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
 * ULTRA-PREMIUM AxiomOS Launcher v3.0 Home Screen:
 * - Full-bleed G2 Continuous-Curvature iOS Squircle icons (ZERO box-inside-box clutter!)
 * - Machined brushed-titanium dual-gear Settings icon
 * - Sculpted starlight gradient clock (zero jagged outlines)
 * - Concentric floating optical glass Dock with micro-quartz grain & caustic bevels
 * - Real HorizontalPager: Today View (AppWidgetHost) -> Main Home -> All Apps -> App Library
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

    val totalPages = homePages.size + 2
    val appLibraryPageIndex = totalPages - 1
    val gridCols = prefs.gridColumns.coerceIn(4, 5)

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
                if (totalDy > 68f) {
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
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.weight(1f).fillMaxWidth(),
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

            // Bottom Optical Page Indicator + Search Pill + Concentric Floating Glass Dock
            if (pagerState.currentPage != appLibraryPageIndex) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp, top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Delicate Optical Search Capsule
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            extraAlpha = 0.04f,
                            modifier = Modifier.clickable {
                                GlassHaptics.tick(view)
                                onOpenSpotlight()
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(12.5.dp))
                                Text(
                                    "Search",
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.1.sp,
                                )
                            }
                        }

                        // Sculpted animated Page Indicator Capsule (active page smoothly expands!)
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            extraAlpha = -0.02f,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.5.dp),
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
                                            modifier = Modifier.size(10.5.dp).clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                        )
                                    } else if (isLib) {
                                        Icon(
                                            Icons.Rounded.Apps,
                                            contentDescription = "App Library",
                                            tint = if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                                            modifier = Modifier.size(10.5.dp).clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                        )
                                    } else {
                                        val dotW by animateDpAsState(
                                            targetValue = if (selected) 15.dp else 5.dp,
                                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
                                            label = "pageDotWidth",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(dotW)
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) Color.White else Color.White.copy(alpha = 0.38f))
                                                .clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // CONCENTRIC FLOATING OPTICAL GLASS DOCK (R_outer = R_icon + padding -> 28.dp!)
                    if (dockApps.isNotEmpty()) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = RoundedCornerShape(30.dp),
                            extraAlpha = 0.06f,
                            showShadow = true,
                            showGrain = true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                dockApps.forEach { app ->
                                    GlassAppIconTile(
                                        app = app,
                                        iconStyle = prefs.iconStyle,
                                        glassState = glassState,
                                        jiggleMode = editMode,
                                        showLabel = false,
                                        iconSize = 60.dp,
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

        // Expanded Glass Folder Overlay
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
                        .background(Color(0x8A020612))
                        .clickable { contextTarget = null },
                    contentAlignment = Alignment.Center,
                ) {
                    when (target) {
                        is ContextMenuTarget.AppTarget -> {
                            val app = target.app
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                GlassAppIconTile(
                                    app = app,
                                    iconStyle = prefs.iconStyle,
                                    glassState = glassState,
                                    jiggleMode = false,
                                    showLabel = true,
                                    iconSize = 72.dp,
                                    onClick = { contextTarget = null },
                                    onLongClick = {},
                                )
                                LiquidGlassSurface(
                                    state = glassState,
                                    shape = RoundedCornerShape(24.dp),
                                    extraAlpha = 0.22f,
                                    showShadow = true,
                                    showGrain = true,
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
                                extraAlpha = 0.22f,
                                showShadow = true,
                                showGrain = true,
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

        AnimatedVisibility(visible = pickFolderForAppKey != null, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            val appKey = pickFolderForAppKey
            if (appKey != null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0x88030A18)).clickable { pickFolderForAppKey = null },
                    contentAlignment = Alignment.Center,
                ) {
                    LiquidGlassSurface(
                        state = glassState,
                        shape = RoundedCornerShape(24.dp),
                        extraAlpha = 0.22f,
                        showShadow = true,
                        modifier = Modifier.width(250.dp),
                    ) {
                        Column {
                            Text("Choose Folder", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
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

        AnimatedVisibility(visible = showEmptyMenu, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x77030A18)).clickable { showEmptyMenu = false },
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(24.dp),
                    extraAlpha = 0.22f,
                    showShadow = true,
                    modifier = Modifier.width(248.dp),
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
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Serene, Apple-Keynote Clock Header with generous negative space
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(headerGestureMod)
                .padding(top = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = clock.dateText,
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp,
                        shadow = PremiumTextShadow,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (editMode) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            extraAlpha = 0.14f,
                            modifier = Modifier.clickable(onClick = onDoneEdit),
                        ) {
                            Text("Done", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.5.dp))
                        }
                    } else {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            extraAlpha = -0.02f,
                            modifier = Modifier.size(30.dp).clickable(onClick = onOpenNotifications),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(14.5.dp))
                            }
                        }
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            extraAlpha = -0.02f,
                            modifier = Modifier.size(30.dp).clickable(onClick = onOpenControlCenter),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Control Center", tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(14.5.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            HollowGlassClock27(timeText = clock.timeText, glassState = glassState, fontSizeSp = 84f)

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Cloud, contentDescription = "Weather", tint = Color(0xFFEAF3FF), modifier = Modifier.size(15.dp))
                    Text(
                        "${weather.tempC}°  ·  ${weather.condition}",
                        style = TextStyle(
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.15.sp,
                            shadow = PremiumTextShadow,
                        ),
                    )
                }
                if (telemetry.dndEnabled) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = "Focus", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(14.dp))
                }
            }
        }

        // Sleek dismissible Default Home banner (auto-disappears once ROLE_HOME is held)
        if (!telemetry.isDefaultLauncher && !prefs.dismissedHomeBanner) {
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(18.dp),
                tintOverride = Color(0xFF143C7E),
                extraAlpha = 0.24f,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onRequestDefaultHome),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                    Text("Set AxiomOS as Default Home", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("Enable", color = Color(0xFF9CD8FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(15.dp).clickable(onClick = onDismissHomeBanner))
                }
            }
        }

        // Refined Optical Media Capsule
        MediaCapsule27(
            mediaState = mediaState,
            glassState = glassState,
            onPrev = onMediaPrev,
            onPlayPause = onMediaPlayPause,
            onNext = onMediaNext,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        // Full-bleed Continuous-Squircle 4x2 (or 5x2) App + Folder Grid
        HomeSlotGrid(
            items = items,
            appsByKey = appsByKey,
            columns = gridCols,
            iconStyle = prefs.iconStyle,
            glassState = glassState,
            editMode = editMode,
            iconSize = 60.dp,
            onOpenApp = onOpenApp,
            onOpenFolder = onOpenFolder,
            onLongClickApp = onLongClickApp,
            onLongClickFolder = onLongClickFolder,
            modifier = Modifier.weight(1f).padding(top = 10.dp),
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
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(headerGestureMod).padding(top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "PAGE $pageNumber OF $totalHomePages",
                style = TextStyle(color = Color.White.copy(alpha = 0.56f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, shadow = PremiumTextShadow),
            )
            if (editMode) {
                LiquidGlassSurface(state = glassState, shape = CircleShape, extraAlpha = 0.14f, modifier = Modifier.clickable(onClick = onDoneEdit)) {
                    Text("Done", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp))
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
            iconSize = 59.dp,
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
    iconSize: Dp,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (FolderEntry) -> Unit,
    onLongClickApp: (AppEntry, Int) -> Unit,
    onLongClickFolder: (FolderEntry, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(items, columns) { items.chunked(columns) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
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
                                        iconSize = iconSize,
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
                                    iconSize = iconSize,
                                    onClick = { onOpenFolder(slot.folder) },
                                    onLongClick = { onLongClickFolder(slot.folder, idx) },
                                )
                            }
                        }
                    }
                }
                repeat((columns - rowItems.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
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
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Today",
                    style = TextStyle(color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, shadow = PremiumTextShadow),
                )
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

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(26.dp), showGrain = true, modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = Color(0xFF9CD8FF), modifier = Modifier.size(24.dp))
                        Text("${weather.tempC}°", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Thin, letterSpacing = (-1.5).sp)
                        Text(weather.condition, color = Color.White.copy(alpha = 0.88f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Text(weather.city, color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, maxLines = 1)
                    }
                }
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(26.dp),
                    showGrain = true,
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenSettings),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color(0xFF34D36E), modifier = Modifier.size(16.dp))
                            Text("${telemetry.batteryPercent}%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.Memory, null, tint = Color(0xFF7CC8FF), modifier = Modifier.size(16.dp))
                            Text(String.format(Locale.US, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb), color = Color.White, fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.Storage, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(16.dp))
                            Text(String.format(Locale.US, "%.0f / %.0f GB", telemetry.storageUsedGb, telemetry.storageTotalGb), color = Color.White, fontSize = 12.sp)
                        }
                        Text(
                            if (glassState.lowRamMode) "LITE-GLASS ENGINE" else "FULL OPTICAL GLASS",
                            color = Color(0xFF9CD8FF),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
            }
        }

        items(widgetIds, key = { "widget_$it" }) { widgetId ->
            val hostView = remember(widgetId) { widgetHost.createHostView(context, widgetId) }
            if (hostView != null) {
                LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(26.dp), showGrain = true, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), horizontalArrangement = Arrangement.End) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove Widget", tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(16.dp).clickable { onRemoveWidget(widgetId) })
                        }
                        AndroidView(factory = { hostView }, modifier = Modifier.fillMaxWidth())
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
                    Text("Add Android Widget", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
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
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "App Library",
                style = TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, shadow = PremiumTextShadow),
            )
            Text("${apps.size} apps", color = Color.White.copy(alpha = 0.60f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
        LiquidGlassSurface(
            state = glassState,
            shape = CircleShape,
            extraAlpha = 0.04f,
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).clickable(onClick = onOpenSpotlight),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.68f), modifier = Modifier.size(16.dp))
                Text("Search apps…", color = Color.White.copy(alpha = 0.58f), fontSize = 14.sp)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
        ) {
            grouped.forEach { (category, list) ->
                item(key = "cat_$category") {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            category.uppercase(),
                            style = TextStyle(color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp, shadow = PremiumTextShadow),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                        LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(26.dp), showGrain = true, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                                                    iconSize = 56.dp,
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
    iconSize: Dp = 60.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val previewApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }.take(4)
    }
    Column(
        modifier = Modifier
            .axiomPressScale(interactionSource, 0.90f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LiquidGlassSurface(
            state = glassState,
            shape = AppSquircleShape,
            extraAlpha = 0.14f,
            modifier = Modifier.size(iconSize),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                for (r in 0..1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (c in 0..1) {
                            val app = previewApps.getOrNull(r * 2 + c)
                            if (app?.isBuiltInSettings == true) {
                                Box(Modifier.size(iconSize * 0.32f).clip(MiniSquircleShape)) {
                                    AxiomMachinedSettingsIcon()
                                }
                            } else if (app?.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(iconSize * 0.32f).clip(MiniSquircleShape),
                                )
                            } else if (app != null) {
                                Box(
                                    modifier = Modifier.size(iconSize * 0.32f).clip(MiniSquircleShape).background(Color.White.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(app.label.take(1).uppercase(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(Modifier.size(iconSize * 0.32f))
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = folder.title,
            style = TextStyle(color = Color.White.copy(alpha = 0.96f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium, shadow = PremiumTextShadow),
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
        modifier = Modifier.fillMaxSize().background(Color(0x88020714)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            BasicTextField(
                value = titleDraft,
                onValueChange = {
                    titleDraft = it
                    onRename(it)
                },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp, textAlign = TextAlign.Center, shadow = PremiumTextShadow),
                cursorBrush = SolidColor(Color(0xFF8CD3FF)),
                modifier = Modifier.fillMaxWidth(),
            )
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(36.dp),
                extraAlpha = 0.14f,
                showShadow = true,
                showGrain = true,
                modifier = Modifier.fillMaxWidth().clickable(enabled = true, interactionSource = null, indication = null) {},
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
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
                                        iconSize = 62.dp,
                                        onClick = { onOpenApp(app) },
                                        onLongClick = { onRemoveFromFolder(app.key) },
                                    )
                                }
                            }
                            repeat((3 - rowApps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Long-press app to move out", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                        Text("Ungroup", color = Color(0xFFFFB347), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onDissolve))
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.12f))
}

@Composable
private fun ContextRow(
    label: String,
    icon: ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tint, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        Icon(icon, contentDescription = label, tint = tint.copy(alpha = 0.90f), modifier = Modifier.size(17.dp))
    }
}

/**
 * Cinema-grade Optical Media Player Capsule:
 * Custom procedural twilight vinyl disc art when idle, slender glowing scrub line,
 * micro-quartz grain & razor-crisp hairline caustic rim!
 */
@Composable
fun MediaCapsule27(
    mediaState: MediaPlaybackState,
    glassState: LiquidGlassState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artShape = ContinuousSquircleShape(0.22f)
    LiquidGlassSurface(
        state = glassState,
        shape = RoundedCornerShape(26.dp),
        extraAlpha = 0.04f,
        showGrain = true,
        showShadow = !glassState.effectiveLite,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(artShape)
                        .border(0.6.dp, Color.White.copy(alpha = 0.28f), artShape),
                ) {
                    if (mediaState.artBitmap != null) {
                        Image(
                            bitmap = mediaState.artBitmap.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        AxiomMediaDiscArt(isPlaying = mediaState.isPlaying)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        mediaState.title,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        mediaState.artist,
                        color = Color.White.copy(alpha = 0.64f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onPlayPause, modifier = Modifier.size(34.dp)) {
                        Icon(if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                    }
                }
            }
            // Precision slender frosted scrub track
            Box(
                modifier = Modifier.fillMaxWidth().height(2.8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(mediaState.progress.coerceIn(0.02f, 1f))
                        .height(2.8.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color(0xFFCDE6FF), Color.White))),
                )
            }
        }
    }
}

/**
 * UNBELIEVABLE FULL-BLEED G2 CONTINUOUS-SQUIRCLE APP ICON:
 * - ZERO ugly box-inside-a-box padding!
 * - 100% full-bleed crisp 144–192px adaptive artwork
 * - Directional micro top-specular bevel + razor-thin dark perimeter cut drawn directly on top
 * - Custom machined brushed-titanium dual-gear `Settings` icon
 * - Tactile physical spring press-bounce (0.90x scale)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassAppIconTile(
    app: AppEntry,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    jiggleMode: Boolean,
    showLabel: Boolean,
    iconSize: Dp = 60.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val jiggleAngle = if (jiggleMode && !glassState.lowRamMode) {
        val tr = rememberInfiniteTransition(label = "jiggle")
        val a by tr.animateFloat(-1.8f, 1.8f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "ang")
        a
    } else 0f

    val colorFilter = remember(iconStyle) {
        when (iconStyle) {
            IconStyle.DEFAULT -> null
            IconStyle.DARK -> ColorFilter.colorMatrix(
                ColorMatrix().apply {
                    setToSaturation(0.88f)
                    this[0, 0] = 0.88f; this[1, 1] = 0.88f; this[2, 2] = 0.90f
                },
            )
            IconStyle.CLEAR -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.08f) })
            IconStyle.TINTED -> ColorFilter.tint(Color(0xFFCFE6FF))
        }
    }

    Column(
        modifier = modifier
            .graphicsLayer { rotationZ = jiggleAngle }
            .axiomPressScale(interactionSource, 0.90f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.5.dp),
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(AppSquircleShape)
                    .drawWithContent {
                        // Draw rich dark glass base strictly for Clear / Dark / Tinted variants
                        if (iconStyle == IconStyle.CLEAR) {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color(0x52FFFFFF), Color(0x1EA6C6ED), Color(0x360C1E3C)),
                                ),
                            )
                        } else if (iconStyle == IconStyle.DARK) {
                            drawRect(
                                Brush.verticalGradient(listOf(Color(0xFF282E3B), Color(0xFF10141C))),
                            )
                        }
                        drawContent()

                        // Precision optical lens finish: ultra-subtle top-left specular gleam + razor dark cut
                        val sq = createSquirclePath(size.width, size.height, 0.228f)
                        val glossBrush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = if (iconStyle == IconStyle.CLEAR) 0.56f else 0.26f),
                            0.24f to Color.White.copy(alpha = 0.05f),
                            0.72f to Color.Transparent,
                            1f to Color(0xFFB5DCFF).copy(alpha = if (iconStyle == IconStyle.CLEAR) 0.30f else 0.12f),
                        )
                        drawPath(sq, brush = glossBrush, style = Stroke(width = 1.0.dp.toPx()))
                        drawPath(sq, color = Color.Black.copy(alpha = 0.22f), style = Stroke(width = 0.6.dp.toPx()))
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (app.isBuiltInSettings) {
                    AxiomMachinedSettingsIcon(
                        darkMode = iconStyle == IconStyle.DARK,
                        clearGlass = iconStyle == IconStyle.CLEAR,
                    )
                } else if (app.iconBitmap != null) {
                    Image(
                        bitmap = app.iconBitmap.asImageBitmap(),
                        contentDescription = app.label,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        alpha = when (iconStyle) {
                            IconStyle.CLEAR -> 0.80f
                            IconStyle.TINTED -> 0.92f
                            else -> 1f
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3E5A8A), Color(0xFF14223D)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(app.label.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Crisp jewel-red iOS notification badge
            if (app.badgeCount > 0 && !jiggleMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFFF4D42), Color(0xFFE02B20))))
                        .border(0.8.dp, Color.White.copy(alpha = 0.52f), CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (app.badgeCount > 99) "99+" else app.badgeCount.toString(),
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (jiggleMode && !app.isBuiltInSettings) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xE8323640))
                        .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
            }
        }

        if (showLabel) {
            Text(
                text = app.label,
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.96f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.05.sp,
                    shadow = PremiumTextShadow,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
