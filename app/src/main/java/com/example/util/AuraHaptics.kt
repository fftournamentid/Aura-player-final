package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Tactile haptic confirmation utility for Aura Player.
 * Fires a single short confirmation pulse when a setting or important action is saved,
 * strictly gated by the user's Haptic Feedback setting. Never vibrates continuously.
 */
object AuraHaptics {

    fun performSettingChanged(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled) return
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
            vibrateShortPulse(context, durationMs = 18L)
        }
    }

    fun performTapConfirm(
        view: View?,
        context: Context,
        enabled: Boolean
    ) {
        if (!enabled) return
        val performed = try {
            view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) == true
        } catch (_: Exception) {
            false
        }
        if (!performed) {
            vibrateShortPulse(context, durationMs = 12L)
        }
    }

    private fun vibrateShortPulse(context: Context, durationMs: Long) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs.coerceIn(10L, 35L), VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs.coerceIn(10L, 35L))
            }
        } catch (_: Exception) {
            // Gracefully ignore if device lacks vibrator hardware or permission
        }
    }
}
