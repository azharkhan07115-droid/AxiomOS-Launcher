package com.axiomos.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads installed apps asynchronously off the main thread, categorizes them for the
 * iOS 27 App Library, caches rasterized icon bitmaps in an `LruCache`, and provides
 * AxiomOS's built-in iOS 27 Device Settings Hub entry.
 */
class AppRepository(private val context: Context) {
    // Byte-capped LRU cache (~7 MB max) so 150+ installed apps stay silky without OOM pressure on 4 GB phones
    private val iconCache = object : LruCache<String, Bitmap>(7 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    suspend fun loadApps(badgeMap: Map<String, Int> = emptyMap()): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)

        val builtInSettings = AppEntry(
            packageName = context.packageName,
            activityName = "AxiomDeviceSettings",
            label = "Settings",
            category = "Utilities",
            isBuiltInSettings = true,
            badgeCount = 0,
            iconBitmap = null,
        )

        val apps = resolved
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val act = info.activityInfo.name
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                val category = classify(pkg, label, appInfo)
                val bmp = iconCache.get(pkg) ?: runCatching {
                    drawableToBitmap(info.loadIcon(pm), 120)
                }.getOrNull()?.also { iconCache.put(pkg, it) }

                AppEntry(
                    packageName = pkg,
                    activityName = act,
                    label = label,
                    category = category,
                    badgeCount = badgeMap[pkg] ?: 0,
                    iconBitmap = bmp,
                )
            }
            .sortedBy { it.label.lowercase() }

        listOf(builtInSettings) + apps
    }

    private fun classify(pkg: String, label: String, info: ApplicationInfo?): String {
        val p = pkg.lowercase()
        val l = label.lowercase()
        return when {
            p.contains("whatsapp") || p.contains("telegram") || p.contains("instagram") ||
                p.contains("discord") || p.contains("snapchat") || p.contains("twitter") ||
                p.contains("facebook") || p.contains("threads") || p.contains("reddit") ||
                info?.category == ApplicationInfo.CATEGORY_SOCIAL -> "Social"
            p.contains("youtube") || p.contains("spotify") || p.contains("netflix") ||
                p.contains("music") || p.contains("twitch") || p.contains("photos") ||
                p.contains("gallery") || info?.category == ApplicationInfo.CATEGORY_VIDEO ||
                info?.category == ApplicationInfo.CATEGORY_AUDIO -> "Entertainment"
            info?.category == ApplicationInfo.CATEGORY_GAME || p.contains("game") -> "Games"
            p.contains("mail") || p.contains("gmail") || p.contains("calendar") ||
                p.contains("docs") || p.contains("notes") || p.contains("drive") ||
                p.contains("slack") || p.contains("office") ||
                info?.category == ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
            l.contains("phone") || l.contains("message") || l.contains("chrome") ||
                l.contains("camera") || l.contains("clock") || l.contains("calc") ||
                l.contains("file") || l.contains("setting") -> "Utilities"
            else -> "Utilities"
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bmp
    }
}
