package rw.vedalabs.security.momo.ui.onboarding

import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.permissions.Permissions
import rw.vedalabs.security.momo.permissions.VedaPermission
import rw.vedalabs.security.momo.permissions.protectionRows
import rw.vedalabs.security.momo.ui.art.AlertScene
import rw.vedalabs.security.momo.ui.art.ConfettiBurst
import rw.vedalabs.security.momo.ui.art.PrivacyScene
import rw.vedalabs.security.momo.ui.art.ShieldBlockScene
import rw.vedalabs.security.momo.ui.art.ShieldState
import rw.vedalabs.security.momo.ui.components.AegisRing
import rw.vedalabs.security.momo.ui.components.Eyebrow
import rw.vedalabs.security.momo.ui.components.HeroCard
import rw.vedalabs.security.momo.ui.components.IconBadge
import rw.vedalabs.security.momo.ui.components.PrimaryButton
import rw.vedalabs.security.momo.ui.components.SecondaryButton
import rw.vedalabs.security.momo.ui.components.StepBar
import rw.vedalabs.security.momo.ui.components.VedaCard
import rw.vedalabs.security.momo.ui.theme.veda

private enum class Scene { SHIELD, ALERT, PRIVACY }

private data class WelcomePage(
    val scene: Scene,
    @StringRes val title: Int,
    @StringRes val body: Int,
)

private data class PermissionPage(
    val permission: VedaPermission,
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val body: Int,
    @StringRes val privacy: Int,
    val restrictedHelp: Boolean = false,
)

private val welcomePages = listOf(
    WelcomePage(Scene.SHIELD, R.string.welcome1_title, R.string.welcome1_body),
    WelcomePage(Scene.ALERT, R.string.welcome2_title, R.string.welcome2_body),
    WelcomePage(Scene.PRIVACY, R.string.welcome3_title, R.string.welcome3_body),
)

private val permissionPages = listOf(
    PermissionPage(VedaPermission.ALERTS, Icons.Rounded.Notifications, R.string.perm_alerts_title, R.string.perm_alerts_body, R.string.perm_alerts_privacy),
    PermissionPage(VedaPermission.NOTIFICATION_ACCESS, Icons.Rounded.Sms, R.string.perm_notif_title, R.string.perm_notif_body, R.string.perm_notif_privacy, restrictedHelp = true),
    PermissionPage(VedaPermission.ACCESSIBILITY, Icons.Rounded.Accessibility, R.string.perm_access_title, R.string.perm_access_body, R.string.perm_access_privacy, restrictedHelp = true),
    PermissionPage(VedaPermission.OVERLAY, Icons.Rounded.Layers, R.string.perm_overlay_title, R.string.perm_overlay_body, R.string.perm_overlay_privacy),
    PermissionPage(VedaPermission.BATTERY, Icons.Rounded.BatteryChargingFull, R.string.perm_battery_title, R.string.perm_battery_body, R.string.perm_battery_privacy),
)

private val permissionStart = welcomePages.size
private val finalIndex = welcomePages.size + permissionPages.size
private val pageCount = finalIndex + 1

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { pageCount })
    var granted by remember { mutableStateOf(Permissions.snapshot(context)) }
    var alertsAsked by rememberSaveable { mutableStateOf(false) }

    // Settings screens are separate activities: re-check whenever the user comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Permissions.snapshot(context) }

    val alertsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = Permissions.snapshot(context)
    }

    fun goTo(page: Int) = scope.launch { pager.animateScrollToPage(page) }
    val current = pager.currentPage
    BackHandler(enabled = current > 0) { goTo(current - 1) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        StepBar(pageCount, current, Modifier.padding(horizontal = 24.dp, vertical = 20.dp))

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            userScrollEnabled = current < permissionStart,
        ) { page ->
            when {
                page < permissionStart -> WelcomeContent(welcomePages[page])
                page < finalIndex -> PermissionContent(
                    page = permissionPages[page - permissionStart],
                    index = page - permissionStart,
                    granted = granted,
                    context = context,
                )
                else -> FinalContent(granted, visible = page == current)
            }
        }

        BottomActions(
            current = current,
            granted = granted,
            onNext = { goTo(current + 1) },
            onAllow = {
                val page = permissionPages[current - permissionStart]
                if (page.permission == VedaPermission.ALERTS && Build.VERSION.SDK_INT >= 33 && !alertsAsked) {
                    alertsAsked = true
                    alertsLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Permissions.launch(context, Permissions.settingsIntent(context, page.permission))
                }
            },
            onFinish = onFinished,
        )
    }
}

@Composable
private fun WelcomeContent(page: WelcomePage) {
    val hero = MaterialTheme.veda
    PageColumn {
        HeroCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (page.scene) {
                    Scene.SHIELD -> ShieldBlockScene(ShieldState.PROTECTED, shield = hero.onHero, mark = hero.heroStart)
                    Scene.ALERT -> AlertScene()
                    Scene.PRIVACY -> PrivacyScene(mark = hero.heroStart)
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        Text(stringResource(page.title), style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(page.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionContent(page: PermissionPage, index: Int, granted: Map<VedaPermission, Boolean>, context: Context) {
    val on = granted[page.permission] == true
    PageColumn {
        HeroCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AegisRing(
                    states = protectionRows.map { granted[it.permission] == true },
                    icon = if (on) Icons.Rounded.CheckCircle else page.icon,
                    diameter = 168.dp,
                    onColor = MaterialTheme.veda.onHero,
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        Eyebrow(stringResource(R.string.onb_step_counter, index + 1, permissionPages.size))
        Text(stringResource(page.title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(page.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        VedaCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Lock, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.size(14.dp))
                Text(stringResource(page.privacy), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (page.restrictedHelp && !on) {
            Spacer(Modifier.height(12.dp))
            VedaCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.veda.cautionSoft) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.restricted_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.restricted_body), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        stringResource(R.string.restricted_button),
                        onClick = { Permissions.launch(context, Permissions.appInfoIntent(context)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FinalContent(granted: Map<VedaPermission, Boolean>, visible: Boolean) {
    val allOn = protectionRows.all { granted[it.permission] == true }
    PageColumn {
        HeroCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ShieldBlockScene(
                    state = if (allOn) ShieldState.PROTECTED else ShieldState.PARTIAL,
                    shield = MaterialTheme.veda.onHero,
                    mark = MaterialTheme.veda.heroStart,
                )
                // Confetti only plays once the user actually arrives on this page.
                if (allOn && visible) ConfettiBurst(Modifier.matchParentSize())
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.final_title), style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.final_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        VedaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                protectionRows.forEach { row ->
                    val on = granted[row.permission] == true
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (on) MaterialTheme.veda.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(stringResource(row.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            stringResource(if (on) R.string.onb_status_on else R.string.onb_status_off),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (on) MaterialTheme.veda.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomActions(
    current: Int,
    granted: Map<VedaPermission, Boolean>,
    onNext: () -> Unit,
    onAllow: () -> Unit,
    onFinish: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            current < permissionStart -> PrimaryButton(stringResource(R.string.onb_continue), onNext)
            current < finalIndex -> {
                val page = permissionPages[current - permissionStart]
                if (granted[page.permission] == true) {
                    PrimaryButton(stringResource(R.string.onb_continue), onNext)
                } else {
                    PrimaryButton(stringResource(R.string.onb_allow), onAllow)
                    TextButton(onClick = onNext, modifier = Modifier.padding(top = 2.dp)) {
                        Text(
                            stringResource(R.string.onb_not_now),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            else -> PrimaryButton(stringResource(R.string.onb_start), onFinish)
        }
    }
}

@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Top,
    ) { content() }
}
