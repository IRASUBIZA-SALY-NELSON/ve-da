package rw.vedalabs.security.momo.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "veda_prefs")

/** Everything Veda remembers on the phone. Never contains the text of any message. */
object Prefs {
    private val ONBOARDED = booleanPreferencesKey("onboarded")
    private val ACTIVITY = stringPreferencesKey("activity_v1")
    private val PROTECTION_ON = booleanPreferencesKey("protection_on")
    private val WATCH_SMS = booleanPreferencesKey("watch_sms")
    private val WATCH_WHATSAPP = booleanPreferencesKey("watch_whatsapp")
    private val WATCH_TELEGRAM = booleanPreferencesKey("watch_telegram")
    private val WATCH_DIALER = booleanPreferencesKey("watch_dialer")
    private val WATCH_OVERLAY = booleanPreferencesKey("watch_overlay")
    private val WARNING_VOLUME = intPreferencesKey("warning_volume")
    private val THEME_MODE = stringPreferencesKey("theme_mode")

    fun onboarded(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[ONBOARDED] ?: false }

    suspend fun setOnboarded(context: Context, value: Boolean = true) {
        context.dataStore.edit { it[ONBOARDED] = value }
    }

    fun settings(context: Context): Flow<AppSettings> = context.dataStore.data.map(::readSettings)

    suspend fun updateSettings(context: Context, transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[PROTECTION_ON] = next.protectionOn
            prefs[WATCH_SMS] = next.watchSms
            prefs[WATCH_WHATSAPP] = next.watchWhatsapp
            prefs[WATCH_TELEGRAM] = next.watchTelegram
            prefs[WATCH_DIALER] = next.watchDialer
            prefs[WATCH_OVERLAY] = next.watchOverlay
            prefs[WARNING_VOLUME] = next.warningVolume
            prefs[THEME_MODE] = next.themeMode.name
        }
    }

    suspend fun loadActivity(context: Context): String? = context.dataStore.data.first()[ACTIVITY]

    suspend fun saveActivity(context: Context, json: String) {
        context.dataStore.edit { it[ACTIVITY] = json }
    }

    private fun readSettings(p: Preferences) = AppSettings(
        protectionOn = p[PROTECTION_ON] ?: true,
        watchSms = p[WATCH_SMS] ?: true,
        watchWhatsapp = p[WATCH_WHATSAPP] ?: true,
        watchTelegram = p[WATCH_TELEGRAM] ?: true,
        watchDialer = p[WATCH_DIALER] ?: true,
        watchOverlay = p[WATCH_OVERLAY] ?: true,
        warningVolume = (p[WARNING_VOLUME] ?: 100).coerceIn(20, 100),
        themeMode = ThemeMode.entries.firstOrNull { it.name == p[THEME_MODE] } ?: ThemeMode.LIGHT,
    )
}
