package com.wifigamepad.controller.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.wifigamepad.controller.network.RumbleEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Turns game rumble (large/small motor, 0–255, from the PC's virtual Xbox
 * controller) into real vibration on the phone.
 *
 * Most phones have a single vibration motor, so the two XInput motors are
 * combined into one amplitude: whichever is stronger wins, since that's
 * the one a human would actually feel.
 */
@Singleton
class RumbleController @Inject constructor(
    @ApplicationContext context: Context
) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val hasAmplitudeControl: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasAmplitudeControl() == true

    private var isEnabled = true
    private var currentAmplitude = -1 // -1 = not currently vibrating

    /** Reflects the user's Settings → "Vibration / Haptics" toggle. */
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        if (!enabled) stop()
    }

    fun onRumble(event: RumbleEvent) {
        if (!isEnabled || vibrator == null) return

        val strength = max(event.largeMotor, event.smallMotor) // 0–255
        if (strength <= 0) {
            stop()
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // No amplitude control pre-O — just buzz at a fixed, short duration,
            // re-triggered as new rumble events arrive.
            @Suppress("DEPRECATION")
            vibrator.vibrate(50)
            return
        }

        if (hasAmplitudeControl) {
            // Map 0–255 → Android's 1–255 amplitude range, and hold it with an
            // indefinite waveform so it tracks the game's rumble continuously
            // instead of re-triggering a fixed pulse on every update.
            val amplitude = strength.coerceIn(1, 255)
            if (amplitude == currentAmplitude) return // avoid redundant re-triggers
            currentAmplitude = amplitude
            vibrator.vibrate(
                VibrationEffect.createOneShot(LONG_HOLD_MS, amplitude)
            )
        } else {
            // No amplitude control: fall back to a short fixed-strength pulse.
            vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun stop() {
        currentAmplitude = -1
        try { vibrator?.cancel() } catch (_: Exception) { /* ignore */ }
    }

    companion object {
        // Each vibration is re-issued as new rumble values arrive (game feedback
        // updates frequently); this just needs to outlast the gap between
        // updates so it reads as continuous rather than pulsing.
        private const val LONG_HOLD_MS = 300L
    }
}
