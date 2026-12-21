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
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * Gemini Live API (BidiGenerateContent) ile OkHttp WebSocket üzerinden gerçek zamanlı,
 * çift yönlü sesli sohbet yöneticisi.
 *
 * - Giriş: AudioRecord (16 kHz, mono, 16-bit PCM, VOICE_COMMUNICATION + AcousticEchoCanceler)
 *   → base64 `realtimeInput.audio` (`audio/pcm;rate=16000`)
 * - Çıkış: `serverContent.modelTurn.parts.inlineData`
 *   → AudioTrack (24 kHz, mono, 16-bit PCM)
 * - Açılışta bip sesi yoktur; `setupComplete` gelmeden mikrofon verisi gönderilmez.
 * - `interrupted` geldiğinde çalma anında durdurulur ve ses tamponu temizlenir.
 */
class GeminiLiveSessionManager(
    context: Context,
    private val onPhaseChanged: (VoicePhase) -> Unit,
    private val onAudioLevelChanged: (Float) -> Unit,
    private val onCaptionChanged: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val missingKeyMessage: String,
    private val audioInitErrorMessage: String,
    private val connectionErrorMessage: String
) {
    private val appContext: Context = context.applicationContext ?: context
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var audioTrack: AudioTrack? = null
    private var recordThread: Thread? = null
    private var playbackThread: Thread? = null

    private val playbackQueue = LinkedBlockingQueue<AudioChunk>()
    private val playbackEpoch = AtomicInteger(0)

    private val isActive = AtomicBoolean(false)
    private val isSetupComplete = AtomicBoolean(false)
    private val isMuted = AtomicBoolean(false)
    private val isModelSpeaking = AtomicBoolean(false)
    private val turnCompletePending = AtomicBoolean(false)
    private val sessionIdCounter = AtomicInteger(0)

    private var previousAudioMode: Int? = null
    private var previousSpeakerphoneOn: Boolean? = null
    private val captionBuffer = StringBuilder()

    private data class AudioChunk(val epoch: Int, val pcmBytes: ByteArray)

    fun start(muted: Boolean = false) {
        stopInternal(resetToIdle = false)

        val currentSessionId = sessionIdCounter.incrementAndGet()
        isActive.set(true)
        isSetupComplete.set(false)
        isMuted.set(muted)
        isModelSpeaking.set(false)
        turnCompletePending.set(false)
        playbackQueue.clear()
        playbackEpoch.incrementAndGet()
        synchronized(captionBuffer) { captionBuffer.clear() }

        val apiKey = BuildConfig.GEMINI_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == PLACEHOLDER_KEY) {
            Log.e(TAG, "GEMINI_API_KEY missing or placeholder; cannot open Gemini Live WebSocket.")
            isActive.set(false)
            postPhase(VoicePhase.ERROR)
            postError(missingKeyMessage)
            return
        }

        if (!initAudioTrack()) {
            Log.e(TAG, "AudioTrack initialization failed.")
            isActive.set(false)
            postPhase(VoicePhase.ERROR)
            postError(audioInitErrorMessage)
            return
        }

        activateCommunicationAudioMode()
        startPlaybackThread(currentSessionId)

        postPhase(VoicePhase.CONNECTING)
        postCaption("")
        postAudioLevel(0f)

        val encodedKey = runCatching { URLEncoder.encode(apiKey, "UTF-8") }.getOrDefault(apiKey)
        val wsUrl = "$WS_BASE_URL?key=$encodedKey"
        Log.d(TAG, "Connecting to Gemini Live WebSocket (model=$MODEL_NAME)...")

        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!isCurrentSession(currentSessionId)) return
                Log.d(TAG, "WebSocket opened (HTTP ${response.code}). Sending setup message...")
                sendSetupMessage(webSocket, currentSessionId)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (!isCurrentSession(currentSessionId)) return
                handleServerMessage(text, currentSessionId)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (!isCurrentSession(currentSessionId)) return
                val decoded = try {
                    bytes.utf8()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to decode binary WebSocket message", e)
                    return
                }
                handleServerMessage(decoded, currentSessionId)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "WebSocket closing: code=$code reason=$reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!isCurrentSession(currentSessionId)) return
                Log.d(TAG, "WebSocket closed: code=$code reason=$reason")
                if (code != 1000 && isActive.get()) {
                    val msg = reason.ifBlank { "$connectionErrorMessage (Kod: $code)" }
                    Log.e(TAG, "Unexpected WebSocket close: $msg")
                    failSession(msg)
                } else {
                    stopInternal(resetToIdle = true)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!isCurrentSession(currentSessionId)) return
                val httpCode = response?.code
                val detail = t.message?.takeIf { it.isNotBlank() } ?: connectionErrorMessage
                val fullMessage = if (httpCode != null) {
                    "$detail (HTTP $httpCode)"
                } else {
                    detail
                }
                Log.e(TAG, "WebSocket failure: $fullMessage", t)
                failSession(fullMessage)
            }
        })
    }

    fun setMuted(muted: Boolean) {
        isMuted.set(muted)
        if (!isActive.get() || !isSetupComplete.get()) return
        if (muted) {
            postAudioLevel(0f)
            if (!isModelSpeaking.get()) {
                postPhase(VoicePhase.MUTED)
            }
        } else if (!isModelSpeaking.get()) {
            postPhase(VoicePhase.LISTENING)
        }
    }

    /** Kullanıcı tek dokunuşla çalmayı hemen kesip dinlemeye dönebilir. */
    fun interruptPlayback() {
        clearPlaybackAndFlushTrack()
        isModelSpeaking.set(false)
        turnCompletePending.set(false)
        postAudioLevel(0f)
        if (isActive.get() && isSetupComplete.get()) {
            postPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
        }
    }

    fun stop() {
        stopInternal(resetToIdle = true)
    }

    fun release() {
        stopInternal(resetToIdle = false)
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun isCurrentSession(sessionId: Int): Boolean =
        isActive.get() && sessionIdCounter.get() == sessionId

    private fun sendSetupMessage(ws: WebSocket, sessionId: Int) {
        val setupJson = JSONObject().apply {
            put(
                "setup",
                JSONObject().apply {
                    put("model", MODEL_NAME)
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("responseModalities", JSONArray().put("AUDIO"))
                            put(
                                "speechConfig",
                                JSONObject().apply {
                                    put(
                                        "voiceConfig",
                                        JSONObject().apply {
                                            put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().apply {
                                                    put("voiceName", VOICE_NAME)
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    )
                    put(
                        "systemInstruction",
                        JSONObject().apply {
                            put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put("text", SYSTEM_INSTRUCTION)
                                )
                            )
                        }
                    )
                }
            )
        }

        val sent = try {
            ws.send(setupJson.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send setup JSON", e)
            false
        }
        if (!sent && isCurrentSession(sessionId)) {
            failSession(connectionErrorMessage)
        }
    }

    private fun handleServerMessage(rawJson: String, sessionId: Int) {
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            Log.e(TAG, "Invalid JSON received from Gemini Live", e)
            return
        }

        // Sunucu hata gövdesi
        root.optJSONObject("error")?.let { errObj ->
            val code = errObj.optInt("code", -1)
            val message = errObj.optString("message").ifBlank { connectionErrorMessage }
            val full = if (code > 0) "$message ($code)" else message
            Log.e(TAG, "Server returned error: $full")
            failSession(full)
            return
        }

        // setupComplete gelmeden ses gönderme!
        if (root.has("setupComplete")) {
            Log.d(TAG, "setupComplete received. Starting AudioRecord capture loop.")
            if (isSetupComplete.compareAndSet(false, true)) {
                val micStarted = startAudioCapture(sessionId)
                if (!micStarted) {
                    failSession(audioInitErrorMessage)
                    return
                }
                postPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
            }
            return
        }

        val serverContent = root.optJSONObject("serverContent") ?: return

        // Sözü kesme (barge-in): çalmayı durdur ve tamponu temizle
        if (serverContent.optBoolean("interrupted", false)) {
            Log.d(TAG, "Server signaled interrupted — clearing playback buffer.")
            clearPlaybackAndFlushTrack()
            isModelSpeaking.set(false)
            turnCompletePending.set(false)
            synchronized(captionBuffer) { captionBuffer.clear() }
            postAudioLevel(0f)
            if (isCurrentSession(sessionId)) {
                postPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
            }
            return
        }

        // İsteğe bağlı transkript alanları (model konuşurken alt yazı için)
        serverContent.optJSONObject("outputTranscription")
            ?.optString("text")
            ?.takeIf { it.isNotBlank() }
            ?.let { transcript ->
                val updated = synchronized(captionBuffer) {
                    captionBuffer.append(transcript)
                    captionBuffer.toString().trim()
                }
                postCaption(updated)
            }

        serverContent.optJSONObject("modelTurn")
            ?.optJSONArray("parts")
            ?.let { parts ->
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val textPart = part.optString("text")
                    if (textPart.isNotBlank()) {
                        val updated = synchronized(captionBuffer) {
                            captionBuffer.append(textPart)
                            captionBuffer.toString().trim()
                        }
                        postCaption(updated)
                    }

                    val inlineData = part.optJSONObject("inlineData") ?: continue
                    val mimeType = inlineData.optString("mimeType").lowercase()
                    val base64Audio = inlineData.optString("data")
                    if (base64Audio.isBlank()) continue
                    if (mimeType.isNotEmpty() && !mimeType.startsWith("audio/")) continue

                    val pcmBytes = try {
                        Base64.decode(base64Audio, Base64.DEFAULT)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to base64-decode inline audio chunk", e)
                        continue
                    }
                    if (pcmBytes.isEmpty()) continue

                    turnCompletePending.set(false)
                    if (isModelSpeaking.compareAndSet(false, true)) {
                        synchronized(captionBuffer) { captionBuffer.clear() }
                        postPhase(VoicePhase.SPEAKING)
                    }
                    playbackQueue.offer(AudioChunk(playbackEpoch.get(), pcmBytes))
                }
            }

        if (serverContent.optBoolean("turnComplete", false)) {
            Log.d(TAG, "turnComplete received.")
            turnCompletePending.set(true)
            if (playbackQueue.isEmpty()) {
                isModelSpeaking.set(false)
                turnCompletePending.set(false)
                postAudioLevel(0f)
                if (isCurrentSession(sessionId)) {
                    postPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioCapture(sessionId: Int): Boolean {
        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            Log.e(TAG, "Invalid AudioRecord minBufferSize: $minBuf")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, INPUT_CHUNK_BYTES * 2)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "RECORD_AUDIO permission missing when creating AudioRecord", e)
            return false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create AudioRecord", e)
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize (state=${recorder.state})")
            runCatching { recorder.release() }
            return false
        }

        // Yankı önleyici (AcousticEchoCanceler) bağla
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                val aec = AcousticEchoCanceler.create(recorder.audioSessionId)
                if (aec != null) {
                    aec.enabled = true
                    echoCanceler = aec
                    Log.d(TAG, "AcousticEchoCanceler enabled on session ${recorder.audioSessionId}.")
                }
            } else {
                Log.d(TAG, "AcousticEchoCanceler not available on this device.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not attach AcousticEchoCanceler", e)
        }

        try {
            recorder.startRecording()
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord.startRecording() failed", e)
            runCatching { echoCanceler?.release() }
            echoCanceler = null
            runCatching { recorder.release() }
            return false
        }

        audioRecord = recorder
        recordThread = thread(name = "gemini-live-mic", isDaemon = true) {
            val buffer = ByteArray(INPUT_CHUNK_BYTES)
            var lastRmsPostMs = 0L

            while (isCurrentSession(sessionId)) {
                val read = try {
                    recorder.read(buffer, 0, buffer.size)
                } catch (e: Exception) {
                    if (isCurrentSession(sessionId)) {
                        Log.e(TAG, "AudioRecord.read() error", e)
                    }
                    break
                }

                if (read <= 0) continue

                if (isMuted.get() || !isSetupComplete.get()) {
                    continue
                }

                val now = System.currentTimeMillis()
                if (!isModelSpeaking.get() && now - lastRmsPostMs >= RMS_UPDATE_INTERVAL_MS) {
                    lastRmsPostMs = now
                    postAudioLevel(computePcm16Rms(buffer, read))
                }

                val encoded = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                val payload = JSONObject().apply {
                    put(
                        "realtimeInput",
                        JSONObject().apply {
                            put(
                                "audio",
                                JSONObject().apply {
                                    put("data", encoded)
                                    put("mimeType", INPUT_MIME_TYPE)
                                }
                            )
                        }
                    )
                }.toString()

                val ws = webSocket ?: break
                try {
                    ws.send(payload)
                } catch (e: Exception) {
                    if (isCurrentSession(sessionId)) {
                        Log.e(TAG, "Failed sending realtimeInput.audio chunk", e)
                    }
                    break
                }
            }
            Log.d(TAG, "AudioRecord capture loop ended.")
        }
        return true
    }

    private fun initAudioTrack(): Boolean {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            Log.e(TAG, "Invalid AudioTrack minBufferSize: $minBuf")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, 24000)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(OUTPUT_SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        return try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                Log.e(TAG, "AudioTrack failed to initialize (state=${track.state})")
                runCatching { track.release() }
                false
            } else {
                track.play()
                audioTrack = track
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create AudioTrack", e)
            false
        }
    }

    private fun startPlaybackThread(sessionId: Int) {
        playbackThread = thread(name = "gemini-live-speaker", isDaemon = true) {
            var lastRmsPostMs = 0L
            while (isCurrentSession(sessionId)) {
                val chunk = try {
                    playbackQueue.poll(120, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    break
                }

                if (chunk == null) {
                    if (turnCompletePending.get() && playbackQueue.isEmpty() && isModelSpeaking.get()) {
                        isModelSpeaking.set(false)
                        turnCompletePending.set(false)
                        postAudioLevel(0f)
                        if (isCurrentSession(sessionId)) {
                            postPhase(if (isMuted.get()) VoicePhase.MUTED else VoicePhase.LISTENING)
                        }
                    }
                    continue
                }

                if (chunk.epoch != playbackEpoch.get()) {
                    continue
                }

                val track = audioTrack ?: continue
                val now = System.currentTimeMillis()
                if (now - lastRmsPostMs >= RMS_UPDATE_INTERVAL_MS) {
                    lastRmsPostMs = now
                    postAudioLevel(computePcm16Rms(chunk.pcmBytes, chunk.pcmBytes.size))
                }

                var offset = 0
                while (offset < chunk.pcmBytes.size &&
                    isCurrentSession(sessionId) &&
                    chunk.epoch == playbackEpoch.get()
                ) {
                    val toWrite = minOf(OUTPUT_WRITE_STEP_BYTES, chunk.pcmBytes.size - offset)
                    val written = try {
                        track.write(chunk.pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                    } catch (e: Exception) {
                        Log.e(TAG, "AudioTrack.write() error", e)
                        break
                    }
                    if (written <= 0) break
                    offset += written
                }
            }
            Log.d(TAG, "AudioTrack playback loop ended.")
        }
    }

    private fun clearPlaybackAndFlushTrack() {
        playbackEpoch.incrementAndGet()
        playbackQueue.clear()
        val track = audioTrack ?: return
        try {
            track.pause()
            track.flush()
            track.play()
        } catch (e: Exception) {
            Log.w(TAG, "AudioTrack flush warning", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun activateCommunicationAudioMode() {
        val manager = audioManager ?: return
        try {
            if (previousAudioMode == null) {
                previousAudioMode = manager.mode
            }
            if (previousSpeakerphoneOn == null) {
                previousSpeakerphoneOn = manager.isSpeakerphoneOn
            }
            manager.mode = AudioManager.MODE_IN_COMMUNICATION
            manager.isSpeakerphoneOn = true
        } catch (e: Exception) {
            Log.w(TAG, "Could not switch AudioManager to MODE_IN_COMMUNICATION", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioMode() {
        val manager = audioManager ?: return
        try {
            previousAudioMode?.let { manager.mode = it }
            previousSpeakerphoneOn?.let { manager.isSpeakerphoneOn = it }
        } catch (e: Exception) {
            Log.w(TAG, "Could not restore AudioManager audio mode", e)
        } finally {
            previousAudioMode = null
            previousSpeakerphoneOn = null
        }
    }

    private fun failSession(message: String) {
        stopInternal(resetToIdle = false)
        postAudioLevel(0f)
        postPhase(VoicePhase.ERROR)
        postError(message)
    }

    private fun stopInternal(resetToIdle: Boolean) {
        sessionIdCounter.incrementAndGet()
        isActive.set(false)
        isSetupComplete.set(false)
        isModelSpeaking.set(false)
        turnCompletePending.set(false)
        playbackEpoch.incrementAndGet()
        playbackQueue.clear()

        val ws = webSocket
        webSocket = null
        runCatching { ws?.close(1000, "Session closed") }
        runCatching { ws?.cancel() }

        val recorder = audioRecord
        audioRecord = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }

        val aec = echoCanceler
        echoCanceler = null
        runCatching { aec?.release() }

        recordThread?.interrupt()
        recordThread = null

        playbackThread?.interrupt()
        playbackThread = null

        val track = audioTrack
        audioTrack = null
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.stop() }
        runCatching { track?.release() }

        restoreAudioMode()
        postAudioLevel(0f)
        if (resetToIdle) {
            postPhase(VoicePhase.IDLE)
        }
    }

    private fun computePcm16Rms(pcmBytes: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount <= 0) return 0f
        var sumSquares = 0.0
        var i = 0
        while (i + 1 < length) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            sumSquares += sample * sample
            i += 2
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()
        return (rms * 4.2f).coerceIn(0f, 1f)
    }

    private fun postPhase(phase: VoicePhase) {
        mainHandler.post { onPhaseChanged(phase) }
    }

    private fun postAudioLevel(level: Float) {
        mainHandler.post { onAudioLevelChanged(level) }
    }

    private fun postCaption(text: String) {
        mainHandler.post { onCaptionChanged(text) }
    }

    private fun postError(message: String) {
        mainHandler.post { onError(message) }
    }

    companion object {
        const val TAG = "GeminiLiveSession"
        const val MODEL_NAME = "models/gemini-4-live"
        const val WS_BASE_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        const val VOICE_NAME = "Kore"
        const val SYSTEM_INSTRUCTION =
            "Sen samimi, doğal konuşan bir kadın asistansın. Her zaman Türkçe, kısa ve sıcak cevap ver."

        private const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"
        private const val INPUT_SAMPLE_RATE = 16_000
        private const val INPUT_CHUNK_BYTES = 3_200 // 100 ms @ 16 kHz mono 16-bit PCM
        private const val INPUT_MIME_TYPE = "audio/pcm;rate=16000"
        private const val OUTPUT_SAMPLE_RATE = 24_000
        private const val OUTPUT_WRITE_STEP_BYTES = 2_400 // 50 ms @ 24 kHz mono 16-bit PCM
        private const val RMS_UPDATE_INTERVAL_MS = 45L
    }
}
