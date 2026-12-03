package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.MandiCropOption
import com.example.data.model.MandiPriceRecord
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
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

data class MandiBulletin(
    val title: String,
    val source: String,
    val link: String,
    val publishedAt: String
)

sealed interface MandiFetchResult {
    data class Success(val records: List<MandiPriceRecord>, val sourceLabel: String) : MandiFetchResult
    data class Empty(val sourceLabel: String) : MandiFetchResult
    data class Error(val message: String, val showPortalHint: Boolean = true) : MandiFetchResult
}

class MandiService(private val httpClient: OkHttpClient) {

    private val cookieStore = ConcurrentHashMap<String, List<Cookie>>()

    private val enamClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    if (cookies.isNotEmpty()) {
                        cookieStore[url.host] = cookies
                    }
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> {
                    return cookieStore[url.host].orEmpty()
                }
            })
            .build()
    }

    private val aiModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite")
    }

    fun isDataGovKeyConfigured(): Boolean {
        val key = BuildConfig.DATA_GOV_API_KEY
        return key.isNotBlank() && key != "MY_DATA_GOV_API_KEY"
    }

    suspend fun fetchMandiPrices(
        state: String,
        crop: MandiCropOption
    ): MandiFetchResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.DATA_GOV_API_KEY
        if (apiKey.isNotBlank() && apiKey != "MY_DATA_GOV_API_KEY") {
            val govResult = fetchFromDataGov(apiKey, state, crop)
            if (govResult is MandiFetchResult.Success) {
                return@withContext govResult
            }
        }

        // Direct e-NAM live trade lookup (no API key required).
        val enamRecords = fetchFromEnamWithFallback(state, crop)
        if (enamRecords != null) {
            return@withContext if (enamRecords.isEmpty()) {
                MandiFetchResult.Empty("e-NAM (enam.gov.in)")
            } else {
                MandiFetchResult.Success(enamRecords.take(50), "e-NAM Live Trade")
            }
        }

        MandiFetchResult.Error(
            "e-NAM live trade table is temporarily busy or did not return trade rows right now. Check Live Mandi Bulletins & Govt MSP below or open the official e-NAM portal.",
            showPortalHint = true
        )
    }

    suspend fun fetchMandiBulletins(
        state: String,
        crop: MandiCropOption,
        lang: AppLanguage
    ): List<MandiBulletin> = withContext(Dispatchers.IO) {
        val cropTerm = when (lang) {
            AppLanguage.GU -> "${crop.gu} ${crop.en}"
            AppLanguage.HI -> "${crop.hi} ${crop.en}"
            AppLanguage.EN -> crop.en
        }
        val query = when (lang) {
            AppLanguage.GU -> "$cropTerm મંડી ભાવ $state APMC"
            AppLanguage.HI -> "$cropTerm मंडी भाव $state आज"
            AppLanguage.EN -> "$cropTerm mandi price bhav $state today APMC"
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
            val avg = liveRecords.map { it.modalPricePerQuintal }.filter { it > 0 }.average()
            val top = liveRecords.maxByOrNull { it.modalPricePerQuintal }
            "Live e-NAM count=${liveRecords.size}, avg=₹${avg.toInt()}/q, highest=${top?.market} ₹${top?.modalPricePerQuintal?.toInt()}/q"
        }
        val mspText = if (crop.mspPerQuintal > 0) "Govt MSP is ₹${crop.mspPerQuintal}/quintal." else "No fixed Govt MSP."
        val prompt = """
            You are an Indian agricultural market advisor.
            Reply in $langName in 4 concise bullet points for a farmer in $state selling ${crop.en} (${crop.hi}).
            Context: $mspText $liveSummary
            Cover:
            1) Price comparison vs MSP & per-20kg (mann) benchmark
            2) Quality/moisture grading tips to get top APMC rate
            3) e-NAM auction & timing advice (sell vs short storage)
            4) Official channels (e-NAM / Agmarknet / FPO).
        """.trimIndent()
        try {
            val response = withTimeout(30_000L) {
                aiModel.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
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

    private fun fetchFromEnamWithFallback(state: String, crop: MandiCropOption): List<MandiPriceRecord>? {
        ensureEnamSessionCookie()
        val stateAttempt = queryEnamEndpoint(state.uppercase(Locale.US), daysBack = 7, crop = crop)
        if (!stateAttempt.isNullOrEmpty()) return stateAttempt

        val widerAllAttempt = queryEnamEndpoint("-- All --", daysBack = 10, crop = crop)
        if (!widerAllAttempt.isNullOrEmpty()) {
            val stateFiltered = widerAllAttempt.filter {
                it.state.equals(state, ignoreCase = true)
            }
            return stateFiltered.ifEmpty { widerAllAttempt }
        }
        return stateAttempt ?: widerAllAttempt
    }

    private fun ensureEnamSessionCookie() {
        if (cookieStore["enam.gov.in"].orEmpty().isNotEmpty()) return
        runCatching {
            val req = Request.Builder()
                .url("https://enam.gov.in/web/dashboard/trade-data")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125.0 Mobile Safari/537.36")
                .get()
                .build()
            enamClient.newCall(req).execute().close()
        }
    }

    private fun queryEnamEndpoint(
        stateParam: String,
        daysBack: Int,
        crop: MandiCropOption
    ): List<MandiPriceRecord>? {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val toDate = dateFmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -daysBack)
        val fromDate = dateFmt.format(cal.time)

        val form = FormBody.Builder()
            .add("language", "en")
            .add("stateName", stateParam)
            .add("apmcName", "-- All --")
            .add("commodityName", "-- All --")
            .add("fromDate", fromDate)
            .add("toDate", toDate)
            .build()

        return runCatching {
            val req = Request.Builder()
                .url("https://enam.gov.in/web/Ajax_ctrl/trade_data_list")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/125.0 Mobile Safari/537.36")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Origin", "https://enam.gov.in")
                .header("Referer", "https://enam.gov.in/web/dashboard/trade-data")
                .header("X-Requested-With", "XMLHttpRequest")
                .post(form)
                .build()

            enamClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(MANDI_TAG, "e-NAM HTTP ${resp.code}")
                    return@runCatching null
                }
                val raw = resp.body?.string()?.trim().orEmpty()
                if (raw.isBlank() || !raw.startsWith("{")) {
                    Log.w(MANDI_TAG, "Unexpected e-NAM non-JSON response")
                    return@runCatching null
                }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("data") ?: return@runCatching emptyList<MandiPriceRecord>()
                val parsed = buildList<MandiPriceRecord>(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val commodity = o.optString("commodity").ifBlank { o.optString("Commodity") }.trim()
                        val apmc = o.optString("apmc").ifBlank { o.optString("apmc_name") }.trim()
                        val st = o.optString("state").trim()
                        val modal = parsePrice(o.optString("modal_price"))
                        val min = parsePrice(o.optString("min_price")).let { if (it > 0) it else modal }
                        val max = parsePrice(o.optString("max_price")).let { if (it > 0) it else modal }
                        val dateStr = o.optString("created_at").ifBlank { o.optString("date") }.take(10)
                        val uom = o.optString("Commodity_Uom").trim()
                        if (commodity.isNotBlank() && modal > 0.0) {
                            add(
                                MandiPriceRecord(
                                    commodity = commodity,
                                    variety = uom,
                                    market = apmc.ifBlank { "e-NAM APMC" },
                                    district = o.optString("district").trim(),
                                    state = st,
                                    arrivalDate = dateStr.ifBlank { toDate },
                                    minPricePerQuintal = min,
                                    maxPricePerQuintal = max,
                                    modalPricePerQuintal = modal
                                )
                            )
                        }
                    }
                }
                val keywords = listOf(crop.searchKeyword, crop.agmarknetCommodity, crop.en)
                    .map { it.trim().lowercase(Locale.US) }
                    .filter { it.isNotBlank() }
                val filtered = parsed.filter { rec ->
                    val lc = rec.commodity.lowercase(Locale.US)
                    keywords.any { kw -> lc.contains(kw) }
                }
                filtered.ifEmpty { parsed }
            }
        }.onFailure { e ->
            Log.w(MANDI_TAG, "e-NAM fetch error: ${e.message}")
        }.getOrNull()
    }

    private fun parsePrice(raw: String): Double =
        raw.replace(",", "").replace("₹", "").trim().toDoubleOrNull() ?: 0.0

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
            all.filter {
                it.commodity.contains(crop.searchKeyword, ignoreCase = true) ||
                    it.commodity.contains(crop.en, ignoreCase = true)
            }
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
}
