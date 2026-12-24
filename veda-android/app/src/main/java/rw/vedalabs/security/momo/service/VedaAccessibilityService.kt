package rw.vedalabs.security.momo.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import rw.vedalabs.security.momo.alert.Targets
import rw.vedalabs.security.momo.alert.ThreatPipeline

/**
 * Two narrow jobs, only inside the apps listed in accessibility_service_config.xml:
 *  1. In a phone dialer, notice a complete USSD code (e.g. *182*1*1*07...*5000#) on screen and
 *     have it checked before the user presses call.
 *  2. In a mobile-money app, notice another app's window drawn on top (overlay attack).
 * It never records or forwards screen text: only a string shaped like a USSD code is looked at.
 */
class VedaAccessibilityService : AccessibilityService() {

    private var lastDialerScan = 0L
    private var lastOverlayScan = 0L
    private var suspectPackage: String? = null
    private var suspectSince = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        when (pkg) {
            in Targets.dialerPackages -> scanDialer()
            in Targets.momoPackages -> scanForOverlay()
        }
    }

    override fun onInterrupt() = Unit

    // ------------------------------------------------------------------ USSD on the dial pad

    private fun scanDialer() {
        val now = SystemClock.uptimeMillis()
        if (now - lastDialerScan < SCAN_INTERVAL_MS) return // content-changed events arrive in bursts
        lastDialerScan = now

        val root = rootInActiveWindow ?: return
        try {
            findUssdCode(root)?.let { ThreatPipeline.onUssd(applicationContext, it) }
        } finally {
            release(root)
        }
    }

    private fun findUssdCode(root: AccessibilityNodeInfo): String? {
        var found: String? = null
        var visited = 0

        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (found != null || depth > MAX_DEPTH || visited++ > MAX_NODES) return
            for (candidate in listOf(node.text, node.contentDescription)) {
                // Dialers group digits with spaces; the code itself has none.
                val compact = candidate?.filterNot { it.isWhitespace() }?.toString() ?: continue
                if (compact.length in 4..MAX_CODE_LENGTH && USSD_SHAPE.matches(compact)) {
                    found = compact
                    return
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                try {
                    walk(child, depth + 1)
                } finally {
                    release(child)
                }
                if (found != null) return
            }
        }
        walk(root, 0)
        return found
    }

    // ------------------------------------------------------------------ overlay over MoMo

    private fun scanForOverlay() {
        val now = SystemClock.uptimeMillis()
        if (now - lastOverlayScan < SCAN_INTERVAL_MS * 2) return
        lastOverlayScan = now

        val all = windows ?: return
        val front = all.firstOrNull { it.isActive && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val frontPackage = front?.let(::packageOf)
        if (front == null || frontPackage !in Targets.momoPackages) return clearSuspect()

        // A system-type window above the app that we can identify, and that isn't a known-good one.
        val intruder = all
            .filter { it.type == AccessibilityWindowInfo.TYPE_SYSTEM && it.layer > front.layer }
            .mapNotNull(::packageOf)
            .firstOrNull { it !in trustedOverlayPackages }
        if (intruder == null) return clearSuspect()

        // Require it to persist across scans: transient pop-ups must not raise an alarm.
        if (intruder != suspectPackage) {
            suspectPackage = intruder
            suspectSince = now
        } else if (now - suspectSince >= OVERLAY_PERSIST_MS) {
            ThreatPipeline.onOverlay(applicationContext, intruder)
        }
    }

    private fun clearSuspect() {
        suspectPackage = null
        suspectSince = 0L
    }

    private fun packageOf(window: AccessibilityWindowInfo): String? {
        val root = window.root ?: return null // can't attribute it, so don't accuse anyone
        return try {
            root.packageName?.toString()
        } finally {
            release(root)
        }
    }

    private val trustedOverlayPackages: Set<String> by lazy {
        Targets.momoPackages + setOf(packageName, "android", "com.android.systemui", "com.google.android.gms")
    }

    @Suppress("DEPRECATION")
    private fun release(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < 33) node.recycle() // pooled before Android 13, ignored after
    }

    private companion object {
        const val SCAN_INTERVAL_MS = 250L
        const val OVERLAY_PERSIST_MS = 1_000L
        const val MAX_DEPTH = 12
        const val MAX_NODES = 300
        const val MAX_CODE_LENGTH = 120
        val USSD_SHAPE = Regex("""^[*#][0-9*#+]{3,}#$""")
    }
}
