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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.domain.calculators.FarmCalculators
import com.example.notifications.FarmReminderWorker
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.KpiPill
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun daysBetweenIso(startIso: String, endIso: String): Int {
    return runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d1 = sdf.parse(startIso)?.time ?: return 0
        val d2 = sdf.parse(endIso)?.time ?: return 0
        ((d2 - d1) / 86_400_000L).toInt()
    }.getOrDefault(0)
}

@Composable
fun CropTrackerScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    farmVm: FarmToolsViewModel,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val tracked by farmVm.trackerEntries.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()

    var selectedCrop by remember(crops) { mutableStateOf(crops.firstOrNull()) }
    var sowingIso by remember { mutableStateOf(farmVm.todayIso()) }
    var bighaText by remember(uiState.profile.bigha) { mutableStateOf(uiState.profile.bigha.toString()) }
    val today = farmVm.todayIso()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = "🌾 ${mainVm.tr("મારો પાક ટ્રેકર")}", onBack = onBack)
        }
        item {
            SectionCard {
                AppDropdownSelector(
                    label = mainVm.l3("પાક પસંદ કરો", "फसल चुनें", "Select Crop"),
                    items = crops,
                    selectedItem = selectedCrop,
                    itemLabel = { c -> "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})" },
                    onSelect = { selectedCrop = it },
                    testTag = "tracker_crop_dropdown"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sowingIso,
                        onValueChange = { sowingIso = it },
                        label = { Text(mainVm.l3("વાવણી તારીખ", "बुवाई तारीख", "Sowing (YYYY-MM-DD)")) },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = bighaText,
                        onValueChange = { bighaText = it },
                        label = { Text(mainVm.tr("વીઘા")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val c = selectedCrop ?: return@Button
                        val b = bighaText.toDoubleOrNull() ?: 1.0
                        farmVm.addTrackedCrop(c, sowingIso, b)
                        mainVm.showToast("🌱 ${mainVm.tr("પાક ઉમેર્યો")} + ⏰ Harvest reminder set")
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("tracker_add_button")
                ) {
                    Text("➕ ${mainVm.tr("ટ્રેકરમાં ઉમેરો")}")
                }
            }
        }

        if (tracked.isEmpty()) {
            item {
                SectionCard {
                    Text(mainVm.tr("હજી કોઈ પાક ટ્રેક કર્યો નથી"))
                }
            }
        }

        items(tracked, key = { it.id }) { item ->
            val crop = crops.firstOrNull { it.nameEn == item.cropNameEn }
            val name = crop?.let { locHelper?.cropDisplayName(it, uiState.language) } ?: item.cropNameEn
            val days = daysBetweenIso(item.sowingDateIso, today).coerceAtLeast(0)
            val range = FarmCalculators.parseHarvestDays(crop?.seed?.harvest)
            val totalDays = range?.first?.coerceAtLeast(1) ?: 100
            val progress = (days.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
            val estHarvest = FarmReminderWorker.addDaysIso(item.sowingDateIso, totalDays)

            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🌱 $name (${item.bigha} ${mainVm.tr("વીઘા")})", fontWeight = FontWeight.Bold)
                        Text("${mainVm.l3("વાવણી", "बुवाई", "Sown")}: ${item.sowingDateIso} • Day $days / ~$totalDays", style = MaterialTheme.typography.bodySmall)
                        Text("🌾 ${mainVm.l3("અંદાજિત લણણી", "अनुमानित कटाई", "Est. Harvest")}: $estHarvest", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { farmVm.deleteTrackedCrop(item.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove tracked crop")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
                if (crop != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = { onNavigate("full_guide:${crop.nameEn}") }) {
                        Text("📚 ${mainVm.l3("પાક માર્ગદર્શિકા", "फसल गाइड", "Open Guide")}")
                    }
                }
            }
        }
    }
}

@Composable
fun TodayTasksAndCalendarScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    farmVm: FarmToolsViewModel,
    autoCalendarMode: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val tasks by farmVm.farmTasks.collectAsStateWithLifecycle()
    val tracked by farmVm.trackerEntries.collectAsStateWithLifecycle()
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val todayDoneKeys by farmVm.todayDoneKeys.collectAsStateWithLifecycle()

    var selectedTab by remember(autoCalendarMode) { mutableIntStateOf(if (autoCalendarMode) 1 else 0) }
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskDue by remember { mutableStateOf(farmVm.todayIso()) }

    var autoCrop by remember { mutableStateOf(AppCatalogConstants.AUTO_CALENDAR_CROPS.first()) }
    var autoSowingIso by remember { mutableStateOf(farmVm.todayIso()) }
    var autoIrrDays by remember { mutableStateOf("8") }
    var generatedHarvest by remember { mutableStateOf<String?>(null) }

    val today = farmVm.todayIso()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = if (selectedTab == 1) "🧠 ${mainVm.l3("ઓટો પાક કેલેન્ડર", "ऑटो फसल कैलेंडर", "Auto Crop Calendar")}"
                else "✅ ${mainVm.x("t.today")}",
                onBack = onBack
            )
        }
        item {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("✅ ${mainVm.l3("આજનાં કામ", "आज के काम", "Today")}") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("🧠 ${mainVm.l3("ઓટો કેલેન્ડર", "ऑटो कैलेंडर", "Auto Plan")}") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("📋 (${tasks.size})") })
            }
        }

        if (selectedTab == 0) {
            item {
                SectionCard {
                    Text("📋 ${mainVm.l3("આજના ખેતી કામ ચેકલિસ્ટ", "आज के खेती काम चेकलिस्ट", "Daily Field Checklist ($today)")}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    val dailyChecks = listOf(
                        "scouting" to mainVm.l3("પાન અને જીવાતની તપાસ (Scouting)", "पत्तों और कीटों की जांच", "Morning leaf & pest scouting"),
                        "water" to mainVm.l3("પાણી / ડ્રિપ લાઇન તપાસ", "पानी / ड्रिप जांच", "Check moisture & drip lines"),
                        "dairy" to mainVm.l3("પશુ પાણી અને ચારો", "पशु चारा और पानी", "Livestock water & fodder"),
                        "hisab" to mainVm.l3("આજનો ખર્ચ-આવક લખો", "आज का हिसाब लिखें", "Log today's farm income/expense")
                    )
                    dailyChecks.forEach { (k, label) ->
                        val key = "${today}_$k"
                        val checked = todayDoneKeys.contains(key)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = checked, onCheckedChange = { farmVm.toggleTodayTaskKey(key) })
                            Text(label, modifier = Modifier.weight(1f))
                        }
                    }
                    if (tracked.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("🌾 ${mainVm.l3("ટ્રેક કરેલ પાકના તબક્કા", "ट्रैक की गई फसलों के चरण", "Tracked Crop Stage Hints")}", fontWeight = FontWeight.SemiBold)
                        tracked.forEach { t ->
                            val crop = crops.firstOrNull { it.nameEn == t.cropNameEn }
                            val days = daysBetweenIso(t.sowingDateIso, today).coerceAtLeast(0)
                            val range = FarmCalculators.parseHarvestDays(crop?.seed?.harvest)
                            val stageIds = FarmCalculators.buildTodayStageIds(days, range)
                            Text("• ${t.cropNameEn} (Day $days): ${if (stageIds.isEmpty()) mainVm.l3("સામાન્ય દેખરેખ", "सामान्य देखभाल", "Routine monitoring") else "Stage tips #${stageIds.joinToString(",")}"}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else if (selectedTab == 1) {
            item {
                SectionCard {
                    AppDropdownSelector(
                        label = mainVm.l3("પાક પસંદ કરો", "फसल चुनें", "Select Crop"),
                        items = AppCatalogConstants.AUTO_CALENDAR_CROPS,
                        selectedItem = autoCrop,
                        itemLabel = { it.label(uiState.language) },
                        onSelect = { autoCrop = it }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = autoSowingIso, onValueChange = { autoSowingIso = it }, label = { Text("Sowing YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1.3f))
                        OutlinedTextField(value = autoIrrDays, onValueChange = { autoIrrDays = it }, label = { Text("Irrigate (days)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val harv = farmVm.generateAutoCalendar(
                                crop = autoCrop,
                                sowingIso = autoSowingIso,
                                irrigateEveryDays = autoIrrDays.toIntOrNull() ?: 8,
                                lang = uiState.language
                            )
                            generatedHarvest = harv
                            mainVm.showToast("✅ 6 stage tasks & irrigation alert added!")
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("auto_calendar_generate_button")
                    ) {
                        Text("🧠 ${mainVm.l3("ઓટો કેલેન્ડર બનાવો", "ऑटो कैलेंडर बनाएं", "Generate 6-Stage Schedule")}")
                    }
                    generatedHarvest?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("🌾 ${mainVm.l3("અંદાજિત લણણી", "अनुमानित कटाई", "Expected Harvest")}: $it", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (selectedTab == 2 || selectedTab == 1) {
            item {
                SectionCard {
                    Text("➕ ${mainVm.l3("નવું કામ ઉમેરો", "नया काम जोड़ें", "Add Custom Farm Task")}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = newTaskTitle, onValueChange = { newTaskTitle = it }, label = { Text(mainVm.l3("કામની વિગત", "काम का विवरण", "Task description")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newTaskDue, onValueChange = { newTaskDue = it }, label = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                if (newTaskTitle.isNotBlank()) {
                                    farmVm.addTask(newTaskTitle, newTaskDue)
                                    newTaskTitle = ""
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(mainVm.l3("ઉમેરો", "जोड़ें", "Add")) }
                    }
                }
            }
            items(tasks, key = { it.id }) { task ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = task.isDone, onCheckedChange = { farmVm.toggleTask(task.id, it) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title, fontWeight = FontWeight.SemiBold)
                            Text("📅 ${task.dueDateIso}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { farmVm.deleteTask(task.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete task")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IrrigationScheduleScreen(
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val schedules by farmVm.irrigationSchedules.collectAsStateWithLifecycle()
    var fieldName by remember { mutableStateOf("") }
    var intervalText by remember { mutableStateOf("7") }
    var lastIso by remember { mutableStateOf(farmVm.todayIso()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = "💧 ${mainVm.l3("સિંચાઈ રિમાઇન્ડર", "सिंचाई रिमाइंडर", "Irrigation Schedule")}", onBack = onBack)
        }
        item {
            SectionCard {
                OutlinedTextField(value = fieldName, onValueChange = { fieldName = it }, label = { Text(mainVm.l3("ખેતર / પાકનું નામ", "खेत / फसल का नाम", "Crop or Field Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("irr_field_input"))
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = intervalText, onValueChange = { intervalText = it }, label = { Text(mainVm.l3("દર (દિવસે)", "हर (दिन)", "Every (days)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                    OutlinedTextField(value = lastIso, onValueChange = { lastIso = it }, label = { Text("Last Watered") }, singleLine = true, modifier = Modifier.weight(1.2f))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (fieldName.isNotBlank()) {
                            farmVm.addIrrigation(fieldName, intervalText.toIntOrNull() ?: 7, lastIso)
                            fieldName = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("irr_add_button")
                ) {
                    Text("💧 ${mainVm.l3("શિડ્યુલ ઉમેરો", "शेड्यूल जोड़ें", "Add Irrigation Schedule")}")
                }
            }
        }
        items(schedules, key = { it.id }) { s ->
            val nextDue = FarmReminderWorker.addDaysIso(s.lastWateredIso, s.intervalDays)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🌱 ${s.cropOrField}", fontWeight = FontWeight.Bold)
                        Text("Every ${s.intervalDays} days | Last: ${s.lastWateredIso}", style = MaterialTheme.typography.bodySmall)
                        Text("⏰ Next Due: $nextDue", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { farmVm.markWateredToday(s.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.WaterDrop, contentDescription = "Mark watered today", tint = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(onClick = { farmVm.deleteIrrigation(s.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete irrigation")
                    }
                }
            }
        }
    }
}

@Composable
fun LivestockScreen(
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val animals by farmVm.livestockList.collectAsStateWithLifecycle()
    val milkLogs by farmVm.milkLogs.collectAsStateWithLifecycle()
    var animalName by remember { mutableStateOf("") }
    var vaccineDate by remember { mutableStateOf(FarmReminderWorker.addDaysIso(farmVm.todayIso(), 30)) }
    var milkLitres by remember { mutableStateOf("") }
    var milkPrice by remember { mutableStateOf("60") }

    val totalMilk = milkLogs.sumOf { it.litres }
    val totalIncome = milkLogs.sumOf { it.litres * it.pricePerLitre }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "🐄 ${mainVm.l3("પશુ અને દૂધ નોંધ", "पशु और दूध नोट", "Livestock & Milk Log")}", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(mainVm.l3("કુલ પશુ", "कुल पशु", "Animals"), "${animals.size}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                KpiPill(mainVm.l3("કુલ દૂધ", "कुल दूध", "Milk (L)"), String.format(Locale.US, "%.1f", totalMilk), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                KpiPill(mainVm.l3("દૂધ આવક", "दूध आय", "Income"), "₹${LocalizationHelper.formatInr(totalIncome)}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
            }
        }
        item {
            SectionCard {
                Text("🥛 ${mainVm.l3("આજની દૂધ નોંધ", "आज का दूध लॉग", "Log Today's Milk")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = milkLitres, onValueChange = { milkLitres = it }, label = { Text("Litres") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = milkPrice, onValueChange = { milkPrice = it }, label = { Text("₹/Litre") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val l = milkLitres.toDoubleOrNull() ?: return@Button
                        val p = milkPrice.toDoubleOrNull() ?: 0.0
                        farmVm.addMilkLog(l, p, farmVm.todayIso())
                        milkLitres = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("➕ ${mainVm.l3("દૂધ નોંધો", "दूध दर्ज करें", "Save Milk Entry")}") }
            }
        }
        item {
            SectionCard {
                Text("🐄 ${mainVm.l3("પશુ અને રસીકરણ ઉમેરો", "पशु और टीकाकरण जोड़ें", "Add Livestock & Vaccine Due")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = animalName, onValueChange = { animalName = it }, label = { Text("Cow / Buffalo Name or Tag") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = vaccineDate, onValueChange = { vaccineDate = it }, label = { Text("Next Vaccine (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (animalName.isNotBlank()) {
                            farmVm.addLivestock(animalName, vaccineDate)
                            animalName = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("➕ ${mainVm.l3("પશુ ઉમેરો", "पशु जोड़ें", "Add Animal")}") }
            }
        }
        items(animals, key = { "a_${it.id}" }) { a ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🐄 ${a.nameOrTag}", fontWeight = FontWeight.Bold)
                        Text("💉 Next Vaccine: ${a.nextVaccineIso}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { farmVm.markVaccineDone(a.id) }) {
                        Icon(Icons.Default.Vaccines, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+6m")
                    }
                    IconButton(onClick = { farmVm.deleteLivestock(a.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete animal")
                    }
                }
            }
        }
        items(milkLogs, key = { "m_${it.id}" }) { m ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🥛 ${m.dateIso} • ${m.litres} L @ ₹${m.pricePerLitre.toInt()} = ₹${LocalizationHelper.formatInr(m.litres * m.pricePerLitre)}", modifier = Modifier.weight(1f))
                    IconButton(onClick = { farmVm.deleteMilkLog(m.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete milk log")
                    }
                }
            }
        }
    }
}

@Composable
fun LabourAndContactsScreen(
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val labourLogs by farmVm.labourLogs.collectAsStateWithLifecycle()
    val contacts by farmVm.contacts.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var workerName by remember { mutableStateOf("") }
    var dailyWage by remember { mutableStateOf("400") }
    var fraction by remember { mutableStateOf(1.0) }

    var contactName by remember { mutableStateOf("") }
    var contactRole by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    val totalDue = labourLogs.sumOf { it.dailyWage * it.dayFraction }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "👷 ${mainVm.l3("મજૂર હાજરી અને સંપર્ક", "मजदूर हाजिरी और संपर्क", "Labour Wages & Contacts")}", onBack = onBack) }
        item {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("👷 ₹${LocalizationHelper.formatInr(totalDue)}") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("📞 Contacts (${contacts.size})") })
            }
        }
        if (tab == 0) {
            item {
                SectionCard {
                    OutlinedTextField(value = workerName, onValueChange = { workerName = it }, label = { Text(mainVm.l3("મજૂરનું નામ", "मजदूर का नाम", "Worker Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = dailyWage, onValueChange = { dailyWage = it }, label = { Text("Daily Wage ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = fraction == 1.0, onClick = { fraction = 1.0 }, label = { Text(mainVm.l3("આખો દિવસ (1.0)", "पूरा दिन (1.0)", "Full Day (1.0)")) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        FilterChip(selected = fraction == 0.5, onClick = { fraction = 0.5 }, label = { Text(mainVm.l3("અડધો દિવસ (0.5)", "आधा दिन (0.5)", "Half Day (0.5)")) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val w = dailyWage.toDoubleOrNull() ?: return@Button
                            if (workerName.isNotBlank()) {
                                farmVm.addLabourLog(workerName, w, fraction, farmVm.todayIso())
                                workerName = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("➕ ${mainVm.l3("હાજરી નોંધો", "हाजिरी दर्ज करें", "Log Attendance")}") }
                }
            }
            items(labourLogs, key = { "l_${it.id}" }) { log ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("👷 ${log.workerName}", fontWeight = FontWeight.Bold)
                            Text("${log.dateIso} • ${log.dayFraction}d × ₹${log.dailyWage.toInt()} = ₹${LocalizationHelper.formatInr(log.dailyWage * log.dayFraction)}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { farmVm.deleteLabourLog(log.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete labour entry")
                        }
                    }
                }
            }
        } else {
            item {
                SectionCard {
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text(mainVm.l3("નામ", "नाम", "Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = contactRole, onValueChange = { contactRole = it }, label = { Text("Role (Tractor / Vet / Agro)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (contactName.isNotBlank() && contactPhone.isNotBlank()) {
                                farmVm.addContact(contactName, contactRole.ifBlank { "Farm" }, contactPhone)
                                contactName = ""; contactRole = ""; contactPhone = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("➕ ${mainVm.l3("સંપર્ક ઉમેરો", "संपर्क जोड़ें", "Save Contact")}") }
                }
            }
            items(contacts, key = { "c_${it.id}" }) { c ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.Bold)
                            Text("${c.role} • ${c.phone}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { AndroidIntentHelpers.dialNumber(context, c.phone) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Call, contentDescription = "Call ${c.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { farmVm.deleteContact(c.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete contact")
                        }
                    }
                }
            }
        }
    }
}
