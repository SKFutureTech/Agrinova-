package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.payload.AppCatalogConstants
import com.example.data.payload.LocalizationHelper
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.KpiPill
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun LedgerScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val entries by farmVm.ledgerEntries.collectAsStateWithLifecycle()
    var kind by remember { mutableStateOf("out") }
    var categoryKey by remember { mutableStateOf("seed") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val cats = if (kind == "in") AppCatalogConstants.LEDGER_INCOME_CATEGORIES else AppCatalogConstants.LEDGER_EXPENSE_CATEGORIES
    val totalIn = entries.filter { it.kind == "in" }.sumOf { it.amount }
    val totalOut = entries.filter { it.kind == "out" }.sumOf { it.amount }
    val net = totalIn - totalOut

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "📒 ${mainVm.tr("ખેતીનો હિસાબ")} — Ledger", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(mainVm.tr("આવક"), "₹${LocalizationHelper.formatInr(totalIn)}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                KpiPill(mainVm.tr("ખર્ચ"), "₹${LocalizationHelper.formatInr(totalOut)}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Modifier.weight(1f))
                KpiPill(mainVm.tr("નફો"), "₹${LocalizationHelper.formatInr(net)}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
            }
        }
        item {
            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == "out",
                        onClick = { kind = "out"; categoryKey = "seed" },
                        label = { Text("📉 ${mainVm.tr("ખર્ચ")}") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_type_out")
                    )
                    FilterChip(
                        selected = kind == "in",
                        onClick = { kind = "in"; categoryKey = "sale" },
                        label = { Text("📈 ${mainVm.tr("આવક")}") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_type_in")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cats.forEach { cat ->
                        FilterChip(
                            selected = categoryKey == cat.key,
                            onClick = { categoryKey = cat.key },
                            label = { Text(cat.label(uiState.language)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("₹ ${mainVm.tr("રકમ")}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f).testTag("ledger_amount_input")
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(mainVm.tr("વિગત")) },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("ledger_note_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt == null || amt <= 0) {
                            mainVm.showToast(mainVm.tr("સાચી રકમ લખો"))
                        } else {
                            farmVm.addLedger(kind, amt, categoryKey, noteText.ifBlank { categoryKey })
                            amountText = ""; noteText = ""
                            mainVm.showToast("✅ ${mainVm.tr("હિસાબ ઉમેર્યો")}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ledger_save_button")
                ) { Text("➕ ${mainVm.tr("હિસાબ ઉમેરો")}") }
            }
        }
        items(entries, key = { it.id }) { e ->
            val meta = (AppCatalogConstants.LEDGER_EXPENSE_CATEGORIES + AppCatalogConstants.LEDGER_INCOME_CATEGORIES)
                .firstOrNull { it.key == e.categoryKey }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${meta?.label(uiState.language) ?: e.categoryKey} • ${e.note}", fontWeight = FontWeight.Bold)
                        Text(e.dateIso, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = "${if (e.kind == "in") "+" else "-"}₹${LocalizationHelper.formatInr(e.amount)}",
                        fontWeight = FontWeight.Bold,
                        color = if (e.kind == "in") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    IconButton(onClick = { farmVm.deleteLedger(e.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete ledger entry")
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsDashboardScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    farmVm: FarmToolsViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onBack: (() -> Unit)? = null
) {
    val ledger by farmVm.ledgerEntries.collectAsStateWithLifecycle()
    val tracker by farmVm.trackerEntries.collectAsStateWithLifecycle()
    val history by catalogVm.diagnosisHistory.collectAsStateWithLifecycle()

    val totalIn = ledger.filter { it.kind == "in" }.sumOf { it.amount }
    val totalOut = ledger.filter { it.kind == "out" }.sumOf { it.amount }
    val monthKeys = remember {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        (5 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            fmt.format(c.time)
        }
    }
    val monthlySeries = remember(ledger, monthKeys) {
        monthKeys.map { mk ->
            val mIn = ledger.filter { it.kind == "in" && it.dateIso.startsWith(mk) }.sumOf { it.amount }
            val mOut = ledger.filter { it.kind == "out" && it.dateIso.startsWith(mk) }.sumOf { it.amount }
            Triple(mk.takeLast(2), mIn, mOut)
        }
    }
    val maxVal = monthlySeries.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1000.0) ?: 1000.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "📊 ${mainVm.x("t.dash")}", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(mainVm.tr("આવક"), "₹${LocalizationHelper.formatInr(totalIn)}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                KpiPill(mainVm.tr("ખર્ચ"), "₹${LocalizationHelper.formatInr(totalOut)}", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Modifier.weight(1f))
                KpiPill(mainVm.l3("પાક/તપાસ", "फसल/जांच", "Tracked/Scans"), "${tracker.size}/${history.size}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
            }
        }
        item {
            SectionCard {
                Text("📈 ${mainVm.l3("છેલ્લા 6 મહિનાની આવક vs ખર્ચ", "पिछले 6 महीने की आय vs खर्च", "6-Month Income vs Expense")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                val inCol = Color(0xFF2D6A4F)
                val outCol = Color(0xFFD62828)
                Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
                    val slotW = size.width / monthlySeries.size.coerceAtLeast(1)
                    val barW = (slotW * 0.28f).coerceAtLeast(10f)
                    monthlySeries.forEachIndexed { i, (_, mIn, mOut) ->
                        val cx = i * slotW + slotW / 2f
                        val hIn = ((mIn / maxVal) * (size.height - 20f)).toFloat()
                        val hOut = ((mOut / maxVal) * (size.height - 20f)).toFloat()
                        drawRect(color = inCol, topLeft = Offset(cx - barW - 3f, size.height - hIn), size = Size(barW, hIn))
                        drawRect(color = outCol, topLeft = Offset(cx + 3f, size.height - hOut), size = Size(barW, hOut))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    monthlySeries.forEach { (lbl, _, _) ->
                        Text("M$lbl", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("🟩 ${mainVm.tr("આવક")}   🟥 ${mainVm.tr("ખર્ચ")}", style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            SectionCard {
                Text("🧪 ${mainVm.l3("ખર્ચ વિભાગ પ્રમાણે", "खर्च श्रेणी अनुसार", "Expense Breakdown")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                AppCatalogConstants.LEDGER_EXPENSE_CATEGORIES.forEach { cat ->
                    val sum = ledger.filter { it.kind == "out" && it.categoryKey == cat.key }.sumOf { it.amount }
                    if (sum > 0) {
                        val frac = (sum / totalOut.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label(uiState.language))
                                Text("₹${LocalizationHelper.formatInr(sum)}", fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(progress = { frac }, color = Color(cat.colorHex), modifier = Modifier.fillMaxWidth().height(6.dp))
                        }
                    }
                }
                if (totalOut == 0.0) {
                    Text(mainVm.l3("હજી કોઈ ખર્ચ નોંધાયેલ નથી", "अभी कोई खर्च दर्ज नहीं है", "No expense entries yet."))
                }
            }
        }
    }
}

@Composable
fun MonthlySummaryScreen(
    mainVm: MainViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reportText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        reportText = mainVm.buildTextReport()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "📋 ${mainVm.x("t.sum")}",
                onBack = onBack,
                trailing = {
                    Button(onClick = {
                        scope.launch {
                            val txt = mainVm.buildTextReport()
                            reportText = txt
                            AndroidIntentHelpers.shareText(context, "AgriNova Farm Report", txt)
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("શેર", "शेयर", "Share"))
                    }
                }
            )
        }
        item {
            SectionCard {
                Text(reportText, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun MoreInfoScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    farmVm: FarmToolsViewModel,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val diary by farmVm.diaryEntries.collectAsStateWithLifecycle()
    val favorites by catalogVm.favoriteCropNames.collectAsStateWithLifecycle()
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var diaryNote by remember { mutableStateOf("") }

    val recipes = uiState.payload?.recipes.orEmpty()
    val schemes = uiState.payload?.schemes.orEmpty()
    val favCrops = crops.filter { favorites.contains(it.nameEn) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "🏛️ ${mainVm.tr("વધુ માહિતી")} — Info & Diary", onBack = onBack) }
        item {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("📓 Diary") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("🌿 Organic (${recipes.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("🏛️ Schemes (${schemes.size})") })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("⭐ Fav (${favCrops.size})") })
            }
        }

        if (tab == 0) {
            item {
                SectionCard {
                    Text("📞 ${mainVm.l3("તાત્કાલિક ખેડૂત હેલ્પલાઇન", "आपातकालीन किसान हेल्पलाइन", "Emergency Helplines")}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { AndroidIntentHelpers.dialNumber(context, "18001801551") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kisan 1800")
                        }
                        OutlinedButton(onClick = { AndroidIntentHelpers.dialNumber(context, "108") }, modifier = Modifier.weight(0.6f).heightIn(min = 48.dp)) {
                            Text("108")
                        }
                        OutlinedButton(onClick = { AndroidIntentHelpers.dialNumber(context, "112") }, modifier = Modifier.weight(0.6f).heightIn(min = 48.dp)) {
                            Text("112")
                        }
                    }
                }
            }
            item {
                SectionCard {
                    OutlinedTextField(value = diaryNote, onValueChange = { diaryNote = it }, label = { Text(mainVm.tr("આજની નોંધ લખો")) }, modifier = Modifier.fillMaxWidth().testTag("diary_note_input"))
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (diaryNote.isNotBlank()) {
                                farmVm.addDiaryNote(diaryNote)
                                diaryNote = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("➕ ${mainVm.l3("ડાયરીમાં સાચવો", "डायरी में सहेजें", "Save Diary Note")}") }
                }
            }
            items(diary, key = { it.id }) { d ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(d.dateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(d.note)
                        }
                        IconButton(onClick = { farmVm.deleteDiary(d.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete diary note")
                        }
                    }
                }
            }
        } else if (tab == 1) {
            items(recipes) { r ->
                SectionCard {
                    Text("🌿 ${mainVm.tr(r.nameGu)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("🥣 ${mainVm.tr("સામગ્રી")}: ${mainVm.tr(r.items)}")
                    Text("💧 ${mainVm.tr("ઉપયોગ")}: ${mainVm.tr(r.use)}")
                    Text("💰 ${mainVm.tr(r.cost)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (tab == 2) {
            items(schemes) { s ->
                SectionCard {
                    Text("🏛️ ${mainVm.tr(s.title)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(mainVm.tr(s.summary))
                }
            }
            item {
                OutlinedButton(onClick = { onNavigate("info:scheme") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("📖 ${mainVm.l3("વિગતવાર યોજના માર્ગદર્શિકા અને EMI", "विस्तृत योजना गाइड और EMI", "Detailed Scheme Guides & EMI")}")
                }
            }
        } else {
            if (favCrops.isEmpty()) {
                item { SectionCard { Text(mainVm.tr("હજી કોઈ ફેવરિટ પાક નથી")) } }
            }
            items(favCrops, key = { it.nameEn }) { c ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌱"} ${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu}", fontWeight = FontWeight.Bold)
                            Text("${c.nameEn} • ${mainVm.tr(c.season)}", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { onNavigate("full_guide:${c.nameEn}") }) {
                            Text(mainVm.l3("જુઓ", "देखें", "Open"))
                        }
                    }
                }
            }
        }
    }
}
