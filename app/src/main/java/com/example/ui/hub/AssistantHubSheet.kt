package com.example.ui.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 50 kişisel asistan özelliğini tek ve sade bir merkezde toplayan alt sayfa:
 * Sağlık & Bütçe, Listeler & Notlar, Araçlar & Tema.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantHubSheet(
    onDailySummaryToChat: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: AssistantHubViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Sağlık & Bütçe", "Listeler & Notlar", "Araçlar & Tema")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("assistant_hub_sheet")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                text = "Saliha Asistan Merkezi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            when (selectedTab) {
                0 -> HubHealthTab(
                    logs = state.healthLogs,
                    waterTargetMl = state.preferences.dailyWaterTargetMl,
                    emergencyProfile = state.emergencyProfile,
                    onAddLog = viewModel::addHealthLog,
                    onDeleteLog = viewModel::deleteHealthLog,
                    onSaveEmergencyProfile = viewModel::saveEmergencyProfile
                )
                1 -> HubNotesTab(
                    notes = state.notes,
                    onAddNote = viewModel::addNote,
                    onToggleDone = viewModel::toggleNoteDone,
                    onDeleteNote = viewModel::deleteNote
                )
                2 -> HubToolsAndPrefsTab(
                    weather = state.weather,
                    prayerTimes = state.prayerTimes,
                    isLoadingLiveInfo = state.isLoadingLiveInfo,
                    liveInfoError = state.liveInfoError,
                    preferences = state.preferences,
                    onRefreshLiveInfo = viewModel::refreshLiveInfo,
                    onSelectAuraTheme = viewModel::selectAuraTheme,
                    onToggleSeniorMode = { enabled ->
                        viewModel.updatePreferences { it.copy(seniorMode = enabled) }
                    },
                    onToggleReadAloud = { enabled ->
                        viewModel.updatePreferences { it.copy(readRemindersAloud = enabled) }
                    },
                    onToggleMiniSubtitle = { enabled ->
                        viewModel.updatePreferences { it.copy(miniSubtitleBubble = enabled) }
                    },
                    onDailySummaryToChat = {
                        onDismiss()
                        onDailySummaryToChat()
                    }
                )
            }
        }
    }
}
