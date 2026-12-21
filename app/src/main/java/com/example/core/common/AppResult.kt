package com.example.core.common

/**
 * Uygulama genelinde ağ ve veri işlemlerinin sonucunu güvenli şekilde temsil eden sealed sınıf.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}

/**
 * Kullanıcıya anlaşılır Türkçe/İngilizce mesajlar gösterebilmek için sınıflandırılmış hata tipleri.
 */
sealed interface AppError {
    data object NoConnection : AppError
    data object Timeout : AppError
    data object Unauthorized : AppError // HTTP 401
    data object RateLimited : AppError  // HTTP 429
    data class ServerError(val code: Int, val detail: String? = null) : AppError // HTTP 5xx
    data class HttpError(val code: Int, val detail: String? = null) : AppError
    data class InvalidConfiguration(val reason: String) : AppError
    data class Unknown(val detail: String? = null) : AppError
}
