package com.irsyadlabs.espbridge.data.weather

import com.irsyadlabs.espbridge.core.model.ChronosDailyWeather
import com.irsyadlabs.espbridge.core.model.ChronosHourlyWeather
import com.irsyadlabs.espbridge.core.model.WeatherState
import com.irsyadlabs.espbridge.data.local.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

class WeatherRepository(private val settingsRepository: SettingsRepository) {
    suspend fun fetch(latitude: Double, longitude: Double, label: String = "Current location"): WeatherState =
        withContext(Dispatchers.IO) {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$latitude&longitude=$longitude" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code,surface_pressure" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                    "&hourly=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,uv_index" +
                    "&forecast_days=7" +
                    "&timezone=auto"
            )
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val current = root.getJSONObject("current")
                val temp = current.getDouble("temperature_2m")
                val humidity = current.optInt("relative_humidity_2m")
                val pressure = current.optDouble("surface_pressure", 1013.0).roundToInt()
                val condition = weatherCodeToCondition(current.optInt("weather_code"))
                val now = System.currentTimeMillis()

                val dailyForecast = parseDaily(root.optJSONObject("daily"), temp.roundToInt())
                val hourlyForecast = parseHourly(root.optJSONObject("hourly"))
                val currentUv = hourlyForecast.firstOrNull()?.uv ?: 0

                settingsRepository.cacheWeather(temp, condition, label, now)
                WeatherState(
                    temperatureC = temp,
                    condition = condition,
                    humidity = humidity,
                    locationLabel = label,
                    updatedAt = now,
                    isCached = false,
                    uvIndex = currentUv,
                    pressureHpa = pressure,
                    dailyForecast = dailyForecast,
                    hourlyForecast = hourlyForecast
                )
            } finally {
                connection.disconnect()
            }
        }

    private fun parseDaily(daily: JSONObject?, currentTemp: Int): List<ChronosDailyWeather> {
        if (daily == null) return emptyList()
        val codes = daily.optJSONArray("weather_code") ?: return emptyList()
        val highs = daily.optJSONArray("temperature_2m_max") ?: return emptyList()
        val lows = daily.optJSONArray("temperature_2m_min") ?: return emptyList()
        val count = minOf(codes.length(), highs.length(), lows.length(), 7)
        return (0 until count).map { i ->
            val high = highs.optDouble(i, currentTemp.toDouble()).roundToInt()
            val low = lows.optDouble(i, currentTemp.toDouble()).roundToInt()
            val avg = if (i == 0) currentTemp else ((high + low) / 2.0).roundToInt()
            ChronosDailyWeather(
                temp = avg,
                high = high,
                low = low,
                condition = weatherCodeToCondition(codes.optInt(i))
            )
        }
    }

    private fun parseHourly(hourly: JSONObject?): List<ChronosHourlyWeather> {
        if (hourly == null) return emptyList()
        val temps = hourly.optJSONArray("temperature_2m") ?: return emptyList()
        val hums = hourly.optJSONArray("relative_humidity_2m")
        val codes = hourly.optJSONArray("weather_code")
        val winds = hourly.optJSONArray("wind_speed_10m")
        val uvs = hourly.optJSONArray("uv_index")
        val count = minOf(temps.length(), 24)
        return (0 until count).map { h ->
            ChronosHourlyWeather(
                hour = h,
                temp = temps.optDouble(h, 0.0).roundToInt(),
                windKmh = winds?.optDouble(h, 0.0)?.roundToInt() ?: 0,
                humidity = hums?.optInt(h, 0) ?: 0,
                uv = uvs?.optDouble(h, 0.0)?.roundToInt() ?: 0,
                condition = weatherCodeToCondition(codes?.optInt(h) ?: 0)
            )
        }
    }

    private fun weatherCodeToCondition(code: Int): String = when (code) {
        0 -> "sunny"
        1, 2 -> "partly_cloudy"
        3 -> "cloudy"
        45, 48 -> "fog"
        in 51..67, in 80..82 -> "rain"
        in 71..77, 85, 86 -> "snow"
        in 95..99 -> "storm"
        else -> "unknown"
    }
}
