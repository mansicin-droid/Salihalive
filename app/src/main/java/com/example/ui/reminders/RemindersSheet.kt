package com.example.ui.reminders

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ReminderItem
import com.example.domain.model.ReminderType
import com.example.ui.theme.ChatShapes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * İlaç, randevu ve kişisel hatırlatmaları listeleyen, açıp kapatan, takvime ekleyen
 * ve manuel eklemeye izin veren alt sayfa (ModalBottomSheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersSheet(
    reminders: List<ReminderItem>,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAddManualReminder: (
        type: ReminderType,
        title: String,
        department: String,
        hospital: String,
        notes: String,
        delayMinutes: Int,
        intervalMinutes: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("reminders_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.reminders_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(id = R.string.reminders_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { showAddDialog = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("reminders_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(id = R.string.reminders_add))
                }
            }

            if (!hasNotificationPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.reminders_permission_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = stringResource(id = R.string.reminders_permission_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                        TextButton(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.testTag("reminders_permission_button")
                        ) {
                            Text(
                                text = stringResource(id = R.string.voice_grant_permission),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (reminders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.reminders_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(id = R.string.reminders_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .testTag("reminders_list")
                ) {
                    items(items = reminders, key = { it.id }) { item ->
                        ReminderCard(
                            item = item,
                            onToggle = { active -> onToggleActive(item.id, active) },
                            onDelete = { onDeleteReminder(item.id) },
                            onAddToCalendar = { openCalendarInsert(context, item) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddReminderDialog(
            onConfirm = { type, title, department, hospital, notes, delayMinutes, intervalMinutes ->
                onAddManualReminder(type, title, department, hospital, notes, delayMinutes, intervalMinutes)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun ReminderCard(
    item: ReminderItem,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onAddToCalendar: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("tr-TR")) }
    val nextLabel = remember(item.nextTriggerAtMillis) {
        formatter.format(Date(item.nextTriggerAtMillis))
    }

    val (typeLabel, typeIcon, accentTint) = when (item.type) {
        ReminderType.MEDICATION -> Triple(
            stringResource(id = R.string.reminders_type_medication),
            Icons.Outlined.Medication,
            Color(0xFF38BDF8)
        )
        ReminderType.APPOINTMENT -> Triple(
            stringResource(id = R.string.reminders_type_appointment),
            Icons.Outlined.EventAvailable,
            Color(0xFFF472B6)
        )
        ReminderType.GENERAL -> Triple(
            stringResource(id = R.string.reminders_type_general),
            Icons.Outlined.NotificationsActive,
            Color(0xFFA78BFA)
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isActive) accentTint.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentTint.copy(alpha = if (item.isActive) 0.18f else 0.08f))
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = typeLabel,
                        tint = if (item.isActive) accentTint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (item.isActive) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$typeLabel • ${item.formattedInterval()} • $nextLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = item.isActive,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("reminder_toggle_${item.id}")
                )
            }

            if (item.department.isNotBlank() || item.hospital.isNotBlank()) {
                Text(
                    text = listOf(item.department, item.hospital)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = accentTint.copy(alpha = 0.92f)
                )
            }

            if (item.notes.isNotBlank()) {
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item.remainingStock?.let { stock ->
                val low = item.isLowStock
                Surface(
                    shape = ChatShapes.Pill,
                    color = if (low) MaterialTheme.colorScheme.errorContainer else accentTint.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (low) "Kalan stok: $stock doz (Bitmek üzere!)" else "Kalan stok: $stock doz",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (low) MaterialTheme.colorScheme.onErrorContainer else accentTint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.type == ReminderType.APPOINTMENT) {
                    OutlinedButton(
                        onClick = onAddToCalendar,
                        shape = ChatShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("reminder_calendar_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.reminders_add_to_calendar),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("reminder_delete_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(id = R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AddReminderDialog(
    onConfirm: (
        type: ReminderType,
        title: String,
        department: String,
        hospital: String,
        notes: String,
        delayMinutes: Int,
        intervalMinutes: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(ReminderType.MEDICATION) }
    var title by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var hospital by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var intervalHours by remember { mutableIntStateOf(8) }

    val intervalOptions = listOf(0 to "Bir kez", 4 to "4 sa", 6 to "6 sa", 8 to "8 sa", 12 to "12 sa", 24 to "24 sa")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.reminders_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            ReminderType.MEDICATION to R.string.reminders_type_medication,
                            ReminderType.APPOINTMENT to R.string.reminders_type_appointment,
                            ReminderType.GENERAL to R.string.reminders_type_general
                        )
                    ) { (type, labelRes) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                if (type == ReminderType.APPOINTMENT) intervalHours = 0
                                else if (type == ReminderType.MEDICATION && intervalHours == 0) intervalHours = 8
                            },
                            label = { Text(stringResource(id = labelRes)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(id = R.string.reminders_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == ReminderType.APPOINTMENT) {
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text(stringResource(id = R.string.reminders_field_department)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hospital,
                        onValueChange = { hospital = it },
                        label = { Text(stringResource(id = R.string.reminders_field_hospital)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = stringResource(id = R.string.reminders_field_repeat),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(intervalOptions) { (hours, label) ->
                            FilterChip(
                                selected = intervalHours == hours,
                                onClick = { intervalHours = hours },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(id = R.string.reminders_field_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isNotEmpty()) {
                        val intervalMinutes = intervalHours * 60
                        val delayMinutes = if (intervalMinutes > 0) intervalMinutes else 60
                        onConfirm(
                            selectedType,
                            cleanTitle,
                            department.trim(),
                            hospital.trim(),
                            notes.trim(),
                            delayMinutes,
                            intervalMinutes
                        )
                    }
                },
                enabled = title.trim().isNotEmpty()
            ) {
                Text(stringResource(id = R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_cancel))
            }
        }
    )
}

/**
 * İzin gerektirmeyen sistem Takvim ekleme Intent'i (Google Play uyumlu).
 */
private fun openCalendarInsert(context: Context, item: ReminderItem) {
    val startMs = item.nextTriggerAtMillis + 60 * 60_000L
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, item.title)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 30 * 60_000L)
        if (item.hospital.isNotBlank()) {
            putExtra(CalendarContract.Events.EVENT_LOCATION, item.hospital)
        }
        val desc = listOf(item.department, item.notes)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (desc.isNotBlank()) {
            putExtra(CalendarContract.Events.DESCRIPTION, desc)
        }
        if (context !is android.app.Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching { context.startActivity(intent) }
}
