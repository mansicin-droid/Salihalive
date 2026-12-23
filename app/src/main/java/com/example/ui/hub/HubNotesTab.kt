package com.example.ui.hub

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.assistant.SalihaDeviceActions
import com.example.domain.model.AssistantNoteCategory
import com.example.domain.model.AssistantNoteItem

@Composable
internal fun HubNotesTab(
    notes: List<AssistantNoteItem>,
    onAddNote: (AssistantNoteCategory, String, String, String?) -> Unit,
    onToggleDone: (String, Boolean) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(AssistantNoteCategory.SHOPPING) }
    var newTitle by remember { mutableStateOf("") }
    var newDetail by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attachedUri = uri.toString()
    }

    val filtered = remember(notes, selectedCategory) {
        notes.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AssistantNoteCategory.entries) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category.labelTr) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                placeholder = { Text("${selectedCategory.labelTr} ekle…") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            if (selectedCategory == AssistantNoteCategory.WARRANTY) {
                IconButton(onClick = {
                    runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = "Fiş fotoğrafı ekle")
                }
            }
            Button(
                onClick = {
                    onAddNote(selectedCategory, newTitle, newDetail, attachedUri)
                    newTitle = ""
                    newDetail = ""
                    attachedUri = null
                },
                enabled = newTitle.trim().isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Ekle")
            }
        }

        if (selectedCategory == AssistantNoteCategory.FLASHCARD || selectedCategory == AssistantNoteCategory.PARKING) {
            OutlinedTextField(
                value = newDetail,
                onValueChange = { newDetail = it },
                placeholder = {
                    Text(
                        if (selectedCategory == AssistantNoteCategory.FLASHCARD) "Cevap / açıklama"
                        else "Kat / sokak / konum notu"
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filtered.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = {
                        val share = buildString {
                            appendLine("${selectedCategory.labelTr} Listesi")
                            filtered.forEach { item ->
                                appendLine("${if (item.isDone) "✓" else "•"} ${item.title}${if (item.detail.isNotBlank()) " — ${item.detail}" else ""}")
                            }
                        }
                        SalihaDeviceActions.shareText(context, share, "${selectedCategory.labelTr} Paylaş")
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Listeyi Paylaş", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Bu kategoride henüz kayıt yok. Yukarıdan ekleyebilir veya Saliha'ya sesli söyleyebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(250.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { onToggleDone(item.id, it) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (item.detail.isNotBlank()) {
                                    Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!item.imageUri.isNullOrBlank()) {
                                    Text("Fiş/fotoğraf eklendi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (selectedCategory == AssistantNoteCategory.PARKING) {
                                IconButton(onClick = {
                                    SalihaDeviceActions.openMapsSearch(context, item.detail.ifBlank { item.title })
                                }) {
                                    Icon(Icons.Outlined.Map, contentDescription = "Haritada aç")
                                }
                            }
                            IconButton(onClick = { onDeleteNote(item.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
