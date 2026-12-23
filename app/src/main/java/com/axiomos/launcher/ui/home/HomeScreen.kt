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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.AxiomPrefs
import com.axiomos.launcher.data.IconStyle
import com.axiomos.launcher.data.MediaPlaybackState
import com.axiomos.launcher.data.SwipeGestureLayout
import com.axiomos.launcher.data.WeatherState
import com.axiomos.launcher.ui.theme.GlassHaptics
import com.axiomos.launcher.ui.theme.HollowGlassClock27
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    prefs: AxiomPrefs,
    glassState: LiquidGlassState,
    mediaState: MediaPlaybackState,
    weather: WeatherState,
    dndEnabled: Boolean,
    onOpenApp: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSpotlight: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAppLibrary: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaNext: () -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var jiggleMode by remember { mutableStateOf(false) }
    var contextTarget by remember { mutableStateOf<AppEntry?>(null) }

    val timeText = remember { LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm")) }
    val dateText = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) }

    val visibleApps = remember(apps, prefs.hiddenPackages) {
        apps.filter { it.isBuiltInSettings || it.packageName !in prefs.hiddenPackages }
    }

    // Pick 4 clean dock apps (real phone/messages/chrome/camera if present + Settings fallback)
    val dockApps = remember(visibleApps) {
        val preferred = listOf("dialer", "phone", "messaging", "messages", "mms", "chrome", "browser", "camera")
        val picked = mutableListOf<AppEntry>()
        for (kw in preferred) {
            val found = visibleApps.firstOrNull { !it.isBuiltInSettings && it !in picked && (it.packageName.lowercase().contains(kw) || it.label.lowercase().contains(kw)) }
            if (found != null && picked.size < 4) picked.add(found)
        }
        for (a in visibleApps) {
            if (picked.size >= 4) break
            if (a !in picked) picked.add(a)
        }
        picked.take(4)
    }

    val gridApps = remember(visibleApps, dockApps) {
        val dockKeys = dockApps.map { it.key }.toSet()
        visibleApps.filter { it.key !in dockKeys }.take(20)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(prefs.swipeLayout) {
                var totalDy = 0f
                var startX = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        totalDy = 0f
                        startX = offset.x
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalDy += dragAmount
                    },
                    onDragEnd = {
                        if (totalDy > 90f) {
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
                        } else if (totalDy < -110f) {
                            GlassHaptics.tick(view)
                            onOpenAppLibrary()
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Block: Hollow Glass Clock + Date + Weather + Focus Icon
            Column(modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dateText,
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (jiggleMode) {
                        LiquidGlassSurface(
                            state = glassState,
                            shape = CircleShape,
                            modifier = Modifier.clickable {
                                GlassHaptics.confirm(view)
                                jiggleMode = false
                            },
                        ) {
                            Text(
                                text = "Done",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                HollowGlassClock27(timeText = timeText, glassState = glassState, fontSizeSp = 84f)
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = "Weather",
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${weather.tempC}° • ${weather.condition}",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (dndEnabled) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Focus active",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Hero Media Player Liquid Glass Capsule
            MediaCapsule27(
                mediaState = mediaState,
                glassState = glassState,
                onPrev = onMediaPrev,
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext,
                modifier = Modifier.padding(vertical = 10.dp),
            )

            // Responsive App Grid
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(prefs.gridColumns.coerceIn(4, 6)),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    userScrollEnabled = true,
                ) {
                    items(gridApps, key = { it.key }) { app ->
                        GlassAppIconTile(
                            app = app,
                            iconStyle = prefs.iconStyle,
                            glassState = glassState,
                            jiggleMode = jiggleMode,
                            showLabel = true,
                            onClick = {
                                GlassHaptics.tick(view)
                                if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                            },
                            onLongClick = {
                                GlassHaptics.confirm(view)
                                contextTarget = app
                            },
                        )
                    }
                }
            }

            // Bottom Search Pill + Floating Double-Layer Glass Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("Search", color = Color.White.copy(alpha = 0.94f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    LiquidGlassSurface(
                        state = glassState,
                        shape = CircleShape,
                        modifier = Modifier.clickable {
                            GlassHaptics.tick(view)
                            onOpenAppLibrary()
                        },
                    ) {
                        Icon(
                            Icons.Rounded.Apps,
                            contentDescription = "App Library",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(7.dp).size(16.dp),
                        )
                    }
                }

                // Floating iOS 27 Glass Dock
                LiquidGlassSurface(
                    state = glassState,
                    shape = RoundedCornerShape(32.dp),
                    extraAlpha = 0.04f,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dockApps.forEach { app ->
                            GlassAppIconTile(
                                app = app,
                                iconStyle = prefs.iconStyle,
                                glassState = glassState,
                                jiggleMode = jiggleMode,
                                showLabel = false,
                                iconSize = 58.dp,
                                onClick = {
                                    GlassHaptics.tick(view)
                                    if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                                },
                                onLongClick = {
                                    GlassHaptics.confirm(view)
                                    contextTarget = app
                                },
                            )
                        }
                    }
                }
            }
        }

        // Haptic Touch Long-Press Context Menu Overlay
        AnimatedVisibility(
            visible = contextTarget != null,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f),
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (target.badgeCount > 0) {
                            LiquidGlassSurface(state = glassState, shape = CircleShape) {
                                Text(
                                    "${target.badgeCount} unread",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }
                        GlassAppIconTile(
                            app = target,
                            iconStyle = prefs.iconStyle,
                            glassState = glassState,
                            jiggleMode = false,
                            showLabel = false,
                            iconSize = 72.dp,
                            onClick = { contextTarget = null },
                            onLongClick = {},
                        )
                        LiquidGlassSurface(
                            state = glassState,
                            shape = RoundedCornerShape(24.dp),
                            extraAlpha = 0.12f,
                            modifier = Modifier.width(236.dp),
                        ) {
                            Column {
                                ContextRow("Edit Home Screen", Icons.Rounded.GridView) {
                                    jiggleMode = true
                                    contextTarget = null
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                                ContextRow("App Info", Icons.Rounded.Info) {
                                    contextTarget = null
                                    if (target.isBuiltInSettings) onOpenSettings() else onAppInfo(target)
                                }
                                if (!target.isBuiltInSettings) {
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                                    ContextRow("Hide App", Icons.Rounded.VisibilityOff) {
                                        contextTarget = null
                                        onHideApp(target)
                                    }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                                    ContextRow("Remove App", Icons.Rounded.Delete, tint = Color(0xFFFF6961)) {
                                        contextTarget = null
                                        onUninstallApp(target)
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

@Composable
private fun ContextRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Icon(icon, contentDescription = label, tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(18.dp))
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
        shape = RoundedCornerShape(30.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (mediaState.artBitmap != null) {
                    Image(
                        bitmap = mediaState.artBitmap.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFF7A33), Color(0xFFFFB347), Color(0xFF203864), Color(0xFF0A162C)),
                                ),
                            ),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaState.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = mediaState.artist,
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                    }
                    IconButton(onClick = onPlayPause, modifier = Modifier.size(38.dp)) {
                        Icon(
                            if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(mediaState.progress.coerceIn(0.03f, 1f))
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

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
    val jiggleAngle = if (jiggleMode) {
        val tr = rememberInfiniteTransition(label = "jiggle")
        val a by tr.animateFloat(-2.2f, 2.2f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "ang")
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
        IconStyle.CLEAR -> Color(0xFFFFFFFF).copy(alpha = 0.08f)
        IconStyle.TINTED -> Color(0xFF2B62A8)
        IconStyle.DEFAULT -> glassState.dominantTint
    }

    Column(
        modifier = modifier
            .graphicsLayer { rotationZ = jiggleAngle }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box {
            LiquidGlassSurface(
                state = glassState,
                shape = RoundedCornerShape(16.dp),
                tintOverride = tileTint,
                extraAlpha = if (iconStyle == IconStyle.DARK) 0.35f else 0.02f,
                modifier = Modifier.size(iconSize),
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(7.dp), contentAlignment = Alignment.Center) {
                    if (app.isBuiltInSettings) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.verticalGradient(listOf(Color(0xFFCFD6E2), Color(0xFF7F8A9C))),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = Color(0xFF1F2734),
                                modifier = Modifier.size(iconSize * 0.5f),
                            )
                        }
                    } else if (app.iconBitmap != null) {
                        Image(
                            bitmap = app.iconBitmap.asImageBitmap(),
                            contentDescription = app.label,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            alpha = if (iconStyle == IconStyle.CLEAR) 0.85f else 1f,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = app.label.take(1).uppercase(),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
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
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (app.badgeCount > 99) "99+" else app.badgeCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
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
                        .background(Color(0xE63A3A3C))
                        .border(0.8.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }

        if (showLabel) {
            Text(
                text = app.label,
                color = Color.White.copy(alpha = 0.96f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
