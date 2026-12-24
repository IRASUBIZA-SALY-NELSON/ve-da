package rw.vedalabs.security.momo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import rw.vedalabs.security.momo.ui.theme.veda

/**
 * The signature graphic: a ring of segments, one per protection. A segment lights up when that
 * protection is on, so the ring is both the logo and the status at a glance.
 */
@Composable
fun AegisRing(
    states: List<Boolean>,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    diameter: Dp = 176.dp,
    onColor: Color = Color.White,
    offColor: Color = onColor.copy(alpha = 0.22f),
) {
    val count = states.size.coerceAtLeast(1)
    val lit = states.map { animateFloatAsState(if (it) 1f else 0f, tween(600), label = "segment").value }
    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )

    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.07f
            val inset = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
            val slice = 360f / count
            val gap = 16f // room for the rounded caps
            for (i in 0 until count) {
                val start = -90f + i * slice + gap / 2f
                val sweep = slice - gap
                val style = Stroke(width = stroke, cap = StrokeCap.Round)
                drawArc(offColor, start, sweep, false, Offset(inset, inset), arcSize, style = style)
                if (lit[i] > 0f) {
                    drawArc(onColor.copy(alpha = lit[i]), start, sweep, false, Offset(inset, inset), arcSize, style = style)
                }
            }
        }
        Box(
            Modifier
                .size(diameter * 0.5f)
                .scale(breathe)
                .background(onColor.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = onColor, modifier = Modifier.size(diameter * 0.26f))
        }
    }
}

/** The indigo gradient panel used for the main status, with a little depth from faint circles. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val extras = MaterialTheme.veda
    Box(
        modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(extras.heroStart, extras.heroEnd)))
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.06f), radius = size.width * 0.55f, center = Offset(size.width, 0f))
                drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.4f, center = Offset(0f, size.height))
            }
            .padding(24.dp),
    ) { content() }
}

/** White surface with a hairline border: crisp, no shadows. */
@Composable
fun VedaCard(modifier: Modifier = Modifier, containerColor: Color = MaterialTheme.colorScheme.surface, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { content() }
}

/** Square-ish tinted badge holding an icon. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, background: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier.size(size).background(background, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 58.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 58.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface) }
}

/** Thin segmented progress bar for multi-step flows. */
@Composable
fun StepBar(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .size(height = 4.dp, width = 0.dp)
                    .background(
                        if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape,
                    ),
            )
        }
    }
}

/** Fades and lifts a section into place once, staggered by [delayMillis]. */
@Composable
fun Reveal(delayMillis: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(450, delayMillis)) + slideInVertically(tween(450, delayMillis)) { it / 8 },
    ) { Column(Modifier.fillMaxWidth()) { content() } }
}

/** Small uppercase label above a heading. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(bottom = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}
