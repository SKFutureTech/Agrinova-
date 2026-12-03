package com.example.data.remote

import com.example.data.local.CachedWeatherEntity
import com.example.data.local.CommunityAndCacheDao
import com.example.data.model.AppLanguage
import com.example.data.model.GeocodedLocation
import com.example.data.model.WeatherForecast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

sealed interface WeatherLoadResult {
    data class Success(val forecast: WeatherForecast) : WeatherLoadResult
    data class Error(val reason: WeatherErrorReason) : WeatherLoadResult
}

enum class WeatherErrorReason {
    NO_LOCATION,
    NETWORK_UNAVAILABLE
}

class WeatherService(
    private val httpClient: OkHttpClient,
    private val cacheDao: CommunityAndCacheDao
) {
    suspend fun geocodeVillage(village: String): GeocodedLocation? = withContext(Dispatchers.IO) {
        val trimmed = village.trim()
        if (trimmed.isEmpty()) return@withContext null
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=10&language=en&format=json"
        runCatching {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching null
                val inResults = mutableListOf<GeocodedLocation>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optString("country_code") == "IN") {
                        inResults.add(
                            GeocodedLocation(
                                name = o.optString("name"),
                                admin1 = o.optString("admin1"),
                                countryCode = o.optString("country_code"),
                                latitude = o.optDouble("latitude"),
                                longitude = o.optDouble("longitude")
                            )
                        )
                    }
                }
                inResults.firstOrNull { it.admin1.equals("Gujarat", ignoreCase = true) }
                    ?: inResults.firstOrNull()
            }
        }.getOrNull()
    }

    suspend fun fetchForecast(
        lat: Double,
        lon: Double,
        placeLabel: String,
        forceRefresh: Boolean
    ): WeatherLoadResult = withContext(Dispatchers.IO) {
        val locKey = "$lat,$lon"
        val cached = cacheDao.getCachedWeather(locKey)
        if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.fetchedAtMillis < 600_000L) {
            parseForecast(cached.payloadJson, placeLabel, cached.fetchedAtMillis, isOfflineCache = false)
                ?.let { return@withContext WeatherLoadResult.Success(it) }
        }

        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max" +
            "&hourly=temperature_2m,relative_humidity_2m,precipitation_probability,precipitation,wind_speed_10m" +
            "&past_days=3&forecast_days=10&timezone=auto&wind_speed_unit=kmh"

        val networkJson = runCatching {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull()

        if (networkJson != null) {
            val now = System.currentTimeMillis()
            val parsed = parseForecast(networkJson, placeLabel, now, isOfflineCache = false)
            if (parsed != null) {
                cacheDao.saveCachedWeather(
                    CachedWeatherEntity(
                        locationKey = locKey,
                        payloadJson = networkJson,
                        placeLabel = placeLabel,
                        fetchedAtMillis = now
                    )
                )
                return@withContext WeatherLoadResult.Success(parsed)
            }
        }

        if (cached != null) {
            parseForecast(cached.payloadJson, cached.placeLabel.ifBlank { placeLabel }, cached.fetchedAtMillis, isOfflineCache = true)
                ?.let { return@withContext WeatherLoadResult.Success(it) }
        }

        WeatherLoadResult.Error(WeatherErrorReason.NETWORK_UNAVAILABLE)
    }

    private fun parseForecast(
        json: String,
        placeLabel: String,
        fetchedAtMillis: Long,
        isOfflineCache: Boolean
    ): WeatherForecast? = runCatching {
        val root = JSONObject(json)
        val cur = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val hourly = root.getJSONObject("hourly")

        WeatherForecast(
            latitude = root.optDouble("latitude"),
            longitude = root.optDouble("longitude"),
            placeLabel = placeLabel,
            currentTimeIso = cur.optString("time"),
            currentTempC = cur.optDouble("temperature_2m"),
            apparentTempC = cur.optDouble("apparent_temperature"),
            relativeHumidity = cur.optInt("relative_humidity_2m"),
            windSpeedKmh = cur.optDouble("wind_speed_10m"),
            weatherCode = cur.optInt("weather_code"),
            hourlyTimes = hourly.optJSONArray("time").toStringList(),
            hourlyTempsC = hourly.optJSONArray("temperature_2m").toDoubleList(),
            hourlyHumidity = hourly.optJSONArray("relative_humidity_2m").toIntList(),
            hourlyWindKmh = hourly.optJSONArray("wind_speed_10m").toDoubleList(),
            hourlyPrecipProb = hourly.optJSONArray("precipitation_probability").toIntList(),
            hourlyPrecipMm = hourly.optJSONArray("precipitation").toDoubleList(),
            dailyDates = daily.optJSONArray("time").toStringList(),
            dailyCodes = daily.optJSONArray("weather_code").toIntList(),
            dailyTempMax = daily.optJSONArray("temperature_2m_max").toDoubleList(),
            dailyTempMin = daily.optJSONArray("temperature_2m_min").toDoubleList(),
            dailyPrecipSum = daily.optJSONArray("precipitation_sum").toDoubleList(),
            dailyPrecipProbMax = daily.optJSONArray("precipitation_probability_max").toIntList(),
            dailyWindMax = daily.optJSONArray("wind_speed_10m_max").toDoubleList(),
            fetchedAtMillis = fetchedAtMillis,
            isOfflineCache = isOfflineCache
        )
    }.getOrNull()

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else List(length()) { optString(it) }

    private fun JSONArray?.toDoubleList(): List<Double> =
        if (this == null) emptyList() else List(length()) { if (isNull(it)) 0.0 else optDouble(it, 0.0) }

    private fun JSONArray?.toIntList(): List<Int> =
        if (this == null) emptyList() else List(length()) { if (isNull(it)) 0 else optInt(it, 0) }

    companion object {
        fun weatherLabel(code: Int, lang: AppLanguage): Pair<String, String> {
            val l3 = { g: String, h: String, e: String ->
                when (lang) { AppLanguage.GU -> g; AppLanguage.HI -> h; AppLanguage.EN -> e }
            }
            return when {
                code == 0 -> "☀️" to l3("સ્વચ્છ આકાશ", "साफ आकाश", "Clear sky")
                code == 1 -> "🌤️" to l3("મોટે ભાગે સ્વચ્છ", "मुख्यतः साफ", "Mostly clear")
                code == 2 -> "⛅" to l3("આંશિક વાદળછાયું", "आंशिक बादल", "Partly cloudy")
                code == 3 -> "☁️" to l3("વાદળછાયું", "बादल", "Cloudy")
                code == 45 || code == 48 -> "🌫️" to l3("ધુમ્મસ", "कोहरा", "Foggy")
                code in 51..57 -> "🌦️" to l3("ઝરમર વરસાદ", "बूंदाबांदी", "Drizzle")
                code in listOf(63, 65, 67) -> "🌧️" to l3("ભારે વરસાદ", "भारी बारिश", "Heavy rain")
                code in 61..66 -> "🌧️" to l3("વરસાદ", "बारिश", "Rain")
                code in 71..77 || code == 85 || code == 86 -> "❄️" to l3("હિમવર્ષા", "बर्फबारी", "Snow/Frost")
                code in 80..82 -> "🌦️" to l3("વરસાદી ઝાપટાં", "बौछारें", "Rain showers")
                code >= 95 -> "⛈️" to l3("ગાજવીજ સાથે વરસાદ", "आंधी-बारिश", "Thunderstorm")
                else -> "🌡️" to l3("હવામાન", "मौसम", "Weather")
            }
        }

        fun farmerTip(precipMm: Double, maxC: Double, minC: Double, lang: AppLanguage): String {
            val l3 = { g: String, h: String, e: String ->
                when (lang) { AppLanguage.GU -> g; AppLanguage.HI -> h; AppLanguage.EN -> e }
            }
            return when {
                precipMm >= 10.0 -> l3(
                    "ભારે વરસાદની શક્યતા: ખેતરમાંથી પાણી કાઢો અને છંટકાવ ટાળો.",
                    "भारी बारिश की संभावना: खेत से जल निकासी करें और छिड़काव टालें।",
                    "Heavy rain expected: ensure field drainage and postpone spraying."
                )
                maxC >= 38.0 -> l3(
                    "ખૂબ ગરમી છે: સવાર કે સાંજના સમયે જ પાણી આપો.",
                    "तेज गर्मी है: सुबह या शाम के समय ही सिंचाई करें।",
                    "High heat: irrigate only in the early morning or evening."
                )
                minC <= 10.0 -> l3(
                    "ઠંડી વધુ છે: પાકને ઠંડી અને હિમથી બચાવવા હળવું પિયત આપો.",
                    "अधिक ठंड है: फसल को पाले से बचाने के लिए हल्की सिंचाई करें।",
                    "Cold alert: apply light irrigation to protect crops from frost."
                )
                else -> l3(
                    "હવામાન સામાન્ય છે: નિયમિત દેખરેખ રાખો.",
                    "मौसम सामान्य है: नियमित देखभाल जारी रखें।",
                    "Weather is normal: continue routine field monitoring."
                )
            }
        }
    }
}
