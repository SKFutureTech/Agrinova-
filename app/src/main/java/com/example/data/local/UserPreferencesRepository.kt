package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.FarmerProfile
import com.example.data.model.NotificationPreferences
import com.example.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val Context.agriDataStore: DataStore<Preferences> by preferencesDataStore(name = "agrinova_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTH_UID = stringPreferencesKey("auth_uid")
        val FARMER_ID = stringPreferencesKey("farmer_id")
        val NAME = stringPreferencesKey("name")
        val USERNAME = stringPreferencesKey("username")
        val VILLAGE = stringPreferencesKey("village")
        val TALUKA = stringPreferencesKey("taluka")
        val DISTRICT = stringPreferencesKey("district")
        val STATE = stringPreferencesKey("state")
        val COUNTRY = stringPreferencesKey("country")
        val BIGHA = doublePreferencesKey("bigha")
        val CROPS = stringPreferencesKey("crops_cultivated")
        val INTERESTS = stringPreferencesKey("farming_interests")
        val EXPERIENCE = stringPreferencesKey("experience_years")
        val BIO = stringPreferencesKey("bio")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val BLOOD_GROUP = stringPreferencesKey("blood_group")
        val MOBILE = stringPreferencesKey("mobile")
        val SHOW_VILLAGE_PUBLIC = booleanPreferencesKey("show_village_public")
        val SHOW_DISTRICT_PUBLIC = booleanPreferencesKey("show_district_public")
        val SHOW_CROPS_PUBLIC = booleanPreferencesKey("show_crops_public")
        val SHOW_EXP_PUBLIC = booleanPreferencesKey("show_exp_public")
        val LAT = doublePreferencesKey("lat")
        val LON = doublePreferencesKey("lon")
        val HAS_COORDS = booleanPreferencesKey("has_coords")
        val PLACE_LABEL = stringPreferencesKey("place_label")
        val LOC_SOURCE = stringPreferencesKey("loc_source")
        val CARD_ISSUED = stringPreferencesKey("card_issued")
        val ROLE = stringPreferencesKey("user_role")
        val OFFICER_SPECIALTY = stringPreferencesKey("officer_specialty")

        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val FONT_PERCENT = intPreferencesKey("font_percent")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val POINTS = intPreferencesKey("points")
        val QUIZ_CORRECT = intPreferencesKey("quiz_correct")
        val QUIZ_TOTAL = intPreferencesKey("quiz_total")
        val MORNING_VOICE = booleanPreferencesKey("morning_voice")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val TODAY_DONE_JSON = stringPreferencesKey("today_done_json")

        val NTF_FARM = booleanPreferencesKey("ntf_farm")
        val NTF_WEATHER = booleanPreferencesKey("ntf_weather")
        val NTF_VACCINE = booleanPreferencesKey("ntf_vaccine")
        val NTF_COMMUNITY = booleanPreferencesKey("ntf_community")
        val UPDATE_VERSION_URL = stringPreferencesKey("update_version_url")
    }

    val languageFlow: Flow<AppLanguage> = context.agriDataStore.data.map {
        AppLanguage.fromCode(it[Keys.LANGUAGE])
    }

    val themeFlow: Flow<ThemePreference> = context.agriDataStore.data.map {
        ThemePreference.fromCode(it[Keys.THEME])
    }

    val fontScalePercentFlow: Flow<Int> = context.agriDataStore.data.map {
        (it[Keys.FONT_PERCENT] ?: 100).coerceIn(90, 140)
    }

    val isOnboardedFlow: Flow<Boolean> = context.agriDataStore.data.map {
        it[Keys.ONBOARDED] == true && !it[Keys.NAME].isNullOrBlank()
    }

    val pinHashFlow: Flow<String> = context.agriDataStore.data.map {
        it[Keys.PIN_HASH] ?: ""
    }

    val pointsFlow: Flow<Int> = context.agriDataStore.data.map {
        it[Keys.POINTS] ?: 0
    }

    val quizScoreFlow: Flow<Pair<Int, Int>> = context.agriDataStore.data.map {
        (it[Keys.QUIZ_CORRECT] ?: 0) to (it[Keys.QUIZ_TOTAL] ?: 0)
    }

    val morningVoiceFlow: Flow<Boolean> = context.agriDataStore.data.map {
        it[Keys.MORNING_VOICE] ?: false
    }

    val todayDoneKeysFlow: Flow<Set<String>> = context.agriDataStore.data.map { prefs ->
        val raw = prefs[Keys.TODAY_DONE_JSON] ?: "[]"
        runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        }.getOrDefault(emptySet())
    }

    val notificationPrefsFlow: Flow<NotificationPreferences> = context.agriDataStore.data.map {
        NotificationPreferences(
            farmRemindersEnabled = it[Keys.NTF_FARM] ?: true,
            weatherAlertsEnabled = it[Keys.NTF_WEATHER] ?: true,
            vaccineAlertsEnabled = it[Keys.NTF_VACCINE] ?: true,
            communityAlertsEnabled = it[Keys.NTF_COMMUNITY] ?: true
        )
    }

    val updateVersionUrlFlow: Flow<String> = context.agriDataStore.data.map {
        it[Keys.UPDATE_VERSION_URL]?.takeIf { url -> url.isNotBlank() }
            ?: com.example.update.AppUpdateConfig.DEFAULT_VERSION_URL
    }

    val profileFlow: Flow<FarmerProfile> = context.agriDataStore.data.map { p ->
        val hasCoords = p[Keys.HAS_COORDS] == true
        FarmerProfile(
            farmerId = normalizeFarmerIdToKjr(p[Keys.FARMER_ID] ?: ""),
            name = p[Keys.NAME] ?: "",
            username = p[Keys.USERNAME] ?: "",
            village = p[Keys.VILLAGE] ?: "",
            taluka = p[Keys.TALUKA] ?: "",
            district = p[Keys.DISTRICT] ?: "",
            state = p[Keys.STATE] ?: "Gujarat",
            country = p[Keys.COUNTRY] ?: "India",
            bigha = p[Keys.BIGHA] ?: 1.0,
            cropsCultivated = p[Keys.CROPS] ?: "",
            farmingInterests = p[Keys.INTERESTS] ?: "",
            experienceYears = p[Keys.EXPERIENCE] ?: "",
            bio = p[Keys.BIO] ?: "",
            avatarUri = p[Keys.AVATAR_URI] ?: "",
            bloodGroup = p[Keys.BLOOD_GROUP] ?: "",
            mobile = p[Keys.MOBILE] ?: "",
            showVillagePublic = p[Keys.SHOW_VILLAGE_PUBLIC] ?: true,
            showDistrictPublic = p[Keys.SHOW_DISTRICT_PUBLIC] ?: true,
            showCropsPublic = p[Keys.SHOW_CROPS_PUBLIC] ?: true,
            showExperiencePublic = p[Keys.SHOW_EXP_PUBLIC] ?: true,
            lat = if (hasCoords) p[Keys.LAT] else null,
            lon = if (hasCoords) p[Keys.LON] else null,
            placeLabel = p[Keys.PLACE_LABEL] ?: "",
            locationSource = p[Keys.LOC_SOURCE] ?: "",
            cardIssuedDate = p[Keys.CARD_ISSUED] ?: "",
            role = (p[Keys.ROLE] ?: "FARMER").let { if (it.equals("OFFICER", ignoreCase = true)) "OFFICER" else "FARMER" },
            officerSpecialty = p[Keys.OFFICER_SPECIALTY] ?: ""
        )
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.agriDataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.agriDataStore.edit { it[Keys.THEME] = theme.code }
    }

    suspend fun adjustFontScale(delta: Int) {
        context.agriDataStore.edit {
            val cur = it[Keys.FONT_PERCENT] ?: 100
            it[Keys.FONT_PERCENT] = (cur + delta).coerceIn(90, 140)
        }
    }

    suspend fun saveOnboardingProfile(
        name: String,
        village: String,
        bigha: Double,
        district: String = "",
        state: String = "Gujarat",
        morningVoice: Boolean = false,
        role: String = "FARMER",
        officerSpecialty: String = ""
    ) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val normalizedRole = if (role.equals("OFFICER", ignoreCase = true)) "OFFICER" else "FARMER"
        context.agriDataStore.edit { p ->
            if (p[Keys.FARMER_ID].isNullOrBlank()) {
                p[Keys.FARMER_ID] = generateUniqueFarmerId(name, village)
            }
            if (p[Keys.CARD_ISSUED].isNullOrBlank()) {
                p[Keys.CARD_ISSUED] = today
            }
            val oldVillage = p[Keys.VILLAGE] ?: ""
            if (oldVillage != village) {
                p[Keys.HAS_COORDS] = false
                p[Keys.PLACE_LABEL] = ""
                p[Keys.LOC_SOURCE] = ""
            }
            p[Keys.NAME] = name.trim()
            p[Keys.VILLAGE] = village.trim()
            if (district.isNotBlank()) p[Keys.DISTRICT] = district.trim()
            p[Keys.STATE] = state
            p[Keys.BIGHA] = if (bigha > 0) bigha else 1.0
            p[Keys.MORNING_VOICE] = morningVoice
            p[Keys.ROLE] = normalizedRole
            p[Keys.OFFICER_SPECIALTY] = if (normalizedRole == "OFFICER") officerSpecialty.trim().take(120) else ""
            p[Keys.ONBOARDED] = true
            if (p[Keys.USERNAME].isNullOrBlank()) {
                val clean = name.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                p[Keys.USERNAME] = if (clean.isNotBlank()) clean.take(14) else "kisan"
            }
        }
    }

    suspend fun updateProfile(profile: FarmerProfile) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        context.agriDataStore.edit { p ->
            val existingId = normalizeFarmerIdToKjr(p[Keys.FARMER_ID].orEmpty())
            val incomingId = normalizeFarmerIdToKjr(profile.farmerId)
            p[Keys.FARMER_ID] = existingId.ifBlank {
                incomingId.ifBlank { generateUniqueFarmerId(profile.name, profile.village) }
            }
            p[Keys.CARD_ISSUED] = profile.cardIssuedDate.ifBlank { p[Keys.CARD_ISSUED] ?: today }
            val trimmedName = profile.name.trim()
            if (trimmedName.isNotBlank()) {
                p[Keys.NAME] = trimmedName
            }
            p[Keys.USERNAME] = profile.username.trim()
            val oldVillage = p[Keys.VILLAGE] ?: ""
            val newVillage = profile.village.trim()
            if (oldVillage.isNotBlank() && newVillage.isNotBlank() && oldVillage != newVillage) {
                p[Keys.HAS_COORDS] = false
                p[Keys.PLACE_LABEL] = ""
                p[Keys.LOC_SOURCE] = ""
            }
            p[Keys.VILLAGE] = newVillage
            p[Keys.TALUKA] = profile.taluka.trim()
            p[Keys.DISTRICT] = profile.district.trim()
            p[Keys.STATE] = profile.state.ifBlank { "Gujarat" }
            p[Keys.COUNTRY] = profile.country.ifBlank { "India" }
            p[Keys.BIGHA] = if (profile.bigha > 0) profile.bigha else 1.0
            p[Keys.CROPS] = profile.cropsCultivated.trim()
            p[Keys.INTERESTS] = profile.farmingInterests.trim()
            p[Keys.EXPERIENCE] = profile.experienceYears.trim()
            p[Keys.BIO] = profile.bio.trim()
            p[Keys.AVATAR_URI] = profile.avatarUri
            p[Keys.BLOOD_GROUP] = profile.bloodGroup.trim()
            p[Keys.MOBILE] = profile.mobile.trim()
            p[Keys.SHOW_VILLAGE_PUBLIC] = profile.showVillagePublic
            p[Keys.SHOW_DISTRICT_PUBLIC] = profile.showDistrictPublic
            p[Keys.SHOW_CROPS_PUBLIC] = profile.showCropsPublic
            p[Keys.SHOW_EXP_PUBLIC] = profile.showExperiencePublic
            val normalizedRole = if (profile.role.equals("OFFICER", ignoreCase = true)) "OFFICER" else "FARMER"
            p[Keys.ROLE] = normalizedRole
            p[Keys.OFFICER_SPECIALTY] = if (normalizedRole == "OFFICER") profile.officerSpecialty.trim().take(120) else ""
        }
    }

    suspend fun prepareSessionForAuthUser(uid: String, displayNameHint: String?): FarmerProfile {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val hint = displayNameHint?.trim().orEmpty()
        context.agriDataStore.edit { p ->
            val previousUid = p[Keys.AUTH_UID].orEmpty()
            if (previousUid.isNotBlank() && previousUid != uid) {
                p.remove(Keys.NAME)
                p.remove(Keys.USERNAME)
                p.remove(Keys.VILLAGE)
                p.remove(Keys.TALUKA)
                p.remove(Keys.DISTRICT)
                p.remove(Keys.CROPS)
                p.remove(Keys.INTERESTS)
                p.remove(Keys.EXPERIENCE)
                p.remove(Keys.BIO)
                p.remove(Keys.AVATAR_URI)
                p.remove(Keys.BLOOD_GROUP)
                p.remove(Keys.MOBILE)
                p.remove(Keys.ROLE)
                p.remove(Keys.OFFICER_SPECIALTY)
                p[Keys.BIGHA] = 1.0
                p[Keys.HAS_COORDS] = false
                p[Keys.PLACE_LABEL] = ""
                p[Keys.LOC_SOURCE] = ""
                p[Keys.POINTS] = 0
                p[Keys.ONBOARDED] = false
                p[Keys.FARMER_ID] = generateUniqueFarmerIdForUid(uid)
                p[Keys.CARD_ISSUED] = today
                if (hint.isNotBlank()) {
                    p[Keys.NAME] = hint
                    val clean = hint.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                    p[Keys.USERNAME] = if (clean.isNotBlank()) clean.take(14) else "kisan"
                }
            } else {
                if (p[Keys.FARMER_ID].isNullOrBlank()) {
                    p[Keys.FARMER_ID] = generateUniqueFarmerIdForUid(uid)
                }
                if (p[Keys.CARD_ISSUED].isNullOrBlank()) {
                    p[Keys.CARD_ISSUED] = today
                }
                if (p[Keys.NAME].isNullOrBlank() && hint.isNotBlank()) {
                    p[Keys.NAME] = hint
                }
                if (p[Keys.USERNAME].isNullOrBlank() && hint.isNotBlank()) {
                    val clean = hint.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                    p[Keys.USERNAME] = if (clean.isNotBlank()) clean.take(14) else "kisan"
                }
            }
            p[Keys.AUTH_UID] = uid
        }
        return profileFlow.first()
    }

    suspend fun restoreCloudProfile(
        uid: String,
        profile: FarmerProfile,
        points: Int?,
        markOnboarded: Boolean
    ) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        context.agriDataStore.edit { p ->
            p[Keys.AUTH_UID] = uid
            val cleanCloudId = normalizeFarmerIdToKjr(profile.farmerId)
            val existingLocalId = normalizeFarmerIdToKjr(p[Keys.FARMER_ID] ?: "")
            p[Keys.FARMER_ID] = cleanCloudId.ifBlank { existingLocalId.ifBlank { generateUniqueFarmerIdForUid(uid) } }
            p[Keys.CARD_ISSUED] = profile.cardIssuedDate.ifBlank { p[Keys.CARD_ISSUED] ?: today }
            if (profile.name.isNotBlank()) p[Keys.NAME] = profile.name.trim()
            if (profile.username.isNotBlank()) p[Keys.USERNAME] = profile.username.trim()
            if (profile.village.isNotBlank()) p[Keys.VILLAGE] = profile.village.trim()
            if (profile.taluka.isNotBlank()) p[Keys.TALUKA] = profile.taluka.trim()
            if (profile.district.isNotBlank()) p[Keys.DISTRICT] = profile.district.trim()
            if (profile.state.isNotBlank()) p[Keys.STATE] = profile.state
            if (profile.country.isNotBlank()) p[Keys.COUNTRY] = profile.country
            if (profile.bigha > 0) p[Keys.BIGHA] = profile.bigha
            if (profile.cropsCultivated.isNotBlank()) p[Keys.CROPS] = profile.cropsCultivated.trim()
            if (profile.farmingInterests.isNotBlank()) p[Keys.INTERESTS] = profile.farmingInterests.trim()
            if (profile.experienceYears.isNotBlank()) p[Keys.EXPERIENCE] = profile.experienceYears.trim()
            if (profile.bio.isNotBlank()) p[Keys.BIO] = profile.bio.trim()
            if (profile.avatarUri.isNotBlank()) p[Keys.AVATAR_URI] = profile.avatarUri
            if (profile.bloodGroup.isNotBlank()) p[Keys.BLOOD_GROUP] = profile.bloodGroup.trim()
            if (profile.mobile.isNotBlank()) p[Keys.MOBILE] = profile.mobile.trim()
            p[Keys.SHOW_VILLAGE_PUBLIC] = profile.showVillagePublic
            p[Keys.SHOW_DISTRICT_PUBLIC] = profile.showDistrictPublic
            p[Keys.SHOW_CROPS_PUBLIC] = profile.showCropsPublic
            p[Keys.SHOW_EXP_PUBLIC] = profile.showExperiencePublic
            val normalizedRole = if (profile.role.equals("OFFICER", ignoreCase = true)) "OFFICER" else "FARMER"
            p[Keys.ROLE] = normalizedRole
            if (profile.officerSpecialty.isNotBlank()) {
                p[Keys.OFFICER_SPECIALTY] = profile.officerSpecialty.trim().take(120)
            }
            if (points != null && points > (p[Keys.POINTS] ?: 0)) {
                p[Keys.POINTS] = points
            }
            if (markOnboarded) {
                p[Keys.ONBOARDED] = true
            }
        }
    }

    suspend fun saveLocation(lat: Double, lon: Double, placeLabel: String, source: String) {
        context.agriDataStore.edit {
            it[Keys.LAT] = lat
            it[Keys.LON] = lon
            it[Keys.HAS_COORDS] = true
            it[Keys.PLACE_LABEL] = placeLabel
            it[Keys.LOC_SOURCE] = source
        }
    }

    suspend fun updateBigha(bigha: Double) {
        if (bigha > 0) {
            context.agriDataStore.edit { it[Keys.BIGHA] = bigha }
        }
    }

    suspend fun addPoints(delta: Int) {
        context.agriDataStore.edit {
            it[Keys.POINTS] = (it[Keys.POINTS] ?: 0) + delta
        }
    }

    suspend fun recordQuizAnswer(correct: Boolean) {
        context.agriDataStore.edit {
            it[Keys.QUIZ_TOTAL] = (it[Keys.QUIZ_TOTAL] ?: 0) + 1
            if (correct) {
                it[Keys.QUIZ_CORRECT] = (it[Keys.QUIZ_CORRECT] ?: 0) + 1
                it[Keys.POINTS] = (it[Keys.POINTS] ?: 0) + 5
            }
        }
    }

    suspend fun setPin(pin: String?) {
        context.agriDataStore.edit {
            if (pin.isNullOrBlank()) {
                it.remove(Keys.PIN_HASH)
            } else {
                it[Keys.PIN_HASH] = hashPin(pin)
            }
        }
    }

    suspend fun toggleTodayTask(key: String) {
        context.agriDataStore.edit { prefs ->
            val current = runCatching {
                val arr = JSONArray(prefs[Keys.TODAY_DONE_JSON] ?: "[]")
                MutableList(arr.length()) { idx -> arr.getString(idx) }.toMutableSet()
            }.getOrDefault(mutableSetOf())
            if (current.contains(key)) current.remove(key) else current.add(key)
            val out = JSONArray()
            current.forEach { out.put(it) }
            prefs[Keys.TODAY_DONE_JSON] = out.toString()
        }
    }

    suspend fun setNotificationPrefs(prefs: NotificationPreferences) {
        context.agriDataStore.edit {
            it[Keys.NTF_FARM] = prefs.farmRemindersEnabled
            it[Keys.NTF_WEATHER] = prefs.weatherAlertsEnabled
            it[Keys.NTF_VACCINE] = prefs.vaccineAlertsEnabled
            it[Keys.NTF_COMMUNITY] = prefs.communityAlertsEnabled
        }
    }

    suspend fun setUpdateVersionUrl(url: String) {
        context.agriDataStore.edit {
            val cleaned = url.trim()
            if (cleaned.isBlank()) {
                it.remove(Keys.UPDATE_VERSION_URL)
            } else {
                it[Keys.UPDATE_VERSION_URL] = cleaned
            }
        }
    }

    suspend fun exportPreferencesJson(): String {
        val profile = profileFlow.first()
        val lang = languageFlow.first().code
        val pts = pointsFlow.first()
        return JSONObject().apply {
            put("farmerId", profile.farmerId)
            put("name", profile.name)
            put("username", profile.username)
            put("village", profile.village)
            put("taluka", profile.taluka)
            put("district", profile.district)
            put("state", profile.state)
            put("bigha", profile.bigha)
            put("crops", profile.cropsCultivated)
            put("bio", profile.bio)
            put("lang", lang)
            put("points", pts)
        }.toString(2)
    }

    suspend fun clearAll() {
        context.agriDataStore.edit { it.clear() }
    }

    companion object {
        fun hashPin(pin: String): String {
            var h = 5381
            val s = "sk|$pin"
            for (ch in s) {
                h = (h shl 5) + h + ch.code
            }
            return h.toString()
        }

        fun normalizeFarmerIdToKjr(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.startsWith("AGRI-", ignoreCase = true)) {
                "KJR-" + trimmed.substring(5)
            } else trimmed
        }

        fun generateUniqueFarmerId(name: String, village: String): String {
            val seed = (System.currentTimeMillis() xor name.hashCode().toLong() xor (village.hashCode().toLong() shl 8))
            val num = 100000 + ((seed and 0x7FFFFFFFL) % 899999L).toInt()
            return "KJR-$num"
        }

        fun generateUniqueFarmerIdForUid(uid: String): String {
            val clean = uid.trim()
            if (clean.isBlank()) return generateUniqueFarmerId("kisan", "india")
            val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
            var acc = 0L
            for (i in 0 until 6) {
                acc = (acc shl 8) or (digest[i].toLong() and 0xFFL)
            }
            val num = 100000 + (abs(acc) % 899999L).toInt()
            return "KJR-$num"
        }
    }
}
