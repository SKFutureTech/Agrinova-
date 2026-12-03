package com.example.data.model

enum class NewsRegionMode { INDIA, GUJARAT, STATE }

data class NewsArticle(
    val id: String,
    val title: String,
    val translatedTitle: String? = null,
    val source: String,
    val link: String,
    val publishedAtMillis: Long,
    val regionKey: String,
    val langCode: String,
    val isBookmarked: Boolean = false,
    val isAiTranslated: Boolean = false
)

data class MandiCropOption(
    val gu: String,
    val hi: String,
    val en: String,
    val agmarknetCommodity: String,
    val searchKeyword: String,
    val mspPerQuintal: Int
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }
}

data class MandiPriceRecord(
    val commodity: String,
    val variety: String,
    val market: String,
    val district: String,
    val state: String,
    val arrivalDate: String,
    val minPricePerQuintal: Double,
    val maxPricePerQuintal: Double,
    val modalPricePerQuintal: Double
) {
    val modalPricePerKg: Double get() = modalPricePerQuintal / 100.0
    val modalPricePer20Kg: Double get() = modalPricePerQuintal * 0.2
}

data class MspSeasonGroup(
    val seasonTitle: String,
    val entries: List<MspCropRate>
)

data class MspCropRate(
    val gu: String,
    val hi: String,
    val en: String,
    val mspPerQuintal: Int
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }
    val per20Kg: Double get() = mspPerQuintal * 0.2
    val perKg: Double get() = mspPerQuintal / 100.0
}

data class LeafColorAnalysis(
    val greenRatio: Float,
    val yellowRatio: Float,
    val brownRatio: Float,
    val whiteRatio: Float,
    val redPurpleRatio: Float,
    val isUnclear: Boolean,
    val findings: List<String>,
    val actions: List<String>
)

data class GeminiVisionDiagnosis(
    val crop: String,
    val problem: String,
    val confidence: String,
    val symptomsSeen: String,
    val organicTreatment: String,
    val chemicalTreatment: String,
    val prevention: String,
    val uncertaintyNote: String
)

sealed interface AsyncUiState<out T> {
    data object Idle : AsyncUiState<Nothing>
    data object Loading : AsyncUiState<Nothing>
    data class Success<T>(val data: T) : AsyncUiState<T>
    data class Error(val message: String) : AsyncUiState<Nothing>
}
