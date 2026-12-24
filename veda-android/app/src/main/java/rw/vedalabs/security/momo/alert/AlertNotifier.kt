package rw.vedalabs.security.momo.alert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.atomic.AtomicInteger
import rw.vedalabs.security.momo.MainActivity
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.check.adviceRes
import rw.vedalabs.security.momo.check.labelRes
import rw.vedalabs.security.momo.check.titleRes

object AlertNotifier {
    private const val CHANNEL_ID = "veda_alerts"
    private val nextId = AtomicInteger(1000)

    fun post(context: Context, alert: Alert) {
        val reason = alert.verdict.reasons.firstOrNull()?.let { context.getString(it.labelRes()) }
        val advice = context.getString(alert.verdict.level.adviceRes())
        val title = "${context.getString(alert.verdict.level.titleRes())} · ${context.getString(alert.source.label)}"
        postText(context, title, listOfNotNull(reason, advice).joinToString("\n"))
    }

    /** A heads-up notification with any title and text (used for receipt and claim checks). */
    fun postText(context: Context, title: String, body: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        ensureChannel(context)

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(nextId.incrementAndGet(), notification)
        } catch (_: SecurityException) {
            // Notification permission revoked between the check and the post: nothing more to do.
        }
    }

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
