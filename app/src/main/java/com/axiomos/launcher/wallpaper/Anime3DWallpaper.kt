package com.axiomos.launcher.wallpaper

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.axiomos.launcher.R
import com.axiomos.launcher.data.WallpaperMode
import com.axiomos.launcher.ui.theme.axiomBackdropBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Throttled `Sensor.TYPE_ROTATION_VECTOR` hook returning normalized (-1..1) tilt offsets
 * for 3D depth parallax and optional iOS 26 specular gloss.
 * Unregisters cleanly on pause/dispose for ZERO idle battery drain.
 */
@Composable
fun rememberGyroTilt(enabled: Boolean): Pair<Float, Float> {
    val context = LocalContext.current
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }

    DisposableEffect(enabled) {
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
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orient)
                    val nx = (orient[2] / 0.45f).coerceIn(-1f, 1f)
                    val ny = (orient[1] / 0.45f).coerceIn(-1f, 1f)
                    // Low-pass filter for buttery smooth 3D parallax
                    tx = tx * 0.86f + nx * 0.14f
                    ty = ty * 0.86f + ny * 0.14f
                } else {
                    val nx = (event.values[0] / 6f).coerceIn(-1f, 1f)
                    val ny = (event.values[1] / 6f).coerceIn(-1f, 1f)
                    tx = tx * 0.86f + nx * 0.14f
                    ty = ty * 0.86f + ny * 0.14f
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return tx to ty
}

/**
 * Default AxiomOS 3D Parallax Animated Anime Twilight Wallpaper Layer.
 *
 * Uses Android's hardware-accelerated `ImageDecoder` + `AnimatedImageDrawable`
 * playing the bundled looping `R.raw.axiom_anime_3d` GIF (or any user-picked GIF/WebP/Photo),
 * layered with real-time gyro 3D depth parallax & soft vignette for WCAG 4.5:1 glass legibility.
 */
@Composable
fun Anime3DWallpaperLayer(
    mode: WallpaperMode,
    customUriString: String?,
    gyroX: Float,
    gyroY: Float,
    blurRadiusDp: Float,
    dimAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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

    Box(modifier = modifier.fillMaxSize()) {
        when (mode) {
            WallpaperMode.SYSTEM -> {
                // Transparent window lets Android's real Live/System wallpaper show through cleanly
                Box(modifier = Modifier.fillMaxSize().background(Color.Transparent))
            }

            WallpaperMode.ANIME_3D_GIF, WallpaperMode.CUSTOM_URI -> {
                val decodedState = androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf<Drawable?>(null)
                }

                LaunchedEffect(mode, customUriString) {
                    val drawable = withContext(Dispatchers.IO) {
                        decodeAnimatedOrStatic(context, mode, customUriString)
                    }
                    decodedState.value = drawable
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackBrush)
                        .axiomBackdropBlur(blurRadiusDp)
                        .graphicsLayer {
                            // Subtle 3D gyro parallax overscan so edges never clip on tilt
                            scaleX = 1.07f
                            scaleY = 1.07f
                            translationX = -gyroX * 22f
                            translationY = -gyroY * 18f
                        },
                ) {
                    val d = decodedState.value
                    if (d != null) {
                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    scaleType = ImageView.ScaleType.CENTER_CROP
                                }
                            },
                            update = { iv ->
                                if (iv.drawable !== d) {
                                    iv.setImageDrawable(d)
                                    (d as? AnimatedImageDrawable)?.apply {
                                        repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Subtle 3D depth ambient light sheen drifting gently with tilt (zero CPU loop!)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = gyroX * 32f
                            translationY = gyroY * 24f
                        },
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x22FFD7B0), Color.Transparent),
                            center = Offset(size.width * 0.30f, size.height * 0.54f),
                            radius = size.width * 0.58f,
                        ),
                    )
                }
            }
        }

        // Readability dim scrim for Clear glass & open overlays (HIG 35% contrast rule)
        if (dimAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF030816).copy(alpha = dimAlpha.coerceIn(0f, 0.85f))),
            )
        }
    }
}

private fun decodeAnimatedOrStatic(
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
        ImageDecoder.decodeDrawable(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
        }
    }.getOrElse {
        runCatching {
            val fallback = ImageDecoder.createSource(context.resources, R.raw.axiom_anime_3d)
            ImageDecoder.decodeDrawable(fallback)
        }.getOrNull()
    }
}
