package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class WikiImageResolver(
    context: Context,
    private val httpClient: OkHttpClient
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("agrinova_img_cache_v2", Context.MODE_PRIVATE)
    private val memoryCache = ConcurrentHashMap<String, String>()
    private val inFlightMutex = Mutex()
    private val assetMutex = Mutex()
    private val netSemaphore = Semaphore(3)

    @Volatile
    private var assetsLoaded = false
    private val preloadedPlants = ConcurrentHashMap<String, String>()
    private val preloadedSeeds = ConcurrentHashMap<String, String>()
    private val preloadedQueries = ConcurrentHashMap<String, String>()

    private suspend fun ensureAssetsLoaded() {
        if (assetsLoaded) return
        assetMutex.withLock {
            if (assetsLoaded) return
            withContext(Dispatchers.IO) {
                runCatching {
                    val text = appContext.assets.open("photo_catalog_urls.json").bufferedReader().use { it.readText() }
                    val root = JSONObject(text)
                    root.optJSONObject("plants")?.let { obj ->
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = obj.optString(k)
                            if (v.isNotBlank()) preloadedPlants[k] = v
                        }
                    }
                    root.optJSONObject("seeds")?.let { obj ->
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = obj.optString(k)
                            if (v.isNotBlank()) preloadedSeeds[k] = v
                        }
                    }
                    root.optJSONObject("queries")?.let { obj ->
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = obj.optString(k)
                            if (v.isNotBlank()) preloadedQueries[k] = v
                        }
                    }
                }
            }
            assetsLoaded = true
        }
    }

    suspend fun resolveCropImage(wikiKey: String, englishName: String, category: String): String? {
        ensureAssetsLoaded()
        preloadedPlants[englishName]?.takeIf { it.isNotBlank() }?.let { return it }

        val suffix = when (category) {
            "Flowers" -> " flower"
            "Trees" -> " tree"
            "Fruits" -> " fruit"
            "Vegetables" -> " vegetable"
            "Grains" -> " grain crop"
            "Herbs" -> " herb plant"
            else -> " plant"
        }
        return resolveWikiOrSearch(wikiKey, "$englishName$suffix")
    }

    suspend fun resolveSeedImage(
        englishName: String,
        wikiKey: String,
        category: String = ""
    ): String? {
        ensureAssetsLoaded()
        preloadedSeeds[englishName]?.takeIf { it.isNotBlank() }?.let { return it }

        val query = if (category == "Grains") "$englishName grain seeds" else "$englishName seeds"
        val cacheKey = "seed:$query"
        memoryCache[cacheKey]?.takeIf { it.isNotBlank() }?.let { return it }
        prefs.getString(cacheKey, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            memoryCache[cacheKey] = cached
            return cached
        }

        val url = netSemaphore.withPermit {
            fetchWikimediaCommonsImage(query)
                ?: fetchWikimediaCommonsImage("$englishName seeds")
                ?: if (wikiKey.isNotBlank() && !wikiKey.equals(englishName, ignoreCase = true)) {
                    fetchWikimediaCommonsImage("$wikiKey seeds")
                } else null
        }
        if (!url.isNullOrBlank()) {
            cacheValue(cacheKey, url)
            return url
        }
        return resolveCropImage(wikiKey, englishName, category)
    }

    suspend fun resolveQueryImage(query: String): String? {
        ensureAssetsLoaded()
        preloadedQueries[query]?.takeIf { it.isNotBlank() }?.let { return it }

        val cacheKey = "q:$query"
        memoryCache[cacheKey]?.takeIf { it.isNotBlank() }?.let { return it }
        prefs.getString(cacheKey, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            memoryCache[cacheKey] = cached
            return cached
        }
        val resolved = netSemaphore.withPermit {
            fetchWikimediaCommonsImage(query) ?: fetchWikipediaSearchThumb(query)
        }
        if (!resolved.isNullOrBlank()) {
            cacheValue(cacheKey, resolved)
        }
        return resolved
    }

    private suspend fun resolveWikiOrSearch(wikiTitle: String, fallbackSearch: String): String? {
        val cacheKey = "wiki:$wikiTitle|$fallbackSearch"
        memoryCache[cacheKey]?.takeIf { it.isNotBlank() }?.let { return it }
        prefs.getString(cacheKey, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            memoryCache[cacheKey] = cached
            return cached
        }

        val resolved = netSemaphore.withPermit {
            fetchWikipediaSummaryThumb(wikiTitle)
                ?: fetchWikipediaSearchThumb(fallbackSearch)
                ?: fetchWikimediaCommonsImage(fallbackSearch)
        }
        if (!resolved.isNullOrBlank()) {
            cacheValue(cacheKey, resolved)
        }
        return resolved
    }

    private suspend fun cacheValue(key: String, value: String) = inFlightMutex.withLock {
        if (value.isBlank()) return@withLock
        memoryCache[key] = value
        prefs.edit().putString(key, value).apply()
    }

    private suspend fun fetchWikipediaSummaryThumb(title: String): String? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        val slug = URLEncoder.encode(title.trim().replace(" ", "_"), "UTF-8")
        val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$slug"
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val obj = JSONObject(resp.body?.string() ?: return@runCatching null)
                if (obj.optString("type") == "disambiguation") return@runCatching null
                obj.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private suspend fun fetchWikipediaSearchThumb(query: String): String? = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext null
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$enc&gsrlimit=6&prop=pageimages&pithumbsize=400&format=json"
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val pages = JSONObject(resp.body?.string() ?: return@runCatching null)
                    .optJSONObject("query")
                    ?.optJSONObject("pages") ?: return@runCatching null
                val list = mutableListOf<Pair<Int, String>>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val p = pages.getJSONObject(keys.next())
                    val thumb = p.optJSONObject("thumbnail")?.optString("source")
                    if (!thumb.isNullOrBlank()) {
                        list.add(p.optInt("index", 99) to thumb)
                    }
                }
                list.minByOrNull { it.first }?.second
            }
        }.getOrNull()
    }

    private suspend fun fetchWikimediaCommonsImage(query: String): String? = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext null
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$enc&gsrlimit=8&prop=imageinfo&iiprop=url&iiurlwidth=360&format=json"
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val pages = JSONObject(resp.body?.string() ?: return@runCatching null)
                    .optJSONObject("query")
                    ?.optJSONObject("pages") ?: return@runCatching null
                val candidates = mutableListOf<Triple<Int, String, String>>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val p = pages.getJSONObject(keys.next())
                    val title = p.optString("title")
                    val thumb = p.optJSONArray("imageinfo")?.optJSONObject(0)?.optString("thumburl")
                    if (!thumb.isNullOrBlank() && Regex("""\.(jpe?g|png)$""", RegexOption.IGNORE_CASE).containsMatchIn(title)) {
                        candidates.add(Triple(p.optInt("index", 99), title, thumb))
                    }
                }
                candidates.minByOrNull { it.first }?.third
            }
        }.getOrNull()
    }

    companion object {
        private const val USER_AGENT = "AgriNova-Android/1.0 (https://agrinova.app; agrotech-catalog)"
    }
}
