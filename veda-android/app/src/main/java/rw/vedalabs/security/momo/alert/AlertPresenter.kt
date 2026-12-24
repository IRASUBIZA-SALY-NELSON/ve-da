package rw.vedalabs.security.momo.alert

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import rw.vedalabs.security.momo.check.RiskLevel

/**
 * Chooses how loudly to warn. A dangerous result interrupts with a full-screen warning, voice
 * and vibration; anything milder is a notification, so users aren't taught to ignore alarms.
 */
object AlertPresenter {
    private val main = Handler(Looper.getMainLooper())

    fun present(context: Context, alert: Alert) {
        val app = context.applicationContext
        main.post {
            if (alert.verdict.level == RiskLevel.DANGEROUS) {
                VoiceWarning.play(app)
                // Without the "draw over other apps" permission the overlay can't show; fall back
                // to a heads-up notification rather than failing silently.
                val shown = Settings.canDrawOverlays(app) && WarningOverlay.show(app, alert)
                if (!shown) AlertNotifier.post(app, alert)
            } else {
                AlertNotifier.post(app, alert)
            }
        }
    }
}
