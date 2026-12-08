package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Tactile haptic confirmation utility for Aura Player.
 * Honors BOTH Android system haptic feedback settings and the user's in-app Haptic Feedback setting.
 * Fires subtle, short one-shot pulses only for discrete steps or confirmations — never vibrates continuously.
 */
object AuraHaptics {

    private fun isSystemHapticEnabled(context: Context): Boolean {
        return try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) != 0
        } catch (_: Exception) {
            true
        }
    }

    /** Subtle confirmation when saving a setting or applying a theme / change. */
    fun performSettingChanged(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled || !isSystemHapticEnabled(context)) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        val performedByView = try {
            view?.performHapticFeedback(constant) == true
        } catch (_: Exception) {
            false
        }
        if (!performedByView) {
            vibrateShortPulse(context, durationMs = 16L, amplitude = 90)
        }
    }

    /** Crisp light tap confirmation for key action buttons. */
    fun performTapConfirm(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled || !isSystemHapticEnabled(context)) return
        val performed = try {
            view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) == true
        } catch (_: Exception) {
            false
        }
        if (!performed) {
            vibrateShortPulse(context, durationMs = 10L, amplitude = 70)
        }
    }

    /** Ultra-subtle tick when incrementing/decrementing numeric values or crossing a slider step bucket. */
    fun performStepTick(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled || !isSystemHapticEnabled(context)) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            HapticFeedbackConstants.TEXT_HANDLE_MOVE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        val performed = try {
            view?.performHapticFeedback(constant) == true
        } catch (_: Exception) {
            false
        }
        if (!performed) {
            vibrateShortPulse(context, durationMs = 8L, amplitude = 55)
        }
    }

    /** Confirm pulse for important completions (saving a ledger entry, exporting QR, applying theme). */
    fun performConfirmAction(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        performSettingChanged(view, context, enabled)
    }

    /** Subtle tactile feedback once when a dragged floating bubble enters the bottom dismiss target zone. */
    fun performDismissZoneEnter(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled || !isSystemHapticEnabled(context)) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        val performed = try {
            view?.performHapticFeedback(constant) == true
        } catch (_: Exception) {
            false
        }
        if (!performed) {
            vibrateShortPulse(context, durationMs = 12L, amplitude = 85)
        }
    }

    /** Short crisp completion pulse when the floating bubble is released inside the dismiss zone. */
    fun performDismissSuccess(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled || !isSystemHapticEnabled(context)) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        val performed = try {
            view?.performHapticFeedback(constant) == true
        } catch (_: Exception) {
            false
        }
        if (!performed) {
            vibrateShortPulse(context, durationMs = 18L, amplitude = 110)
        }
    }

    private fun vibrateShortPulse(context: Context, durationMs: Long, amplitude: Int = VibrationEffect.DEFAULT_AMPLITUDE) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            val clampedDuration = durationMs.coerceIn(6L, 28L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val resolvedAmp = if (vibrator.hasAmplitudeControl()) {
                    amplitude.coerceIn(30, 200)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(VibrationEffect.createOneShot(clampedDuration, resolvedAmp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(clampedDuration)
            }
        } catch (_: Exception) {
            // Gracefully ignore if device lacks vibrator hardware or permission
        }
    }
}
