package rw.vedalabs.security.momo.alert

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import rw.vedalabs.security.momo.ui.alert.WarningScreen
import rw.vedalabs.security.momo.ui.theme.VedaTheme

/**
 * Full-screen warning drawn over whatever app is showing (a phone call, MoMo...). Needs the
 * "draw over other apps" permission. Main-thread only; one warning at a time.
 */
object WarningOverlay {
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null

    /** Returns false if the window could not be added (caller should fall back to a notification). */
    fun show(context: Context, alert: Alert): Boolean {
        if (view != null) return true // already warning; don't stack a second one
        val windowManager = context.getSystemService(WindowManager::class.java) ?: return false

        val lifecycleOwner = OverlayOwner().also { it.start() }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                VedaTheme {
                    WarningScreen(
                        alert = alert,
                        onDismiss = { dismiss(context) },
                        onReplay = { VoiceWarning.play(context) },
                        onReport = alert.evidence?.let { e -> { ThreatPipeline.report(e) } },
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Not focusable: never steal the keyboard or key events. Touches are still captured
            // by this full-screen window, so nothing underneath can be tapped by accident.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        return try {
            windowManager.addView(composeView, params)
            view = composeView
            owner = lifecycleOwner
            true
        } catch (_: RuntimeException) {
            // BadTokenException / SecurityException: permission revoked or window refused.
            lifecycleOwner.stop()
            false
        }
    }

    fun dismiss(context: Context) {
        VoiceWarning.stop()
        val current = view ?: return
        runCatching { context.getSystemService(WindowManager::class.java)?.removeView(current) }
        owner?.stop()
        view = null
        owner = null
    }

    /** Compose needs lifecycle, saved-state and view-model owners; a bare window has none, so supply them. */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

        fun start() {
            savedState.performAttach()
            savedState.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun stop() {
            registry.currentState = Lifecycle.State.DESTROYED
            viewModelStore.clear()
        }
    }
}
