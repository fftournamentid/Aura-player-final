package com.example.voice

import com.example.data.model.MediaItem

enum class VoiceNavTarget {
    NOTEBOOK,
    MY_HISAB
}

enum class VoiceCommand(
    val keywordId: String,
    val examplePhrase: String,
    val hindiPhrase: String,
    val actionDescription: String
) {
    PLAY_SONG("PLAY_SONG", "Hey Jarvis, Play Music / Play Song", "Gaana Chalao", "Resume or start music"),
    PAUSE_SONG("PAUSE_SONG", "Hey Jarvis, Stop Music / Pause Song", "Gaana Band", "Pause playback"),
    NEXT("NEXT", "Hey Jarvis, Next Song", "Agla Gaana", "Play next track"),
    PREVIOUS("PREVIOUS", "Hey Jarvis, Previous Song", "Pichla Gaana", "Play previous track"),
    VOLUME_UP("VOLUME_UP", "Hey Jarvis, Increase Volume", "Awaaz Badhao", "Raise media volume"),
    VOLUME_DOWN("VOLUME_DOWN", "Hey Jarvis, Decrease Volume", "Awaaz Kam", "Lower media volume"),
    FAVORITE_SONG("FAVORITE_SONG", "Hey Jarvis, Favorite Song", "Favorite Song", "Play next saved favorite track"),
    ADD_CURRENT_FAVORITE("ADD_CURRENT_FAVORITE", "Hey Jarvis, Add to Favorites", "Like This Song", "Add current song to Favorites"),
    OPEN_NOTEBOOK("OPEN_NOTEBOOK", "Hey Jarvis, Open Notebook", "Notebook Kholo", "Open Notebook section"),
    OPEN_MY_HISAB("OPEN_MY_HISAB", "Hey Jarvis, Open My Hisab", "Hisab Kholo", "Open My Hisab ledger")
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
 * Parses exact sherpa-onnx KWS output strings (which return the @LABEL configured in keywords files)
 * as well as natural English & transliterated Hindi command phrases.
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
            "PLAY_SONG", "PLAY SONG", "PLAY MUSIC", "GAANA CHALAO" -> VoiceCommand.PLAY_SONG
            "PAUSE_SONG", "PAUSE SONG", "STOP MUSIC", "GAANA BAND" -> VoiceCommand.PAUSE_SONG
            "NEXT", "NEXT SONG", "AGLA GAANA" -> VoiceCommand.NEXT
            "PREVIOUS", "PREVIOUS SONG", "PICHLA GAANA" -> VoiceCommand.PREVIOUS
            "VOLUME_UP", "VOLUME UP", "INCREASE VOLUME", "AWAAZ BADHAO" -> VoiceCommand.VOLUME_UP
            "VOLUME_DOWN", "VOLUME DOWN", "DECREASE VOLUME", "AWAAZ KAM" -> VoiceCommand.VOLUME_DOWN
            "FAVORITE_SONG", "FAVORITE SONG", "FAVOURITE SONG" -> VoiceCommand.FAVORITE_SONG
            "ADD_CURRENT_FAVORITE", "ADD TO FAVORITES", "ADD THIS SONG TO FAVORITES", "LIKE THIS SONG" ->
                VoiceCommand.ADD_CURRENT_FAVORITE
            "OPEN_NOTEBOOK", "OPEN NOTEBOOK", "NOTEBOOK KHOLO" -> VoiceCommand.OPEN_NOTEBOOK
            "OPEN_MY_HISAB", "OPEN MY HISAB", "OPEN HISAB", "HISAB KHOLO" -> VoiceCommand.OPEN_MY_HISAB
            else -> null
        }
    }

    private fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return trimmed.uppercase().replace(Regex("\\s+"), " ")
    }
}

/**
 * Offline fuzzy song title matcher for "Play [song name]" voice queries.
 */
object SongTitleFuzzyMatcher {
    fun findBestTrack(rawQuery: String, tracks: List<MediaItem>): MediaItem? {
        val cleaned = rawQuery.trim()
            .replace(Regex("^(hey\\s+jarvis[,\\s]*)?(play|chalao)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .lowercase()
        if (cleaned.isEmpty() || tracks.isEmpty()) return null

        // 1. Exact title match
        tracks.firstOrNull { it.name.trim().lowercase() == cleaned }?.let { return it }

        // 2. Title or artist substring match
        tracks.firstOrNull {
            it.name.lowercase().contains(cleaned) || (it.artist?.lowercase()?.contains(cleaned) == true)
        }?.let { return it }

        // 3. Token overlap scoring
        val queryWords = cleaned.split(Regex("\\s+")).filter { it.length >= 2 }
        if (queryWords.isEmpty()) return null

        var bestTrack: MediaItem? = null
        var bestScore = 0
        for (track in tracks) {
            val haystack = "${track.name} ${track.artist.orEmpty()} ${track.album.orEmpty()}".lowercase()
            val score = queryWords.count { haystack.contains(it) }
            if (score > bestScore) {
                bestScore = score
                bestTrack = track
            }
        }
        return if (bestScore > 0) bestTrack else null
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
