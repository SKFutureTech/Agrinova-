package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NewsRegionMode
import com.example.data.model.WeatherForecast
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.data.remote.MandiFetchResult
import com.example.data.remote.WeatherErrorReason
import com.example.data.remote.WeatherLoadResult
import com.example.data.remote.WeatherService
import com.example.domain.calculators.FarmCalculators
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.KpiPill
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.android.gms.location.LocationServices
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@SuppressLint("MissingPermission")
@Composable
fun WeatherScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    liveVm: LiveServicesViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val weatherState by liveVm.weatherState.collectAsStateWithLifecycle()
    val loading by liveVm.weatherLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (weatherState == null) liveVm.loadWeather(false)
    }

    val fetchFusedGps = {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                liveVm.updateGpsLocationAndReload(loc.latitude, loc.longitude)
            } else {
                mainVm.showToast(mainVm.l3("GPS લોકેશન ન મળ્યું, ફરી પ્રયત્ન કરો", "GPS लोकेशन नहीं मिली, फिर प्रयास करें", "Unable to read GPS location; ensure location is turned on"))
            }
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchFusedGps()
        else mainVm.showToast(mainVm.l3("લોકેશન પરવાનગી મળી નથી", "लोकेशन अनुमति नहीं मिली", "Location permission denied"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🌦️ ${mainVm.tr("હવામાન અને તાપમાન")}",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { liveVm.loadWeather(true) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh weather")
                    }
                }
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) fetchFusedGps() else locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("weather_gps_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(mainVm.tr("મારું લોકેશન વાપરો"))
                }
                OutlinedButton(
                    onClick = { liveVm.loadWeather(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("weather_refresh_button")
                ) {
                    Text("🔄 ${mainVm.l3("ફરી લોડ", "रीलोड", "Reload")}")
                }
            }
        }

        if (loading && weatherState == null) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(mainVm.tr("હવામાન લોડ થઈ રહ્યું છે..."))
                    }
                }
            }
        }

        when (val res = weatherState) {
            is WeatherLoadResult.Error -> {
                item {
                    SectionCard {
                        val msg = if (res.reason == WeatherErrorReason.NO_LOCATION) {
                            mainVm.tr("ગામનું સ્થાન મળ્યું નહીં તમારું લોકેશન વાપરો")
                        } else {
                            mainVm.tr("ઈન્ટરનેટ ચાલુ કરો અને ફરી પ્રયત્ન કરો")
                        }
                        Text("⚠️ $msg")
                    }
                }
            }
            is WeatherLoadResult.Success -> {
                val f = res.forecast
                val (emoji, cond) = WeatherService.weatherLabel(f.weatherCode, uiState.language)
                val todayIso = f.currentTimeIso.take(10)
                val ti = f.dailyDates.indexOf(todayIso).let { if (it >= 0) it else 0 }

                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.primary) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("$emoji ${f.currentTempC.roundToInt()}°C", style = MaterialTheme.typography.displaySmall, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(cond, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("📍 ${f.placeLabel.ifBlank { uiState.profile.village }}", color = Color.White.copy(alpha = 0.88f))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "🌡️ ${mainVm.l3("અનુભવ", "महसूस", "Feels")} ${f.apparentTempC.roundToInt()}°C | 💧 ${f.relativeHumidity}% | 💨 ${f.windSpeedKmh.roundToInt()} km/h",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            if (f.isOfflineCache) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("⚠️ ${mainVm.tr("જૂનો ડેટા દેખાય છે ઑફલાઇન")}", color = Color(0xFFFFD166), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                item {
                    val tip = WeatherService.farmerTip(
                        f.dailyPrecipSum.getOrElse(ti) { 0.0 },
                        f.dailyTempMax.getOrElse(ti) { f.currentTempC },
                        f.dailyTempMin.getOrElse(ti) { f.currentTempC },
                        uiState.language
                    )
                    SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                        Text("💡 ${mainVm.l3("ખેડૂત સલાહ", "किसान सलाह", "Farmer Advisory")}", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(tip)
                    }
                }

                item {
                    Text("🕒 ${mainVm.tr("આજના કલાકવાર તાપમાન")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        f.hourlyTimes.forEachIndexed { idx, tStr ->
                            val hr = tStr.drop(11).take(2).toIntOrNull() ?: 0
                            if (tStr.startsWith(todayIso) && hr % 3 == 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(tStr.drop(11).take(5), style = MaterialTheme.typography.labelSmall)
                                        Text("${f.hourlyTempsC.getOrElse(idx) { 0.0 }.roundToInt()}°", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionCard {
                        Text(mainVm.x("wx.chart"), fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        WeatherTemperatureChart(forecast = f, todayIndex = ti)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("🟠 Max °C", style = MaterialTheme.typography.labelSmall)
                            Text("🔵 Min °C", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                item {
                    Text("📅 ${mainVm.tr("દરેક દિવસનું તાપમાન")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                items(f.dailyDates.indices.toList()) { i ->
                    val dateStr = f.dailyDates[i]
                    val (dEmoji, dCond) = WeatherService.weatherLabel(f.dailyCodes.getOrElse(i) { 0 }, uiState.language)
                    val lo = f.dailyTempMin.getOrElse(i) { 0.0 }
                    val hi = f.dailyTempMax.getOrElse(i) { 0.0 }
                    val rn = f.dailyPrecipSum.getOrElse(i) { 0.0 }
                    val prob = f.dailyPrecipProbMax.getOrElse(i) { 0 }
                    val isToday = i == ti

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(if (isToday) mainVm.tr("આજ") else dateStr, fontWeight = FontWeight.Bold)
                                Text(dCond, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(dEmoji, fontSize = 24.sp, modifier = Modifier.padding(horizontal = 8.dp))
                            Text("${lo.roundToInt()}° / ${hi.roundToInt()}°", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("🌧️ ${String.format(Locale.US, "%.1f", rn)}mm", style = MaterialTheme.typography.labelSmall)
                                Text("$prob%", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            null -> Unit
        }
    }
}

@Composable
private fun WeatherTemperatureChart(forecast: WeatherForecast, todayIndex: Int) {
    val maxList = forecast.dailyTempMax
    val minList = forecast.dailyTempMin
    if (maxList.isEmpty() || minList.isEmpty()) return

    val maxT = maxList.maxOrNull() ?: 40.0
    val minT = minList.minOrNull() ?: 10.0
    val span = (maxT - minT).coerceAtLeast(1.0)
    val guideColor = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(vertical = 8.dp)
    ) {
        val count = maxList.size
        val stepX = if (count > 1) size.width / (count - 1).toFloat() else size.width

        fun yFor(temp: Double): Float = (size.height * (1.0 - (temp - minT) / span)).toFloat()

        if (todayIndex in 0 until count) {
            val tx = todayIndex * stepX
            drawLine(
                color = guideColor.copy(alpha = 0.6f),
                start = Offset(tx, 0f),
                end = Offset(tx, size.height),
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        }

        val maxPath = Path()
        val minPath = Path()
        for (i in 0 until count) {
            val x = i * stepX
            val yMax = yFor(maxList[i])
            val yMin = yFor(minList[i])
            if (i == 0) {
                maxPath.moveTo(x, yMax)
                minPath.moveTo(x, yMin)
            } else {
                maxPath.lineTo(x, yMax)
                minPath.lineTo(x, yMin)
            }
        }
        drawPath(maxPath, color = Color(0xFFE76F51), style = Stroke(width = 6f, cap = StrokeCap.Round))
        drawPath(minPath, color = Color(0xFF0096C7), style = Stroke(width = 6f, cap = StrokeCap.Round))
    }
}

@Composable
fun NewsScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    liveVm: LiveServicesViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val mode by liveVm.newsMode.collectAsStateWithLifecycle()
    val selectedState by liveVm.selectedNewsState.collectAsStateWithLifecycle()
    val news by liveVm.cachedNewsFlow.collectAsStateWithLifecycle()
    val bookmarked by liveVm.bookmarkedNewsFlow.collectAsStateWithLifecycle()
    val loading by liveVm.newsLoading.collectAsStateWithLifecycle()
    val errorMsg by liveVm.newsError.collectAsStateWithLifecycle()
    val translateError by liveVm.newsTranslateError.collectAsStateWithLifecycle()
    val translatingId by liveVm.translatingArticleId.collectAsStateWithLifecycle()
    var showBookmarksOnly by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.language) {
        liveVm.refreshNews(uiState.language, forceRefresh = false)
    }

    LaunchedEffect(translateError) {
        val err = translateError
        if (!err.isNullOrBlank()) {
            mainVm.showToast("⚠️ $err")
            liveVm.clearNewsTranslateError()
        }
    }

    val statesList = uiState.payload?.states.orEmpty()
    val displayed = if (showBookmarksOnly) bookmarked else news

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenTopBar(
                title = "📰 SK News",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { liveVm.refreshNews(uiState.language, forceRefresh = true) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh news")
                    }
                }
            )
            Text(mainVm.tr("દરરોજ અપડેટ થતા ખેડૂત સમાચાર"), style = MaterialTheme.typography.bodySmall)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showBookmarksOnly && mode == NewsRegionMode.INDIA,
                    onClick = { showBookmarksOnly = false; liveVm.setNewsRegionMode(NewsRegionMode.INDIA, uiState.language) },
                    label = { Text("🇮🇳 ${mainVm.tr("સમગ્ર ભારત")}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = !showBookmarksOnly && mode == NewsRegionMode.GUJARAT,
                    onClick = { showBookmarksOnly = false; liveVm.setNewsRegionMode(NewsRegionMode.GUJARAT, uiState.language) },
                    label = { Text("📍 ${mainVm.tr("ગુજરાત")}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = !showBookmarksOnly && mode == NewsRegionMode.STATE,
                    onClick = { showBookmarksOnly = false; liveVm.setNewsRegionMode(NewsRegionMode.STATE, uiState.language) },
                    label = { Text("🗺️ ${mainVm.tr("બીજું રાજ્ય")}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = showBookmarksOnly,
                    onClick = { showBookmarksOnly = !showBookmarksOnly },
                    label = { Text("🔖 ${bookmarked.size}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        if (!showBookmarksOnly && mode == NewsRegionMode.STATE && statesList.isNotEmpty()) {
            item {
                AppDropdownSelector(
                    label = "🗺️ ${mainVm.tr("રાજ્ય પસંદ કરો")}",
                    items = statesList,
                    selectedItem = statesList.firstOrNull { it.key == selectedState } ?: statesList.first(),
                    itemLabel = { it.localized(uiState.language) },
                    onSelect = { liveVm.setNewsState(it.key, uiState.language) },
                    testTag = "news_state_dropdown"
                )
            }
        }

        if (loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(mainVm.tr("સમાચાર લોડ થઈ રહ્યા છે..."))
                }
            }
        }

        if (errorMsg != null && displayed.isEmpty()) {
            item { SectionCard { Text("⚠️ $errorMsg") } }
        } else if (!loading && displayed.isEmpty()) {
            item { SectionCard { Text("📭 ${mainVm.tr("કોઈ સમાચાર મળ્યા નહીં")}") } }
        }

        items(displayed, key = { it.id }) { item ->
            SectionCard {
                Text(item.translatedTitle ?: item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("${item.source} • ${relativeMinutesAgo(item.publishedAtMillis, mainVm)}", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { liveVm.toggleNewsBookmark(item) }, modifier = Modifier.size(48.dp)) {
                        Icon(if (item.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "Bookmark")
                    }
                    IconButton(
                        onClick = { AndroidIntentHelpers.shareText(context, "SK News", "${item.title}\n${item.link}") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share news")
                    }
                    if (item.link.isNotBlank()) {
                        IconButton(
                            onClick = { AndroidIntentHelpers.openExternalUrl(context, item.link) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = "Open article")
                        }
                    }
                    OutlinedButton(
                        onClick = { liveVm.translateHeadline(item, uiState.language) },
                        enabled = translatingId != item.id,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (translatingId == item.id) "..." else mainVm.l3("અનુવાદ", "अनुवाद", "Translate"))
                    }
                }
            }
        }
    }
}

private fun relativeMinutesAgo(ts: Long, mainVm: MainViewModel): String {
    val mins = ((System.currentTimeMillis() - ts) / 60_000L).coerceAtLeast(0L)
    return when {
        mins < 1 -> mainVm.tr("હમણાં જ")
        mins < 60 -> "$mins ${mainVm.tr("મિનિટ પહેલા")}"
        mins < 1440 -> "${mins / 60} ${mainVm.tr("કલાક પહેલા")}"
        else -> "${mins / 1440} ${mainVm.tr("દિવસ પહેલા")}"
    }
}

@Composable
fun MandiScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    liveVm: LiveServicesViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val state by liveVm.selectedMandiState.collectAsStateWithLifecycle()
    val crop by liveVm.selectedMandiCrop.collectAsStateWithLifecycle()
    val allCropsMode by liveVm.allCropsInStateMode.collectAsStateWithLifecycle()
    val result by liveVm.mandiResult.collectAsStateWithLifecycle()
    val loading by liveVm.mandiLoading.collectAsStateWithLifecycle()
    val lastUpdatedText by liveVm.mandiLastUpdatedText.collectAsStateWithLifecycle()
    val bulletins by liveVm.mandiBulletins.collectAsStateWithLifecycle()
    val bulletinsLoading by liveVm.mandiBulletinsLoading.collectAsStateWithLifecycle()
    val aiInsight by liveVm.mandiAiInsight.collectAsStateWithLifecycle()
    val aiLoading by liveVm.mandiAiLoading.collectAsStateWithLifecycle()
    val aiError by liveVm.mandiAiError.collectAsStateWithLifecycle()
    val mandiLogs by farmVm.mandiLogs.collectAsStateWithLifecycle()

    var marketFilter by remember { mutableStateOf("") }
    var selectedDistrictFilter by remember { mutableStateOf<String?>(null) }
    var logCrop by remember { mutableStateOf("") }
    var logPriceText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        liveVm.ensureInitialMandiLoad()
    }

    LaunchedEffect(state, crop, allCropsMode) {
        selectedDistrictFilter = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🏪 ${mainVm.l3("લાઈવ મંડી ભાવ અને MSP", "लाइव मंडी भाव और MSP", "Live Mandi Prices & MSP")}",
                onBack = onBack,
                trailing = {
                    IconButton(onClick = { liveVm.fetchMandiPrices() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Mandi prices")
                    }
                }
            )
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mainVm.l3(
                            "🟢 લાઈવ Agmarknet APMC ભાવ",
                            "🟢 लाइव Agmarknet APMC भाव",
                            "🟢 Live Agmarknet APMC Feed"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!lastUpdatedText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "⏱ $lastUpdatedText",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                AppDropdownSelector(
                    label = mainVm.l3("રાજ્ય પસંદ કરો", "राज्य चुनें", "Select State"),
                    items = AppCatalogConstants.MANDI_STATES,
                    selectedItem = state,
                    itemLabel = {
                        if (it == "All India") mainVm.l3("સમગ્ર ભારત (All India)", "पूरा भारत (All India)", "All India") else it
                    },
                    onSelect = { liveVm.setMandiSelection(it, crop, allCropsMode) },
                    testTag = "mandi_state_dropdown"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = mainVm.l3("ઝડપી પાક પસંદગી", "त्वरित फसल चयन", "Quick Crop Filter"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                val quickCrops = remember {
                    AppCatalogConstants.MANDI_CROP_OPTIONS.filter { c ->
                        c.en in listOf("Cotton", "Groundnut", "Cumin", "Wheat", "Castor", "Onion", "Potato", "Tomato", "Soybean", "Gram")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = allCropsMode,
                        onClick = { liveVm.setAllCropsInStateMode(true) },
                        label = {
                            Text(mainVm.l3("🌾 બધા પાક", "🌾 सभी फसलें", "🌾 All Crops"))
                        },
                        modifier = Modifier.testTag("mandi_all_crops_chip")
                    )
                    quickCrops.forEach { qc ->
                        FilterChip(
                            selected = !allCropsMode && crop.en == qc.en,
                            onClick = { liveVm.setMandiSelection(state, qc, allCrops = false) },
                            label = { Text(qc.label(uiState.language)) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                AppDropdownSelector(
                    label = mainVm.l3("અન્ય પાક પસંદ કરો (18+ પાક)", "अन्य फसल चुनें (18+ फसलें)", "Or Select Any Crop (18+)"),
                    items = AppCatalogConstants.MANDI_CROP_OPTIONS,
                    selectedItem = crop,
                    itemLabel = { it.label(uiState.language) },
                    onSelect = { liveVm.setMandiSelection(state, it, allCrops = false) },
                    testTag = "mandi_crop_dropdown"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { liveVm.fetchMandiPrices() },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("mandi_fetch_button")
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        "📡 " + mainVm.l3(
                            "લાઈવ બજાર ભાવ રિફ્રેશ કરો",
                            "लाइव मंडी भाव रिफ्रेश करें",
                            "Fetch Live Mandi Prices"
                        )
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = mainVm.l3(
                        "✅ Agmarknet (data.gov.in) પરથી દૈનિક લાઈવ ભાવ + APMC રેન્જ + સરકારી MSP",
                        "✅ Agmarknet (data.gov.in) से दैनिक लाइव भाव + APMC रेंज + सरकारी MSP",
                        "✅ Daily live APMC rates from Agmarknet (data.gov.in) • Min–Max Range • Govt MSP"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (loading && result == null) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            mainVm.l3(
                                "$state ના લાઈવ બજાર ભાવ લોડ થઈ રહ્યા છે...",
                                "$state के लाइव मंडी भाव लोड हो रहे हैं...",
                                "Loading live Agmarknet rates for $state..."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        when (val res = result) {
            is MandiFetchResult.Empty -> {
                item {
                    SectionCard {
                        Text("📭 ${mainVm.l3("આજે ${res.sourceLabel} પર આ રાજ્ય/પાકના સોદા મળ્યા નથી. 'બધા પાક' ચિપ પસંદ કરો અથવા નીચે MSP અને બુલેટિન જુઓ.", "आज ${res.sourceLabel} पर इस राज्य/फसल के सौदे नहीं मिले। 'सभी फसलें' चुनें या नीचे MSP और बुलेटिन देखें।", "No live APMC trades found for this filter recently. Tap 'All Crops' above or check Live Bulletins & MSP below.")}")
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { liveVm.setAllCropsInStateMode(true) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(mainVm.l3("🌾 બધા પાક જુઓ", "🌾 सभी फसलें देखें", "View All Crops")) }
                            OutlinedButton(
                                onClick = { AndroidIntentHelpers.openExternalUrl(context, "https://enam.gov.in/dashboard/trade-data") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("🌐 e-NAM") }
                        }
                    }
                }
            }
            is MandiFetchResult.Error -> {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text("⚠️ ${res.message}", color = MaterialTheme.colorScheme.onErrorContainer)
                        if (res.showPortalHint) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { liveVm.fetchMandiPrices() },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("🔄 ${mainVm.l3("ફરી પ્રયાસ કરો", "पुनः प्रयास करें", "Retry")}") }
                                OutlinedButton(
                                    onClick = { AndroidIntentHelpers.openExternalUrl(context, "https://enam.gov.in/dashboard/trade-data") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("🌐 e-NAM") }
                            }
                        }
                    }
                }
            }
            is MandiFetchResult.Success -> {
                val allRecords = res.records
                val districts = allRecords.map { it.district }.filter { it.isNotBlank() }.distinct().take(10)
                val districtFiltered = if (selectedDistrictFilter == null) allRecords else allRecords.filter {
                    it.district.equals(selectedDistrictFilter, ignoreCase = true)
                }
                val q = marketFilter.trim().lowercase(Locale.US)
                val records = if (q.isBlank()) districtFiltered else districtFiltered.filter {
                    it.market.lowercase(Locale.US).contains(q) ||
                        it.district.lowercase(Locale.US).contains(q) ||
                        it.commodity.lowercase(Locale.US).contains(q) ||
                        it.state.lowercase(Locale.US).contains(q)
                }
                val prices = records.map { it.modalPricePerQuintal }.filter { it > 0 }
                val avg = if (prices.isNotEmpty()) prices.average() else 0.0
                val top = records.maxByOrNull { it.modalPricePerQuintal }
                val low = records.minByOrNull { it.modalPricePerQuintal }
                val msp = if (allCropsMode) 0 else crop.mspPerQuintal

                item {
                    OutlinedTextField(
                        value = marketFilter,
                        onValueChange = { marketFilter = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Filter APMC") },
                        trailingIcon = {
                            if (marketFilter.isNotBlank()) {
                                IconButton(onClick = { marketFilter = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        label = { Text(mainVm.l3("APMC મંડી, જિલ્લો અથવા પાક શોધો", "APMC मंडी, जिला या फसल खोजें", "Filter by APMC market, district, or crop")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mandi_apmc_search")
                    )
                }

                if (districts.size > 1) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedDistrictFilter == null,
                                onClick = { selectedDistrictFilter = null },
                                label = { Text(mainVm.l3("બધા જિલ્લા (${allRecords.size})", "सभी जिले (${allRecords.size})", "All (${allRecords.size})")) }
                            )
                            districts.forEach { dist ->
                                FilterChip(
                                    selected = selectedDistrictFilter == dist,
                                    onClick = {
                                        selectedDistrictFilter = if (selectedDistrictFilter == dist) null else dist
                                    },
                                    label = { Text(dist) }
                                )
                            }
                        }
                    }
                }

                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📡 ${res.sourceLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = "${records.size} APMC",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (res.isCrossStateFallback) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = mainVm.l3(
                                    "ℹ️ $state માં છેલ્લા 3 દિવસમાં ${crop.gu} ના સોદા નોંધાયા નથી, તેથી ભારતના અન્ય રાજ્યોના લાઈવ APMC ભાવ બતાવ્યા છે.",
                                    "ℹ️ $state में पिछले 3 दिनों में ${crop.hi} के सौदे नहीं मिले, इसलिए अन्य राज्यों के लाइव APMC भाव दिखाए गए हैं।",
                                    "ℹ️ No recent ${crop.en} trades reported in $state; showing live nationwide APMC rates."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (res.isCachedFallback) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "💾 " + mainVm.l3(
                                    "નેટવર્ક ન હોવાથી છેલ્લા લાઈવ ભાવ બતાવેલા છે.",
                                    "नेटवर्क न होने से अंतिम लाइव भाव दिखाए जा रहे हैं।",
                                    "Showing recently fetched snapshot while offline."
                                ),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiPill(
                                mainVm.l3("સરેરાશ/ક્વિન્ટલ", "औसत/क्विंटल", "Avg/Quintal"),
                                "₹${LocalizationHelper.formatInr(avg)}",
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.onSurface,
                                Modifier.weight(1f)
                            )
                            KpiPill(
                                "20kg (મણ)",
                                "₹${LocalizationHelper.formatInr(FarmCalculators.per20KgFromQuintal(avg))}",
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.onSurface,
                                Modifier.weight(1f)
                            )
                            KpiPill(
                                mainVm.l3("ઊંચો/ક્વિન્ટલ", "उच्च/क्विंटल", "Top Rate"),
                                "₹${LocalizationHelper.formatInr(top?.modalPricePerQuintal ?: 0.0)}",
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.primary,
                                Modifier.weight(1f)
                            )
                        }
                        if (top != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "🏆 ${mainVm.l3("સૌથી ઊંચો", "सबसे ऊंचा", "Highest")}: ₹${LocalizationHelper.formatInr(top.modalPricePerQuintal)}/q (${top.commodity} • ${top.market})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (low != null && low.market != top?.market) {
                            Text(
                                text = "📉 ${mainVm.l3("ઓછો", "न्यूनतम", "Lowest")}: ₹${LocalizationHelper.formatInr(low.modalPricePerQuintal)}/q (${low.commodity} • ${low.market})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (msp > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val diff = avg - msp
                            Text(
                                text = "🏛️ MSP: ₹${LocalizationHelper.formatInr(msp)}/q (₹${LocalizationHelper.formatInr(msp * 0.2)}/20kg) — " +
                                    if (diff >= 0) "✅ ${mainVm.l3("MSP થી +₹${LocalizationHelper.formatInr(diff)} ઉપર", "MSP से +₹${LocalizationHelper.formatInr(diff)} ऊपर", "+₹${LocalizationHelper.formatInr(diff)} Above MSP")}"
                                    else "⚠️ ${mainVm.l3("MSP થી ₹${LocalizationHelper.formatInr(-diff)} નીચે", "MSP से ₹${LocalizationHelper.formatInr(-diff)} नीचे", "₹${LocalizationHelper.formatInr(-diff)} Below MSP")}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (diff >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                items(records, key = { "${it.market}|${it.commodity}|${it.variety}|${it.arrivalDate}|${it.modalPricePerQuintal}" }) { r ->
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🌾 ${r.commodity}${if (r.variety.isNotBlank() && !r.variety.equals("Other", true)) " (${r.variety})" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "🏪 ${r.market}${if (r.district.isNotBlank()) " • ${r.district}" else ""}${if (res.isCrossStateFallback || state == "All India") ", ${r.state}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = r.arrivalDate,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "₹${LocalizationHelper.formatInr(r.modalPricePerQuintal)}/q",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "₹${LocalizationHelper.formatInr(r.modalPricePer20Kg)} / 20kg (મણ)  •  ₹${String.format(Locale.US, "%.1f", r.modalPricePerKg)} / kg",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val shareBody = "${r.commodity} (${r.market}, ${r.district}): " +
                                            "Modal ₹${LocalizationHelper.formatInr(r.modalPricePerQuintal)}/q " +
                                            "(₹${LocalizationHelper.formatInr(r.modalPricePer20Kg)}/20kg), " +
                                            "Min ₹${LocalizationHelper.formatInr(r.minPricePerQuintal)} - Max ₹${LocalizationHelper.formatInr(r.maxPricePerQuintal)} " +
                                            "on ${r.arrivalDate} • AgriNova"
                                        AndroidIntentHelpers.shareText(context, "${r.commodity} Mandi Rate", shareBody)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share rate")
                                }
                                IconButton(
                                    onClick = {
                                        farmVm.addMandiLog("${r.commodity} - ${r.market}", r.modalPricePerQuintal)
                                        mainVm.showToast("💾 ${mainVm.l3("બજાર ભાવ નોંધમાં સાચવ્યું", "भाव नोट में सेव", "Saved to price log")}")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = "Save price")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        MandiPriceRangeBar(
                            minPrice = r.minPricePerQuintal,
                            modalPrice = r.modalPricePerQuintal,
                            maxPrice = r.maxPricePerQuintal
                        )
                    }
                }
            }
            null -> Unit
        }

        // AI Mandi Selling Advisor (Firebase AI Logic — no API key required)
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("✨ ${mainVm.l3("AI મંડી સલાહકાર", "AI मंडी सलाहकार", "AI Mandi & Selling Advisor")}", fontWeight = FontWeight.Bold)
                        Text(
                            text = mainVm.l3(
                                "${crop.gu} માટે ભાવ, ગુણવત્તા અને વેચાણ સલાહ",
                                "${crop.hi} के लिए भाव, ग्रेडिंग और बिक्री सलाह",
                                "MSP comparison, grading & selling strategy for ${crop.en}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { liveVm.loadAiMandiInsight(uiState.language) },
                        enabled = !aiLoading,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mandi_ai_button")
                    ) {
                        if (aiLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("સલાહ લો", "सलाह लें", "Get Advice"))
                    }
                }
                if (aiError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("⚠️ $aiError", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (!aiInsight.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Text(aiInsight!!, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Live Mandi Bhav News Bulletins (No API Key)
        item {
            SectionCard {
                Text("📰 ${mainVm.l3("લાઈવ મંડી ભાવ સમાચાર (${crop.gu}, $state)", "लाइव मंडी भाव समाचार (${crop.hi}, $state)", "Live Mandi Bhav Bulletins (${crop.en}, $state)")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                when {
                    bulletinsLoading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mainVm.l3("લાઈવ મંડી સમાચાર લોડ થઈ રહ્યા છે...", "लाइव मंडी समाचार लोड हो रहे हैं...", "Loading live mandi updates..."), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    bulletins.isEmpty() -> {
                        Text(mainVm.l3("લાઈવ મંડી બુલેટિન જોવા ઉપર રિફ્રેશ દબાવો.", "लाइव मंडी बुलेटिन देखने के लिए ऊपर रिफ्रेश दबाएं।", "Tap refresh above to load live mandi rate bulletins."), style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        bulletins.forEach { b ->
                            Surface(
                                onClick = { if (b.link.isNotBlank()) AndroidIntentHelpers.openExternalUrl(context, b.link) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${b.source}${if (b.publishedAt.isNotBlank()) " • ${b.publishedAt}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (b.link.isNotBlank()) {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Open bulletin", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Offline Govt MSP
        item {
            SectionCard {
                Text("🏛️ ${mainVm.l3("સરકારી MSP (ઓફલાઇન, હંમેશા મળે)", "सरकारी MSP (ऑफलाइन)", "Govt MSP (Offline, ₹/Quintal & ₹/20kg)")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                AppCatalogConstants.OFFLINE_MSP_SEASONS.forEach { group ->
                    Text(group.seasonTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                    group.entries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(entry.label(uiState.language), modifier = Modifier.weight(1f))
                            Text("₹${LocalizationHelper.formatInr(entry.mspPerQuintal)}/q (₹${LocalizationHelper.formatInr(entry.per20Kg)}/20kg)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { AndroidIntentHelpers.openExternalUrl(context, "https://enam.gov.in/dashboard/trade-data") },
                        modifier = Modifier.weight(1f)
                    ) { Text("🌐 e-NAM") }
                    OutlinedButton(
                        onClick = { AndroidIntentHelpers.openExternalUrl(context, "https://agmarknet.gov.in") },
                        modifier = Modifier.weight(1f)
                    ) { Text("🌐 Agmarknet") }
                }
            }
        }

        // Personal Market Price Log
        item {
            SectionCard {
                Text("📈 ${mainVm.l3("બજાર ભાવ નોંધ (મારો લોગ)", "बाजार भाव नोट", "Personal Market Price Log")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = logCrop,
                    onValueChange = { logCrop = it },
                    label = { Text(mainVm.l3("પાકનું નામ (દા.ત. જીરું)", "फसल का नाम (जैसे जीरा)", "Crop name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = logPriceText,
                    onValueChange = { logPriceText = it },
                    label = { Text(mainVm.l3("ભાવ ₹ પ્રતિ ક્વિન્ટલ", "भाव ₹ प्रति क्विंटल", "Price ₹ per quintal")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val p = logPriceText.toDoubleOrNull() ?: 0.0
                        if (logCrop.isBlank() || p <= 0) {
                            mainVm.showToast(mainVm.l3("પાક અને ભાવ લખો", "फसल और भाव लिखें", "Enter crop and price"))
                        } else {
                            farmVm.addMandiLog(logCrop, p)
                            logCrop = ""
                            logPriceText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("➕ ${mainVm.l3("ભાવ નોંધો", "भाव दर्ज करें", "Save Price")}")
                }
            }
        }

        val groupedLogs = mandiLogs.groupBy { it.cropLabel.lowercase(Locale.ROOT) }
        groupedLogs.values.forEach { list ->
            val sorted = list.sortedBy { it.dateIso }
            val latest = sorted.last()
            val prev = if (sorted.size > 1) sorted[sorted.size - 2] else null
            val diff = prev?.let { latest.pricePerQuintal - it.pricePerQuintal }
            item {
                SectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🌾 ${latest.cropLabel}", fontWeight = FontWeight.Bold)
                            Text("₹${LocalizationHelper.formatInr(latest.pricePerQuintal)}/q | ₹${LocalizationHelper.formatInr(latest.pricePerQuintal * 0.2)}/20kg")
                            if (diff != null) {
                                val pct = if (prev.pricePerQuintal > 0) diff / prev.pricePerQuintal * 100.0 else 0.0
                                Text(
                                    text = "${if (diff >= 0) "▲ +" else "▼ "}₹${LocalizationHelper.formatInr(diff)} (${String.format(Locale.US, "%.1f", pct)}%)",
                                    color = if (diff >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        MandiMiniSparkline(sorted.takeLast(8).map { it.pricePerQuintal })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    sorted.takeLast(4).reversed().forEach { entry ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${entry.dateIso} — ₹${LocalizationHelper.formatInr(entry.pricePerQuintal)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { farmVm.deleteMandiLog(entry.id) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete price entry", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MandiPriceRangeBar(
    minPrice: Double,
    modalPrice: Double,
    maxPrice: Double
) {
    val span = (maxPrice - minPrice).coerceAtLeast(1.0)
    val modalFraction = if (maxPrice <= minPrice) 0.5f
    else ((modalPrice - minPrice) / span).toFloat().coerceIn(0.05f, 0.95f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Min ₹${LocalizationHelper.formatInr(minPrice)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Max ₹${LocalizationHelper.formatInr(maxPrice)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(modalFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun MandiMiniSparkline(values: List<Double>) {
    if (values.isEmpty()) return
    val min = values.minOrNull() ?: 0.0
    val max = values.maxOrNull() ?: 1.0
    val span = (max - min).coerceAtLeast(1.0)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(34.dp)) {
        values.forEach { v ->
            val hFraction = (0.2f + 0.8f * ((v - min) / span).toFloat()).coerceIn(0.2f, 1f)
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height((32f * hFraction).dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}
