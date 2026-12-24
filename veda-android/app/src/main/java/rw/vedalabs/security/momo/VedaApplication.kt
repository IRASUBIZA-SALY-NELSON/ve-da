package rw.vedalabs.security.momo

import android.app.Application
import rw.vedalabs.security.momo.alert.VoiceWarning
import rw.vedalabs.security.momo.data.Store

class VedaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Android creates this before any service, so settings and history are ready for them.
        Store.init(this)
        // If the app was killed during a warning, give the user their alarm volume back.
        VoiceWarning.restoreVolume(this)
    }
}
