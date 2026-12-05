package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import com.example.data.model.AppLanguage
import com.example.data.model.MandiCropOption
import com.example.data.model.NewsArticle
import com.example.data.model.NewsRegionMode
import com.example.data.model.SprayAdvisoryResult
import com.example.data.model.WeatherForecast
import com.example.data.payload.AppCatalogConstants
import com.example.data.remote.MandiBulletin
import com.example.data.remote.MandiFetchResult
import com.example.data.remote.NewsFetchResult
import com.example.data.remote.WeatherErrorReason
import com.example.data.remote.WeatherLoadResult
import com.example.data.remote.toDomain
import com.example.domain.calculators.FarmCalculators
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LiveServicesViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    private val container = app.container
    private val prefs = container.userPrefs
    private val communityDao = container.database.communityAndCacheDao()

    // Weather
    private val _weatherState = MutableStateFlow<WeatherLoadResult?>(null)
    val weatherState: StateFlow<WeatherLoadResult?> = _weatherState.asStateFlow()

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _sprayAdvisory = MutableStateFlow<SprayAdvisoryResult?>(null)
    val sprayAdvisory: StateFlow<SprayAdvisoryResult?> = _sprayAdvisory.asStateFlow()

    // News
    private val _newsMode = MutableStateFlow(NewsRegionMode.INDIA)
    val newsMode: StateFlow<NewsRegionMode> = _newsMode.asStateFlow()

    private val _selectedNewsState = MutableStateFlow("Gujarat")
    val selectedNewsState: StateFlow<String> = _selectedNewsState.asStateFlow()

    private val _newsLoading = MutableStateFlow(false)
    val newsLoading: StateFlow<Boolean> = _newsLoading.asStateFlow()

    private val _newsError = MutableStateFlow<String?>(null)
    val newsError: StateFlow<String?> = _newsError.asStateFlow()

    private val _translatingArticleId = MutableStateFlow<String?>(null)
    val translatingArticleId: StateFlow<String?> = _translatingArticleId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val cachedNewsFlow: StateFlow<List<NewsArticle>> = combine(
        prefs.languageFlow,
        _newsMode,
        _selectedNewsState
    ) { lang, mode, stateName ->
        val regionKey = when (mode) {
            NewsRegionMode.INDIA -> "INDIA"
            NewsRegionMode.GUJARAT -> "Gujarat"
            NewsRegionMode.STATE -> stateName
        }
        lang.code to regionKey
    }.flatMapLatest { (langCode, regionKey) ->
        communityDao.observeNews(regionKey, langCode).map { list -> list.map { it.toDomain() } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bookmarkedNewsFlow: StateFlow<List<NewsArticle>> = communityDao.observeBookmarkedNews()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _newsTranslateError = MutableStateFlow<String?>(null)
    val newsTranslateError: StateFlow<String?> = _newsTranslateError.asStateFlow()

    // Mandi
    private val _selectedMandiState = MutableStateFlow("Gujarat")
    val selectedMandiState: StateFlow<String> = _selectedMandiState.asStateFlow()

    private val _selectedMandiCrop = MutableStateFlow(AppCatalogConstants.MANDI_CROP_OPTIONS.first())
    val selectedMandiCrop: StateFlow<MandiCropOption> = _selectedMandiCrop.asStateFlow()

    private val _allCropsInStateMode = MutableStateFlow(true)
    val allCropsInStateMode: StateFlow<Boolean> = _allCropsInStateMode.asStateFlow()

    private val _mandiResult = MutableStateFlow<MandiFetchResult?>(null)
    val mandiResult: StateFlow<MandiFetchResult?> = _mandiResult.asStateFlow()

    private val _mandiLoading = MutableStateFlow(false)
    val mandiLoading: StateFlow<Boolean> = _mandiLoading.asStateFlow()

    private val _mandiLastUpdatedText = MutableStateFlow<String?>(null)
    val mandiLastUpdatedText: StateFlow<String?> = _mandiLastUpdatedText.asStateFlow()

    private val _mandiBulletins = MutableStateFlow<List<MandiBulletin>>(emptyList())
    val mandiBulletins: StateFlow<List<MandiBulletin>> = _mandiBulletins.asStateFlow()

    private val _mandiBulletinsLoading = MutableStateFlow(false)
    val mandiBulletinsLoading: StateFlow<Boolean> = _mandiBulletinsLoading.asStateFlow()

    private val _mandiAiInsight = MutableStateFlow<String?>(null)
    val mandiAiInsight: StateFlow<String?> = _mandiAiInsight.asStateFlow()

    private val _mandiAiLoading = MutableStateFlow(false)
    val mandiAiLoading: StateFlow<Boolean> = _mandiAiLoading.asStateFlow()

    private val _mandiAiError = MutableStateFlow<String?>(null)
    val mandiAiError: StateFlow<String?> = _mandiAiError.asStateFlow()

    private var mandiFetchJob: Job? = null
    private var mandiInitializedFromProfile = false

    fun isDataGovKeyConfigured(): Boolean = container.mandiService.isDataGovKeyConfigured()

    fun loadWeather(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _weatherLoading.value = true
            val prof = prefs.profileFlow.first()
            var lat = prof.lat
            var lon = prof.lon
            var label = prof.placeLabel.ifBlank { prof.village }

            if (lat == null || lon == null || prof.locationSource.isBlank()) {
                val geo = container.weatherService.geocodeVillage(prof.village)
                if (geo != null) {
                    lat = geo.latitude
                    lon = geo.longitude
                    label = listOf(geo.name, geo.admin1).filter { it.isNotBlank() }.joinToString(", ")
                    prefs.saveLocation(lat, lon, label, "village")
                }
            }

            if (lat == null || lon == null) {
                _weatherState.value = WeatherLoadResult.Error(WeatherErrorReason.NO_LOCATION)
                _weatherLoading.value = false
                return@launch
            }

            val res = container.weatherService.fetchForecast(lat, lon, label, forceRefresh)
            _weatherState.value = res
            if (res is WeatherLoadResult.Success) {
                val curPrefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).format(Date())
                _sprayAdvisory.value = FarmCalculators.analyzeSprayWindows(res.forecast, curPrefix)
            }
            _weatherLoading.value = false
        }
    }

    fun updateGpsLocationAndReload(lat: Double, lon: Double) {
        viewModelScope.launch {
            prefs.saveLocation(lat, lon, "", "gps")
            loadWeather(forceRefresh = true)
        }
    }

    fun setNewsRegionMode(mode: NewsRegionMode, lang: AppLanguage) {
        _newsMode.value = mode
        refreshNews(lang, forceRefresh = false)
    }

    fun setNewsState(stateName: String, lang: AppLanguage) {
        _selectedNewsState.value = stateName
        refreshNews(lang, forceRefresh = false)
    }

    fun refreshNews(lang: AppLanguage, forceRefresh: Boolean) {
        viewModelScope.launch {
            _newsLoading.value = true
            _newsError.value = null
            val stateQuery = when (_newsMode.value) {
                NewsRegionMode.INDIA -> ""
                NewsRegionMode.GUJARAT -> "Gujarat"
                NewsRegionMode.STATE -> _selectedNewsState.value
            }
            when (val res = container.newsService.fetchNews(lang, stateQuery, forceRefresh)) {
                is NewsFetchResult.Success -> _newsError.value = null
                is NewsFetchResult.Error -> _newsError.value = res.message
            }
            _newsLoading.value = false
        }
    }

    fun toggleNewsBookmark(article: NewsArticle) {
        viewModelScope.launch {
            communityDao.setNewsBookmark(article.id, !article.isBookmarked)
        }
    }

    fun translateHeadline(article: NewsArticle, lang: AppLanguage) {
        viewModelScope.launch {
            _translatingArticleId.value = article.id
            _newsTranslateError.value = null
            container.newsService.translateHeadline(article, lang).onFailure { err ->
                _newsTranslateError.value = err.localizedMessage ?: "AI translation failed."
            }
            _translatingArticleId.value = null
        }
    }

    fun clearNewsTranslateError() {
        _newsTranslateError.value = null
    }

    fun ensureInitialMandiLoad() {
        if (!mandiInitializedFromProfile) {
            mandiInitializedFromProfile = true
            viewModelScope.launch {
                val profState = prefs.profileFlow.first().state.trim()
                val matched = AppCatalogConstants.MANDI_STATES.firstOrNull {
                    it.equals(profState, ignoreCase = true)
                }
                if (matched != null) {
                    _selectedMandiState.value = matched
                }
                fetchMandiPrices()
            }
        } else if (_mandiResult.value == null && !_mandiLoading.value) {
            fetchMandiPrices()
        }
    }

    fun setMandiSelection(state: String, crop: MandiCropOption, allCrops: Boolean = false) {
        _selectedMandiState.value = state
        _selectedMandiCrop.value = crop
        _allCropsInStateMode.value = allCrops
        _mandiAiInsight.value = null
        _mandiAiError.value = null
        fetchMandiPrices()
    }

    fun setAllCropsInStateMode(enabled: Boolean) {
        _allCropsInStateMode.value = enabled
        _mandiAiInsight.value = null
        _mandiAiError.value = null
        fetchMandiPrices()
    }

    fun fetchMandiPrices() {
        mandiFetchJob?.cancel()
        mandiFetchJob = viewModelScope.launch {
            _mandiLoading.value = true
            _mandiBulletinsLoading.value = true
            val lang = prefs.languageFlow.first()
            val state = _selectedMandiState.value
            val crop = _selectedMandiCrop.value
            val allCrops = _allCropsInStateMode.value
            launch {
                val res = container.mandiService.fetchMandiPrices(
                    state = state,
                    crop = crop,
                    allCropsInState = allCrops
                )
                _mandiResult.value = res
                if (res is MandiFetchResult.Success) {
                    _mandiLastUpdatedText.value = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
                }
                _mandiLoading.value = false
            }
            launch {
                _mandiBulletins.value = container.mandiService.fetchMandiBulletins(
                    state = state,
                    crop = crop,
                    lang = lang
                )
                _mandiBulletinsLoading.value = false
            }
        }
    }

    fun loadAiMandiInsight(lang: AppLanguage) {
        viewModelScope.launch {
            _mandiAiLoading.value = true
            _mandiAiError.value = null
            val liveRecords = (_mandiResult.value as? MandiFetchResult.Success)?.records.orEmpty()
            container.mandiService.getAiMandiInsight(
                state = _selectedMandiState.value,
                crop = _selectedMandiCrop.value,
                lang = lang,
                liveRecords = liveRecords
            ).onSuccess { text ->
                _mandiAiInsight.value = text
            }.onFailure { err ->
                _mandiAiError.value = err.localizedMessage ?: "Unable to load AI Mandi Insight."
            }
            _mandiAiLoading.value = false
        }
    }
}
