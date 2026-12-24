package com.axiomos.launcher.ui.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object LiquidSprings {
    val AppZoom = spring<Float>(dampingRatio = 0.84f, stiffness = 360f)
    val FolderMorph = spring<Float>(dampingRatio = 0.78f, stiffness = 420f)
    val IconBounce = spring<Float>(dampingRatio = 0.62f, stiffness = 750f)
    val SheetGlide = spring<Float>(dampingRatio = 0.86f, stiffness = 390f)
    val IslandMorph = spring<Float>(dampingRatio = 0.68f, stiffness = 520f)
}

@Immutable
data class LiveClockState(
    val timeText: String,
    val dateText: String,
)

@Composable
fun rememberLiveClock(): LiveClockState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun readNow(): LiveClockState {
        val is24h = DateFormat.is24HourFormat(context)
        val timeFmt = DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm")
        val dateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM")
        return LiveClockState(
            timeText = LocalTime.now().format(timeFmt),
            dateText = LocalDate.now().format(dateFmt),
        )
    }

    var state by remember { mutableStateOf(readNow()) }

    DisposableEffect(context, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                state = readNow()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state = readNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return state
}

object GlassHaptics {
    fun tick(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    fun toggle(view: View, checked: Boolean) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

@Immutable
data class LiquidGlassState(
    val intensity: Float = 0.48f,          // 0.0 ultra-clear .. 0.48 default .. 1.0 tinted
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val batterySaverActive: Boolean = false,
    val lowRamMode: Boolean = false,
    val ios26GyroGloss: Boolean = false,
    val gyroOffsetX: Float = 0f,
    val gyroOffsetY: Float = 0f,
    val dominantTint: Color = Color(0xFF0A1426),
) {
    val effectiveSolid: Boolean get() = reduceTransparency || batterySaverActive
    val effectiveLite: Boolean get() = effectiveSolid || lowRamMode
    val effectiveAlpha: Float
        get() = when {
            effectiveSolid -> 0.88f
            lowRamMode -> 0.16f + intensity * 0.42f
            else -> 0.12f + intensity * 0.40f
        }
    val effectiveBlurDp: Float get() = if (effectiveLite) 0f else (12f + intensity * 16f)
    val darkEdgeAlpha: Float get() = if (increaseContrast) 0.72f else (0.28f + intensity * 0.22f)
    val topSpecularAlpha: Float get() = if (increaseContrast) 0.90f else if (ios26GyroGloss) 0.82f else 0.56f
}

/** Single-pass AGSL Liquid Glass 27 shader (API 33–37) kept ready for flagship hardware shaders. */
private const val LIQUID_GLASS_27_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float intensity;
uniform float refractionScale;
uniform float depthPx;
uniform float2 lightDir;
uniform float4 tintColor;
uniform float darkEdgeStrength;
uniform float contrastOverride;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = resolution * 0.5 - float2(1.0);
    float2 p = fragCoord - resolution * 0.5;
    float d = sdRoundRect(p, halfSize, min(cornerRadius, min(halfSize.x, halfSize.y)));
    float2 eps = float2(1.0, 0.0);
    float2 grad = float2(
        sdRoundRect(p + eps.xy, halfSize, cornerRadius) - sdRoundRect(p - eps.xy, halfSize, cornerRadius),
        sdRoundRect(p + eps.yx, halfSize, cornerRadius) - sdRoundRect(p - eps.yx, halfSize, cornerRadius)
    );
    float2 n = normalize(grad + float2(0.0001));
    float edgeBand = 1.0 - smoothstep(0.0, -max(depthPx, 4.0), d);
    float bendPx = edgeBand * refractionScale * (1.0 - intensity * 0.55) * 10.0;
    float2 uv = clamp(fragCoord - n * bendPx, float2(0.0), resolution);
    float2 disp = n * edgeBand * 0.85 * (1.0 - intensity);
    half r = content.eval(clamp(uv + disp, float2(0.0), resolution)).r;
    half g = content.eval(uv).g;
    half b = content.eval(clamp(uv - disp, float2(0.0), resolution)).b;
    half a = content.eval(fragCoord).a;
    half3 rgb = mix(half3(r, g, b), tintColor.rgb, mix(0.06, 0.42, intensity));
    float rimMask = smoothstep(-2.4, -0.2, d);
    rgb *= (1.0 - rimMask * (0.14 + abs(n.x) * darkEdgeStrength * 0.45));
    float keyLight = pow(max(dot(n, normalize(lightDir)), 0.0), 2.6);
    float bounceLight = pow(max(dot(n, normalize(-lightDir)), 0.0), 4.0) * 0.25;
    rgb += (keyLight * (0.48 + contrastOverride * 0.30) + bounceLight) * rimMask;
    return half4(rgb, a);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun createLiquidGlass27RenderEffect(
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    state: LiquidGlassState,
): RenderEffect {
    val shader = RuntimeShader(LIQUID_GLASS_27_AGSL).apply {
        setFloatUniform("resolution", widthPx.coerceAtLeast(2f), heightPx.coerceAtLeast(2f))
        setFloatUniform("cornerRadius", cornerRadiusPx)
        setFloatUniform("intensity", state.intensity)
        setFloatUniform("refractionScale", 0.7f)
        setFloatUniform("depthPx", 30f)
        val lx = if (state.ios26GyroGloss) (-0.6f + state.gyroOffsetX * 0.8f) else 0f
        val ly = if (state.ios26GyroGloss) (-0.8f + state.gyroOffsetY * 0.6f) else -1f
        setFloatUniform("lightDir", lx, ly)
        setFloatUniform("tintColor", state.dominantTint.red, state.dominantTint.green, state.dominantTint.blue, state.effectiveAlpha)
        setFloatUniform("darkEdgeStrength", state.darkEdgeAlpha)
        setFloatUniform("contrastOverride", if (state.increaseContrast) 1f else 0f)
    }
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}

/**
 * ULTRA-PREMIUM PHYSICAL-OPTICS `LiquidGlassSurface`:
 * Zero cheap milky gray rectangle + zero chunky uniform outline!
 * Rendered directly inside `drawWithCache` (1 pass, silky 60/90/120 Hz on 4 GB RAM phones):
 * 1. Rich translucent optical core (subtle upper skylight wash + deep sapphire/tint absorption)
 * 2. Procedural 64×64 quartz micro-grain texture (eliminates 8-bit banding on glass panels)
 * 3. Asymmetric directional key-light caustic (razor-crisp top-left -> top sheen, fading to zero on sides)
 * 4. Subtle bottom rear-exit cool bounce caustic (thick crystal illusion!)
 * 5. Precision hairline dark outer cut (`0.6 px`) so panels float sharply over ANY cloud or lake.
 */
@Composable
fun LiquidGlassSurface(
    state: LiquidGlassState,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    extraAlpha: Float = 0f,
    showShadow: Boolean = false,
    showGrain: Boolean = false,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val baseColor = tintOverride ?: state.dominantTint
    val fillAlpha = (state.effectiveAlpha + extraAlpha).coerceIn(0.08f, 0.94f)
    val topSpec = state.topSpecularAlpha
    val darkRim = state.darkEdgeAlpha

    val grainBrush = remember(showGrain) {
        if (showGrain && !state.effectiveSolid) {
            ShaderBrush(BitmapShader(GlassGrainTexture.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
        } else null
    }

    val shadowMod = if (showShadow && !state.effectiveSolid) {
        Modifier.shadow(
            elevation = if (state.lowRamMode) 6.dp else 14.dp,
            shape = shape,
            ambientColor = Color(0x6601040C),
            spotColor = Color(0x8801040C),
        )
    } else Modifier

    Box(
        modifier = modifier
            .then(shadowMod)
            .clip(shape)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val path = when (outline) {
                    is Outline.Generic -> outline.path
                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                    is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                }
                val h = size.height.coerceAtLeast(1f)
                val w = size.width.coerceAtLeast(1f)

                // Optical core body: upper white Fresnel veil -> deep tinted crystal belly
                val coreBrush = if (state.effectiveSolid) {
                    Brush.verticalGradient(listOf(baseColor.copy(alpha = 0.92f), baseColor.copy(alpha = 0.96f)))
                } else {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (0.14f + (1f - state.intensity) * 0.06f).coerceAtMost(0.22f)),
                        0.26f to baseColor.copy(alpha = (fillAlpha * 0.88f).coerceAtMost(0.86f)),
                        1f to baseColor.copy(alpha = (fillAlpha * 1.12f).coerceAtMost(0.92f)),
                    )
                }

                // Soft internal top-left skylight sheen (physical curved glass dome reflection)
                val domeSheenBrush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = topSpec * 0.24f), Color.Transparent),
                    center = Offset(w * 0.26f + state.gyroOffsetX * w * 0.14f, -h * 0.18f),
                    radius = w.coerceAtLeast(h) * 0.88f,
                )

                // Asymmetric razor-crisp top-edge specular lip (ZERO sides outline!)
                val topRimBrush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = topSpec * 0.92f),
                    0.18f to Color.White.copy(alpha = topSpec * 0.22f),
                    0.50f to Color.Transparent,
                    0.82f to Color(0xFF9ACBFF).copy(alpha = if (state.effectiveSolid) 0.05f else topSpec * 0.10f),
                    1f to Color(0xFFB5DAFF).copy(alpha = if (state.effectiveSolid) 0.10f else topSpec * 0.34f),
                )

                // Diagonal upper-left caustic sparkle strictly along edge
                val causticBrush = Brush.linearGradient(
                    0f to Color.White.copy(alpha = topSpec * 0.72f),
                    0.35f to Color.White.copy(alpha = 0.06f),
                    0.65f to Color.Transparent,
                    1f to Color(0xFFAAD4FF).copy(alpha = topSpec * 0.28f),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                )

                val outerCutColor = Color(0xFF000000).copy(alpha = darkRim * 0.78f)
                val rimStrokeWidth = if (state.increaseContrast) 1.5.dp.toPx() else 0.9.dp.toPx()
                val cutStrokeWidth = 0.7.dp.toPx()

                onDrawBehind {
                    // Base optical absorption layer
                    drawPath(path, brush = coreBrush)
                    // Curved skylight reflection inside upper face
                    if (!state.effectiveSolid) {
                        drawPath(path, brush = domeSheenBrush)
                    }
                    // Optional frosted quartz micro-grain (eliminates cheap 8-bit banding)
                    if (grainBrush != null) {
                        drawPath(path, brush = grainBrush, alpha = 0.55f)
                    }
                    // Inner directional caustic highlights (strictly concentrated top + bottom rear-exit)
                    drawPath(path, brush = topRimBrush, style = Stroke(width = rimStrokeWidth))
                    if (!state.effectiveSolid) {
                        drawPath(path, brush = causticBrush, style = Stroke(width = rimStrokeWidth * 0.85f))
                    }
                    // Razor-thin darkened outer optical cut for razor separation
                    drawPath(path, color = outerCutColor, style = Stroke(width = cutStrokeWidth))
                }
            },
        content = content,
    )
}

/**
 * Optical text shadow so white labels & dates pop sharply over luminous clouds & reflections.
 */
val PremiumTextShadow = Shadow(
    color = Color(0xA6020612),
    offset = Offset(0f, 1.8f),
    blurRadius = 10f,
)

fun Modifier.axiomBackdropBlur(radiusDp: Float): Modifier {
    if (radiusDp <= 0.5f) return this
    return this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val px = radiusDp * density
            renderEffect = RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
    }
}

/**
 * Sleek machined iOS 27 Toggle Switch (rich emerald track + luminous glass pearl thumb).
 */
@Composable
fun GlassToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF32D75E) else Color.White.copy(alpha = 0.20f),
        animationSpec = tween(180),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 2.5.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "switchThumb",
    )
    Box(
        modifier = modifier
            .width(49.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.6.dp, Color.White.copy(alpha = if (checked) 0.35f else 0.18f), CircleShape)
            .clickable {
                GlassHaptics.toggle(view, !checked)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(23.5.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color(0x66000000), spotColor = Color(0x66000000))
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFEBEFF7)))),
        )
    }
}

@Composable
fun SiriOrb27(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    animate: Boolean = false,
) {
    val angle = if (animate) {
        val transition = rememberInfiniteTransition(label = "siriOrb")
        val a by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "orbAngle",
        )
        a
    } else 45f

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
    ) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF5EF0FF),
                    Color(0xFF5C7CFF),
                    Color(0xFFD15CFF),
                    Color(0xFFFF6D9F),
                    Color(0xFFFFD07B),
                    Color(0xFF5EF0FF),
                ),
                center = c,
            ),
            radius = r,
            center = c,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.78f), Color.Transparent),
                center = Offset(c.x - r * 0.25f, c.y - r * 0.30f),
                radius = r * 0.85f,
            ),
            radius = r,
            center = c,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = r - 0.5f,
            center = c,
            style = Stroke(width = 1f),
        )
    }
}

@Composable
fun BatteryPill27(
    percent: Int,
    isCharging: Boolean,
    modifier: Modifier = Modifier,
) {
    val clamped = percent.coerceIn(0, 100)
    val fillFrac = clamped / 100f
    val fillColor = when {
        isCharging -> Color(0xFF34D36E)
        clamped <= 20 -> Color(0xFFFF453A)
        else -> Color.White
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Box(
            modifier = Modifier
                .width(26.dp)
                .height(13.dp)
                .clip(RoundedCornerShape(3.5.dp))
                .background(Color.White.copy(alpha = 0.30f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillFrac)
                    .height(13.dp)
                    .align(Alignment.CenterStart)
                    .background(fillColor),
            )
            Text(
                text = clamped.toString(),
                color = if (fillFrac > 0.45f) Color(0xFF0A1426) else Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 9.sp,
            )
        }
        Spacer(Modifier.width(1.5.dp))
        Box(
            modifier = Modifier
                .width(1.8.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp))
                .background(Color.White.copy(alpha = 0.55f)),
        )
    }
}

@Composable
fun StatusBar27(
    timeText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    isPlaying: Boolean,
    onIslandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(timeText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .height(24.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.94f))
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(onClick = onIslandClick)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SiriOrb27(size = 13.dp, animate = isPlaying)
                if (isPlaying) AudioWaveBars() else Spacer(Modifier.width(22.dp))
            }
        }
        BatteryPill27(percent = batteryPercent, isCharging = isCharging)
    }
}

@Composable
private fun AudioWaveBars() {
    val transition = rememberInfiniteTransition(label = "wave")
    val p1 by transition.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "w1")
    val p2 by transition.animateFloat(1f, 0.35f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "w2")
    val p3 by transition.animateFloat(0.45f, 0.95f, infiniteRepeatable(tween(510), RepeatMode.Reverse), label = "w3")
    Canvas(modifier = Modifier.size(width = 16.dp, height = 12.dp)) {
        val values = floatArrayOf(p1, p2, p3, p1 * 0.8f)
        val bw = size.width / 7f
        values.forEachIndexed { idx, v ->
            val h = (size.height * v).coerceAtLeast(3f)
            drawRoundRect(
                color = Color(0xFF9AC8FF),
                topLeft = Offset(idx * bw * 1.8f, (size.height - h) / 2f),
                size = Size(bw, h),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
    }
}

/**
 * SCULPTED APPLE-KEYNOTE LIQUID GLASS CLOCK:
 * Replaces the jagged overlapping Roboto Stroke outline with luminous vertical-gradient
 * frosted starlight typography (`tnum` tabular figures, crisp optical sheen, deep wide glow shadow).
 */
@Composable
fun HollowGlassClock27(
    timeText: String,
    glassState: LiquidGlassState,
    fontSizeSp: Float = 82f,
    modifier: Modifier = Modifier,
) {
    val topAlpha = if (glassState.effectiveSolid) 1f else 0.98f
    val midAlpha = if (glassState.effectiveSolid) 0.94f else (0.72f + glassState.intensity * 0.24f)
    val bottomAlpha = if (glassState.effectiveSolid) 0.88f else (0.48f + glassState.intensity * 0.32f)

    val clockBrush = remember(topAlpha, midAlpha, bottomAlpha) {
        Brush.verticalGradient(
            0f to Color(0xFFFFFFFF).copy(alpha = topAlpha),
            0.52f to Color(0xFFEAF3FF).copy(alpha = midAlpha),
            1f to Color(0xFFC2DCFF).copy(alpha = bottomAlpha),
        )
    }

    Text(
        text = timeText,
        style = TextStyle(
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Thin,
            letterSpacing = (-3.6).sp,
            fontFeatureSettings = "tnum",
            brush = clockBrush,
            shadow = Shadow(
                color = Color(0x70020816),
                offset = Offset(0f, 6f),
                blurRadius = 24f,
            ),
        ),
        modifier = modifier,
    )
}
