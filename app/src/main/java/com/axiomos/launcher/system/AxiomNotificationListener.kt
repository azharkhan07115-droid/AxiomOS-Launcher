package com.axiomos.launcher.system

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.axiomos.launcher.data.MediaPlaybackState
import com.axiomos.launcher.data.NotificationItem
import com.axiomos.launcher.nativecore.AxiomRustBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android `NotificationListenerService` powering both the iOS 27 Notification Center
 * and the Live Activity / Control Center Now Playing capsule via `MediaSessionManager`.
 */
class AxiomNotificationListener : NotificationListenerService() {

    private var activeMediaController: MediaController? = null

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushMediaState()
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushMediaState()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        refreshNotifications()
        bindActiveMediaSession()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
        _isConnected.value = false
        unbindMediaController()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
        bindActiveMediaSession()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
        bindActiveMediaSession()
    }

    fun refreshNotifications() {
        val list = runCatching { activeNotifications }.getOrNull() ?: return
        val pm = packageManager
        val items = list
            .filter { it.packageName != packageName }
            .sortedByDescending { it.postTime }
            .take(40)
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras ?: return@mapNotNull null
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null
                val appLabel = runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)
                NotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appLabel,
                    title = title.ifEmpty { appLabel },
                    text = text,
                    postTimeMs = sbn.postTime,
                    groupKey = sbn.groupKey ?: sbn.packageName,
                    isOngoing = sbn.isOngoing,
                )
            }
        _notifications.value = items
    }

    private fun bindActiveMediaSession() {
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val component = ComponentName(this, AxiomNotificationListener::class.java)
            val controllers = msm.getActiveSessions(component)
            val chosen = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()

            if (chosen?.sessionToken != activeMediaController?.sessionToken) {
                unbindMediaController()
                activeMediaController = chosen
                activeMediaController?.registerCallback(mediaCallback)
            }
            pushMediaState()
        }
    }

    private fun unbindMediaController() {
        runCatching { activeMediaController?.unregisterCallback(mediaCallback) }
        activeMediaController = null
    }

    private fun pushMediaState() {
        val ctrl = activeMediaController
        if (ctrl == null) {
            _mediaState.value = MediaPlaybackState(isRealSession = false)
            return
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Now Playing"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ctrl.packageName
        val dur = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(1L) ?: 1L
        val pos = pb?.position?.coerceAtLeast(0L) ?: 0L
        val rawArt: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val art = rawArt?.let { downsampleArt(it) }
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING
        _mediaState.value = MediaPlaybackState(
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
            artBitmap = art,
            isRealSession = true,
        )
    }

    private fun downsampleArt(src: Bitmap): Bitmap {
        val dm = resources.displayMetrics
        val sample = AxiomRustBridge.widgetSampleSize(src.width, src.height, 192, 192, dm.widthPixels, dm.heightPixels)
        if (sample <= 1 && src.width <= 256 && src.height <= 256) return src
        val tw = (src.width / sample).coerceIn(64, 256)
        val th = (src.height / sample).coerceIn(64, 256)
        return Bitmap.createScaledBitmap(src, tw, th, true)
    }

    fun dismiss(key: String) {
        runCatching { cancelNotification(key) }
    }

    fun clearAll() {
        runCatching { cancelAllNotifications() }
    }

    fun openNotification(key: String): Boolean {
        val sbn = runCatching { activeNotifications?.firstOrNull { it.key == key } }.getOrNull() ?: return false
        return runCatching {
            sbn.notification.contentIntent?.send()
            true
        }.getOrDefault(false)
    }

    fun togglePlayPause() {
        val ctrl = activeMediaController
        if (ctrl != null) {
            val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
        } else {
            val cur = _mediaState.value
            _mediaState.value = cur.copy(isPlaying = !cur.isPlaying)
        }
    }

    fun skipNext() {
        val ctrl = activeMediaController
        if (ctrl != null) ctrl.transportControls.skipToNext()
        else {
            val cur = _mediaState.value
            _mediaState.value = cur.copy(progress = ((cur.progress + 0.2f) % 0.92f).coerceAtLeast(0.08f))
        }
    }

    fun skipPrev() {
        val ctrl = activeMediaController
        if (ctrl != null) ctrl.transportControls.skipToPrevious()
        else {
            val cur = _mediaState.value
            _mediaState.value = cur.copy(progress = (cur.progress - 0.2f).coerceAtLeast(0.06f))
        }
    }

    companion object {
        @Volatile var instance: AxiomNotificationListener? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
        val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

        private val _mediaState = MutableStateFlow(MediaPlaybackState())
        val mediaState: StateFlow<MediaPlaybackState> = _mediaState.asStateFlow()
    }
}
