package rw.vedalabs.security.momo.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/*
 * Original, resolution-independent animations drawn in code. They replace stock images and GIFs:
 * no licences to worry about, a few kilobytes instead of megabytes, crisp on every screen, and they
 * follow the theme. Each one tells a single idea in a few seconds, then loops.
 */

enum class ShieldState { PROTECTED, PARTIAL, PAUSED }

private val ScamRed = Color(0xFFFF5A5F)
private val Amber = Color(0xFFFFC94D)

/** Progress 0..1 that loops forever. */
@Composable
private fun rememberLoop(periodMillis: Int): Float {
    val transition = rememberInfiniteTransition(label = "loop")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    return value
}

private fun ease(x: Float) = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))
private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

// ------------------------------------------------------------------ shield blocks scam messages

/**
 * A shield in the middle; scam messages fly in from both sides. When protected they hit the
 * shield and burst into sparks (blocked). When protection is incomplete they sail straight
 * through, so the animation shows what is at stake. Paused: just a sleeping shield.
 */
@Composable
fun ShieldBlockScene(
    state: ShieldState,
    modifier: Modifier = Modifier,
    shield: Color = Color.White,
    mark: Color = Color(0xFF2B3BC8),
) {
    val t = rememberLoop(5200)
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sw = size.height * 0.5f // shield width

        // How hard the shield is "hit" right now, for a little pulse.
        var hit = 0f
        val bubbles = listOf(Triple(-1f, 0.28f, 0f), Triple(1f, 0.72f, 0.5f))
        if (state == ShieldState.PROTECTED) {
            for ((_, _, offset) in bubbles) {
                val u = (t + offset) % 1f
                if (u > 0.5f) hit = max(hit, sin(PI.toFloat() * ((u - 0.5f) / 0.5f)))
            }
        }

        drawCircle(shield.copy(alpha = 0.10f + 0.05f * hit), radius = sw * 0.95f, center = Offset(cx, cy))
        drawCircle(shield.copy(alpha = 0.06f), radius = sw * 1.35f, center = Offset(cx, cy))

        scale(1f + 0.06f * hit, pivot = Offset(cx, cy)) {
            drawShield(cx, cy, sw, state, shield, mark)
        }

        if (state != ShieldState.PAUSED) {
            for ((side, yFrac, offset) in bubbles) {
                val u = (t + offset) % 1f
                val startX = cx + side * (size.width / 2f + sw * 0.4f)
                val start = Offset(startX, size.height * yFrac)
                val target = Offset(cx + side * sw * 0.66f, cy + (yFrac - 0.5f) * size.height * 0.45f)
                if (u <= 0.5f) {
                    val p = ease(u / 0.5f)
                    drawScamBubble(lerp(start, target, p), 1f, 1f)
                } else {
                    val b = (u - 0.5f) / 0.5f
                    if (state == ShieldState.PROTECTED) {
                        if (b < 0.35f) drawScamBubble(target, 1f - b / 0.35f, 1f - b / 0.35f)
                        drawSparks(target, b, sw, shield)
                    } else {
                        // Unprotected: it just keeps going, straight across.
                        val exit = Offset(cx - side * (size.width / 2f + sw * 0.4f), target.y)
                        drawScamBubble(lerp(target, exit, ease(b)), 1f, 1f - b * 0.6f)
                    }
                }
            }
        }
    }
}

private fun DrawScope.shieldPath(cx: Float, cy: Float, w: Float): Path {
    val h = w * 1.18f
    val top = cy - h / 2f
    val bottom = cy + h / 2f
    return Path().apply {
        moveTo(cx, top)
        lineTo(cx + w / 2f, top + h * 0.13f)
        lineTo(cx + w / 2f, top + h * 0.52f)
        cubicTo(cx + w / 2f, top + h * 0.80f, cx + w * 0.18f, top + h * 0.95f, cx, bottom)
        cubicTo(cx - w * 0.18f, top + h * 0.95f, cx - w / 2f, top + h * 0.80f, cx - w / 2f, top + h * 0.52f)
        lineTo(cx - w / 2f, top + h * 0.13f)
        close()
    }
}

private fun DrawScope.drawShield(cx: Float, cy: Float, w: Float, state: ShieldState, shield: Color, mark: Color) {
    val fill = when (state) {
        ShieldState.PROTECTED -> shield
        ShieldState.PARTIAL -> Amber
        ShieldState.PAUSED -> shield.copy(alpha = 0.55f)
    }
    drawPath(shieldPath(cx, cy, w), fill)
    val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (state) {
        ShieldState.PROTECTED -> drawPath(
            Path().apply {
                moveTo(cx - w * 0.22f, cy + w * 0.02f)
                lineTo(cx - w * 0.06f, cy + w * 0.17f)
                lineTo(cx + w * 0.25f, cy - w * 0.17f)
            },
            mark, style = stroke,
        )
        ShieldState.PARTIAL -> {
            drawLine(Color(0xFF5C3B00), Offset(cx, cy - w * 0.22f), Offset(cx, cy + w * 0.04f), w * 0.1f, StrokeCap.Round)
            drawCircle(Color(0xFF5C3B00), w * 0.055f, Offset(cx, cy + w * 0.2f))
        }
        ShieldState.PAUSED -> {
            drawLine(mark, Offset(cx - w * 0.11f, cy - w * 0.17f), Offset(cx - w * 0.11f, cy + w * 0.17f), w * 0.1f, StrokeCap.Round)
            drawLine(mark, Offset(cx + w * 0.11f, cy - w * 0.17f), Offset(cx + w * 0.11f, cy + w * 0.17f), w * 0.1f, StrokeCap.Round)
        }
    }
}

/** A red speech bubble with an exclamation mark: the scam message. */
private fun DrawScope.drawScamBubble(center: Offset, scale: Float, alpha: Float) {
    if (scale <= 0f || alpha <= 0f) return
    val bw = size.height * 0.34f * scale
    val bh = bw * 0.62f
    val topLeft = Offset(center.x - bw / 2f, center.y - bh / 2f)
    drawRoundRect(ScamRed.copy(alpha = alpha), topLeft, Size(bw, bh), CornerRadius(bh * 0.3f))
    drawPath(
        Path().apply {
            moveTo(topLeft.x + bw * 0.16f, topLeft.y + bh * 0.9f)
            lineTo(topLeft.x + bw * 0.12f, topLeft.y + bh * 1.28f)
            lineTo(topLeft.x + bw * 0.34f, topLeft.y + bh * 0.92f)
            close()
        },
        ScamRed.copy(alpha = alpha),
    )
    val white = Color.White.copy(alpha = alpha)
    drawLine(white, Offset(center.x, center.y - bh * 0.24f), Offset(center.x, center.y + bh * 0.06f), bh * 0.14f, StrokeCap.Round)
    drawCircle(white, bh * 0.08f, Offset(center.x, center.y + bh * 0.26f))
}

/** Sparks flying outward from the point of impact. */
private fun DrawScope.drawSparks(at: Offset, b: Float, shieldWidth: Float, color: Color) {
    val dist = b * shieldWidth * 0.5f
    val alpha = (1f - b).coerceIn(0f, 1f)
    for (k in 0 until 10) {
        val a = (2.0 * PI * k / 10).toFloat()
        val p = Offset(at.x + cos(a) * dist, at.y + sin(a) * dist)
        drawCircle(color.copy(alpha = alpha), size.height * 0.022f * (1f - b * 0.6f), p)
    }
}

// ------------------------------------------------------------------ the phone shouts a warning

/** A phone receives a message, flashes red, shakes, and sound waves ring out: "it speaks to you". */
@Composable
fun AlertScene(modifier: Modifier = Modifier) {
    val t = rememberLoop(4800)
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val pw = size.height * 0.46f
        val ph = size.height * 0.9f

        val alert = when {
            t < 0.30f -> 0f
            t < 0.40f -> (t - 0.30f) / 0.10f
            t < 0.88f -> 1f
            else -> 1f - (t - 0.88f) / 0.12f
        }
        val shake = if (t in 0.30f..0.80f) sin((t - 0.30f) * 70f) * size.height * 0.007f * alert else 0f

        // Sound waves behind the phone.
        if (alert > 0f) {
            for (k in 0 until 3) {
                val w = (((t - 0.30f) * 1.5f) - k * 0.2f).coerceIn(0f, 1f)
                if (w <= 0f || w >= 1f) continue
                val r = pw * 0.75f + w * pw * 0.9f
                val style = Stroke(width = size.height * 0.018f, cap = StrokeCap.Round)
                val c = Color.White.copy(alpha = (1f - w) * 0.75f * alert)
                drawArc(c, 150f, 60f, false, Offset(cx - r, cy - r), Size(2 * r, 2 * r), style = style)
                drawArc(c, -30f, 60f, false, Offset(cx - r, cy - r), Size(2 * r, 2 * r), style = style)
            }
        }

        translate(left = shake) {
            val left = cx - pw / 2f
            val top = cy - ph / 2f
            drawRoundRect(Color.White, Offset(left, top), Size(pw, ph), CornerRadius(pw * 0.16f))
            val screenTL = Offset(left + pw * 0.07f, top + ph * 0.06f)
            val screenSize = Size(pw * 0.86f, ph * 0.88f)
            val calm = Color(0xFFE6EAFF)
            drawRoundRect(lerpColor(calm, ScamRed, alert * 0.85f), screenTL, screenSize, CornerRadius(pw * 0.1f))

            // The incoming message slides in from the right.
            val slide = ease(t / 0.22f)
            val bubbleW = screenSize.width * 0.78f
            val bubbleH = screenSize.height * 0.17f
            val bx = lerpF(cx + size.width * 0.6f, screenTL.x + (screenSize.width - bubbleW) / 2f, slide)
            val by = screenTL.y + screenSize.height * 0.12f
            val bubbleColor = lerpColor(Color(0xFFB9C3FF), Color.White, alert)
            drawRoundRect(bubbleColor, Offset(bx, by), Size(bubbleW, bubbleH), CornerRadius(bubbleH * 0.35f))
            drawLine(Color(0xFF8D9AE8).copy(alpha = 1f - alert), Offset(bx + bubbleW * 0.12f, by + bubbleH * 0.38f), Offset(bx + bubbleW * 0.8f, by + bubbleH * 0.38f), bubbleH * 0.12f, StrokeCap.Round)
            drawLine(Color(0xFF8D9AE8).copy(alpha = 1f - alert), Offset(bx + bubbleW * 0.12f, by + bubbleH * 0.68f), Offset(bx + bubbleW * 0.55f, by + bubbleH * 0.68f), bubbleH * 0.12f, StrokeCap.Round)

            // Big "!" once the warning fires.
            if (alert > 0f) {
                val ex = screenTL.x + screenSize.width / 2f
                val ey = screenTL.y + screenSize.height * 0.62f
                val s = pw * 0.16f * (0.6f + 0.4f * alert)
                val white = Color.White.copy(alpha = alert)
                drawLine(white, Offset(ex, ey - s * 1.5f), Offset(ex, ey + s * 0.3f), s * 0.55f, StrokeCap.Round)
                drawCircle(white, s * 0.32f, Offset(ex, ey + s * 1.15f))
            }
        }
    }
}

// ------------------------------------------------------------------ your PIN stays private

/** A padlock that snaps shut, then four masked PIN dots appear: "we never see your PIN". */
@Composable
fun PrivacyScene(modifier: Modifier = Modifier, mark: Color = Color(0xFF2B3BC8)) {
    val t = rememberLoop(5200)
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val cx = size.width / 2f
        val bw = size.height * 0.46f
        val bh = bw * 0.82f
        val top = size.height * 0.36f

        // 0 = open, 1 = closed; reopens quietly at the end so the loop has no jump.
        val closed = when {
            t < 0.10f -> 0f
            t < 0.28f -> ease((t - 0.10f) / 0.18f)
            t < 0.88f -> 1f
            else -> 1f - ease((t - 0.88f) / 0.12f)
        }
        val lift = (1f - closed) * bh * 0.38f

        drawCircle(Color.White.copy(alpha = 0.10f), size.height * 0.5f, Offset(cx, size.height * 0.5f))

        // Shackle (the U-shaped bar), then the body over it.
        val r = bw * 0.30f
        val stroke = Stroke(width = bw * 0.13f, cap = StrokeCap.Round)
        val y0 = top - lift
        drawArc(Color.White, 180f, 180f, false, Offset(cx - r, y0 - r), Size(2 * r, 2 * r), style = stroke)
        drawLine(Color.White, Offset(cx - r, y0), Offset(cx - r, top + bh * 0.1f), bw * 0.13f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx + r, y0), Offset(cx + r, top + bh * 0.1f), bw * 0.13f, StrokeCap.Round)
        drawRoundRect(Color.White, Offset(cx - bw / 2f, top), Size(bw, bh), CornerRadius(bw * 0.14f))
        drawCircle(mark, bw * 0.075f, Offset(cx, top + bh * 0.4f))
        drawLine(mark, Offset(cx, top + bh * 0.42f), Offset(cx, top + bh * 0.68f), bw * 0.06f, StrokeCap.Round)

        // Four masked PIN digits pop in one after another.
        val fadeOut = if (t > 0.88f) 1f - (t - 0.88f) / 0.12f else 1f
        for (k in 0 until 4) {
            val a = ((t - 0.40f - k * 0.07f) / 0.07f).coerceIn(0f, 1f) * fadeOut
            if (a <= 0f) continue
            val x = cx + (k - 1.5f) * bw * 0.34f
            drawCircle(Color.White.copy(alpha = a), size.height * 0.032f * (0.5f + 0.5f * a), Offset(x, top + bh + size.height * 0.13f))
        }
    }
}

// ------------------------------------------------------------------ celebration

private class Piece(val x: Float, val speed: Float, val sway: Float, val spin: Float, val size: Float, val color: Color, val delay: Float)

/** One burst of confetti that falls once and fades. Used when setup is complete. */
@Composable
fun ConfettiBurst(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2800, easing = LinearOutSlowInEasing)) }
    val palette = remember {
        listOf(Color(0xFFFFC94D), Color(0xFFFF7A59), Color(0xFF3DD6A0), Color(0xFF8C94FF), Color(0xFF5CC8FF), Color.White)
    }
    val pieces = remember {
        val rnd = Random(11)
        List(48) {
            Piece(
                x = rnd.nextFloat(), speed = 0.7f + rnd.nextFloat() * 0.6f, sway = rnd.nextFloat() * 6f,
                spin = rnd.nextFloat() * 360f, size = 0.012f + rnd.nextFloat() * 0.014f,
                color = palette[rnd.nextInt(palette.size)], delay = rnd.nextFloat() * 0.25f,
            )
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        for (piece in pieces) {
            val local = ((p - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f) continue
            val x = piece.x * size.width + sin(local * 7f + piece.sway) * size.width * 0.04f
            val y = -size.height * 0.1f + local * piece.speed * size.height * 1.15f
            val s = size.width * piece.size
            rotate(piece.spin + local * 540f, pivot = Offset(x, y)) {
                drawRect(piece.color.copy(alpha = min(1f, (1f - local) * 2f)), Offset(x - s / 2f, y - s / 2f), Size(s, s * 1.8f))
            }
        }
    }
}
