package com.example.core.assistant

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat

private const val TAG = "SalihaDeviceActions"

/**
 * Sıfır riskli/standart Android Intent'leri ve donanım API'leriyle gerçek cihaz kontrolü:
 * alarm, zamanlayıcı, el feneri, telefon arama ekranı, WhatsApp taslağı, harita/eczane,
 * müzik/radyo, ses/rahatsız etme ayarları ve uygulama açıcı.
 */
object SalihaDeviceActions {

    fun setTorch(context: Context, enabled: Boolean): Boolean {
        return runCatching {
            val manager = context.getSystemService(CameraManager::class.java) ?: return false
            val torchId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            manager.setTorchMode(torchId, enabled)
            true
        }.onFailure { Log.w(TAG, "Torch toggle failed", it) }.getOrDefault(false)
    }

    fun setAlarm(context: Context, hour: Int, minute: Int, message: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Saliha Alarmı" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, intent)
    }

    fun setTimer(context: Context, seconds: Int, message: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceIn(5, 86_400))
            putExtra(AlarmClock.EXTRA_MESSAGE, message.ifBlank { "Saliha Zamanlayıcı" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, intent)
    }

    data class ContactMatch(val name: String, val phoneNumber: String)

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    fun hasCallPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

    fun findContactMatches(context: Context, query: String): List<ContactMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !hasContactsPermission(context)) return emptyList()
        val matches = mutableListOf<ContactMatch>()
        val seenNumbers = mutableSetOf<String>()
        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val selectionArgs = arrayOf("%$trimmed%")
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && matches.size < 5) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val rawNum = cursor.getString(numIdx)?.trim().orEmpty()
                    val normalized = rawNum.filter { it.isDigit() || it == '+' }
                    if (name.isNotEmpty() && normalized.isNotEmpty() && seenNumbers.add(normalized)) {
                        matches.add(ContactMatch(name = name, phoneNumber = normalized))
                    }
                }
            }
        }.onFailure { Log.w(TAG, "Contact search failed", it) }
        return matches
    }

    fun openDialer(context: Context, phoneNumber: String): Boolean {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, intent)
    }

    /**
     * CALL_PHONE izni verilmişse aramayı doğrudan başlatır; aksi halde güvenli biçimde
     * arama ekranını (ACTION_DIAL) açar.
     * @return Pair(doğrudanArandıMı, işlemBaşarılıMı)
     */
    fun placePhoneCallOrDial(context: Context, phoneNumber: String): Pair<Boolean, Boolean> {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleaned.isEmpty()) return false to false
        if (hasCallPermission(context)) {
            val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleaned")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(context, callIntent)) return true to true
        }
        return false to openDialer(context, cleaned)
    }

    fun openWhatsAppDraft(context: Context, phone: String, message: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        val encoded = Uri.encode(message)
        val url = if (digits.isNotBlank()) {
            "https://api.whatsapp.com/send?phone=$digits&text=$encoded"
        } else {
            "https://api.whatsapp.com/send?text=$encoded"
        }
        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafe(context, waIntent)) return true
        return shareText(context, message)
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Paylaş"): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, chooser)
    }

    fun openMapsSearch(context: Context, query: String, navigate: Boolean = false): Boolean {
        val encoded = Uri.encode(query)
        val navIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(if (navigate) "google.navigation:q=$encoded" else "geo:0,0?q=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafe(context, navIntent)) return true
        val webMaps = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, webMaps)
    }

    fun openMusicOrMedia(context: Context, query: String, preferredApp: String = ""): Boolean {
        val pm = context.packageManager
        val targetPackage = when {
            preferredApp.contains("spotify", ignoreCase = true) -> "com.spotify.music"
            preferredApp.contains("music", ignoreCase = true) -> "com.google.android.apps.youtube.music"
            else -> "com.google.android.youtube"
        }
        val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(targetPackage)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (playIntent.resolveActivity(pm) != null && startSafe(context, playIntent)) return true

        val ytSearch = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, ytSearch)
    }

    fun openSoundSettings(context: Context): Boolean {
        val dndIntent = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, dndIntent)
    }

    fun openWifiPanel(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val panel = Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(context, panel)) return true
        }
        val settings = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, settings)
    }

    fun openMobileDataPanel(context: Context): Boolean {
        val dataSettings = Intent(Settings.ACTION_DATA_ROAMING_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafe(context, dataSettings)) return true
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val panel = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(context, panel)) return true
        }
        val wireless = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(context, wireless)
    }

    fun openInternetPanel(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val panel = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(context, panel)) return true
        }
        return openWifiPanel(context)
    }

    fun openAppByName(context: Context, appName: String): Boolean {
        val lower = appName.lowercase().trim()
        val pm = context.packageManager
        val intent = when {
            "kamera" in lower || "camera" in lower -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "harita" in lower || "maps" in lower -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
            "takvim" in lower || "calendar" in lower -> Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time"))
            "saat" in lower || "alarm" in lower -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            "ayar" in lower || "settings" in lower -> Intent(Settings.ACTION_SETTINGS)
            "hesap" in lower || "calculator" in lower -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            "galeri" in lower || "foto" in lower -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
            "mesaj" in lower || "sms" in lower -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
            "tarayıcı" in lower || "chrome" in lower || "internet" in lower -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            "youtube" in lower -> pm.getLaunchIntentForPackage("com.google.android.youtube")
            "whatsapp" in lower -> pm.getLaunchIntentForPackage("com.whatsapp")
            "spotify" in lower -> pm.getLaunchIntentForPackage("com.spotify.music")
            "instagram" in lower -> pm.getLaunchIntentForPackage("com.instagram.android")
            else -> null
        } ?: return false

        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return startSafe(context, intent)
    }

    private fun startSafe(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.onFailure {
            Log.w(TAG, "Unable to launch intent=$intent", it)
        }.getOrDefault(false)
}
