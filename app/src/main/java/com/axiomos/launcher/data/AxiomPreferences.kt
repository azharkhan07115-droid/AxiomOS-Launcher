package com.axiomos.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.axiomos.launcher.nativecore.AxiomRustBridge
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Base64

private val Context.axiomDataStore: DataStore<Preferences> by preferencesDataStore(name = "axiomos_prefs")

class AxiomPreferences(private val context: Context) {
    private object Keys {
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val SWIPE_LAYOUT = stringPreferencesKey("swipe_layout")
        val WALLPAPER_MODE = stringPreferencesKey("wallpaper_mode")
        val CUSTOM_WP_URI = stringPreferencesKey("custom_wp_uri")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val INCREASE_CONTRAST = booleanPreferencesKey("increase_contrast")
        val BATTERY_AUTO_FROST = booleanPreferencesKey("battery_auto_frost")
        val GYRO_PARALLAX = booleanPreferencesKey("gyro_parallax")
        val SHOW_PERF_HUD = booleanPreferencesKey("show_perf_hud")
        val IOS26_GYRO_GLOSS = booleanPreferencesKey("ios26_gyro_gloss")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val DOCK_PKGS = stringPreferencesKey("dock_pkgs")
        val HIDDEN_PKGS = stringSetPreferencesKey("hidden_pkgs")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
    }

    val prefsFlow: Flow<AxiomPrefs> = context.axiomDataStore.data.map { p ->
        AxiomPrefs(
            glassIntensity = p[Keys.GLASS_INTENSITY] ?: 0.48f,
            iconStyle = p[Keys.ICON_STYLE]?.let { runCatching { IconStyle.valueOf(it) }.getOrNull() } ?: IconStyle.DEFAULT,
            swipeLayout = p[Keys.SWIPE_LAYOUT]?.let { runCatching { SwipeGestureLayout.valueOf(it) }.getOrNull() } ?: SwipeGestureLayout.IOS_27,
            wallpaperMode = p[Keys.WALLPAPER_MODE]?.let { runCatching { WallpaperMode.valueOf(it) }.getOrNull() } ?: WallpaperMode.ANIME_3D_GIF,
            customWallpaperUri = p[Keys.CUSTOM_WP_URI],
            reduceTransparency = p[Keys.REDUCE_TRANSPARENCY] ?: false,
            increaseContrast = p[Keys.INCREASE_CONTRAST] ?: false,
            batteryAutoFrost = p[Keys.BATTERY_AUTO_FROST] ?: true,
            gyroParallax = p[Keys.GYRO_PARALLAX] ?: true,
            showPerfHud = p[Keys.SHOW_PERF_HUD] ?: false,
            useIos26GyroGloss = p[Keys.IOS26_GYRO_GLOSS] ?: false,
            gridColumns = p[Keys.GRID_COLUMNS] ?: 4,
            dockPackages = p[Keys.DOCK_PKGS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList(),
            hiddenPackages = p[Keys.HIDDEN_PKGS] ?: emptySet(),
            weatherCity = p[Keys.WEATHER_CITY] ?: "New Delhi",
        )
    }

    suspend fun setGlassIntensity(v: Float) = context.axiomDataStore.edit {
        it[Keys.GLASS_INTENSITY] = v.coerceIn(0f, 1f)
    }

    suspend fun setIconStyle(style: IconStyle) = context.axiomDataStore.edit {
        it[Keys.ICON_STYLE] = style.name
    }

    suspend fun setSwipeLayout(layout: SwipeGestureLayout) = context.axiomDataStore.edit {
        it[Keys.SWIPE_LAYOUT] = layout.name
    }

    suspend fun setWallpaperMode(mode: WallpaperMode, customUri: String? = null) = context.axiomDataStore.edit {
        it[Keys.WALLPAPER_MODE] = mode.name
        if (customUri != null) it[Keys.CUSTOM_WP_URI] = customUri
    }

    suspend fun setReduceTransparency(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.REDUCE_TRANSPARENCY] = enabled
    }

    suspend fun setIncreaseContrast(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.INCREASE_CONTRAST] = enabled
    }

    suspend fun setBatteryAutoFrost(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.BATTERY_AUTO_FROST] = enabled
    }

    suspend fun setGyroParallax(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.GYRO_PARALLAX] = enabled
    }

    suspend fun setShowPerfHud(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.SHOW_PERF_HUD] = enabled
    }

    suspend fun setIos26GyroGloss(enabled: Boolean) = context.axiomDataStore.edit {
        it[Keys.IOS26_GYRO_GLOSS] = enabled
    }

    suspend fun setGridColumns(cols: Int) = context.axiomDataStore.edit {
        it[Keys.GRID_COLUMNS] = cols.coerceIn(3, 6)
    }

    suspend fun setWeatherCity(city: String) = context.axiomDataStore.edit {
        it[Keys.WEATHER_CITY] = city.trim().ifBlank { "New Delhi" }
    }

    suspend fun toggleHiddenPackage(pkg: String) = context.axiomDataStore.edit {
        val current = it[Keys.HIDDEN_PKGS]?.toMutableSet() ?: mutableSetOf()
        if (!current.add(pkg)) current.remove(pkg)
        it[Keys.HIDDEN_PKGS] = current
    }

    /** Exports settings via Rust CRC32-framed RLE compression encoded as Base64. */
    fun exportCompressedPreset(prefs: AxiomPrefs): String {
        val json = JSONObject().apply {
            put("glassIntensity", prefs.glassIntensity.toDouble())
            put("iconStyle", prefs.iconStyle.name)
            put("swipeLayout", prefs.swipeLayout.name)
            put("wallpaperMode", prefs.wallpaperMode.name)
            put("reduceTransparency", prefs.reduceTransparency)
            put("increaseContrast", prefs.increaseContrast)
            put("batteryAutoFrost", prefs.batteryAutoFrost)
            put("gyroParallax", prefs.gyroParallax)
            put("useIos26GyroGloss", prefs.useIos26GyroGloss)
            put("gridColumns", prefs.gridColumns)
            put("weatherCity", prefs.weatherCity)
        }.toString()
        val compressed = AxiomRustBridge.compressBackup(json.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(compressed)
    }

    suspend fun importCompressedPreset(encoded: String): Boolean {
        return runCatching {
            val raw = Base64.getDecoder().decode(encoded.trim())
            val decompressed = AxiomRustBridge.decompressBackup(raw) ?: return false
            val obj = JSONObject(String(decompressed, Charsets.UTF_8))
            context.axiomDataStore.edit { p ->
                if (obj.has("glassIntensity")) p[Keys.GLASS_INTENSITY] = obj.getDouble("glassIntensity").toFloat().coerceIn(0f, 1f)
                if (obj.has("iconStyle")) p[Keys.ICON_STYLE] = obj.getString("iconStyle")
                if (obj.has("swipeLayout")) p[Keys.SWIPE_LAYOUT] = obj.getString("swipeLayout")
                if (obj.has("wallpaperMode")) p[Keys.WALLPAPER_MODE] = obj.getString("wallpaperMode")
                if (obj.has("reduceTransparency")) p[Keys.REDUCE_TRANSPARENCY] = obj.getBoolean("reduceTransparency")
                if (obj.has("increaseContrast")) p[Keys.INCREASE_CONTRAST] = obj.getBoolean("increaseContrast")
                if (obj.has("batteryAutoFrost")) p[Keys.BATTERY_AUTO_FROST] = obj.getBoolean("batteryAutoFrost")
                if (obj.has("gyroParallax")) p[Keys.GYRO_PARALLAX] = obj.getBoolean("gyroParallax")
                if (obj.has("useIos26GyroGloss")) p[Keys.IOS26_GYRO_GLOSS] = obj.getBoolean("useIos26GyroGloss")
                if (obj.has("gridColumns")) p[Keys.GRID_COLUMNS] = obj.getInt("gridColumns").coerceIn(3, 6)
                if (obj.has("weatherCity")) p[Keys.WEATHER_CITY] = obj.getString("weatherCity")
            }
            true
        }.getOrDefault(false)
    }
}
