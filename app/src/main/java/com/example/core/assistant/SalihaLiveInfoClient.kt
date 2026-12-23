package com.example.core.assistant

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "SalihaLiveInfoClient"

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Double,
    val windKmh: Double,
    val rainChancePercent: Int?,
    val summary: String
)

data class PrayerTimesSnapshot(
    val city: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String
)

/**
 * Anahtar gerektirmeyen ücretsiz açık API'lerle gerçek zamanlı hava durumu (Open-Meteo)
 * ve Diyanet metoduyla namaz vakitleri (AlAdhan) istemcisi.
 */
@Singleton
class SalihaLiveInfoClient @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeather(cityQuery: String): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim().ifBlank { "İstanbul" }
        runCatching {
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=${Uri.encode(cleanCity)}&count=1&language=tr&format=json"
            val geoJson = getJson(geoUrl) ?: return@withContext null
            val results = geoJson.optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity)

            val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,wind_speed_10m&hourly=precipitation_probability&forecast_days=1&timezone=auto"
            val wJson = getJson(weatherUrl) ?: return@withContext null
            val current = wJson.getJSONObject("current")
            val temp = current.getDouble("temperature_2m")
            val wind = current.optDouble("wind_speed_10m", 0.0)
            val code = current.optInt("weather_code", 0)
            val rainArr = wJson.optJSONObject("hourly")?.optJSONArray("precipitation_probability")
            val rain = rainArr?.let { arr ->
                var maxP = 0
                for (i in 0 until minOf(12, arr.length())) {
                    maxP = maxOf(maxP, arr.optInt(i, 0))
                }
                maxP
            }

            WeatherSnapshot(
                city = resolvedName,
                temperatureC = temp,
                windKmh = wind,
                rainChancePercent = rain,
                summary = weatherCodeToTurkish(code)
            )
        }.onFailure { Log.w(TAG, "fetchWeather failed for $cleanCity", it) }.getOrNull()
    }

    suspend fun fetchPrayerTimes(cityQuery: String): PrayerTimesSnapshot? = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim().ifBlank { "İstanbul" }
        runCatching {
            val url = "https://api.aladhan.com/v1/timingsByCity?city=${Uri.encode(cleanCity)}&country=Turkey&method=13"
            val json = getJson(url) ?: return@withContext null
            val timings = json.getJSONObject("data").getJSONObject("timings")
            PrayerTimesSnapshot(
                city = cleanCity,
                fajr = timings.optString("Fajr").take(5),
                sunrise = timings.optString("Sunrise").take(5),
                dhuhr = timings.optString("Dhuhr").take(5),
                asr = timings.optString("Asr").take(5),
                maghrib = timings.optString("Maghrib").take(5),
                isha = timings.optString("Isha").take(5)
            )
        }.onFailure { Log.w(TAG, "fetchPrayerTimes failed for $cleanCity", it) }.getOrNull()
    }

    private fun getJson(url: String): JSONObject? {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null
            return JSONObject(body)
        }
    }

    private fun weatherCodeToTurkish(code: Int): String = when (code) {
        0 -> "Açık ve güneşli"
        1, 2 -> "Az bulutlu"
        3 -> "Kapalı / çok bulutlu"
        45, 48 -> "Sisli"
        51, 53, 55 -> "Çiseleyen yağmur"
        61, 63, 65 -> "Yağmurlu"
        71, 73, 75 -> "Kar yağışlı"
        80, 81, 82 -> "Sağanak yağışlı"
        95, 96, 99 -> "Gök gürültülü fırtına"
        else -> "Değişken hava"
    }
}
