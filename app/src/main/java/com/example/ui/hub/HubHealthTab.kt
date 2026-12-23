package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.assistant.SalihaDeviceActions
import com.example.domain.model.EmergencyProfile
import com.example.domain.model.HealthLogEntry
import com.example.domain.model.HealthMetricType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun HubHealthTab(
    logs: List<HealthLogEntry>,
    waterTargetMl: Int,
    emergencyProfile: EmergencyProfile,
    onAddLog: (HealthMetricType, Double, Double?, String) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSaveEmergencyProfile: (EmergencyProfile) -> Unit
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    val startOfDay = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val startOfMonth = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val waterToday = logs.filter { it.metricType == HealthMetricType.WATER_ML && it.createdAtMillis >= startOfDay }
        .sumOf { it.primaryValue }.toInt()
    val monthExpense = logs.filter { it.metricType == HealthMetricType.EXPENSE_TRY && it.createdAtMillis >= startOfMonth }
        .sumOf { it.primaryValue }.toInt()
    val caloriesToday = logs.filter { it.metricType == HealthMetricType.CALORIES && it.createdAtMillis >= startOfDay }
        .sumOf { it.primaryValue }.toInt()
    val bpEntries = logs.filter { it.metricType == HealthMetricType.BLOOD_PRESSURE }.take(7).reversed()
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("tr-TR")) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Su İçme Koçu (#3)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = Color(0xFF38BDF8))
                            Text("Günlük Su Takibi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text("$waterToday / $waterTargetMl ml", style = MaterialTheme.typography.labelLarge, color = Color(0xFF38BDF8))
                    }
                    LinearProgressIndicator(
                        progress = { (waterToday.toFloat() / waterTargetMl.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onAddLog(HealthMetricType.WATER_ML, 250.0, null, "1 bardak su") }) {
                            Text("+250 ml")
                        }
                        OutlinedButton(onClick = { onAddLog(HealthMetricType.WATER_ML, 500.0, null, "1 şişe su") }) {
                            Text("+500 ml")
                        }
                    }
                }
            }
        }

        // Kalori & Aylık Harcama Özeti (#10, #40)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Bugünkü Kalori", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$caloriesToday kcal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Bu Ay Harcama", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$monthExpense TL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Tansiyon mini grafik (#1)
        if (bpEntries.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Son Tansiyon Ölçümleri", style = MaterialTheme.typography.titleSmall)
                        val barColor = Color(0xFFF472B6)
                        val diaColor = Color(0xFF818CF8)
                        Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                            val slotW = size.width / bpEntries.size.coerceAtLeast(1)
                            bpEntries.forEachIndexed { idx, entry ->
                                val sysH = ((entry.primaryValue / 180.0).coerceIn(0.15, 1.0) * size.height).toFloat()
                                val diaH = (((entry.secondaryValue ?: 75.0) / 180.0).coerceIn(0.1, 1.0) * size.height).toFloat()
                                val x = idx * slotW + slotW * 0.22f
                                val barW = (slotW * 0.26f).coerceAtMost(24f)
                                drawRoundRect(barColor, Offset(x, size.height - sysH), Size(barW, sysH), CornerRadius(6f, 6f))
                                drawRoundRect(diaColor, Offset(x + barW + 4f, size.height - diaH), Size(barW, diaH), CornerRadius(6f, 6f))
                            }
                        }
                    }
                }
            }
        }

        // Acil Durum Sağlık Kartı (#6)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.MedicalServices, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text("Acil Durum Sağlık Kartı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            IconButton(onClick = { showEmergencyDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Düzenle", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                val summary = emergencyProfile.toShareableSummary()
                                if (summary.isNotBlank()) {
                                    SalihaDeviceActions.shareText(context, summary, "Acil Durum Kartı Paylaş")
                                }
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Paylaş", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (emergencyProfile.bloodType.isBlank() && emergencyProfile.fullName.isBlank()) {
                        Text("Kan grubu, alerji ve acil aranacak kişiyi düzenleyip tek tuşla paylaşabilirsin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(emergencyProfile.toShareableSummary(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Ekle ve Doktora Özet Paylaş butonları
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kayıt Ekle")
                }
                OutlinedButton(
                    onClick = {
                        val summary = buildString {
                            appendLine("Saliha Sağlık & Bütçe Özeti")
                            appendLine("Bugün su: $waterToday ml | Kalori: $caloriesToday kcal | Bu ay harcama: $monthExpense TL")
                            logs.take(15).forEach {
                                appendLine("- ${fmt.format(Date(it.createdAtMillis))}: ${it.metricType.labelTr} ${it.formattedValue()} ${it.note}".trim())
                            }
                        }
                        SalihaDeviceActions.shareText(context, summary, "Özeti Paylaş")
                    }
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Özet")
                }
            }
        }

        // Kayıt listesi
        items(logs.take(25), key = { it.id }) { entry ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${entry.metricType.labelTr}: ${entry.formattedValue()}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = listOf(fmt.format(Date(entry.createdAtMillis)), entry.note)
                                .filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteLog(entry.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddHealthLogDialog(
            onConfirm = { type, p, s, note ->
                onAddLog(type, p, s, note)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (showEmergencyDialog) {
        EmergencyProfileDialog(
            initial = emergencyProfile,
            onSave = {
                onSaveEmergencyProfile(it)
                showEmergencyDialog = false
            },
            onDismiss = { showEmergencyDialog = false }
        )
    }
}

@Composable
private fun AddHealthLogDialog(
    onConfirm: (HealthMetricType, Double, Double?, String) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf(HealthMetricType.BLOOD_PRESSURE) }
    var primary by remember { mutableStateOf("") }
    var secondary by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Kayıt Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HealthMetricType.entries) { m ->
                        FilterChip(selected = type == m, onClick = { type = m }, label = { Text(m.labelTr) })
                    }
                }
                OutlinedTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = { Text(if (type == HealthMetricType.BLOOD_PRESSURE) "Büyük tansiyon (ör. 120)" else "${type.labelTr} (${type.unit})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == HealthMetricType.BLOOD_PRESSURE) {
                    OutlinedTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = { Text("Küçük tansiyon (ör. 80)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not (opsiyonel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pVal = primary.replace(',', '.').toDoubleOrNull() ?: return@Button
                    val sVal = secondary.replace(',', '.').toDoubleOrNull()
                    onConfirm(type, pVal, sVal, note)
                },
                enabled = primary.replace(',', '.').toDoubleOrNull() != null
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}

@Composable
private fun EmergencyProfileDialog(
    initial: EmergencyProfile,
    onSave: (EmergencyProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.fullName) }
    var blood by remember { mutableStateOf(initial.bloodType) }
    var allergies by remember { mutableStateOf(initial.allergies) }
    var chronic by remember { mutableStateOf(initial.chronicConditions) }
    var meds by remember { mutableStateOf(initial.regularMedications) }
    var contactName by remember { mutableStateOf(initial.emergencyContactName) }
    var contactPhone by remember { mutableStateOf(initial.emergencyContactPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Acil Durum Sağlık Kartı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Ad Soyad") }, singleLine = true)
                OutlinedTextField(blood, { blood = it }, label = { Text("Kan Grubu (ör. A Rh+)") }, singleLine = true)
                OutlinedTextField(allergies, { allergies = it }, label = { Text("Alerjiler") }, singleLine = true)
                OutlinedTextField(chronic, { chronic = it }, label = { Text("Kronik Durumlar") }, singleLine = true)
                OutlinedTextField(meds, { meds = it }, label = { Text("Düzenli İlaçlar") }, singleLine = true)
                OutlinedTextField(contactName, { contactName = it }, label = { Text("Acil Aranacak Kişi") }, singleLine = true)
                OutlinedTextField(contactPhone, { contactPhone = it }, label = { Text("Telefon") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(EmergencyProfile(name, blood, allergies, chronic, meds, contactName, contactPhone)) }) {
                Text("Kaydet")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}
