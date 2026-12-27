package com.forwarder.smswa.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's signature: an SMS bubble (amber) handing a message along an arc to a WhatsApp
 * bubble (teal).
 *
 * - [active]: a dot travels along the arc on a loop. Off: the arc greys out and stops.
 * - [pulseKey]: each time it changes (e.g. the id of the newest delivered message), the
 *   WhatsApp bubble pulses once with an outgoing ring. No pulse for the initial value.
 */
@Composable
fun RelayGraphic(
    active: Boolean,
    pulseKey: Any?,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
) {
    val r = Relay.colors
    val reduce = LocalReduceMotion.current

    val transition = rememberInfiniteTransition(label = "relay")
    // 0..1 = dot travels, 1..1.35 = rests out of view before the next message.
    val travel by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 2600
                0f at 0 using RelayEase
                1f at 1700
                1.35f at 2600
            },
            RepeatMode.Restart,
        ),
        label = "travel",
    )

    val pulse = remember { Animatable(0f) }
    val initialKey = remember { pulseKey }
    LaunchedEffect(pulseKey) {
        if (pulseKey == initialKey || reduce) return@LaunchedEffect
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(900, easing = LinearEasing))
        pulse.snapTo(0f)
    }

    val arcColor by animateColorAsState(if (active) r.wa.copy(alpha = 0.45f) else r.line, label = "arc")
    val smsColor by animateColorAsState(if (active) r.sms else r.muted.copy(alpha = 0.5f), label = "sms")
    val waColor by animateColorAsState(if (active) r.wa else r.muted.copy(alpha = 0.5f), label = "wa")
    val glyph = Color.White
    val description = androidx.compose.ui.res.stringResource(
        if (active) com.forwarder.smswa.R.string.forwarding_on else com.forwarder.smswa.R.string.forwarding_paused
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = description
            }
    ) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val node = size.height * 0.46f
            val cy = size.height * 0.58f
            val left = Offset(node / 2f + 4f, cy)
            val right = Offset(size.width - node / 2f - 4f, cy)

            // Arc between the two bubbles.
            val start = Offset(left.x + node * 0.62f, cy - node * 0.12f)
            val end = Offset(right.x - node * 0.62f, cy - node * 0.12f)
            val ctrl = Offset(size.width / 2f, cy - size.height * 0.62f)
            val arc = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
            }
            drawPath(
                arc, arcColor,
                style = Stroke(
                    width = 3.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp.toPx())),
                ),
            )

            // Travelling message with a short fading trail.
            if (active) {
                val measure = PathMeasure().apply { setPath(arc, false) }
                val length = measure.length
                val t = if (reduce) 0.5f else travel
                if (t <= 1f) {
                    for (i in 3 downTo 0) {
                        val tt = (t - i * 0.035f).coerceIn(0f, 1f)
                        val p = measure.getPosition(length * tt)
                        val alpha = if (i == 0) 1f else 0.28f - i * 0.06f
                        val radius = (if (i == 0) 6.dp else 4.dp).toPx()
                        drawCircle(lerpColor(r.sms, r.wa, tt).copy(alpha = alpha), radius, p)
                    }
                }
            }

            // Outgoing ring when a message is delivered.
            if (pulse.value > 0f) {
                drawCircle(
                    r.wa.copy(alpha = (1f - pulse.value) * 0.5f),
                    radius = node / 2f + pulse.value * node * 0.55f,
                    center = right,
                    style = Stroke(2.dp.toPx()),
                )
            }

            drawSmsBubble(left, node, smsColor, glyph)
            val bump = if (pulse.value in 0f..0.3f && pulse.value > 0f) 1f + (pulse.value / 0.3f) * 0.1f
            else if (pulse.value > 0.3f) 1.1f - ((pulse.value - 0.3f) / 0.7f) * 0.1f else 1f
            scale(bump, pivot = right) { drawWaBubble(right, node, waColor, glyph) }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

/** Rounded-square bubble with a tail at bottom left and three text lines: an SMS. */
private fun DrawScope.drawSmsBubble(c: Offset, size: Float, color: Color, glyph: Color) {
    val half = size / 2f
    drawRoundRect(color, Offset(c.x - half, c.y - half), Size(size, size * 0.86f), CornerRadius(size * 0.26f))
    val tail = Path().apply {
        moveTo(c.x - half + size * 0.18f, c.y + half * 0.62f)
        lineTo(c.x - half + size * 0.06f, c.y + half * 1.0f)
        lineTo(c.x - half + size * 0.42f, c.y + half * 0.62f)
        close()
    }
    drawPath(tail, color)
    val lineW = size * 0.08f
    listOf(0.52f, 0.40f, 0.30f).forEachIndexed { i, w ->
        val y = c.y - half + size * (0.26f + i * 0.17f)
        drawLine(
            glyph, Offset(c.x - half + size * 0.2f, y), Offset(c.x - half + size * (0.2f + w), y),
            strokeWidth = lineW, cap = StrokeCap.Round,
        )
    }
}

/** Round bubble with a tail at bottom right and a paper-plane glyph: a sent chat message. */
private fun DrawScope.drawWaBubble(c: Offset, size: Float, color: Color, glyph: Color) {
    val half = size / 2f
    drawCircle(color, half, c)
    val tail = Path().apply {
        moveTo(c.x + half * 0.45f, c.y + half * 0.72f)
        lineTo(c.x + half * 1.02f, c.y + half * 1.02f)
        lineTo(c.x + half * 0.82f, c.y + half * 0.40f)
        close()
    }
    drawPath(tail, color)
    // Paper plane, optically nudged right of centre.
    val s = size * 0.34f
    val ox = c.x + size * 0.03f
    val plane = Path().apply {
        moveTo(ox - s * 0.55f, c.y - s * 0.5f)
        lineTo(ox + s * 0.62f, c.y)
        lineTo(ox - s * 0.55f, c.y + s * 0.5f)
        lineTo(ox - s * 0.3f, c.y)
        close()
    }
    drawPath(plane, glyph)
}
