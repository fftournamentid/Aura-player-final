package com.example.data.preferences

import android.content.Context
import com.example.data.model.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CursorIntensity(val label: String, val maxTargets: Int, val strokeWidthDp: Float, val glowAlpha: Float) {
    LOW("Low", maxTargets = 2, strokeWidthDp = 1.6f, glowAlpha = 0.45f),
    MEDIUM("Medium", maxTargets = 4, strokeWidthDp = 2.2f, glowAlpha = 0.72f),
    HIGH("High", maxTargets = 6, strokeWidthDp = 2.8f, glowAlpha = 0.92f);

    companion object {
        fun fromStored(name: String?): CursorIntensity =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class BubbleSizeOption(val label: String, val diameterDp: Int) {
    SMALL("Small", 56),
    MEDIUM("Medium", 66),
    LARGE("Large", 78);

    companion object {
        fun fromStored(name: String?): BubbleSizeOption =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

data class AuraUiSettings(
    val selectedTheme: AppTheme = AppTheme.CYBERPUNK_NEON,
    val cursorEffectEnabled: Boolean = true,
    val cursorIntensity: CursorIntensity = CursorIntensity.MEDIUM,
    val floatingBubbleEnabled: Boolean = true,
    val floatingBubbleSize: BubbleSizeOption = BubbleSizeOption.MEDIUM,
    val floatingBubbleAnimationEnabled: Boolean = true,
    val miniPlayerEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val bubbleXFraction: Float = 0.92f,
    val bubbleYFraction: Float = 0.74f
)

/**
 * Local persistent settings store for Aura Player themes, animated cursor,
 * smart mini player, floating music bubble, and motion preferences.
 */
class AuraPreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadFromPrefs())
    val settings: StateFlow<AuraUiSettings> = _settings.asStateFlow()

    private fun loadFromPrefs(): AuraUiSettings {
        return AuraUiSettings(
            selectedTheme = AppTheme.fromStoredName(prefs.getString(KEY_THEME, AppTheme.CYBERPUNK_NEON.name)),
            cursorEffectEnabled = prefs.getBoolean(KEY_CURSOR_ENABLED, true),
            cursorIntensity = CursorIntensity.fromStored(prefs.getString(KEY_CURSOR_INTENSITY, CursorIntensity.MEDIUM.name)),
            floatingBubbleEnabled = prefs.getBoolean(KEY_BUBBLE_ENABLED, true),
            floatingBubbleSize = BubbleSizeOption.fromStored(prefs.getString(KEY_BUBBLE_SIZE, BubbleSizeOption.MEDIUM.name)),
            floatingBubbleAnimationEnabled = prefs.getBoolean(KEY_BUBBLE_ANIMATION, true),
            miniPlayerEnabled = prefs.getBoolean(KEY_MINI_PLAYER_ENABLED, true),
            reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false),
            bubbleXFraction = prefs.getFloat(KEY_BUBBLE_X_FRAC, 0.92f).coerceIn(0f, 1f),
            bubbleYFraction = prefs.getFloat(KEY_BUBBLE_Y_FRAC, 0.74f).coerceIn(0f, 1f)
        )
    }

    fun setTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
        _settings.update { it.copy(selectedTheme = theme) }
    }

    fun setCursorEffectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CURSOR_ENABLED, enabled).apply()
        _settings.update { it.copy(cursorEffectEnabled = enabled) }
    }

    fun setCursorIntensity(intensity: CursorIntensity) {
        prefs.edit().putString(KEY_CURSOR_INTENSITY, intensity.name).apply()
        _settings.update { it.copy(cursorIntensity = intensity) }
    }

    fun setFloatingBubbleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BUBBLE_ENABLED, enabled).apply()
        _settings.update { it.copy(floatingBubbleEnabled = enabled) }
    }

    fun setFloatingBubbleSize(size: BubbleSizeOption) {
        prefs.edit().putString(KEY_BUBBLE_SIZE, size.name).apply()
        _settings.update { it.copy(floatingBubbleSize = size) }
    }

    fun setFloatingBubbleAnimationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BUBBLE_ANIMATION, enabled).apply()
        _settings.update { it.copy(floatingBubbleAnimationEnabled = enabled) }
    }

    fun setMiniPlayerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MINI_PLAYER_ENABLED, enabled).apply()
        _settings.update { it.copy(miniPlayerEnabled = enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
        _settings.update { it.copy(reducedMotion = enabled) }
    }

    fun saveBubblePosition(xFraction: Float, yFraction: Float) {
        val cx = xFraction.coerceIn(0f, 1f)
        val cy = yFraction.coerceIn(0f, 1f)
        prefs.edit()
            .putFloat(KEY_BUBBLE_X_FRAC, cx)
            .putFloat(KEY_BUBBLE_Y_FRAC, cy)
            .apply()
        _settings.update { it.copy(bubbleXFraction = cx, bubbleYFraction = cy) }
    }

    fun resetBubblePosition() {
        saveBubblePosition(0.92f, 0.74f)
    }

    companion object {
        const val PREFS_NAME = "aura_player_prefs"
        private const val KEY_THEME = "selected_theme"
        private const val KEY_CURSOR_ENABLED = "cursor_effect_enabled"
        private const val KEY_CURSOR_INTENSITY = "cursor_intensity"
        private const val KEY_BUBBLE_ENABLED = "floating_bubble_enabled"
        private const val KEY_BUBBLE_SIZE = "floating_bubble_size"
        private const val KEY_BUBBLE_ANIMATION = "floating_bubble_animation_enabled"
        private const val KEY_MINI_PLAYER_ENABLED = "mini_player_enabled"
        private const val KEY_REDUCED_MOTION = "reduced_motion_enabled"
        private const val KEY_BUBBLE_X_FRAC = "floating_bubble_x_frac"
        private const val KEY_BUBBLE_Y_FRAC = "floating_bubble_y_frac"
    }
}
