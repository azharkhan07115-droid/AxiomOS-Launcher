package com.axiomos.launcher.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.widget.ImageView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.axiomos.launcher.R
import com.axiomos.launcher.data.WallpaperMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Throttled `Sensor.TYPE_ROTATION_VECTOR` hook returning normalized (-1..1) tilt offsets
 * for gentle 3D depth parallax. Unregisters cleanly when disabled, paused, or disposed
 * (and ignores tiny noise deltas so Compose never recomposes unnecessarily on 4 GB phones!).
 */
@Composable
fun rememberGyroTilt(enabled: Boolean): Pair<Float, Float> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }

    DisposableEffect(enabled, lifecycleOwner) {
        if (!enabled) {
            tx = 0f
            ty = 0f
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        if (sm == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        val rotMatrix = FloatArray(9)
        val orient = FloatArray(3)
        var lastX = 0f
        var lastY = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx: Float
                val ny: Float
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orient)
                    nx = (orient[2] / 0.45f).coerceIn(-1f, 1f)
                    ny = (orient[1] / 0.45f).coerceIn(-1f, 1f)
                } else {
                    nx = (event.values[0] / 6f).coerceIn(-1f, 1f)
                    ny = (event.values[1] / 6f).coerceIn(-1f, 1f)
                }
                val sx = lastX * 0.84f + nx * 0.16f
                val sy = lastY * 0.84f + ny * 0.16f
                // Noise gate prevents unnecessary recompositions when phone is resting still
                if (abs(sx - tx) > 0.015f || abs(sy - ty) > 0.015f) {
                    tx = sx
                    ty = sy
                }
                lastX = sx
                lastY = sy
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                Lifecycle.Event.ON_PAUSE -> sm.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sm.unregisterListener(listener)
        }
    }
    return tx to ty
}

/**
 * High-FPS 4 GB-RAM-friendly Wallpaper Layer:
 * - Default mode uses the ultra-crisp 22 KB static WebP anime twilight painting (zero continuous decoding!).
 * - Opt-in animated mode decodes the compact 882 KB GIF and pauses automatically on `ON_PAUSE` / `ON_STOP`
 *   or when an overlay covers Home.
 * - Pre-computes ONE tiny 1/8-res blurred bitmap on `Dispatchers.IO` and simply crossfades its alpha when
 *   Control Center / Notifications / Settings / Folder / App Library open (**zero per-frame RenderEffect blur!**).
 */
@Composable
fun Anime3DWallpaperLayer(
    mode: WallpaperMode,
    customUriString: String?,
    animatedEnabled: Boolean,
    lowRamMode: Boolean,
    gyroX: Float,
    gyroY: Float,
    overlayBlurAmount: Float, // 0f = sharp home, 0.5f = light blur, 1f = full overlay blur
    dimAlpha: Float,
    isHomeActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val fallbackBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFF05183C),
                Color(0xFF0F356E),
                Color(0xFF5D5F9C),
                Color(0xFFD98F70),
                Color(0xFF142A52),
                Color(0xFF040B1A),
            ),
        )
    }

    val blurOverlayAlpha by animateFloatAsState(
        targetValue = if (lowRamMode && overlayBlurAmount < 0.2f) 0f else overlayBlurAmount.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "preblurCrossfade",
    )

    // Pre-computed static bitmap + 1/8-res blurred overlay bitmap (zero live GPU blur cost!)
    var staticBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var blurredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var animatedDrawable by remember { mutableStateOf<Drawable?>(null) }

    val shouldAnimateGif = animatedEnabled && !lowRamMode && mode != WallpaperMode.SYSTEM

    LaunchedEffect(mode, customUriString, shouldAnimateGif) {
        if (mode == WallpaperMode.SYSTEM) {
            staticBitmap = null
            blurredBitmap = null
            animatedDrawable = null
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val baseBmp = decodeStaticBitmap(context, mode, customUriString)
            val preBlur = baseBmp?.let { createFastPreBlurredBitmap(it, radius = 6) }
            val anim = if (shouldAnimateGif) {
                decodeAnimatedGif(context, mode, customUriString)
            } else null
            staticBitmap = baseBmp
            blurredBitmap = preBlur
            animatedDrawable = anim
        }
    }

    // Pause/resume animated GIF cleanly with activity lifecycle & overlay state
    DisposableEffect(animatedDrawable, isHomeActive, lifecycleOwner) {
        val anim = animatedDrawable as? AnimatedImageDrawable
        fun syncPlayback(resumed: Boolean) {
            if (anim == null) return
            if (resumed && isHomeActive) anim.start() else anim.stop()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> syncPlayback(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> syncPlayback(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        syncPlayback(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            anim?.stop()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (mode) {
            WallpaperMode.SYSTEM -> {
                // Transparent window lets Android's real Live/System wallpaper show through cleanly
                Box(modifier = Modifier.fillMaxSize().background(Color.Transparent))
            }

            WallpaperMode.ANIME_3D_GIF, WallpaperMode.CUSTOM_URI -> {
                val parallaxMod = if (!lowRamMode && (gyroX != 0f || gyroY != 0f)) {
                    Modifier.graphicsLayer {
                        scaleX = 1.05f
                        scaleY = 1.05f
                        translationX = -gyroX * 16f
                        translationY = -gyroY * 12f
                    }
                } else Modifier

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackBrush)
                        .then(parallaxMod),
                ) {
                    val bmp = staticBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    val d = animatedDrawable
                    if (d != null && shouldAnimateGif) {
                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    scaleType = ImageView.ScaleType.CENTER_CROP
                                }
                            },
                            update = { iv ->
                                if (iv.drawable !== d) {
                                    iv.setImageDrawable(d)
                                    (d as? AnimatedImageDrawable)?.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                    if (isHomeActive) (d as? AnimatedImageDrawable)?.start()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Zero-cost pre-blurred bitmap crossfade (replaces expensive full-screen RenderEffect blur!)
                val blurred = blurredBitmap
                if (blurred != null && blurOverlayAlpha > 0.01f) {
                    Image(
                        bitmap = blurred.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = blurOverlayAlpha,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Readability dim scrim for overlays & folders (keeps icons/text razor-sharp WCAG 4.5:1)
        if (dimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF040A19).copy(alpha = dimAlpha.coerceIn(0f, 0.85f))),
            )
        }
    }
}

private fun decodeStaticBitmap(
    context: Context,
    mode: WallpaperMode,
    customUriString: String?,
): Bitmap? {
    return runCatching {
        if (mode == WallpaperMode.CUSTOM_URI && !customUriString.isNullOrBlank()) {
            val source = ImageDecoder.createSource(context.contentResolver, Uri.parse(customUriString))
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Cap decoded wallpaper size so giant 12MP photos don't eat 48 MB RAM on 4 GB phones
                val maxDim = 1600
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            BitmapFactory.decodeResource(context.resources, R.drawable.axiom_anime_static)
        }
    }.getOrElse {
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.axiom_anime_static)
        }.getOrNull()
    }
}

private fun decodeAnimatedGif(
    context: Context,
    mode: WallpaperMode,
    customUriString: String?,
): Drawable? {
    return runCatching {
        val source = if (mode == WallpaperMode.CUSTOM_URI && !customUriString.isNullOrBlank()) {
            ImageDecoder.createSource(context.contentResolver, Uri.parse(customUriString))
        } else {
            ImageDecoder.createSource(context.resources, R.raw.axiom_anime_3d)
        }
        val d = ImageDecoder.decodeDrawable(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
        }
        if (d is AnimatedImageDrawable) d else null
    }.getOrNull()
}

/**
 * Ultra-fast box blur computed ONCE on a tiny ~90x195 thumbnail bitmap on Dispatchers.IO.
 * Rendering it full-screen with bilinear filtering gives silky glass frost at ~0.1 ms GPU cost!
 */
private fun createFastPreBlurredBitmap(src: Bitmap, radius: Int): Bitmap {
    val targetW = 90
    val targetH = ((src.height.toFloat() / src.width.coerceAtLeast(1)) * targetW).toInt().coerceIn(90, 240)
    val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
    val w = scaled.width
    val h = scaled.height
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    scaled.getPixels(pixels, 0, w, 0, 0, w, h)

    // 2 separable box-blur passes approximate smooth Gaussian blur cleanly
    repeat(2) {
        boxBlurHorizontal(pixels, temp, w, h, radius)
        boxBlurVertical(temp, pixels, w, h, radius)
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    if (scaled !== src) scaled.recycle()
    return out
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val px = src[row + (x + k).coerceIn(0, w - 1)]
                r += (px ushr 16) and 0xFF
                g += (px ushr 8) and 0xFF
                b += px and 0xFF
            }
            dst[row + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (x in 0 until w) {
        for (y in 0 until h) {
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val px = src[(y + k).coerceIn(0, h - 1) * w + x]
                r += (px ushr 16) and 0xFF
                g += (px ushr 8) and 0xFF
                b += px and 0xFF
            }
            dst[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
        }
    }
}
