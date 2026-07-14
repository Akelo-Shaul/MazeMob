package com.shaulakelo.mazemob.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Immediate tactile + audible feedback — the "juice" that makes each turn and
 * win feel satisfying (the puzzle dopamine loop).
 *
 * Sound uses the system [ToneGenerator] so no audio assets need to be bundled;
 * it is gated by [soundEnabled] (wired to the existing sound-mute preference).
 * Haptics use short [VibrationEffect]s.  Both fail silently if the device lacks
 * the hardware, so callers never need to guard.
 */
class GameFeedback(context: Context) {

    private val appContext = context.applicationContext

    /** Mirrors UserPreferences.isSoundMuted (inverted). Toggle at runtime. */
    var soundEnabled: Boolean = true

    private var tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (e: RuntimeException) {
        null // some devices throw if the audio stream is unavailable
    }

    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
                ?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /** Light tick as the trail turns a corner. Haptic only — sound here would spam. */
    fun onTurn() {
        vibrateOneShot(12, 60)
    }

    /** Celebratory chime + success buzz when the maze is solved. */
    fun onWin() {
        if (soundEnabled) tone?.startTone(ToneGenerator.TONE_PROP_ACK, 200)
        vibrateWaveform(longArrayOf(0, 28, 55, 28, 55, 60))
    }

    fun release() {
        tone?.release()
        tone = null
    }

    // ── Haptic helpers ────────────────────────────────────────────────────────

    private fun vibrateOneShot(ms: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createOneShot(ms, amplitude))
    }

    private fun vibrateWaveform(pattern: LongArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
