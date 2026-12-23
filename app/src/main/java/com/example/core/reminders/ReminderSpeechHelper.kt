package com.example.core.reminders

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

private const val TAG = "ReminderSpeechHelper"

/**
 * İlaç ve randevu bildirimlerini isteğe bağlı olarak sesli okuyan yardımcı sınıf (#47).
 */
object ReminderSpeechHelper {
    private var activeTts: TextToSpeech? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun speakIfPossible(context: Context, text: String) {
        if (text.isBlank()) return
        val appContext = context.applicationContext ?: context
        mainHandler.post {
            runCatching { activeTts?.stop(); activeTts?.shutdown() }
            var ttsRef: TextToSpeech? = null
            ttsRef = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val tr = Locale.forLanguageTag("tr-TR")
                    ttsRef?.language = tr
                    ttsRef?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "saliha_reminder_${System.currentTimeMillis()}")
                    mainHandler.postDelayed({
                        runCatching {
                            if (activeTts === ttsRef) {
                                ttsRef?.stop()
                                ttsRef?.shutdown()
                                activeTts = null
                            }
                        }
                    }, 12_000L)
                } else {
                    Log.w(TAG, "TTS init failed status=$status")
                }
            }
            activeTts = ttsRef
        }
    }
}
