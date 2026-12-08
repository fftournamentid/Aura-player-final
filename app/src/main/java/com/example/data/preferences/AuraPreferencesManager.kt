package com.example.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.model.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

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

@Immutable
data class NoteDraft(
    val noteId: String?,
    val title: String,
    val content: String,
    val isPinned: Boolean,
    val savedAt: Long
)

@Immutable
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
    val bubbleYFraction: Float = 0.74f,
    val highRefreshRateEnabled: Boolean = true,
    val autoScanOnLaunch: Boolean = true,
    val notebookAutoDraftEnabled: Boolean = true,
    val notebookSortOrder: String = "updated", // "updated", "title", "created"
    val hisabReminderLang: String = "hi", // "hi", "en"
    val hisabNotificationsEnabled: Boolean = true,
    val playbackDefaultSpeed: Float = 1.0f,
    val jarvisBackgroundListeningEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val driveAutoBackupEnabled: Boolean = false,
    val driveIncludeMediaScope: Boolean = false,
    val driveLastBackupAtMs: Long = 0L,
    val geminiLocalOnlyMode: Boolean = true
)

/**
 * Local persistent settings store for Aura Player themes, adaptive refresh rate,
 * animated cursor, floating music bubble, Notebook draft recovery, My Hisab defaults, and Jarvis.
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
            bubbleYFraction = prefs.getFloat(KEY_BUBBLE_Y_FRAC, 0.74f).coerceIn(0f, 1f),
            highRefreshRateEnabled = prefs.getBoolean(KEY_HIGH_REFRESH_RATE, true),
            autoScanOnLaunch = prefs.getBoolean(KEY_AUTO_SCAN_LAUNCH, true),
            notebookAutoDraftEnabled = prefs.getBoolean(KEY_NOTEBOOK_AUTO_DRAFT, true),
            notebookSortOrder = prefs.getString(KEY_NOTEBOOK_SORT, "updated") ?: "updated",
            hisabReminderLang = prefs.getString(KEY_HISAB_REMINDER_LANG, "hi") ?: "hi",
            hisabNotificationsEnabled = prefs.getBoolean(KEY_HISAB_NOTIFICATIONS, true),
            playbackDefaultSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f).coerceIn(0.5f, 2.0f),
            jarvisBackgroundListeningEnabled = prefs.getBoolean(KEY_JARVIS_BG_LISTENING, true),
            hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true),
            driveAutoBackupEnabled = prefs.getBoolean(KEY_DRIVE_AUTO_BACKUP, false),
            driveIncludeMediaScope = prefs.getBoolean(KEY_DRIVE_MEDIA_SCOPE, false),
            driveLastBackupAtMs = prefs.getLong(KEY_DRIVE_LAST_BACKUP_AT, 0L),
            geminiLocalOnlyMode = prefs.getBoolean(KEY_GEMINI_LOCAL_ONLY, true)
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

    fun setHighRefreshRateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_REFRESH_RATE, enabled).apply()
        _settings.update { it.copy(highRefreshRateEnabled = enabled) }
    }

    fun setAutoScanOnLaunch(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SCAN_LAUNCH, enabled).apply()
        _settings.update { it.copy(autoScanOnLaunch = enabled) }
    }

    fun setNotebookAutoDraftEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTEBOOK_AUTO_DRAFT, enabled).apply()
        _settings.update { it.copy(notebookAutoDraftEnabled = enabled) }
    }

    fun setNotebookSortOrder(order: String) {
        val safe = if (order in setOf("updated", "title", "created")) order else "updated"
        prefs.edit().putString(KEY_NOTEBOOK_SORT, safe).apply()
        _settings.update { it.copy(notebookSortOrder = safe) }
    }

    fun setHisabReminderLang(lang: String) {
        val safe = if (lang in setOf("hi", "en")) lang else "hi"
        prefs.edit().putString(KEY_HISAB_REMINDER_LANG, safe).apply()
        _settings.update { it.copy(hisabReminderLang = safe) }
    }

    fun setHisabNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HISAB_NOTIFICATIONS, enabled).apply()
        _settings.update { it.copy(hisabNotificationsEnabled = enabled) }
    }

    fun setPlaybackDefaultSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, clamped).apply()
        _settings.update { it.copy(playbackDefaultSpeed = clamped) }
    }

    fun setJarvisBackgroundListeningEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_JARVIS_BG_LISTENING, enabled).apply()
        _settings.update { it.copy(jarvisBackgroundListeningEnabled = enabled) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
        _settings.update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setDriveAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DRIVE_AUTO_BACKUP, enabled).apply()
        _settings.update { it.copy(driveAutoBackupEnabled = enabled) }
    }

    fun setDriveIncludeMediaScope(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DRIVE_MEDIA_SCOPE, enabled).apply()
        _settings.update { it.copy(driveIncludeMediaScope = enabled) }
    }

    fun setDriveLastBackupAtMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_DRIVE_LAST_BACKUP_AT, timestampMs).apply()
        _settings.update { it.copy(driveLastBackupAtMs = timestampMs) }
    }

    fun setGeminiLocalOnlyMode(localOnly: Boolean) {
        prefs.edit().putBoolean(KEY_GEMINI_LOCAL_ONLY, localOnly).apply()
        _settings.update { it.copy(geminiLocalOnlyMode = localOnly) }
    }

    fun exportSettingsJson(): JSONObject {
        val s = _settings.value
        return JSONObject().apply {
            put("selectedTheme", s.selectedTheme.name)
            put("cursorEffectEnabled", s.cursorEffectEnabled)
            put("cursorIntensity", s.cursorIntensity.name)
            put("floatingBubbleEnabled", s.floatingBubbleEnabled)
            put("floatingBubbleSize", s.floatingBubbleSize.name)
            put("floatingBubbleAnimationEnabled", s.floatingBubbleAnimationEnabled)
            put("miniPlayerEnabled", s.miniPlayerEnabled)
            put("reducedMotion", s.reducedMotion)
            put("highRefreshRateEnabled", s.highRefreshRateEnabled)
            put("autoScanOnLaunch", s.autoScanOnLaunch)
            put("notebookAutoDraftEnabled", s.notebookAutoDraftEnabled)
            put("notebookSortOrder", s.notebookSortOrder)
            put("hisabReminderLang", s.hisabReminderLang)
            put("hisabNotificationsEnabled", s.hisabNotificationsEnabled)
            put("playbackDefaultSpeed", s.playbackDefaultSpeed.toDouble())
            put("jarvisBackgroundListeningEnabled", s.jarvisBackgroundListeningEnabled)
            put("hapticFeedbackEnabled", s.hapticFeedbackEnabled)
            put("driveAutoBackupEnabled", s.driveAutoBackupEnabled)
            put("geminiLocalOnlyMode", s.geminiLocalOnlyMode)
        }
    }

    fun importSettingsJson(obj: JSONObject) {
        if (obj.has("selectedTheme")) setTheme(AppTheme.fromStoredName(obj.optString("selectedTheme")))
        if (obj.has("cursorEffectEnabled")) setCursorEffectEnabled(obj.optBoolean("cursorEffectEnabled", true))
        if (obj.has("cursorIntensity")) setCursorIntensity(CursorIntensity.fromStored(obj.optString("cursorIntensity")))
        if (obj.has("floatingBubbleEnabled")) setFloatingBubbleEnabled(obj.optBoolean("floatingBubbleEnabled", true))
        if (obj.has("floatingBubbleSize")) setFloatingBubbleSize(BubbleSizeOption.fromStored(obj.optString("floatingBubbleSize")))
        if (obj.has("floatingBubbleAnimationEnabled")) setFloatingBubbleAnimationEnabled(obj.optBoolean("floatingBubbleAnimationEnabled", true))
        if (obj.has("miniPlayerEnabled")) setMiniPlayerEnabled(obj.optBoolean("miniPlayerEnabled", true))
        if (obj.has("reducedMotion")) setReducedMotion(obj.optBoolean("reducedMotion", false))
        if (obj.has("highRefreshRateEnabled")) setHighRefreshRateEnabled(obj.optBoolean("highRefreshRateEnabled", true))
        if (obj.has("autoScanOnLaunch")) setAutoScanOnLaunch(obj.optBoolean("autoScanOnLaunch", true))
        if (obj.has("notebookAutoDraftEnabled")) setNotebookAutoDraftEnabled(obj.optBoolean("notebookAutoDraftEnabled", true))
        if (obj.has("notebookSortOrder")) setNotebookSortOrder(obj.optString("notebookSortOrder", "updated"))
        if (obj.has("hisabReminderLang")) setHisabReminderLang(obj.optString("hisabReminderLang", "hi"))
        if (obj.has("hisabNotificationsEnabled")) setHisabNotificationsEnabled(obj.optBoolean("hisabNotificationsEnabled", true))
        if (obj.has("playbackDefaultSpeed")) setPlaybackDefaultSpeed(obj.optDouble("playbackDefaultSpeed", 1.0).toFloat())
        if (obj.has("jarvisBackgroundListeningEnabled")) setJarvisBackgroundListeningEnabled(obj.optBoolean("jarvisBackgroundListeningEnabled", true))
        if (obj.has("hapticFeedbackEnabled")) setHapticFeedbackEnabled(obj.optBoolean("hapticFeedbackEnabled", true))
        if (obj.has("driveAutoBackupEnabled")) setDriveAutoBackupEnabled(obj.optBoolean("driveAutoBackupEnabled", false))
        if (obj.has("geminiLocalOnlyMode")) setGeminiLocalOnlyMode(obj.optBoolean("geminiLocalOnlyMode", true))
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

    // --- Notebook Automatic Draft Recovery ---
    fun saveNoteDraft(noteId: String?, title: String, content: String, isPinned: Boolean) {
        if (!_settings.value.notebookAutoDraftEnabled) return
        if (title.isBlank() && content.isBlank()) {
            clearNoteDraft()
            return
        }
        prefs.edit()
            .putBoolean(KEY_DRAFT_PRESENT, true)
            .putString(KEY_DRAFT_NOTE_ID, noteId)
            .putString(KEY_DRAFT_TITLE, title)
            .putString(KEY_DRAFT_CONTENT, content)
            .putBoolean(KEY_DRAFT_PINNED, isPinned)
            .putLong(KEY_DRAFT_SAVED_AT, System.currentTimeMillis())
            .apply()
    }

    fun loadNoteDraft(): NoteDraft? {
        if (!prefs.getBoolean(KEY_DRAFT_PRESENT, false)) return null
        val title = prefs.getString(KEY_DRAFT_TITLE, "") ?: ""
        val content = prefs.getString(KEY_DRAFT_CONTENT, "") ?: ""
        if (title.isBlank() && content.isBlank()) return null
        return NoteDraft(
            noteId = prefs.getString(KEY_DRAFT_NOTE_ID, null),
            title = title,
            content = content,
            isPinned = prefs.getBoolean(KEY_DRAFT_PINNED, false),
            savedAt = prefs.getLong(KEY_DRAFT_SAVED_AT, System.currentTimeMillis())
        )
    }

    fun clearNoteDraft() {
        prefs.edit()
            .remove(KEY_DRAFT_PRESENT)
            .remove(KEY_DRAFT_NOTE_ID)
            .remove(KEY_DRAFT_TITLE)
            .remove(KEY_DRAFT_CONTENT)
            .remove(KEY_DRAFT_PINNED)
            .remove(KEY_DRAFT_SAVED_AT)
            .apply()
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
        private const val KEY_HIGH_REFRESH_RATE = "high_refresh_rate_enabled"
        private const val KEY_AUTO_SCAN_LAUNCH = "auto_scan_on_launch"
        private const val KEY_NOTEBOOK_AUTO_DRAFT = "notebook_auto_draft_enabled"
        private const val KEY_NOTEBOOK_SORT = "notebook_sort_order"
        private const val KEY_HISAB_REMINDER_LANG = "hisab_reminder_lang"
        private const val KEY_HISAB_NOTIFICATIONS = "hisab_notifications_enabled"
        private const val KEY_PLAYBACK_SPEED = "playback_default_speed"
        private const val KEY_JARVIS_BG_LISTENING = "jarvis_bg_listening_enabled"
        private const val KEY_HAPTIC_ENABLED = "haptic_feedback_enabled"
        private const val KEY_DRIVE_AUTO_BACKUP = "drive_auto_backup_enabled"
        private const val KEY_DRIVE_MEDIA_SCOPE = "drive_include_media_scope"
        private const val KEY_DRIVE_LAST_BACKUP_AT = "drive_last_backup_at_ms"
        private const val KEY_GEMINI_LOCAL_ONLY = "gemini_local_only_mode"

        private const val KEY_DRAFT_PRESENT = "note_draft_present"
        private const val KEY_DRAFT_NOTE_ID = "note_draft_note_id"
        private const val KEY_DRAFT_TITLE = "note_draft_title"
        private const val KEY_DRAFT_CONTENT = "note_draft_content"
        private const val KEY_DRAFT_PINNED = "note_draft_pinned"
        private const val KEY_DRAFT_SAVED_AT = "note_draft_saved_at"
    }
}
