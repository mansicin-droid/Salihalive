package com.example.ui.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * NVIDIA_API_KEY tabanlı Saliha sohbet hattıyla çalışan, hızlı tepkili ve çökme korumalı
 * sesli sohbet yöneticisi.
 *
 * - TTS açılışta önceden ısıtılır; hazır olmadan gelen cümleler düşürülmez, kuyruğa alınır.
 * - Çevrimdışı (yerel) Türkçe kadın sesi önceliklidir; ağ sesinin sessizce hata vermesi engellenir.
 * - USAGE_MEDIA ses kanalı atanarak sesin her cihazda net ve yüksek duyulması sağlanır.
 */
class VoiceSessionManager(
    context: Context,
    private val onRmsChanged: (Float) -> Unit,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeakingStarted: () -> Unit = {},
    private val onSpeakingFinished: () -> Unit,
    private val onUnavailable: () -> Unit,
    private val onSoftError: () -> Unit
) {
    private val appContext: Context = context.applicationContext ?: context
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isTtsInitStarted = false
    private var isDestroyed = false
    private var shouldKeepListening = false
    private var usedFallbackVoice = false

    private var restartRunnable: Runnable? = null
    private var activeUtteranceCount = 0
    private var streamFinishedForCurrentTurn = true
    private var fillerSpeaking = false
    private val pendingSentences = mutableListOf<String>()
    private val activeUtteranceTexts = mutableMapOf<String, String>()

    init {
        ensureTtsInitialized()
    }

    fun warmUp() {
        ensureTtsInitialized()
    }

    private fun ensureTtsInitialized() {
        if (isDestroyed || isTtsInitStarted) return
        isTtsInitStarted = true
        mainHandler.post {
            if (isDestroyed) return@post
            try {
                Log.d(TAG, "Initializing TextToSpeech...")
                textToSpeech = TextToSpeech(appContext) { status ->
                    mainHandler.post {
                        if (isDestroyed) return@post
                        if (status == TextToSpeech.SUCCESS) {
                            configureTtsSafely()
                        } else {
                            Log.e(TAG, "TextToSpeech init failed with status=$status")
                            isTtsReady = false
                            flushPendingOrFinishIfIdle()
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "TextToSpeech constructor threw", t)
                isTtsReady = false
                textToSpeech = null
            }
        }
    }

    private fun configureTtsSafely() {
        val tts = textToSpeech ?: return
        try {
            // Ses çıkışını medya kanalına yönlendir (sessiz/kısık arama kanalı sorunlarını önler)
            runCatching {
                tts.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }

            val turkish = Locale.forLanguageTag("tr-TR")
            val langResult = tts.setLanguage(turkish)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "tr-TR language missing/unsupported ($langResult), falling back to default locale.")
                runCatching { tts.setLanguage(Locale.getDefault()) }
            } else {
                pickBestTurkishVoice(tts)
            }

            // Doğal, sıcak ve genç kız ses tonuyla hızlı günlük konuşma temposu
            runCatching { tts.setSpeechRate(1.10f) }
            runCatching { tts.setPitch(1.14f) }
            runCatching {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            if (isDestroyed) return@post
                            if (utteranceId?.startsWith(PREFIX_CONTENT) == true) {
                                fillerSpeaking = false
                                onSpeakingStarted()
                            }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            if (isDestroyed) return@post
                            activeUtteranceTexts.remove(utteranceId)
                            handleUtteranceEnded(utteranceId)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (isDestroyed) return@post
                            handleUtteranceError(utteranceId)
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        mainHandler.post {
                            if (isDestroyed) return@post
                            Log.e(TAG, "TTS utterance error code=$errorCode id=$utteranceId")
                            handleUtteranceError(utteranceId)
                        }
                    }
                })
            }

            isTtsReady = true
            Log.d(TAG, "TextToSpeech ready. Flushing ${pendingSentences.size} queued sentence(s).")
            flushPendingSentences()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed configuring TTS", t)
            isTtsReady = false
        }
    }

    private fun handleUtteranceError(utteranceId: String?) {
        val failedText = activeUtteranceTexts.remove(utteranceId)
        val tts = textToSpeech
        if (!usedFallbackVoice && tts != null && !failedText.isNullOrBlank()) {
            usedFallbackVoice = true
            Log.w(TAG, "Retrying failed utterance with default Turkish TTS voice.")
            runCatching {
                tts.defaultVoice?.let { tts.voice = it }
                tts.setLanguage(Locale.forLanguageTag("tr-TR"))
            }
            val retryId = "${PREFIX_CONTENT}${UUID.randomUUID()}"
            activeUtteranceTexts[retryId] = failedText
            val code = runCatching {
                tts.speak(failedText, TextToSpeech.QUEUE_FLUSH, null, retryId)
            }.getOrDefault(TextToSpeech.ERROR)
            if (code == TextToSpeech.SUCCESS) {
                return
            }
            activeUtteranceTexts.remove(retryId)
        }
        handleUtteranceEnded(utteranceId)
    }

    private fun pickBestTurkishVoice(tts: TextToSpeech) {
        val voices = try {
            tts.voices?.toList().orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
        if (voices.isEmpty()) return

        val femaleHints = listOf(
            "female", "woman", "girl", "kadın", "filiz", "yelda", "seda",
            "tmc", "efu", "f00", "-f-", "_f_"
        )
        val maleHints = listOf("male", "erkek", "cem", "kerem", "tolga", "m00", "-m-", "_m_")

        fun voiceScore(voice: Voice): Int {
            val lowerName = runCatching { voice.name.lowercase(Locale.ROOT) }.getOrDefault("")
            val featuresText = runCatching {
                voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
            }.getOrDefault("")
            val combined = "$lowerName $featuresText"

            var score = 0
            val isExplicitlyFemale = femaleHints.any { combined.contains(it) }
            val isExplicitlyMale = !isExplicitlyFemale && maleHints.any { combined.contains(it) }
            if (isExplicitlyFemale) score += 100
            if (isExplicitlyMale) score -= 100
            // Çevrimdışı/yerel seslere öncelik ver: ağ sesleri bağlantısız/yavaş ortamda sessizce başarısız olabiliyor
            val needsNetwork = runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false)
            if (!needsNetwork) score += 45
            score += runCatching { voice.quality / 50 }.getOrDefault(0)
            return score
        }

        val bestTr = try {
            voices
                .filter { runCatching { it.locale.language.equals("tr", ignoreCase = true) }.getOrDefault(false) }
                .maxByOrNull { voiceScore(it) }
        } catch (_: Throwable) {
            null
        }
        if (bestTr != null) {
            try {
                tts.voice = bestTr
                Log.d(TAG, "Selected Turkish TTS voice: ${bestTr.name} (network=${bestTr.isNetworkConnectionRequired})")
            } catch (t: Throwable) {
                Log.w(TAG, "Could not assign custom Turkish voice; keeping default.", t)
            }
        }
    }

    private fun handleUtteranceEnded(utteranceId: String?) {
        if (utteranceId?.startsWith(PREFIX_FILLER) == true) {
            fillerSpeaking = false
            if (activeUtteranceCount == 0 && streamFinishedForCurrentTurn) {
                onSpeakingFinished()
            }
            return
        }
        if (utteranceId?.startsWith(PREFIX_CONTENT) == true) {
            activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
            if (activeUtteranceCount == 0 && streamFinishedForCurrentTurn) {
                onSpeakingFinished()
            }
        }
    }

    private fun flushPendingSentences() {
        if (!isTtsReady || pendingSentences.isEmpty()) return
        val copy = pendingSentences.toList()
        pendingSentences.clear()
        copy.forEach { sentence -> speakSentenceNow(sentence) }
    }

    private fun flushPendingOrFinishIfIdle() {
        if (streamFinishedForCurrentTurn && activeUtteranceCount == 0 && !fillerSpeaking) {
            pendingSentences.clear()
            onSpeakingFinished()
        }
    }

    private fun cancelScheduledRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun ensureRecognizer(): Boolean {
        val available = try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Throwable) {
            false
        }
        if (!available) {
            Log.e(TAG, "SpeechRecognizer is not available on this device.")
            onUnavailable()
            return false
        }
        if (speechRecognizer == null) {
            speechRecognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed creating SpeechRecognizer", t)
                onUnavailable()
                return false
            }
        }
        return true
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            mainHandler.post { if (!isDestroyed) onListeningStateChanged(true) }
        }

        override fun onBeginningOfSpeech() {
            mainHandler.post { if (!isDestroyed) onListeningStateChanged(true) }
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 11f).coerceIn(0f, 1f)
            mainHandler.post { if (!isDestroyed) onRmsChanged(normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            mainHandler.post { if (!isDestroyed) onRmsChanged(0f) }
        }

        override fun onError(error: Int) {
            mainHandler.post {
                if (isDestroyed) return@post
                onRmsChanged(0f)
                onListeningStateChanged(false)
                if (!shouldKeepListening) return@post

                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_CLIENT -> scheduleRestart(200L)

                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        shouldKeepListening = false
                        onUnavailable()
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleRestart(420L)

                    else -> {
                        Log.w(TAG, "SpeechRecognizer error=$error")
                        onSoftError()
                        scheduleRestart(600L)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val text = try {
                results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
            } catch (_: Throwable) {
                ""
            }
            mainHandler.post {
                if (isDestroyed) return@post
                onRmsChanged(0f)
                onListeningStateChanged(false)
                if (text.isNotEmpty()) {
                    Log.d(TAG, "Final transcript received (${text.length} chars)")
                    shouldKeepListening = false
                    onFinalTranscript(text)
                } else if (shouldKeepListening) {
                    scheduleRestart(180L)
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = try {
                partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (partial.isNotEmpty()) {
                mainHandler.post { if (!isDestroyed) onPartialTranscript(partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun startListening() {
        if (isDestroyed) return
        ensureTtsInitialized()
        if (activeUtteranceCount == 0 && pendingSentences.isEmpty() && !fillerSpeaking) {
            stopSpeaking()
        }
        shouldKeepListening = true
        cancelScheduledRestart()
        mainHandler.post {
            if (isDestroyed || !shouldKeepListening) return@post
            if (!ensureRecognizer()) return@post

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 450L)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (t: Throwable) {
                Log.e(TAG, "startListening failed", t)
                shouldKeepListening = false
                onUnavailable()
            }
        }
    }

    fun stopListening() {
        shouldKeepListening = false
        cancelScheduledRestart()
        mainHandler.post {
            if (isDestroyed) return@post
            try {
                speechRecognizer?.cancel()
            } catch (_: Throwable) {
                // Cihaz servisi zaten kapandıysa sessizce yoksay
            }
            onRmsChanged(0f)
            onListeningStateChanged(false)
        }
    }

    fun beginReplyTurn() {
        ensureTtsInitialized()
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = false
        fillerSpeaking = false
        pendingSentences.clear()
        activeUtteranceTexts.clear()
    }

    fun speakFiller(phrase: String) {
        if (isDestroyed || phrase.isBlank() || activeUtteranceCount > 0 || pendingSentences.isNotEmpty()) return
        stopListening()
        mainHandler.post {
            if (isDestroyed || !isTtsReady || activeUtteranceCount > 0 || pendingSentences.isNotEmpty()) return@post
            fillerSpeaking = true
            val utteranceId = "${PREFIX_FILLER}${UUID.randomUUID()}"
            val result = runCatching {
                textToSpeech?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            }.getOrDefault(TextToSpeech.ERROR)
            if (result != TextToSpeech.SUCCESS) {
                fillerSpeaking = false
                Log.w(TAG, "speakFiller returned ERROR")
            }
        }
    }

    fun enqueueSentence(sentence: String) {
        if (isDestroyed || sentence.isBlank()) return
        ensureTtsInitialized()
        stopListening()
        mainHandler.post {
            if (isDestroyed) return@post
            if (!isTtsReady) {
                Log.d(TAG, "TTS not ready yet; queueing sentence (${sentence.length} chars)")
                pendingSentences.add(sentence)
                return@post
            }
            speakSentenceNow(sentence)
        }
    }

    private fun speakSentenceNow(sentence: String) {
        val tts = textToSpeech
        if (tts == null || isDestroyed) {
            flushPendingOrFinishIfIdle()
            return
        }
        activeUtteranceCount++
        val mode = if (activeUtteranceCount == 1 && !fillerSpeaking) {
            TextToSpeech.QUEUE_FLUSH
        } else {
            TextToSpeech.QUEUE_ADD
        }
        val utteranceId = "${PREFIX_CONTENT}${UUID.randomUUID()}"
        activeUtteranceTexts[utteranceId] = sentence
        val result = try {
            tts.speak(sentence, mode, null, utteranceId)
        } catch (t: Throwable) {
            Log.e(TAG, "tts.speak threw exception", t)
            TextToSpeech.ERROR
        }
        if (result == TextToSpeech.SUCCESS) {
            onSpeakingStarted()
        } else {
            Log.e(TAG, "tts.speak returned ERROR ($result)")
            activeUtteranceTexts.remove(utteranceId)
            activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
            if (streamFinishedForCurrentTurn && activeUtteranceCount == 0 && pendingSentences.isEmpty()) {
                onSpeakingFinished()
            }
        }
    }

    fun markReplyStreamComplete() {
        mainHandler.post {
            streamFinishedForCurrentTurn = true
            if (!isDestroyed && activeUtteranceCount == 0 && !fillerSpeaking && pendingSentences.isEmpty()) {
                onSpeakingFinished()
            }
        }
    }

    fun stopSpeaking() {
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = true
        fillerSpeaking = false
        pendingSentences.clear()
        activeUtteranceTexts.clear()
        mainHandler.post {
            try {
                textToSpeech?.stop()
            } catch (_: Throwable) {
                // Yoksay
            }
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        cancelScheduledRestart()
        val runnable = Runnable {
            restartRunnable = null
            if (!isDestroyed && shouldKeepListening) {
                startListening()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    fun release() {
        isDestroyed = true
        shouldKeepListening = false
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = true
        fillerSpeaking = false
        pendingSentences.clear()
        activeUtteranceTexts.clear()
        cancelScheduledRestart()
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
            // Yoksay
        }
        speechRecognizer = null
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Throwable) {
            // Yoksay
        }
        textToSpeech = null
    }

    private companion object {
        const val TAG = "SalihaVoice"
        const val PREFIX_FILLER = "filler_"
        const val PREFIX_CONTENT = "content_"
    }
}
