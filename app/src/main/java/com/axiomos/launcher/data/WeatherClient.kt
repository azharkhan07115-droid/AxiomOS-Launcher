package com.axiomos.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Lightweight zero-API-key Open-Meteo HTTPS weather client.
 * Fails gracefully to cached/offline values when offline.
 */
object WeatherClient {
    suspend fun fetchWeather(city: String): WeatherState? = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(city.ifBlank { "New Delhi" }, "UTF-8")
            val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1")
            val geoJson = httpGet(geoUrl) ?: return@withContext null
            val results = JSONObject(geoJson).optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val place = results.getJSONObject(0)
            val lat = place.getDouble("latitude")
            val lon = place.getDouble("longitude")
            val name = place.optString("name", city)

            val wxUrl = URL(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
            )
            val wxJson = httpGet(wxUrl) ?: return@withContext null
            val current = JSONObject(wxJson).getJSONObject("current")
            val temp = current.getDouble("temperature_2m").roundToInt()
            val code = current.optInt("weather_code", 2)
            WeatherState(
                tempC = temp,
                condition = wmoToLabel(code),
                city = name,
                isLive = true,
            )
        }.getOrNull()
    }

    private fun httpGet(url: URL): String? {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "AxiomOS-Launcher/1.0")
        }
        return try {
            if (conn.responseCode == 200) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun wmoToLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Misty"
        51, 53, 55 -> "Light drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Partly cloudy"
    }
}
