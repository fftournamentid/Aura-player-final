package com.example.player

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import com.example.data.model.DEFAULT_EQUALIZER_PRESETS
import com.example.data.model.EqualizerPreset
import com.example.data.model.MediaItem
import com.example.data.model.PlayerTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatMode { OFF, ALL, ONE }

data class AudioPlayerState(
    val currentTrack: MediaItem? = null,
    val isPlaying: Boolean = false,
    val currentTime: Float = 0f,
    val duration: Float = 180f,
    val queue: List<MediaItem> = emptyList(),
    val volume: Float = 0.85f,
    val volumeBoostPercent: Int = 100,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val isShuffle: Boolean = false,
    val activePreset: EqualizerPreset = DEFAULT_EQUALIZER_PRESETS[0],
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSeconds: Int? = null,
    val isFullPlayerOpen: Boolean = false,
    val currentTemplate: PlayerTemplate = PlayerTemplate.CYBER_NEON
)

class AuraAudioPlayer(private val context: Context) {
    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Main)
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    init {
        startProgressTracking()
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                if (_state.value.isPlaying) {
                    val mp = mediaPlayer
                    if (mp != null && mp.isPlaying) {
                        val currentSec = (mp.currentPosition / 1000f)
                        val totalSec = (mp.duration / 1000f).coerceAtLeast(1f)
                        _state.update {
                            it.copy(currentTime = currentSec, duration = totalSec)
                        }
                    } else {
                        _state.update { current ->
                            val next = current.currentTime + 1f
                            if (next >= current.duration) {
                                handleTrackEnded()
                                current.copy(currentTime = 0f)
                            } else {
                                current.copy(currentTime = next)
                            }
                        }
                    }
                }
                delay(1000)
            }
        }
    }

    fun playTrack(track: MediaItem, newQueue: List<MediaItem>? = null) {
        if (newQueue != null) {
            _state.update { it.copy(queue = newQueue) }
        } else if (!_state.value.queue.any { it.id == track.id }) {
            _state.update { it.copy(queue = it.queue + track) }
        }

        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = true,
                currentTime = 0f,
                duration = track.duration.coerceAtLeast(60L).toFloat()
            )
        }

        try {
            mediaPlayer?.release()
            mediaPlayer = null
            if (track.uri.startsWith("content://") || track.uri.startsWith("file://") || !track.uri.startsWith("asset://")) {
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(context, Uri.parse(track.uri))
                    setOnErrorListener { _, what, extra ->
                        android.util.Log.w("AuraAudioPlayer", "Audio error: what=$what extra=$extra")
                        true
                    }
                    setOnCompletionListener {
                        handleTrackEnded()
                    }
                    prepare()
                    val vol = (_state.value.volume * (_state.value.volumeBoostPercent / 100f)).coerceIn(0f, 1f)
                    setVolume(vol, vol)
                    start()
                }
            }
        } catch (e: Exception) {}
    }

    fun togglePlay() {
        if (_state.value.currentTrack == null && _state.value.queue.isNotEmpty()) {
            playTrack(_state.value.queue[0])
            return
        }
        val nextPlay = !_state.value.isPlaying
        _state.update { it.copy(isPlaying = nextPlay) }
        try {
            if (nextPlay) {
                mediaPlayer?.start()
            } else {
                mediaPlayer?.pause()
            }
        } catch (e: Exception) {}
    }

    fun pause() {
        _state.update { it.copy(isPlaying = false) }
        try { mediaPlayer?.pause() } catch (e: Exception) {}
    }

    fun resume() {
        _state.update { it.copy(isPlaying = true) }
        try { mediaPlayer?.start() } catch (e: Exception) {}
    }

    fun nextTrack() {
        val q = _state.value.queue
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == _state.value.currentTrack?.id }
        val nextIdx = if (_state.value.isShuffle) {
            (0 until q.size).random()
        } else if (currentIdx in 0 until q.size - 1) {
            currentIdx + 1
        } else if (_state.value.repeatMode == RepeatMode.ALL) {
            0
        } else {
            pause()
            return
        }
        playTrack(q[nextIdx])
    }

    fun prevTrack() {
        val q = _state.value.queue
        if (q.isEmpty()) return
        val currentIdx = q.indexOfFirst { it.id == _state.value.currentTrack?.id }
        val prevIdx = if (_state.value.currentTime > 3f) {
            seekTo(0f)
            return
        } else if (_state.value.isShuffle) {
            (0 until q.size).random()
        } else if (currentIdx > 0) {
            currentIdx - 1
        } else {
            q.size - 1
        }
        playTrack(q[prevIdx])
    }

    fun seekTo(seconds: Float) {
        _state.update { it.copy(currentTime = seconds.coerceIn(0f, it.duration)) }
        try {
            mediaPlayer?.seekTo((seconds * 1000).toInt())
        } catch (e: Exception) {}
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        applyVolume()
    }

    fun setVolumeBoost(percent: Int) {
        _state.update { it.copy(volumeBoostPercent = percent) }
        applyVolume()
    }

    private fun applyVolume() {
        try {
            val boost = _state.value.volumeBoostPercent / 100f
            val finalVol = (_state.value.volume * boost).coerceIn(0f, 1f)
            mediaPlayer?.setVolume(finalVol, finalVol)
        } catch (e: Exception) {}
    }

    fun setPlaybackSpeed(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed) }
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                mediaPlayer?.let {
                    it.playbackParams = it.playbackParams.setSpeed(speed)
                }
            }
        } catch (e: Exception) {}
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
            RepeatMode.OFF -> RepeatMode.ALL
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun toggleShuffle() {
        _state.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun setTemplate(template: PlayerTemplate) {
        _state.update { it.copy(currentTemplate = template) }
    }

    fun setFullPlayerOpen(isOpen: Boolean) {
        _state.update { it.copy(isFullPlayerOpen = isOpen) }
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        _state.update { it.copy(activePreset = preset) }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null) {
            _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSeconds = null) }
            return
        }
        val totalSecs = minutes * 60
        _state.update {
            it.copy(sleepTimerMinutes = minutes, sleepTimerRemainingSeconds = totalSecs)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSecs
            while (remaining > 0 && isActive) {
                delay(1000)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
                if (remaining <= 15) {
                    val fadeRatio = (remaining / 15f).coerceIn(0f, 1f)
                    val baseVol = _state.value.volume
                    try {
                        mediaPlayer?.setVolume(baseVol * fadeRatio, baseVol * fadeRatio)
                    } catch (e: Exception) {}
                }
            }
            pause()
            applyVolume()
            _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSeconds = null) }
        }
    }

    private fun handleTrackEnded() {
        if (_state.value.repeatMode == RepeatMode.ONE) {
            seekTo(0f)
            resume()
        } else {
            nextTrack()
        }
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
