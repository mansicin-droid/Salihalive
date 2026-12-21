package com.example.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.UUID

/**
 * Android SpeechRecognizer ve TextToSpeech ile Saliha Live tarzı, çökme korumalı,
 * cümle cümle akan (streaming TTS) sürekli dinlemeli sesli sohbet yöneticisi.
 */
class VoiceSessionManager(
    private val context: Context,
    private val onRmsChanged: (Float) -> Unit,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeakingStarted: () -> Unit = {},
    private val onSpeakingFinished: () -> Unit,
    private val onUnavailable: () -> Unit,
    private val onSoftError: () -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isTtsInitStarted = false
    private var isDestroyed = false
    private var shouldKeepListening = false

    private var restartRunnable: Runnable? = null
    private var activeUtteranceCount = 0
    private var streamFinishedForCurrentTurn = true
    private var fillerSpeaking = false

    private fun ensureTtsInitialized() {
        if (isDestroyed || isTtsInitStarted) return
        isTtsInitStarted = true
        mainHandler.post {
            if (isDestroyed) return@post
            try {
                textToSpeech = TextToSpeech(appContext) { status ->
                    mainHandler.post {
                        if (isDestroyed) return@post
                        if (status == TextToSpeech.SUCCESS) {
                            configureTtsSafely()
                        } else {
                            isTtsReady = false
                        }
                    }
                }
            } catch (_: Throwable) {
                isTtsReady = false
                textToSpeech = null
            }
        }
    }

    private fun configureTtsSafely() {
        val tts = textToSpeech ?: return
        try {
            val turkish = Locale.forLanguageTag("tr-TR")
            val result = tts.setLanguage(turkish)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { tts.setLanguage(Locale.getDefault()) }
            } else {
                pickBestTurkishVoice(tts)
            }
            // Doğal, sıcak ve genç kız ses tonuyla günlük konuşma temposu
            runCatching { tts.setSpeechRate(1.06f) }
            runCatching { tts.setPitch(1.16f) }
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
                            handleUtteranceEnded(utteranceId)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (isDestroyed) return@post
                            handleUtteranceEnded(utteranceId)
                        }
                    }
                })
            }
            isTtsReady = true
        } catch (_: Throwable) {
            isTtsReady = false
        }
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
            val lowerName = try {
                voice.name.lowercase(Locale.ROOT)
            } catch (_: Throwable) {
                ""
            }
            val featuresText = try {
                voice.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
            } catch (_: Throwable) {
                ""
            }
            val combined = "$lowerName $featuresText"

            var score = 0
            val isExplicitlyFemale = femaleHints.any { combined.contains(it) }
            val isExplicitlyMale = !isExplicitlyFemale && maleHints.any { combined.contains(it) }
            if (isExplicitlyFemale) score += 100
            if (isExplicitlyMale) score -= 100
            if (runCatching { voice.isNetworkConnectionRequired }.getOrDefault(false)) score += 10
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
            } catch (_: Throwable) {
                // Bazı cihazlarda özel ses atanamadığında varsayılan Türkçe ses ile devam et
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
            onUnavailable()
            return false
        }
        if (speechRecognizer == null) {
            speechRecognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(createListener())
                }
            } catch (_: Throwable) {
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
                    SpeechRecognizer.ERROR_CLIENT -> scheduleRestart(240L)

                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        shouldKeepListening = false
                        onUnavailable()
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleRestart(480L)

                    else -> {
                        onSoftError()
                        scheduleRestart(680L)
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
                    shouldKeepListening = false
                    onFinalTranscript(text)
                } else if (shouldKeepListening) {
                    scheduleRestart(220L)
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
        stopSpeaking()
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
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 650L)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (_: Throwable) {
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

    /** Yeni bir sesli yanıt turu başlatır; cümle cümle okunacak içerik için sayaçları sıfırlar. */
    fun beginReplyTurn() {
        ensureTtsInitialized()
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = false
        fillerSpeaking = false
    }

    /** Model henüz ilk cümleyi üretirken kısa ve doğal bir düşünme tepkisi okur. */
    fun speakFiller(phrase: String) {
        if (isDestroyed || phrase.isBlank() || activeUtteranceCount > 0) return
        stopListening()
        mainHandler.post {
            if (isDestroyed || !isTtsReady || activeUtteranceCount > 0) return@post
            fillerSpeaking = true
            val utteranceId = "${PREFIX_FILLER}${UUID.randomUUID()}"
            try {
                textToSpeech?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } catch (_: Throwable) {
                fillerSpeaking = false
            }
        }
    }

    /** Akan yanıttan gelen her tamamlanmış cümleyi kesintisiz kuyruğa (QUEUE_ADD) ekler. */
    fun enqueueSentence(sentence: String) {
        if (isDestroyed || sentence.isBlank()) return
        ensureTtsInitialized()
        stopListening()
        mainHandler.post {
            if (isDestroyed) return@post
            if (!isTtsReady) {
                if (streamFinishedForCurrentTurn && activeUtteranceCount == 0) {
                    onSpeakingFinished()
                }
                return@post
            }
            activeUtteranceCount++
            val mode = if (activeUtteranceCount == 1 && !fillerSpeaking) {
                TextToSpeech.QUEUE_FLUSH
            } else {
                TextToSpeech.QUEUE_ADD
            }
            val utteranceId = "${PREFIX_CONTENT}${UUID.randomUUID()}"
            try {
                textToSpeech?.speak(sentence, mode, null, utteranceId)
            } catch (_: Throwable) {
                activeUtteranceCount = (activeUtteranceCount - 1).coerceAtLeast(0)
                if (streamFinishedForCurrentTurn && activeUtteranceCount == 0) {
                    onSpeakingFinished()
                }
            }
        }
    }

    /** Stream tamamlandığında çağrılır; kuyruktaki tüm cümleler bitince otomatik dinlemeye döner. */
    fun markReplyStreamComplete() {
        mainHandler.post {
            streamFinishedForCurrentTurn = true
            if (!isDestroyed && activeUtteranceCount == 0 && !fillerSpeaking) {
                onSpeakingFinished()
            }
        }
    }

    fun speak(text: String) {
        beginReplyTurn()
        enqueueSentence(text)
        markReplyStreamComplete()
    }

    fun stopSpeaking() {
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = true
        fillerSpeaking = false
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
        const val PREFIX_FILLER = "filler_"
        const val PREFIX_CONTENT = "content_"
    }
}
