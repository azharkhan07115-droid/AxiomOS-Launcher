package com.axiomos.launcher.ui.spotlight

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.axiomos.launcher.data.AppEntry
import com.axiomos.launcher.data.IconStyle
import com.axiomos.launcher.nativecore.AxiomRustBridge
import com.axiomos.launcher.system.DeviceController
import com.axiomos.launcher.ui.home.GlassAppIconTile
import com.axiomos.launcher.ui.theme.LiquidGlassState
import com.axiomos.launcher.ui.theme.LiquidGlassSurface
import com.axiomos.launcher.ui.theme.SiriOrb27
import java.text.DecimalFormat

/**
 * iOS 27 Search & AI Overlay powered by native Rust fuzzy search & safe math evaluator.
 */
@Composable
fun SpotlightScreen(
    apps: List<AppEntry>,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    onOpenApp: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val mathResult = remember(query) {
        AxiomRustBridge.evalMath(query)
    }

    val rankedApps = remember(query, apps) {
        if (query.isBlank()) {
            apps.take(8)
        } else {
            apps.map { app -> app to AxiomRustBridge.fuzzyScore(query, app.label) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
                .map { it.first }
                .take(8)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Floating iOS 27 capsule search bar with Siri AI Orb
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Search or Ask AI...", color = Color.White.copy(alpha = 0.56f), fontSize = 15.sp)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(Color(0xFF64D2FF)),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SiriOrb27(size = 20.dp, animate = true)
                }
            }
            LiquidGlassSurface(
                state = glassState,
                shape = CircleShape,
                modifier = Modifier.size(42.dp).clickable(onClick = onClose),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Instant Rust Math Calculator Card
        if (mathResult != null) {
            val formatted = remember(mathResult) { DecimalFormat("#,##0.######").format(mathResult) }
            LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(28.dp))
                    Column {
                        Text(formatted, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Computed locally by Rust core • $query", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                    }
                }
            }
        }

        // Top Suggestions Grid
        Text(
            if (query.isBlank()) "TOP SUGGESTIONS" else "APPS (${rankedApps.size})",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
        LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.height(if (rankedApps.size > 4) 204.dp else 108.dp),
            ) {
                items(rankedApps, key = { it.key }) { app ->
                    GlassAppIconTile(
                        app = app,
                        iconStyle = iconStyle,
                        glassState = glassState,
                        jiggleMode = false,
                        showLabel = true,
                        iconSize = 54.dp,
                        onClick = {
                            if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                            onClose()
                        },
                        onLongClick = {},
                    )
                }
            }
        }

        // Quick Actions
        Text("QUICK ACTIONS", color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
        LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column {
                ActionRow("Toggle Flashlight", Icons.Rounded.FlashlightOn, Color(0xFFFFD60A)) {
                    DeviceController.toggleTorch(context)
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                ActionRow("Device Settings", Icons.Rounded.Settings, Color(0xFF98989D)) {
                    onOpenSettings()
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                ActionRow("Wi-Fi Settings", Icons.Rounded.Public, Color(0xFF0A84FF)) {
                    DeviceController.openSettingsAction(context, Settings.ACTION_WIFI_SETTINGS)
                }
                if (query.isNotBlank()) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    ActionRow("Search Web for \"$query\"", Icons.Rounded.Search, Color(0xFF30D158)) {
                        DeviceController.openWebSearch(context, query)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * Auto-categorized iOS 27 App Library screen (swipe up or tap App Library pill).
 */
@Composable
fun AppLibraryScreen(
    apps: List<AppEntry>,
    iconStyle: IconStyle,
    glassState: LiquidGlassState,
    onOpenApp: (AppEntry) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(apps) {
        apps.groupBy { it.category }.toSortedMap()
    }
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("App Library", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            LiquidGlassSurface(state = glassState, shape = CircleShape, modifier = Modifier.size(38.dp).clickable(onClick = onClose)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            grouped.forEach { (category, list) ->
                item(key = category) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(category, color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                        LiquidGlassSurface(state = glassState, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.height((((list.size + 3) / 4).coerceAtLeast(1) * 96).dp),
                                userScrollEnabled = false,
                            ) {
                                items(list, key = { it.key }) { app ->
                                    GlassAppIconTile(
                                        app = app,
                                        iconStyle = iconStyle,
                                        glassState = glassState,
                                        jiggleMode = false,
                                        showLabel = true,
                                        iconSize = 54.dp,
                                        onClick = {
                                            if (app.isBuiltInSettings) onOpenSettings() else onOpenApp(app)
                                            onClose()
                                        },
                                        onLongClick = {},
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
