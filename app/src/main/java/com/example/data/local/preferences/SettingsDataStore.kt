package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ApiFormat
import com.example.domain.model.AuthType
import com.example.domain.model.ServerConfig
import com.example.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.lumenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lumen_settings"
)

/**
 * Uygulama ayarlarını (isteğe bağlı özel sunucu adresi, sistem istemi, sıcaklık, tema, yazı boyutu, dil)
 * Jetpack DataStore üzerinde kalıcı olarak yöneten sınıf.
 * Varsayılan yapay zeka ve ses motoru anahtarsız Firebase AI Logic (Gemini) olduğu için API anahtarı tutulmaz.
 */
@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val serverConfigFlow: Flow<ServerConfig> = context.lumenDataStore.data.map { prefs ->
        val rawSavedUrl = prefs[KEY_BASE_URL].orEmpty()
        // Önceki sürümden kalan eski NVIDIA uç noktası otomatik olarak temizlenir ve dahili Gemini kullanılır.
        val isLegacyNvidia = rawSavedUrl.contains("integrate.api.nvidia.com", ignoreCase = true)
        val resolvedBaseUrl = if (isLegacyNvidia) "" else rawSavedUrl
        val rawSavedPrompt = prefs[KEY_SYSTEM_PROMPT].orEmpty()
        val resolvedPrompt = if (
            rawSavedPrompt.isBlank() ||
            rawSavedPrompt.contains("NVIDIA", ignoreCase = true) ||
            rawSavedPrompt.contains("Nemotron", ignoreCase = true)
        ) {
            ServerConfig.DEFAULT_SYSTEM_PROMPT
        } else {
            rawSavedPrompt
        }

        ServerConfig(
            baseUrl = resolvedBaseUrl,
            apiFormat = prefs[KEY_API_FORMAT]?.let { raw ->
                runCatching { ApiFormat.valueOf(raw) }.getOrNull()
            } ?: ApiFormat.OPENAI_COMPATIBLE,
            authType = if (isLegacyNvidia) AuthType.NONE else {
                prefs[KEY_AUTH_TYPE]?.let { raw ->
                    runCatching { AuthType.valueOf(raw) }.getOrNull()
                } ?: AuthType.NONE
            },
            customEndpointPath = prefs[KEY_CUSTOM_ENDPOINT].orEmpty(),
            customApiKeyHeader = prefs[KEY_CUSTOM_HEADER] ?: "x-api-key",
            modelName = if (isLegacyNvidia) "" else prefs[KEY_MODEL_NAME].orEmpty(),
            autoModelSelection = prefs[KEY_AUTO_MODEL] ?: true,
            systemPrompt = resolvedPrompt,
            temperature = prefs[KEY_TEMPERATURE] ?: 0.7f
        )
    }

    val themeModeFlow: Flow<ThemeMode> = context.lumenDataStore.data.map { prefs ->
        prefs[KEY_THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.DARK
    }

    val fontScaleFlow: Flow<Float> = context.lumenDataStore.data.map { prefs ->
        prefs[KEY_FONT_SCALE] ?: 1.0f
    }

    val languageCodeFlow: Flow<String> = context.lumenDataStore.data.map { prefs ->
        prefs[KEY_LANGUAGE_CODE] ?: "system"
    }

    suspend fun saveLanguageCode(code: String) {
        context.lumenDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE_CODE] = code
        }
    }

    suspend fun saveServerConfig(config: ServerConfig) {
        val trimmedUrl = config.baseUrl.trim()
        context.lumenDataStore.edit { prefs ->
            prefs[KEY_BASE_URL] = trimmedUrl
            prefs[KEY_API_FORMAT] = config.apiFormat.name
            prefs[KEY_AUTH_TYPE] = config.authType.name
            prefs[KEY_CUSTOM_ENDPOINT] = config.customEndpointPath.trim()
            prefs[KEY_CUSTOM_HEADER] = config.customApiKeyHeader.trim().ifBlank { "x-api-key" }
            prefs[KEY_MODEL_NAME] = config.modelName.trim()
            prefs[KEY_AUTO_MODEL] = config.autoModelSelection
            prefs[KEY_SYSTEM_PROMPT] = config.systemPrompt.trim()
            prefs[KEY_TEMPERATURE] = config.temperature.coerceIn(0f, 2f)
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.lumenDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun saveFontScale(scale: Float) {
        context.lumenDataStore.edit { prefs ->
            prefs[KEY_FONT_SCALE] = scale.coerceIn(0.85f, 1.3f)
        }
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("base_url")
        private val KEY_API_FORMAT = stringPreferencesKey("api_format")
        private val KEY_AUTH_TYPE = stringPreferencesKey("auth_type")
        private val KEY_CUSTOM_ENDPOINT = stringPreferencesKey("custom_endpoint_path")
        private val KEY_CUSTOM_HEADER = stringPreferencesKey("custom_api_key_header")
        private val KEY_MODEL_NAME = stringPreferencesKey("model_name")
        private val KEY_AUTO_MODEL = booleanPreferencesKey("auto_model_selection")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_TEMPERATURE = floatPreferencesKey("temperature")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
        private val KEY_LANGUAGE_CODE = stringPreferencesKey("language_code")
    }
}
