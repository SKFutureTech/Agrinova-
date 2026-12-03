package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.data.remote.WeatherLoadResult
import com.example.domain.calculators.FarmCalculators
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.Locale
import kotlin.math.roundToInt

private enum class CalcTab(val labelGu: String, val labelHi: String, val labelEn: String) {
    FERT("ખાતર NPK", "खाद NPK", "NPK Fert"),
    PLANNER("ઇનપુટ પ્લાનર", "इनपुट प्लानर", "Input Plan"),
    SPRAY("સ્પ્રે ડોઝ", "स्प्रे डोज", "Spray Dose"),
    RISK("રોગ જોખમ", "रोग जोखिम", "Disease Risk"),
    PROFIT("નફો & ROI", "मुनाफा & ROI", "Profit & ROI"),
    TRACTOR("ટ્રેક્ટર ખર્ચ", "ट्रैक्टर खर्च", "Tractor Cost"),
    IRRIGATION("સિંચાઈ પંપ", "सिंचाई पंप", "Irrigation"),
    SEED("બીજ દર", "बीज दर", "Seed Rate"),
    SOIL("માટી ટેસ્ટ", "मिट्टी जांच", "Soil Test"),
    HARVEST("લણણી સલામતી", "कटाई सुरक्षा", "Harvest Wait"),
    CONVERT("યુનિટ કન્વર્ટર", "यूनिट कन्वर्टर", "Units")
}

@Composable
fun CalculatorsScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    liveVm: LiveServicesViewModel,
    initialSection: String = "fert",
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val initialTab = remember(initialSection) {
        when (initialSection) {
            "planner" -> CalcTab.PLANNER
            "spray" -> CalcTab.SPRAY
            "risk" -> CalcTab.RISK
            "profit" -> CalcTab.PROFIT
            "tractor" -> CalcTab.TRACTOR
            "irrigation" -> CalcTab.IRRIGATION
            "seed" -> CalcTab.SEED
            "soil" -> CalcTab.SOIL
            "harvest" -> CalcTab.HARVEST
            "convert" -> CalcTab.CONVERT
            else -> CalcTab.FERT
        }
    }
    var selectedTab by remember(initialSection) { mutableStateOf(initialTab) }

    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val meds by catalogVm.medicinesFlow.collectAsStateWithLifecycle()
    val weatherState by liveVm.weatherState.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val npkMap = uiState.payload?.fertNpk.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🧰 ${mainVm.tr("ખેતી સાધનો")} — Calculators",
                onBack = onBack
            )
        }

        // Quick navigation buttons for standalone pro field tools
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onNavigate("spray_advisor") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("calc_open_spray_advisor")
                ) { Text("🌬️ ${mainVm.l3("48h છંટકાવ", "48h छिड़काव", "48h Spray")}") }
                OutlinedButton(
                    onClick = { onNavigate("gps_area") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("calc_open_gps_area")
                ) { Text("📐 ${mainVm.l3("GPS માપણી", "GPS नाप", "GPS Area")}") }
                OutlinedButton(
                    onClick = { onNavigate("tank_mix") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("calc_open_tank_mix")
                ) { Text("🧪 ${mainVm.l3("ટાંકી મિશ્રણ", "टैंक मिक्स", "Tank Mix")}") }
                OutlinedButton(
                    onClick = { onNavigate("loan_insurance") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("calc_open_loan")
                ) { Text("🏦 ${mainVm.l3("લોન / વીમો", "लोन / बीमा", "KCC & PMFBY")}") }
            }
        }

        // Calculator selector chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalcTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(mainVm.l3(tab.labelGu, tab.labelHi, tab.labelEn)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("calc_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        item {
            when (selectedTab) {
                CalcTab.FERT -> NpkFertilizerCard(uiState, mainVm, npkMap)
                CalcTab.PLANNER -> InputPlannerCard(uiState, mainVm, crops, npkMap, locHelper)
                CalcTab.SPRAY -> SprayDoseCard(uiState, mainVm, meds, locHelper)
                CalcTab.RISK -> DiseaseRiskCard(mainVm, weatherState, liveVm)
                CalcTab.PROFIT -> ProfitRoiCard(uiState, mainVm)
                CalcTab.TRACTOR -> TractorCostCard(uiState, mainVm)
                CalcTab.IRRIGATION -> IrrigationPumpCard(uiState, mainVm)
                CalcTab.SEED -> SeedRateCard(uiState, mainVm)
                CalcTab.SOIL -> SoilTestAdvisorCard(mainVm)
                CalcTab.HARVEST -> HarvestSafetyCard(uiState, mainVm, meds, locHelper)
                CalcTab.CONVERT -> UnitConverterCard(mainVm)
            }
        }
    }
}

@Composable
private fun NpkFertilizerCard(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    npkMap: Map<String, List<Int>>
) {
    val cropKeys = remember(npkMap) { npkMap.keys.toList() }
    var selectedKey by remember(cropKeys) { mutableStateOf(cropKeys.firstOrNull().orEmpty()) }
    var acresText by remember(uiState.profile.acres) {
        mutableStateOf(String.format(Locale.US, "%.1f", uiState.profile.acres))
    }
    val acres = acresText.toDoubleOrNull() ?: 1.0
    val npk = npkMap[selectedKey] ?: listOf(40, 20, 20)
    val res = FarmCalculators.calculateFertilizer(npk, acres)

    SectionCard {
        Text("🧪 ${mainVm.l3("ખાતર NPK ગણતરી", "खाद NPK गणना", "NPK Fertilizer Calculator")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        if (cropKeys.isNotEmpty()) {
            AppDropdownSelector(
                label = mainVm.l3("પાક પસંદ કરો", "फसल चुनें", "Select Crop"),
                items = cropKeys,
                selectedItem = selectedKey,
                itemLabel = { mainVm.tr(it) },
                onSelect = { selectedKey = it },
                testTag = "calc_npk_crop"
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = acresText,
            onValueChange = { acresText = it },
            label = { Text(mainVm.l3("જમીન (એકર)", "जमीन (एकड़)", "Area (Acres)")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("calc_npk_acres")
        )
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            Text("N: ${res.nKg.roundToInt()} kg | P: ${res.pKg.roundToInt()} kg | K: ${res.kKg.roundToInt()} kg", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(6.dp))
            Text("• ${mainVm.l3("યુરિયા", "यूरिया", "Urea")}: ${res.ureaKg.roundToInt()} kg")
            Text("• DAP: ${res.dapKg.roundToInt()} kg")
            Text("• MOP (${mainVm.l3("પોટાશ", "पोटाश", "Potash")}): ${res.mopKg.roundToInt()} kg")
        }
    }
}

@Composable
private fun InputPlannerCard(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    crops: List<com.example.data.model.CropInfo>,
    npkMap: Map<String, List<Int>>,
    locHelper: LocalizationHelper?
) {
    var selectedCrop by remember(crops) { mutableStateOf(crops.firstOrNull()) }
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    val bigha = bighaText.toDoubleOrNull() ?: 1.0
    val npk = selectedCrop?.let { npkMap[it.nameEn] ?: npkMap[it.nameGu] }
    val plan = selectedCrop?.let {
        FarmCalculators.calculateInputPlan(it.seed.rate, bigha, npk)
    }

    SectionCard {
        Text("🧮 ${mainVm.x("t.plan")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        AppDropdownSelector(
            label = mainVm.l3("પાક", "फसल", "Crop"),
            items = crops,
            selectedItem = selectedCrop,
            itemLabel = { c -> "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})" },
            onSelect = { selectedCrop = it },
            testTag = "calc_planner_crop"
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = bighaText,
            onValueChange = { bighaText = it },
            label = { Text(mainVm.tr("વીઘા")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("calc_planner_bigha")
        )
        if (plan != null) {
            Spacer(modifier = Modifier.height(12.dp))
            ResultSurface {
                Text("${plan.bigha} ${mainVm.tr("વીઘા")} ≈ ${String.format(Locale.US, "%.2f", plan.acres)} acres", fontWeight = FontWeight.Bold)
                Text("🌱 ${mainVm.l3("અંદાજિત બીજ", "अनुमानित बीज", "Estimated Seed")}: ${mainVm.tr(plan.seedQuantityText)}")
                if (plan.hasNpk) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("• Urea: ${plan.ureaKg.roundToInt()} kg | DAP: ${plan.dapKg.roundToInt()} kg | MOP: ${plan.mopKg.roundToInt()} kg")
                } else {
                    Text(mainVm.l3("પાક માર્ગદર્શિકા મુજબ સેન્દ્રિય / NPK આપો", "फसल मार्गदर्शन अनुसार खाद दें", "Follow crop guide fertilizer schedule"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SprayDoseCard(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    meds: List<com.example.data.model.MedicineInfo>,
    locHelper: LocalizationHelper?
) {
    var selectedMed by remember(meds) { mutableStateOf(meds.firstOrNull()) }
    var tankLitresText by remember { mutableStateOf("15") }
    var tankCountText by remember { mutableStateOf("4") }
    val res = selectedMed?.let {
        FarmCalculators.calculateSprayDose(
            med = it,
            tankLitres = tankLitresText.toDoubleOrNull() ?: 15.0,
            tankCount = tankCountText.toIntOrNull() ?: 1
        )
    }

    SectionCard {
        Text("🧴 ${mainVm.l3("સ્પ્રે ટાંકી ડોઝ ગણતરી", "स्प्रे टैंक डोज गणना", "Spray Tank Dosage Calculator")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        AppDropdownSelector(
            label = mainVm.l3("દવા પસંદ કરો", "दवा चुनें", "Select Medicine"),
            items = meds,
            selectedItem = selectedMed,
            itemLabel = { m -> "${locHelper?.medicineDisplayName(m, uiState.language) ?: m.nameGu} (${m.dosage})" },
            onSelect = { selectedMed = it },
            testTag = "calc_spray_med"
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = tankLitresText,
                onValueChange = { tankLitresText = it },
                label = { Text(mainVm.l3("પંપ લિટર", "पंप लीटर", "Tank (L)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = tankCountText,
                onValueChange = { tankCountText = it },
                label = { Text(mainVm.l3("ટાંકી સંખ્યા", "टंकी संख्या", "No. of Tanks")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        if (res != null) {
            Spacer(modifier = Modifier.height(12.dp))
            ResultSurface {
                Text("${res.medicineName} (${res.dosageLabel})", fontWeight = FontWeight.Bold)
                if (res.perTankAmount != null && res.totalAmount != null) {
                    Text("• ${mainVm.l3("૧ ટાંકીમાં", "1 टंकी में", "Per Tank")}: ${String.format(Locale.US, "%.1f", res.perTankAmount)} ${res.unit}")
                    Text("• ${mainVm.l3("કુલ દવા", "कुल दवा", "Total Required")}: ${String.format(Locale.US, "%.1f", res.totalAmount)} ${res.unit}")
                } else {
                    Text("• ${mainVm.l3("માપ", "मात्रा", "Label Rate")}: ${res.dosageLabel}")
                }
                Text("🦺 ${mainVm.tr(res.safety)} • ⏳ Wait: ${res.waitDays} days", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DiseaseRiskCard(
    mainVm: MainViewModel,
    weatherState: WeatherLoadResult?,
    liveVm: LiveServicesViewModel
) {
    var tempText by remember { mutableStateOf("27") }
    var humText by remember { mutableStateOf("78") }
    var rainText by remember { mutableStateOf("10") }

    val res = FarmCalculators.calculateDiseaseRisk(
        tempC = tempText.toDoubleOrNull() ?: 25.0,
        humidityPct = humText.toDoubleOrNull() ?: 60.0,
        rain3dMm = rainText.toDoubleOrNull() ?: 0.0
    )

    SectionCard {
        Text("⚠️ ${mainVm.l3("રોગ જોખમ આગાહી (0–7)", "रोग जोखिम स्कोर (0–7)", "Disease Risk Predictor (0–7)")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val ws = weatherState
                if (ws is WeatherLoadResult.Success) {
                    tempText = ws.forecast.currentTempC.roundToInt().toString()
                    humText = ws.forecast.relativeHumidity.toString()
                    val rain3d = ws.forecast.dailyPrecipSum.take(3).sum()
                    rainText = String.format(Locale.US, "%.1f", rain3d)
                } else {
                    liveVm.loadWeather(false)
                    mainVm.showToast(mainVm.l3("લાઇવ હવામાન લોડ થઈ રહ્યું છે...", "लाइव मौसम लोड हो रहा है...", "Loading live weather..."))
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("calc_risk_fill_weather")
        ) {
            Text("🌦️ ${mainVm.l3("લાઇવ હવામાનમાંથી ભરો", "लाइव मौसम से भरें", "Auto-Fill from Live Weather")}")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = tempText, onValueChange = { tempText = it }, label = { Text("°C") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = humText, onValueChange = { humText = it }, label = { Text("RH %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = rainText, onValueChange = { rainText = it }, label = { Text("Rain mm") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        val levelLabel = when (res.levelIndex) {
            2 -> "🔴 ${mainVm.l3("ઊંચું જોખમ", "उच्च जोखिम", "High Risk")}"
            1 -> "🟠 ${mainVm.l3("મધ્યમ જોખમ", "मध्यम जोखिम", "Moderate Risk")}"
            else -> "🟢 ${mainVm.l3("ઓછું જોખમ", "कम जोखिम", "Low Risk")}"
        }
        ResultSurface {
            Text("$levelLabel — Score ${res.score}/7", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            res.reasonKeys.forEach { Text("• ${mainVm.tr(it)}") }
            if (res.reasonKeys.isEmpty()) {
                Text("• ${mainVm.l3("હવામાન સામાન્ય છે", "मौसम सामान्य है", "Weather conditions are favourable")}")
            }
        }
    }
}

@Composable
private fun ProfitRoiCard(uiState: MainAppUiState, mainVm: MainViewModel) {
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    var yieldKgText by remember { mutableStateOf("450") }
    var priceQText by remember { mutableStateOf("7000") }
    var costBighaText by remember { mutableStateOf("12000") }

    val res = FarmCalculators.calculateProfit(
        bigha = bighaText.toDoubleOrNull() ?: 1.0,
        yieldKgPerBigha = yieldKgText.toDoubleOrNull() ?: 0.0,
        pricePerQuintal = priceQText.toDoubleOrNull() ?: 0.0,
        costPerBigha = costBighaText.toDoubleOrNull() ?: 0.0
    )

    SectionCard {
        Text("💹 ${mainVm.l3("પાક નફો, ROI અને બ્રેક-ઈવન", "फसल मुनाफा, ROI और ब्रेक-ईवन", "Crop Profit, ROI & Break-Even")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bighaText, onValueChange = { bighaText = it }, label = { Text(mainVm.tr("વીઘા")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = yieldKgText, onValueChange = { yieldKgText = it }, label = { Text(mainVm.l3("ઉતારો (kg/વીઘા)", "उपज (kg/बीघा)", "Yield kg/bigha")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = priceQText, onValueChange = { priceQText = it }, label = { Text("₹ / Quintal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = costBighaText, onValueChange = { costBighaText = it }, label = { Text(mainVm.l3("ખર્ચ / વીઘા ₹", "खर्च / बीघा ₹", "Cost / Bigha ₹")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            Text("${mainVm.l3("કુલ ઉત્પાદન", "कुल उत्पादन", "Total Yield")}: ${res.totalYieldKg.roundToInt()} kg (${String.format(Locale.US, "%.1f", res.totalYieldQuintal)} qtl)")
            Text("${mainVm.l3("કુલ આવક", "कुल आय", "Gross Revenue")}: ₹${LocalizationHelper.formatInr(res.revenue)}")
            Text("${mainVm.l3("કુલ ખર્ચ", "कुल खर्च", "Total Cost")}: ₹${LocalizationHelper.formatInr(res.totalCost)}")
            Text(
                text = "${mainVm.l3("ચોખ્ખો નફો", "शुद्ध मुनाफा", "Net Profit")}: ₹${LocalizationHelper.formatInr(res.netProfit)} (${String.format(Locale.US, "%.1f", res.roiPercent)}% ROI)",
                fontWeight = FontWeight.Bold,
                color = if (res.netProfit >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text("Break-Even: ₹${LocalizationHelper.formatInr(res.breakEvenPerQuintal)} / qtl", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TractorCostCard(uiState: MainAppUiState, mainVm: MainViewModel) {
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    var hoursText by remember { mutableStateOf("4") }
    var rentText by remember { mutableStateOf("800") }
    var dieselHrText by remember { mutableStateOf("3.5") }
    var dieselPriceText by remember { mutableStateOf("92") }
    var labourText by remember { mutableStateOf("0") }

    val res = FarmCalculators.calculateTractorCost(
        bigha = bighaText.toDoubleOrNull() ?: 0.0,
        hours = hoursText.toDoubleOrNull() ?: 0.0,
        rentPerHour = rentText.toDoubleOrNull() ?: 0.0,
        dieselLitresPerHour = dieselHrText.toDoubleOrNull() ?: 0.0,
        dieselPricePerLitre = dieselPriceText.toDoubleOrNull() ?: 0.0,
        labourCost = labourText.toDoubleOrNull() ?: 0.0
    )

    SectionCard {
        Text("🚜 ${mainVm.l3("ટ્રેક્ટર અને ડીઝલ ખર્ચ", "ट्रैक्टर और डीजल खर्च", "Tractor & Diesel Cost")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = hoursText, onValueChange = { hoursText = it }, label = { Text(mainVm.l3("કલાક", "घंटे", "Hours")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = rentText, onValueChange = { rentText = it }, label = { Text("₹/hr Rent") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = bighaText, onValueChange = { bighaText = it }, label = { Text(mainVm.tr("વીઘા")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dieselHrText, onValueChange = { dieselHrText = it }, label = { Text("Diesel L/hr") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = dieselPriceText, onValueChange = { dieselPriceText = it }, label = { Text("₹/L") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = labourText, onValueChange = { labourText = it }, label = { Text("Driver ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            Text("${mainVm.l3("કુલ ખર્ચ", "कुल खर्च", "Total Cost")}: ₹${LocalizationHelper.formatInr(res.totalCost)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Diesel: ${String.format(Locale.US, "%.1f", res.dieselLitres)} L (₹${LocalizationHelper.formatInr(res.dieselCost)})")
            Text("Per Hour: ₹${LocalizationHelper.formatInr(res.perHourCost)} ${res.perBighaCost?.let { "| Per Bigha: ₹${LocalizationHelper.formatInr(it)}" }.orEmpty()}")
        }
    }
}

@Composable
private fun IrrigationPumpCard(uiState: MainAppUiState, mainVm: MainViewModel) {
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    var depthText by remember { mutableStateOf("5") }
    var pumpText by remember { mutableStateOf("350") }
    var methodIndex by remember { mutableIntStateOf(0) } // 0 Flood 1.0, 1 Sprinkler 0.7, 2 Drip 0.5
    val factors = listOf(1.0, 0.7, 0.5)
    val res = FarmCalculators.calculateIrrigation(
        bigha = bighaText.toDoubleOrNull() ?: 1.0,
        depthCm = depthText.toDoubleOrNull() ?: 5.0,
        pumpLitresPerMin = pumpText.toDoubleOrNull() ?: 350.0,
        methodFactor = factors[methodIndex]
    )

    SectionCard {
        Text("💧 ${mainVm.l3("સિંચાઈ અને પંપ કલાક", "सिंचाई और पंप घंटे", "Irrigation & Pump Hours")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                mainVm.l3("પાટલા", "खुला पानी", "Flood"),
                mainVm.l3("ફુવારા", "स्प्रिंकलर", "Sprinkler"),
                mainVm.l3("ટપક", "ड्रिप", "Drip")
            ).forEachIndexed { idx, lbl ->
                FilterChip(
                    selected = methodIndex == idx,
                    onClick = { methodIndex = idx },
                    label = { Text(lbl) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bighaText, onValueChange = { bighaText = it }, label = { Text(mainVm.tr("વીઘા")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = depthText, onValueChange = { depthText = it }, label = { Text("Depth cm") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = pumpText, onValueChange = { pumpText = it }, label = { Text("Pump L/min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            Text("⏱️ ${mainVm.l3("પંપ ચલાવવો પડશે", "पंप चलाना होगा", "Pump Runtime")}: ${String.format(Locale.US, "%.1f", res.pumpHours)} hrs", fontWeight = FontWeight.Bold)
            Text("💧 ${LocalizationHelper.formatInr(res.totalLitres)} Litres (${String.format(Locale.US, "%.1f", res.cubicMeters)} m³)")
            if (res.waterSavedPercent > 0) {
                Text("🌱 ${mainVm.l3("પાણીની બચત", "पानी की बचत", "Water Saved")}: ${res.waterSavedPercent}%")
            }
        }
    }
}

@Composable
private fun SeedRateCard(uiState: MainAppUiState, mainVm: MainViewModel) {
    var selected by remember { mutableStateOf(AppCatalogConstants.SEED_RATES.first()) }
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    val bigha = bighaText.toDoubleOrNull() ?: 1.0
    val acres = bigha * 0.4
    val totalKg = selected.kgPerAcre * acres

    SectionCard {
        Text("🌰 ${mainVm.l3("બીજ દર ગણતરી", "बीज दर गणना", "Seed Rate Calculator")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        AppDropdownSelector(
            label = mainVm.l3("પાક", "फसल", "Crop"),
            items = AppCatalogConstants.SEED_RATES,
            selectedItem = selected,
            itemLabel = { "${it.label(uiState.language)} (${it.kgPerAcre} kg/acre)" },
            onSelect = { selected = it }
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = bighaText, onValueChange = { bighaText = it }, label = { Text(mainVm.tr("વીઘા")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            Text("🌱 ${selected.label(uiState.language)}", fontWeight = FontWeight.Bold)
            Text("${mainVm.l3("જરૂરી બીજ", "आवश्यक बीज", "Seed Required")}: ${String.format(Locale.US, "%.1f", totalKg)} kg (${String.format(Locale.US, "%.2f", acres)} acres)")
        }
    }
}

@Composable
private fun SoilTestAdvisorCard(mainVm: MainViewModel) {
    var phText by remember { mutableStateOf("7.2") }
    var ecText by remember { mutableStateOf("0.6") }
    var ocText by remember { mutableStateOf("0.55") }

    val ph = phText.toDoubleOrNull() ?: 7.0
    val ec = ecText.toDoubleOrNull() ?: 0.5
    val oc = ocText.toDoubleOrNull() ?: 0.5

    SectionCard {
        Text("🏜️ ${mainVm.l3("માટી પરીક્ષણ સલાહકાર", "मिट्टी जांच सलाहकार", "Soil Health Card Advisor")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = phText, onValueChange = { phText = it }, label = { Text("Soil pH") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = ecText, onValueChange = { ecText = it }, label = { Text("EC dS/m") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = ocText, onValueChange = { ocText = it }, label = { Text("OC %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            val phAdvice = when {
                ph < 6.0 -> mainVm.l3("જમીન એસિડિક છે: ચૂનો (Lime) આપો.", "मिट्टी अम्लीय है: चूना डालें।", "Acidic soil (<6.0): Apply agricultural lime.")
                ph > 8.2 -> mainVm.l3("જમીન ક્ષારીય છે: જીપ્સમ + છાણિયું ખાતર આપો.", "मिट्टी क्षारीय है: जिप्सम + गोबर की खाद दें।", "Alkaline soil (>8.2): Apply gypsum & FYM.")
                else -> mainVm.l3("pH ઉત્તમ (6.5–8.0) છે.", "pH उत्तम (6.5–8.0) है।", "pH is optimal (6.5–8.0).")
            }
            val ecAdvice = if (ec > 1.5) mainVm.l3("ક્ષાર (EC) વધારે છે: નિતાર અને લીલો પડવાશ કરો.", "लवणता (EC) अधिक है: जल निकास और हरी खाद करें।", "High salinity (>1.5): Improve drainage & green manure.") else mainVm.l3("EC સામાન્ય છે.", "EC सामान्य है।", "Salinity (EC) is normal.")
            val ocAdvice = if (oc < 0.5) mainVm.l3("ઓર્ગેનિક કાર્બન ઓછું છે: વર્મીકમ્પોસ્ટ / જીવામૃત વધારો.", "ऑर्गेनिक कार्बन कम है: वर्मीकम्पोस्ट बढ़ाएं।", "Low organic carbon (<0.5%): Add compost/vermicompost.") else mainVm.l3("સેન્દ્રિય કાર્બન સારું છે.", "जैविक कार्बन अच्छा है।", "Organic carbon is good.")
            Text("• $phAdvice")
            Text("• $ecAdvice")
            Text("• $ocAdvice")
        }
    }
}

@Composable
private fun HarvestSafetyCard(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    meds: List<com.example.data.model.MedicineInfo>,
    locHelper: LocalizationHelper?
) {
    var selectedMed by remember(meds) { mutableStateOf(meds.firstOrNull()) }
    var daysSinceSpray by remember { mutableStateOf("5") }
    val wait = selectedMed?.waitDays ?: 0
    val days = daysSinceSpray.toIntOrNull() ?: 0
    val remaining = (wait - days).coerceAtLeast(0)

    SectionCard {
        Text("⏳ ${mainVm.l3("લણણી સલામતી દિવસ", "कटाई सुरक्षा दिन", "Pre-Harvest Safety Check")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        AppDropdownSelector(
            label = mainVm.l3("છેલ્લે છાંટેલી દવા", "अंतिम छिड़काव की दवा", "Last Sprayed Medicine"),
            items = meds,
            selectedItem = selectedMed,
            itemLabel = { "${locHelper?.medicineDisplayName(it, uiState.language) ?: it.nameGu} (Wait ${it.waitDays}d)" },
            onSelect = { selectedMed = it }
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = daysSinceSpray, onValueChange = { daysSinceSpray = it }, label = { Text(mainVm.l3("છંટકાવ પછીના દિવસો", "छिड़काव के बाद के दिन", "Days Since Spray")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(12.dp))
        ResultSurface {
            if (remaining == 0) {
                Text("✅ ${mainVm.l3("લણણી માટે સલામત છે!", "कटाई के लिए सुरक्षित है!", "Safe to harvest today!")}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            } else {
                Text("⛔ ${mainVm.l3("હજી $remaining દિવસ રાહ જુઓ", "अभी $remaining दिन और रुकें", "Wait $remaining more days before harvest")}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun UnitConverterCard(mainVm: MainViewModel) {
    var bighaInput by remember { mutableStateOf("1") }
    var quintalPriceInput by remember { mutableStateOf("6500") }
    val b = bighaInput.toDoubleOrNull() ?: 0.0
    val sqM = b * 1618.74
    val acres = sqM / 4046.86
    val guntha = sqM / 101.17
    val ha = sqM / 10000.0
    val qPrice = quintalPriceInput.toDoubleOrNull() ?: 0.0

    SectionCard {
        Text("📏 ${mainVm.l3("જમીન અને વજન કન્વર્ટર", "जमीन और वजन कन्वर्टर", "Land & Price Unit Converter")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = bighaInput, onValueChange = { bighaInput = it }, label = { Text("${mainVm.tr("વીઘા")} (1 Bigha = 1618.74 m²)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        ResultSurface {
            Text("Acres: ${String.format(Locale.US, "%.2f", acres)} | Guntha: ${String.format(Locale.US, "%.1f", guntha)}")
            Text("Hectares: ${String.format(Locale.US, "%.3f", ha)} | Sq.Meters: ${LocalizationHelper.formatInr(sqM)}")
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(value = quintalPriceInput, onValueChange = { quintalPriceInput = it }, label = { Text("₹ / Quintal (100 kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        ResultSurface {
            Text("20 kg (${mainVm.l3("મણ", "मन", "Maund")}): ₹${LocalizationHelper.formatInr(FarmCalculators.per20KgFromQuintal(qPrice))}")
            Text("1 kg: ₹${String.format(Locale.US, "%.2f", FarmCalculators.perKgFromQuintal(qPrice))}")
        }
    }
}

@Composable
private fun ResultSurface(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            content()
        }
    }
}
