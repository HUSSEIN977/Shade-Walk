package com.um.coolspot.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CurrentHeat(
    val time: String,
    val temperatureC: Double,
    val humidity: Double,
    val uvIndex: Double,
    val weatherCode: Int
) {
    val heatIndex: Double get() = heatIndexC(temperatureC, humidity)
    val hour: Int get() = time.substringAfter('T').take(2).toIntOrNull() ?: 12
}

data class HourlyHeat(val time: String, val heatIndex: Double, val uvIndex: Double, val rainChance: Int) {
    val hour: Int get() = time.substringAfter('T').take(2).toIntOrNull() ?: 0
}

data class HeatReport(val current: CurrentHeat, val next12Hours: List<HourlyHeat>)

/** Live weather for the UM campus from Open-Meteo (free, no API key). */
class WeatherRepository {

    suspend fun fetch(): HeatReport = withContext(Dispatchers.IO) {
        val json = JSONObject(
            httpGet(
                "https://api.open-meteo.com/v1/forecast?latitude=3.1205&longitude=101.6545" +
                    "&current=temperature_2m,relative_humidity_2m,uv_index,weather_code" +
                    "&hourly=temperature_2m,relative_humidity_2m,uv_index,precipitation_probability" +
                    "&forecast_hours=12&timezone=Asia%2FKuala_Lumpur"
            )
        )
        val c = json.getJSONObject("current")
        val current = CurrentHeat(
            c.getString("time"),
            c.getDouble("temperature_2m"),
            c.getDouble("relative_humidity_2m"),
            c.optDouble("uv_index", 0.0),
            c.optInt("weather_code", 0)
        )
        val h = json.getJSONObject("hourly")
        val times = h.getJSONArray("time")
        val temps = h.getJSONArray("temperature_2m")
        val humidity = h.getJSONArray("relative_humidity_2m")
        val uv = h.getJSONArray("uv_index")
        val rain = h.getJSONArray("precipitation_probability")
        val hours = (0 until times.length()).map { i ->
            HourlyHeat(
                times.getString(i),
                heatIndexC(temps.getDouble(i), humidity.getDouble(i)),
                uv.optDouble(i, 0.0),
                rain.optInt(i, 0)
            )
        }
        HeatReport(current, hours)
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

/** True when the current weather code is any kind of drizzle, rain, showers or thunderstorm. */
fun isRainy(code: Int): Boolean = code in setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)

/** Symbol for the current sky, so it never shows a sun at night or under cloud. */
fun weatherIcon(code: Int, hour: Int): String = when {
    isRainy(code) -> "🌧"
    code == 3 || code == 45 || code == 48 -> "☁"
    hour !in 7..18 -> "🌙"
    else -> "☀"
}

fun describeWeatherCode(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55 -> "Drizzle"
    61 -> "Light rain"
    63 -> "Rain"
    65 -> "Heavy rain"
    80, 81 -> "Showers"
    82 -> "Violent showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Unsettled"
}
