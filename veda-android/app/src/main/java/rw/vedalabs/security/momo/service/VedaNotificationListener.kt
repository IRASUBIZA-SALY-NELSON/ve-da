package rw.vedalabs.security.momo.service

import android.app.Notification
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import rw.vedalabs.security.momo.alert.Targets
import rw.vedalabs.security.momo.alert.ThreatPipeline
import rw.vedalabs.security.momo.check.MAX_INPUT

/**
 * Sees notifications from SMS, WhatsApp and Telegram only, takes the message text, and hands it
 * to [ThreatPipeline]. Nothing is stored here. The sender is passed along only for on-phone checks
 * (is this an official MoMo sender? is this the person on the receipt?) and is never uploaded.
 */
class VedaNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        if (posted.packageName == packageName) return // never react to our own warnings
        val source = Targets.messageSource(posted.packageName) ?: return
        val notification = posted.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val text = messageText(notification.extras) ?: return
        // The sender (contact name or SMS sender id) is compared on the phone only; it is never sent anywhere.
        val sender = notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        ThreatPipeline.onMessage(applicationContext, source, text, sender)
    }

    /** Newest message text: chat-style notifications keep it in EXTRA_MESSAGES, others in EXTRA_TEXT. */
    private fun messageText(extras: Bundle?): String? {
        extras ?: return null
        val fromMessages = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Parcelable::class.java)
            ?.filterIsInstance<Bundle>()
            ?.lastOrNull()
            ?.getCharSequence("text")
        val text = fromMessages
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
        return text?.toString()?.trim()?.take(MAX_INPUT)?.takeIf { it.isNotEmpty() }
    }
}
