package com.axiomos.launcher.system

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.role.RoleManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import com.axiomos.launcher.data.DeviceTelemetry
import kotlin.math.roundToInt

/**
 * Real Android 12–17 device control, telemetry, and system Settings router.
 * Powers both the iOS 27 Control Center AND the full iOS 27 Device Settings Hub.
 */
object DeviceController {

    private var cachedTorchCameraId: String? = null
    @Volatile var isTorchOn: Boolean = false
        private set

    fun readTelemetry(context: Context): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 78) ?: 78
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val ramTotalGb = memInfo.totalMem / 1_073_741_824f
        val ramUsedGb = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L) / 1_073_741_824f
        val isLowRam = isLowRamTier(memInfo.totalMem, am?.isLowRamDevice == true)

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalBytes = stat?.totalBytes ?: 0L
        val availBytes = stat?.availableBytes ?: 0L
        val storageTotalGb = totalBytes / 1_073_741_824f
        val storageUsedGb = (totalBytes - availBytes).coerceAtLeast(0L) / 1_073_741_824f

        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val wifiEnabled = runCatching { wm?.isWifiEnabled ?: false }.getOrDefault(false)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btOn = runCatching { btMgr?.adapter?.isEnabled ?: false }.getOrDefault(false)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndOn = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN

        val airplane = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        }.getOrDefault(false)

        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val brightnessRaw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
        }.getOrDefault(140)

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val maxVol = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val curVol = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 10

        val winMgr = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val bounds = winMgr?.currentWindowMetrics?.bounds
        val resText = if (bounds != null) "${bounds.width()} × ${bounds.height()}" else "${context.resources.displayMetrics.widthPixels} × ${context.resources.displayMetrics.heightPixels}"
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                winMgr?.defaultDisplay?.refreshRate?.roundToInt() ?: 60
            } else 60
        }.getOrDefault(60)

        val roleMgr = context.getSystemService(RoleManager::class.java)
        val isHome = runCatching { roleMgr?.isRoleHeld(RoleManager.ROLE_HOME) ?: false }.getOrDefault(false)

        val flatListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        val hasNotifAccess = flatListeners.contains(context.packageName)

        return DeviceTelemetry(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH,
            batteryPercent = (level * 100f / scale).roundToInt().coerceIn(0, 100),
            isCharging = isCharging,
            batteryTempC = tempTenths / 10f,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            isLowRamDevice = isLowRam,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            wifiEnabled = wifiEnabled || hasWifi,
            wifiLabel = if (hasWifi) "Connected" else if (wifiEnabled) "On" else "Off",
            bluetoothEnabled = btOn,
            cellularConnected = hasCell,
            airplaneMode = airplane,
            dndEnabled = dndOn,
            darkMode = dark,
            torchEnabled = isTorchOn,
            brightnessPercent = (brightnessRaw * 100f / 255f).roundToInt().coerceIn(5, 100),
            volumePercent = (curVol * 100f / maxVol).roundToInt().coerceIn(0, 100),
            screenResolution = resText,
            refreshRateHz = hz,
            isDefaultLauncher = isHome,
            hasNotificationAccess = hasNotifAccess,
        )
    }

    /** Auto-activates Lite-Glass mode for <= 4.5 GB RAM or low-RAM Android Go/budget devices. */
    fun isLowRamTier(totalMemBytes: Long, systemLowRamFlag: Boolean): Boolean {
        return systemLowRamFlag || (totalMemBytes > 0L && totalMemBytes <= 4_831_838_208L) // 4.5 GiB
    }

    fun buildDefaultHomeIntent(context: Context): Intent {
        val rm = context.getSystemService(RoleManager::class.java)
        return if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else {
            Intent(Settings.ACTION_HOME_SETTINGS)
        }
    }

    fun isPowerSaveMode(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isPowerSaveMode
    }

    fun toggleTorch(context: Context): Boolean {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return isTorchOn
        return runCatching {
            val id = cachedTorchCameraId ?: cm.cameraIdList.firstOrNull { cid ->
                cm.getCameraCharacteristics(cid).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }.also { cachedTorchCameraId = it } ?: return isTorchOn
            val next = !isTorchOn
            cm.setTorchMode(id, next)
            isTorchOn = next
            next
        }.getOrDefault(isTorchOn)
    }

    fun setBrightnessPercent(context: Context, percent: Int): Boolean {
        val clamped = percent.coerceIn(5, 100)
        return if (Settings.System.canWrite(context)) {
            val val255 = (clamped * 255f / 100f).roundToInt().coerceIn(10, 255)
            runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, val255)
                true
            }.getOrDefault(false)
        } else {
            openSettingsAction(context, Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            false
        }
    }

    fun setMediaVolumePercent(context: Context, percent: Int) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (percent.coerceIn(0, 100) * max / 100f).roundToInt().coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun launchCamera(context: Context) {
        safeStart(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    }

    fun launchApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAppInfo(context: Context, packageName: String) {
        openSettingsAction(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
    }

    fun uninstallApp(context: Context, packageName: String) {
        safeStart(context, Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
    }

    fun openSettingsAction(context: Context, action: String, data: Uri? = null) {
        val intent = Intent(action).apply {
            if (data != null) this.data = data
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        safeStart(context, intent)
    }

    fun openWifiPanel(context: Context) {
        if (!safeStart(context, Intent(Settings.Panel.ACTION_WIFI))) {
            openSettingsAction(context, Settings.ACTION_WIFI_SETTINGS)
        }
    }

    fun openInternetPanel(context: Context) {
        if (!safeStart(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))) {
            openSettingsAction(context, Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
        }
    }

    fun openVolumePanel(context: Context) {
        if (!safeStart(context, Intent(Settings.Panel.ACTION_VOLUME))) {
            openSettingsAction(context, Settings.ACTION_SOUND_SETTINGS)
        }
    }

    fun openNfcOrHotspot(context: Context) {
        openSettingsAction(context, Settings.ACTION_WIRELESS_SETTINGS)
    }

    fun openDndSettings(context: Context) {
        if (!safeStart(context, Intent("android.settings.ZEN_MODE_SETTINGS"))) {
            openSettingsAction(context, Settings.ACTION_SOUND_SETTINGS)
        }
    }

    fun requestDefaultLauncher(context: Context) {
        val rm = context.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            openSettingsAction(context, Settings.ACTION_HOME_SETTINGS)
        } else {
            openSettingsAction(context, Settings.ACTION_HOME_SETTINGS)
        }
    }

    fun openWebSearch(context: Context, query: String) {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun safeStart(context: Context, intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
