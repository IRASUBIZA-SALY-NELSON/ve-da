package rw.vedalabs.security.momo.alert

import androidx.annotation.StringRes
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.check.CheckKind
import rw.vedalabs.security.momo.check.Verdict

/** Where a threat was spotted; shown to the user so a warning is never a mystery. */
enum class AlertSource(@StringRes val label: Int) {
    SMS(R.string.source_sms),
    WHATSAPP(R.string.source_whatsapp),
    TELEGRAM(R.string.source_telegram),
    DIALER(R.string.source_dialer),
    MOMO_APP(R.string.source_momo),
}

/** What was detected. Held in memory while the warning is up, only so the user can choose to report it. Never stored or logged. */
data class Evidence(val kind: CheckKind, val text: String)

data class Alert(val source: AlertSource, val verdict: Verdict, val evidence: Evidence? = null)

/** The apps Veda listens to. Anything not listed here is never looked at. */
object Targets {
    private val sms = setOf(
        "com.google.android.apps.messaging", "com.android.mms",
        "com.samsung.android.messaging", "com.android.messaging",
    )
    private val whatsapp = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val telegram = setOf("org.telegram.messenger")

    fun messageSource(pkg: String): AlertSource? = when (pkg) {
        in sms -> AlertSource.SMS
        in whatsapp -> AlertSource.WHATSAPP
        in telegram -> AlertSource.TELEGRAM
        else -> null
    }

    /** Phone dialers where a typed USSD code is visible. Must match accessibility_service_config.xml. */
    val dialerPackages = setOf(
        "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
        "com.android.contacts", "com.android.phone", "com.android.server.telecom",
    )

    /** UNVERIFIED guesses: confirm the real package ids before release. */
    val momoPackages = setOf("rw.mtn.momo", "rw.airtel.money")
}
