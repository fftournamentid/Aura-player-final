package com.example.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 100% Offline sherpa-onnx Keyword Spotting (KWS) Engine.
 *
 * Uses two isolated KWS streams over the same lightweight ~5.3 MB quantized Zipformer GigaSpeech 3.3M model:
 *  1) Wake-word spotter (keywords_wake.txt -> ONLY "HEY JARVIS")
 *  2) Command spotter (keywords_commands.txt -> ONLY the 7 music commands, active ONLY during the
 *     5-second command window after "Hey Jarvis" is detected).
 *
 * Privacy & Battery:
 *  - No network calls, no cloud APIs, no audio saved to disk.
 *  - Only allocates AudioRecord while Voice Control is actively enabled.
 *  - Does NOT request AudioFocus so background music playback is never interrupted.
 */
class SherpaOfflineKwsEngine(
    private val context: Context,
    private val onWakeWordDetected: (isTestMode: Boolean) -> Unit,
    private val onCommandDetected: (command: VoiceCommand) -> Unit,
    private val onCommandWindowTimeout: () -> Unit,
    private val onWindowRemainingChanged: (remainingMs: Long) -> Unit,
    private val onError: (String) -> Unit
) {
    private val isRunning = AtomicBoolean(false)
    @Volatile
    var isTestMode: Boolean = false

    private val gate = VoiceCommandGateStateMachine(VoiceCommandGateStateMachine.DEFAULT_COMMAND_WINDOW_MS)

    private var workerThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var wakeSpotter: KeywordSpotter? = null
    private var commandSpotter: KeywordSpotter? = null
    private var wakeStream: OnlineStream? = null
    private var commandStream: OnlineStream? = null

    fun verifyModelAssets(): Result<Unit> {
        val supportedAbis = Build.SUPPORTED_ABIS.toSet()
        val hasSupportedAbi = supportedAbis.any { it in SUPPORTED_SHERPA_ABIS }
        if (!hasSupportedAbi) {
            return Result.failure(
                IllegalStateException("Unsupported device CPU architecture: ${Build.SUPPORTED_ABIS.joinToString()}")
            )
        }

        val assetManager = context.assets
        val missingFiles = REQUIRED_ASSET_FILES.filter { relPath ->
            try {
                assetManager.open("$MODEL_ASSET_DIR/$relPath").close()
                false
            } catch (_: Exception) {
                true
            }
        }
        return if (missingFiles.isEmpty()) {
            Result.success(Unit)
        } else {
            Result.failure(
                IllegalStateException("Offline voice model files missing: ${missingFiles.joinToString()}")
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun start(): Result<Unit> {
        if (isRunning.get()) return Result.success(Unit)

        val assetCheck = verifyModelAssets()
        if (assetCheck.isFailure) {
            val msg = assetCheck.exceptionOrNull()?.message ?: "Offline voice model unavailable."
            onError(msg)
            return Result.failure(IllegalStateException(msg))
        }

        return try {
            val wake = createSpotter("$MODEL_ASSET_DIR/keywords_wake.txt", defaultThreshold = 0.35f)
            val cmd = createSpotter("$MODEL_ASSET_DIR/keywords_commands.txt", defaultThreshold = 0.32f)
            val wStream = wake.createStream()
            val cStream = cmd.createStream()

            if (wStream.ptr == 0L || cStream.ptr == 0L) {
                wStream.release()
                cStream.release()
                wake.release()
                cmd.release()
                val msg = "Failed to initialize offline keyword stream."
                onError(msg)
                return Result.failure(IllegalStateException(msg))
            }

            val recorder = createAudioRecord()
            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                wStream.release()
                cStream.release()
                wake.release()
                cmd.release()
                val msg = "Microphone is unavailable or currently in use by another app."
                onError(msg)
                return Result.failure(IllegalStateException(msg))
            }

            wakeSpotter = wake
            commandSpotter = cmd
            wakeStream = wStream
            commandStream = cStream
            audioRecord = recorder
            gate.reset()

            isRunning.set(true)
            recorder.startRecording()

            workerThread = Thread({ runRecognitionLoop() }, "AuraOfflineKwsThread").apply {
                priority = Thread.NORM_PRIORITY
                start()
            }
            Result.success(Unit)
        } catch (ule: UnsatisfiedLinkError) {
            Log.e(TAG, "Native sherpa-onnx library failed to load", ule)
            releaseAllResources()
            val msg = "Offline speech engine is not supported on this device architecture."
            onError(msg)
            Result.failure(ule)
        } catch (se: SecurityException) {
            Log.e(TAG, "Microphone permission denied during start", se)
            releaseAllResources()
            val msg = "Microphone permission is required for Hey Jarvis Voice Control."
            onError(msg)
            Result.failure(se)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start offline KWS engine: ${t.message}", t)
            releaseAllResources()
            val msg = t.message ?: "Unable to start offline Voice Control."
            onError(msg)
            Result.failure(t)
        }
    }

    fun stop() {
        isRunning.set(false)
        try {
            audioRecord?.stop()
        } catch (_: Exception) {}
        try {
            workerThread?.join(600L)
        } catch (_: InterruptedException) {}
        workerThread = null
        releaseAllResources()
        gate.reset()
    }

    private fun createSpotter(keywordsAssetPath: String, defaultThreshold: Float): KeywordSpotter {
        val modelConfig = OnlineModelConfig(
            transducer = OnlineTransducerModelConfig(
                encoder = "$MODEL_ASSET_DIR/$ENCODER_FILE",
                decoder = "$MODEL_ASSET_DIR/$DECODER_FILE",
                joiner = "$MODEL_ASSET_DIR/$JOINER_FILE"
            ),
            tokens = "$MODEL_ASSET_DIR/$TOKENS_FILE",
            numThreads = 2,
            debug = false,
            provider = "cpu",
            modelType = "zipformer2",
            modelingUnit = "bpe",
            bpeVocab = "$MODEL_ASSET_DIR/$BPE_MODEL_FILE"
        )
        val config = KeywordSpotterConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE_HZ, featureDim = 80),
            modelConfig = modelConfig,
            maxActivePaths = 4,
            keywordsFile = keywordsAssetPath,
            keywordsScore = 1.5f,
            keywordsThreshold = defaultThreshold,
            numTrailingBlanks = 2
        )
        return KeywordSpotter(assetManager = context.assets, config = config)
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(): AudioRecord? {
        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes == AudioRecord.ERROR || minBufBytes == AudioRecord.ERROR_BAD_VALUE) {
            return null
        }
        val bufferSize = maxOf(minBufBytes * 2, CHUNK_SAMPLES * 2 * 4)

        // Prefer VOICE_RECOGNITION (low-latency, hardware AEC/AGC where supported, does not duck music)
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            try {
                val rec = AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    return rec
                }
                rec.release()
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord source $source unavailable: ${e.message}")
            }
        }
        return null
    }

    private fun runRecognitionLoop() {
        val pcmShort = ShortArray(CHUNK_SAMPLES)
        val pcmFloat = FloatArray(CHUNK_SAMPLES)
        // Small in-RAM 200ms rolling tail buffer so continuous "Hey Jarvis, Next" isn't clipped
        val tailRing = FloatArray(TAIL_RING_SAMPLES)
        var tailPos = 0
        var tailFilled = false
        var consecutiveReadErrors = 0
        var consecutiveSilentChunks = 0
        var lastWindowNotifyMs = 0L

        while (isRunning.get()) {
            val rec = audioRecord ?: break
            val read = try {
                rec.read(pcmShort, 0, pcmShort.size)
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord read exception: ${e.message}")
                -1
            }

            if (read <= 0) {
                if (read == AudioRecord.ERROR_INVALID_OPERATION ||
                    read == AudioRecord.ERROR_DEAD_OBJECT ||
                    read == AudioRecord.ERROR_BAD_VALUE
                ) {
                    consecutiveReadErrors++
                    if (consecutiveReadErrors >= 5) {
                        isRunning.set(false)
                        onError("Microphone stream was interrupted by another app or system policy.")
                        break
                    }
                }
                try {
                    Thread.sleep(40)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }
            consecutiveReadErrors = 0

            for (i in 0 until read) {
                val sample = pcmShort[i] / 32768.0f
                pcmFloat[i] = sample
                tailRing[tailPos] = sample
                tailPos++
                if (tailPos >= tailRing.size) {
                    tailPos = 0
                    tailFilled = true
                }
            }

            val samples = if (read == pcmFloat.size) pcmFloat else pcmFloat.copyOf(read)
            val nowMs = SystemClock.elapsedRealtime()

            // Lightweight RMS energy check for battery-friendly background listening
            var sumSq = 0.0
            for (i in 0 until read) {
                val s = pcmFloat[i].toDouble()
                sumSq += s * s
            }
            val rms = kotlin.math.sqrt(sumSq / read.coerceAtLeast(1))

            // Check command window expiration
            if (gate.onTick(nowMs) is GateDecision.CommandWindowExpired) {
                resetCommandStream()
                resetWakeStream()
                onWindowRemainingChanged(0L)
                onCommandWindowTimeout()
            }

            when (gate.stage) {
                VoiceCommandGateStateMachine.Stage.AWAITING_WAKE_WORD -> {
                    if (rms < SILENCE_RMS_THRESHOLD) {
                        consecutiveSilentChunks++
                        if (consecutiveSilentChunks == SILENCE_RESET_CHUNKS) {
                            resetWakeStream()
                        }
                        if (consecutiveSilentChunks > SILENCE_RESET_CHUNKS) {
                            continue
                        }
                    } else {
                        consecutiveSilentChunks = 0
                    }

                    val spotter = wakeSpotter ?: break
                    val stream = wakeStream ?: break
                    stream.acceptWaveform(samples, SAMPLE_RATE_HZ)
                    while (spotter.isReady(stream)) {
                        spotter.decode(stream)
                    }
                    val result = spotter.getResult(stream)
                    if (result.keyword.isNotEmpty()) {
                        spotter.reset(stream)
                        val decision = gate.onKeywordSpotted(
                            rawKeyword = result.keyword,
                            nowMs = nowMs,
                            isTestMode = isTestMode
                        )
                        if (decision is GateDecision.WakeWordActivated) {
                            if (!decision.isTestMode) {
                                resetCommandStream()
                                // Replay tiny 200ms tail so fast "Hey Jarvis, Next" works without pause
                                val tail = extractTailSamples(tailRing, tailPos, tailFilled)
                                if (tail.isNotEmpty()) {
                                    commandStream?.acceptWaveform(tail, SAMPLE_RATE_HZ)
                                }
                                lastWindowNotifyMs = nowMs
                                onWindowRemainingChanged(gate.remainingWindowMs(nowMs))
                            }
                            onWakeWordDetected(decision.isTestMode)
                        }
                    }
                }

                VoiceCommandGateStateMachine.Stage.AWAITING_COMMAND -> {
                    if (nowMs - lastWindowNotifyMs >= 250L) {
                        lastWindowNotifyMs = nowMs
                        onWindowRemainingChanged(gate.remainingWindowMs(nowMs))
                    }
                    val spotter = commandSpotter ?: break
                    val stream = commandStream ?: break
                    stream.acceptWaveform(samples, SAMPLE_RATE_HZ)
                    while (spotter.isReady(stream)) {
                        spotter.decode(stream)
                    }
                    val result = spotter.getResult(stream)
                    if (result.keyword.isNotEmpty()) {
                        spotter.reset(stream)
                        val decision = gate.onKeywordSpotted(
                            rawKeyword = result.keyword,
                            nowMs = nowMs,
                            isTestMode = isTestMode
                        )
                        if (decision is GateDecision.ExecuteCommand) {
                            resetWakeStream()
                            onWindowRemainingChanged(0L)
                            onCommandDetected(decision.command)
                        }
                    }
                }
            }
        }
    }

    private fun extractTailSamples(ring: FloatArray, pos: Int, filled: Boolean): FloatArray {
        return if (!filled) {
            if (pos == 0) FloatArray(0) else ring.copyOfRange(0, pos)
        } else {
            val out = FloatArray(ring.size)
            val firstLen = ring.size - pos
            System.arraycopy(ring, pos, out, 0, firstLen)
            System.arraycopy(ring, 0, out, firstLen, pos)
            out
        }
    }

    private fun resetWakeStream() {
        val spotter = wakeSpotter ?: return
        val stream = wakeStream ?: return
        try {
            spotter.reset(stream)
        } catch (_: Exception) {}
    }

    private fun resetCommandStream() {
        val spotter = commandSpotter ?: return
        val stream = commandStream ?: return
        try {
            spotter.reset(stream)
        } catch (_: Exception) {}
    }

    private fun releaseAllResources() {
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null

        try { wakeStream?.release() } catch (_: Exception) {}
        wakeStream = null

        try { commandStream?.release() } catch (_: Exception) {}
        commandStream = null

        try { wakeSpotter?.release() } catch (_: Exception) {}
        wakeSpotter = null

        try { commandSpotter?.release() } catch (_: Exception) {}
        commandSpotter = null
    }

    companion object {
        private const val TAG = "SherpaOfflineKwsEngine"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val CHUNK_SAMPLES = 1_600 // 100ms chunks
        private const val TAIL_RING_SAMPLES = 3_200 // 200ms in-RAM rolling tail (12.8 KB)
        private const val SILENCE_RMS_THRESHOLD = 0.0025
        private const val SILENCE_RESET_CHUNKS = 15 // ~1.5s continuous silence -> idle CPU gating
        private const val SILENCE_RMS_THRESHOLD = 0.0025
        private const val SILENCE_RESET_CHUNKS = 15 // ~1.5s continuous silence -> idle CPU gating

        const val MODEL_ASSET_DIR = "sherpa-onnx-kws"
        const val ENCODER_FILE = "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
        const val DECODER_FILE = "decoder-epoch-12-avg-2-chunk-16-left-64.onnx"
        const val JOINER_FILE = "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
        const val TOKENS_FILE = "tokens.txt"
        const val BPE_MODEL_FILE = "bpe.model"

        val REQUIRED_ASSET_FILES = listOf(
            ENCODER_FILE,
            DECODER_FILE,
            JOINER_FILE,
            TOKENS_FILE,
            BPE_MODEL_FILE,
            "keywords_wake.txt",
            "keywords_commands.txt"
        )

        val SUPPORTED_SHERPA_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    }
}
