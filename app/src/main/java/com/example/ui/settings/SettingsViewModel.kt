package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.ServerConfig
import com.example.domain.model.ThemeMode
import com.example.domain.repository.ChatHistoryRepository
import com.example.domain.repository.ChatNetworkRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ayarlar ekranı arayüz durumu.
 */
data class SettingsUiState(
    val serverConfig: ServerConfig = ServerConfig(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val fontScale: Float = 1.0f,
    val languageCode: String = "system",
    val isTestingConnection: Boolean = false,
    val connectionTestResult: ConnectionTestResult? = null,
    val isLoaded: Boolean = false
)

/**
 * Sunucu/model yapılandırması, tema, yazı boyutu, dil ve geçmiş temizleme işlemlerini yönetir.
 * API anahtarı girişi uygulama dışından (AI Studio Secrets) sağlandığı için burada tutulmaz.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val networkRepository: ChatNetworkRepository,
    private val historyRepository: ChatHistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsDataStore.serverConfigFlow,
                settingsDataStore.themeModeFlow,
                settingsDataStore.fontScaleFlow,
                settingsDataStore.languageCodeFlow
            ) { config, theme, fontScale, lang ->
                SettingsUiState(
                    serverConfig = config,
                    themeMode = theme,
                    fontScale = fontScale,
                    languageCode = lang,
                    isTestingConnection = _uiState.value.isTestingConnection,
                    connectionTestResult = _uiState.value.connectionTestResult,
                    isLoaded = true
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun saveServerConfig(config: ServerConfig) {
        viewModelScope.launch {
            networkRepository.saveServerConfig(config)
        }
    }

    fun testConnection(config: ServerConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestResult = null) }
            val result = networkRepository.testConnection(config)
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    connectionTestResult = result
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.saveThemeMode(mode)
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch {
            settingsDataStore.saveFontScale(scale)
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            settingsDataStore.saveLanguageCode(code)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }
}
