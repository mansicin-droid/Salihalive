package com.example.core.assistant

import android.content.Context
import android.util.Log
import com.example.core.reminders.ReminderNotificationHelper
import com.example.core.reminders.ReminderScheduler
import com.example.domain.model.AssistantNoteCategory
import com.example.domain.model.AssistantNoteItem
import com.example.domain.model.HealthLogEntry
import com.example.domain.model.HealthMetricType
import com.example.domain.model.ReminderItem
import com.example.domain.model.ReminderType
import com.example.domain.repository.AssistantDataRepository
import com.example.domain.repository.ReminderRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

private const val TAG = "SalihaToolExecutor"

/**
 * Araç çağrısının model cevabını ve kullanıcıya gösterilecek kısa Türkçe bilgi şeridini taşır.
 */
data class ToolExecutionResult(
    val response: JsonObject,
    val userBannerMessage: String? = null
)

/**
 * Saliha'nın tüm süper asistan araçlarını yerel Room veritabanı, AlarmManager,
 * gerçek cihaz eylemleri ve ücretsiz açık API'ler (hava/namaz) üzerinde yürütür.
 */
@Singleton
class SalihaToolExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderRepository: ReminderRepository,
    private val assistantDataRepository: AssistantDataRepository,
    private val liveInfoClient: SalihaLiveInfoClient,
    private val deviceStatusMonitor: SalihaDeviceStatusMonitor
) {
    private val dateTimeFormatter = SimpleDateFormat("d MMMM HH:mm", Locale.forLanguageTag("tr-TR"))

    suspend fun execute(
        name: String,
        args: Map<String, JsonElement>
    ): ToolExecutionResult {
        Log.d(TAG, "Executing tool=$name args=$args")
        return when (name) {
            SalihaAssistantTools.TOOL_SCHEDULE_MEDICATION -> handleScheduleMedication(args)
            SalihaAssistantTools.TOOL_SAVE_APPOINTMENT -> handleSaveAppointment(args)
            SalihaAssistantTools.TOOL_CREATE_REMINDER -> handleCreateReminder(args)
            SalihaAssistantTools.TOOL_LIST_REMINDERS -> handleListReminders()
            SalihaAssistantTools.TOOL_CANCEL_REMINDER -> handleCancelReminder(args)
            SalihaAssistantTools.TOOL_OPEN_YOUTUBE -> handleOpenYouTube(args)
            SalihaAssistantTools.TOOL_ADD_NOTE -> handleAddNote(args)
            SalihaAssistantTools.TOOL_LIST_NOTES -> handleListNotes(args)
            SalihaAssistantTools.TOOL_LOG_HEALTH_EXPENSE -> handleLogHealthOrExpense(args)
            SalihaAssistantTools.TOOL_DAILY_SUMMARY -> handleDailySummary()
            SalihaAssistantTools.TOOL_DEVICE_ACTION -> handleDeviceAction(args)
            SalihaAssistantTools.TOOL_GET_WEATHER -> handleGetWeather(args)
            SalihaAssistantTools.TOOL_GET_PRAYER_TIMES -> handleGetPrayerTimes(args)
            else -> ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", false)
                    put("error", "Bilinmeyen araç: $name")
                }
            )
        }
    }

    private suspend fun handleScheduleMedication(args: Map<String, JsonElement>): ToolExecutionResult {
        val title = args.stringArg("title")?.ifBlank { null } ?: "İlaç"
        val intervalHours = (args.doubleArg("intervalHours") ?: 8.0).coerceIn(0.25, 168.0)
        val intervalMinutes = (intervalHours * 60.0).roundToInt().coerceAtLeast(15)
        val firstDelayMinutes = args.intArg("firstDelayMinutes")?.coerceAtLeast(1) ?: intervalMinutes
        val stockCount = args.intArg("stockCount")?.takeIf { it >= 0 }
        val dosePerTake = (args.intArg("dosePerTake") ?: 1).coerceIn(1, 10)
        val notes = args.stringArg("notes").orEmpty()

        val triggerAt = System.currentTimeMillis() + firstDelayMinutes * 60_000L
        val item = ReminderItem(
            id = UUID.randomUUID().toString(),
            type = ReminderType.MEDICATION,
            title = title,
            notes = notes,
            nextTriggerAtMillis = triggerAt,
            intervalMinutes = intervalMinutes,
            isActive = true,
            remainingStock = stockCount,
            dosePerTake = dosePerTake
        )

        reminderRepository.saveReminder(item)
        ReminderScheduler.schedule(context, item)

        val nextTimeLabel = dateTimeFormatter.format(Date(triggerAt))
        val intervalText = item.formattedInterval()
        val stockHint = stockCount?.let { " (Kalan stok: $it)" }.orEmpty()
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("id", item.id)
                put("title", item.title)
                put("interval", intervalText)
                put("nextReminderAt", nextTimeLabel)
                put("message", "$title için $intervalText arka plan hatırlatması kuruldu$stockHint. İlk bildirim: $nextTimeLabel.")
            },
            userBannerMessage = "İlaç hatırlatması: $title ($intervalText)"
        )
    }

    private suspend fun handleSaveAppointment(args: Map<String, JsonElement>): ToolExecutionResult {
        val department = args.stringArg("department")?.ifBlank { null } ?: "Genel"
        val hospital = args.stringArg("hospital")?.ifBlank { null } ?: "Fark etmez"
        val title = args.stringArg("title")?.ifBlank { null } ?: "$department Randevusu"
        val nowCal = Calendar.getInstance()
        val year = args.intArg("year") ?: nowCal.get(Calendar.YEAR)
        val month = (args.intArg("month") ?: (nowCal.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        val day = (args.intArg("day") ?: nowCal.get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
        val hour = (args.intArg("hour") ?: 9).coerceIn(0, 23)
        val minute = (args.intArg("minute") ?: 0).coerceIn(0, 59)
        val remindBefore = (args.intArg("remindBeforeMinutes") ?: 60).coerceIn(0, 1440)
        val notes = args.stringArg("notes").orEmpty()

        val appointmentCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val appointmentTimeMs = appointmentCal.timeInMillis
        val rawTriggerMs = appointmentTimeMs - remindBefore * 60_000L
        val safeTriggerMs = if (rawTriggerMs > System.currentTimeMillis() + 60_000L) {
            rawTriggerMs
        } else {
            System.currentTimeMillis() + 60_000L
        }

        val combinedNotes = buildString {
            append("Randevu saati: ${dateTimeFormatter.format(Date(appointmentTimeMs))}")
            if (notes.isNotBlank()) {
                append(" • ")
                append(notes)
            }
        }

        val item = ReminderItem(
            id = UUID.randomUUID().toString(),
            type = ReminderType.APPOINTMENT,
            title = title,
            notes = combinedNotes,
            department = department,
            hospital = hospital,
            nextTriggerAtMillis = safeTriggerMs,
            intervalMinutes = 0,
            isActive = true
        )

        reminderRepository.saveReminder(item)
        ReminderScheduler.schedule(context, item)

        val appointmentLabel = dateTimeFormatter.format(Date(appointmentTimeMs))
        val reminderLabel = dateTimeFormatter.format(Date(safeTriggerMs))
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("id", item.id)
                put("message", "Randevu planı kaydedildi ($department, $hospital, $appointmentLabel). Hatırlatma: $reminderLabel. MHRS üzerinden doğrudan kayıt açılamadığı için Asistan Merkezi'nden tek dokunuşla takvime ekleyebilirsin.")
            },
            userBannerMessage = "Randevu planlandı: $department • $appointmentLabel"
        )
    }

    private suspend fun handleCreateReminder(args: Map<String, JsonElement>): ToolExecutionResult {
        val title = args.stringArg("title")?.ifBlank { null } ?: "Hatırlatma"
        val delayMinutes = (args.intArg("delayMinutes") ?: 60).coerceAtLeast(1)
        val repeatHours = (args.doubleArg("repeatHours") ?: 0.0).coerceIn(0.0, 168.0)
        val intervalMinutes = if (repeatHours > 0.0) (repeatHours * 60.0).roundToInt().coerceAtLeast(15) else 0
        val notes = args.stringArg("notes").orEmpty()

        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
        val item = ReminderItem(
            id = UUID.randomUUID().toString(),
            type = ReminderType.GENERAL,
            title = title,
            notes = notes,
            nextTriggerAtMillis = triggerAt,
            intervalMinutes = intervalMinutes,
            isActive = true
        )
        reminderRepository.saveReminder(item)
        ReminderScheduler.schedule(context, item)

        val nextLabel = dateTimeFormatter.format(Date(triggerAt))
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("id", item.id)
                put("message", "$title hatırlatması kuruldu (${item.formattedInterval()}, ilk bildirim: $nextLabel).")
            },
            userBannerMessage = "Hatırlatma kuruldu: $title"
        )
    }

    private suspend fun handleListReminders(): ToolExecutionResult {
        val active = reminderRepository.getActiveReminders()
        val array = JsonArray(
            active.map { item ->
                buildJsonObject {
                    put("id", item.id)
                    put("type", item.type.name)
                    put("title", item.title)
                    put("interval", item.formattedInterval())
                    item.remainingStock?.let { put("remainingStock", it) }
                    put("nextReminderAt", dateTimeFormatter.format(Date(item.nextTriggerAtMillis)))
                }
            }
        )
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("count", active.size)
                put("reminders", array)
            }
        )
    }

    private suspend fun handleCancelReminder(args: Map<String, JsonElement>): ToolExecutionResult {
        val id = args.stringArg("id")?.trim().orEmpty()
        val query = args.stringArg("titleQuery")?.trim().orEmpty()
        val active = reminderRepository.getActiveReminders()

        val target = when {
            id.isNotEmpty() -> active.firstOrNull { it.id == id }
            query.isNotEmpty() -> active.firstOrNull {
                it.title.contains(query, ignoreCase = true) ||
                    it.department.contains(query, ignoreCase = true) ||
                    it.hospital.contains(query, ignoreCase = true)
            }
            else -> null
        } ?: return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", false)
                put("message", "Eşleşen aktif hatırlatma bulunamadı.")
            }
        )

        ReminderScheduler.cancel(context, target.id)
        ReminderNotificationHelper.cancelNotification(context, target.id)
        reminderRepository.deleteReminder(target.id)
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("message", "${target.title} hatırlatması iptal edildi.")
            },
            userBannerMessage = "İptal edildi: ${target.title}"
        )
    }

    private fun handleOpenYouTube(args: Map<String, JsonElement>): ToolExecutionResult {
        val query = args.stringArg("query")?.trim().orEmpty()
        if (query.isEmpty()) {
            return ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", false)
                    put("message", "Açılacak video adı belirtilmedi.")
                }
            )
        }
        val launched = SalihaDeviceActions.openMusicOrMedia(context, query, preferredApp = "youtube")
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", launched)
                put("message", if (launched) "YouTube'da '$query' açılıyor. Not: Reklamlar Android/YouTube kuralları gereği otomatik geçilemez." else "YouTube açılamadı.")
            },
            userBannerMessage = if (launched) "YouTube açılıyor: $query" else null
        )
    }

    private suspend fun handleAddNote(args: Map<String, JsonElement>): ToolExecutionResult {
        val catRaw = args.stringArg("category")?.uppercase()?.trim().orEmpty()
        val category = runCatching { AssistantNoteCategory.valueOf(catRaw) }
            .getOrDefault(AssistantNoteCategory.QUICK_NOTE)
        val title = args.stringArg("title")?.trim().orEmpty()
        if (title.isEmpty()) {
            return ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", false)
                    put("message", "Kaydedilecek içerik boş olamaz.")
                }
            )
        }
        val detail = args.stringArg("detail")?.trim().orEmpty()
        val item = AssistantNoteItem(
            id = UUID.randomUUID().toString(),
            category = category,
            title = title,
            detail = detail
        )
        assistantDataRepository.saveNote(item)
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("id", item.id)
                put("category", category.labelTr)
                put("message", "${category.labelTr} listesine eklendi: $title")
            },
            userBannerMessage = "${category.labelTr}: $title"
        )
    }

    private suspend fun handleListNotes(args: Map<String, JsonElement>): ToolExecutionResult {
        val catRaw = args.stringArg("category")?.uppercase()?.trim().orEmpty()
        val items = if (catRaw.isNotEmpty()) {
            val cat = runCatching { AssistantNoteCategory.valueOf(catRaw) }.getOrNull()
            if (cat != null) assistantDataRepository.getNotesByCategory(cat) else emptyList()
        } else {
            AssistantNoteCategory.entries.flatMap { assistantDataRepository.getNotesByCategory(it) }.take(25)
        }
        val array = JsonArray(
            items.map { n ->
                buildJsonObject {
                    put("category", n.category.labelTr)
                    put("title", n.title)
                    put("detail", n.detail)
                    put("done", n.isDone)
                }
            }
        )
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("count", items.size)
                put("notes", array)
            }
        )
    }

    private suspend fun handleLogHealthOrExpense(args: Map<String, JsonElement>): ToolExecutionResult {
        val metricRaw = args.stringArg("metricType")?.uppercase()?.trim().orEmpty()
        val metric = runCatching { HealthMetricType.valueOf(metricRaw) }
            .getOrDefault(HealthMetricType.WATER_ML)
        val primary = args.doubleArg("primaryValue") ?: 0.0
        val secondary = args.doubleArg("secondaryValue")
        val note = args.stringArg("note")?.trim().orEmpty()

        val entry = HealthLogEntry(
            id = UUID.randomUUID().toString(),
            metricType = metric,
            primaryValue = primary,
            secondaryValue = secondary,
            note = note
        )
        assistantDataRepository.saveHealthLog(entry)
        val formatted = entry.formattedValue()
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("metric", metric.labelTr)
                put("value", formatted)
                put("message", "${metric.labelTr} kaydedildi: $formatted")
            },
            userBannerMessage = "${metric.labelTr}: $formatted"
        )
    }

    private suspend fun handleDailySummary(): ToolExecutionResult {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val activeReminders = reminderRepository.getActiveReminders()
        val todayLogs = assistantDataRepository.getHealthLogsSince(startOfDay)
        val waterToday = todayLogs.filter { it.metricType == HealthMetricType.WATER_ML }.sumOf { it.primaryValue }.toInt()
        val expenseToday = todayLogs.filter { it.metricType == HealthMetricType.EXPENSE_TRY }.sumOf { it.primaryValue }.toInt()
        val shoppingCount = assistantDataRepository.getNotesByCategory(AssistantNoteCategory.SHOPPING).count { !it.isDone }
        val todoCount = assistantDataRepository.getNotesByCategory(AssistantNoteCategory.TODO).count { !it.isDone }

        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("activeReminders", activeReminders.size)
                put("reminderTitles", activeReminders.take(6).joinToString(", ") { it.title })
                put("waterTodayMl", waterToday)
                put("expenseTodayTry", expenseToday)
                put("pendingShopping", shoppingCount)
                put("pendingTodos", todoCount)
            }
        )
    }

    private fun handleDeviceAction(args: Map<String, JsonElement>): ToolExecutionResult {
        val action = args.stringArg("action")?.lowercase()?.trim().orEmpty()
        val value = args.stringArg("value")?.trim().orEmpty()
        val extra = args.stringArg("extra")?.trim().orEmpty()
        val hour = args.intArg("hour") ?: 8
        val minute = args.intArg("minute") ?: 0
        val seconds = args.intArg("seconds") ?: 300

        if (action == "get_battery_status") {
            val (percent, charging) = deviceStatusMonitor.getBatterySummary()
            val chargeText = if (charging) "şarj oluyor" else if (percent <= 15) "şarja takılması önerilir" else "pil üzerinde"
            return ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", true)
                    put("batteryPercent", percent)
                    put("isCharging", charging)
                    put("message", "Telefonun şarjı %$percent ($chargeText).")
                },
                userBannerMessage = "Şarj: %$percent"
            )
        }

        if (action == "call_contact") {
            if (value.isBlank()) {
                return ToolExecutionResult(
                    response = buildJsonObject {
                        put("ok", false)
                        put("message", "Kimi arayacağımı belirtmedin.")
                    }
                )
            }
            if (value.any { it.isDigit() } && value.filter { it.isDigit() }.length >= 7) {
                val (direct, opened) = SalihaDeviceActions.placePhoneCallOrDial(context, value)
                return ToolExecutionResult(
                    response = buildJsonObject {
                        put("ok", opened)
                        put("directCall", direct)
                        put("message", when {
                            direct -> "$value doğrudan aranıyor."
                            opened -> "Arama ekranında $value hazırlandı. Doğrudan aramak için Asistan Merkezi'nden Telefon iznini açabilirsin."
                            else -> "Arama başlatılamadı."
                        })
                    },
                    userBannerMessage = if (opened) (if (direct) "Aranıyor: $value" else "Arama hazır: $value") else null
                )
            }
            if (!SalihaDeviceActions.hasContactsPermission(context)) {
                return ToolExecutionResult(
                    response = buildJsonObject {
                        put("ok", false)
                        put("needsPermission", "READ_CONTACTS")
                        put("message", "Rehberden kişi arayabilmem için Asistan Merkezi → Araçlar & Tema bölümünden 'Rehber & Arama İzni' vermen gerekiyor.")
                    },
                    userBannerMessage = "Rehber izni gerekli (Asistan Merkezi)"
                )
            }
            val matches = SalihaDeviceActions.findContactMatches(context, value)
            if (matches.isEmpty()) {
                return ToolExecutionResult(
                    response = buildJsonObject {
                        put("ok", false)
                        put("message", "Rehberde '$value' ile eşleşen kişi bulunamadı.")
                    }
                )
            }
            if (matches.size > 1) {
                val listText = matches.joinToString(", ") { "${it.name} (${it.phoneNumber})" }
                return ToolExecutionResult(
                    response = buildJsonObject {
                        put("ok", false)
                        put("multipleMatches", true)
                        put("message", "Birden fazla kişi bulundu: $listText. Hangisini arayayım?")
                    }
                )
            }
            val target = matches.first()
            val (direct, opened) = SalihaDeviceActions.placePhoneCallOrDial(context, target.phoneNumber)
            return ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", opened)
                    put("directCall", direct)
                    put("contactName", target.name)
                    put("phoneNumber", target.phoneNumber)
                    put("message", when {
                        direct -> "${target.name} (${target.phoneNumber}) doğrudan aranıyor."
                        opened -> "${target.name} (${target.phoneNumber}) arama ekranında açıldı. Doğrudan aramak için Asistan Merkezi'nden Arama iznini açabilirsin."
                        else -> "${target.name} aranamadı."
                    })
                },
                userBannerMessage = if (opened) (if (direct) "Aranıyor: ${target.name}" else "Arama hazır: ${target.name}") else null
            )
        }

        if (action == "dial_phone") {
            val (direct, opened) = SalihaDeviceActions.placePhoneCallOrDial(context, value)
            return ToolExecutionResult(
                response = buildJsonObject {
                    put("ok", opened)
                    put("directCall", direct)
                    put("message", when {
                        direct -> "$value doğrudan aranıyor."
                        opened -> "Arama ekranında $value hazırlandı."
                        else -> "Arama başlatılamadı."
                    })
                },
                userBannerMessage = if (opened) (if (direct) "Aranıyor: $value" else "Arama hazır: $value") else null
            )
        }

        val ok = when (action) {
            "alarm" -> SalihaDeviceActions.setAlarm(context, hour, minute, extra.ifBlank { value })
            "timer" -> SalihaDeviceActions.setTimer(context, seconds, extra.ifBlank { value })
            "flashlight_on" -> SalihaDeviceActions.setTorch(context, true)
            "flashlight_off" -> SalihaDeviceActions.setTorch(context, false)
            "whatsapp_draft" -> SalihaDeviceActions.openWhatsAppDraft(context, value, extra.ifBlank { value })
            "open_maps" -> SalihaDeviceActions.openMapsSearch(context, value, navigate = true)
            "find_pharmacy" -> SalihaDeviceActions.openMapsSearch(context, "nöbetçi eczane ${value}".trim())
            "open_music" -> SalihaDeviceActions.openMusicOrMedia(context, value, preferredApp = extra)
            "sound_settings" -> SalihaDeviceActions.openSoundSettings(context)
            "open_wifi" -> SalihaDeviceActions.openWifiPanel(context)
            "open_mobile_data" -> SalihaDeviceActions.openMobileDataPanel(context)
            "open_internet" -> SalihaDeviceActions.openInternetPanel(context)
            "open_app" -> SalihaDeviceActions.openAppByName(context, value)
            else -> false
        }

        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", ok)
                put("action", action)
                put("message", if (ok) "İşlem başlatıldı: $action" else "Bu cihazda işlem başlatılamadı: $action")
            },
            userBannerMessage = if (ok) "Çalıştırıldı: ${value.ifBlank { action }}" else null
        )
    }

    private suspend fun handleGetWeather(args: Map<String, JsonElement>): ToolExecutionResult {
        val city = args.stringArg("city")?.ifBlank { null } ?: "İstanbul"
        val snap = liveInfoClient.fetchWeather(city) ?: return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", false)
                put("message", "$city için hava durumu şu an alınamadı.")
            }
        )
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("city", snap.city)
                put("temperatureC", snap.temperatureC)
                put("windKmh", snap.windKmh)
                snap.rainChancePercent?.let { put("rainChancePercent", it) }
                put("summary", snap.summary)
                put("message", "${snap.city}: ${snap.temperatureC.roundToInt()}°C, ${snap.summary}, rüzgar ${snap.windKmh.roundToInt()} km/sa${snap.rainChancePercent?.let { ", yağış ihtimali %$it" }.orEmpty()}.")
            }
        )
    }

    private suspend fun handleGetPrayerTimes(args: Map<String, JsonElement>): ToolExecutionResult {
        val city = args.stringArg("city")?.ifBlank { null } ?: "İstanbul"
        val snap = liveInfoClient.fetchPrayerTimes(city) ?: return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", false)
                put("message", "$city için namaz vakitleri şu an alınamadı.")
            }
        )
        return ToolExecutionResult(
            response = buildJsonObject {
                put("ok", true)
                put("city", snap.city)
                put("imsak", snap.fajr)
                put("gunes", snap.sunrise)
                put("ogle", snap.dhuhr)
                put("ikindi", snap.asr)
                put("aksam", snap.maghrib)
                put("yatsi", snap.isha)
                put("message", "${snap.city} namaz vakitleri — İmsak: ${snap.fajr}, Güneş: ${snap.sunrise}, Öğle: ${snap.dhuhr}, İkindi: ${snap.asr}, Akşam: ${snap.maghrib}, Yatsı: ${snap.isha}.")
            }
        )
    }

    private fun Map<String, JsonElement>.stringArg(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun Map<String, JsonElement>.intArg(key: String): Int? =
        (this[key] as? JsonPrimitive)?.let { prim ->
            prim.intOrNull ?: prim.doubleOrNull?.roundToInt() ?: prim.contentOrNull?.toIntOrNull()
        }

    private fun Map<String, JsonElement>.doubleArg(key: String): Double? =
        (this[key] as? JsonPrimitive)?.let { prim ->
            prim.doubleOrNull ?: prim.contentOrNull?.replace(',', '.')?.toDoubleOrNull()
        }
}
