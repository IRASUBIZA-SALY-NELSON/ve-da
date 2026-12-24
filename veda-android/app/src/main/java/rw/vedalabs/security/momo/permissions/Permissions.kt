package rw.vedalabs.security.momo.permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import rw.vedalabs.security.momo.service.VedaAccessibilityService

enum class VedaPermission { ALERTS, NOTIFICATION_ACCESS, ACCESSIBILITY, OVERLAY, BATTERY }

object Permissions {

    fun isGranted(context: Context, permission: VedaPermission): Boolean = when (permission) {
        VedaPermission.ALERTS ->
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        VedaPermission.NOTIFICATION_ACCESS ->
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        VedaPermission.ACCESSIBILITY -> isAccessibilityEnabled(context)
        VedaPermission.OVERLAY -> Settings.canDrawOverlays(context)
        VedaPermission.BATTERY ->
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .isIgnoringBatteryOptimizations(context.packageName)
    }

    fun snapshot(context: Context): Map<VedaPermission, Boolean> =
        VedaPermission.entries.associateWith { isGranted(context, it) }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val self = ComponentName(context, VedaAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
    }

    fun settingsIntent(context: Context, permission: VedaPermission): Intent {
        val packageUri = Uri.parse("package:${context.packageName}")
        return when (permission) {
            VedaPermission.ALERTS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            VedaPermission.NOTIFICATION_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            VedaPermission.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            VedaPermission.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri)
            VedaPermission.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Opens a settings screen; falls back to this app's App info if the device has no such screen. */
    fun launch(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(appInfoIntent(context))
        }
    }

    fun appInfoIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
