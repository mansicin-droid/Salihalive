package com.example.ui.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.example.core.assistant.SalihaAssistantTools
import com.example.core.assistant.SalihaToolExecutor
import com.example.core.firebase.ensureFirebaseInitialized
import com.example.core.firebase.buildAppCheckErrorHint
import com.example.domain.model.AssistantCharacter
import com.example.domain.model.ServerConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

private const val TAG = "GeminiLiveVoice"
private const val LIVE_MODEL_NAME = "gemini-4-live"
private const val INPUT_SAMPLE_RATE = 16_000
private const val OUTPUT_SAMPLE_RATE = 24_000
private const val CHUNK_BYTES = 1_280 // ~40 ms @ 16 kHz, 16-bit mono PCM

/**
 * Firebase AI Logic (anahtarsız, App Check korumalı) üzerinden gerçek zamanlı Gemini Live
 * sesli sohbet yöneticisi. Seçilen karaktere göre Saliha ("Kore") veya Yusuf ("Puck") sesiyle konuşur;
 * SpeechRecognizer veya TextToSpeech kullanmaz ve açılışta bip sesi çıkarmaz.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceManager(
    context: Context,
    private val toolExecutor: SalihaToolExecutor? = null,
    initialCharacter: AssistantCharacter = AssistantCharacter.SALIHA,
    private val onPhaseChanged: (VoicePhase) -> Unit,
    private val onAudioLevelChanged: (Float) -> Unit,
    private val onUserTranscript: (String) -> Unit,
    private val onAssistantTranscript: (String) -> Unit,
    private val onAssistantAction: (String) -> Unit = {},
    private val onError: (String) -> Unit
) {
    @Volatile
    private var activeCharacter: AssistantCharacter = initialCharacter

    fun setCharacter(character: AssistantCharacter) {
        activeCharacter = character
    }
    private val appContext = context.applicationContext ?: context
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionJob: Job? = null
    private var recordJob: Job? = null
    private var receiveJob: Job? = null

    private var liveSession: LiveSession? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    private val sessionRunning = AtomicBoolean(false)
    private val isMuted = AtomicBoolean(false)
    private val isAssistantSpeaking = AtomicBoolean(false)

    private val userTranscriptBuffer = StringBuilder()
    private val assistantTranscriptBuffer = StringBuilder()
    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null

    private fun createLiveModel(
        character: AssistantCharacter,
        modelName: String,
        includeTranscriptions: Boolean,
        includeSpeechConfig: Boolean,
        includeTools: Boolean
    ) = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
        modelName = modelName,
        generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            if (includeSpeechConfig) {
                speechConfig = SpeechConfig(voice = Voice(character.voiceName))
            }
            if (includeTranscriptions) {
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            }
        },
        tools = if (includeTools && toolExecutor != null) SalihaAssistantTools.toolList else null,
        systemInstruction = content {
            text(
                SalihaAssistantTools.buildDynamicPersonaPrompt(
                    basePrompt = ServerConfig.livePromptFor(character),
                    isLiveVoice = true
                )
            )
        }
    )

    private data class ConnectAttempt(
        val modelName: String,
        val withTranscriptions: Boolean,
        val withSpeech: Boolean,
        val withTools: Boolean,
        val label: String
    )

    private suspend fun connectWithFallback(): LiveSession {
        val charSnapshot = activeCharacter
        val vName = charSnapshot.voiceName
        val attempts = buildList {
            if (toolExecutor != null) {
                add(ConnectAttempt(LIVE_MODEL_NAME, true, true, true, "4-live+$vName+transcriptions+tools"))
            }
            add(ConnectAttempt(LIVE_MODEL_NAME, true, true, false, "4-live+$vName+transcriptions"))
            add(ConnectAttempt(LIVE_MODEL_NAME, false, true, false, "4-live+$vName"))
            add(ConnectAttempt("gemini-3.8-live", true, true, false, "3.8-live+$vName+transcriptions"))
            add(ConnectAttempt("gemini-3.8-live", false, false, false, "3.8-live minimal"))
        }
        var lastError: Exception? = null
        for (attempt in attempts) {
            if (!sessionRunning.get()) throw CancellationException("Session stopped")
            try {
                Log.d(TAG, "Connecting to Gemini Live (${charSnapshot.displayName}, ${attempt.modelName}, ${attempt.label})…")
                return createLiveModel(
                    character = charSnapshot,
                    modelName = attempt.modelName,
                    includeTranscriptions = attempt.withTranscriptions,
                    includeSpeechConfig = attempt.withSpeech,
                    includeTools = attempt.withTools
                ).connect()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                val msg = buildString {
                    append(e.javaClass.simpleName)
                    append(": ")
                    append(e.message.orEmpty())
                    e.cause?.let { cause ->
                        append(" | cause=")
                        append(cause.javaClass.simpleName)
                        append(": ")
                        append(cause.message.orEmpty())
                    }
                }
                Log.w(TAG, "Gemini Live connect attempt (${attempt.label}) failed: $msg", e)
                val lower = msg.lowercase()
                if ("app check" in lower || "401" in lower || "403" in lower || "unauthorized" in lower) {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Gemini Live bağlantısı kurulamadı.")
    }

    fun startSession() {
        stopSession()
        sessionRunning.set(true)
        isMuted.set(false)
        isAssistantSpeaking.set(false)
        userTranscriptBuffer.clear()
        assistantTranscriptBuffer.clear()

        emitPhase(VoicePhase.CONNECTING)
        emitAudioLevel(0.18f)

        sessionJob = scope.launch {
            try {
                configureAudioModeForVoice()
                val track = createAudioTrack()
                audioTrack = track
                track.play()

                if (!ensureFirebaseInitialized(appContext)) {
                    sessionRunning.set(false)
                    emitError(
                        "Bu APK içinde Firebase yapılandırması (app/google-services.json) eksik. " +
                            "GitHub deposuna app/google-services.json dosyasını ekleyip yeniden derleyin."
                    )
                    cleanupAudioOnly()
                    return@launch
                }

                val session = connectWithFallback()
                if (!sessionRunning.get()) {
                    runCatching { session.close() }
                    return@launch
                }
                liveSession = session

                emitPhase(VoicePhase.LISTENING)
                emitAudioLevel(0.08f)

                startReceiveLoop(session)
                kotlinx.coroutines.delay(200L)
                if (sessionRunning.get()) {
                    startRecordingLoop(session)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Log.e(TAG, "RECORD_AUDIO permission missing", e)
                sessionRunning.set(false)
                emitPhase(VoicePhase.PERMISSION_DENIED)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Gemini Live session", e)
                if (sessionRunning.get()) {
                    sessionRunning.set(false)
                    emitError(formatReadableLiveError(e))
                }
                cleanupAudioOnly()
            }
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted.set(muted)
        if (!sessionRunning.get()) return
        if (muted) {
            emitAudioLevel(0.04f)
            if (!isAssistantSpeaking.get()) {
                emitPhase(VoicePhase.MUTED)
            }
        } else {
            emitPhase(if (isAssistantSpeaking.get()) VoicePhase.SPEAKING else VoicePhase.LISTENING)
        }
    }

    /** Kullanıcının Saliha konuşurken sözünü anında kesmesini sağlar. */
    fun interrupt() {
        flushAudioTrack()
        isAssistantSpeaking.set(false)
        assistantTranscriptBuffer.clear()
        if (sessionRunning.get()) {
            emitPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
            emitAudioLevel(0.08f)
        }
    }

    fun stopSession() {
        sessionRunning.set(false)
        isAssistantSpeaking.set(false)

        recordJob?.cancel()
        recordJob = null
        receiveJob?.cancel()
        receiveJob = null
        sessionJob?.cancel()
        sessionJob = null

        val sessionToClose = liveSession
        liveSession = null
        if (sessionToClose != null) {
            scope.launch {
                runCatching { sessionToClose.stopReceiving() }
                runCatching { sessionToClose.close() }
            }
        }

        cleanupAudioOnly()
        restoreAudioMode()
        emitAudioLevel(0f)
    }

    fun release() {
        stopSession()
        scope.cancel()
    }

    private fun startReceiveLoop(session: LiveSession) {
        receiveJob = scope.launch {
            try {
                session.receive().collect { message ->
                    if (!sessionRunning.get()) return@collect

                    when (message) {
                        is LiveServerContent -> {
                            if (message.interrupted) {
                                Log.d(TAG, "Gemini Live interrupted by user")
                                flushAudioTrack()
                                isAssistantSpeaking.set(false)
                                assistantTranscriptBuffer.clear()
                                if (!isMuted.get()) {
                                    emitPhase(VoicePhase.LISTENING)
                                }
                            }

                            message.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { chunk ->
                                if (isAssistantSpeaking.get()) {
                                    isAssistantSpeaking.set(false)
                                }
                                userTranscriptBuffer.append(chunk)
                                emitUserTranscript(userTranscriptBuffer.toString().trim())
                            }

                            message.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { chunk ->
                                assistantTranscriptBuffer.append(chunk)
                                emitAssistantTranscript(assistantTranscriptBuffer.toString().trim())
                            }

                            val parts = message.content?.parts.orEmpty()
                            for (part in parts) {
                                val inlinePart = part as? InlineDataPart ?: continue
                                val bytes = inlinePart.inlineData
                                if (bytes.isNotEmpty() &&
                                    inlinePart.mimeType.startsWith("audio/", ignoreCase = true)
                                ) {
                                    if (!isAssistantSpeaking.getAndSet(true)) {
                                        userTranscriptBuffer.clear()
                                        emitPhase(VoicePhase.SPEAKING)
                                    }
                                    playAudioChunk(bytes)
                                    emitAudioLevel(computeRms(bytes).coerceIn(0.22f, 0.96f))
                                }
                            }

                            if (message.turnComplete) {
                                isAssistantSpeaking.set(false)
                                userTranscriptBuffer.clear()
                                assistantTranscriptBuffer.clear()
                                if (sessionRunning.get()) {
                                    emitPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
                                    emitAudioLevel(0.08f)
                                }
                            }
                        }

                        is LiveServerToolCall -> {
                            val executor = toolExecutor
                            val calls = message.functionCalls
                            if (executor != null && calls.isNotEmpty()) {
                                Log.d(TAG, "Received ${calls.size} Live tool call(s)")
                                val responses = calls.map { call ->
                                    val result = runCatching {
                                        executor.execute(call.name, call.args)
                                    }.getOrElse { err ->
                                        Log.e(TAG, "Tool execution failed for ${call.name}", err)
                                        com.example.core.assistant.ToolExecutionResult(
                                            response = kotlinx.serialization.json.buildJsonObject {
                                                put("ok", kotlinx.serialization.json.JsonPrimitive(false))
                                                put("error", kotlinx.serialization.json.JsonPrimitive(err.localizedMessage ?: "Hata oluştu"))
                                            }
                                        )
                                    }
                                    result.userBannerMessage?.let { banner ->
                                        emitAssistantAction(banner)
                                    }
                                    FunctionResponsePart(
                                        name = call.name,
                                        response = result.response,
                                        id = call.id
                                    )
                                }
                                runCatching {
                                    session.sendFunctionResponse(responses)
                                }.onFailure { err ->
                                    Log.e(TAG, "Failed sending Live function response", err)
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live receive loop failed", e)
                if (sessionRunning.get()) {
                    sessionRunning.set(false)
                    emitError(formatReadableLiveError(e))
                    cleanupAudioOnly()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRecordingLoop(session: LiveSession) {
        recordJob = scope.launch {
            val minBuffer = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                Log.e(TAG, "Invalid AudioRecord buffer size: $minBuffer")
                emitError("Mikrofon başlatılamadı.")
                return@launch
            }
            val bufferSize = maxOf(minBuffer * 2, CHUNK_BYTES * 4)
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                Log.e(TAG, "AudioRecord failed to initialize")
                emitError("Mikrofon erişimi başlatılamadı.")
                return@launch
            }
            audioRecord = recorder
            attachAudioEffects(recorder.audioSessionId)

            val pcmBuffer = ByteArray(CHUNK_BYTES)
            try {
                recorder.startRecording()
                while (coroutineContext.isActive && sessionRunning.get()) {
                    val read = recorder.read(pcmBuffer, 0, pcmBuffer.size)
                    if (read > 0) {
                        if (!isMuted.get()) {
                            val chunk = pcmBuffer.copyOf(read)
                            if (!isAssistantSpeaking.get()) {
                                emitAudioLevel(computeRms(chunk))
                            }
                            session.sendAudioRealtime(
                                InlineData(
                                    data = chunk,
                                    mimeType = "audio/pcm;rate=$INPUT_SAMPLE_RATE"
                                )
                            )
                        }
                    } else if (read < 0) {
                        Log.w(TAG, "AudioRecord read error: $read")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live recording loop failed", e)
                if (sessionRunning.get()) {
                    emitError(e.localizedMessage ?: "Mikrofon akışı kesildi.")
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    private fun createAudioTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(OUTPUT_SAMPLE_RATE)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(OUTPUT_SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuffer * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun playAudioChunk(bytes: ByteArray) {
        val track = audioTrack ?: return
        runCatching {
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(bytes, 0, bytes.size)
        }.onFailure { e ->
            Log.w(TAG, "Failed writing PCM chunk to AudioTrack", e)
        }
    }

    private fun flushAudioTrack() {
        val track = audioTrack ?: return
        runCatching {
            track.pause()
            track.flush()
            track.play()
        }.onFailure { e ->
            Log.w(TAG, "Failed flushing AudioTrack", e)
        }
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(audioSessionId)?.apply { enabled = true }
            }.getOrNull()
            Log.d(TAG, "AcousticEchoCanceler attached: ${echoCanceler?.enabled == true}")
        }
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
    }

    private fun configureAudioModeForVoice() {
        val manager = audioManager ?: return
        runCatching {
            if (previousAudioMode == null) previousAudioMode = manager.mode
            @Suppress("DEPRECATION")
            if (previousSpeakerphone == null) previousSpeakerphone = manager.isSpeakerphoneOn
            manager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            manager.isSpeakerphoneOn = true
        }.onFailure { e ->
            Log.w(TAG, "Failed configuring audio mode", e)
        }
    }

    private fun restoreAudioMode() {
        val manager = audioManager ?: return
        runCatching {
            previousAudioMode?.let { manager.mode = it }
            @Suppress("DEPRECATION")
            previousSpeakerphone?.let { manager.isSpeakerphoneOn = it }
            previousAudioMode = null
            previousSpeakerphone = null
        }.onFailure { e ->
            Log.w(TAG, "Failed restoring audio mode", e)
        }
    }

    private fun cleanupAudioOnly() {
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null

        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        runCatching { audioTrack?.pause() }
        runCatching { audioTrack?.flush() }
        runCatching { audioTrack?.release() }
        audioTrack = null
    }

    private fun computeRms(pcm16: ByteArray): Float {
        if (pcm16.size < 2) return 0f
        val sampleCount = pcm16.size / 2
        val buffer = ByteBuffer.wrap(pcm16).order(ByteOrder.LITTLE_ENDIAN)
        var sumSquares = 0.0
        repeat(sampleCount) {
            val sample = buffer.short.toDouble() / 32768.0
            sumSquares += sample * sample
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()
        return (rms * 4.5f).coerceIn(0.04f, 1f)
    }

    private fun emitPhase(phase: VoicePhase) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) { onPhaseChanged(phase) }
        }
    }

    private fun emitAudioLevel(level: Float) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) { onAudioLevelChanged(level) }
        }
    }

    private fun emitUserTranscript(text: String) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) { onUserTranscript(text) }
        }
    }

    private fun emitAssistantTranscript(text: String) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) { onAssistantTranscript(text) }
        }
    }

    private fun emitAssistantAction(banner: String) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) { onAssistantAction(banner) }
        }
    }

    private fun formatReadableLiveError(e: Exception): String {
        val raw = buildString {
            append(e.localizedMessage ?: e.message.orEmpty())
            e.cause?.message?.takeIf { it.isNotBlank() }?.let { causeMsg ->
                if (!contains(causeMsg)) {
                    if (isNotBlank()) append(" — ")
                    append(causeMsg)
                }
            }
        }.ifBlank { e.javaClass.simpleName }
        val lower = raw.lowercase()
        val hint = buildAppCheckErrorHint(appContext)
        return when {
            "channel was closed by the server" in lower ->
                "Sunucu ses bağlantısını kapattı ($raw).$hint"
            "app check" in lower || "403" in lower ->
                "App Check doğrulaması reddedildi ($raw).$hint"
            else -> raw
        }
    }

    private fun emitError(message: String) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) {
                onError(message)
                onPhaseChanged(VoicePhase.ERROR)
            }
        }
    }
}
