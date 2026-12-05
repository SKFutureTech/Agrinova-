package com.example.data.payload

import com.example.data.model.AppLanguage
import com.example.data.model.MandiCropOption
import com.example.data.model.MspCropRate
import com.example.data.model.MspSeasonGroup

data class BadgeTier(
    val minPoints: Int,
    val titleGu: String,
    val titleHi: String,
    val titleEn: String,
    val emoji: String
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> "$emoji $titleGu"
        AppLanguage.HI -> "$emoji $titleHi"
        AppLanguage.EN -> "$emoji $titleEn"
    }
}

data class SeedRateItem(
    val gu: String,
    val hi: String,
    val en: String,
    val kgPerAcre: Double
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }
}

data class AutoCalendarCrop(
    val gu: String,
    val hi: String,
    val en: String,
    val offsets: List<Int> // [weeding, topDress, pestSpray, stopSpray, harvest]
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }
}

data class LedgerCategoryMeta(
    val key: String,
    val labelGu: String,
    val labelHi: String,
    val labelEn: String,
    val colorHex: Long
) {
    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> labelGu
        AppLanguage.HI -> labelHi
        AppLanguage.EN -> labelEn
    }
}

object AppCatalogConstants {

    val CATEGORY_ORDER = listOf("Trees", "Grains", "Cash Crops", "Vegetables", "Fruits", "Flowers", "Herbs")

    val CATEGORY_EMOJI = mapOf(
        "Trees" to "🌳",
        "Grains" to "🌾",
        "Cash Crops" to "🌱",
        "Vegetables" to "🥬",
        "Fruits" to "🍎",
        "Flowers" to "🌸",
        "Herbs" to "🌿"
    )

    val CATEGORY_LABEL_GU = mapOf(
        "Trees" to "વૃક્ષ",
        "Grains" to "અનાજ",
        "Cash Crops" to "રોકડિયા",
        "Vegetables" to "શાકભાજી",
        "Fruits" to "ફળ",
        "Flowers" to "ફૂલ",
        "Herbs" to "ઔષધિ"
    )

    val MEDICINE_TYPE_EMOJI = mapOf(
        "કીટકનાશક" to "🐛",
        "ફૂગનાશક" to "🍄",
        "નીંદણનાશક" to "🌱",
        "માટી સુધારક" to "🪨",
        "જૈવિક" to "🌿",
        "ખાતર" to "🧪",
        "કોમ્બો" to "⚗️"
    )

    val SYMPTOM_LABELS_GU = mapOf(
        "holes" to "🕳️ કાણાં / કરડવું",
        "yellowing" to "🟡 પાન પીળા",
        "spots" to "🍂 ફૂગ ડાઘ",
        "curl" to "🌀 પાન વળવા",
        "wilting" to "🥀 કરમાવું",
        "healthy" to "✅ સ્વસ્થ"
    )

    val DEPTH_BY_CATEGORY = mapOf(
        "Trees" to 6.0,
        "Grains" to 5.0,
        "Cash Crops" to 5.0,
        "Vegetables" to 4.0,
        "Fruits" to 6.0,
        "Flowers" to 4.0,
        "Herbs" to 3.0
    )

    val FG_CATEGORY_KEYS = mapOf(
        "Trees" to "tree",
        "Grains" to "grain",
        "Cash Crops" to "cash",
        "Vegetables" to "veg",
        "Fruits" to "fruit",
        "Flowers" to "flower",
        "Herbs" to "herb"
    )

    val ROTATION_MAP = mapOf(
        "Trees" to listOf("Herbs", "Vegetables", "Flowers"),
        "Grains" to listOf("Cash Crops", "Herbs", "Vegetables"),
        "Cash Crops" to listOf("Grains", "Vegetables", "Herbs"),
        "Vegetables" to listOf("Grains", "Cash Crops", "Herbs"),
        "Fruits" to listOf("Vegetables", "Herbs", "Flowers"),
        "Flowers" to listOf("Grains", "Vegetables", "Cash Crops"),
        "Herbs" to listOf("Grains", "Cash Crops", "Vegetables")
    )

    val BADGES = listOf(
        BadgeTier(0, "શરૂઆત", "शुरुआत", "Starter", "🌰"),
        BadgeTier(20, "નવો કિસાન", "नया किसान", "New Farmer", "🌱"),
        BadgeTier(60, "કુશળ કિસાન", "कुशल किसान", "Skilled Farmer", "🌿"),
        BadgeTier(150, "માસ્ટર કિસાન", "मास्टर किसान", "Master Farmer", "🌾"),
        BadgeTier(300, "ચેમ્પિયન", "चैंपियन", "Champion", "🏆"),
        BadgeTier(600, "કિસાન રાજા", "किसान राजा", "Farmer King", "👑")
    )

    fun badgeFor(points: Int): BadgeTier = BADGES.lastOrNull { points >= it.minPoints } ?: BADGES.first()

    val LEDGER_EXPENSE_CATEGORIES = listOf(
        LedgerCategoryMeta("seed", "🌰 બીજ", "🌰 बीज", "🌰 Seeds", 0xFF8D6E2FL),
        LedgerCategoryMeta("fert", "🧪 ખાતર", "🧪 खाद", "🧪 Fertilizer", 0xFF6F4E37L),
        LedgerCategoryMeta("med", "💊 દવા", "💊 दवा", "💊 Medicine", 0xFF0077B6L),
        LedgerCategoryMeta("lab", "👷 મજૂરી", "👷 मजदूरी", "👷 Labour", 0xFFE76F51L),
        LedgerCategoryMeta("water", "💧 પાણી", "💧 सिंचाई", "💧 Irrigation", 0xFF00B4D8L),
        LedgerCategoryMeta("diesel", "🚜 ડીઝલ", "🚜 डीजल", "🚜 Diesel", 0xFFBC6C25L),
        LedgerCategoryMeta("oth", "📦 અન્ય", "📦 अन्य", "📦 Other", 0xFF6D597AL)
    )

    val LEDGER_INCOME_CATEGORIES = listOf(
        LedgerCategoryMeta("sale", "🌾 વેચાણ", "🌾 बिक्री", "🌾 Crop Sale", 0xFF2D6A4FL),
        LedgerCategoryMeta("oth", "💵 અન્ય", "💵 अन्य", "💵 Other Income", 0xFF40916CL)
    )

    val MANDI_STATES = listOf(
        "All India", "Gujarat", "Rajasthan", "Maharashtra", "Madhya Pradesh", "Uttar Pradesh",
        "Punjab", "Haryana", "Karnataka", "Andhra Pradesh", "Telangana",
        "Tamil Nadu", "West Bengal", "Bihar", "Odisha", "Chhattisgarh",
        "Kerala", "Assam", "Jharkhand", "Uttarakhand", "Himachal Pradesh"
    )

    val MANDI_CROP_OPTIONS = listOf(
        MandiCropOption("કપાસ", "कपास", "Cotton", "Cotton", "cotton", 8267),
        MandiCropOption("મગફળી", "मूंगफली", "Groundnut", "Groundnut", "groundnut", 7517),
        MandiCropOption("ઘઉં", "गेहूं", "Wheat", "Wheat", "wheat", 2610),
        MandiCropOption("બાજરી", "बाजरा", "Bajra", "Bajra(Pearl Millet/Cumbu)", "bajra", 2900),
        MandiCropOption("જીરું", "जीरा", "Cumin", "Cummin Seed(Jeera)", "cummin", 0),
        MandiCropOption("એરંડા", "अरंडी", "Castor", "Castor Seed", "castor", 0),
        MandiCropOption("ડુંગળી", "प्याज", "Onion", "Onion", "onion", 0),
        MandiCropOption("બટાટા", "आलू", "Potato", "Potato", "potato", 0),
        MandiCropOption("ટામેટા", "टमाटर", "Tomato", "Tomato", "tomato", 0),
        MandiCropOption("ચણા", "चना", "Gram", "Bengal Gram(Gram)(Whole)", "gram", 5958),
        MandiCropOption("રાયડો/સરસવ", "सरसों", "Mustard", "Mustard", "mustard", 6613),
        MandiCropOption("સોયાબીન", "सोयाबीन", "Soybean", "Soyabean", "soya", 5708),
        MandiCropOption("ડાંગર", "धान", "Paddy", "Paddy(Dhan)(Common)", "paddy", 2441),
        MandiCropOption("મકાઈ", "मक्का", "Maize", "Maize", "maize", 2410),
        MandiCropOption("તુવેર", "अरहर", "Tur", "Arhar (Tur/Red Gram)(Whole)", "arhar", 8450),
        MandiCropOption("તલ", "तिल", "Sesamum", "Sesamum(Sesame,Gingelly,Til)", "sesam", 10346),
        MandiCropOption("મગ", "मूंग", "Moong", "Moath Dal", "moong", 8780),
        MandiCropOption("અડદ", "उड़द", "Urad", "Black Gram (Urd Beans)(Whole)", "black gram", 8200)
    )

    val OFFLINE_MSP_SEASONS = listOf(
        MspSeasonGroup(
            seasonTitle = "Kharif 2026-27",
            entries = listOf(
                MspCropRate("ડાંગર (સામાન્ય)", "धान (सामान्य)", "Paddy (common)", 2441),
                MspCropRate("જુવાર (હાઇબ્રિડ)", "ज्वार (हाइब्रिड)", "Jowar (hybrid)", 4023),
                MspCropRate("બાજરી", "बाजरा", "Bajra", 2900),
                MspCropRate("મકાઈ", "मक्का", "Maize", 2410),
                MspCropRate("તુવેર", "अरहर", "Tur", 8450),
                MspCropRate("મગ", "मूंग", "Moong", 8780),
                MspCropRate("અડદ", "उड़द", "Urad", 8200),
                MspCropRate("મગફળી", "मूंगफली", "Groundnut", 7517),
                MspCropRate("સૂર્યમુખી", "सूरजमुखी", "Sunflower", 8343),
                MspCropRate("સોયાબીન", "सोयाबीन", "Soybean", 5708),
                MspCropRate("તલ", "तिल", "Sesamum", 10346),
                MspCropRate("કપાસ (મધ્યમ)", "कपास (मध्यम)", "Cotton (medium)", 8267),
                MspCropRate("કપાસ (લાંબો)", "कपास (लंबा)", "Cotton (long)", 8667)
            )
        ),
        MspSeasonGroup(
            seasonTitle = "Rabi RMS 2027-28",
            entries = listOf(
                MspCropRate("ઘઉં", "गेहूं", "Wheat", 2610),
                MspCropRate("જવ", "जौ", "Barley", 2286),
                MspCropRate("ચણા", "चना", "Gram", 5958),
                MspCropRate("મસૂર", "मसूर", "Lentil", 7390),
                MspCropRate("રાયડો/સરસવ", "सरसों", "Mustard", 6613),
                MspCropRate("કુસુમ", "कुसुम", "Safflower", 7215)
            )
        )
    )

    val AUTO_CALENDAR_CROPS = listOf(
        AutoCalendarCrop("ઘઉં", "गेहूं", "Wheat", listOf(21, 30, 45, 100, 120)),
        AutoCalendarCrop("કપાસ", "कपास", "Cotton", listOf(20, 35, 60, 150, 170)),
        AutoCalendarCrop("મગફળી", "मूंगफली", "Groundnut", listOf(20, 30, 45, 95, 110)),
        AutoCalendarCrop("જીરું", "जीरा", "Cumin", listOf(20, 35, 50, 80, 100)),
        AutoCalendarCrop("ડાંગર", "धान", "Paddy", listOf(15, 25, 45, 100, 120)),
        AutoCalendarCrop("ડુંગળી", "प्याज", "Onion", listOf(25, 40, 60, 110, 130)),
        AutoCalendarCrop("ચણા", "चना", "Gram", listOf(25, 35, 50, 100, 115)),
        AutoCalendarCrop("એરંડા", "अरंडी", "Castor", listOf(20, 40, 70, 110, 130)),
        AutoCalendarCrop("બાજરી", "बाजरा", "Bajra", listOf(15, 25, 40, 75, 90)),
        AutoCalendarCrop("મકાઈ", "मक्का", "Maize", listOf(20, 30, 45, 85, 100)),
        AutoCalendarCrop("સોયાબીન", "सोयाबीन", "Soybean", listOf(20, 30, 45, 85, 100)),
        AutoCalendarCrop("રાયડો", "सरसों", "Mustard", listOf(20, 30, 45, 95, 115))
    )

    val SEED_RATES = listOf(
        SeedRateItem("ઘઉં", "गेहूं", "Wheat", 45.0),
        SeedRateItem("ડાંગર (રોપ)", "धान (रोपाई)", "Paddy (transplant)", 9.0),
        SeedRateItem("બાજરી", "बाजरा", "Bajra", 2.0),
        SeedRateItem("મકાઈ", "मक्का", "Maize", 9.0),
        SeedRateItem("કપાસ", "कपास", "Cotton", 1.0),
        SeedRateItem("મગફળી (દાણા)", "मूंगफली (दाने)", "Groundnut (kernel)", 50.0),
        SeedRateItem("એરંડા", "अरंडी", "Castor", 5.0),
        SeedRateItem("સોયાબીન", "सोयाबीन", "Soybean", 28.0),
        SeedRateItem("તુવેર", "अरहर", "Pigeon pea", 7.0),
        SeedRateItem("મગ / અડદ", "मूंग / उड़द", "Moong / Urad", 7.0),
        SeedRateItem("તલ", "तिल", "Sesame", 2.0),
        SeedRateItem("ચણા", "चना", "Gram", 35.0),
        SeedRateItem("રાયડો", "सरसों", "Mustard", 2.0),
        SeedRateItem("જીરું", "जीरा", "Cumin", 7.0),
        SeedRateItem("ધાણા", "धनिया", "Coriander", 9.0),
        SeedRateItem("વરિયાળી", "सौंफ", "Fennel", 4.0),
        SeedRateItem("સૂર્યમુખી", "सूरजमुखी", "Sunflower", 2.0),
        SeedRateItem("ડુંગળી (નર્સરી)", "प्याज (नर्सरी)", "Onion (nursery)", 4.0),
        SeedRateItem("બટાટા (કંદ)", "आलू (कंद)", "Potato (tubers)", 900.0),
        SeedRateItem("લસણ (કળી)", "लहसुन (कली)", "Garlic (cloves)", 180.0)
    )

    val MONTH_NAMES_SHORT = mapOf(
        AppLanguage.GU to listOf("જાન્યુ", "ફેબ્રુ", "માર્ચ", "એપ્રિલ", "મે", "જૂન", "જુલાઈ", "ઓગસ્ટ", "સપ્ટે", "ઓક્ટો", "નવે", "ડિસે"),
        AppLanguage.HI to listOf("जन॰", "फर॰", "मार्च", "अप्रै॰", "मई", "जून", "जुलाई", "अग॰", "सित॰", "अक्टू॰", "नव॰", "दिस॰"),
        AppLanguage.EN to listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    )

    val SEASON_CROPS_DICTIONARY = mapOf(
        "sgn" to Triple("ઉનાળુ મગફળી", "ग्रीष्म मूंगफली", "Summer groundnut"),
        "sbj" to Triple("ઉનાળુ બાજરી", "ग्रीष्म बाजरा", "Summer bajra"),
        "bhi" to Triple("ભીંડા", "भिंडी", "Okra"),
        "tar" to Triple("તરબૂચ", "तरबूज", "Watermelon"),
        "tet" to Triple("ટેટી", "खरबूजा", "Muskmelon"),
        "mug" to Triple("મગ", "मूंग", "Moong"),
        "ada" to Triple("અડદ", "उड़द", "Urad"),
        "cho" to Triple("ચોળી", "लोबिया", "Cowpea"),
        "she" to Triple("શેરડી", "गन्ना", "Sugarcane"),
        "guv" to Triple("ગુવાર", "ग्वार", "Cluster bean"),
        "jow" to Triple("ચારા જુવાર", "चारा ज्वार", "Fodder sorghum"),
        "sha" to Triple("ઉનાળુ શાકભાજી", "ग्रीष्म सब्जियां", "Summer vegetables"),
        "dha" to Triple("લીલો પડવાશ (ઢૈંચા)", "हरी खाद (ढैंचा)", "Green manure (dhaincha)"),
        "cot" to Triple("કપાસ", "कपास", "Cotton"),
        "gn" to Triple("મગફળી", "मूंगफली", "Groundnut"),
        "tur" to Triple("તુવેર", "अरहर", "Pigeon pea"),
        "baj" to Triple("બાજરી", "बाजरा", "Bajra"),
        "era" to Triple("એરંડા", "अरंडी", "Castor"),
        "soy" to Triple("સોયાબીન", "सोयाबीन", "Soybean"),
        "til" to Triple("તલ", "तिल", "Sesame"),
        "mak" to Triple("મકાઈ", "मक्का", "Maize"),
        "pad" to Triple("ડાંગર", "धान", "Paddy"),
        "onu" to Triple("ડુંગળી નર્સરી", "प्याज नर्सरी", "Onion nursery"),
        "tom" to Triple("ટામેટા નર્સરી", "टमाटर नर्सरी", "Tomato nursery"),
        "ray" to Triple("રાયડો", "सरसों", "Mustard"),
        "cha" to Triple("ચણા", "चना", "Gram"),
        "bat" to Triple("બટાટા", "आलू", "Potato"),
        "whe" to Triple("ઘઉં", "गेहूं", "Wheat"),
        "jir" to Triple("જીરું", "जीरा", "Cumin"),
        "dhn" to Triple("ધાણા", "धनिया", "Coriander"),
        "var" to Triple("વરિયાળી", "सौंफ", "Fennel"),
        "las" to Triple("લસણ", "लहसुन", "Garlic"),
        "dun" to Triple("ડુંગળી રોપણી", "प्याज रोपाई", "Onion transplant"),
        "mar" to Triple("મરચાં", "मिर्च", "Chilli")
    )

    val MONTH_SOWING_AND_WORK = listOf(
        listOf("sgn", "sbj", "bhi", "tar", "she") to Triple("ઘઉંમાં પિયત, ઠંડીથી પાક બચાવો", "गेहूं में सिंचाई, ठंड से फसल बचाएं", "Irrigate wheat, protect crops from cold"),
        listOf("mug", "ada", "tar", "tet", "cho", "she") to Triple("ઉનાળુ પાકની માવજત, ખાતર આપો", "गर्मी की फसल की देखभाल, खाद दें", "Care for summer crops, apply fertilizer"),
        listOf("guv", "jow", "sha", "bhi") to Triple("ચણા/ઘઉં લણણી શરૂ, ઉનાળુ પિયત વધારો", "चना/गेहूं कटाई शुरू, सिंचाई बढ़ाएं", "Gram/wheat harvest begins, increase irrigation"),
        listOf("jow", "sha", "guv") to Triple("લણણી પછી સંગ્રહ, ઊંડી ખેડ કરો", "कटाई के बाद भंडारण, गहरी जुताई करें", "Store harvest, do deep ploughing"),
        listOf("dha") to Triple("ઊંડી ખેડ, સેન્દ્રિય ખાતર, જમીન ચકાસણી", "गहरी जुताई, जैविक खाद, मिट्टी जांच", "Deep ploughing, organic manure, soil test"),
        listOf("cot", "gn", "tur", "baj", "era") to Triple("વરસાદ પછી વાવણી, બીજ માવજત અવશ્ય કરો", "बारिश के बाद बुवाई, बीज उपचार करें", "Sow after rain, treat seeds first"),
        listOf("soy", "mug", "ada", "til", "mak", "pad") to Triple("નિંદામણ અને પ્રથમ ખાતર, પાણી ભરાવો ન થવા દો", "निराई और पहली खाद, जलभराव न होने दें", "Weeding & first top-dressing, avoid waterlogging"),
        listOf("pad", "cho", "guv") to Triple("જીવાત/ફૂગનું ધ્યાન, ડાંગર રોપણી પૂરી કરો", "कीट/फफूंद पर नजर, धान रोपाई पूरी करें", "Watch pests/fungus, finish paddy transplanting"),
        listOf("onu", "tom", "ray", "jow") to Triple("રવી માટે જમીન તૈયાર કરો, નર્સરી નાખો", "रबी के लिए खेत तैयार करें, नर्सरी डालें", "Prepare fields for rabi, start nurseries"),
        listOf("ray", "cha", "bat", "onu") to Triple("ખરીફ લણણી, રવી વાવણી શરૂ", "खरीफ कटाई, रबी बुवाई शुरू", "Kharif harvest, rabi sowing starts"),
        listOf("whe", "jir", "dhn", "cha", "var", "las") to Triple("રવી વાવણીનો મુખ્ય સમય, બીજ માવજત કરો", "रबी बुवाई का मुख्य समय, बीज उपचार करें", "Main rabi sowing time, treat seeds"),
        listOf("whe", "dun", "mar", "las", "bat") to Triple("પ્રથમ પિયત, ઠંડી/હિમથી પાક બચાવો", "पहली सिंचाई, पाला/ठंड से बचाव", "First irrigation, protect from frost")
    )

    val HOW_CATEGORIES = mapOf(
        "mkf" to listOf("jeevamrut", "vermi", "compost", "panch", "ghan"),
        "mkp" to listOf("neemark", "dash", "agni", "garlic"),
        "mkt" to listOf("nursery", "graft", "mulch", "drip", "seedtreat", "sample")
    )

    val HOW_STEP_QUERIES = mapOf(
        "jeevamrut" to listOf("blue plastic drum 200 litre", "desi cow dung", "jaggery gram flour besan", "stirring organic liquid fertilizer drum", "jeevamrut irrigation field", "jeevamrut organic fertilizer"),
        "vermi" to listOf("vermicompost bed shade", "dry leaves straw layer", "cow dung heap", "earthworms vermicompost", "watering vermicompost bed", "vermicompost finished compost"),
        "compost" to listOf("compost pit digging", "farm waste leaves pile", "cow dung layer compost", "turning compost pile", "finished compost soil", "compost pit farm"),
        "panch" to listOf("cow dung ghee mixing", "cow urine", "curd milk coconut water", "ripe banana jaggery", "panchagavya spraying plants", "panchagavya organic"),
        "ghan" to listOf("dry cow dung spread", "jeevamrut liquid", "cow dung balls hand made", "drying cow dung powder", "organic manure sacks", "ghan jeevamrut"),
        "neemark" to listOf("neem leaves fresh", "grinding neem leaves", "straining liquid cloth", "spraying neem extract crop", "neem spray pest control", "neem leaf extract"),
        "dash" to listOf("bitter leaves collection neem", "cow urine dung drum", "garlic green chilli", "fermentation drum organic", "spraying organic pesticide", "dashaparni ark"),
        "agni" to listOf("cow urine bucket", "tobacco leaves chilli garlic", "boiling pot herbal extract", "filtering herbal extract", "spraying caterpillar crop", "agniastra organic pesticide"),
        "garlic" to listOf("garlic cloves crushed", "green chilli crushed", "mixing soap solution", "knapsack sprayer filling", "spraying vegetable crop evening", "garlic chilli spray"),
        "nursery" to listOf("raised nursery bed", "nursery soil mix sand compost", "sowing seeds nursery rows", "nursery watering can straw", "vegetable seedlings transplanting", "nursery seedlings"),
        "graft" to listOf("rootstock scion selection", "grafting knife cut", "joining scion rootstock", "grafting tape wrap", "grafted plant shoots", "fruit tree grafting"),
        "mulch" to listOf("irrigated field surface", "straw mulch field", "plastic mulch film field", "transplanting mulch holes", "mulched vegetable crop", "mulching farm"),
        "drip" to listOf("drip irrigation filter pump", "drip main pipe field", "drip lateral drippers plants", "drip irrigation leak check", "fertigation drip", "drip irrigation field"),
        "seedtreat" to listOf("seed treatment tub", "trichoderma powder", "seed coating jaggery water", "drying seeds shade", "sowing treated seed", "seed treatment"),
        "sample" to listOf("soil sampling zigzag field", "V shaped hole soil sample", "soil slice spade", "mixing soil sample", "soil sample bag label", "soil sample")
    )

    val INFO_SECTION_COUNTS = mapOf(
        "soil" to 6, "irr" to 5, "org" to 6, "safe" to 6,
        "mach" to 7, "animal" to 6, "store" to 6, "scheme" to 5
    )

    val INFO_QUERIES = mapOf(
        "soil" to listOf("black cotton soil field", "sandy soil farm", "alluvial loam soil", "saline soil white crust", "gypsum soil amendment", "soil jar test"),
        "irr" to listOf("flood irrigation field", "sprinkler irrigation crop", "drip irrigation vegetables", "wheat irrigation field", "farm pond water harvesting"),
        "org" to listOf("organic farming small farm", "green manure sunn hemp field", "neem organic pest control", "organic certification farm", "organic inputs vermicompost", "organic vegetables market"),
        "safe" to listOf("farmer protective gear spraying", "spraying downwind farm", "washing hands soap", "first aid poisoning", "pesticide storage locked", "pesticide label triangle colour"),
        "mach" to listOf("tractor farm", "cultivator plough field", "seed drill", "power sprayer farm", "combine harvester wheat", "rotavator machine", "farm machinery rental"),
        "animal" to listOf("dairy cow feeding fodder", "cattle vaccination", "cattle shed housing", "sick cow veterinarian", "silage pit maize", "goat poultry farm"),
        "store" to listOf("grain drying tarpaulin sun", "grain storage bags godown", "rat pest grain store", "selling crops mandi", "godown hygiene", "grading packing produce"),
        "scheme" to listOf("PM Kisan farmers India", "crop insurance farmer field damage", "kisan credit card bank farmer", "soil health card India", "e-NAM mandi online")
    )

    val ENCYCLOPEDIA_COUNTS = mapOf(
        "fert" to 18, "bug" to 10, "def" to 10, "weed" to 8, "tool" to 14, "breed" to 8
    )

    val ENCYCLOPEDIA_QUERIES = mapOf(
        "fert" to listOf("urea fertilizer granules", "DAP fertilizer granules", "muriate of potash fertilizer", "single super phosphate fertilizer", "NPK 19 19 19 water soluble fertilizer", "zinc sulphate fertilizer", "gypsum powder agriculture", "vermicompost", "farmyard manure", "compost heap", "neem cake fertilizer", "bone meal fertilizer", "jeevamrut liquid", "panchagavya", "dhaincha green manure", "seaweed extract fertilizer", "humic acid", "rhizobium biofertilizer packet"),
        "bug" to listOf("ladybird beetle aphids", "green lacewing", "trichogramma trichocard", "spider on web crop", "earthworm soil", "honey bee flower", "praying mantis", "dragonfly", "parasitoid wasp", "owl drongo farm bird"),
        "def" to listOf("nitrogen deficiency leaves", "phosphorus deficiency purple leaves", "potassium deficiency leaf scorch", "magnesium deficiency leaves", "iron deficiency chlorosis", "zinc deficiency khaira", "boron deficiency fruit cracking", "blossom end rot tomato", "sulphur deficiency leaves", "manganese deficiency leaves"),
        "weed" to listOf("parthenium weed", "bermuda grass cynodon", "nutsedge cyperus rotundus", "amaranthus weed", "echinochloa barnyard grass", "phalaris minor wheat weed", "chenopodium album", "water hyacinth"),
        "tool" to listOf("sickle harvesting", "spade hoe farm", "khurpi weeding", "wooden plough bullock", "tractor farm", "rotavator", "power tiller", "seed drill", "knapsack sprayer", "drone spraying crops", "thresher machine", "chaff cutter", "water pump set farm", "drip irrigation kit"),
        "breed" to listOf("Gir cow", "Kankrej cow", "Sahiwal cow", "Murrah buffalo", "Jaffarabadi buffalo", "Banni buffalo", "Jamnapari goat", "Sirohi goat")
    )

    val PEST_QUERIES = listOf("aphid colony leaf", "whitefly insect leaf", "pink bollworm cotton boll", "fall armyworm maize", "thrips damage leaf", "spider mite webbing leaf", "stem borer dead heart rice", "tomato fruit borer larva")
    val DISEASE_QUERIES = listOf("powdery mildew leaf", "downy mildew leaf", "wheat leaf rust", "fusarium wilt plant", "early blight leaf", "leaf spot disease", "root rot plant", "yellow mosaic virus leaf")
    val GLOSSARY_QUERIES = listOf("seed treatment", "weeding field", "irrigation field", "basal fertilizer application", "top dressing fertilizer", "crop rotation", "green manure", "mulching field", "grafting tree", "pheromone trap", "emulsifiable concentrate pesticide", "wettable powder pesticide", "pesticide spray waiting", "kharif crops monsoon India", "rabi crops wheat field")
    val TIP_QUERIES = listOf("early morning irrigation field", "farmer scouting crop leaves", "rotted farmyard manure", "reading pesticide label", "crop rotation fields", "soil testing", "certified seed packets", "spraying pesticide evening", "bees pollinating flower", "farm accounts notebook", "drainage channel field rain", "onion potato storage", "neem cake soil", "cow dung urine jeevamrut", "crop residue compost", "weather forecast farmer phone", "fresh vegetables harvest morning", "fruit orchard spacing", "spray pump washing", "small plot trial variety")
    val FAQ_QUERIES = listOf("fertilizer application field", "spraying rain crop", "seed germination seedlings", "yellow leaves nutrient deficiency", "hybrid seed corn", "drip irrigation cost", "organic farming small", "groundnut pods", "cotton square drop", "farmer income market")
    val CALENDAR_QUERIES = listOf("winter wheat field irrigation", "summer vegetables field", "wheat harvest", "deep ploughing summer", "farm preparation seeds fertilizer", "monsoon sowing cotton groundnut", "weeding crops", "crop pest scouting", "vegetable nursery", "kharif harvest", "sowing wheat cumin", "frost protection farm")

    val GALLERY_PRACTICE_QUERIES = listOf(
        "tractor ploughing field", "rotavator soil preparation", "seed drill sowing", "paddy transplanting",
        "drip irrigation field", "sprinkler irrigation farm", "flood irrigation furrow", "plastic mulch film farming",
        "polyhouse greenhouse vegetables", "vermicompost bed", "compost pit farm", "farmyard manure spreading",
        "knapsack sprayer pesticide spraying", "drone spraying crops", "weeding by hand field", "pheromone trap insect",
        "yellow sticky trap", "intercropping field", "wheat harvesting combine", "cotton picking",
        "groundnut harvesting", "sugarcane harvesting", "threshing grain", "grain storage silo",
        "cold storage vegetables", "nursery seedling tray", "fruit tree grafting", "pruning fruit tree",
        "soil sampling", "soil testing kit", "farm pond water harvesting", "contour bund farming",
        "green manure sunn hemp", "dairy cow farm", "goat farming", "poultry farm",
        "fish pond aquaculture", "beekeeping honey bee", "solar water pump farm", "vegetable market mandi",
        "packing fresh produce", "organic farming field", "scarecrow field", "hydroponic farming"
    )
}
