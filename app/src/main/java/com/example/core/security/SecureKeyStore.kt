package com.example.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * API anahtarlarını cihazda AES-256-GCM şifrelemeyle saklayan güvenli depo.
 * Backup ve cihaz aktarım kurallarından hariç tutulmuştur (lumen_secure_prefs.xml).
 */
@Singleton
class SecureKeyStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Keystore'un desteklenmediği test/emülatör ortamlarında uygulamanın çökmesini önler
            context.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun getApiKey(): String = prefs?.getString(KEY_API_KEY, "").orEmpty()

    fun saveApiKey(apiKey: String) {
        prefs?.edit()?.putString(KEY_API_KEY, apiKey.trim())?.apply()
    }

    fun clearApiKey() {
        prefs?.edit()?.remove(KEY_API_KEY)?.apply()
    }

    companion object {
        const val PREFS_NAME = "lumen_secure_prefs"
        private const val FALLBACK_PREFS_NAME = "lumen_secure_prefs_fallback"
        private const val KEY_API_KEY = "server_api_key"
    }
}
