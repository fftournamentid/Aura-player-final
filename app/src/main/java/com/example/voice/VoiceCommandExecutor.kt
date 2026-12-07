package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale

data class CommandExecutionResult(
    val succeeded: Boolean,
    val message: String
)

/**
 * Executes verified voice commands directly against Aura Player's existing AuraAudioPlayer
 * and Room-backed Favorites in AuraRepository.
 */
class VoiceCommandExecutor(
    private val context: Context,
    private val repository: AuraRepository,
    private val audioPlayer: AuraAudioPlayer
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady: Boolean = false

    fun initLocalTtsIfAvailable() {
        if (tts != null) return
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val res = tts?.setLanguage(Locale.US)
                    ttsReady = res != TextToSpeech.LANG_MISSING_DATA &&
                        res != TextToSpeech.LANG_NOT_SUPPORTED
                } else {
                    ttsReady = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local TTS unavailable: ${e.message}")
            ttsReady = false
        }
    }

    private fun speakLocallyIfAvailable(message: String) {
        if (!ttsReady) return
        try {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "aura_voice_feedback")
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak ignored: ${e.message}")
        }
    }

    suspend fun execute(command: VoiceCommand): CommandExecutionResult {
        return try {
            when (command) {
                VoiceCommand.PLAY_SONG -> executePlay()
                VoiceCommand.PAUSE_SONG -> executePause()
                VoiceCommand.NEXT -> executeNext()
                VoiceCommand.PREVIOUS -> executePrevious()
                VoiceCommand.VOLUME_UP -> executeVolumeUp()
                VoiceCommand.VOLUME_DOWN -> executeVolumeDown()
                VoiceCommand.FAVORITE_SONG -> executeFavoriteSong()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed executing $command: ${e.message}", e)
            CommandExecutionResult(false, "Could not execute ${command.examplePhrase}")
        }
    }

    private suspend fun executePlay(): CommandExecutionResult {
        val current = audioPlayer.state.value.currentTrack
        if (current != null) {
            withContext(Dispatchers.Main) { audioPlayer.resume() }
            return CommandExecutionResult(true, "Resumed \"${current.name}\"")
        }
        val tracks = repository.audioTracks.first()
        if (tracks.isEmpty()) {
            val msg = "No songs available in your music library"
            speakLocallyIfAvailable(msg)
            return CommandExecutionResult(false, msg)
        }
        val firstTrack = tracks.first()
        withContext(Dispatchers.Main) { audioPlayer.playTrack(firstTrack, tracks) }
        return CommandExecutionResult(true, "Playing \"${firstTrack.name}\"")
    }

    private suspend fun executePause(): CommandExecutionResult {
        withContext(Dispatchers.Main) { audioPlayer.pause() }
        return CommandExecutionResult(true, "Paused playback")
    }

    private suspend fun executeNext(): CommandExecutionResult {
        val state = audioPlayer.state.value
        if (state.queue.isNotEmpty()) {
            withContext(Dispatchers.Main) { audioPlayer.nextTrack() }
            val nextName = audioPlayer.state.value.currentTrack?.name
            return CommandExecutionResult(
                true,
                if (nextName != null) "Next track: \"$nextName\"" else "Skipped to next track"
            )
        }
        val tracks = repository.audioTracks.first()
        if (tracks.isEmpty()) {
            return CommandExecutionResult(false, "No songs available to skip")
        }
        withContext(Dispatchers.Main) { audioPlayer.playTrack(tracks.first(), tracks) }
        return CommandExecutionResult(true, "Playing \"${tracks.first().name}\"")
    }

    private suspend fun executePrevious(): CommandExecutionResult {
        val state = audioPlayer.state.value
        if (state.queue.isNotEmpty()) {
            withContext(Dispatchers.Main) { audioPlayer.prevTrack() }
            val prevName = audioPlayer.state.value.currentTrack?.name
            return CommandExecutionResult(
                true,
                if (prevName != null) "Previous track: \"$prevName\"" else "Returned to previous track"
            )
        }
        val tracks = repository.audioTracks.first()
        if (tracks.isEmpty()) {
            return CommandExecutionResult(false, "No songs available")
        }
        withContext(Dispatchers.Main) { audioPlayer.playTrack(tracks.first(), tracks) }
        return CommandExecutionResult(true, "Playing \"${tracks.first().name}\"")
    }

    private suspend fun executeVolumeUp(): CommandExecutionResult {
        val percent = withContext(Dispatchers.Main) { audioPlayer.volumeUp() }
        return CommandExecutionResult(true, "Volume up ($percent%)")
    }

    private suspend fun executeVolumeDown(): CommandExecutionResult {
        val percent = withContext(Dispatchers.Main) { audioPlayer.volumeDown() }
        return CommandExecutionResult(true, "Volume down ($percent%)")
    }

    private suspend fun executeFavoriteSong(): CommandExecutionResult {
        val favorites = repository.favoriteAudioTracks.first()
            .sortedBy { it.name.lowercase(Locale.ROOT) }
        if (favorites.isEmpty()) {
            val msg = "No favorite songs saved yet"
            speakLocallyIfAvailable(msg)
            return CommandExecutionResult(false, msg)
        }
        val lastFavId = prefs.getString(KEY_LAST_FAVORITE_ID, null)
        val selected = FavoriteTrackSelector.selectNextFavorite(favorites, lastFavId)
            ?: return CommandExecutionResult(false, "No favorite songs saved yet")

        prefs.edit().putString(KEY_LAST_FAVORITE_ID, selected.id).apply()
        withContext(Dispatchers.Main) { audioPlayer.playTrack(selected, favorites) }
        return CommandExecutionResult(true, "Playing favorite: \"${selected.name}\"")
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        tts = null
        ttsReady = false
    }

    companion object {
        private const val TAG = "VoiceCommandExecutor"
        private const val PREFS_NAME = "aura_voice_prefs"
        private const val KEY_LAST_FAVORITE_ID = "last_favorite_track_id"
    }
}
