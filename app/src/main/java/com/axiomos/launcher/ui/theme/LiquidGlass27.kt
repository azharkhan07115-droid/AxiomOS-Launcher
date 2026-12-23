package com.axiomos.launcher.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact iOS 27 Liquid Glass spring physics tokens.
 */
object LiquidSprings {
    val AppZoom = spring<Float>(dampingRatio = 0.84f, stiffness = 360f)
    val FolderMorph = spring<Float>(dampingRatio = 0.78f, stiffness = 420f)
    val IconBounce = spring<Float>(dampingRatio = 0.62f, stiffness = 750f)
    val SheetGlide = spring<Float>(dampingRatio = 0.86f, stiffness = 390f)
    val IslandMorph = spring<Float>(dampingRatio = 0.68f, stiffness = 520f)
}

/**
 * API-gated tactile haptics matching iOS 27 feedback density.
 */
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

/**
 * Runtime LiquidGlass 27 material state (derived from Apple Dec 2026 Figma kit defaults:
 * frost = 6, refraction = 0.7, depth = 30, darkened inner/outer perimeter edge, vertical top light).
 */
@Immutable
data class LiquidGlassState(
    val intensity: Float = 0.48f,          // 0.0 ultra-clear .. 0.48 default .. 1.0 tinted
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val batterySaverActive: Boolean = false,
    val ios26GyroGloss: Boolean = false,
    val gyroOffsetX: Float = 0f,
    val gyroOffsetY: Float = 0f,
    val dominantTint: Color = Color(0xFF0E1D38),
) {
    val effectiveSolid: Boolean get() = reduceTransparency || batterySaverActive
    val effectiveAlpha: Float get() = if (effectiveSolid) 0.90f else (0.10f + intensity * 0.46f)
    val effectiveBlurDp: Float get() = if (effectiveSolid) 0f else (10f + intensity * 18f)
    val darkEdgeAlpha: Float get() = if (increaseContrast) 0.85f else (0.30f + intensity * 0.28f)
    val topSpecularAlpha: Float get() = if (increaseContrast) 0.88f else if (ios26GyroGloss) 0.82f else 0.56f
}

/**
 * Single-pass AGSL Liquid Glass 27 lens shader (API 33–37).
 * Executed directly on the GPU via Android's native C++/Skia HardwareRenderer (0 JNI overhead).
 */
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

    // Calm iOS 27 uniform edge refraction (reduces as slider approaches Tinted)
    float edgeBand = 1.0 - smoothstep(0.0, -max(depthPx, 4.0), d);
    float bendPx = edgeBand * refractionScale * (1.0 - intensity * 0.55) * 10.0;
    float2 uv = clamp(fragCoord - n * bendPx, float2(0.0), resolution);

    // Subtle chromatic fringe strictly on outer edge
    float2 disp = n * edgeBand * 0.85 * (1.0 - intensity);
    half r = content.eval(clamp(uv + disp, float2(0.0), resolution)).r;
    half g = content.eval(uv).g;
    half b = content.eval(clamp(uv - disp, float2(0.0), resolution)).b;
    half a = content.eval(fragCoord).a;

    half3 rgb = half3(r, g, b);
    // Tint modulation
    float mixAmt = mix(0.06, 0.42, intensity);
    rgb = mix(rgb, tintColor.rgb, mixAmt);

    // iOS 27 darkened outer/side rim for sharp separation
    float rimMask = smoothstep(-2.4, -0.2, d);
    float sideDark = abs(n.x) * darkEdgeStrength * 0.45;
    rgb *= (1.0 - rimMask * (0.14 + sideDark));

    // Crisp vertical top-down specular highlight + soft bounce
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
): android.graphics.RenderEffect {
    val shader = RuntimeShader(LIQUID_GLASS_27_AGSL).apply {
        setFloatUniform("resolution", widthPx.coerceAtLeast(2f), heightPx.coerceAtLeast(2f))
        setFloatUniform("cornerRadius", cornerRadiusPx)
        setFloatUniform("intensity", state.intensity)
        setFloatUniform("refractionScale", 0.7f)
        setFloatUniform("depthPx", 30f)
        val lx = if (state.ios26GyroGloss) (-0.6f + state.gyroOffsetX * 0.8f) else 0f
        val ly = if (state.ios26GyroGloss) (-0.8f + state.gyroOffsetY * 0.6f) else -1f
        setFloatUniform("lightDir", lx, ly)
        setFloatUniform(
            "tintColor",
            state.dominantTint.red,
            state.dominantTint.green,
            state.dominantTint.blue,
            state.effectiveAlpha,
        )
        setFloatUniform("darkEdgeStrength", state.darkEdgeAlpha)
        setFloatUniform("contrastOverride", if (state.increaseContrast) 1f else 0f)
    }
    val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
    return lensEffect
}

/**
 * Core reusable iOS 27 Liquid Glass container.
 * Uses architectural darkened perimeter edge + subtle top-down specular inner rim +
 * adaptive intensity fill so legibility remains crisp over ANY wallpaper.
 */
@Composable
fun LiquidGlassSurface(
    state: LiquidGlassState,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    extraAlpha: Float = 0f,
    showShadow: Boolean = true,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val baseColor = tintOverride ?: state.dominantTint
    val fillAlpha = (state.effectiveAlpha + extraAlpha).coerceIn(0.06f, 0.94f)
    val topHighlight = state.topSpecularAlpha
    val darkRim = state.darkEdgeAlpha

    val outerBorderColor = if (state.increaseContrast) {
        Color.White.copy(alpha = 0.82f)
    } else if (state.ios26GyroGloss) {
        Color.White.copy(alpha = 0.36f)
    } else {
        Color(0xFF040A18).copy(alpha = darkRim * 0.65f)
    }

    val shadowMod = if (showShadow && !state.effectiveSolid) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = Color(0x66020816),
            spotColor = Color(0x7A020816),
        )
    } else Modifier

    val innerSpecBrush = remember(topHighlight, state.ios26GyroGloss, state.gyroOffsetX, state.gyroOffsetY) {
        if (state.ios26GyroGloss) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topHighlight * 0.62f),
                    Color.White.copy(alpha = 0.08f),
                    Color(0xFF8CC8FF).copy(alpha = 0.24f),
                ),
                start = Offset(0f, 0f),
                end = Offset(400f, 400f),
            )
        } else {
            // Real iOS 27 vertical top-down specular rim + darkened sides
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topHighlight * 0.72f),
                    Color.White.copy(alpha = 0.14f),
                    Color(0xFF9AC6F8).copy(alpha = 0.22f),
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .then(shadowMod)
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (state.effectiveSolid) 0.04f else topHighlight * 0.16f),
                        baseColor.copy(alpha = fillAlpha),
                        baseColor.copy(alpha = (fillAlpha + 0.09f).coerceAtMost(0.95f)),
                    ),
                ),
                shape = shape,
            )
            .border(width = if (state.increaseContrast) 1.5.dp else 1.dp, color = outerBorderColor, shape = shape)
            .border(
                width = 0.6.dp,
                brush = innerSpecBrush,
                shape = shape,
            ),
        content = content,
    )
}

/**
 * Shared Backdrop Blur modifier (API 31–37 RenderEffect blur when modal/sheet is active).
 */
fun Modifier.axiomBackdropBlur(radiusDp: Float): Modifier {
    if (radiusDp <= 0.5f) return this
    return this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val px = radiusDp * density
            renderEffect = RenderEffect.createBlurEffect(
                px,
                px,
                android.graphics.Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        }
    }
}

/**
 * iOS 27 Toggle Switch (smooth spring pill thumb + tactile TOGGLE_ON/OFF haptic).
 */
@Composable
fun GlassToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF30D158) else Color.White.copy(alpha = 0.22f),
        animationSpec = tween(220),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "switchThumb",
    )
    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .clickable {
                GlassHaptics.toggle(view, !checked)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Animated iOS 27 Siri AI Orb (prismatic glassy swirling sphere inside Dynamic Island & Search).
 */
@Composable
fun SiriOrb27(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    animate: Boolean = true,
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
                colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                center = Offset(c.x - r * 0.25f, c.y - r * 0.3f),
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

/**
 * New iOS 27 horizontal capsule battery pill with percentage rendered cleanly inside.
 */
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
                .background(Color.White.copy(alpha = 0.32f)),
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

/**
 * Top iOS 27 Status Bar + Dynamic Island (tapping island opens AI/Search or expands media pill).
 */
@Composable
fun StatusBar27(
    batteryPercent: Int,
    isCharging: Boolean,
    isPlaying: Boolean,
    onIslandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeText = remember {
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm"))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = timeText,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )

        // Compact Dynamic Island pill with swirling Siri AI Orb
        Box(
            modifier = Modifier
                .height(26.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.94f))
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable(onClick = onIslandClick)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SiriOrb27(size = 14.dp, animate = true)
                if (isPlaying) {
                    AudioWaveBars()
                } else {
                    Spacer(Modifier.width(26.dp))
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SignalBarsIcon()
            BatteryPill27(percent = batteryPercent, isCharging = isCharging)
        }
    }
}

@Composable
private fun SignalBarsIcon() {
    Canvas(modifier = Modifier.size(width = 15.dp, height = 11.dp)) {
        val barW = size.width / 5.5f
        val heights = floatArrayOf(0.35f, 0.55f, 0.78f, 1.0f)
        for (i in heights.indices) {
            val h = size.height * heights[i]
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(i * barW * 1.4f, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(1.5f, 1.5f),
            )
        }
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
 * Refined iOS 27 Hollow Liquid Glass Clock (crisp outer frosted rim + translucent fill driven by slider).
 */
@Composable
fun HollowGlassClock27(
    timeText: String,
    glassState: LiquidGlassState,
    fontSizeSp: Float = 84f,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // Subtle drop shadow for legibility over bright twilight clouds
        Text(
            text = timeText,
            style = TextStyle(
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3.2).sp,
                color = Color(0x45051026),
            ),
            modifier = Modifier.offset(y = 2.dp),
        )
        // Translucent inner frosted glass fill (becomes crisper as intensity slider increases)
        Text(
            text = timeText,
            style = TextStyle(
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3.2).sp,
                color = Color.White.copy(
                    alpha = if (glassState.effectiveSolid) 0.92f else (0.18f + glassState.intensity * 0.45f),
                ),
            ),
        )
        // Sharp specular outer rim stroke
        Text(
            text = timeText,
            style = TextStyle(
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3.2).sp,
                color = Color.White.copy(alpha = if (glassState.increaseContrast) 0.96f else 0.78f),
                drawStyle = Stroke(width = 3.2f),
            ),
        )
    }
}
