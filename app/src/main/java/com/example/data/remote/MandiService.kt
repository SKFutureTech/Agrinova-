package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.MandiCropOption
import com.example.data.model.MandiPriceRecord
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val MANDI_TAG = "MandiService"
private const val DHARUN_MANDI_BASE = "https://api.dharun.dev/v1/mandi"
private const val AI_PRIMARY_TIMEOUT_MS = 25_000L
private const val AI_FALLBACK_TIMEOUT_MS = 35_000L

data class MandiBulletin(
    val title: String,
    val source: String,
    val link: String,
    val publishedAt: String
)

sealed interface MandiFetchResult {
    data class Success(
        val records: List<MandiPriceRecord>,
        val sourceLabel: String,
        val isCachedFallback: Boolean = false,
        val isCrossStateFallback: Boolean = false
    ) : MandiFetchResult

    data class Empty(val sourceLabel: String) : MandiFetchResult
    data class Error(val message: String, val showPortalHint: Boolean = true) : MandiFetchResult
}

class MandiService(private val httpClient: OkHttpClient) {

    private val recentSuccessCache = ConcurrentHashMap<String, MandiFetchResult.Success>()

    private fun createAiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAiModel by lazy {
        createAiModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackAiModel by lazy {
        createAiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    fun isDataGovKeyConfigured(): Boolean {
        val key = BuildConfig.DATA_GOV_API_KEY
        return key.isNotBlank() && key != "MY_DATA_GOV_API_KEY"
    }

    suspend fun fetchMandiPrices(
        state: String,
        crop: MandiCropOption,
        allCropsInState: Boolean = false
    ): MandiFetchResult = withContext(Dispatchers.IO) {
        val normalizedState = state.trim().ifBlank { "Gujarat" }
        val isAllIndia = normalizedState.equals("All India", ignoreCase = true)
        val cacheKey = "${normalizedState.lowercase(Locale.US)}|${if (allCropsInState) "ALL" else crop.en.lowercase(Locale.US)}"

        // 1. Live Agmarknet / data.gov.in JSON mirror (zero API key required, refreshed every 3h)
        val liveResult = fetchFromDharunAgmarknet(normalizedState, isAllIndia, crop, allCropsInState)
        if (liveResult is MandiFetchResult.Success) {
            recentSuccessCache[cacheKey] = liveResult
            return@withContext liveResult
        }

        // 2. Optional direct data.gov.in fallback if user configured a custom key
        val apiKey = BuildConfig.DATA_GOV_API_KEY
        if (apiKey.isNotBlank() && apiKey != "MY_DATA_GOV_API_KEY" && !isAllIndia && !allCropsInState) {
            val govResult = fetchFromDataGov(apiKey, normalizedState, crop)
            if (govResult is MandiFetchResult.Success) {
                recentSuccessCache[cacheKey] = govResult
                return@withContext govResult
            }
        }

        // 3. Return recently fetched live snapshot if temporarily unreachable
        recentSuccessCache[cacheKey]?.let { cached ->
            return@withContext cached.copy(isCachedFallback = true)
        }

        if (liveResult is MandiFetchResult.Empty) {
            return@withContext liveResult
        }

        MandiFetchResult.Error(
            "Unable to fetch live Agmarknet mandi rates right now. Check your internet connection or tap Refresh to retry.",
            showPortalHint = true
        )
    }

    suspend fun fetchMandiBulletins(
        state: String,
        crop: MandiCropOption,
        lang: AppLanguage
    ): List<MandiBulletin> = withContext(Dispatchers.IO) {
        val regionText = if (state.equals("All India", ignoreCase = true)) "India" else state
        val cropTerm = when (lang) {
            AppLanguage.GU -> "${crop.gu} ${crop.en}"
            AppLanguage.HI -> "${crop.hi} ${crop.en}"
            AppLanguage.EN -> crop.en
        }
        val query = when (lang) {
            AppLanguage.GU -> "$cropTerm મંડી ભાવ $regionText APMC"
            AppLanguage.HI -> "$cropTerm मंडी भाव $regionText आज"
            AppLanguage.EN -> "$cropTerm mandi price bhav $regionText today APMC"
        }
        val hl = when (lang) {
            AppLanguage.GU -> "gu&gl=IN&ceid=IN:gu"
            AppLanguage.HI -> "hi&gl=IN&ceid=IN:hi"
            AppLanguage.EN -> "en-IN&gl=IN&ceid=IN:en"
        }
        val url = "https://news.google.com/rss/search?q=${URLEncoder.encode(query, "UTF-8")}&hl=$hl"
        val xml = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AgriNova-Android/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull().orEmpty()

        if (xml.isBlank()) return@withContext emptyList()
        parseMandiRss(xml)
    }

    suspend fun getAiMandiInsight(
        state: String,
        crop: MandiCropOption,
        lang: AppLanguage,
        liveRecords: List<MandiPriceRecord>
    ): Result<String> = withContext(Dispatchers.IO) {
        val langName = when (lang) {
            AppLanguage.GU -> "Gujarati"
            AppLanguage.HI -> "Hindi"
            AppLanguage.EN -> "English"
        }
        val liveSummary = if (liveRecords.isEmpty()) {
            "No live APMC rows returned in this query."
        } else {
            val valid = liveRecords.filter { it.modalPricePerQuintal > 0 }
            val avg = if (valid.isNotEmpty()) valid.map { it.modalPricePerQuintal }.average() else 0.0
            val top = valid.maxByOrNull { it.modalPricePerQuintal }
            "Live Agmarknet count=${liveRecords.size}, avg=₹${avg.toInt()}/q, highest=${top?.market} (${top?.state}) ₹${top?.modalPricePerQuintal?.toInt()}/q"
        }
        val mspText = if (crop.mspPerQuintal > 0) "Govt MSP is ₹${crop.mspPerQuintal}/quintal." else "No fixed Govt MSP."
        val prompt = """
            You are an Indian agricultural market advisor.
            Reply in $langName in 4 concise bullet points for a farmer in $state selling ${crop.en} (${crop.hi}).
            Context: $mspText $liveSummary
            Cover:
            1) Price comparison vs MSP & per-20kg (mann) benchmark
            2) Quality/moisture grading tips to get top APMC rate
            3) APMC / e-NAM auction & timing advice (sell vs short storage)
            4) Official channels (Agmarknet / e-NAM / FPO).
        """.trimIndent()
        try {
            val text = runAiWithFailover { model ->
                model.generateContent(prompt).text?.trim().orEmpty()
            }
            if (text.isNotBlank()) Result.success(text)
            else Result.failure(IllegalStateException("Empty AI response"))
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("AI Mandi Advisor timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(MANDI_TAG, "AI mandi insight error", e)
            Result.failure(e)
        }
    }

    private suspend fun <T> runAiWithFailover(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(AI_PRIMARY_TIMEOUT_MS) { block(primaryAiModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(MANDI_TAG, "Primary AI model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            val isAuthOrAppCheck = "app check" in msg || Regex("\\b(?:401|403)\\b").containsMatchIn(msg)
            val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                (e is ServerException && !isAuthOrAppCheck)
            if (!isTransient) throw e
            Log.w(MANDI_TAG, "Primary AI model hit transient issue; failing over", e)
        }
        return withTimeout(AI_FALLBACK_TIMEOUT_MS) { block(fallbackAiModel) }
    }

    private fun fetchFromDharunAgmarknet(
        state: String,
        isAllIndia: Boolean,
        crop: MandiCropOption,
        allCropsInState: Boolean
    ): MandiFetchResult {
        var anyNetworkSuccess = false
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        fun queryDharun(
            stateParam: String?,
            commodityParam: String?,
            dateParam: String?,
            limit: Int = 120
        ): List<MandiPriceRecord>? {
            val params = buildList {
                if (!stateParam.isNullOrBlank()) add("state=${URLEncoder.encode(stateParam, "UTF-8")}")
                if (!commodityParam.isNullOrBlank()) add("commodity=${URLEncoder.encode(commodityParam, "UTF-8")}")
                if (!dateParam.isNullOrBlank()) add("date=${URLEncoder.encode(dateParam, "UTF-8")}")
                add("limit=$limit")
            }.joinToString("&")
            val url = "$DHARUN_MANDI_BASE?$params"
            return executeDharunQuery(url)?.also { anyNetworkSuccess = true }
        }

        val stateFilter = if (isAllIndia) null else state
        val recentDates: List<String?> = buildList {
            add(null) // latest reporting day
            for (daysAgo in 1..3) {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                add(dateFmt.format(cal.time))
            }
        }

        // Case A: User selected "All Crops" in the chosen state (or All India)
        if (allCropsInState) {
            val collected = linkedMapOf<String, MandiPriceRecord>()
            for (d in recentDates) {
                val batch = queryDharun(stateParam = stateFilter, commodityParam = null, dateParam = d, limit = 150)
                if (!batch.isNullOrEmpty()) {
                    batch.forEach { r ->
                        val key = "${r.market}|${r.commodity}|${r.variety}|${r.arrivalDate}"
                        collected.putIfAbsent(key, r)
                    }
                    if (collected.size >= 40) break
                }
            }
            if (collected.isNotEmpty()) {
                val sorted = collected.values
                    .sortedWith(compareByDescending<MandiPriceRecord> { it.arrivalDate }.thenBy { it.market }.thenBy { it.commodity })
                    .take(80)
                val latestDate = sorted.firstOrNull()?.arrivalDate.orEmpty()
                val label = if (isAllIndia) "Agmarknet Live All India ($latestDate)" else "Agmarknet Live ($state • $latestDate)"
                return MandiFetchResult.Success(sorted, label)
            }
            return if (anyNetworkSuccess) MandiFetchResult.Empty("Agmarknet ($state)")
            else MandiFetchResult.Error("Network unavailable while fetching Agmarknet rates.")
        }

        // Case B: Specific crop selected — try exact commodity across latest + last 3 reporting days in chosen state
        val exactCollected = linkedMapOf<String, MandiPriceRecord>()
        for (d in recentDates) {
            val batch = queryDharun(stateParam = stateFilter, commodityParam = crop.agmarknetCommodity, dateParam = d, limit = 100)
            if (!batch.isNullOrEmpty()) {
                batch.forEach { r ->
                    val key = "${r.market}|${r.commodity}|${r.variety}|${r.arrivalDate}"
                    exactCollected.putIfAbsent(key, r)
                }
                if (exactCollected.size >= 15) break
            }
        }
        if (exactCollected.isNotEmpty()) {
            val sorted = exactCollected.values
                .sortedWith(compareByDescending<MandiPriceRecord> { it.arrivalDate }.thenByDescending { it.modalPricePerQuintal })
                .take(60)
            val latestDate = sorted.firstOrNull()?.arrivalDate.orEmpty()
            val label = if (isAllIndia) "Agmarknet Live All India ($latestDate)" else "Agmarknet Live ($state • $latestDate)"
            return MandiFetchResult.Success(sorted, label)
        }

        // Case C: Fuzzy keyword scan across all commodities reported in chosen state (catches Agmarknet naming variants)
        if (!isAllIndia) {
            val keywordCollected = linkedMapOf<String, MandiPriceRecord>()
            for (d in recentDates.take(3)) {
                val stateBatch = queryDharun(stateParam = state, commodityParam = null, dateParam = d, limit = 300)
                if (!stateBatch.isNullOrEmpty()) {
                    val matched = filterRecordsByCrop(stateBatch, crop)
                    matched.forEach { r ->
                        val key = "${r.market}|${r.commodity}|${r.variety}|${r.arrivalDate}"
                        keywordCollected.putIfAbsent(key, r)
                    }
                    if (keywordCollected.size >= 15) break
                }
            }
            if (keywordCollected.isNotEmpty()) {
                val sorted = keywordCollected.values
                    .sortedWith(compareByDescending<MandiPriceRecord> { it.arrivalDate }.thenByDescending { it.modalPricePerQuintal })
                    .take(60)
                val latestDate = sorted.firstOrNull()?.arrivalDate.orEmpty()
                return MandiFetchResult.Success(sorted, "Agmarknet Live ($state • $latestDate)")
            }

            // Case D: If the state had 0 trades for that crop in last 3 days, show All-India live rates for that crop
            val indiaCollected = linkedMapOf<String, MandiPriceRecord>()
            for (d in recentDates.take(2)) {
                val indiaBatch = queryDharun(stateParam = null, commodityParam = crop.agmarknetCommodity, dateParam = d, limit = 60)
                if (!indiaBatch.isNullOrEmpty()) {
                    indiaBatch.forEach { r ->
                        val key = "${r.market}|${r.commodity}|${r.variety}|${r.arrivalDate}"
                        indiaCollected.putIfAbsent(key, r)
                    }
                    if (indiaCollected.size >= 20) break
                }
            }
            if (indiaCollected.isNotEmpty()) {
                val sorted = indiaCollected.values
                    .sortedWith(compareByDescending<MandiPriceRecord> { it.arrivalDate }.thenByDescending { it.modalPricePerQuintal })
                    .take(50)
                val latestDate = sorted.firstOrNull()?.arrivalDate.orEmpty()
                return MandiFetchResult.Success(
                    records = sorted,
                    sourceLabel = "Agmarknet All-India (${crop.en} • $latestDate)",
                    isCrossStateFallback = true
                )
            }
        }

        return if (anyNetworkSuccess) {
            MandiFetchResult.Empty("Agmarknet ($state)")
        } else {
            MandiFetchResult.Error("Network unavailable while connecting to live Agmarknet feed.")
        }
    }

    private fun executeDharunQuery(url: String): List<MandiPriceRecord>? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "AgriNova-Android/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                Log.w(MANDI_TAG, "Agmarknet mirror HTTP ${resp.code} for $url")
                return@runCatching null
            }
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching null
            parseDharunMandiJson(body)
        }
    }.onFailure { e ->
        Log.w(MANDI_TAG, "Agmarknet mirror error: ${e.message}")
    }.getOrNull()

    private fun parseMandiRss(xml: String): List<MandiBulletin> {
        val out = mutableListOf<MandiBulletin>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var inside = false
            var tag = ""
            var title = ""
            var link = ""
            var pubDate = ""
            var source = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && out.size < 8) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "item") {
                            inside = true
                            title = ""
                            link = ""
                            pubDate = ""
                            source = ""
                        }
                    }
                    XmlPullParser.TEXT -> if (inside) {
                        val txt = parser.text ?: ""
                        when (tag) {
                            "title" -> title += txt
                            "link" -> link += txt
                            "pubDate" -> pubDate += txt
                            "source" -> source += txt
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && inside) {
                            inside = false
                            val cleanSource = source.trim()
                            val cleanTitle = title.trim().let { t ->
                                if (cleanSource.isNotBlank() && t.endsWith(" - $cleanSource")) {
                                    t.removeSuffix(" - $cleanSource").trim()
                                } else t
                            }
                            if (cleanTitle.isNotBlank()) {
                                out.add(
                                    MandiBulletin(
                                        title = cleanTitle,
                                        source = cleanSource.ifBlank { "Mandi News" },
                                        link = link.trim(),
                                        publishedAt = pubDate.trim().take(16)
                                    )
                                )
                            }
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
        }
        return out
    }

    private fun fetchFromDataGov(
        apiKey: String,
        state: String,
        crop: MandiCropOption
    ): MandiFetchResult {
        val encState = URLEncoder.encode(state, "UTF-8")
        val encCommodity = URLEncoder.encode(crop.agmarknetCommodity, "UTF-8")
        val baseUrl = "https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070" +
            "?api-key=$apiKey&format=json&filters%5Bstate.keyword%5D=$encState"

        val primaryUrl = "$baseUrl&limit=100&filters%5Bcommodity%5D=$encCommodity"
        val primary = executeDataGovQuery(primaryUrl) ?: return MandiFetchResult.Error(
            "Network or server error while fetching Agmarknet prices."
        )

        val records = if (primary.isNotEmpty()) {
            primary
        } else {
            val fallbackUrl = "$baseUrl&limit=500"
            val all = executeDataGovQuery(fallbackUrl) ?: return MandiFetchResult.Error(
                "Network error while searching commodity prices."
            )
            filterRecordsByCrop(all, crop)
        }

        if (records.isEmpty()) {
            return MandiFetchResult.Empty("Agmarknet (data.gov.in)")
        }

        val sorted = records.sortedByDescending { dateSortKey(it.arrivalDate) }.take(40)
        return MandiFetchResult.Success(sorted, "Agmarknet (data.gov.in)")
    }

    private fun executeDataGovQuery(url: String): List<MandiPriceRecord>? = runCatching {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val arr = JSONObject(body).optJSONArray("records") ?: return@runCatching emptyList<MandiPriceRecord>()
            buildList<MandiPriceRecord>(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val modal = o.optString("modal_price").toDoubleOrNull() ?: 0.0
                    val min = o.optString("min_price").toDoubleOrNull() ?: modal
                    val max = o.optString("max_price").toDoubleOrNull() ?: modal
                    add(
                        MandiPriceRecord(
                            commodity = o.optString("commodity"),
                            variety = o.optString("variety"),
                            market = o.optString("market"),
                            district = o.optString("district"),
                            state = o.optString("state"),
                            arrivalDate = o.optString("arrival_date"),
                            minPricePerQuintal = min,
                            maxPricePerQuintal = max,
                            modalPricePerQuintal = modal
                        )
                    )
                }
            }
        }
    }.getOrNull()

    private fun dateSortKey(ddMmYyyy: String): String {
        val parts = ddMmYyyy.split("/")
        return if (parts.size == 3) "${parts[2]}${parts[1]}${parts[0]}" else ddMmYyyy
    }

    companion object {
        fun parseDharunMandiJson(rawJson: String): List<MandiPriceRecord> {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("data") ?: return emptyList()
            return buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val commodity = o.optString("commodity").trim()
                    val market = o.optString("market").trim()
                    val modal = o.optDouble("modal_price", Double.NaN).let {
                        if (it.isNaN()) o.optString("modal_price").toDoubleOrNull() ?: 0.0 else it
                    }
                    if (commodity.isBlank() || modal <= 0.0) continue
                    val min = o.optDouble("min_price", Double.NaN).let {
                        if (it.isNaN()) o.optString("min_price").toDoubleOrNull() ?: modal else it
                    }.let { if (it > 0.0) it else modal }
                    val max = o.optDouble("max_price", Double.NaN).let {
                        if (it.isNaN()) o.optString("max_price").toDoubleOrNull() ?: modal else it
                    }.let { if (it > 0.0) it else modal }
                    val varietyRaw = o.optString("variety").trim()
                    val gradeRaw = o.optString("grade").trim()
                    val combinedVariety = listOf(varietyRaw, gradeRaw)
                        .filter { it.isNotBlank() && !it.equals("Other", ignoreCase = true) }
                        .distinct()
                        .joinToString(" • ")
                        .ifBlank { varietyRaw }
                    add(
                        MandiPriceRecord(
                            commodity = commodity,
                            variety = combinedVariety,
                            market = market.ifBlank { "APMC Market" },
                            district = o.optString("district").trim(),
                            state = o.optString("state").trim(),
                            arrivalDate = o.optString("date").trim(),
                            minPricePerQuintal = min,
                            maxPricePerQuintal = max,
                            modalPricePerQuintal = modal
                        )
                    )
                }
            }
        }

        fun filterRecordsByCrop(records: List<MandiPriceRecord>, crop: MandiCropOption): List<MandiPriceRecord> {
            val keywords = buildList {
                add(crop.searchKeyword)
                add(crop.en)
                add(crop.agmarknetCommodity)
                if (crop.en.equals("Moong", ignoreCase = true)) {
                    add("green gram")
                    add("moath")
                }
                if (crop.en.equals("Urad", ignoreCase = true)) {
                    add("black gram")
                    add("urd")
                }
                if (crop.en.equals("Cumin", ignoreCase = true)) {
                    add("jeera")
                    add("cumin")
                }
                if (crop.en.equals("Soybean", ignoreCase = true)) {
                    add("soyabean")
                }
            }.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }.distinct()

            return records.filter { rec ->
                val c = rec.commodity.lowercase(Locale.US)
                keywords.any { kw -> c.contains(kw) }
            }
        }
    }
}
