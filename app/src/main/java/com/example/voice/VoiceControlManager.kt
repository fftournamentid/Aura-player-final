package com.example.voice

import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.repository.AuraRepository
import com.example.player.AuraAudioPlayer
import com.example.util.MediaPermissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates the offline "Hey Jarvis" KWS engine, command executor, and Android 14+ foreground service.
 * Held inside AuraApplication so MainActivity and VoiceControlService share the exact same live state.
 */
class VoiceControlManager(
    private val context: Context,
    private val repository: AuraRepository,
    private val audioPlayer: AuraAudioPlayer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _navigationEvents = MutableSharedFlow<VoiceNavTarget>(extraBufferCapacity = 4)
    val navigationEvents: SharedFlow<VoiceNavTarget> = _navigationEvents.asSharedFlow()

    private val executor = VoiceCommandExecutor(
        context = context,
        repository = repository,
        audioPlayer = audioPlayer,
        onNavigateTarget = { target -> _navigationEvents.tryEmit(target) }
    )

    private val _uiState = MutableStateFlow(VoiceControlUiState())
    val uiState: StateFlow<VoiceControlUiState> = _uiState.asStateFlow()

    @Volatile
    private var engine: SherpaOfflineKwsEngine? = null
    @Volatile
    private var notificationUpdateCallback: ((title: String, subtitle: String) -> Unit)? = null

    init {
        refreshStatus()
    }

    fun refreshStatus() {
        val hasMic = MediaPermissions.hasRecordAudioPermission(context)
        val tempEngine = SherpaOfflineKwsEngine(
            context = context,
            onWakeWordDetected = {},
            onCommandDetected = {},
            onCommandWindowTimeout = {},
            onWindowRemainingChanged = {},
            onError = {}
        )
        val modelCheck = tempEngine.verifyModelAssets()
        val modelOk = modelCheck.isSuccess

        _uiState.update { cur ->
            val nextStatus = when {
                cur.isServiceRunning && hasMic -> cur.status
                !hasMic -> VoiceControlStatus.PERMISSION_REQUIRED
                !modelOk -> VoiceControlStatus.ERROR
                else -> VoiceControlStatus.DISABLED
            }
            cur.copy(
                modelReady = modelOk,
                status = nextStatus,
                errorMessage = if (!modelOk) modelCheck.exceptionOrNull()?.message else cur.errorMessage
            )
        }
    }

    /**
     * Must only be called from a user-initiated foreground UI action (toggle ON or Test Wake Word)
     * to respect Android 14+ while-in-use microphone foreground service rules.
     */
    fun enableVoiceControl(testMode: Boolean = false): Boolean {
        if (!MediaPermissions.hasRecordAudioPermission(context)) {
            _uiState.update {
                it.copy(
                    status = VoiceControlStatus.PERMISSION_REQUIRED,
                    isEnabled = false,
                    isTestMode = false,
                    errorMessage = "Microphone permission is required to listen for \"Hey Jarvis\"."
                )
            }
            return false
        }

        _uiState.update {
            it.copy(
                status = if (it.isServiceRunning) it.status else VoiceControlStatus.STARTING,
                isEnabled = true,
                isTestMode = testMode,
                errorMessage = null,
                lastFeedbackMessage = if (testMode) {
                    "Test mode active — say \"Hey Jarvis\" to verify offline detection"
                } else {
                    "Starting offline \"Hey Jarvis\" listener..."
                }
            )
        }

        if (_uiState.value.isServiceRunning && engine != null) {
            engine?.isTestMode = testMode
            notificationUpdateCallback?.invoke(
                "Hey Jarvis Voice Control",
                if (testMode) "Test mode: Say \"Hey Jarvis\"" else "Listening offline for \"Hey Jarvis\""
            )
            return true
        }

        return try {
            val intent = Intent(context, VoiceControlService::class.java).apply {
                action = VoiceControlService.ACTION_START_VOICE_CONTROL
                putExtra(VoiceControlService.EXTRA_TEST_MODE, testMode)
            }
            ContextCompat.startForegroundService(context, intent)
            true
        } catch (e: Exception) {
            val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            ) {
                "Android blocked starting the microphone service from the background. Open Aura Player and tap Enable."
            } else {
                "Could not start Voice Control service: ${e.message ?: "unknown error"}"
            }
            Log.e(TAG, message, e)
            _uiState.update {
                it.copy(
                    status = VoiceControlStatus.ERROR,
                    isEnabled = false,
                    isServiceRunning = false,
                    isTestMode = false,
                    errorMessage = message
                )
            }
            false
        }
    }

    fun disableVoiceControl(reasonMessage: String? = null) {
        stopEngineInternal()
        try {
            val intent = Intent(context, VoiceControlService::class.java).apply {
                action = VoiceControlService.ACTION_STOP_VOICE_CONTROL
            }
            context.stopService(intent)
        } catch (e: Exception) {
            Log.w(TAG, "stopService warning: ${e.message}")
        }
        val hasMic = MediaPermissions.hasRecordAudioPermission(context)
        _uiState.update {
            it.copy(
                status = if (hasMic) VoiceControlStatus.DISABLED else VoiceControlStatus.PERMISSION_REQUIRED,
                isEnabled = false,
                isServiceRunning = false,
                isTestMode = false,
                commandWindowRemainingMs = 0L,
                errorMessage = null,
                lastFeedbackMessage = reasonMessage ?: "Voice Control stopped and microphone released"
            )
        }
    }

    fun toggleTestMode() {
        val current = _uiState.value
        if (current.isTestMode && current.isServiceRunning) {
            // Return to normal listening mode
            engine?.isTestMode = false
            _uiState.update {
                it.copy(
                    isTestMode = false,
                    lastFeedbackMessage = "Returned to active listening for \"Hey Jarvis\""
                )
            }
            notificationUpdateCallback?.invoke(
                "Hey Jarvis Voice Control",
                "Listening offline for \"Hey Jarvis\""
            )
        } else {
            enableVoiceControl(testMode = true)
        }
    }

    /**
     * Fuzzy-matches a spoken or typed song query (e.g., "Play Tum Hi Ho") against the local MediaStore audio library.
     */
    fun executeSpokenSongQuery(query: String) {
        scope.launch {
            val result = executor.executePlaySongByName(query)
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    lastFeedbackMessage = result.message
                )
            }
        }
    }

    /**
     * Fuzzy-matches a spoken or typed song query (e.g., "Play Tum Hi Ho") against the local MediaStore audio library.
     */
    fun executeSpokenSongQuery(query: String) {
        scope.launch {
            val result = executor.executePlaySongByName(query)
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    lastFeedbackMessage = result.message
                )
            }
        }
    }

    /**
     * Called by VoiceControlService once startForeground() succeeds.
     */
    internal fun onServiceStarted(
        testMode: Boolean,
        onNotificationUpdate: (title: String, subtitle: String) -> Unit
    ): Boolean {
        notificationUpdateCallback = onNotificationUpdate
        executor.initLocalTtsIfAvailable()

        if (!MediaPermissions.hasRecordAudioPermission(context)) {
            _uiState.update {
                it.copy(
                    status = VoiceControlStatus.PERMISSION_REQUIRED,
                    isEnabled = false,
                    isServiceRunning = false,
                    isTestMode = false,
                    errorMessage = "Microphone permission was revoked."
                )
            }
            return false
        }

        if (engine != null) {
            engine?.isTestMode = testMode
            _uiState.update {
                it.copy(
                    isServiceRunning = true,
                    isEnabled = true,
                    isTestMode = testMode,
                    status = VoiceControlStatus.LISTENING_WAKE_WORD
                )
            }
            return true
        }

        val kws = SherpaOfflineKwsEngine(
            context = context,
            onWakeWordDetected = { inTestMode ->
                val now = SystemClock.elapsedRealtime()
                if (inTestMode) {
                    _uiState.update {
                        it.copy(
                            status = VoiceControlStatus.LISTENING_WAKE_WORD,
                            lastWakeDetectedAtMs = now,
                            lastFeedbackMessage = "Wake word \"Hey Jarvis\" detected! Offline KWS is working."
                        )
                    }
                    notificationUpdateCallback?.invoke(
                        "Hey Jarvis Detected (Test)",
                        "Wake word verified offline!"
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            status = VoiceControlStatus.LISTENING_COMMAND,
                            lastWakeDetectedAtMs = now,
                            commandWindowRemainingMs = VoiceCommandGateStateMachine.DEFAULT_COMMAND_WINDOW_MS,
                            lastFeedbackMessage = "Heard \"Hey Jarvis\" — speak a command..."
                        )
                    }
                    notificationUpdateCallback?.invoke(
                        "Heard \"Hey Jarvis\"",
                        "Listening for command (5s)..."
                    )
                }
            },
            onCommandDetected = { command ->
                _uiState.update {
                    it.copy(
                        status = VoiceControlStatus.LISTENING_WAKE_WORD,
                        lastRecognizedCommand = command,
                        commandWindowRemainingMs = 0L,
                        lastFeedbackMessage = "Executing: ${command.examplePhrase}"
                    )
                }
                notificationUpdateCallback?.invoke(
                    "Hey Jarvis Voice Control",
                    "Listening offline for \"Hey Jarvis\""
                )
                scope.launch {
                    val result = executor.execute(command)
                    _uiState.update {
                        it.copy(lastFeedbackMessage = result.message)
                    }
                }
            },
            onCommandWindowTimeout = {
                _uiState.update {
                    it.copy(
                        status = VoiceControlStatus.LISTENING_WAKE_WORD,
                        commandWindowRemainingMs = 0L,
                        lastFeedbackMessage = "No command heard — waiting for \"Hey Jarvis\""
                    )
                }
                notificationUpdateCallback?.invoke(
                    "Hey Jarvis Voice Control",
                    "Listening offline for \"Hey Jarvis\""
                )
            },
            onWindowRemainingChanged = { remainingMs ->
                _uiState.update { it.copy(commandWindowRemainingMs = remainingMs) }
            },
            onError = { errMsg ->
                Log.e(TAG, "Offline KWS error: $errMsg")
                _uiState.update {
                    it.copy(
                        status = VoiceControlStatus.ERROR,
                        isEnabled = false,
                        isServiceRunning = false,
                        isTestMode = false,
                        commandWindowRemainingMs = 0L,
                        errorMessage = errMsg
                    )
                }
                try {
                    context.stopService(Intent(context, VoiceControlService::class.java))
                } catch (_: Exception) {}
            }
        )
        kws.isTestMode = testMode

        val startRes = kws.start()
        return if (startRes.isSuccess) {
            engine = kws
            _uiState.update {
                it.copy(
                    status = VoiceControlStatus.LISTENING_WAKE_WORD,
                    isEnabled = true,
                    isServiceRunning = true,
                    isTestMode = testMode,
                    modelReady = true,
                    errorMessage = null,
                    lastFeedbackMessage = if (testMode) {
                        "Test mode active — say \"Hey Jarvis\""
                    } else {
                        "Listening offline for \"Hey Jarvis\""
                    }
                )
            }
            true
        } else {
            kws.stop()
            false
        }
    }

    internal fun onServiceDestroyed() {
        stopEngineInternal()
        notificationUpdateCallback = null
        val hasMic = MediaPermissions.hasRecordAudioPermission(context)
        _uiState.update { cur ->
            cur.copy(
                isServiceRunning = false,
                isEnabled = false,
                isTestMode = false,
                commandWindowRemainingMs = 0L,
                status = when {
                    cur.status == VoiceControlStatus.ERROR -> VoiceControlStatus.ERROR
                    !hasMic -> VoiceControlStatus.PERMISSION_REQUIRED
                    else -> VoiceControlStatus.DISABLED
                }
            )
        }
    }

    private fun stopEngineInternal() {
        val currentEngine = engine
        engine = null
        try {
            currentEngine?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Engine stop warning: ${e.message}")
        }
        executor.shutdown()
    }

    companion object {
        private const val TAG = "VoiceControlManager"
    }
}
