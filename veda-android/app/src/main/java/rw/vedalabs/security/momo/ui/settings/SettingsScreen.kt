package rw.vedalabs.security.momo.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import rw.vedalabs.security.momo.alert.VoiceWarning
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import rw.vedalabs.security.momo.BuildConfig
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.data.ActivityLog
import rw.vedalabs.security.momo.data.AppSettings
import rw.vedalabs.security.momo.data.Prefs
import rw.vedalabs.security.momo.data.Store
import rw.vedalabs.security.momo.data.ThemeMode
import rw.vedalabs.security.momo.permissions.Permissions
import rw.vedalabs.security.momo.ui.components.SecondaryButton
import rw.vedalabs.security.momo.ui.components.VedaCard
import rw.vedalabs.security.momo.ui.theme.veda

@Composable
fun SettingsScreen(onBack: () -> Unit, onRunSetupAgain: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by Store.settings.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                }
            }
            Spacer(Modifier.size(16.dp))
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineLarge)
        }

        VedaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                SwitchRow(
                    title = R.string.settings_protection_title,
                    subtitle = if (settings.protectionOn) R.string.settings_protection_on else R.string.settings_protection_off,
                    checked = settings.protectionOn,
                ) { on -> Store.update { it.copy(protectionOn = on) } }
            }
        }

        VedaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Text(stringResource(R.string.settings_watch_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                val on = settings.protectionOn
                SwitchRow(R.string.settings_watch_sms, null, settings.watchSms, enabled = on) { v -> Store.update { it.copy(watchSms = v) } }
                SwitchRow(R.string.settings_watch_whatsapp, null, settings.watchWhatsapp, enabled = on) { v -> Store.update { it.copy(watchWhatsapp = v) } }
                SwitchRow(R.string.settings_watch_telegram, null, settings.watchTelegram, enabled = on) { v -> Store.update { it.copy(watchTelegram = v) } }
                SwitchRow(R.string.settings_watch_dialer, null, settings.watchDialer, enabled = on) { v -> Store.update { it.copy(watchDialer = v) } }
                SwitchRow(R.string.settings_watch_overlay, null, settings.watchOverlay, enabled = on) { v -> Store.update { it.copy(watchOverlay = v) } }
            }
        }

        AppearanceCard(
            mode = settings.themeMode,
            onChange = { m -> Store.update { it.copy(themeMode = m) } },
        )

        SoundCard(
            volume = settings.warningVolume,
            onCommit = { v -> Store.update { it.copy(warningVolume = v) } },
            onTest = { VoiceWarning.play(context) },
        )

        VedaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text(stringResource(R.string.settings_language_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.settings_language_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                SecondaryButton(
                    stringResource(R.string.settings_language_button),
                    onClick = {
                        // Android 13+ has a per-app language screen; older phones follow the system language.
                        val intent = if (Build.VERSION.SDK_INT >= 33) {
                            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:${context.packageName}"))
                        } else {
                            Intent(Settings.ACTION_LOCALE_SETTINGS)
                        }
                        Permissions.launch(context, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                )
            }
        }

        VedaCard(Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Column(Modifier.padding(18.dp)) {
                Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium)
            }
        }

        SecondaryButton(stringResource(R.string.settings_history_clear), onClick = { ActivityLog.clear() })
        SecondaryButton(
            stringResource(R.string.settings_setup_again),
            onClick = {
                scope.launch { Prefs.setOnboarded(context, false) }
                onRunSetupAgain()
            },
        )
        Text(
            stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun AppearanceCard(mode: ThemeMode, onChange: (ThemeMode) -> Unit) {
    VedaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(stringResource(R.string.settings_theme_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.LIGHT to R.string.settings_theme_light,
                    ThemeMode.DARK to R.string.settings_theme_dark,
                    ThemeMode.SYSTEM to R.string.settings_theme_system,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = mode == value,
                        onClick = { onChange(value) },
                        label = { Text(stringResource(label), style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundCard(volume: Int, onCommit: (Int) -> Unit, onTest: () -> Unit) {
    // Follow the finger while dragging; only save when released, so we don't write on every pixel.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: volume.toFloat()
    VedaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_sound_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.settings_sound_value, shown.roundToInt()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.settings_sound_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Slider(
                value = shown,
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { onCommit(it.roundToInt()) }
                    dragging = null
                },
                valueRange = 20f..100f,
                steps = 7, // 20, 30, ... 100
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(stringResource(R.string.settings_sound_test), onClick = onTest)
        }
    }
}

@Composable
private fun SwitchRow(
    @StringRes title: Int,
    @StringRes subtitle: Int?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (subtitle != null) {
                Text(
                    stringResource(subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (checked) MaterialTheme.veda.safe else MaterialTheme.veda.caution,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
