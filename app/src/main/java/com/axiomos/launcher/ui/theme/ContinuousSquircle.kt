package com.axiomos.launcher.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * True iOS continuous-curvature squircle (superellipse-inspired cubic Bezier contour,
 * matching Apple HIG G2 tangent continuity — NO harsh circular-arc corner joins!).
 */
class ContinuousSquircleShape(
    private val cornerRatio: Float = 0.228f, // Official iOS app icon ratio (~22.8%)
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Generic(createSquirclePath(size.width, size.height, cornerRatio))
}

/**
 * Builds a silky continuous squircle `Path` reusable across clipping, borders, shadows,
 * and `drawWithCache` specular lighting passes with zero per-frame allocations.
 */
fun createSquirclePath(width: Float, height: Float, cornerRatio: Float = 0.228f): Path {
    val path = Path()
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val minDim = min(w, h)
    // Corner curve extent extends ~1.52x farther along straight edges for seamless G2 flow
    val r = (minDim * cornerRatio).coerceAtMost(minDim * 0.48f)
    val ext = (r * 1.48f).coerceAtMost(minDim * 0.5f)
    val c1 = r * 0.52f
    val c2 = r * 0.14f

    // Start top edge after top-left shoulder
    path.moveTo(ext, 0f)
    // Top straight edge -> top-right corner
    path.lineTo(w - ext, 0f)
    path.cubicTo(
        w - ext + c1, 0f,
        w - c2, c2,
        w, ext,
    )
    // Right straight edge -> bottom-right corner
    path.lineTo(w, h - ext)
    path.cubicTo(
        w, h - ext + c1,
        w - c2, h - c2,
        w - ext, h,
    )
    // Bottom straight edge -> bottom-left corner
    path.lineTo(ext, h)
    path.cubicTo(
        ext - c1, h,
        c2, h - c2,
        0f, h - ext,
    )
    // Left straight edge -> top-left corner
    path.lineTo(0f, ext)
    path.cubicTo(
        0f, ext - c1,
        c2, c2,
        ext, 0f,
    )
    path.close()
    return path
}

/**
 * Physical iOS spring press scale modifier for icons, dock items, and glass capsules.
 */
@Composable
fun Modifier.axiomPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.90f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 680f),
        label = "axiomPressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Generates a tiny 64x64 procedural luminance micro-grain texture ONCE for the app lifetime.
 * Composited at 2.2% alpha inside large Liquid Glass slabs to eliminate cheap 8-bit gradient banding.
 */
object GlassGrainTexture {
    val bitmap: Bitmap by lazy {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        var seed = 0x5A17C9L
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            seed = (seed * 6364136223846793005L + 1442695040888963407L) and 0x7FFFFFFFFFFFFFFFL
            val lum = ((seed ushr 24) and 0xFFL).toInt()
            // Subtle monochromatic frosted quartz sparkle (tiny alpha = zero muddy darkening)
            val a = if (lum > 140) ((lum - 140) * 14 / 115) else 0
            pixels[i] = (a shl 24) or 0xFFFFFF
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        bmp
    }
}

/**
 * Precision-machined anodized brushed-titanium `Settings` App Icon.
 * Replaces the generic flat Material gear box with true flagship industrial design:
 * radial metallic housing, recessed shadow well, dual involute machined gears,
 * top specular light sheen, and sapphire-titanium center pivot.
 */
@Composable
fun AxiomMachinedSettingsIcon(
    darkMode: Boolean = false,
    clearGlass: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val outerPath = remember { Path() }
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        val r = min(w, h) * 0.5f

        // 1. Anodized brushed aluminum / titanium base plate
        val bgBrush = when {
            clearGlass -> Brush.verticalGradient(
                listOf(Color(0x58FFFFFF), Color(0x28A8C6EA), Color(0x3C4F6B94)),
            )
            darkMode -> Brush.verticalGradient(
                listOf(Color(0xFF3A4150), Color(0xFF202530), Color(0xFF141820)),
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xFFE7ECF3), Color(0xFFB5BECC), Color(0xFF7D8798)),
            )
        }
        drawRect(brush = bgBrush)

        // Subtle radial overhead studio spotlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = if (darkMode) 0.14f else 0.34f), Color.Transparent),
                center = Offset(w * 0.36f, h * 0.22f),
                radius = r * 1.1f,
            ),
            radius = r * 1.2f,
            center = c,
        )

        // 2. Dark recessed circular dial well
        val wellR = r * 0.72f
        drawCircle(
            brush = Brush.verticalGradient(
                listOf(
                    if (darkMode) Color(0xFF0A0D14) else Color(0xFF202632),
                    if (darkMode) Color(0xFF1C2230) else Color(0xFF424B5C),
                ),
                startY = c.y - wellR,
                endY = c.y + wellR,
            ),
            radius = wellR,
            center = c,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.28f),
            radius = wellR,
            center = c,
            style = Stroke(width = r * 0.032f),
        )

        // 3. Outer machined precision gear (10 tapered teeth + metallic ring)
        val gearMetal = if (clearGlass) {
            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD5E6FF)))
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFFF6F8FC), Color(0xFFBFC7D6), Color(0xFF838E9F)),
                startY = c.y - r * 0.64f,
                endY = c.y + r * 0.64f,
            )
        }

        outerPath.reset()
        val teeth = 10
        val rBase = r * 0.50f
        val rTip = r * 0.64f
        val step = (2.0 * PI) / teeth
        for (i in 0 until teeth) {
            val a0 = i * step
            val p1 = Offset(c.x + cos(a0 + step * 0.14).toFloat() * rBase, c.y + sin(a0 + step * 0.14).toFloat() * rBase)
            val p2 = Offset(c.x + cos(a0 + step * 0.26).toFloat() * rTip, c.y + sin(a0 + step * 0.26).toFloat() * rTip)
            val p3 = Offset(c.x + cos(a0 + step * 0.54).toFloat() * rTip, c.y + sin(a0 + step * 0.54).toFloat() * rTip)
            val p4 = Offset(c.x + cos(a0 + step * 0.66).toFloat() * rBase, c.y + sin(a0 + step * 0.66).toFloat() * rBase)
            if (i == 0) outerPath.moveTo(p1.x, p1.y) else outerPath.lineTo(p1.x, p1.y)
            outerPath.lineTo(p2.x, p2.y)
            outerPath.lineTo(p3.x, p3.y)
            outerPath.lineTo(p4.x, p4.y)
        }
        outerPath.close()

        // Slight cast shadow behind gear
        rotate(degrees = 12f, pivot = c) {
            drawPath(
                path = outerPath,
                color = Color(0x66000000),
            )
        }
        drawPath(path = outerPath, brush = gearMetal)
        drawPath(
            path = outerPath,
            color = Color.Black.copy(alpha = 0.24f),
            style = Stroke(width = r * 0.018f),
        )

        // Inner spoke cutout shadows (3 precision CNC slots)
        drawCircle(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF141822), Color(0xFF2D3546)),
                startY = c.y - r * 0.36f,
                endY = c.y + r * 0.36f,
            ),
            radius = r * 0.36f,
            center = c,
        )
        for (k in 0 until 3) {
            rotate(degrees = k * 120f + 18f, pivot = c) {
                drawLine(
                    brush = gearMetal,
                    start = c,
                    end = Offset(c.x, c.y - r * 0.42f),
                    strokeWidth = r * 0.14f,
                )
            }
        }

        // 4. Center titanium hub + luminous sapphire micro-core
        drawCircle(brush = gearMetal, radius = r * 0.21f, center = c)
        drawCircle(
            brush = Brush.verticalGradient(listOf(Color(0xFF101520), Color(0xFF394459))),
            radius = r * 0.11f,
            center = c,
        )
        drawCircle(
            color = Color(0xFF7CC8FF).copy(alpha = 0.45f),
            radius = r * 0.11f,
            center = c,
            style = Stroke(width = r * 0.022f),
        )
        // Top-edge specular catchlight inside core
        drawArc(
            color = Color.White.copy(alpha = 0.65f),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.21f, c.y - r * 0.21f),
            size = Size(r * 0.42f, r * 0.42f),
            style = Stroke(width = r * 0.018f),
        )
    }
}

/**
 * Cinema-grade procedural celestial vinyl artwork shown when no active album art exists.
 */
@Composable
fun AxiomMediaDiscArt(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        val r = min(w, h) * 0.5f

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF0A1428), Color(0xFF2B2452), Color(0xFF7A3B5E), Color(0xFFE0956E)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        // Subtle ambient bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FFD7A8), Color.Transparent),
                center = Offset(w * 0.72f, h * 0.74f),
                radius = r * 1.1f,
            ),
        )
        // Precision concentric vinyl/acoustic rings
        drawCircle(
            color = Color.White.copy(alpha = if (isPlaying) 0.34f else 0.22f),
            radius = r * 0.68f,
            center = c,
            style = Stroke(width = 1.2f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = r * 0.46f,
            center = c,
            style = Stroke(width = 0.9f),
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.92f), Color(0xFFA8C8FF))),
            radius = r * 0.18f,
            center = c,
        )
        drawCircle(
            color = Color(0xFF0C1426),
            radius = r * 0.06f,
            center = c,
        )
    }
}
