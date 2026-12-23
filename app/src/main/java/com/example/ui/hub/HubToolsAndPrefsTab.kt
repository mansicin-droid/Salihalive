package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.assistant.PrayerTimesSnapshot
import com.example.core.assistant.SalihaDeviceActions
import com.example.core.assistant.WeatherSnapshot
import com.example.domain.model.AssistantPreferences
import com.example.domain.model.SalihaAuraTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun HubToolsAndPrefsTab(
    weather: WeatherSnapshot?,
    prayerTimes: PrayerTimesSnapshot?,
    isLoadingLiveInfo: Boolean,
    liveInfoError: String?,
    preferences: AssistantPreferences,
    onRefreshLiveInfo: (String) -> Unit,
    onSelectAuraTheme: (SalihaAuraTheme) -> Unit,
    onToggleSeniorMode: (Boolean) -> Unit,
    onToggleReadAloud: (Boolean) -> Unit,
    onToggleMiniSubtitle: (Boolean) -> Unit,
    onDailySummaryToChat: () -> Unit
) {
    val context = LocalContext.current
    var cityInput by remember(preferences.defaultCity) { mutableStateOf(preferences.defaultCity) }
    var torchOn by remember { mutableStateOf(false) }
    var hasContactsPerm by remember { mutableStateOf(SalihaDeviceActions.hasContactsPermission(context)) }
    var hasCallPerm by remember { mutableStateOf(SalihaDeviceActions.hasCallPermission(context)) }
    val phonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasContactsPerm = result[Manifest.permission.READ_CONTACTS] == true || SalihaDeviceActions.hasContactsPermission(context)
        hasCallPerm = result[Manifest.permission.CALL_PHONE] == true || SalihaDeviceActions.hasCallPermission(context)
    }

    // Canlı Pomodoro / 20-20-20 / Mutfak Zamanlayıcısı (#8, #13, #43)
    var timerSecondsLeft by remember { mutableIntStateOf(25 * 60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerSecondsLeft > 0) {
            delay(1_000L)
            timerSecondsLeft--
        }
        if (timerSecondsLeft == 0) timerRunning = false
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Hızlı Cihaz Araçları (#19, #25, #27, #30)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Hızlı Araçlar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                torchOn = !torchOn
                                SalihaDeviceActions.setTorch(context, torchOn)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (torchOn) "Fener Kapat" else "El Feneri")
                        }
                        OutlinedButton(
                            onClick = { SalihaDeviceActions.openMapsSearch(context, "nöbetçi eczane") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.LocalPharmacy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eczane")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { SalihaDeviceActions.openSoundSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ses / Sessiz")
                        }
                        Button(onClick = onDailySummaryToChat, modifier = Modifier.weight(1f)) {
                            Text("Günlük Özet")
                        }
                    }
                }
            }
        }

        // Rehberden Kişi Bulma & Doğrudan Arama İzinleri
        item {
            val allGranted = hasContactsPerm && hasCallPerm
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (allGranted) Color(0xFF34D399).copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = if (allGranted) Icons.Outlined.CheckCircle else Icons.Outlined.Call,
                        contentDescription = null,
                        tint = if (allGranted) Color(0xFF34D399) else MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rehber & Arama İzni",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (allGranted) {
                                "Hazır: Saliha kişileri bulup doğrudan arayabilir."
                            } else {
                                "İsimle kişi bulup arama başlatmak için izin ver."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!allGranted) {
                        Button(
                            onClick = {
                                phonePermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.CALL_PHONE
                                    )
                                )
                            }
                        ) {
                            Text("İzin Ver")
                        }
                    }
                }
            }
        }

        // Odak & Göz Dinlendirme Zamanlayıcısı (#8, #13, #43)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, Color(0xFFA78BFA).copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = null, tint = Color(0xFFA78BFA))
                            Text("Pomodoro & Zamanlayıcı", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = String.format("%02d:%02d", timerSecondsLeft / 60, timerSecondsLeft % 60),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { timerRunning = false; timerSecondsLeft = 25 * 60 }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("25 dk") }
                        OutlinedButton(onClick = { timerRunning = false; timerSecondsLeft = 5 * 60 }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("5 dk") }
                        OutlinedButton(onClick = { timerRunning = false; timerSecondsLeft = 20 }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("20 sn") }
                        Button(onClick = { timerRunning = !timerRunning }, modifier = Modifier.weight(1f)) {
                            Text(if (timerRunning) "Duraklat" else "Başlat")
                        }
                    }
                }
            }
        }

        // Gerçek Hava Durumu & Namaz Vakitleri (#32, #35)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { cityInput = it },
                            label = { Text("Şehir") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onRefreshLiveInfo(cityInput) }) {
                            if (isLoadingLiveInfo) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Yenile", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    liveInfoError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    weather?.let { w ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = Color(0xFFFBBF24))
                            Text(
                                "${w.city}: ${w.temperatureC.roundToInt()}°C • ${w.summary}${w.rainChancePercent?.let { " • Yağış %$it" }.orEmpty()}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    prayerTimes?.let { p ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Mosque, contentDescription = null, tint = Color(0xFF34D399))
                            Text(
                                "İmsak ${p.fajr} • Öğle ${p.dhuhr} • İkindi ${p.asr} • Akşam ${p.maghrib} • Yatsı ${p.isha}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Özel Saliha Temaları & Erişilebilirlik (#46, #47, #49, #50)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Saliha Görünüm & Erişilebilirlik", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SalihaAuraTheme.entries.take(3).forEach { theme ->
                            OutlinedButton(
                                onClick = { onSelectAuraTheme(theme) },
                                border = if (preferences.auraTheme == theme) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(theme.labelTr, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SalihaAuraTheme.entries.drop(3).forEach { theme ->
                            OutlinedButton(
                                onClick = { onSelectAuraTheme(theme) },
                                border = if (preferences.auraTheme == theme) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(theme.labelTr, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                    PrefSwitchRow("Yaşlı Dostu Büyük Mod", "Yazıları büyütüp okunaklı yapar", preferences.seniorMode, onToggleSeniorMode)
                    PrefSwitchRow("Bildirimleri Sesli Oku", "İlaç/randevu vakti gelince Saliha okur", preferences.readRemindersAloud, onToggleReadAloud)
                    PrefSwitchRow("Mini Mod Altyazı Balonu", "Mini avatar yanında konuşulanı gösterir", preferences.miniSubtitleBubble, onToggleMiniSubtitle)
                }
            }
        }
    }
}

@Composable
private fun PrefSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(0.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
