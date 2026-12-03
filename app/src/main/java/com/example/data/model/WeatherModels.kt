package com.example.data.model

data class WeatherForecast(
    val latitude: Double,
    val longitude: Double,
    val placeLabel: String,
    val currentTimeIso: String,
    val currentTempC: Double,
    val apparentTempC: Double,
    val relativeHumidity: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val hourlyTimes: List<String>,
    val hourlyTempsC: List<Double>,
    val hourlyHumidity: List<Int>,
    val hourlyWindKmh: List<Double>,
    val hourlyPrecipProb: List<Int>,
    val hourlyPrecipMm: List<Double>,
    val dailyDates: List<String>,
    val dailyCodes: List<Int>,
    val dailyTempMax: List<Double>,
    val dailyTempMin: List<Double>,
    val dailyPrecipSum: List<Double>,
    val dailyPrecipProbMax: List<Int>,
    val dailyWindMax: List<Double>,
    val fetchedAtMillis: Long,
    val isOfflineCache: Boolean = false
)

data class SprayHourSlot(
    val timeIso: String,
    val level: Int, // 2 = Good, 1 = OK, 0 = Avoid
    val windKmh: Double,
    val tempC: Double,
    val maxNext4hRainProb: Int
)

data class SprayWindowBlock(
    val startTimeIso: String,
    val endTimeIso: String,
    val durationHours: Int
)

data class SprayAdvisoryResult(
    val slots: List<SprayHourSlot>,
    val goodWindows: List<SprayWindowBlock>
)

data class GeocodedLocation(
    val name: String,
    val admin1: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double
)
