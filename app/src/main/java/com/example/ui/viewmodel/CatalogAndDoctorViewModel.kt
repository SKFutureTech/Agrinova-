package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import com.example.data.local.CartItemEntity
import com.example.data.local.DiagnosisHistoryEntity
import com.example.data.model.AppLanguage
import com.example.data.model.CropInfo
import com.example.data.model.LeafColorAnalysis
import com.example.data.model.MedicineInfo
import com.example.data.model.SymptomInfo
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.data.payload.toModel
import com.example.data.remote.GeminiVisionResult
import com.example.data.remote.SmartPlantReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctAnswer: String,
    val selectedIndex: Int = -1
)

data class SymptomDiagnosisReport(
    val crop: CropInfo,
    val symptomKey: String,
    val symptom: SymptomInfo,
    val matchedMedicine: MedicineInfo?,
    val shareText: String
)

class CatalogAndDoctorViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    private val container = app.container
    private val catalogDao = container.database.catalogDao()
    private val farmDao = container.database.farmRecordDao()
    private val prefs = container.userPrefs

    val cropsFlow: StateFlow<List<CropInfo>> = catalogDao.observeAllCrops()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteCropNames: StateFlow<Set<String>> = catalogDao.observeFavoriteCrops()
        .map { list -> list.map { it.nameEn }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val medicinesFlow: StateFlow<List<MedicineInfo>> = catalogDao.observeAllMedicines()
        .map { list -> list.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cartItems: StateFlow<List<CartItemEntity>> = farmDao.observeCart()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val diagnosisHistory: StateFlow<List<DiagnosisHistoryEntity>> = farmDao.observeDiagnosisHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedSymptomReport = MutableStateFlow<SymptomDiagnosisReport?>(null)
    val selectedSymptomReport: StateFlow<SymptomDiagnosisReport?> = _selectedSymptomReport.asStateFlow()

    private val _leafBitmap = MutableStateFlow<Bitmap?>(null)
    val leafBitmap: StateFlow<Bitmap?> = _leafBitmap.asStateFlow()

    private val _leafColorAnalysis = MutableStateFlow<LeafColorAnalysis?>(null)
    val leafColorAnalysis: StateFlow<LeafColorAnalysis?> = _leafColorAnalysis.asStateFlow()

    private val _geminiVisionLoading = MutableStateFlow(false)
    val geminiVisionLoading: StateFlow<Boolean> = _geminiVisionLoading.asStateFlow()

    private val _geminiVisionResult = MutableStateFlow<GeminiVisionResult?>(null)
    val geminiVisionResult: StateFlow<GeminiVisionResult?> = _geminiVisionResult.asStateFlow()

    private val _smartReportLoading = MutableStateFlow(false)
    val smartReportLoading: StateFlow<Boolean> = _smartReportLoading.asStateFlow()

    private val _smartPlantReport = MutableStateFlow<SmartPlantReport?>(null)
    val smartPlantReport: StateFlow<SmartPlantReport?> = _smartPlantReport.asStateFlow()

    private val _quizQuestion = MutableStateFlow<QuizQuestion?>(null)
    val quizQuestion: StateFlow<QuizQuestion?> = _quizQuestion.asStateFlow()

    val cartTotalRupees: StateFlow<Int> = combine(cartItems, medicinesFlow) { cart, meds ->
        val priceMap = meds.associateBy({ it.nameEn }, { it.price100 })
        cart.sumOf { (priceMap[it.medicineNameEn] ?: 0) * it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun toggleFavoriteCrop(nameEn: String) {
        viewModelScope.launch {
            val currentlyFav = favoriteCropNames.value.contains(nameEn)
            catalogDao.setCropFavorite(nameEn, !currentlyFav)
        }
    }

    fun addToCart(medicineNameEn: String) {
        viewModelScope.launch {
            val existing = farmDao.getCartItem(medicineNameEn)
            val nextQty = (existing?.quantity ?: 0) + 1
            farmDao.upsertCartItem(CartItemEntity(medicineNameEn = medicineNameEn, quantity = nextQty))
        }
    }

    fun removeFromCart(medicineNameEn: String) {
        viewModelScope.launch { farmDao.deleteCartItem(medicineNameEn) }
    }

    fun clearCart() {
        viewModelScope.launch { farmDao.clearCart() }
    }

    fun diagnoseBySymptom(
        crop: CropInfo,
        symptomKey: String,
        lang: AppLanguage,
        locHelper: LocalizationHelper?
    ) {
        viewModelScope.launch {
            val bundle = container.payloadRepository.getBundle()
            val symptom = bundle.symptoms[symptomKey] ?: return@launch
            val firstWord = symptom.market.split(" ").firstOrNull().orEmpty().lowercase()
            val med = bundle.meds.firstOrNull { it.nameEn.lowercase().contains(firstWord) }
            val cropLocal = locHelper?.cropDisplayName(crop, lang) ?: crop.nameGu
            val symLocal = locHelper?.tr(AppCatalogConstants.SYMPTOM_LABELS_GU[symptomKey].orEmpty(), lang)
                ?: symptom.problemGu

            val share = buildString {
                appendLine("🌿 AgriNova Plant Doctor")
                appendLine("🌱 $cropLocal (${crop.nameEn})")
                appendLine("📌 ${locHelper?.tr(symptom.problemGu, lang) ?: symptom.problem}")
                appendLine("🏡 ${locHelper?.tr(symptom.home, lang) ?: symptom.home}")
                appendLine("💊 ${locHelper?.tr(symptom.market, lang) ?: symptom.market}")
                appendLine("📞 Kisan Call Center: 1800-180-1551")
            }

            farmDao.insertDiagnosis(
                DiagnosisHistoryEntity(
                    cropNameEn = crop.nameEn,
                    cropNameLocal = cropLocal,
                    symptomLabel = symLocal,
                    severity = symptom.severity,
                    summaryText = symptom.problem
                )
            )
            prefs.addPoints(10)
            _selectedSymptomReport.value = SymptomDiagnosisReport(
                crop = crop,
                symptomKey = symptomKey,
                symptom = symptom,
                matchedMedicine = med,
                shareText = share
            )
        }
    }

    fun analyzeLeafUri(
        uri: Uri,
        cropHint: String,
        lang: AppLanguage,
        locHelper: LocalizationHelper? = null
    ) {
        viewModelScope.launch {
            val bmp = container.plantDoctorService.loadScaledBitmap(uri, maxDim = 1024) ?: return@launch
            _leafBitmap.value = bmp
            _geminiVisionResult.value = null
            _smartPlantReport.value = null
            val analysis = container.plantDoctorService.analyzeLeafBitmap(bmp, lang)
            _leafColorAnalysis.value = analysis

            if (!analysis.isUnclear) {
                val firstFinding = analysis.findings.firstOrNull().orEmpty().take(70)
                farmDao.insertDiagnosis(
                    DiagnosisHistoryEntity(
                        cropNameEn = cropHint.ifBlank { "Leaf Photo" },
                        cropNameLocal = "📸 ${cropHint.ifBlank { "Photo Scan" }}",
                        symptomLabel = firstFinding,
                        severity = if (analysis.brownRatio >= 0.18f || analysis.yellowRatio >= 0.30f) "Moderate" else "Low",
                        summaryText = analysis.findings.joinToString("\n"),
                        imageUri = uri.toString()
                    )
                )
                generateSmartPlantReportInternal(analysis, cropHint, lang, locHelper)
            }
        }
    }

    fun refreshSmartPlantReport(
        cropHint: String,
        lang: AppLanguage,
        locHelper: LocalizationHelper?
    ) {
        val analysis = _leafColorAnalysis.value ?: return
        if (analysis.isUnclear) {
            _smartPlantReport.value = null
            return
        }
        viewModelScope.launch {
            generateSmartPlantReportInternal(analysis, cropHint, lang, locHelper)
        }
    }

    private suspend fun generateSmartPlantReportInternal(
        analysis: LeafColorAnalysis,
        cropHint: String,
        lang: AppLanguage,
        locHelper: LocalizationHelper?
    ) {
        _smartReportLoading.value = true
        runCatching {
            val bundle = container.payloadRepository.getBundle()
            val prof = prefs.profileFlow.firstOrNull()
            val place = prof?.placeLabel?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(
                    prof?.village?.takeIf { it.isNotBlank() },
                    prof?.district?.takeIf { it.isNotBlank() }
                ).joinToString(", ")
            container.plantDoctorService.generateLiveSmartReport(
                analysis = analysis,
                cropHint = cropHint,
                bundle = bundle,
                lat = prof?.lat,
                lon = prof?.lon,
                placeLabel = place,
                lang = lang,
                locHelper = locHelper
            )
        }.onSuccess { report ->
            _smartPlantReport.value = report
        }
        _smartReportLoading.value = false
    }

    fun runGeminiVisionReport(cropHint: String, lang: AppLanguage) {
        val bmp = _leafBitmap.value ?: return
        if (_leafColorAnalysis.value?.isUnclear == true) return
        viewModelScope.launch {
            _geminiVisionLoading.value = true
            _geminiVisionResult.value = container.plantDoctorService.analyzeWithGeminiVision(bmp, cropHint, lang)
            _geminiVisionLoading.value = false
        }
    }

    fun deleteDiagnosisHistory(id: Long) {
        viewModelScope.launch { farmDao.deleteDiagnosis(id) }
    }

    fun clearDiagnosisHistory() {
        viewModelScope.launch { farmDao.clearDiagnosisHistory() }
    }

    fun loadNextQuizQuestion(lang: AppLanguage, locHelper: LocalizationHelper?) {
        viewModelScope.launch {
            val bundle = container.payloadRepository.getBundle()
            val crops = bundle.crops
            val meds = bundle.meds
            if (crops.isEmpty() || meds.isEmpty()) return@launch

            for (attempt in 0 until 30) {
                val type = (0..3).random()
                val c = crops.random()
                val cName = locHelper?.cropDisplayName(c, lang) ?: c.nameGu
                var q = ""
                var ans = ""
                var pool: List<String> = emptyList()

                when (type) {
                    0 -> {
                        val s = locHelper?.localizedSeed(c, lang) ?: c.seed
                        q = locHelper?.tr("🌱 \"$cName\" નું વાવેતર ક્યારે થાય?", lang) ?: c.nameEn
                        ans = s.seasonGuj
                        pool = crops.mapNotNull { locHelper?.localizedSeed(it, lang)?.seasonGuj }.distinct()
                    }
                    1 -> {
                        val s = locHelper?.localizedSeed(c, lang) ?: c.seed
                        q = locHelper?.tr("⏱️ \"$cName\" નું બીજ ઉગતા કેટલો સમય લાગે?", lang) ?: c.nameEn
                        ans = s.germ
                        pool = crops.mapNotNull { locHelper?.localizedSeed(it, lang)?.germ }.distinct()
                    }
                    2 -> {
                        q = locHelper?.tr("🗂️ \"$cName\" (${c.nameEn}) ક્યા વર્ગનો પાક છે?", lang) ?: c.nameEn
                        ans = locHelper?.categoryLabel(c.category, lang) ?: c.category
                        pool = AppCatalogConstants.CATEGORY_ORDER.map { locHelper?.categoryLabel(it, lang) ?: it }
                    }
                    else -> {
                        val m = meds.random()
                        q = locHelper?.tr("💊 \"${m.nameEn}\" ક્યા પ્રકારની દવા છે?", lang) ?: m.nameEn
                        ans = locHelper?.tr(m.typeGu, lang) ?: m.typeGu
                        pool = meds.map { locHelper?.tr(it.typeGu, lang) ?: it.typeGu }.distinct()
                    }
                }
                val distractors = pool.filter { it.isNotBlank() && it != ans }.shuffled().take(3)
                if (ans.isNotBlank() && distractors.size == 3) {
                    val options = (distractors + ans).shuffled()
                    _quizQuestion.value = QuizQuestion(prompt = q, options = options, correctAnswer = ans)
                    return@launch
                }
            }
        }
    }

    fun answerQuiz(index: Int) {
        val current = _quizQuestion.value ?: return
        if (current.selectedIndex >= 0) return
        val isCorrect = current.options.getOrNull(index) == current.correctAnswer
        _quizQuestion.value = current.copy(selectedIndex = index)
        viewModelScope.launch {
            prefs.recordQuizAnswer(isCorrect)
        }
    }
}
