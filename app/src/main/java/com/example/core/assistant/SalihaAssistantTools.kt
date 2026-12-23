package com.example.core.assistant

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saliha'nın süper kişisel asistan araç tanımları (50 özelliğin tamamını kapsar).
 * Hem yazılı sohbette hem de Saliha Live ve Mini Mod gerçek zamanlı sesli modda çalışır.
 */
object SalihaAssistantTools {

    const val TOOL_SCHEDULE_MEDICATION = "schedule_medication_reminder"
    const val TOOL_SAVE_APPOINTMENT = "save_appointment_plan"
    const val TOOL_CREATE_REMINDER = "create_reminder"
    const val TOOL_LIST_REMINDERS = "list_active_reminders"
    const val TOOL_CANCEL_REMINDER = "cancel_reminder"
    const val TOOL_OPEN_YOUTUBE = "open_youtube_video"
    const val TOOL_ADD_NOTE = "add_assistant_note"
    const val TOOL_LIST_NOTES = "list_assistant_notes"
    const val TOOL_LOG_HEALTH_EXPENSE = "log_health_or_expense"
    const val TOOL_DAILY_SUMMARY = "get_daily_summary"
    const val TOOL_DEVICE_ACTION = "device_action"
    const val TOOL_GET_WEATHER = "get_weather"
    const val TOOL_GET_PRAYER_TIMES = "get_prayer_times"

    val declarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = TOOL_SCHEDULE_MEDICATION,
            description = "Düzenli ilaç hatırlatması kurar (isteğe bağlı kutu/hap stok takibiyle).",
            parameters = mapOf(
                "title" to Schema.string("İlacın adı."),
                "intervalHours" to Schema.double("Tekrar aralığı saat cinsinden (ör. 8, 12, 24)."),
                "firstDelayMinutes" to Schema.integer("İlk hatırlatmanın kaç dakika sonra çalacağı."),
                "stockCount" to Schema.integer("Kutudaki kalan hap/doz sayısı (opsiyonel)."),
                "dosePerTake" to Schema.integer("Her seferde alınan adet (varsayılan 1)."),
                "notes" to Schema.string("İsteğe bağlı doz veya kullanım notu.")
            ),
            optionalParameters = listOf("firstDelayMinutes", "stockCount", "dosePerTake", "notes")
        ),
        FunctionDeclaration(
            name = TOOL_SAVE_APPOINTMENT,
            description = "Tarih, bölüm ve hastane netleşince randevu planını kaydedip arka plan hatırlatması kurar.",
            parameters = mapOf(
                "title" to Schema.string("Randevunun kısa başlığı."),
                "department" to Schema.string("Bölüm veya poliklinik adı."),
                "hospital" to Schema.string("Hastane adı veya 'Fark etmez'."),
                "year" to Schema.integer("Randevu yılı."),
                "month" to Schema.integer("Randevu ayı (1-12)."),
                "day" to Schema.integer("Randevu günü (1-31)."),
                "hour" to Schema.integer("Randevu saati (0-23)."),
                "minute" to Schema.integer("Randevu dakikası (0-59)."),
                "remindBeforeMinutes" to Schema.integer("Kaç dakika önce hatırlatılacağı (varsayılan 60)."),
                "notes" to Schema.string("İsteğe bağlı not.")
            ),
            optionalParameters = listOf("remindBeforeMinutes", "notes")
        ),
        FunctionDeclaration(
            name = TOOL_CREATE_REMINDER,
            description = "Su içme, uyku/esneme, 20-20-20 göz molası, fatura, kira, abonelik, doğum günü, araç muayene/sigorta, ev temizliği, garanti bitişi veya namaz gibi her türlü tekli/tekrarlı hatırlatmayı kurar.",
            parameters = mapOf(
                "title" to Schema.string("Hatırlatma başlığı."),
                "delayMinutes" to Schema.integer("İlk hatırlatmanın kaç dakika sonra çalacağı."),
                "repeatHours" to Schema.double("Tekrarlıysa saat aralığı; tek seferlikse 0."),
                "notes" to Schema.string("İsteğe bağlı açıklama.")
            ),
            optionalParameters = listOf("repeatHours", "notes")
        ),
        FunctionDeclaration(
            name = TOOL_LIST_REMINDERS,
            description = "Kayıtlı aktif ilaç, randevu ve genel hatırlatmaları listeler.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = TOOL_CANCEL_REMINDER,
            description = "Aktif bir hatırlatmayı kimliğine veya adına göre iptal eder.",
            parameters = mapOf(
                "id" to Schema.string("Hatırlatma kimliği."),
                "titleQuery" to Schema.string("Hatırlatma adında geçen kelime.")
            ),
            optionalParameters = listOf("id", "titleQuery")
        ),
        FunctionDeclaration(
            name = TOOL_OPEN_YOUTUBE,
            description = "YouTube'da belirtilen dizi, bölüm, şarkı veya videoyu açıp oynatır.",
            parameters = mapOf(
                "query" to Schema.string("Aranıp oynatılacak video/dizi/şarkı adı.")
            )
        ),
        FunctionDeclaration(
            name = TOOL_ADD_NOTE,
            description = "Alışveriş listesi, yapılacaklar, hızlı not, seyahat/valiz, semptom, bebek bakımı, kargo, garanti/fiş, park yeri veya bilgi kartı (flashcard) kaydeder.",
            parameters = mapOf(
                "category" to Schema.string("Kategori: SHOPPING, TODO, QUICK_NOTE, TRAVEL, SYMPTOM, BABY_CARE, CARGO, WARRANTY, PARKING veya FLASHCARD."),
                "title" to Schema.string("Kayıt başlığı veya alınacak ürün / semptom / soru."),
                "detail" to Schema.string("İsteğe bağlı detay, miktar, cevap veya park açıklaması.")
            ),
            optionalParameters = listOf("detail")
        ),
        FunctionDeclaration(
            name = TOOL_LIST_NOTES,
            description = "Kayıtlı alışveriş, yapılacaklar, notlar, semptomlar, park yeri, kargo veya bilgi kartlarını listeler.",
            parameters = mapOf(
                "category" to Schema.string("İsteğe bağlı kategori filtresi (boşsa tümünü getirir).")
            ),
            optionalParameters = listOf("category")
        ),
        FunctionDeclaration(
            name = TOOL_LOG_HEALTH_EXPENSE,
            description = "Tansiyon, şeker, nabız, su (ml), kalori, uyku saati veya harcama (TL) kaydı ekler.",
            parameters = mapOf(
                "metricType" to Schema.string("BLOOD_PRESSURE, BLOOD_SUGAR, HEART_RATE, WATER_ML, CALORIES, EXPENSE_TRY veya SLEEP_HOURS."),
                "primaryValue" to Schema.double("Ana sayısal değer (ör. büyük tansiyon 120, su 250, harcama 450)."),
                "secondaryValue" to Schema.double("İkinci değer (yalnızca tansiyonda küçük tansiyon ör. 80)."),
                "note" to Schema.string("İsteğe bağlı açıklama (ör. 'Market alışverişi', 'Sabah açlık').")
            ),
            optionalParameters = listOf("secondaryValue", "note")
        ),
        FunctionDeclaration(
            name = TOOL_DAILY_SUMMARY,
            description = "Bugünkü aktif hatırlatmalar, içilen su, harcama toplamı, yapılacaklar ve alışveriş listesiyle sabah/akşam özeti üretir.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = TOOL_DEVICE_ACTION,
            description = "Gerçek cihaz kontrolü yapar: alarm kurma, mutfak/çay/pomodoro zamanlayıcı, el feneri aç/kapat, numara veya rehberdeki kişiyi arama (call_contact / dial_phone), WhatsApp mesaj taslağı, haritada rota/nöbetçi eczane bulma, Spotify/YouTube Music/radyo açma, ses/rahatsız etme ayarları, WiFi/mobil veri/internet paneli açma, pil/şarj yüzdesi öğrenme veya uygulama açma.",
            parameters = mapOf(
                "action" to Schema.string("alarm, timer, flashlight_on, flashlight_off, call_contact, dial_phone, whatsapp_draft, open_maps, find_pharmacy, open_music, sound_settings, open_wifi, open_mobile_data, open_internet, get_battery_status veya open_app."),
                "value" to Schema.string("İşlem parametresi (telefon no, adres/mekân, şarkı/radyo adı, uygulama adı veya mesaj metni)."),
                "hour" to Schema.integer("Alarm saati (0-23)."),
                "minute" to Schema.integer("Alarm dakikası (0-59)."),
                "seconds" to Schema.integer("Zamanlayıcı süresi (saniye)."),
                "extra" to Schema.string("İsteğe bağlı ek metin (ör. WhatsApp mesajı veya alarm etiketi).")
            ),
            optionalParameters = listOf("value", "hour", "minute", "seconds", "extra")
        ),
        FunctionDeclaration(
            name = TOOL_GET_WEATHER,
            description = "Belirtilen şehrin anlık gerçek hava durumunu ve yağmur ihtimalini getirir.",
            parameters = mapOf(
                "city" to Schema.string("Şehir adı (ör. İstanbul, Ankara, İzmir).")
            )
        ),
        FunctionDeclaration(
            name = TOOL_GET_PRAYER_TIMES,
            description = "Belirtilen şehir için Diyanet metoduyla bugünkü namaz vakitlerini getirir.",
            parameters = mapOf(
                "city" to Schema.string("Şehir adı (ör. İstanbul, Konya, Bursa).")
            )
        )
    )

    val toolList: List<Tool> = listOf(Tool.functionDeclarations(declarations))

    /**
     * Güncel yerel tarih/saat bilgisini ve 50 özelliğin tamamına ait akış kurallarını sistem istemine ekler.
     */
    fun buildDynamicPersonaPrompt(basePrompt: String, isLiveVoice: Boolean): String {
        val formatter = SimpleDateFormat("d MMMM yyyy EEEE, HH:mm", Locale.forLanguageTag("tr-TR"))
        val nowFormatted = formatter.format(Date())

        return buildString {
            appendLine(basePrompt.trim())
            appendLine()
            appendLine("Şu anki yerel tarih ve saat: $nowFormatted")
            appendLine("SÜPER KİŞİSEL ASİSTAN KURALLARI:")
            appendLine("1. RANDEVU PLANLAMA: 'bana randevu al' denirse önce tarih/saat, bölüm/poliklinik ve hastane tercihini adım adım sor; tamamlanınca `save_appointment_plan` çağır. Doğrudan MHRS kaydı açılamadığını dürüstçe söyle, takvime tek dokunuşla eklenebileceğini belirt.")
            appendLine("2. İLAÇ & STOK TAKİBİ: Düzenli ilaç söylendiğinde adını, aralığını ve biliyorsa kutuda kalan hap sayısını alıp `schedule_medication_reminder` çağır. 'Aldım' dendikçe stok düşer.")
            appendLine("3. SAĞLIK, SU, KALORİ & BÜTÇE: Tansiyon, şeker, nabız, su (ml), kalori, uyku veya harcama (TL) söylendiğinde `log_health_or_expense` ile kaydet. Yemek fotoğrafı gelirse tahmini kalori ve besin özetini çıkarıp sor.")
            appendLine("4. LİSTE & NOTLAR: Alışveriş, yapılacaklar, hızlı not, seyahat/valiz, semptom, bebek bakımı, kargo, garanti/fiş, park yeri veya flashcard dendiğinde `add_assistant_note` çağır.")
            appendLine("5. CİHAZ & MEDYA: 'Annemi ara / Mehmet'i ara' gibi isimle arama isteklerinde `call_contact` çağır (numara verildiyse `dial_phone`). İzin eksikse Asistan Merkezi > Araçlar & Tema bölümünden 'Rehber & Arama İzni' verilmesini söyle. Normal GSM aramasında karşı tarafla yapay zeka sesiyle konuşulamayacağını dürüstçe belirt. Alarm, mutfak/fırın zamanlayıcı, el feneri, WhatsApp taslağı, harita/rota, nöbetçi eczane, Spotify/müzik/radyo, ses ayarları, WiFi/mobil veri/internet paneli, şarj/pil durumu veya uygulama açma isteklerinde `device_action` çağır. Android 10+ güvenlik kuralları gereği WiFi ve mobil veriyi doğrudan kapatıp açmak yerine ilgili sistem panelini açarsın. YouTube video/dizi/şarkı için `open_youtube_video` çağır (reklamların Android/YouTube kuralları gereği otomatik geçilemeyeceğini dürüstçe söyle).")
            appendLine("6. HAVA & NAMAZ & ÖZET: Hava durumu için `get_weather`, namaz vakitleri için `get_prayer_times`, 'bugünkü özetim / sabah özeti / akşam özeti' için `get_daily_summary` çağır.")
            appendLine("7. FOTOĞRAF & GÜNLÜK ZEKA: Tahlil/reçete fotoğrafı yüklenirse sade Türkçeyle açıklayıp doktora sorulacak soruları öner; yabancı yazı/menü/prospektüs fotoğrafında çevir; eldeki malzemelere göre adım adım yemek tarifi ver; hediye fikirleri, yabancı dil konuşma pratiği, bilgi kartları, profesyonel e-posta ve dilekçe taslakları hazırla.")
            if (isLiveVoice) {
                appendLine("8. SESLİ STİL: Her yanıtı 1-2 samimi, akıcı, kısa Türkçe cümleyle ver.")
            }
        }
    }
}
