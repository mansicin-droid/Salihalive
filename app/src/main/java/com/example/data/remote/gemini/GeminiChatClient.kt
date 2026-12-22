package com.example.data.remote.gemini

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.core.common.AppError
import com.example.core.firebase.ensureFirebaseInitialized
import com.example.core.firebase.getLocalDebugAppCheckToken
import com.example.data.remote.sse.StreamEvent
import com.example.domain.model.ChatMessage
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.MessageRole
import com.example.domain.model.ServerConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "GeminiChatClient"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_EDGE_PX = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Firebase AI Logic (anahtarsız, App Check korumalı) tabanlı Gemini sohbet istemcisi.
 * Birincil model olarak gemini-4-hydrogen (ThinkingLevel.LOW) kullanır ve geçici
 * zaman aşımı / 429 / 503 hatalarında otomatik olarak gemini-3.5-flash-lite (MINIMAL)
 * modeline geçer.
 */
@Singleton
class GeminiChatClient @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
        temperature: Float,
        maxTokens: Int?
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                this.temperature = temperature.coerceIn(0f, 1.5f)
                if (maxTokens != null && maxTokens > 0) {
                    this.maxOutputTokens = maxTokens
                }
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(systemPrompt.ifBlank { ServerConfig.DEFAULT_SYSTEM_PROMPT })
            }
        )

    private val defaultPrimaryModel by lazy {
        createModel(
            modelName = PRIMARY_MODEL,
            level = ThinkingLevel.LOW,
            systemPrompt = ServerConfig.DEFAULT_SYSTEM_PROMPT,
            temperature = 0.7f,
            maxTokens = null
        )
    }

    private val defaultFallbackModel by lazy {
        createModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemPrompt = ServerConfig.DEFAULT_SYSTEM_PROMPT,
            temperature = 0.7f,
            maxTokens = null
        )
    }

    private fun resolveModels(
        systemPrompt: String,
        temperature: Float,
        maxTokens: Int?
    ): Pair<GenerativeModel, GenerativeModel> {
        val isDefault = systemPrompt.trim() == ServerConfig.DEFAULT_SYSTEM_PROMPT &&
            kotlin.math.abs(temperature - 0.7f) < 0.01f &&
            maxTokens == null
        return if (isDefault) {
            defaultPrimaryModel to defaultFallbackModel
        } else {
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt, temperature, maxTokens) to
                createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt, temperature, maxTokens)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChat(
        config: ServerConfig,
        history: List<ChatMessage>,
        maxTokens: Int? = null
    ): Flow<StreamEvent> = flow {
        if (!ensureFirebaseInitialized(context)) {
            emit(
                StreamEvent.Failure(
                    AppError.InvalidConfiguration(
                        "Bu APK içinde Firebase yapılandırması (app/google-services.json) eksik. " +
                            "GitHub deposuna app/google-services.json dosyasını ekleyip yeniden derleyin."
                    )
                )
            )
            return@flow
        }

        val validMessages = history.filter {
            !it.isError && (it.content.isNotBlank() || !it.imageUri.isNullOrBlank())
        }
        if (validMessages.isEmpty()) {
            emit(StreamEvent.Failure(AppError.InvalidConfiguration("Boş mesaj gönderilemez.")))
            return@flow
        }

        val lastMessage = validMessages.last()
        val priorHistory = validMessages.dropLast(1).mapNotNull { msg ->
            toContent(msg, includeImage = true)
        }
        val latestContent = toContent(lastMessage, includeImage = true)
            ?: content("user") { text(lastMessage.content.ifBlank { "Merhaba" }) }

        val (primary, fallback) = resolveModels(
            systemPrompt = config.systemPrompt.ifBlank { ServerConfig.DEFAULT_SYSTEM_PROMPT },
            temperature = config.temperature,
            maxTokens = maxTokens
        )

        try {
            val totalChars = runWithFallback(primary, fallback) { model ->
                val chat = model.startChat(history = priorHistory)
                var emittedChars = 0
                chat.sendMessageStream(latestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedChars += delta.length
                        emit(StreamEvent.Token(delta))
                    }
                }
                emittedChars
            }
            if (totalChars == 0) {
                emit(StreamEvent.Failure(AppError.Unknown("Boş yanıt döndü. Lütfen tekrar deneyin.")))
            } else {
                emit(StreamEvent.Completed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback", e)
            emit(StreamEvent.Failure(AppError.Timeout))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            emit(StreamEvent.Failure(mapExceptionToAppError(e)))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(): ConnectionTestResult {
        if (!ensureFirebaseInitialized(context)) {
            return ConnectionTestResult(
                success = false,
                message = "Bu APK içinde Firebase yapılandırması (app/google-services.json) eksik."
            )
        }
        val start = System.currentTimeMillis()
        return try {
            val reply = runWithFallback(defaultPrimaryModel, defaultFallbackModel) { model ->
                model.generateContent("Sadece 'Hazır' yaz.")
            }
            val elapsed = System.currentTimeMillis() - start
            val text = reply.text.orEmpty().trim()
            if (text.isNotEmpty()) {
                ConnectionTestResult(
                    success = true,
                    latencyMs = elapsed,
                    statusCode = 200,
                    message = "Bağlantı başarılı ($elapsed ms)"
                )
            } else {
                ConnectionTestResult(
                    success = false,
                    latencyMs = elapsed,
                    message = "Yanıt alınamadı. Tekrar deneyin."
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini test connection timed out", e)
            ConnectionTestResult(success = false, message = "Bağlantı zaman aşımına uğradı.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini test connection failed", e)
            ConnectionTestResult(
                success = false,
                message = e.localizedMessage ?: "Bağlantı başarısız."
            )
        }
    }

    private suspend fun toContent(message: ChatMessage, includeImage: Boolean): Content? {
        val role = if (message.role == MessageRole.USER) "user" else "model"
        val bitmap = if (includeImage && !message.imageUri.isNullOrBlank()) {
            decodeScaledBitmap(message.imageUri)
        } else {
            null
        }
        val textContent = message.content.trim()
        if (textContent.isEmpty() && bitmap == null) return null

        return content(role) {
            if (bitmap != null) {
                image(bitmap)
            }
            if (textContent.isNotEmpty()) {
                text(textContent)
            } else if (bitmap != null) {
                text("Bu görseli incele ve Türkçe açıkla.")
            }
        }
    }

    private suspend fun decodeScaledBitmap(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_IMAGE_EDGE_PX * 2) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return@withContext null

            val currentMax = max(decoded.width, decoded.height)
            if (currentMax > MAX_IMAGE_EDGE_PX) {
                val scale = MAX_IMAGE_EDGE_PX.toFloat() / currentMax.toFloat()
                val newW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val newH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, newW, newH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode attached image bitmap", e)
            null
        }
    }

    private fun mapExceptionToAppError(e: Exception): AppError {
        val msg = e.localizedMessage ?: e.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            e is QuotaExceededException || "429" in lower || "quota" in lower ->
                AppError.RateLimited
            e is RequestTimeoutException ->
                AppError.Timeout
            e is IOException ->
                AppError.NoConnection
            "app check" in lower || "403" in lower || "401" in lower -> {
                val tokenHint = getLocalDebugAppCheckToken(context)?.let { token ->
                    "\n\nBu cihazın App Check Debug Token'ı:\n$token\n\nFirebase Console → App Check → Apps → Manage debug tokens bölümüne ekleyip tekrar deneyin."
                }.orEmpty()
                AppError.HttpError(403, (msg.ifBlank { "App Check doğrulaması başarısız." }) + tokenHint)
            }
            e is ServerException ->
                AppError.ServerError(503, msg)
            else ->
                AppError.Unknown(msg.ifBlank { "Beklenmeyen bir hata oluştu." })
        }
    }
}
