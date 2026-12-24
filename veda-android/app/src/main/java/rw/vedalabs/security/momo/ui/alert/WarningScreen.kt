package rw.vedalabs.security.momo.ui.alert

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import kotlinx.coroutines.delay
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.alert.Alert
import rw.vedalabs.security.momo.check.RiskLevel
import rw.vedalabs.security.momo.check.DecodedType
import rw.vedalabs.security.momo.check.ReasonCode
import rw.vedalabs.security.momo.check.isReassuring
import rw.vedalabs.security.momo.check.labelRes
import rw.vedalabs.security.momo.ui.theme.AlertInk
import rw.vedalabs.security.momo.ui.theme.AlertRed
import rw.vedalabs.security.momo.ui.theme.AlertRedDeep

/** Seconds the dismiss button stays locked: long enough to read, short enough not to trap anyone. */
private const val READ_SECONDS = 3

/**
 * The full-screen warning shown over a call or a mobile-money app. Intentionally nothing like the
 * calm app around it: near-black and red, enormous type, the one fact that matters first (what a
 * code would really do), and a pause before it can be closed.
 */
@Composable
fun WarningScreen(alert: Alert, onDismiss: () -> Unit, onReplay: () -> Unit, onReport: (suspend () -> Boolean)? = null) {
    var secondsLeft by remember { mutableIntStateOf(READ_SECONDS) }
    var report by remember { mutableStateOf(ReportState.IDLE) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AlertInk, AlertRedDeep)))
            .drawBehind {
                // A red glow rising from the top, like a beacon.
                drawCircle(
                    Brush.radialGradient(listOf(AlertRed.copy(alpha = 0.55f), Color.Transparent), center = Offset(size.width / 2f, 0f), radius = size.width * 1.1f),
                    radius = size.width * 1.1f,
                    center = Offset(size.width / 2f, 0f),
                )
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.alert_detected_in, stringResource(alert.source.label)),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }

            Spacer(Modifier.height(28.dp))
            PulsingAlarm()
            Spacer(Modifier.height(24.dp))

            Text(
                stringResource(R.string.alert_headline),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 66.sp),
                color = Color.White,
                // Read out immediately by screen readers, interrupting whatever they were saying.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Text(
                stringResource(R.string.alert_subhead),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.alert_instruction),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.9f),
            )

            decodedLine(alert)?.let { line ->
                Spacer(Modifier.height(22.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = Color.White, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            stringResource(R.string.result_decoded_title).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertRed,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(line, style = MaterialTheme.typography.titleLarge, color = AlertInk, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            val reasons = alert.verdict.reasons.filterNot { it.isReassuring() }.take(3)
            if (reasons.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = Color.White.copy(alpha = 0.1f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        reasons.forEach { reason ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp).padding(top = 2.dp),
                                )
                                Spacer(Modifier.size(12.dp))
                                Text(stringResource(reason.labelRes()), style = MaterialTheme.typography.bodyLarge, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Only a confirmed-dangerous message or code can be reported, and only by an explicit tap.
            if (onReport != null && alert.verdict.level == RiskLevel.DANGEROUS) {
                Spacer(Modifier.height(20.dp))
                Surface(shape = MaterialTheme.shapes.medium, color = Color.White.copy(alpha = 0.1f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.report_hint), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            onClick = {
                                report = ReportState.SENDING
                                scope.launch { report = if (onReport()) ReportState.SENT else ReportState.FAILED }
                            },
                            enabled = report == ReportState.IDLE || report == ReportState.FAILED,
                            modifier = Modifier.heightIn(min = 52.dp),
                        ) {
                            Text(
                                stringResource(
                                    when (report) {
                                        ReportState.IDLE -> R.string.report_button
                                        ReportState.SENDING -> R.string.report_sending
                                        ReportState.SENT -> R.string.report_sent
                                        ReportState.FAILED -> R.string.report_failed
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            TextButton(onClick = onReplay, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = Color.White)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.alert_replay), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onDismiss,
                enabled = secondsLeft == 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = AlertRed,
                    disabledContainerColor = Color.White.copy(alpha = 0.25f),
                    disabledContentColor = Color.White,
                ),
            ) {
                Text(
                    if (secondsLeft > 0) stringResource(R.string.alert_wait, secondsLeft) else stringResource(R.string.alert_dismiss),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private enum class ReportState { IDLE, SENDING, SENT, FAILED }

/** Two rings that swell outwards and fade, like a siren, around a solid red disc. */
@Composable
private fun PulsingAlarm() {
    val transition = rememberInfiniteTransition(label = "siren")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val base = size.minDimension * 0.34f
            for (offset in listOf(0f, 0.5f)) {
                val t = (phase + offset) % 1f
                drawCircle(
                    color = Color.White.copy(alpha = (1f - t) * 0.6f),
                    radius = base + t * size.minDimension * 0.16f,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
            drawCircle(AlertRed, radius = base)
        }
        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
    }
}

/** What a typed USSD code would really do, in plain words; null when nothing was decoded. */
@Composable
private fun decodedLine(alert: Alert): String? {
    val verdict = alert.verdict
    val decoded = verdict.decoded
    return when {
        decoded == null && ReasonCode.USSD_FORWARDING in verdict.reasons ->
            stringResource(R.string.result_ussd_forward_no_number)
        decoded == null -> null
        decoded.type == DecodedType.TRANSFER -> {
            val amount = decoded.amountRwf
            if (amount != null) {
                stringResource(R.string.result_ussd_transfer, NumberFormat.getInstance().format(amount), decoded.destination)
            } else {
                stringResource(R.string.result_ussd_transfer_no_amount, decoded.destination)
            }
        }
        else -> stringResource(R.string.result_ussd_forward, decoded.destination)
    }
}
