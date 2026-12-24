package rw.vedalabs.security.momo.ui.home

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.check.ReasonCode
import rw.vedalabs.security.momo.check.RiskLevel
import rw.vedalabs.security.momo.check.isReassuring
import rw.vedalabs.security.momo.check.labelRes
import rw.vedalabs.security.momo.check.titleRes
import rw.vedalabs.security.momo.data.ActivityItem
import rw.vedalabs.security.momo.data.ActivityLog
import rw.vedalabs.security.momo.data.Store
import rw.vedalabs.security.momo.permissions.Permissions
import rw.vedalabs.security.momo.permissions.VedaPermission
import rw.vedalabs.security.momo.permissions.protectionRows
import rw.vedalabs.security.momo.ui.art.ShieldBlockScene
import rw.vedalabs.security.momo.ui.art.ShieldState
import rw.vedalabs.security.momo.ui.components.HeroCard
import rw.vedalabs.security.momo.ui.components.IconBadge
import rw.vedalabs.security.momo.ui.components.Reveal
import rw.vedalabs.security.momo.ui.components.VedaCard
import rw.vedalabs.security.momo.ui.theme.veda

private val tips = listOf(
    R.string.tip1_title to R.string.tip1_body,
    R.string.tip2_title to R.string.tip2_body,
    R.string.tip3_title to R.string.tip3_body,
    R.string.tip4_title to R.string.tip4_body,
    R.string.tip5_title to R.string.tip5_body,
    R.string.tip6_title to R.string.tip6_body,
    R.string.tip7_title to R.string.tip7_body,
)

@Composable
fun HomeScreen(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Permissions.snapshot(context)) }
    // Permissions change in system Settings, so re-read them each time we return to the app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Permissions.snapshot(context) }
    val history by ActivityLog.items.collectAsStateWithLifecycle()
    val settings by Store.settings.collectAsStateWithLifecycle()

    val missing = protectionRows.filter { granted[it.permission] != true }
    val total = protectionRows.size

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Reveal(0) { Header(onOpenSettings) }
        Reveal(80) {
            StatusCard(
                paused = !settings.protectionOn,
                states = protectionRows.map { granted[it.permission] == true },
                onCount = total - missing.size,
                total = total,
                onResume = { Store.update { it.copy(protectionOn = true) } },
                onFinishSetup = { missing.firstOrNull()?.let { open(context, it.permission) } },
            )
        }
        Reveal(160) { ProtectionsCard(granted = granted, onTurnOn = { open(context, it) }) }
        Reveal(240) { ActivityCard(history) }
        Reveal(320) { TipCard() }
        Reveal(400) { PinReminder() }
        Spacer(Modifier.height(16.dp))
    }
}

private fun open(context: Context, permission: VedaPermission) =
    Permissions.launch(context, Permissions.settingsIntent(context, permission))

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    @StringRes val greeting = when (LocalTime.now().hour) {
        in 0..11 -> R.string.home_greeting_morning
        in 12..17 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(greeting),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
        }
        Surface(
            onClick = onOpenSettings,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_open))
            }
        }
    }
}

@Composable
private fun StatusCard(
    paused: Boolean,
    states: List<Boolean>,
    onCount: Int,
    total: Int,
    onResume: () -> Unit,
    onFinishSetup: () -> Unit,
) {
    val protectedNow = !paused && onCount == total
    HeroCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ShieldBlockScene(
                state = when {
                    paused -> ShieldState.PAUSED
                    protectedNow -> ShieldState.PROTECTED
                    else -> ShieldState.PARTIAL
                },
                shield = MaterialTheme.veda.onHero,
                mark = MaterialTheme.veda.heroStart,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(
                    when {
                        paused -> R.string.home_status_paused
                        protectedNow -> R.string.home_status_protected
                        else -> R.string.home_status_partial
                    },
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.veda.onHero,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    paused -> stringResource(R.string.home_status_paused_sub)
                    protectedNow -> stringResource(R.string.home_status_protected_sub)
                    else -> stringResource(R.string.home_status_partial_sub, onCount, total)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.veda.onHero.copy(alpha = 0.85f),
            )
            if (paused || !protectedNow) {
                Spacer(Modifier.height(20.dp))
                Surface(
                    onClick = if (paused) onResume else onFinishSetup,
                    shape = MaterialTheme.shapes.medium,
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(if (paused) R.string.home_resume else R.string.home_finish_setup),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.veda.heroStart,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun ProtectionsCard(granted: Map<VedaPermission, Boolean>, onTurnOn: (VedaPermission) -> Unit) {
    // Collapsed by default: the hero card already says whether you are protected.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val onCount = protectionRows.count { granted[it.permission] == true }
    val allOn = onCount == protectionRows.size
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "chevron")

    VedaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_protections_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.home_protections_summary, onCount, protectionRows.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (allOn) MaterialTheme.veda.safe else MaterialTheme.veda.caution,
                )
                Spacer(Modifier.size(6.dp))
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(chevron))
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    protectionRows.forEach { row ->
                        val on = granted[row.permission] == true
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .then(if (on) Modifier else Modifier.clickable { onTurnOn(row.permission) }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBadge(
                                row.icon,
                                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.veda.caution,
                                background = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.veda.cautionSoft,
                            )
                            Spacer(Modifier.size(14.dp))
                            Text(stringResource(row.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (on) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.onb_status_on),
                                    tint = MaterialTheme.veda.safe,
                                )
                            } else {
                                Text(
                                    stringResource(R.string.home_turn_on),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private data class LevelLook(val icon: ImageVector, val tint: Color, val soft: Color)

@Composable
private fun RiskLevel.look(): LevelLook {
    val v = MaterialTheme.veda
    return when (this) {
        RiskLevel.DANGEROUS -> LevelLook(Icons.Rounded.GppBad, v.danger, v.dangerSoft)
        RiskLevel.SUSPICIOUS -> LevelLook(Icons.Rounded.Warning, v.caution, v.cautionSoft)
        RiskLevel.UNKNOWN -> LevelLook(Icons.Rounded.Info, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        RiskLevel.SAFE -> LevelLook(Icons.Rounded.CheckCircle, v.safe, v.safeSoft)
    }
}

@Composable
private fun ActivityCard(items: List<ActivityItem>) {
    VedaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            SectionTitle(stringResource(R.string.home_activity_title))
            if (items.isEmpty()) {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.CheckCircle, MaterialTheme.veda.safe, MaterialTheme.veda.safeSoft, size = 48.dp)
                    Spacer(Modifier.size(14.dp))
                    Column {
                        Text(stringResource(R.string.home_activity_empty_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.home_activity_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val now = System.currentTimeMillis()
                items.take(6).forEach { item ->
                    val look = item.level.look()
                    val reason = item.reasons.firstOrNull { !it.isReassuring() }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
                        IconBadge(look.icon, look.tint, look.soft)
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(item.level.titleRes()), style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(stringResource(item.source.label), reason?.let { stringResource(it.labelRes()) })
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(
                            DateUtils.getRelativeTimeSpanString(item.timeMillis, now, DateUtils.MINUTE_IN_MILLIS).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TipCard() {
    // One tip per weekday, so every scam in the threat model comes round once a week.
    val (title, body) = tips[LocalDate.now().dayOfWeek.value - 1]
    VedaCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.veda.cautionSoft) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.veda.caution, modifier = Modifier.size(28.dp))
            Spacer(Modifier.size(14.dp))
            Column {
                Text(
                    stringResource(R.string.home_tip_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.veda.caution,
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PinReminder() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(12.dp))
        Text(
            stringResource(R.string.home_pin_reminder),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
