package com.example.core.floating

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.domain.model.AssistantCharacter
import java.util.Locale

private const val TAG = "SalihaWakeWord"

/**
 * Mini modda uyku durumundayken yalnızca "Saliha" uyandırma kelimesini dinleyen
 * düşük maliyetli konuşma tanıma yöneticisi. Canlı API kotası harcamaz.
 */
class SalihaWakeWordListener(
    context: Context,
    private val onWakeWordDetected: () -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit = {}
) {
    private val appContext = context.applicationContext ?: context
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isRunning = false
    private var isStarting = false
    private var consecutiveErrors = 0

    @Volatile
    private var activeCharacter: AssistantCharacter = AssistantCharacter.SALIHA

    private val salihaWakeTokens = listOf(
        "saliha",
        "salia",
        "saliya",
        "saliye",
        "sali ha",
        "seliha",
        "salıha"
    )

    private val yusufWakeTokens = listOf(
        "yusuf",
        "yusf",
        "yüsuf",
        "yusu",
        "yusup"
    )

    fun setCharacter(character: AssistantCharacter) {
        activeCharacter = character
    }

    fun start() {
        mainHandler.post {
            if (isRunning) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                Log.w(TAG, "SpeechRecognizer is not available on this device")
                onListeningStateChanged(false)
                return@post
            }
            isRunning = true
            consecutiveErrors = 0
            onListeningStateChanged(true)
            beginListeningInternal()
        }
    }

    fun stop() {
        mainHandler.post {
            isRunning = false
            isStarting = false
            mainHandler.removeCallbacksAndMessages(null)
            destroyRecognizer()
            onListeningStateChanged(false)
        }
    }

    private fun beginListeningInternal() {
        if (!isRunning || isStarting) return
        isStarting = true
        destroyRecognizer()

        runCatching {
            val sr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
            sr.setRecognitionListener(createListener())
            recognizer = sr

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        }.onFailure { err ->
            Log.w(TAG, "Failed starting wake word recognizer", err)
            isStarting = false
            scheduleRestart(1_200L)
        }
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            isStarting = false
            consecutiveErrors = 0
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            isStarting = false
            if (!isRunning) return
            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    Log.w(TAG, "Microphone permission missing for wake word")
                    stop()
                    return
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    scheduleRestart(250L)
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    scheduleRestart(900L)
                }
                else -> {
                    consecutiveErrors = (consecutiveErrors + 1).coerceAtMost(6)
                    val delayMs = 600L * consecutiveErrors
                    Log.d(TAG, "Wake word error=$error; retrying in ${delayMs}ms")
                    scheduleRestart(delayMs)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            isStarting = false
            if (!isRunning) return
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            if (containsWakeWord(matches)) {
                triggerWake()
            } else {
                scheduleRestart(220L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!isRunning) return
            val matches = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                .orEmpty()
            if (containsWakeWord(matches)) {
                triggerWake()
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun containsWakeWord(matches: List<String>): Boolean {
        val localeTr = Locale.forLanguageTag("tr-TR")
        val tokens = if (activeCharacter == AssistantCharacter.YUSUF) yusufWakeTokens else salihaWakeTokens
        return matches.any { raw ->
            val normalized = raw.lowercase(localeTr).trim()
            tokens.any { token -> token in normalized }
        }
    }

    private fun triggerWake() {
        Log.d(TAG, "Wake word '${activeCharacter.displayName}' detected!")
        isRunning = false
        isStarting = false
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        onListeningStateChanged(false)
        onWakeWordDetected()
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        if (!isRunning) return
        mainHandler.postDelayed({
            if (isRunning) beginListeningInternal()
        }, delayMs)
    }

    private fun destroyRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
