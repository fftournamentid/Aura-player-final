package com.example.voice

import com.example.data.model.MediaItem

enum class VoiceCommand(
    val keywordId: String,
    val examplePhrase: String,
    val actionDescription: String
) {
    PLAY_SONG("PLAY_SONG", "Hey Jarvis, Play Song", "Resume playback"),
    PAUSE_SONG("PAUSE_SONG", "Hey Jarvis, Pause Song", "Pause playback"),
    NEXT("NEXT", "Hey Jarvis, Next", "Play next track"),
    PREVIOUS("PREVIOUS", "Hey Jarvis, Previous", "Play previous track"),
    VOLUME_UP("VOLUME_UP", "Hey Jarvis, Volume Up", "Increase volume"),
    VOLUME_DOWN("VOLUME_DOWN", "Hey Jarvis, Volume Down", "Decrease volume"),
    FAVORITE_SONG("FAVORITE_SONG", "Hey Jarvis, Favorite Song", "Play next saved favorite track")
}

enum class VoiceControlStatus {
    DISABLED,
    PERMISSION_REQUIRED,
    STARTING,
    LISTENING_WAKE_WORD,
    LISTENING_COMMAND,
    ERROR
}

data class VoiceControlUiState(
    val status: VoiceControlStatus = VoiceControlStatus.DISABLED,
    val isEnabled: Boolean = false,
    val isServiceRunning: Boolean = false,
    val isTestMode: Boolean = false,
    val lastWakeDetectedAtMs: Long = 0L,
    val lastRecognizedCommand: VoiceCommand? = null,
    val lastFeedbackMessage: String? = null,
    val errorMessage: String? = null,
    val modelReady: Boolean = false,
    val commandWindowRemainingMs: Long = 0L
)

/**
 * Parses exact sherpa-onnx KWS output strings (which return the @LABEL configured in keywords files).
 */
object VoiceKeywordParser {
    const val WAKE_PHRASE_LABEL = "HEY_JARVIS"

    fun isWakeWordMatch(rawKeyword: String?): Boolean {
        val normalized = normalize(rawKeyword) ?: return false
        return normalized == WAKE_PHRASE_LABEL || normalized == "HEY JARVIS"
    }

    fun parseCommand(rawKeyword: String?): VoiceCommand? {
        val normalized = normalize(rawKeyword) ?: return null
        return when (normalized) {
            "PLAY_SONG", "PLAY SONG" -> VoiceCommand.PLAY_SONG
            "PAUSE_SONG", "PAUSE SONG" -> VoiceCommand.PAUSE_SONG
            "NEXT", "NEXT SONG" -> VoiceCommand.NEXT
            "PREVIOUS", "PREVIOUS SONG" -> VoiceCommand.PREVIOUS
            "VOLUME_UP", "VOLUME UP" -> VoiceCommand.VOLUME_UP
            "VOLUME_DOWN", "VOLUME DOWN" -> VoiceCommand.VOLUME_DOWN
            "FAVORITE_SONG", "FAVORITE SONG", "FAVOURITE SONG" -> VoiceCommand.FAVORITE_SONG
            else -> null
        }
    }

    private fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.uppercase().replace(Regex("\\s+"), " ")
    }
}

sealed interface GateDecision {
    data object Ignored : GateDecision
    data class WakeWordActivated(val expiresAtMs: Long, val isTestMode: Boolean) : GateDecision
    data class ExecuteCommand(val command: VoiceCommand, val isTestMode: Boolean) : GateDecision
    data object CommandWindowExpired : GateDecision
}

/**
 * Pure, deterministic two-stage Wake Word -> Command Window gate.
 * Guarantees that NO music command is ever executed unless "Hey Jarvis" was detected first
 * within the active command listening window.
 */
class VoiceCommandGateStateMachine(
    val commandWindowDurationMs: Long = DEFAULT_COMMAND_WINDOW_MS
) {
    enum class Stage {
        AWAITING_WAKE_WORD,
        AWAITING_COMMAND
    }

    var stage: Stage = Stage.AWAITING_WAKE_WORD
        private set

    var commandWindowExpiresAtMs: Long = 0L
        private set

    fun reset() {
        stage = Stage.AWAITING_WAKE_WORD
        commandWindowExpiresAtMs = 0L
    }

    fun onTick(nowMs: Long): GateDecision {
        if (stage == Stage.AWAITING_COMMAND && nowMs >= commandWindowExpiresAtMs) {
            reset()
            return GateDecision.CommandWindowExpired
        }
        return GateDecision.Ignored
    }

    fun remainingWindowMs(nowMs: Long): Long {
        if (stage != Stage.AWAITING_COMMAND) return 0L
        return (commandWindowExpiresAtMs - nowMs).coerceAtLeast(0L)
    }

    /**
     * Feeds a raw spotted keyword from the currently active spotter stage.
     * - While in AWAITING_WAKE_WORD: ONLY "HEY_JARVIS" opens the command window. Any other keyword
     *   (such as bare "NEXT" or ordinary speech) is strictly ignored.
     * - While in AWAITING_COMMAND: a valid command executes and immediately returns to AWAITING_WAKE_WORD.
     *   An unknown keyword or expired window does nothing and returns to AWAITING_WAKE_WORD when expired.
     */
    fun onKeywordSpotted(
        rawKeyword: String?,
        nowMs: Long,
        isTestMode: Boolean = false
    ): GateDecision {
        if (stage == Stage.AWAITING_COMMAND && nowMs >= commandWindowExpiresAtMs) {
            reset()
        }

        return when (stage) {
            Stage.AWAITING_WAKE_WORD -> {
                if (VoiceKeywordParser.isWakeWordMatch(rawKeyword)) {
                    val expiresAt = nowMs + commandWindowDurationMs
                    if (isTestMode) {
                        // In test mode, stay ready to immediately test wake word again (or let user test again cleanly)
                        stage = Stage.AWAITING_WAKE_WORD
                        commandWindowExpiresAtMs = 0L
                        GateDecision.WakeWordActivated(expiresAtMs = expiresAt, isTestMode = true)
                    } else {
                        stage = Stage.AWAITING_COMMAND
                        commandWindowExpiresAtMs = expiresAt
                        GateDecision.WakeWordActivated(expiresAtMs = expiresAt, isTestMode = false)
                    }
                } else {
                    GateDecision.Ignored
                }
            }

            Stage.AWAITING_COMMAND -> {
                val cmd = VoiceKeywordParser.parseCommand(rawKeyword)
                if (cmd != null) {
                    reset()
                    GateDecision.ExecuteCommand(command = cmd, isTestMode = isTestMode)
                } else {
                    GateDecision.Ignored
                }
            }
        }
    }

    companion object {
        const val DEFAULT_COMMAND_WINDOW_MS = 5_000L
    }
}

/**
 * Deterministic Favorite Song selection rule:
 * Plays the next available favorite after [lastFavoriteId], wrapping to index 0;
 * or plays the first favorite if no previous position is stored or the stored track was removed.
 */
object FavoriteTrackSelector {
    fun selectNextFavorite(
        favorites: List<MediaItem>,
        lastFavoriteId: String?
    ): MediaItem? {
        if (favorites.isEmpty()) return null
        if (lastFavoriteId.isNullOrBlank()) return favorites.first()
        val lastIdx = favorites.indexOfFirst { it.id == lastFavoriteId }
        if (lastIdx == -1) return favorites.first()
        val nextIdx = (lastIdx + 1) % favorites.size
        return favorites[nextIdx]
    }
}
