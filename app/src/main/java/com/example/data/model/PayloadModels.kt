package com.example.data.model

enum class AppLanguage(val code: String, val nativeName: String, val shortBadge: String) {
    GU("gu", "ગુજરાતી", "ગુ"),
    HI("hi", "हिन्दी", "हि"),
    EN("en", "English", "EN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: GU
    }
}

data class SeedInfo(
    val seedGuj: String = "",
    val lookGuj: String = "",
    val rate: String = "",
    val germ: String = "",
    val methodGuj: String = "",
    val seasonGuj: String = "",
    val careGuj: String = "",
    val harvest: String = "",
    val special: String = "",
    val seedHin: String = "",
    val lookHin: String = "",
    val methodHin: String = ""
)

data class CropInfo(
    val nameEn: String,
    val nameHi: String,
    val wikiKey: String,
    val nameGu: String,
    val category: String,
    val season: String,
    val seed: SeedInfo
)

data class MedicineInfo(
    val nameEn: String,
    val nameGu: String,
    val typeGu: String,
    val price100: Int,
    val price1L: Int,
    val dosage: String,
    val target: String,
    val safety: String,
    val waitDays: Int
)

data class SymptomInfo(
    val key: String,
    val problem: String,
    val problemGu: String,
    val severity: String,
    val home: String,
    val homeCost: String,
    val market: String,
    val marketCost: String,
    val prevention: String
)

data class OrganicRecipe(
    val nameGu: String,
    val items: String,
    val use: String,
    val cost: String
)

data class GovtScheme(
    val title: String,
    val summary: String
)

data class StateOption(
    val key: String,
    val nameGu: String,
    val nameHi: String,
    val nameEn: String
) {
    fun localized(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> nameGu
        AppLanguage.HI -> nameHi
        AppLanguage.EN -> nameEn
    }
}

data class PayloadBundle(
    val crops: List<CropInfo>,
    val meds: List<MedicineInfo>,
    val symptoms: Map<String, SymptomInfo>,
    val recipes: List<OrganicRecipe>,
    val schemes: List<GovtScheme>,
    val fertNpk: Map<String, List<Int>>,
    val tr: Map<String, Map<String, String>>,
    val t3: Map<String, List<String>>,
    val states: List<StateOption>
)
