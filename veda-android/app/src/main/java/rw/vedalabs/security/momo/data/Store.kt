package rw.vedalabs.security.momo.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * In-memory copy of the user's settings, kept in step with disk. Background services read
 * [settings] on every event, so it must never block; the value is always ready.
 */
object Store {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    private var appContext: Context? = null

    /** Called once from [rw.vedalabs.security.momo.VedaApplication], before any service starts. */
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        scope.launch { Prefs.settings(app).collect { _settings.value = it } }
        ActivityLog.init(app)
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val app = appContext ?: return
        _settings.update(transform) // instant for the UI; disk catches up right behind
        scope.launch { Prefs.updateSettings(app, transform) }
    }
}
