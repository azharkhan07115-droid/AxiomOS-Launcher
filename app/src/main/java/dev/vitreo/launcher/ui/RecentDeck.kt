package dev.vitreo.launcher.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import dev.vitreo.launcher.core.HomeEntry
import dev.vitreo.launcher.data.AppRecord
import kotlin.math.abs

/** Local launch history only. No task snapshots or access to other apps' private views. */
@Composable
internal fun RecentDeck(history: List<String>, apps: Map<String, AppRecord>, close: () -> Unit,
    open: (String) -> Unit, space: () -> Unit, search: () -> Unit) {
    val records = remember(history, apps) { history.distinct().mapNotNull(apps::get) }
    val pager = rememberPagerState { records.size }
    val animate = !LocalGlass.current.appearance.reducedEffects
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xba091429), Color(0xe0051021))))
        .safeDrawingPadding().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent apps", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = close, modifier = Modifier.background(Color(0x22ffffff), CircleShape)) {
                Icon(Icons.Outlined.Close, "Close recent apps", tint = Color.White)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (records.isEmpty()) {
                Column(Modifier.padding(30.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.FilterNone, null, Modifier.size(44.dp), tint = Color.White)
                    Text("Apps you open from AxiomOS appear here.", Modifier.padding(16.dp),
                        color = Color.White, fontSize = 17.sp, textAlign = TextAlign.Center)
                    FilledTonalButton(onClick = search) { Text("Find an app") }
                }
            } else {
                val width = minOf(maxWidth * .73f, 340.dp)
                val height = minOf(maxHeight * .87f, width * 1.35f)
                val icon = minOf(width * .45f, height * .43f, 114.dp)
                HorizontalPager(pager, Modifier.fillMaxWidth().height(height), pageSpacing = 14.dp,
                    contentPadding = PaddingValues(horizontal = (maxWidth - width) / 2),
                    key = { records[it].id }) { index ->
                    val record = records[index]
                    GlassPanel(Modifier.fillMaxSize().graphicsLayer {
                        if (animate) {
                            val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
                            scaleX = 1f - .08f * distance
                            scaleY = scaleX
                            alpha = 1f - .3f * distance
                        }
                    }.clickable { open(record.id) }, radius = 36f, tint = .54f, contentColor = Color.White) {
                        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33142645), Color(0xc1091427))))
                            .padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            EntryIcon(HomeEntry.App(record.id), apps, icon)
                            Text(record.label, Modifier.padding(top = 14.dp), fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, color = Color.White,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (height > 240.dp) Text("Open app", color = Color.White.copy(alpha = .78f),
                                fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
        if (records.size > 1) Text("${pager.currentPage + 1} / ${records.size}", color = Color.White,
            fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
        GlassPanel(Modifier.clickable(onClick = space), radius = 26f, tint = .28f, contentColor = Color.White) {
            Row(Modifier.padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp), tint = Color.White)
                Text("Axiom Space", Modifier.padding(start = 8.dp), color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}
