package com.example.util

import android.app.Activity
import android.os.Build
import android.view.Display

data class DisplayModeInfo(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRateHz: Float
)

data class RefreshRateStatus(
    val appliedTargetHz: Float,
    val maxSupportedHz: Float,
    val isHighRefreshSupported: Boolean,
    val summaryLabel: String
)

/**
 * Adaptive display refresh rate selector targeting up to 90 FPS (90 Hz) on hardware
 * that supports it, while safely respecting 60 Hz devices and never forcing unsupported modes.
 */
object DisplayRefreshRateHelper {
    const val DEFAULT_MAX_TARGET_HZ = 90f

    /**
     * Pure testable selection logic:
     * - Filters modes matching the active physical resolution (falls back to all modes if none match).
     * - When [enableHighRefreshRate] is false, chooses the mode closest to 60 Hz.
     * - When [enableHighRefreshRate] is true, chooses the highest supported mode <= [maxTargetHz] + 0.5f
     *   (e.g., prefers 90 Hz over 120 Hz or 60 Hz for balanced smoothness + thermal efficiency).
     *   If the display only has 60 Hz and 120 Hz (no 90 Hz mode), prefers 60 Hz mode ID and lets
     *   WindowManager preferredRefreshRate hint handle adaptive scheduling without forcing unsupported rates.
     */
    fun selectBestMode(
        modes: List<DisplayModeInfo>,
        currentWidth: Int,
        currentHeight: Int,
        enableHighRefreshRate: Boolean,
        maxTargetHz: Float = DEFAULT_MAX_TARGET_HZ
    ): DisplayModeInfo? {
        if (modes.isEmpty()) return null
        val sameResolution = modes.filter {
            it.physicalWidth == currentWidth && it.physicalHeight == currentHeight
        }.ifEmpty { modes }

        if (!enableHighRefreshRate) {
            return sameResolution.minByOrNull { kotlin.math.abs(it.refreshRateHz - 60f) }
        }

        val cappedCandidates = sameResolution.filter { it.refreshRateHz <= maxTargetHz + 0.5f }
        if (cappedCandidates.isNotEmpty()) {
            return cappedCandidates.maxByOrNull { it.refreshRateHz }
        }
        return sameResolution.minByOrNull { it.refreshRateHz }
    }

    fun applyAdaptiveRefreshRate(
        activity: Activity,
        enableHighRefreshRate: Boolean,
        maxTargetHz: Float = DEFAULT_MAX_TARGET_HZ
    ): RefreshRateStatus {
        return try {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }

            if (display == null) {
                return RefreshRateStatus(
                    appliedTargetHz = 60f,
                    maxSupportedHz = 60f,
                    isHighRefreshSupported = false,
                    summaryLabel = "Standard 60 Hz (system default)"
                )
            }

            val currentMode = display.mode
            val supportedModes = display.supportedModes.map {
                DisplayModeInfo(
                    modeId = it.modeId,
                    physicalWidth = it.physicalWidth,
                    physicalHeight = it.physicalHeight,
                    refreshRateHz = it.refreshRate
                )
            }

            val maxSupported = supportedModes.maxOfOrNull { it.refreshRateHz } ?: currentMode.refreshRate
            val chosen = selectBestMode(
                modes = supportedModes,
                currentWidth = currentMode.physicalWidth,
                currentHeight = currentMode.physicalHeight,
                enableHighRefreshRate = enableHighRefreshRate,
                maxTargetHz = maxTargetHz
            )

            val lp = activity.window.attributes
            if (chosen != null) {
                lp.preferredDisplayModeId = chosen.modeId
                lp.preferredRefreshRate = chosen.refreshRateHz
            } else {
                lp.preferredRefreshRate = if (enableHighRefreshRate) {
                    minOf(maxSupported, maxTargetHz)
                } else {
                    60f
                }
            }
            activity.window.attributes = lp

            val appliedHz = chosen?.refreshRateHz ?: minOf(maxSupported, maxTargetHz)
            val highSupported = maxSupported >= 85f
            val summary = when {
                !highSupported -> "60 Hz hardware detected (adaptive 60 FPS)"
                !enableHighRefreshRate -> "Standard 60 Hz (power saver mode)"
                else -> "Adaptive up to ${appliedHz.toInt()} Hz (max ${maxSupported.toInt()} Hz hardware)"
            }

            RefreshRateStatus(
                appliedTargetHz = appliedHz,
                maxSupportedHz = maxSupported,
                isHighRefreshSupported = highSupported,
                summaryLabel = summary
            )
        } catch (_: Exception) {
            RefreshRateStatus(
                appliedTargetHz = 60f,
                maxSupportedHz = 60f,
                isHighRefreshSupported = false,
                summaryLabel = "System adaptive refresh rate"
            )
        }
    }
}
