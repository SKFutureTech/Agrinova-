package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.model.FarmerProfile
import com.example.data.model.PayloadBundle
import com.example.data.model.ThemePreference
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.notifications.FarmReminderWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import android.net.Uri
import android.util.Base64
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MainAppUiState(
    val isReady: Boolean = false,
    val language: AppLanguage = AppLanguage.GU,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val fontScalePercent: Int = 100,
    val isOnboarded: Boolean = false,
    val isPinProtected: Boolean = false,
    val isPinUnlocked: Boolean = true,
    val profile: FarmerProfile = FarmerProfile(),
    val points: Int = 0,
    val quizCorrect: Int = 0,
    val quizTotal: Int = 0,
    val morningVoice: Boolean = false,
    val unreadNotifications: Int = 0,
    val payload: PayloadBundle? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    val container = app.container
    private val prefs = container.userPrefs
    private val farmDao = container.database.farmRecordDao()
    private val communityDao = container.database.communityAndCacheDao()

    private val _payload = MutableStateFlow<PayloadBundle?>(null)
    private val _locHelper = MutableStateFlow<LocalizationHelper?>(null)
    val locHelper: StateFlow<LocalizationHelper?> = _locHelper.asStateFlow()

    private val _pinUnlocked = MutableStateFlow(true)
    private var initialLockChecked = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _voiceNavEvent = MutableStateFlow<String?>(null)
    val voiceNavEvent: StateFlow<String?> = _voiceNavEvent.asStateFlow()

    private val _restoredAuthUid = MutableStateFlow<String?>(null)
    val restoredAuthUid: StateFlow<String?> = _restoredAuthUid.asStateFlow()

    private val _postOnboardingRoute = MutableStateFlow<String?>(null)
    val postOnboardingRoute: StateFlow<String?> = _postOnboardingRoute.asStateFlow()

    fun consumePostOnboardingRoute() {
        _postOnboardingRoute.value = null
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    val uiState: StateFlow<MainAppUiState> = combine(
        prefs.languageFlow,
        prefs.themeFlow,
        prefs.fontScalePercentFlow,
        prefs.isOnboardedFlow,
        prefs.pinHashFlow,
        prefs.profileFlow,
        prefs.pointsFlow,
        prefs.quizScoreFlow,
        prefs.morningVoiceFlow,
        communityDao.observeUnreadNotificationCount(),
        _payload,
        _pinUnlocked
    ) { values ->
        val lang = values[0] as AppLanguage
        val theme = values[1] as ThemePreference
        val fontPct = values[2] as Int
        val onboarded = values[3] as Boolean
        val pinHash = values[4] as String
        val prof = values[5] as FarmerProfile
        val pts = values[6] as Int
        @Suppress("UNCHECKED_CAST")
        val qScore = values[7] as Pair<Int, Int>
        val mVoice = values[8] as Boolean
        val unread = values[9] as Int
        val bundle = values[10] as PayloadBundle?
        val unlocked = values[11] as Boolean

        if (!initialLockChecked && bundle != null) {
            initialLockChecked = true
            if (pinHash.isNotBlank()) {
                _pinUnlocked.value = false
            }
        }

        MainAppUiState(
            isReady = bundle != null,
            language = lang,
            theme = theme,
            fontScalePercent = fontPct,
            isOnboarded = onboarded,
            isPinProtected = pinHash.isNotBlank(),
            isPinUnlocked = unlocked || pinHash.isBlank(),
            profile = prof,
            points = pts,
            quizCorrect = qScore.first,
            quizTotal = qScore.second,
            morningVoice = mVoice,
            unreadNotifications = unread,
            payload = bundle
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainAppUiState()
    )

    init {
        viewModelScope.launch {
            val bundle = container.payloadRepository.getBundle()
            _locHelper.value = LocalizationHelper(bundle)
            _payload.value = bundle
            container.payloadRepository.ensureDatabaseSeeded()
            if (prefs.morningVoiceFlow.first() && prefs.isOnboardedFlow.first()) {
                speakMorningGreeting()
            }
        }
        initTts(application)
    }

    private fun initTts(context: Context) {
        tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setSpeechRate(0.92f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }
                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun x(key: String): String {
        val lang = uiState.value.language
        return _locHelper.value?.x(key, lang) ?: key
    }

    fun tr(guText: String): String {
        val lang = uiState.value.language
        return _locHelper.value?.tr(guText, lang) ?: guText
    }

    fun l3(gu: String, hi: String, en: String): String = when (uiState.value.language) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun consumeVoiceNavEvent() {
        _voiceNavEvent.value = null
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun cycleLanguage() {
        val next = when (uiState.value.language) {
            AppLanguage.GU -> AppLanguage.HI
            AppLanguage.HI -> AppLanguage.EN
            AppLanguage.EN -> AppLanguage.GU
        }
        setLanguage(next)
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { prefs.setTheme(theme) }
    }

    fun toggleDarkLightTheme() {
        val next = if (uiState.value.theme == ThemePreference.DARK) ThemePreference.LIGHT else ThemePreference.DARK
        setTheme(next)
    }

    fun adjustFontScale(delta: Int) {
        viewModelScope.launch { prefs.adjustFontScale(delta) }
    }

    fun clearRestoredAuthUid() {
        _restoredAuthUid.value = null
    }

    suspend fun restoreSignedInSession(uid: String, displayNameHint: String?) {
        try {
            val localSession = prefs.prepareSessionForAuthUser(uid, displayNameHint)
            val cloudPub = container.socialRepository.fetchPublicProfile(uid).getOrNull()
            val cloudPriv = container.socialRepository.fetchPrivateProfile().getOrNull()

            if (cloudPub != null || cloudPriv != null) {
                val privName = (cloudPriv?.get("name") as? String).orEmpty()
                val pubName = cloudPub?.displayName.orEmpty()
                val restoredName = privName.ifBlank { pubName }.ifBlank { localSession.name }
                val restoredVillage = ((cloudPriv?.get("village") as? String) ?: cloudPub?.village.orEmpty())
                    .ifBlank { localSession.village }
                val restoredDistrict = ((cloudPriv?.get("district") as? String) ?: cloudPub?.district.orEmpty())
                    .ifBlank { localSession.district }
                val restoredState = ((cloudPriv?.get("state") as? String) ?: cloudPub?.state.orEmpty())
                    .ifBlank { localSession.state.ifBlank { "Gujarat" } }
                val restoredFarmerId = UserPreferencesRepository.normalizeFarmerIdToKjr(
                    ((cloudPriv?.get("farmerId") as? String) ?: cloudPub?.farmerId.orEmpty())
                        .ifBlank { localSession.farmerId }
                        .ifBlank { UserPreferencesRepository.generateUniqueFarmerIdForUid(uid) }
                )
                val restoredBigha = (cloudPriv?.get("bigha") as? Number)?.toDouble() ?: localSession.bigha
                val restoredPoints = (cloudPriv?.get("points") as? Number)?.toInt()

                val restoredAvatarUri = if (localSession.avatarUri.isBlank() && !cloudPub?.avatarData.isNullOrBlank()) {
                    runCatching {
                        val bytes = Base64.decode(cloudPub!!.avatarData, Base64.DEFAULT)
                        val mediaDir = File(app.filesDir, "media").apply { mkdirs() }
                        val outFile = File(mediaDir, "restored_avatar_${uid}.jpg")
                        outFile.writeBytes(bytes)
                        Uri.fromFile(outFile).toString()
                    }.getOrNull().orEmpty()
                } else {
                    localSession.avatarUri
                }

                val merged = localSession.copy(
                    farmerId = restoredFarmerId,
                    name = restoredName,
                    username = cloudPub?.username.orEmpty().ifBlank { localSession.username },
                    village = restoredVillage,
                    taluka = (cloudPriv?.get("taluka") as? String).orEmpty().ifBlank { localSession.taluka },
                    district = restoredDistrict,
                    state = restoredState,
                    country = cloudPub?.country.orEmpty().ifBlank { localSession.country },
                    bigha = if (restoredBigha > 0.0) restoredBigha else 1.0,
                    cropsCultivated = cloudPub?.cropsCultivated.orEmpty().ifBlank { localSession.cropsCultivated },
                    farmingInterests = cloudPub?.farmingInterests.orEmpty().ifBlank { localSession.farmingInterests },
                    experienceYears = cloudPub?.experienceYears.orEmpty().ifBlank { localSession.experienceYears },
                    bio = cloudPub?.bio.orEmpty().ifBlank { localSession.bio },
                    avatarUri = restoredAvatarUri,
                    mobile = (cloudPriv?.get("mobile") as? String).orEmpty().ifBlank { localSession.mobile },
                    bloodGroup = (cloudPriv?.get("bloodGroup") as? String).orEmpty().ifBlank { localSession.bloodGroup },
                    showVillagePublic = cloudPriv?.get("showVillagePublic") as? Boolean ?: localSession.showVillagePublic,
                    showDistrictPublic = cloudPriv?.get("showDistrictPublic") as? Boolean ?: localSession.showDistrictPublic,
                    showCropsPublic = cloudPriv?.get("showCropsPublic") as? Boolean ?: localSession.showCropsPublic,
                    showExperiencePublic = cloudPriv?.get("showExperiencePublic") as? Boolean ?: localSession.showExperiencePublic,
                    role = ((cloudPriv?.get("role") as? String) ?: cloudPub?.role.orEmpty())
                        .let { if (it.equals("OFFICER", ignoreCase = true)) "OFFICER" else localSession.role },
                    officerSpecialty = ((cloudPriv?.get("officerSpecialty") as? String) ?: cloudPub?.officerSpecialty.orEmpty())
                        .ifBlank { localSession.officerSpecialty }
                )
                val shouldMarkOnboarded = restoredName.isNotBlank() &&
                    !restoredName.equals("Farmer", ignoreCase = true)
                prefs.restoreCloudProfile(
                    uid = uid,
                    profile = merged,
                    points = restoredPoints,
                    markOnboarded = shouldMarkOnboarded
                )
            }

            _restoredAuthUid.value = uid

            val latestProfile = prefs.profileFlow.first()
            val effectiveProfile = latestProfile.copy(
                farmerId = latestProfile.farmerId.ifBlank { UserPreferencesRepository.generateUniqueFarmerIdForUid(uid) },
                name = latestProfile.name.ifBlank { displayNameHint?.trim().orEmpty().ifBlank { "Farmer" } }
            )
            val pts = prefs.pointsFlow.first()
            container.socialRepository.upsertFarmerProfiles(effectiveProfile, pts)
        } finally {
            _restoredAuthUid.value = uid
        }
    }

    fun saveOnboarding(
        name: String,
        village: String,
        bigha: Double,
        district: String,
        state: String,
        morningVoice: Boolean,
        role: String = "FARMER",
        officerSpecialty: String = "",
        navigateToAfterSave: String? = null
    ) {
        viewModelScope.launch {
            prefs.saveOnboardingProfile(
                name = name,
                village = village,
                bigha = bigha,
                district = district,
                state = state,
                morningVoice = morningVoice,
                role = role,
                officerSpecialty = officerSpecialty
            )
            val savedProfile = prefs.profileFlow.first()
            val pts = prefs.pointsFlow.first()
            container.socialRepository.upsertFarmerProfiles(savedProfile, pts)
            if (!navigateToAfterSave.isNullOrBlank()) {
                _postOnboardingRoute.value = navigateToAfterSave
            }
            if (morningVoice) speakMorningGreeting()
            app.triggerImmediateReminderCheck()
        }
    }

    fun verifyPin(pin: String): Boolean {
        val hash = UserPreferencesRepository.hashPin(pin)
        return viewModelScope.launch {
            val saved = prefs.pinHashFlow.first()
            if (saved == hash) {
                _pinUnlocked.value = true
            } else {
                showToast(x("set.pin.wrong"))
            }
        }.let { true }
    }

    suspend fun checkPinSync(pin: String): Boolean {
        val saved = prefs.pinHashFlow.first()
        val ok = saved == UserPreferencesRepository.hashPin(pin)
        if (ok) {
            _pinUnlocked.value = true
        } else {
            showToast(x("set.pin.wrong"))
        }
        return ok
    }

    fun setPin(pin: String?) {
        viewModelScope.launch {
            prefs.setPin(pin)
            if (pin.isNullOrBlank()) {
                showToast(x("set.pin.removed"))
            } else {
                showToast(x("set.pin.saved"))
            }
        }
    }

    fun addPoints(delta: Int, reason: String) {
        viewModelScope.launch {
            val oldBadge = AppCatalogConstants.badgeFor(uiState.value.points)
            prefs.addPoints(delta)
            val newBadge = AppCatalogConstants.badgeFor(uiState.value.points + delta)
            showToast("✨ +$delta ${l3("પોઈન્ટ", "पॉइंट", "pts")} ($reason)")
            if (newBadge != oldBadge) {
                showToast("🏆 ${newBadge.label(uiState.value.language)}")
            }
        }
    }

    fun speak(rawText: String) {
        if (!ttsReady) {
            showToast(x("v.nosupport"))
            return
        }
        val cleaned = rawText
            .replace(Regex("[\\u2063•|]"), " ")
            .replace(Regex("[\\x{1F000}-\\x{1FAFF}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)
        if (cleaned.isEmpty()) return

        val lang = uiState.value.language
        val targetLocale = when (lang) {
            AppLanguage.GU -> Locale("gu", "IN")
            AppLanguage.HI -> Locale("hi", "IN")
            AppLanguage.EN -> Locale("en", "IN")
        }
        val availability = tts?.isLanguageAvailable(targetLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        val textToSpeak = if (availability >= TextToSpeech.LANG_AVAILABLE) {
            tts?.language = targetLocale
            cleaned
        } else if (lang == AppLanguage.GU) {
            tts?.language = Locale("hi", "IN")
            _locHelper.value?.g2d(cleaned) ?: cleaned
        } else {
            tts?.language = Locale.ENGLISH
            cleaned
        }
        _isSpeaking.value = true
        tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "agrinova_tts")
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    private suspend fun speakMorningGreeting() {
        val prof = prefs.profileFlow.first()
        val dayOfYear = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
        val tipNum = (dayOfYear % 20) + 1
        val greet = x("v.greet").replace("{name}", prof.name)
        val tip = x("tip.$tipNum")
        speak("$greet $tip")
    }

    fun routeVoiceCommand(rawSpeech: String) {
        val t = rawSpeech.lowercase(Locale.ROOT)
        val amountMatch = Regex("""(\d[\d,]*)""").find(t)
        if (amountMatch != null) {
            val amt = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0
            val isIn = Regex("(income|earn|aavak|aamdani|आवक|आमदनी|આવક|कमाई)").containsMatchIn(t)
            val isOut = Regex("(expense|kharch|खर्च|ખર્ચ|spent|cost)").containsMatchIn(t)
            if (amt > 0 && (isIn || isOut)) {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                viewModelScope.launch {
                    farmDao.insertLedger(
                        LedgerEntryEntity(
                            kind = if (isIn) "in" else "out",
                            amount = amt,
                            categoryKey = "oth",
                            note = rawSpeech,
                            dateIso = today
                        )
                    )
                    showToast(x("v.ledger"))
                    _voiceNavEvent.value = "ledger"
                }
                return
            }
        }

        val bundle = _payload.value
        val matchedCrop = bundle?.crops?.maxByOrNull { crop ->
            listOf(crop.nameEn, crop.nameGu, crop.nameHi)
                .filter { it.isNotBlank() && t.contains(it.lowercase(Locale.ROOT)) }
                .maxOfOrNull { it.length } ?: 0
        }?.takeIf { crop ->
            listOf(crop.nameEn, crop.nameGu, crop.nameHi).any {
                it.isNotBlank() && t.contains(it.lowercase(Locale.ROOT))
            }
        }

        if (matchedCrop != null && Regex("(kheti|खेती|ખેતી|farming|guide|margdarshan|मार्गदर्शिका|how|કેવી રીતે)").containsMatchIn(t)) {
            _voiceNavEvent.value = "full_guide:${matchedCrop.nameEn}"
            return
        }

        val routeKeywords = listOf(
            "krishi_officer" to listOf("professor", "officer", "adhikari", "अधिकारी", "પ્રોફેસર", "કૃષિ અધિકારી", "निष्णात", "નિષ્ણાત", "nisnat", "nishnat", "specialist"),
            "weather" to listOf("mausam", "mosam", "मौसम", "હવામાન", "weather", "temperature", "tapman", "तापमान", "તાપમાન"),
            "news" to listOf("samachar", "समाचार", "સમાચાર", "news", "khabar", "खबर"),
            "meds" to listOf("dawa", "दवा", "દવા", "medicine", "pesticide"),
            "ledger" to listOf("hisab", "हिसाब", "હિસાબ", "account", "ledger"),
            "seeds" to listOf("beej", "बीज", "બીજ", "seed"),
            "doctor" to listOf("rog", "रोग", "રોગ", "disease", "diagnosis", "nidan", "निदान", "નિદાન"),
            "crops" to listOf("fasal", "फसल", "પાક", "crop"),
            "calculators" to listOf("calculator", "औज़ार", "સાધન", "tools"),
            "quiz" to listOf("quiz", "क्विज़", "ક્વિઝ"),
            "tracker" to listOf("tracker", "ट्रैकर", "ટ્રેકર"),
            "tips" to listOf("tip", "टिप", "ટીપ"),
            "info:scheme" to listOf("yojana", "योजना", "યોજના", "scheme"),
            "faq" to listOf("sawal", "सवाल", "પ્રશ્ન", "faq", "question"),
            "rotation" to listOf("rotation", "फसल चक्र", "ફેરબદલી"),
            "calendar" to listOf("calendar", "कैलेंडर", "કેલેન્ડર"),
            "spray_advisor" to listOf("spray", "छिड़काव", "છંટકાવ", "advice", "सलाह", "સલાહ"),
            "howto:mkf" to listOf("khad", "खाद", "ખાતર", "fertilizer", "compost"),
            "mandi" to listOf("mandi", "मंडी", "મંડી", "bhav", "ભાવ", "market", "msp"),
            "home" to listOf("home", "होम", "હોમ")
        )
        for ((route, keys) in routeKeywords) {
            if (keys.any { t.contains(it) }) {
                _voiceNavEvent.value = route
                return
            }
        }

        if (matchedCrop != null) {
            _voiceNavEvent.value = "full_guide:${matchedCrop.nameEn}"
        } else {
            showToast(x("v.nomatch"))
        }
    }

    suspend fun buildTextReport(): String {
        val prof = uiState.value.profile
        val lang = uiState.value.language
        val hist = farmDao.observeDiagnosisHistory().first()
        val favs = container.database.catalogDao().observeFavoriteCrops().first()
        val diary = farmDao.observeDiary().first()
        val ledger = farmDao.observeLedger().first()
        val income = ledger.filter { it.kind == "in" }.sumOf { it.amount }
        val expense = ledger.filter { it.kind == "out" }.sumOf { it.amount }

        return buildString {
            appendLine("AgriNova — Farm Summary Report")
            appendLine("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}")
            appendLine("Farmer ID: ${prof.farmerId} | Name: ${prof.name}")
            appendLine("Village: ${prof.village}, District: ${prof.district}, State: ${prof.state}")
            appendLine("Land: ${prof.bigha} bigha (≈ ${String.format(Locale.US, "%.2f", prof.acres)} acres)")
            appendLine("Points: ${uiState.value.points} | Badge: ${AppCatalogConstants.badgeFor(uiState.value.points).label(lang)}")
            appendLine()
            appendLine("ACCOUNTS")
            appendLine("Income: ₹${LocalizationHelper.formatInr(income)} | Expense: ₹${LocalizationHelper.formatInr(expense)} | Net: ₹${LocalizationHelper.formatInr(income - expense)}")
            appendLine()
            appendLine("FAVORITE CROPS (${favs.size}): ${favs.joinToString(", ") { it.nameEn }}")
            appendLine()
            appendLine("DIAGNOSIS HISTORY (${hist.size})")
            hist.forEach { appendLine("- ${it.cropNameLocal} (${it.cropNameEn}) | ${it.symptomLabel} | ${it.severity}") }
            appendLine()
            appendLine("FARM DIARY (${diary.size})")
            diary.forEach { appendLine("- ${it.dateIso}: ${it.note}") }
        }
    }

    suspend fun exportBackupJson(): String {
        val prefJson = JSONObject(prefs.exportPreferencesJson())
        val ledger = farmDao.observeLedger().first()
        val diary = farmDao.observeDiary().first()
        val tracker = farmDao.observeTracker().first()
        return JSONObject().apply {
            put("app", "agrinova")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("profile", prefJson)
            put("ledgerCount", ledger.size)
            put("diaryCount", diary.size)
            put("trackerCount", tracker.size)
        }.toString(2)
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            prefs.clearAll()
            container.database.clearAllTables()
            container.payloadRepository.ensureDatabaseSeeded()
            showToast(l3("બધો ડેટા સાફ થયો", "सारा डेटा साफ हो गया", "All local data cleared"))
        }
    }

    override fun onCleared() {
        tts?.stop()
        tts?.shutdown()
        super.onCleared()
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app) as T
    }
}
