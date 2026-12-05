package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Log
import com.example.data.model.AppLanguage
import com.example.data.model.CropInfo
import com.example.data.model.LeafColorAnalysis
import com.example.data.model.MedicineInfo
import com.example.data.model.PayloadBundle
import com.example.data.model.SymptomInfo
import com.example.data.payload.LocalizationHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val PLANT_DOCTOR_TAG = "PlantDoctorService"
private const val WIKI_UA = "AgriNova-Android/1.0 (https://agrinova.app; agrotech-catalog)"

sealed interface GeminiVisionResult {
    data class Success(val reportMarkdown: String) : GeminiVisionResult
    data class Error(val message: String) : GeminiVisionResult
}

enum class PlantHealthSeverity {
    HEALTHY,
    MILD,
    MODERATE,
    HIGH,
    UNCLEAR
}

data class WebPathologyReference(
    val title: String,
    val summary: String,
    val thumbnailUrl: String?,
    val articleUrl: String
)

data class LiveWeatherDiseaseRisk(
    val tempC: Double,
    val humidityPct: Int,
    val windKmh: Double,
    val precipMm: Double,
    val riskLevel: String,
    val riskLabel: String,
    val sprayAdvice: String,
    val placeLabel: String
)

data class SmartPlantReport(
    val healthScore: Int,
    val severity: PlantHealthSeverity,
    val conditionKey: String,
    val conditionTitle: String,
    val conditionDetail: String,
    val colorAnalysis: LeafColorAnalysis,
    val matchedCrop: CropInfo?,
    val matchedSymptom: SymptomInfo?,
    val recommendedMedicines: List<MedicineInfo>,
    val weatherRisk: LiveWeatherDiseaseRisk?,
    val webReference: WebPathologyReference?,
    val actionSteps: List<String>,
    val shareText: String
)

class PlantDoctorService(
    private val context: Context,
    private val httpClient: OkHttpClient
) {
    private fun createVisionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryVisionModel by lazy {
        createVisionModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackVisionModel by lazy {
        createVisionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun loadScaledBitmap(uri: Uri, maxDim: Int = 1024): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                val w = raw.width
                val h = raw.height
                val scale = min(1f, maxDim.toFloat() / max(w, h).toFloat())
                val tw = max(1, (w * scale).roundToInt())
                val th = max(1, (h * scale).roundToInt())
                if (tw == w && th == h) raw else Bitmap.createScaledBitmap(raw, tw, th, true)
            }
        }.getOrNull()
    }

    suspend fun analyzeLeafBitmap(bitmap: Bitmap, lang: AppLanguage): LeafColorAnalysis =
        withContext(Dispatchers.Default) {
            val scale = min(1f, 120f / max(bitmap.width, bitmap.height).toFloat())
            val w = max(1, (bitmap.width * scale).roundToInt())
            val h = max(1, (bitmap.height * scale).roundToInt())
            val sample = if (w == bitmap.width && h == bitmap.height) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            }

            val pixels = IntArray(w * h)
            sample.getPixels(pixels, 0, w, 0, 0, w, h)

            var g = 0
            var y = 0
            var b = 0
            var r = 0
            var wh = 0
            var lowSatNeutral = 0
            var skippedDark = 0

            for (px in pixels) {
                val red = Color.red(px) / 255f
                val green = Color.green(px) / 255f
                val blue = Color.blue(px) / 255f
                val mx = max(red, max(green, blue))
                val mn = min(red, min(green, blue))
                val v = mx
                val dl = mx - mn
                val sa = if (mx > 0f) dl / mx else 0f
                if (v < 0.12f) {
                    skippedDark++
                    continue
                }
                val hu = when {
                    dl == 0f -> 0f
                    mx == red -> 60f * (((green - blue) / dl + 6f) % 6f)
                    mx == green -> 60f * ((blue - red) / dl + 2f)
                    else -> 60f * ((red - green) / dl + 4f)
                }
                if (sa < 0.16f) {
                    lowSatNeutral++
                    if (sa < 0.12f && v > 0.70f) wh++
                    continue
                }
                when {
                    sa >= 0.22f && hu in 66f..164f -> g++
                    sa >= 0.30f && v > 0.45f && hu >= 38f && hu < 66f -> y++
                    sa >= 0.25f && hu >= 8f && hu < 38f -> b++
                    sa >= 0.30f && (hu < 8f || hu >= 290f) -> r++
                }
            }

            val total = max(1, w * h)
            val plantPixels = g + y + b + r
            val validNonDark = max(1, total - skippedDark)

            val pg = if (plantPixels > 0) g.toFloat() / plantPixels else 0f
            val py = if (plantPixels > 0) y.toFloat() / plantPixels else 0f
            val pb = if (plantPixels > 0) b.toFloat() / plantPixels else 0f
            val pr = if (plantPixels > 0) r.toFloat() / plantPixels else 0f
            val pw = wh.toFloat() / validNonDark

            val greenOfTotal = g.toFloat() / total
            val plantOfTotal = plantPixels.toFloat() / total
            val neutralOfTotal = (lowSatNeutral + skippedDark).toFloat() / total
            val hasGenuineFoliage = greenOfTotal >= 0.08f
            val hasDiseasedFoliage = greenOfTotal >= 0.04f && plantOfTotal >= 0.25f && neutralOfTotal < 0.55f
            val notMostlyPaperOrWall = neutralOfTotal < 0.72f || greenOfTotal >= 0.16f
            val isRealLeaf = (hasGenuineFoliage || hasDiseasedFoliage) && plantOfTotal >= 0.12f && notMostlyPaperOrWall
            val unclear = !isRealLeaf

            val l3 = { gu: String, hi: String, en: String ->
                when (lang) { AppLanguage.GU -> gu; AppLanguage.HI -> hi; AppLanguage.EN -> en }
            }

            val findings = mutableListOf<String>()
            val actions = mutableListOf<String>()

            if (unclear) {
                findings.add(
                    l3(
                        "🚫 આ છોડનું પાન લાગતું નથી. પુસ્તક, કાગળ કે બીજી વસ્તુ સ્કેન ન કરો — ફક્ત લીલા છોડ કે પાનનો નજીકથી દિવસના અજવાળામાં ફોટો લો.",
                        "🚫 यह पौधे का पत्ता नहीं लग रहा। किताब, कागज़ या दूसरी चीज़ स्कैन न करें — केवल हरे पौधे/पत्ते की पास से दिन की रोशनी में फोटो लें।",
                        "🚫 Not a plant leaf. Books, paper, and non-plant objects cannot be scanned — point your camera closely at a real plant leaf in daylight."
                    )
                )
            } else {
                if (py >= 0.30f) {
                    findings.add(
                        "🟡 " + l3(
                            "પીળાપણું વધુ: નાઇટ્રોજન/આયર્ન/ઝિંકની ઉણપ, પાણી ભરાવો કે વાયરસ (પીળો મોઝેક) હોઈ શકે.",
                            "पीलापन ज्यादा: नाइट्रोजन/आयरन/जिंक की कमी, जलभराव या वायरस (पीला मोज़ेक) हो सकता है।",
                            "High yellowing: possible N/Fe/Zn deficiency, waterlogging or yellow mosaic virus."
                        )
                    )
                    actions.add(
                        l3(
                            "પાણી ભરાવો તપાસો, જમીન ચકાસણી કરાવો, સફેદ માખી/થ્રિપ્સ જુઓ, જરૂર પડે ઝિંક/આયર્ન સ્પ્રે કરો.",
                            "जलभराव जांचें, मिट्टी जांच कराएं, सफेद मक्खी/थ्रिप्स देखें, जरूरत पर जिंक/आयरन स्प्रे करें।",
                            "Check drainage, test soil, inspect for whitefly/thrips, foliar Zn/Fe spray if needed."
                        )
                    )
                }
                if (pb >= 0.18f) {
                    findings.add(
                        "🟤 " + l3(
                            "ભૂરા/સૂકા ધબ્બા વધુ: ફૂગ (પાનના ધબ્બા/બ્લાઇટ) કે બેક્ટેરિયા હોઈ શકે.",
                            "भूरे/सूखे धब्बे ज्यादा: फफूंद (पत्ती धब्बा/ब्लाइट) या बैक्टीरिया हो सकता है।",
                            "Many brown spots: possible fungal leaf spot/blight or bacterial infection."
                        )
                    )
                    actions.add(
                        l3(
                            "અસરગ્રસ્ત પાન કાઢી દૂર કરો, ઉપરથી પિયત ટાળો, ફૂગનાશક લેબલ મુજબ છાંટો (KVK/નિષ્ણાતની સલાહ લો).",
                            "प्रभावित पत्ते हटाकर दूर करें, ऊपर से सिंचाई टालें, फफूंदनाशक लेबल अनुसार छिड़कें (KVK से सलाह लें)।",
                            "Remove affected leaves, avoid overhead irrigation, spray label-recommended fungicide (consult KVK)."
                        )
                    )
                }
                if (pw >= 0.15f && pg > 0f) {
                    findings.add(
                        "⚪ " + l3(
                            "સફેદ પાવડર/ડાઘ: ભૂકી છારો (પાવડરી મિલ્ડ્યૂ) હોઈ શકે.",
                            "सफेद पाउडर/दाग: खस्ता फफूंद (पाउडरी मिल्ड्यू) हो सकता है।",
                            "White powder/patches: possible powdery mildew."
                        )
                    )
                    actions.add(
                        l3(
                            "ગંધક (સલ્ફર) આધારિત દવા લેબલ મુજબ વાપરો, હવાની અવરજવર વધારો.",
                            "गंधक (सल्फर) आधारित दवा लेबल अनुसार, हवा का आवागमन बढ़ाएं।",
                            "Apply sulphur-based spray per label and improve air circulation."
                        )
                    )
                }
                if (pr >= 0.12f) {
                    findings.add(
                        "🟣 " + l3(
                            "લાલાશ/જાંબલી રંગ: ફોસ્ફરસની ઉણપ, ઠંડી કે જીવાતનો ઉપદ્રવ હોઈ શકે.",
                            "लाली/बैंगनी रंग: फॉस्फोरस की कमी, ठंड या कीट प्रकोप हो सकता है।",
                            "Red/purple tint: possible phosphorus deficiency, cold stress or pest attack."
                        )
                    )
                    actions.add(
                        l3(
                            "ફોસ્ફરસ ખાતર/જમીન ચકાસણી કરાવો, જીવાત માટે પાનની નીચેની બાજુ જુઓ.",
                            "फॉस्फोरस खाद/मिट्टी जांच कराएं, कीट के लिए पत्ते की निचली सतह देखें।",
                            "Check phosphorus levels via soil test; inspect leaf undersides for pests."
                        )
                    )
                }
                if (findings.isEmpty()) {
                    findings.add(
                        "✅ " + l3(
                            "પાન મોટે ભાગે લીલું અને સ્વસ્થ લાગે છે.",
                            "पत्ता ज्यादातर हरा और स्वस्थ लगता है।",
                            "Leaf looks mostly green and healthy."
                        )
                    )
                    actions.add(
                        l3(
                            "નિયમિત પિયત-ખાતર ચાલુ રાખો, જીવાત માટે અઠવાડિયે એક વાર તપાસ કરો.",
                            "नियमित सिंचाई-खाद जारी रखें, कीट के लिए हफ्ते में एक बार जांच करें।",
                            "Maintain regular irrigation/nutrition and scout weekly for pests."
                        )
                    )
                }
            }

            LeafColorAnalysis(
                greenRatio = pg,
                yellowRatio = py,
                brownRatio = pb,
                whiteRatio = pw,
                redPurpleRatio = pr,
                isUnclear = unclear,
                findings = findings,
                actions = actions
            )
        }

    suspend fun generateLiveSmartReport(
        analysis: LeafColorAnalysis,
        cropHint: String,
        bundle: PayloadBundle,
        lat: Double?,
        lon: Double?,
        placeLabel: String,
        lang: AppLanguage,
        locHelper: LocalizationHelper?
    ): SmartPlantReport = coroutineScope {
        val l3 = { gu: String, hi: String, en: String ->
            when (lang) { AppLanguage.GU -> gu; AppLanguage.HI -> hi; AppLanguage.EN -> en }
        }

        val (score, severity) = computeLeafHealthScore(analysis)
        val matchedCrop = matchCropFromHint(cropHint, bundle.crops)

        val conditionKey = classifyConditionKey(analysis)
        val symptomKey = when (conditionKey) {
            "spots", "mildew" -> "spots"
            "yellowing" -> "yellowing"
            "red_purple" -> "curl"
            "healthy" -> "healthy"
            else -> "healthy"
        }
        val matchedSymptom = bundle.symptoms[symptomKey]
        val recommendedMeds = recommendMedicinesForCondition(conditionKey, bundle.meds)

        val wikiSlug = when (conditionKey) {
            "mildew" -> "Powdery_mildew"
            "spots" -> "Blight"
            "yellowing" -> "Chlorosis"
            "red_purple" -> "Phosphorus_deficiency"
            "unclear" -> matchedCrop?.wikiKey?.takeIf { it.isNotBlank() } ?: "Plant_pathology"
            else -> matchedCrop?.wikiKey?.takeIf { it.isNotBlank() } ?: "Botany"
        }

        val targetLat = lat ?: 22.5645
        val targetLon = lon ?: 72.9289
        val targetPlace = placeLabel.ifBlank {
            l3("ખેતી ક્ષેત્ર (ગુજરાત)", "कृषि क्षेत्र (गुजरात)", "Farm Zone (Gujarat)")
        }

        val weatherDeferred = async(Dispatchers.IO) {
            fetchLiveWeatherRisk(targetLat, targetLon, targetPlace, lang)
        }
        val webDeferred = async(Dispatchers.IO) {
            fetchWebPathologyReference(wikiSlug, matchedCrop?.wikiKey)
        }

        val weatherRisk = weatherDeferred.await()
        val webReference = webDeferred.await()

        val conditionTitle = when (conditionKey) {
            "unclear" -> l3(
                "પાન વધુ સ્પષ્ટ દેખાતું નથી",
                "पत्ता साफ नहीं दिख रहा",
                "Leaf Focus Unclear"
            )
            "mildew" -> l3(
                "સફેદ ભૂકી છારો (Powdery Mildew) સંકેત",
                "सफेद खस्ता फफूंद (Powdery Mildew) संकेत",
                "Powdery Mildew / White Patch Alert"
            )
            "spots" -> l3(
                "ફૂગના ધબ્બા / બ્લાઇટ (Leaf Spot / Blight)",
                "फफूंद धब्बे / ब्लाइट (Leaf Spot / Blight)",
                "Fungal Leaf Spot / Blight Alert"
            )
            "yellowing" -> l3(
                "પીળાશ / ક્લોરોસિસ (પોષણ ઉણપ કે મોઝેક)",
                "पीलापन / क्लोरोसिस (पोषण कमी या मोज़ेक)",
                "Chlorosis / Nutrient Deficiency Alert"
            )
            "red_purple" -> l3(
                "લાલાશ/જાંબલી પાન (ફોસ્ફરસ કે ઠંડીનો તણાવ)",
                "लाली/बैंगनी पत्ते (फॉस्फोरस या ठंड तनाव)",
                "Phosphorus / Stress Discoloration"
            )
            else -> l3(
                "સ્વસ્થ હરિતદ્રવ્ય (Healthy Leaf)",
                "स्वस्थ हरा पत्ता (Healthy Leaf)",
                "Healthy Chlorophyll Canopy"
            )
        }

        val cropLocalName = matchedCrop?.let { locHelper?.cropDisplayName(it, lang) ?: it.nameGu }
            ?: cropHint.trim()

        val conditionDetail = buildString {
            if (cropLocalName.isNotBlank()) {
                append(l3("પાક: $cropLocalName • ", "फसल: $cropLocalName • ", "Crop: $cropLocalName • "))
            }
            val greenPct = (analysis.greenRatio * 100).roundToInt()
            append(
                l3(
                    "લીલો રંગ $greenPct%, પીળો ${(analysis.yellowRatio * 100).roundToInt()}%, ભૂરો ${(analysis.brownRatio * 100).roundToInt()}%. ",
                    "हरा रंग $greenPct%, पीला ${(analysis.yellowRatio * 100).roundToInt()}%, भूरा ${(analysis.brownRatio * 100).roundToInt()}%. ",
                    "Green $greenPct%, Yellow ${(analysis.yellowRatio * 100).roundToInt()}%, Brown ${(analysis.brownRatio * 100).roundToInt()}%. "
                )
            )
            matchedSymptom?.let { sym ->
                val localizedProb = locHelper?.tr(sym.problemGu, lang) ?: sym.problem
                append(localizedProb)
            }
        }

        val steps = buildList {
            analysis.actions.forEach { add(it) }
            matchedSymptom?.let { sym ->
                add("🏡 " + (locHelper?.tr(sym.home, lang) ?: sym.home))
                add("🛡️ " + (locHelper?.tr(sym.prevention, lang) ?: sym.prevention))
            }
            weatherRisk?.let { wr ->
                add("🌦️ ${wr.sprayAdvice}")
            }
        }.distinct()

        val share = buildString {
            appendLine("🌿 AgriNova Live Plant Doctor Report")
            if (cropLocalName.isNotBlank()) appendLine("🌱 $cropLocalName")
            appendLine("📊 Health Score: $score/100 ($conditionTitle)")
            appendLine("🔬 G:${(analysis.greenRatio * 100).roundToInt()}% Y:${(analysis.yellowRatio * 100).roundToInt()}% B:${(analysis.brownRatio * 100).roundToInt()}% W:${(analysis.whiteRatio * 100).roundToInt()}%")
            weatherRisk?.let {
                appendLine("⛅ ${it.placeLabel}: ${it.tempC.roundToInt()}°C, ${it.humidityPct}% RH (${it.riskLabel})")
            }
            steps.take(3).forEach { appendLine("• $it") }
            if (recommendedMeds.isNotEmpty()) {
                appendLine("💊 ${recommendedMeds.joinToString(", ") { "${it.nameEn} (${it.dosage})" }}")
            }
            appendLine("📞 Kisan Call Center: 1800-180-1551")
        }

        SmartPlantReport(
            healthScore = score,
            severity = severity,
            conditionKey = conditionKey,
            conditionTitle = conditionTitle,
            conditionDetail = conditionDetail,
            colorAnalysis = analysis,
            matchedCrop = matchedCrop,
            matchedSymptom = matchedSymptom,
            recommendedMedicines = recommendedMeds,
            weatherRisk = weatherRisk,
            webReference = webReference,
            actionSteps = steps,
            shareText = share
        )
    }

    private fun fetchLiveWeatherRisk(
        lat: Double,
        lon: Double,
        placeLabel: String,
        lang: AppLanguage
    ): LiveWeatherDiseaseRisk? {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m" +
            "&timezone=auto&wind_speed_unit=kmh"
        val l3 = { gu: String, hi: String, en: String ->
            when (lang) { AppLanguage.GU -> gu; AppLanguage.HI -> hi; AppLanguage.EN -> en }
        }
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", WIKI_UA).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                val cur = JSONObject(body).optJSONObject("current") ?: return@runCatching null
                val temp = cur.optDouble("temperature_2m", 28.0)
                val humidity = cur.optInt("relative_humidity_2m", 55)
                val precip = cur.optDouble("precipitation", 0.0)
                val wind = cur.optDouble("wind_speed_10m", 8.0)

                val (riskLevel, riskLabel) = when {
                    humidity >= 75 || precip >= 0.3 -> "HIGH" to l3(
                        "ઉચ્ચ ફૂગ જોખમ (${humidity}% ભેજ)",
                        "उच्च फफूंद जोखिम (${humidity}% नमी)",
                        "High Fungal Risk (${humidity}% RH)"
                    )
                    humidity >= 55 -> "MODERATE" to l3(
                        "મધ્યમ ભેજ — દેખરેખ રાખો (${humidity}%)",
                        "मध्यम नमी — निगरानी रखें (${humidity}%)",
                        "Moderate Humidity (${humidity}% RH)"
                    )
                    else -> "LOW" to l3(
                        "ઓછું ફૂગ જોખમ (${humidity}% ભેજ)",
                        "कम फफूंद जोखिम (${humidity}% नमी)",
                        "Low Fungal Risk (${humidity}% RH)"
                    )
                }

                val sprayAdvice = when {
                    precip >= 0.3 -> l3(
                        "વરસાદ ચાલુ/શક્ય છે — હાલ છંટકાવ ટાળો.",
                        "बारिश की संभावना है — अभी छिड़काव टालें।",
                        "Rain detected — postpone foliar spray."
                    )
                    wind > 16.0 -> l3(
                        "પવન ${wind.roundToInt()} km/h છે — પવન ઘટે ત્યારે સ્પ્રે કરો.",
                        "हवा ${wind.roundToInt()} km/h है — हवा कम होने पर छिड़काव करें।",
                        "Wind ${wind.roundToInt()} km/h — spray during calmer morning/evening."
                    )
                    else -> l3(
                        "પવન ${wind.roundToInt()} km/h — સવાર/સાંજ છંટકાવ માટે ઉત્તમ સમય.",
                        "हवा ${wind.roundToInt()} km/h — सुबह/शाम छिड़काव के लिए उत्तम समय।",
                        "Wind ${wind.roundToInt()} km/h — ideal morning/evening spray window."
                    )
                }

                LiveWeatherDiseaseRisk(
                    tempC = temp,
                    humidityPct = humidity,
                    windKmh = wind,
                    precipMm = precip,
                    riskLevel = riskLevel,
                    riskLabel = riskLabel,
                    sprayAdvice = sprayAdvice,
                    placeLabel = placeLabel
                )
            }
        }.getOrNull()
    }

    private fun fetchWebPathologyReference(
        primarySlug: String,
        fallbackCropSlug: String?
    ): WebPathologyReference? {
        val candidates = listOfNotNull(primarySlug, fallbackCropSlug, "Plant_pathology").distinct()
        for (slug in candidates) {
            val encoded = URLEncoder.encode(slug.trim().replace(" ", "_"), "UTF-8")
            val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val result = runCatching {
                val req = Request.Builder().url(url).header("User-Agent", WIKI_UA).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val obj = JSONObject(resp.body?.string() ?: return@runCatching null)
                    if (obj.optString("type") == "disambiguation") return@runCatching null
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return@runCatching null
                    val extract = obj.optString("extract").takeIf { it.isNotBlank() } ?: return@runCatching null
                    val thumb = obj.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }
                    val pageUrl = obj.optJSONObject("content_urls")
                        ?.optJSONObject("mobile")
                        ?.optString("page")
                        ?.takeIf { it.isNotBlank() }
                        ?: "https://en.wikipedia.org/wiki/$encoded"
                    WebPathologyReference(
                        title = title,
                        summary = extract,
                        thumbnailUrl = thumb,
                        articleUrl = pageUrl
                    )
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    suspend fun analyzeWithGeminiVision(
        bitmap: Bitmap,
        cropName: String,
        lang: AppLanguage
    ): GeminiVisionResult = withContext(Dispatchers.IO) {
        val langName = when (lang) {
            AppLanguage.GU -> "Gujarati"
            AppLanguage.HI -> "Hindi"
            AppLanguage.EN -> "English"
        }
        val cropHint = if (cropName.isNotBlank()) " (crop: $cropName)" else ""
        val prompt = "You are an expert agronomist helping an Indian farmer. Look at this plant photo$cropHint. " +
            "Reply ONLY in simple $langName with short clear sections: Crop, Problem (disease/pest/deficiency), " +
            "Confidence (low/medium/high), Symptoms seen, Treatment (organic first, then chemical with common product names and dose per 15L pump), " +
            "and Prevention. If the photo is not a plant or is too unclear, state that clearly. Keep under 220 words."

        val visionPrompt = content {
            image(bitmap)
            text(prompt)
        }
        try {
            val text = try {
                withTimeout(25_000L) {
                    primaryVisionModel.generateContent(visionPrompt).text?.trim()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(PLANT_DOCTOR_TAG, "Primary vision model timed out; failing over", e)
                withTimeout(35_000L) {
                    fallbackVisionModel.generateContent(visionPrompt).text?.trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                val isAuth = "app check" in msg || Regex("\\b(?:401|403)\\b").containsMatchIn(msg)
                val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                    (e is ServerException && !isAuth)
                if (!isTransient) throw e
                Log.w(PLANT_DOCTOR_TAG, "Primary vision model hit transient error; failing over", e)
                withTimeout(35_000L) {
                    fallbackVisionModel.generateContent(visionPrompt).text?.trim()
                }
            }
            if (text.isNullOrBlank()) {
                GeminiVisionResult.Error("Gemini AI returned an empty analysis.")
            } else {
                GeminiVisionResult.Success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(PLANT_DOCTOR_TAG, "Gemini AI Vision timed out", e)
            GeminiVisionResult.Error("AI vision analysis timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(PLANT_DOCTOR_TAG, "Gemini AI Vision failed", e)
            GeminiVisionResult.Error(e.localizedMessage ?: "Gemini AI Vision request failed.")
        }
    }

    companion object {
        fun classifyConditionKey(analysis: LeafColorAnalysis): String {
            if (analysis.isUnclear) return "unclear"
            return when {
                analysis.whiteRatio >= 0.15f && analysis.greenRatio > 0f -> "mildew"
                analysis.brownRatio >= 0.18f -> "spots"
                analysis.yellowRatio >= 0.30f -> "yellowing"
                analysis.redPurpleRatio >= 0.12f -> "red_purple"
                else -> "healthy"
            }
        }

        fun computeLeafHealthScore(analysis: LeafColorAnalysis): Pair<Int, PlantHealthSeverity> {
            if (analysis.isUnclear) return 0 to PlantHealthSeverity.UNCLEAR
            val rawPenalty = (analysis.yellowRatio * 62f) +
                (analysis.brownRatio * 95f) +
                (analysis.whiteRatio * 75f) +
                (analysis.redPurpleRatio * 68f)
            val bonusGreen = (analysis.greenRatio * 20f)
            val score = (82f + bonusGreen - rawPenalty).roundToInt().coerceIn(8, 98)
            val severity = when {
                score >= 78 -> PlantHealthSeverity.HEALTHY
                score >= 58 -> PlantHealthSeverity.MILD
                score >= 38 -> PlantHealthSeverity.MODERATE
                else -> PlantHealthSeverity.HIGH
            }
            return score to severity
        }

        fun matchCropFromHint(hint: String, crops: List<CropInfo>): CropInfo? {
            val q = hint.trim().lowercase()
            if (q.isBlank()) return null
            return crops.firstOrNull {
                it.nameEn.equals(q, ignoreCase = true) ||
                    it.nameGu.equals(q, ignoreCase = true) ||
                    it.nameHi.equals(q, ignoreCase = true)
            } ?: crops.firstOrNull {
                it.nameEn.lowercase().contains(q) ||
                    it.nameGu.lowercase().contains(q) ||
                    it.nameHi.lowercase().contains(q)
            }
        }

        fun recommendMedicinesForCondition(
            conditionKey: String,
            meds: List<MedicineInfo>
        ): List<MedicineInfo> {
            if (meds.isEmpty()) return emptyList()
            val bioOrganic = meds.firstOrNull {
                it.typeGu.contains("જૈવિક") ||
                    it.nameEn.contains("Neem", ignoreCase = true) ||
                    it.nameEn.contains("Trichoderma", ignoreCase = true)
            }
            val specific = when (conditionKey) {
                "mildew", "spots" -> meds.filter { it.typeGu.contains("ફૂગનાશક") }
                "yellowing" -> meds.filter {
                    it.typeGu.contains("ખાતર") ||
                        it.target.contains("Zinc", ignoreCase = true) ||
                        it.target.contains("Whitefly", ignoreCase = true) ||
                        it.typeGu.contains("કીટકનાશક")
                }
                "red_purple" -> meds.filter {
                    it.typeGu.contains("ખાતર") || it.typeGu.contains("માટી") || it.typeGu.contains("કીટકનાશક")
                }
                else -> meds.filter { it.typeGu.contains("જૈવિક") || it.typeGu.contains("ખાતર") }
            }
            return (listOfNotNull(bioOrganic) + specific).distinctBy { it.nameEn }.take(3)
        }
    }
}
