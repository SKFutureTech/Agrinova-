package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.payload.LocalizationHelper
import com.example.domain.calculators.FarmCalculators
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.KpiPill
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale

@Composable
fun LoanAndInsuranceScreen(
    mainVm: MainViewModel,
    onBack: (() -> Unit)? = null
) {
    var kccAmount by remember { mutableStateOf("100000") }
    var kccMonths by remember { mutableStateOf("12") }
    var kccRate by remember { mutableStateOf("7") }
    var kccRebate by remember { mutableStateOf("3") }

    var pmfbySum by remember { mutableStateOf("80000") }
    var pmfbyPct by remember { mutableStateOf("2") }

    var emiPrincipal by remember { mutableStateOf("250000") }
    var emiRate by remember { mutableStateOf("9.5") }
    var emiMonths by remember { mutableStateOf("36") }

    val kccRes = FarmCalculators.calculateKccLoan(
        amount = kccAmount.toDoubleOrNull() ?: 0.0,
        months = kccMonths.toDoubleOrNull() ?: 12.0,
        interestPct = kccRate.toDoubleOrNull() ?: 7.0,
        promptRebatePct = kccRebate.toDoubleOrNull() ?: 3.0
    )
    val pmfbyPremium = FarmCalculators.calculatePmfbyPremium(
        sumInsured = pmfbySum.toDoubleOrNull() ?: 0.0,
        ratePercent = pmfbyPct.toDoubleOrNull() ?: 2.0
    )
    val emiRes = FarmCalculators.calculateEmi(
        principal = emiPrincipal.toDoubleOrNull() ?: 0.0,
        annualRatePct = emiRate.toDoubleOrNull() ?: 9.5,
        months = emiMonths.toIntOrNull() ?: 36
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🏦 ${mainVm.l3("લોન અને વીમો", "लोन और बीमा", "Loan & Insurance")}",
                onBack = onBack
            )
        }

        item {
            SectionCard {
                Text("💳 Kisan Credit Card (KCC) Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = kccAmount, onValueChange = { kccAmount = it }, label = { Text("Loan ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f).testTag("kcc_amount_input"))
                    OutlinedTextField(value = kccMonths, onValueChange = { kccMonths = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = kccRate, onValueChange = { kccRate = it }, label = { Text("Bank %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = kccRebate, onValueChange = { kccRebate = it }, label = { Text("Rebate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("• ${mainVm.l3("સમયસર ચુકવણી વ્યાજ", "समय पर ब्याज", "Interest (Prompt)")}: ₹${LocalizationHelper.formatInr(kccRes.interestOnTime)}", fontWeight = FontWeight.Bold)
                Text("• ${mainVm.l3("કુલ ચૂકવવાનું", "कुल भुगतान", "Total Repay")}: ₹${LocalizationHelper.formatInr(kccRes.totalRepayOnTime)}")
                Text("• ${mainVm.l3("શાહુકાર (24%) કરતા બચત", "साहूकार (24%) से बचत", "Savings vs 24% Moneylender")}: ₹${LocalizationHelper.formatInr(kccRes.savingsVsMoneylender)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            SectionCard {
                Text("🛡️ PMFBY ${mainVm.l3("પાક વીમા પ્રીમિયમ", "फसल बीमा प्रीमियम", "Crop Insurance Premium")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pmfbySum, onValueChange = { pmfbySum = it }, label = { Text("Sum Insured ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pmfbyPct, onValueChange = { pmfbyPct = it }, label = { Text("Farmer % (2/1.5/5)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("${mainVm.l3("ખેડૂતનો વીમા હપ્તો", "किसान प्रीमियम", "Farmer Premium")}: ₹${LocalizationHelper.formatInr(pmfbyPremium)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            SectionCard {
                Text("🚜 ${mainVm.l3("સાધન / ટ્રેક્ટર EMI ગણતરી", "उपकरण / ट्रैक्टर EMI गणना", "Equipment Loan EMI")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = emiPrincipal, onValueChange = { emiPrincipal = it }, label = { Text("Amount ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = emiRate, onValueChange = { emiRate = it }, label = { Text("Rate %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = emiMonths, onValueChange = { emiMonths = it }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Monthly EMI: ₹${LocalizationHelper.formatInr(emiRes.monthlyEmi)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Total Interest: ₹${LocalizationHelper.formatInr(emiRes.totalInterest)} | Total: ₹${LocalizationHelper.formatInr(emiRes.totalPayable)}")
            }
        }
    }
}

@Composable
fun TankMixScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onBack: (() -> Unit)? = null
) {
    val meds by catalogVm.medicinesFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    var medA by remember(meds) { mutableStateOf(meds.firstOrNull()) }
    var medB by remember(meds) { mutableStateOf(meds.getOrNull(1) ?: meds.firstOrNull()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = "🧪 ${mainVm.x("t.tank")}", onBack = onBack)
        }
        item {
            SectionCard {
                AppDropdownSelector(
                    label = mainVm.l3("દવા ૧", "दवा 1", "Medicine A"),
                    items = meds,
                    selectedItem = medA,
                    itemLabel = { "${locHelper?.medicineDisplayName(it, uiState.language) ?: it.nameGu} (${it.nameEn})" },
                    onSelect = { medA = it },
                    testTag = "tank_mix_med_a"
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppDropdownSelector(
                    label = mainVm.l3("દવા ૨", "दवा 2", "Medicine B"),
                    items = meds,
                    selectedItem = medB,
                    itemLabel = { "${locHelper?.medicineDisplayName(it, uiState.language) ?: it.nameGu} (${it.nameEn})" },
                    onSelect = { medB = it },
                    testTag = "tank_mix_med_b"
                )
                Spacer(modifier = Modifier.height(14.dp))
                val a = medA
                val b = medB
                if (a != null && b != null) {
                    val res = FarmCalculators.checkTankMix(a, b)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (res.isCompatible) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (res.isCompatible) "✅ ${mainVm.l3("મિશ્રણ કરી શકાય (પહેલા જાર ટેસ્ટ કરો)", "मिला सकते हैं (पहले जार टेस्ट करें)", "Compatible (Do a Jar Test First)")}"
                                else "⛔ ${mainVm.l3("ભેગું ન કરવું!", "एक साथ न मिलाएं!", "Do NOT Mix Together!")}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            res.messageKey?.let { key ->
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(mainVm.x(key))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SprayAdvisorScreen(
    mainVm: MainViewModel,
    liveVm: LiveServicesViewModel,
    onBack: (() -> Unit)? = null
) {
    val advisory by liveVm.sprayAdvisory.collectAsStateWithLifecycle()
    val weatherLoading by liveVm.weatherLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (advisory == null) liveVm.loadWeather(false)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🌬️ ${mainVm.l3("48 કલાક છંટકાવ સલાહ", "48 घंटे छिड़काव सलाह", "48h Spray Window Advisor")}",
                onBack = onBack,
                trailing = {
                    OutlinedButton(onClick = { liveVm.loadWeather(true) }, enabled = !weatherLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh spray forecast")
                    }
                }
            )
        }
        val adv = advisory
        if (adv == null) {
            item {
                SectionCard {
                    Text(
                        if (weatherLoading) mainVm.l3("હવામાન લોડ થઈ રહ્યું છે...", "मौसम लोड हो रहा है...", "Fetching hourly forecast...")
                        else mainVm.l3("હવામાન લોડ કરવા રિફ્રેશ દબાવો", "मौसम लोड करने के लिए रिफ्रेश दबाएं", "Tap refresh to fetch hourly spray windows")
                    )
                }
            }
        } else {
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Text("⏰ ${mainVm.l3("શ્રેષ્ઠ છંટકાવ સમય", "सर्वोत्तम छिड़काव समय", "Best Consecutive Spray Windows")}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    if (adv.goodWindows.isEmpty()) {
                        Text(mainVm.l3("આગામી 48 કલાકમાં સતત 2+ કલાક ઉત્તમ વિન્ડો નથી.", "अगले 48 घंटों में 2+ घंटे की उत्तम विंडो नहीं है।", "No 2+ hour ideal spray block in the next 48 hours."))
                    } else {
                        adv.goodWindows.forEach { w ->
                            Text("🟢 ${w.startTimeIso.replace("T", " ")} → ${w.endTimeIso.takeLast(5)} (${w.durationHours}h)")
                        }
                    }
                }
            }
            items(adv.slots) { slot ->
                val (bg, badge) = when (slot.level) {
                    2 -> MaterialTheme.colorScheme.primaryContainer to "🟢 ${mainVm.l3("ઉત્તમ", "उत्तम", "Ideal")}"
                    1 -> MaterialTheme.colorScheme.secondaryContainer to "🟡 ${mainVm.l3("મધ્યમ", "ठीक", "Caution")}"
                    else -> MaterialTheme.colorScheme.errorContainer to "🔴 ${mainVm.l3("ટાળો", "टालें", "Avoid")}"
                }
                Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slot.timeIso.replace("T", " "), fontWeight = FontWeight.Bold)
                            Text("🌬️ ${slot.windKmh.toInt()} km/h | 🌡️ ${slot.tempC.toInt()}°C | 🌧️ ${slot.maxNext4hRainProb}%", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(badge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun GpsFieldAreaScreen(
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val points by farmVm.polygonPoints.collectAsStateWithLifecycle()
    val measurement by farmVm.polygonMeasurement.collectAsStateWithLifecycle()
    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    fun captureCurrentCorner() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) return
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    farmVm.addPolygonPoint(loc.latitude, loc.longitude, loc.accuracy.toInt())
                } else {
                    mainVm.showToast(mainVm.l3("GPS સિગ્નલ મળ્યું નથી. બહાર ખુલ્લામાં પ્રયાસ કરો.", "GPS सिग्नल नहीं मिला। बाहर प्रयास करें।", "No GPS fix yet. Try outdoors."))
                }
            }
            .addOnFailureListener {
                mainVm.showToast("GPS error: ${it.localizedMessage}")
            }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) captureCurrentCorner()
        else mainVm.showToast(mainVm.l3("લોકેશન પરવાનગી જરૂરી છે", "लोकेशन अनुमति आवश्यक है", "Location permission is required"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = "📐 ${mainVm.l3("ખેતર માપણી (GPS)", "खेत नाप (GPS)", "GPS Polygon Field Area")}", onBack = onBack)
        }
        item {
            SectionCard {
                Text(
                    text = mainVm.l3(
                        "ખેતરના દરેક ખૂણે ઊભા રહી 'ખૂણો ઉમેરો' દબાવો (ઓછામાં ઓછા 3 ખૂણા).",
                        "खेत के हर कोने पर खड़े होकर 'कोना जोड़ें' दबाएं (कम से कम 3 कोने)।",
                        "Stand at each corner of your field and tap Add Corner (at least 3 corners)."
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (granted) captureCurrentCorner() else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("gps_add_corner_button")
                    ) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("ખૂણો ઉમેરો", "कोना जोड़ें", "Add Corner (${points.size})"))
                    }
                    OutlinedButton(
                        onClick = { farmVm.undoPolygonPoint() },
                        enabled = points.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo corner")
                    }
                    OutlinedButton(
                        onClick = { farmVm.clearPolygonPoints() },
                        enabled = points.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear corners")
                    }
                }
            }
        }

        item {
            SectionCard {
                val primary = MaterialTheme.colorScheme.primary
                val fillCol = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (measurement.projectedPoints.isEmpty()) {
                        Text(mainVm.l3("ખૂણા અહીં નકશામાં દેખાશે", "कोने यहाँ नक्शे में दिखेंगे", "Corners plot will render here"))
                    } else {
                        Canvas(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                            val pts = measurement.projectedPoints
                            val minX = pts.minOf { it.first }.toFloat()
                            val maxX = pts.maxOf { it.first }.toFloat()
                            val minY = pts.minOf { it.second }.toFloat()
                            val maxY = pts.maxOf { it.second }.toFloat()
                            val spanX = (maxX - minX).coerceAtLeast(1f)
                            val spanY = (maxY - minY).coerceAtLeast(1f)
                            val mapped = pts.map { (x, y) ->
                                val px = ((x.toFloat() - minX) / spanX) * size.width
                                val py = size.height - ((y.toFloat() - minY) / spanY) * size.height
                                Offset(px, py)
                            }
                            if (mapped.size >= 3) {
                                val path = Path().apply {
                                    moveTo(mapped[0].x, mapped[0].y)
                                    mapped.drop(1).forEach { lineTo(it.x, it.y) }
                                    close()
                                }
                                drawPath(path, color = fillCol)
                                drawPath(path, color = primary, style = Stroke(width = 5f))
                            }
                            mapped.forEach { pt ->
                                drawCircle(color = primary, radius = 9f, center = pt)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiPill(mainVm.tr("વીઘા"), String.format(Locale.US, "%.2f", measurement.bigha), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                    KpiPill("Acres", String.format(Locale.US, "%.2f", measurement.acres), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                    KpiPill("Guntha", String.format(Locale.US, "%.1f", measurement.guntha), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Perimeter: ${measurement.perimeterMeters.toInt()} m | Area: ${LocalizationHelper.formatInr(measurement.areaSqMeters)} m²")
                if (measurement.bigha > 0.01) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            farmVm.saveMeasuredBighaToProfile(String.format(Locale.US, "%.2f", measurement.bigha).toDouble())
                            mainVm.showToast(mainVm.l3("વીઘા પ્રોફાઇલમાં સાચવ્યા!", "बीघा प्रोफाइल में सेव हुए!", "Saved measured bigha to your profile!"))
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("💾 ${mainVm.l3("પ્રોફાઇલમાં વીઘા સાચવો", "प्रोफाइल में बीघा सेव करें", "Save Bigha to Profile")}")
                    }
                }
            }
        }
    }
}
