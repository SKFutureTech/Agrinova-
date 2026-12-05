package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.payload.AppCatalogConstants
import com.example.data.remote.WeatherLoadResult
import com.example.data.remote.WeatherService
import com.example.ui.components.WikiPhotoBox
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.Locale
import kotlin.math.roundToInt

private data class HomeTileItem(
    val route: String,
    val emoji: String,
    val title: String,
    val bgColor: Color,
    val photoQuery: String
)

object HomeFeaturePhotos {
    val ROUTE_PHOTO_QUERIES: Map<String, String> = mapOf(
        "doctor" to "plant leaf disease agronomy",
        "crops" to "green wheat field agriculture",
        "seeds" to "assorted agricultural seeds",
        "meds" to "crop sprayer agriculture",
        "calculators" to "fertilizer spreader tractor",
        "weather" to "weather station farm sky",
        "news" to "newspaper farm market",
        "ledger" to "farmer accounting notebook",
        "tracker" to "sprout seedling growth soil",
        "quiz" to "agricultural university graduation",
        "community" to "farmers group field discussion",
        "more" to "rural village farm landscape",
        "gallery" to "botanical illustration herbarium",
        "kisan_card" to "indian farmer portrait field",
        "spray_advisor" to "tractor boom sprayer mist",
        "gps_area" to "satellite aerial farmland",
        "loan_insurance" to "bank building agriculture finance",
        "mandi" to "indian vegetable market produce",
        "auto_calendar" to "planting calendar seeds",
        "irrigation" to "drip irrigation farm",
        "livestock" to "dairy cow cattle farm",
        "labour" to "farm workers harvesting",
        "dashboard" to "precision agriculture tablet",
        "summary" to "harvest yield baskets",
        "today" to "watering can garden",
        "input_planner" to "urea fertilizer granules",
        "tank_mix" to "agronomy laboratory beaker",
        "settings" to "tractor engine gears",
        "full_guide" to "botany textbook encyclopedia",
        "howto:mkf" to "compost organic vermicompost",
        "howto:mkp" to "neem oil botanical pesticide",
        "howto:mkt" to "pruning shears grafting plant",
        "enc:fert" to "npk granular fertilizer",
        "enc:bug" to "ladybird beetle biological control",
        "enc:def" to "chlorosis leaf nutrient deficiency",
        "enc:weed" to "weed control hoeing field",
        "enc:tool" to "sickle spade farm tools",
        "enc:breed" to "murrah buffalo livestock",
        "lib:pest" to "caterpillar crop pest",
        "lib:dis" to "powdery mildew plant fungus",
        "calendar" to "monsoon rain sowing paddy",
        "rotation" to "strip cropping rotation field",
        "glossary" to "soil science humus",
        "tips" to "mulching straw agriculture",
        "faq" to "agronomist farmer advice",
        "info:soil" to "black cotton soil ploughed",
        "info:irr" to "sprinkler irrigation sunset",
        "info:org" to "organic farm biofertilizer",
        "info:safe" to "protective mask sprayer safety",
        "info:mach" to "combine harvester wheat",
        "info:animal" to "goat sheep farm shed",
        "info:store" to "grain silo burlap sacks",
        "info:scheme" to "solar water pump farm"
    )
}

@Composable
fun HomeScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    liveVm: LiveServicesViewModel,
    onNavigate: (String) -> Unit,
    unreadChatCount: Int = 0
) {
    val weatherState by liveVm.weatherState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.profile.village, uiState.profile.lat) {
        if (uiState.profile.name.isNotBlank() && weatherState == null) {
            liveVm.loadWeather(false)
        }
    }

    val badge = AppCatalogConstants.badgeFor(uiState.points)
    val qMap = HomeFeaturePhotos.ROUTE_PHOTO_QUERIES

    val coreTiles = listOf(
        HomeTileItem("doctor", "🩺", mainVm.tr("પાક રોગ તપાસ"), Color(0xFF2D6A4F), qMap.getValue("doctor")),
        HomeTileItem("crops", "🌱", "${mainVm.tr("પાક")} (328)", Color(0xFF40916C), qMap.getValue("crops")),
        HomeTileItem("seeds", "🌰", "${mainVm.tr("બીજ")} (328)", Color(0xFF8D6E2F), qMap.getValue("seeds")),
        HomeTileItem("meds", "💊", mainVm.tr("દવા દુકાન"), Color(0xFF0077B6), qMap.getValue("meds")),
        HomeTileItem("calculators", "🧰", mainVm.tr("ખેતી સાધનો"), Color(0xFFBC6C25), qMap.getValue("calculators")),
        HomeTileItem("weather", "🌦️", mainVm.tr("હવામાન"), Color(0xFF0096C7), qMap.getValue("weather")),
        HomeTileItem("news", "📰", "SK News", Color(0xFF6A4C93), qMap.getValue("news")),
        HomeTileItem("ledger", "📒", mainVm.tr("ખેતી હિસાબ"), Color(0xFF2A9D8F), qMap.getValue("ledger")),
        HomeTileItem("tracker", "🌾", mainVm.tr("પાક ટ્રેકર"), Color(0xFF52796F), qMap.getValue("tracker")),
        HomeTileItem("quiz", "🎓", mainVm.tr("કિસાન ક્વિઝ"), Color(0xFFE09F3E), qMap.getValue("quiz")),
        HomeTileItem("community", "🤝", mainVm.l3("ખેડૂત નેટવર્ક", "किसान नेटवर्क", "Network Hub"), Color(0xFF1B4332), qMap.getValue("community")),
        HomeTileItem("more", "🏛️", mainVm.tr("વધુ માહિતી"), Color(0xFF9B2226), qMap.getValue("more"))
    )

    val proTiles = listOf(
        HomeTileItem("gallery", "📷", "${mainVm.x("t.gal")} (700+)", Color(0xFF264653), qMap.getValue("gallery")),
        HomeTileItem("kisan_card", "🪪", mainVm.l3("કિસાન કાર્ડ", "किसान कार्ड", "Kisan Card"), Color(0xFF0B3D2E), qMap.getValue("kisan_card")),
        HomeTileItem("spray_advisor", "🌬️", mainVm.l3("છંટકાવ સલાહ", "छिड़काव सलाह", "Spray Time"), Color(0xFF0077B6), qMap.getValue("spray_advisor")),
        HomeTileItem("gps_area", "📐", mainVm.l3("ખેતર માપણી", "खेत नाप GPS", "GPS Area"), Color(0xFF8D6E2F), qMap.getValue("gps_area")),
        HomeTileItem("loan_insurance", "🏦", mainVm.l3("લોન વીમો", "लोन बीमा", "Loan & Cover"), Color(0xFF3A506B), qMap.getValue("loan_insurance")),
        HomeTileItem("mandi", "🏪", mainVm.l3("મંડી ભાવ", "मंडी भाव", "Mandi & MSP"), Color(0xFF9D174D), qMap.getValue("mandi")),
        HomeTileItem("auto_calendar", "🧠", mainVm.l3("કેલેન્ડર", "कैलेंडर", "Auto Tasks"), Color(0xFFE07A5F), qMap.getValue("auto_calendar")),
        HomeTileItem("irrigation", "💧", mainVm.l3("સિંચાઈ", "सिंचाई अलर्ट", "Irrigation"), Color(0xFF0077B6), qMap.getValue("irrigation")),
        HomeTileItem("livestock", "🐄", mainVm.l3("પશુ દૂધ", "पशु और दूध", "Livestock"), Color(0xFF7F4F24), qMap.getValue("livestock")),
        HomeTileItem("labour", "👷", mainVm.l3("મજૂર નોંધ", "मजदूर हाजिरी", "Labour"), Color(0xFF264653), qMap.getValue("labour")),
        HomeTileItem("dashboard", "📊", mainVm.x("t.dash"), Color(0xFF2A9D8F), qMap.getValue("dashboard")),
        HomeTileItem("summary", "📋", mainVm.x("t.sum"), Color(0xFF7209B7), qMap.getValue("summary")),
        HomeTileItem("today", "✅", mainVm.x("t.today"), Color(0xFF386641), qMap.getValue("today")),
        HomeTileItem("input_planner", "🧮", mainVm.x("t.plan"), Color(0xFFBC6C25), qMap.getValue("input_planner")),
        HomeTileItem("tank_mix", "🧪", mainVm.x("t.tank"), Color(0xFF7B2CBF), qMap.getValue("tank_mix")),
        HomeTileItem("settings", "⚙️", mainVm.x("t.set"), Color(0xFF495057), qMap.getValue("settings"))
    )

    val learnTiles = listOf(
        HomeTileItem("full_guide", "📚", mainVm.x("t.fg"), Color(0xFF386641), qMap.getValue("full_guide")),
        HomeTileItem("howto:mkf", "🪱", mainVm.x("t.mkf"), Color(0xFF6F4E37), qMap.getValue("howto:mkf")),
        HomeTileItem("howto:mkp", "🧴", mainVm.x("t.mkp"), Color(0xFF2D6A4F), qMap.getValue("howto:mkp")),
        HomeTileItem("howto:mkt", "✂️", mainVm.x("t.mkt"), Color(0xFF7F5539), qMap.getValue("howto:mkt")),
        HomeTileItem("enc:fert", "🧪", mainVm.x("t.efert"), Color(0xFF6F4E37), qMap.getValue("enc:fert")),
        HomeTileItem("enc:bug", "🐞", mainVm.x("t.ebug"), Color(0xFFC1121F), qMap.getValue("enc:bug")),
        HomeTileItem("enc:def", "🍂", mainVm.x("t.edef"), Color(0xFFD97706), qMap.getValue("enc:def")),
        HomeTileItem("enc:weed", "🌿", mainVm.x("t.eweed"), Color(0xFF386641), qMap.getValue("enc:weed")),
        HomeTileItem("enc:tool", "🧰", mainVm.x("t.etool"), Color(0xFF7F5539), qMap.getValue("enc:tool")),
        HomeTileItem("enc:breed", "🐄", mainVm.x("t.ebreed"), Color(0xFF264653), qMap.getValue("enc:breed")),
        HomeTileItem("lib:pest", "🐛", mainVm.x("t.pest"), Color(0xFFBC4749), qMap.getValue("lib:pest")),
        HomeTileItem("lib:dis", "🍄", mainVm.x("t.dis"), Color(0xFF6A994E), qMap.getValue("lib:dis")),
        HomeTileItem("calendar", "🗓️", mainVm.x("t.cal"), Color(0xFFE07A5F), qMap.getValue("calendar")),
        HomeTileItem("rotation", "🔄", mainVm.x("t.rot"), Color(0xFF2A9D8F), qMap.getValue("rotation")),
        HomeTileItem("glossary", "📖", mainVm.x("t.gloss"), Color(0xFF5E548E), qMap.getValue("glossary")),
        HomeTileItem("tips", "💡", mainVm.x("t.tip"), Color(0xFFD97706), qMap.getValue("tips")),
        HomeTileItem("faq", "❓", mainVm.x("t.faq"), Color(0xFF6D597A), qMap.getValue("faq")),
        HomeTileItem("info:soil", "🏜️", mainVm.x("t.soil"), Color(0xFF9C6644), qMap.getValue("info:soil")),
        HomeTileItem("info:irr", "💧", mainVm.x("t.irr"), Color(0xFF0077B6), qMap.getValue("info:irr")),
        HomeTileItem("info:org", "🌿", mainVm.x("t.org"), Color(0xFF386641), qMap.getValue("info:org")),
        HomeTileItem("info:safe", "🦺", mainVm.x("t.safe"), Color(0xFFD62828), qMap.getValue("info:safe")),
        HomeTileItem("info:mach", "🚜", mainVm.x("t.mach"), Color(0xFFBC6C25), qMap.getValue("info:mach")),
        HomeTileItem("info:animal", "🐄", mainVm.x("t.animal"), Color(0xFF7F4F24), qMap.getValue("info:animal")),
        HomeTileItem("info:store", "📦", mainVm.x("t.store"), Color(0xFF8D6E2F), qMap.getValue("info:store")),
        HomeTileItem("info:scheme", "🏛️", mainVm.x("t.scheme"), Color(0xFF264653), qMap.getValue("info:scheme"))
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_hero_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_hero_farm),
                        contentDescription = "AgriNova Hero Farm",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xE60B2E22),
                                        Color(0x991B4332),
                                        Color(0x55000000)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigate("profile") },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.profile.avatarUri.isNotBlank()) {
                                        AsyncImage(
                                            model = Uri.parse(uiState.profile.avatarUri),
                                            contentDescription = "Farmer avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text("🪪", fontSize = 22.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "🙏 ${mainVm.tr("નમસ્તે")} ${uiState.profile.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${uiState.profile.farmerId.ifBlank { "KJR-100001" }} • ${badge.label(uiState.language)} (${uiState.points} pts)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFD166),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onNavigate("notifications") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.unreadNotifications > 0) {
                                            Badge { Text("${uiState.unreadNotifications}") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White)
                                }
                            }
                            IconButton(
                                onClick = { onNavigate("settings") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🏡 ${uiState.profile.village} | 🌾 ${uiState.profile.bigha} ${mainVm.tr("વીઘા")} (≈ ${String.format(Locale.US, "%.1f", uiState.profile.acres)} ac)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { onNavigate("profile") },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("home_profile_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = "Edit Profile",
                                            tint = Color(0xFF0B2E22),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = mainVm.l3("પ્રોફાઇલ", "प्रोफ़ाइल", "Profile"),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0B2E22)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { onNavigate("kisan_card") },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFD166),
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("home_kisan_card_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Badge, contentDescription = null, tint = Color(0xFF0B2E22), modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ID", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B2E22))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Live Weather Summary Card
        item {
            Card(
                onClick = { onNavigate("weather") },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_weather_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ws = weatherState
                    if (ws is WeatherLoadResult.Success) {
                        val f = ws.forecast
                        val (emoji, cond) = WeatherService.weatherLabel(f.weatherCode, uiState.language)
                        val todayIdx = f.dailyDates.indexOf(f.currentTimeIso.take(10)).let { if (it >= 0) it else 0 }
                        val lo = f.dailyTempMin.getOrElse(todayIdx) { f.currentTempC }.roundToInt()
                        val hi = f.dailyTempMax.getOrElse(todayIdx) { f.currentTempC }.roundToInt()
                        val rain = f.dailyPrecipSum.getOrElse(todayIdx) { 0.0 }
                        Text(emoji, fontSize = 26.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${f.currentTempC.roundToInt()}°C • $cond",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${lo}°–${hi}°C | 🌧️ ${String.format(Locale.US, "%.1f", rain)} mm | 💧 ${f.relativeHumidity}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else {
                        Text("🌦️", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = mainVm.tr("તાપમાન અને હવામાન જોવા ટેપ કરો"),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open weather")
                }
            }
        }

        // Featured Krishi Officer / Kheti Nishnat Professor Desk Banner
        item {
            Card(
                onClick = { onNavigate("krishi_officer") },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_krishi_officer_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("🧑‍🏫", fontSize = 20.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mainVm.l3(
                                "કૃષિ અધિકારી અને ખેતી નિષ્ણાત પ્રોફેસર",
                                "कृषि अधिकारी और खेती विशेषज्ञ प्रोफ़ेसर",
                                "Krishi Officer & Kheti Professor Desk"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = mainVm.l3(
                                "ખેડૂતો માટે ડાયરેક્ટ મેસેજ અને 24×7 AI નિષ્ણાત સલાહ",
                                "किसानों के लिए डायरेक्ट मैसेज व 24×7 AI विशेषज्ञ सलाह",
                                "Direct message registered Officers or ask Live AI Professor"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Krishi Professor Desk",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Dashboard Quick Action Strip: Live Mandi, Private Farmer Chat (Unread Badge), SK News
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickDashboardPill(
                    emoji = "🏪",
                    title = mainVm.l3("મંડી ભાવ", "मंडी भाव", "Live Mandi"),
                    subtitle = mainVm.l3("તાજા રેટ", "ताज़ा रेट", "e-NAM Rates"),
                    badgeCount = 0,
                    accent = Color(0xFF9D174D),
                    onClick = { onNavigate("mandi") },
                    modifier = Modifier.weight(1f).testTag("home_quick_mandi")
                )
                QuickDashboardPill(
                    emoji = "💬",
                    title = mainVm.l3("કિસાન ચેટ", "किसान चैट", "Farmer Chat"),
                    subtitle = if (unreadChatCount > 0) {
                        mainVm.l3("$unreadChatCount નવા", "$unreadChatCount नए", "$unreadChatCount unread")
                    } else {
                        mainVm.l3("લાઇવ વાતચીત", "सीधी बात", "Direct 1:1")
                    },
                    badgeCount = unreadChatCount,
                    accent = Color(0xFF1B4332),
                    onClick = { onNavigate("chats") },
                    modifier = Modifier.weight(1f).testTag("home_quick_chats")
                )
                QuickDashboardPill(
                    emoji = "📰",
                    title = "SK News",
                    subtitle = mainVm.l3("ખેતી સમાચાર", "कृषि समाचार", "Agri Alerts"),
                    badgeCount = 0,
                    accent = Color(0xFF6A4C93),
                    onClick = { onNavigate("news") },
                    modifier = Modifier.weight(1f).testTag("home_quick_news")
                )
            }
        }

        item {
            SectionHeaderLabel("🔍 ${mainVm.tr("શું તપાસવું છે?")}", "${coreTiles.size}")
        }
        item {
            CompactPhotoTileGrid(items = coreTiles, onNavigate = onNavigate)
        }

        item {
            SectionHeaderLabel(mainVm.x("ui.pro"), "${proTiles.size}")
        }
        item {
            CompactPhotoTileGrid(items = proTiles, onNavigate = onNavigate)
        }

        item {
            SectionHeaderLabel(mainVm.x("ui.learn"), "${learnTiles.size}")
        }
        item {
            CompactPhotoTileGrid(items = learnTiles, onNavigate = onNavigate)
        }
    }
}

@Composable
private fun SectionHeaderLabel(title: String, countBadge: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = countBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun QuickDashboardPill(
    emoji: String,
    title: String,
    subtitle: String,
    badgeCount: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.13f),
        modifier = modifier
            .height(64.dp)
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge { Text(if (badgeCount > 99) "99+" else "$badgeCount") }
                    }
                }
            ) {
                Text(emoji, fontSize = 20.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactPhotoTileGrid(items: List<HomeTileItem>, onNavigate: (String) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 560.dp) 4 else 3
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        Surface(
                            onClick = { onNavigate(item.route) },
                            shape = RoundedCornerShape(16.dp),
                            color = item.bgColor.copy(alpha = 0.11f),
                            modifier = Modifier
                                .weight(1f)
                                .height(98.dp)
                                .border(
                                    width = 1.dp,
                                    color = item.bgColor.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("home_tile_${item.route.replace(":", "_")}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    WikiPhotoBox(
                                        query = item.photoQuery,
                                        fallbackEmoji = item.emoji,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(
                                                width = 1.dp,
                                                color = item.bgColor.copy(alpha = 0.40f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .offset(x = 4.dp, y = 4.dp)
                                            .size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = item.emoji, fontSize = 11.sp)
                                        }
                                    }
                                }
                                Text(
                                    text = item.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
