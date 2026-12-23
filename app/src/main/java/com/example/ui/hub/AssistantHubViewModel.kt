package com.example.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.assistant.PrayerTimesSnapshot
import com.example.core.assistant.SalihaLiveInfoClient
import com.example.core.assistant.WeatherSnapshot
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.model.AssistantNoteCategory
import com.example.domain.model.AssistantNoteItem
import com.example.domain.model.AssistantPreferences
import com.example.domain.model.EmergencyProfile
import com.example.domain.model.HealthLogEntry
import com.example.domain.model.HealthMetricType
import com.example.domain.model.SalihaAuraTheme
import com.example.domain.repository.AssistantDataRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class AssistantHubUiState(
    val notes: List<AssistantNoteItem> = emptyList(),
    val healthLogs: List<HealthLogEntry> = emptyList(),
    val emergencyProfile: EmergencyProfile = EmergencyProfile(),
    val preferences: AssistantPreferences = AssistantPreferences(),
    val weather: WeatherSnapshot? = null,
    val prayerTimes: PrayerTimesSnapshot? = null,
    val isLoadingLiveInfo: Boolean = false,
    val liveInfoError: String? = null
)

@HiltViewModel
class AssistantHubViewModel @Inject constructor(
    private val dataRepository: AssistantDataRepository,
    private val settingsDataStore: SettingsDataStore,
    private val liveInfoClient: SalihaLiveInfoClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantHubUiState())
    val uiState: StateFlow<AssistantHubUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            dataRepository.observeNotes().collect { list ->
                _uiState.update { it.copy(notes = list) }
            }
        }
        viewModelScope.launch {
            dataRepository.observeHealthLogs().collect { logs ->
                _uiState.update { it.copy(healthLogs = logs) }
            }
        }
        viewModelScope.launch {
            settingsDataStore.emergencyProfileFlow.collect { profile ->
                _uiState.update { it.copy(emergencyProfile = profile) }
            }
        }
        viewModelScope.launch {
            settingsDataStore.assistantPreferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    fun addNote(
        category: AssistantNoteCategory,
        title: String,
        detail: String = "",
        imageUri: String? = null
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            dataRepository.saveNote(
                AssistantNoteItem(
                    id = UUID.randomUUID().toString(),
                    category = category,
                    title = clean,
                    detail = detail.trim(),
                    imageUri = imageUri
                )
            )
        }
    }

    fun toggleNoteDone(id: String, done: Boolean) {
        viewModelScope.launch { dataRepository.setNoteDone(id, done) }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { dataRepository.deleteNote(id) }
    }

    fun addHealthLog(
        metricType: HealthMetricType,
        primaryValue: Double,
        secondaryValue: Double? = null,
        note: String = ""
    ) {
        viewModelScope.launch {
            dataRepository.saveHealthLog(
                HealthLogEntry(
                    id = UUID.randomUUID().toString(),
                    metricType = metricType,
                    primaryValue = primaryValue,
                    secondaryValue = secondaryValue,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteHealthLog(id: String) {
        viewModelScope.launch { dataRepository.deleteHealthLog(id) }
    }

    fun saveEmergencyProfile(profile: EmergencyProfile) {
        viewModelScope.launch { settingsDataStore.saveEmergencyProfile(profile) }
    }

    fun updatePreferences(transform: (AssistantPreferences) -> AssistantPreferences) {
        val updated = transform(_uiState.value.preferences)
        _uiState.update { it.copy(preferences = updated) }
        viewModelScope.launch { settingsDataStore.saveAssistantPreferences(updated) }
    }

    fun selectAuraTheme(theme: SalihaAuraTheme) {
        updatePreferences { it.copy(auraTheme = theme) }
    }

    fun refreshLiveInfo(city: String) {
        val cleanCity = city.trim().ifBlank { _uiState.value.preferences.defaultCity }
        updatePreferences { it.copy(defaultCity = cleanCity) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLiveInfo = true, liveInfoError = null) }
            val weather = liveInfoClient.fetchWeather(cleanCity)
            val prayer = liveInfoClient.fetchPrayerTimes(cleanCity)
            _uiState.update {
                it.copy(
                    weather = weather,
                    prayerTimes = prayer,
                    isLoadingLiveInfo = false,
                    liveInfoError = if (weather == null && prayer == null) {
                        "Bilgiler alınamadı. İnternet bağlantısını kontrol et."
                    } else null
                )
            }
        }
    }
}
