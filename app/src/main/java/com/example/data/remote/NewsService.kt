package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.data.local.CachedNewsEntity
import com.example.data.local.CommunityAndCacheDao
import com.example.data.model.AppLanguage
import com.example.data.model.NewsArticle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale

private const val NEWS_TAG = "NewsService"

sealed interface NewsFetchResult {
    data class Success(val articles: List<NewsArticle>, val isOfflineCache: Boolean) : NewsFetchResult
    data class Error(val message: String) : NewsFetchResult
}

class NewsService(
    private val httpClient: OkHttpClient,
    private val cacheDao: CommunityAndCacheDao
) {
    private val translateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val stateTermsGu = mapOf(
        "Gujarat" to "ગુજરાત", "Rajasthan" to "રાજસ્થાન", "Maharashtra" to "મહારાષ્ટ્ર",
        "Madhya Pradesh" to "મધ્ય પ્રદેશ", "Uttar Pradesh" to "ઉત્તર પ્રદેશ",
        "Punjab" to "પંજાબ", "Haryana" to "હરિયાણા", "Karnataka" to "કર્ણાટક",
        "Andhra Pradesh" to "આંધ્ર પ્રદેશ", "Telangana" to "તેલંગાણા",
        "Tamil Nadu" to "તામિલનાડુ", "West Bengal" to "પશ્ચિમ બંગાળ",
        "Bihar" to "બિહાર", "Odisha" to "ઓડિશા", "Chhattisgarh" to "છત્તીસગઢ", "Kerala" to "કેરળ"
    )
    private val stateTermsHi = mapOf(
        "Gujarat" to "गुजरात", "Rajasthan" to "राजस्थान", "Maharashtra" to "महाराष्ट्र",
        "Madhya Pradesh" to "मध्य प्रदेश", "Uttar Pradesh" to "उत्तर प्रदेश",
        "Punjab" to "पंजाब", "Haryana" to "हरियाणा", "Karnataka" to "कर्नाटक",
        "Andhra Pradesh" to "आंध्र प्रदेश", "Telangana" to "तेलंगाना",
        "Tamil Nadu" to "तमिलनाडु", "West Bengal" to "पश्चिम बंगाल",
        "Bihar" to "बिहार", "Odisha" to "ओडिशा", "Chhattisgarh" to "छत्तीसगढ़", "Kerala" to "केरल"
    )

    suspend fun fetchNews(
        lang: AppLanguage,
        stateName: String,
        forceRefresh: Boolean
    ): NewsFetchResult = withContext(Dispatchers.IO) {
        val regionKey = stateName.ifBlank { "INDIA" }
        val url = buildRssUrl(lang, stateName)

        val rssXml = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AgriNova-Android/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull()

        if (!rssXml.isNullOrBlank()) {
            val parsed = parseGoogleNewsRss(rssXml, regionKey, lang.code)
            if (parsed.isNotEmpty()) {
                cacheDao.insertNewsArticles(parsed)
                val entities = parsed.map { it.toDomain() }
                return@withContext NewsFetchResult.Success(entities, isOfflineCache = false)
            }
        }

        NewsFetchResult.Error("Unable to load agricultural news. Please check your internet connection.")
    }

    suspend fun translateHeadline(article: NewsArticle, targetLang: AppLanguage): Result<String> =
        withContext(Dispatchers.IO) {
            val targetName = when (targetLang) {
                AppLanguage.GU -> "Gujarati"
                AppLanguage.HI -> "Hindi"
                AppLanguage.EN -> "English"
            }
            val prompt = "Translate this agricultural news headline concisely into $targetName. " +
                "Output only the translated headline text, nothing else:\n${article.title}"
            try {
                val response = withTimeout(30_000L) {
                    translateModel.generateContent(prompt)
                }
                val out = response.text?.trim()
                if (!out.isNullOrBlank()) {
                    cacheDao.updateTranslatedTitle(article.id, out)
                    Result.success(out)
                } else {
                    Result.failure(IllegalStateException("Gemini AI returned an empty translation."))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(NEWS_TAG, "Headline translation timed out", e)
                Result.failure(IllegalStateException("Translation timed out after 30 seconds."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(NEWS_TAG, "Headline translation failed", e)
                Result.failure(e)
            }
        }

    private fun buildRssUrl(lang: AppLanguage, stateName: String): String {
        val baseQuery = when (lang) {
            AppLanguage.GU -> if (stateName.isBlank()) "ખેતી પાક ખેડૂત" else "ખેતી ખેડૂત ${stateTermsGu[stateName] ?: stateName}"
            AppLanguage.HI -> if (stateName.isBlank()) "कृषि किसान फसल" else "कृषि किसान ${stateTermsHi[stateName] ?: stateName}"
            AppLanguage.EN -> if (stateName.isBlank()) "agriculture farming farmer India" else "agriculture farming farmer $stateName India"
        }
        val hl = when (lang) {
            AppLanguage.GU -> "gu&gl=IN&ceid=IN:gu"
            AppLanguage.HI -> "hi&gl=IN&ceid=IN:hi"
            AppLanguage.EN -> "en-IN&gl=IN&ceid=IN:en"
        }
        val encoded = URLEncoder.encode(baseQuery, "UTF-8")
        return "https://news.google.com/rss/search?q=$encoded&hl=$hl"
    }

    private fun parseGoogleNewsRss(xml: String, regionKey: String, langCode: String): List<CachedNewsEntity> {
        val list = mutableListOf<CachedNewsEntity>()
        val rfc822 = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH)
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var insideItem = false
            var tag = ""
            var title = ""
            var link = ""
            var pubDate = ""
            var source = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && list.size < 25) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "item") {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                            source = ""
                        }
                    }
                    XmlPullParser.TEXT -> if (insideItem) {
                        val txt = parser.text ?: ""
                        when (tag) {
                            "title" -> title += txt
                            "link" -> link += txt
                            "pubDate" -> pubDate += txt
                            "source" -> source += txt
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item" && insideItem) {
                            insideItem = false
                            val cleanTitle = title.trim()
                            val cleanSource = source.trim()
                            val cleanTitleNoSource = if (cleanSource.isNotBlank() && cleanTitle.endsWith(" - $cleanSource")) {
                                cleanTitle.removeSuffix(" - $cleanSource").trim()
                            } else {
                                cleanTitle
                            }
                            if (cleanTitleNoSource.isNotBlank()) {
                                val millis = runCatching { rfc822.parse(pubDate.trim())?.time }.getOrNull()
                                    ?: System.currentTimeMillis()
                                val id = sha256("$langCode|$regionKey|$cleanTitleNoSource")
                                list.add(
                                    CachedNewsEntity(
                                        id = id,
                                        title = cleanTitleNoSource,
                                        translatedTitle = null,
                                        source = cleanSource.ifBlank { "Google News" },
                                        link = link.trim(),
                                        publishedAtMillis = millis,
                                        regionKey = regionKey,
                                        langCode = langCode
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
        return list
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(24)
    }
}

fun CachedNewsEntity.toDomain(): NewsArticle = NewsArticle(
    id = id,
    title = title,
    translatedTitle = translatedTitle,
    source = source,
    link = link,
    publishedAtMillis = publishedAtMillis,
    regionKey = regionKey,
    langCode = langCode,
    isBookmarked = isBookmarked,
    isAiTranslated = isAiTranslated
)
