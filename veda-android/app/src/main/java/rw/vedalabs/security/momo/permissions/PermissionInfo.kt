package rw.vedalabs.security.momo.permissions

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.ui.graphics.vector.ImageVector
import rw.vedalabs.security.momo.R

/** Display info for each protection, shown as a row on the dashboard. */
data class PermissionInfo(
    val permission: VedaPermission,
    val icon: ImageVector,
    @StringRes val label: Int,
)

val protectionRows = listOf(
    PermissionInfo(VedaPermission.ALERTS, Icons.Rounded.Notifications, R.string.perm_alerts_short),
    PermissionInfo(VedaPermission.NOTIFICATION_ACCESS, Icons.Rounded.Sms, R.string.perm_notif_short),
    PermissionInfo(VedaPermission.ACCESSIBILITY, Icons.Rounded.Accessibility, R.string.perm_access_short),
    PermissionInfo(VedaPermission.OVERLAY, Icons.Rounded.Layers, R.string.perm_overlay_short),
    PermissionInfo(VedaPermission.BATTERY, Icons.Rounded.BatteryChargingFull, R.string.perm_battery_short),
)
