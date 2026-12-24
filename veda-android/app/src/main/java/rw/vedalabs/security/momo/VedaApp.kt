package rw.vedalabs.security.momo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import rw.vedalabs.security.momo.data.Prefs
import rw.vedalabs.security.momo.ui.home.HomeScreen
import rw.vedalabs.security.momo.ui.onboarding.OnboardingScreen
import rw.vedalabs.security.momo.ui.settings.SettingsScreen

/**
 * Veda protects automatically in the background, so the app itself is setup (onboarding), a
 * status screen (home) and settings.
 */
@Composable
fun VedaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onboarded by remember { Prefs.onboarded(context) }.collectAsStateWithLifecycle(initialValue = null)
    var showSettings by rememberSaveable { mutableStateOf(false) }

    when (onboarded) {
        null -> Unit // still reading preferences; the window background shows meanwhile
        false -> OnboardingScreen(onFinished = { scope.launch { Prefs.setOnboarded(context) } })
        true -> if (showSettings) {
            SettingsScreen(
                onBack = { showSettings = false },
                onRunSetupAgain = { showSettings = false },
            )
        } else {
            HomeScreen(onOpenSettings = { showSettings = true })
        }
    }
}
