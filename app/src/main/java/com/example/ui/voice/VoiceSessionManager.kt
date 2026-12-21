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
 * Android SpeechRecognizer ve TextToSpeech ile Gemini Live tarzı, ultra akıcı,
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
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isDestroyed = false
    private var shouldKeepListening = false

    private var activeUtteranceCount = 0
    private var streamFinishedForCurrentTurn = true
    private var fillerSpeaking = false

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (isDestroyed) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val turkish = Locale.forLanguageTag("tr-TR")
                val result = textToSpeech?.setLanguage(turkish)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    textToSpeech?.setLanguage(Locale.getDefault())
                } else {
                    pickBestTurkishVoice(textToSpeech)
                }
                // Doğal, sıcak ve genç kız ses tonuyla günlük konuşma temposu
                textToSpeech?.setSpeechRate(1.06f)
                textToSpeech?.setPitch(1.16f)
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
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
                isTtsReady = true
            }
        }
    }

    private fun pickBestTurkishVoice(tts: TextToSpeech?) {
        val voices = runCatching { tts?.voices }.getOrNull().orEmpty()
        val femaleHints = listOf("female", "woman", "girl", "kadın", "filiz", "yelda", "seda", "tmc", "efu", "f00", "-f-", "_f_")
        val maleHints = listOf("male", "erkek", "cem", "kerem", "tolga", "m00", "-m-", "_m_")

        fun voiceScore(voice: Voice): Int {
            val lowerName = voice.name.lowercase(Locale.ROOT)
            val featuresText = voice.features.orEmpty().joinToString(" ").lowercase(Locale.ROOT)
            val combined = "$lowerName $featuresText"

            var score = 0
            // Açıkça kadın sesi olanlara yüksek öncelik (erkek kelimesi içinde 'male' çakışmasını önle)
            val isExplicitlyFemale = femaleHints.any { combined.contains(it) }
            val isExplicitlyMale = !isExplicitlyFemale && maleHints.any { combined.contains(it) }
            if (isExplicitlyFemale) score += 100
            if (isExplicitlyMale) score -= 100
            if (voice.isNetworkConnectionRequired) score += 10
            score += voice.quality / 50
            return score
        }

        val bestTr = voices
            .filter { it.locale.language.equals("tr", ignoreCase = true) }
            .maxByOrNull { voiceScore(it) }
        if (bestTr != null) {
            runCatching { tts?.voice = bestTr }
        }
    }

    private fun handleUtteranceEnded(utteranceId: String?) {
        if (utteranceId?.startsWith(PREFIX_FILLER) == true) {
            fillerSpeaking = false
            // Eğer asıl yanıttan henüz parça gelmediyse dinlemeye erken dönme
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

    private fun ensureRecognizer(): Boolean {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onUnavailable()
            return false
        }
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        onListeningStateChanged(true)
                    }

                    override fun onBeginningOfSpeech() {
                        onListeningStateChanged(true)
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 11f).coerceIn(0f, 1f)
                        onRmsChanged(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        onRmsChanged(0f)
                    }

                    override fun onError(error: Int) {
                        onRmsChanged(0f)
                        onListeningStateChanged(false)
                        if (isDestroyed || !shouldKeepListening) return

                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                            SpeechRecognizer.ERROR_CLIENT -> {
                                scheduleRestart(180L)
                            }
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                shouldKeepListening = false
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                scheduleRestart(380L)
                            }
                            else -> {
                                onSoftError()
                                scheduleRestart(600L)
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        onRmsChanged(0f)
                        onListeningStateChanged(false)
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()

                        if (text.isNotEmpty()) {
                            shouldKeepListening = false
                            onFinalTranscript(text)
                        } else if (shouldKeepListening && !isDestroyed) {
                            scheduleRestart(160L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotEmpty()) {
                            onPartialTranscript(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        }
        return true
    }

    fun startListening() {
        if (isDestroyed) return
        stopSpeaking()
        shouldKeepListening = true
        mainHandler.removeCallbacksAndMessages(null)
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
                // Daha hızlı tepki ve doğal konuşma temposu için kısaltılmış sessizlik eşiği
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 650L)
            }
            runCatching {
                speechRecognizer?.startListening(intent)
            }.onFailure {
                scheduleRestart(450L)
            }
        }
    }

    fun stopListening() {
        shouldKeepListening = false
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
            onRmsChanged(0f)
            onListeningStateChanged(false)
        }
    }

    /** Yeni bir sesli yanıt turu başlatır; cümle cümle okunacak içerik için sayaçları sıfırlar. */
    fun beginReplyTurn() {
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = false
        fillerSpeaking = false
    }

    /** Model henüz ilk cümleyi üretirken kısa ve doğal bir düşünme tepkisi okur. */
    fun speakFiller(phrase: String) {
        if (isDestroyed || !isTtsReady || phrase.isBlank() || activeUtteranceCount > 0) return
        stopListening()
        mainHandler.post {
            if (isDestroyed || activeUtteranceCount > 0) return@post
            fillerSpeaking = true
            val utteranceId = "${PREFIX_FILLER}${UUID.randomUUID()}"
            textToSpeech?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    /** Akan yanıttan gelen her tamamlanmış cümleyi kesintisiz kuyruğa (QUEUE_ADD) ekler. */
    fun enqueueSentence(sentence: String) {
        if (isDestroyed || sentence.isBlank()) return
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
            textToSpeech?.speak(sentence, mode, null, utteranceId)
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
            runCatching { textToSpeech?.stop() }
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!isDestroyed && shouldKeepListening) {
                startListening()
            }
        }, delayMs)
    }

    fun release() {
        isDestroyed = true
        shouldKeepListening = false
        activeUtteranceCount = 0
        streamFinishedForCurrentTurn = true
        fillerSpeaking = false
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching { textToSpeech?.stop() }
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
    }

    private companion object {
        const val PREFIX_FILLER = "filler_"
        const val PREFIX_CONTENT = "content_"
    }
}
