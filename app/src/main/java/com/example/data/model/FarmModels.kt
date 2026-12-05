package com.example.data.model

data class FarmerProfile(
    val farmerId: String = "",
    val name: String = "",
    val username: String = "",
    val village: String = "",
    val taluka: String = "",
    val district: String = "",
    val state: String = "Gujarat",
    val country: String = "India",
    val bigha: Double = 1.0,
    val cropsCultivated: String = "",
    val farmingInterests: String = "",
    val experienceYears: String = "",
    val bio: String = "",
    val avatarUri: String = "",
    val bloodGroup: String = "",
    val mobile: String = "",
    val showVillagePublic: Boolean = true,
    val showDistrictPublic: Boolean = true,
    val showCropsPublic: Boolean = true,
    val showExperiencePublic: Boolean = true,
    val lat: Double? = null,
    val lon: Double? = null,
    val placeLabel: String = "",
    val locationSource: String = "",
    val cardIssuedDate: String = "",
    val role: String = "FARMER",
    val officerSpecialty: String = ""
) {
    val acres: Double get() = if (bigha > 0) bigha * 0.4 else 0.4
    val isOfficer: Boolean get() = role.equals("OFFICER", ignoreCase = true)
}

enum class PostCategory(val labelGu: String, val labelHi: String, val labelEn: String) {
    CROP_UPDATE("પાક અપડેટ", "फसल अपडेट", "Crop Update"),
    FLOWER_FRUIT("ફૂલ-ફળ", "फूल-फल", "Flowers & Fruits"),
    HARVEST("લણણી", "कटाई", "Harvest"),
    QUESTION("ખેતી પ્રશ્ન", "खेती सवाल", "Question"),
    MARKET("બજાર માહિતી", "बाजार जानकारी", "Market Note"),
    TIP("અનુભવ / ટીપ", "अनुभव / टिप", "Experience & Tip");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> labelGu
        AppLanguage.HI -> labelHi
        AppLanguage.EN -> labelEn
    }
}

enum class NotificationCategory(val labelGu: String, val labelHi: String, val labelEn: String) {
    FARM_REMINDER("ખેતી રિમાઇન્ડર", "खेती रिमाइंडर", "Farm Reminders"),
    WEATHER_ALERT("હવામાન ચેતવણી", "मौसम चेतावनी", "Weather Alerts"),
    LIVESTOCK_VACCINE("પશુ રસીકરણ", "पशु टीकाकरण", "Livestock Vaccines"),
    COMMUNITY("કોમ્યુનિટી", "कम्युनिटी", "Community");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> labelGu
        AppLanguage.HI -> labelHi
        AppLanguage.EN -> labelEn
    }
}

data class NotificationPreferences(
    val farmRemindersEnabled: Boolean = true,
    val weatherAlertsEnabled: Boolean = true,
    val vaccineAlertsEnabled: Boolean = true,
    val communityAlertsEnabled: Boolean = true
)

data class LatLonPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Int = 0
)

data class PolygonMeasurement(
    val areaSqMeters: Double,
    val perimeterMeters: Double,
    val projectedPoints: List<Pair<Double, Double>>
) {
    val bigha: Double get() = areaSqMeters / 1618.74
    val acres: Double get() = areaSqMeters / 4046.86
    val guntha: Double get() = areaSqMeters / 101.17
    val hectares: Double get() = areaSqMeters / 10000.0
}

enum class ThemePreference(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromCode(code: String?): ThemePreference =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}
