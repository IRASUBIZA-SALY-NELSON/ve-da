package rw.vedalabs.security.momo.alert

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import java.util.Locale
import kotlin.math.roundToInt
import rw.vedalabs.security.momo.R
import rw.vedalabs.security.momo.data.Store

/**
 * Speaks the warning aloud so it reaches people who are staring at a phone call, not the screen.
 * Order of preference:
 *  1. a recorded clip named `warning_<language>` in res/raw (e.g. warning_rw.ogg): a trusted
 *     human voice, and the only good option for Kinyarwanda;
 *  2. the device's text-to-speech engine, if it supports the user's language;
 *  3. an alarm tone, so there is always sound.
 * Always accompanied by vibration. Main-thread only.
 */
object VoiceWarning {
    private var appContext: Context? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingLanguage: String? = null
    private var player: MediaPlayer? = null

    private const val AUDIO_PREFS = "veda_audio"
    private const val KEY_SAVED_VOLUME = "saved_alarm_volume"
    private const val RESTORE_AFTER_MS = 20_000L
    private val handler = Handler(Looper.getMainLooper())
    private val restoreRunnable = Runnable { appContext?.let(::restoreVolume) }

    private val alarmAudio = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun play(context: Context) {
        val app = context.applicationContext
        appContext = app
        vibrate(app)
        stopAudio()
        raiseVolume(app)
        val language = Locale.getDefault().language
        val clip = app.resources.getIdentifier("warning_$language", "raw", app.packageName)
        if (clip != 0 && playClip(app, clip)) return
        speak(app, language)
    }

    fun stop() {
        stopAudio()
        tts?.stop()
        appContext?.let(::restoreVolume)
    }

    /**
     * Apps can only turn their own sound down, so to make a warning genuinely loud we raise the
     * phone's alarm volume to the user's chosen level for the length of the warning. The original
     * level is written to disk first, so it is put back even if the app is killed mid-warning.
     */
    private fun raiseVolume(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val prefs = context.getSharedPreferences(AUDIO_PREFS, Context.MODE_PRIVATE)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val target = (max * Store.settings.value.warningVolume / 100f).roundToInt().coerceIn(1, max)
        if (!prefs.contains(KEY_SAVED_VOLUME)) {
            prefs.edit().putInt(KEY_SAVED_VOLUME, audio.getStreamVolume(AudioManager.STREAM_ALARM)).commit()
        }
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
        handler.removeCallbacks(restoreRunnable)
        handler.postDelayed(restoreRunnable, RESTORE_AFTER_MS)
    }

    /** Puts the user's own alarm volume back. Safe to call any time; does nothing if nothing was raised. */
    fun restoreVolume(context: Context) {
        handler.removeCallbacks(restoreRunnable)
        val prefs = context.getSharedPreferences(AUDIO_PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_SAVED_VOLUME)) return
        val saved = prefs.getInt(KEY_SAVED_VOLUME, -1)
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio != null && saved >= 0) runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, saved, 0) }
        prefs.edit().remove(KEY_SAVED_VOLUME).commit()
    }

    private fun playClip(context: Context, resId: Int): Boolean = try {
        player = MediaPlayer.create(context, resId, alarmAudio, 0)?.apply {
            setOnCompletionListener { it.release(); if (player === it) player = null }
            start()
        }
        player != null
    } catch (_: RuntimeException) {
        false
    }

    private fun stopAudio() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }

    private fun speak(context: Context, language: String) {
        val engine = tts
        if (engine != null && ttsReady) {
            say(engine, context, language)
            return
        }
        pendingLanguage = language
        if (engine == null) {
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                val lang = pendingLanguage
                pendingLanguage = null
                val created = tts
                if (ttsReady && created != null && lang != null) say(created, context, lang)
                else if (!ttsReady) beep()
            }
        }
    }

    private fun say(engine: TextToSpeech, context: Context, language: String) {
        val locale = Locale(language)
        if (engine.isLanguageAvailable(locale) < TextToSpeech.LANG_AVAILABLE) {
            beep() // e.g. Kinyarwanda on most phones: better a clear alarm than a wrong accent.
            return
        }
        engine.language = locale
        engine.setAudioAttributes(alarmAudio)
        engine.speak(context.getString(R.string.voice_warning), TextToSpeech.QUEUE_FLUSH, null, "veda-warning")
    }

    private fun beep() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tone.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1500)
        }
    }

    private fun vibrate(context: Context) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 800), -1))
    }
}
