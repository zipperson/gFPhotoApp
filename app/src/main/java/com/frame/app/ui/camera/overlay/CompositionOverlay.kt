package com.frame.app.ui.camera.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.frame.app.domain.composition.GroupFraming
import com.frame.app.domain.service.OverlaySpec
import com.frame.app.ui.theme.FrameAi
import com.frame.app.ui.theme.FrameGreen
import com.frame.app.ui.theme.FrameAccent
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val LevelGreen = FrameGreen
private val AiCyan = FrameAi

// Every guide is drawn on a dark halo so it stays readable over bright skies,
// white walls and busy scenes alike. Widths are in dp (not raw pixels), so the
// lines look the same on every phone; before, they shrank to under 1dp on
// high-density screens and vanished into the background.
private val HaloColor = Color.Black.copy(alpha = 0.5f)
private const val HALO_EXTRA_DP = 3f

/** Thirds are a quiet reference, but never so faint they disappear. */
private const val THIRDS_ALPHA_FACTOR = 0.7f
private const val THIRDS_MIN_ALPHA = 0.4f
private const val THIRDS_DP = 1f

/** Lowest opacity the guides are drawn at, whatever the setting says. */
const val MIN_GUIDE_ALPHA = 0.6f

private const val BRACKET_DP = 3f
private const val ZONE_DP = 3f
private const val AI_ZONE_DP = 3.5f
private const val ARROW_DP = 4f
private const val FACE_DP = 2.5f
private const val CROSS_DP = 2.5f
private const val LEVEL_DP = 3f

/**
 * Single Canvas that renders the whole composition overlay from an [OverlaySpec].
 * Everything is drawn in normalized space mapped to the canvas via
 * [OverlayMapping]. White/yellow/green/cyan with [OverlaySpec.opacity], each on a
 * dark halo for contrast.
 */
@Composable
fun CompositionOverlay(
    spec: OverlaySpec,
    modifier: Modifier = Modifier,
) {
    // Smooth the horizon color between yellow and green as level is gained/lost.
    val horizonColor by animateColorAsState(
        targetValue = if (spec.horizon?.isLevel == true) LevelGreen else FrameAccent,
        label = "horizonColor",
    )

    // Same idea for the flat-level bubble: yellow while tilted, green when flat.
    val bubbleColor by animateColorAsState(
        targetValue = if (spec.flatLevel?.isFlat == true) LevelGreen else FrameAccent,
        label = "bubbleColor",
    )

    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        val map = OverlayMapping.forCanvas(size.width, size.height)
        // The opacity setting can soften guides but never below a readable floor.
        val guideAlpha = spec.opacity.coerceIn(MIN_GUIDE_ALPHA, 1f)

        // Draw order = z-order (back to front): grid, target zones, subject box,
        // horizon, then the center crosshair last so it sits on top of everything.

        if (spec.showThirds) {
            val thirds = Color.White.copy(
                alpha = (spec.opacity * THIRDS_ALPHA_FACTOR).coerceAtLeast(THIRDS_MIN_ALPHA),
            )
            listOf(1f / 3f, 2f / 3f).forEach { f ->
                haloLine(thirds, Offset(map.x(f), 0f), Offset(map.x(f), size.height), THIRDS_DP)
                haloLine(thirds, Offset(0f, map.y(f)), Offset(size.width, map.y(f)), THIRDS_DP)
            }
        }

        // Target placement guidance: draw the target zone first (behind), then
        // an arrow from the subject toward it. Greens when aligned.
        spec.target?.let { t ->
            val guideColor = if (t.aligned) LevelGreen else Color.White
            val tl = Offset(map.x(t.targetRect.left), map.y(t.targetRect.top))
            val zone = Size(
                width = t.targetRect.width * size.width,
                height = t.targetRect.height * size.height,
            )
            haloRoundRect(guideColor.copy(alpha = guideAlpha), tl, zone, radiusDp = 12f, widthDp = ZONE_DP)

            // Caption on the target zone.
            val caption = if (t.aligned) t.alignedLabel else t.label
            if (caption.isNotEmpty()) {
                drawCaption(
                    textMeasurer = textMeasurer,
                    text = caption,
                    color = if (t.aligned) LevelGreen else Color.White,
                    centerX = map.x(t.targetRect.centerX),
                    zoneTop = tl.y,
                )
            }

            // Arrow from current subject center -> target center (only if not yet
            // aligned and we know where the subject is).
            if (!t.aligned && t.subjectCenter != null) {
                val from = Offset(map.x(t.subjectCenter.x), map.y(t.subjectCenter.y))
                val to = Offset(map.x(t.targetRect.centerX), map.y(t.targetRect.centerY))
                drawGuidanceArrow(from, to, FrameAccent)
            }
        }

        // AI-suggested target zone (distinct cyan; greens when aligned), with an
        // arrow from the subject toward it and a label that confirms on success.
        spec.aiTarget?.let { t ->
            val r = t.targetRect
            val color = if (t.aligned) LevelGreen else AiCyan
            val tl = Offset(map.x(r.left), map.y(r.top))
            val zone = Size(r.width * size.width, r.height * size.height)
            haloRoundRect(color, tl, zone, radiusDp = 12f, widthDp = AI_ZONE_DP)
            drawCaption(
                textMeasurer = textMeasurer,
                text = if (t.aligned) "Nailed it!" else "AI suggests",
                color = color,
                centerX = map.x(r.centerX),
                zoneTop = tl.y,
            )

            // Arrow from screen center -> target center, telling the user which
            // way to move the camera. Drawn whenever the target isn't centered.
            val center = Offset(size.width / 2f, size.height / 2f)
            val targetCenter = Offset(map.x(r.centerX), map.y(r.centerY))
            val dist = hypot(targetCenter.x - center.x, targetCenter.y - center.y)
            if (dist > dp(16f)) {
                drawGuidanceArrow(center, targetCenter, AiCyan)
            } else {
                // Target is essentially centered: mark the center as "good spot".
                haloCircle(AiCyan, radius = dp(5f), center = center, widthDp = 2.5f)
            }
        }

        spec.subjectBox?.let { box ->
            drawSubjectBrackets(
                map.x(box.left), map.y(box.top), map.x(box.right), map.y(box.bottom),
                color = FrameAccent.copy(alpha = guideAlpha),
            )
        }

        // Group mode: a rounded outline around each face. Faces touching an
        // edge are yellow ("act on this"), the rest white.
        spec.faces.forEach { face ->
            val cut = GroupFraming.isClipped(face)
            haloRoundRect(
                color = (if (cut) FrameAccent else Color.White).copy(alpha = guideAlpha),
                topLeft = Offset(map.x(face.left), map.y(face.top)),
                boxSize = Size(face.width * size.width, face.height * size.height),
                radiusDp = 8f,
                widthDp = FACE_DP,
            )
        }

        // Landmark dots (head/shoulders/hips/etc.) over the subject.
        spec.landmarks.forEach { lm ->
            haloCircle(
                color = FrameAccent,
                radius = dp(2.5f),
                center = Offset(map.x(lm.position.x), map.y(lm.position.y)),
            )
        }

        spec.horizon?.let { horizon ->
            drawHorizon(horizon.rollDegrees, horizonColor)
        }

        spec.flatLevel?.let { flat ->
            drawFlatLevel(flat.offsetX, flat.offsetY, bubbleColor)
        }

        if (spec.showCenterCrosshair) {
            val cx = map.x(0.5f)
            val cy = map.y(0.5f)
            val arm = size.minDimension * 0.03f
            // White = reference (yellow is reserved for "act on this").
            val cross = Color.White.copy(alpha = guideAlpha)
            haloLine(cross, Offset(cx - arm, cy), Offset(cx + arm, cy), CROSS_DP)
            haloLine(cross, Offset(cx, cy - arm), Offset(cx, cy + arm), CROSS_DP)
        }
    }
}

// --- Drawing helpers -------------------------------------------------------

private fun DrawScope.dp(value: Float): Float = value * density

/** A line with a dark halo underneath so it reads on any background. */
private fun DrawScope.haloLine(color: Color, start: Offset, end: Offset, widthDp: Float) {
    drawLine(HaloColor, start, end, strokeWidth = dp(widthDp + HALO_EXTRA_DP), cap = StrokeCap.Round)
    drawLine(color, start, end, strokeWidth = dp(widthDp), cap = StrokeCap.Round)
}

private fun DrawScope.haloRoundRect(
    color: Color,
    topLeft: Offset,
    boxSize: Size,
    radiusDp: Float,
    widthDp: Float,
) {
    val corner = CornerRadius(dp(radiusDp), dp(radiusDp))
    drawRoundRect(
        HaloColor, topLeft, boxSize, corner,
        style = Stroke(width = dp(widthDp + HALO_EXTRA_DP)),
    )
    drawRoundRect(color, topLeft, boxSize, corner, style = Stroke(width = dp(widthDp)))
}

/** A circle with a dark halo. Filled when [widthDp] is null, otherwise an outline. */
private fun DrawScope.haloCircle(color: Color, radius: Float, center: Offset, widthDp: Float? = null) {
    if (widthDp == null) {
        drawCircle(HaloColor, radius = radius + dp(HALO_EXTRA_DP / 2f), center = center)
        drawCircle(color, radius = radius, center = center)
    } else {
        drawCircle(HaloColor, radius, center, style = Stroke(width = dp(widthDp + HALO_EXTRA_DP)))
        drawCircle(color, radius, center, style = Stroke(width = dp(widthDp)))
    }
}

/** A short label centred above a target zone (inside it if there's no room above). */
private fun DrawScope.drawCaption(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    color: Color,
    centerX: Float,
    zoneTop: Float,
) {
    val layout = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            background = Color.Black.copy(alpha = 0.7f),
        ),
    )
    val x = (centerX - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
    val gap = dp(4f)
    val rawY = zoneTop - layout.size.height - gap
    val y = if (rawY < 0f) zoneTop + gap else rawY
    drawText(layout, topLeft = Offset(x, y))
}

/**
 * Draw a directional arrow from [from] to [to] with a simple arrowhead, guiding
 * the user to move the camera so the subject lands in the target.
 */
private fun DrawScope.drawGuidanceArrow(from: Offset, to: Offset, color: Color) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = hypot(dx, dy)
    if (len < dp(12f)) return // basically on target; skip the arrow

    haloLine(color, from, to, ARROW_DP)

    // Arrowhead at the target end.
    val ux = dx / len
    val uy = dy / len
    val head = dp(14f)
    val spread = 0.5f // radians off-axis
    val c = cos(spread)
    val s = sin(spread)
    // Rotate the reverse direction by +/- spread for the two barbs.
    val leftX = to.x - head * (ux * c - uy * s)
    val leftY = to.y - head * (uy * c + ux * s)
    val rightX = to.x - head * (ux * c + uy * s)
    val rightY = to.y - head * (uy * c - ux * s)
    haloLine(color, to, Offset(leftX, leftY), ARROW_DP)
    haloLine(color, to, Offset(rightX, rightY), ARROW_DP)
}

/**
 * Draw the subject box as four corner brackets (viewfinder "Framed" look) rather
 * than a full rectangle, so it frames the subject without boxing them in.
 */
private fun DrawScope.drawSubjectBrackets(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
) {
    val w = right - left
    val h = bottom - top
    // Corner arm length scales with box size but is clamped for small subjects.
    val arm = (minOf(w, h) * 0.22f).coerceIn(dp(14f), dp(40f))
    val width = BRACKET_DP

    haloLine(color, Offset(left, top), Offset(left + arm, top), width)
    haloLine(color, Offset(left, top), Offset(left, top + arm), width)
    haloLine(color, Offset(right, top), Offset(right - arm, top), width)
    haloLine(color, Offset(right, top), Offset(right, top + arm), width)
    haloLine(color, Offset(left, bottom), Offset(left + arm, bottom), width)
    haloLine(color, Offset(left, bottom), Offset(left, bottom - arm), width)
    haloLine(color, Offset(right, bottom), Offset(right - arm, bottom), width)
    haloLine(color, Offset(right, bottom), Offset(right, bottom - arm), width)
}

/**
 * Bubble level for top-down shots: a fixed white ring with a cross, and a
 * bubble that drifts toward the high side. Lower that edge to centre it.
 * [offsetX]/[offsetY] are -1..1 of the ring radius.
 */
private fun DrawScope.drawFlatLevel(offsetX: Float, offsetY: Float, bubbleColor: Color) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val ring = size.minDimension * 0.16f

    haloCircle(Color.White, ring, center, widthDp = LEVEL_DP)
    val tick = ring * 0.25f
    haloLine(Color.White, Offset(center.x - tick, center.y), Offset(center.x + tick, center.y), LEVEL_DP)
    haloLine(Color.White, Offset(center.x, center.y - tick), Offset(center.x, center.y + tick), LEVEL_DP)

    val bubble = Offset(center.x + offsetX * ring, center.y + offsetY * ring)
    haloCircle(bubbleColor, radius = ring * 0.22f, center = bubble)
}

/** Draw the center level/horizon indicator: fixed ticks + a rolling line. */
private fun DrawScope.drawHorizon(rollDegrees: Float, color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val half = size.minDimension * 0.16f
    val gap = half * 0.35f
    val tickLen = half * 0.4f

    haloLine(Color.White, Offset(cx - half - tickLen, cy), Offset(cx - half, cy), LEVEL_DP)
    haloLine(Color.White, Offset(cx + half, cy), Offset(cx + half + tickLen, cy), LEVEL_DP)

    val rad = Math.toRadians(rollDegrees.toDouble())
    val dx = (cos(rad) * (half - gap)).toFloat()
    val dy = (sin(rad) * (half - gap)).toFloat()
    haloLine(color, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), LEVEL_DP + 1f)
    haloCircle(color, radius = dp(2.5f), center = Offset(cx, cy))
}
