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
            // Map 0–255 → Android's 1–255 amplitude range.
            //
            // IMPORTANT: the PC only sends a rumble message when the motor
            // value CHANGES (it doesn't re-send on every frame), so a
            // sustained, unchanging rumble (a constant engine hum, a held
            // explosion) arrives as a single message. A short createOneShot
            // would make the motor go silent ~300ms into that hold even
            // though the game is still actively requesting it. We use a
            // repeating waveform instead — timings=[hold], repeat index 0 —
            // so once started it keeps vibrating at this amplitude
            // indefinitely until the next onRumble() call changes it or
            // stop() cancels it. No per-event re-triggering needed.
            val amplitude = strength.coerceIn(1, 255)
            if (amplitude == currentAmplitude) return // already vibrating at this level
            currentAmplitude = amplitude
            vibrator.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(HOLD_SLICE_MS),
                    intArrayOf(amplitude),
                    0 // repeat from index 0 — loops forever until replaced/cancelled
                )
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
        // Slice length for the looping waveform. Short enough that the next
        // onRumble() call (amplitude change or stop()) takes effect quickly,
        // long enough to not be wasteful — irrelevant to perceived feel since
        // it loops seamlessly at the same amplitude.
        private const val HOLD_SLICE_MS = 100L
    }
}
