package rw.vedalabs.security.momo.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import rw.vedalabs.security.momo.alert.Alert
import rw.vedalabs.security.momo.alert.AlertSource
import rw.vedalabs.security.momo.check.ReasonCode
import rw.vedalabs.security.momo.check.RiskLevel

/**
 * One warning Veda raised. Stores codes only (level, source, reasons), never message text, and
 * turns them into words when shown, so history follows the user's language if they change it.
 */
@Serializable
data class ActivityItem(
    val id: Long,
    val timeMillis: Long,
    val level: RiskLevel,
    val source: AlertSource,
    val reasons: List<ReasonCode> = emptyList(),
)

/** Saved history of warnings: survives closing the app and restarting the phone. */
object ActivityLog {
    private const val MAX_ITEMS = 50

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val serializer = ListSerializer(ActivityItem.serializer())
    private val writeLock = Mutex()
    private var appContext: Context? = null

    private val _items = MutableStateFlow<List<ActivityItem>>(emptyList())
    val items: StateFlow<List<ActivityItem>> = _items

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        scope.launch {
            val stored = runCatching { Prefs.loadActivity(app)?.let { json.decodeFromString(serializer, it) } }
                .getOrNull().orEmpty()
            // A warning may have arrived while we were still loading: keep both, newest first.
            _items.update { current -> (current + stored).distinctBy { it.id }.sortedByDescending { it.timeMillis }.take(MAX_ITEMS) }
        }
    }

    fun add(alert: Alert) {
        val now = System.currentTimeMillis()
        val item = ActivityItem(now, now, alert.verdict.level, alert.source, alert.verdict.reasons.take(3))
        _items.update { (listOf(item) + it).take(MAX_ITEMS) }
        persist()
    }

    fun clear() {
        _items.value = emptyList()
        persist()
    }

    private fun persist() {
        val app = appContext ?: return
        scope.launch {
            // Snapshot inside the lock so the newest state always wins, whatever order writes run in.
            writeLock.withLock {
                runCatching { Prefs.saveActivity(app, json.encodeToString(serializer, _items.value)) }
            }
        }
    }
}
