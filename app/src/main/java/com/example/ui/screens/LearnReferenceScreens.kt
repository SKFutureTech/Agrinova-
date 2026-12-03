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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CropInfo
import com.example.data.payload.AppCatalogConstants
import com.example.domain.calculators.FarmCalculators
import com.example.ui.components.BulletListBlock
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.WikiPhotoBox
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.Calendar

@Composable
fun EncyclopediaScreen(
    mainVm: MainViewModel,
    category: String, // fert, bug, def, weed, tool, breed
    onBack: (() -> Unit)? = null
) {
    val count = AppCatalogConstants.ENCYCLOPEDIA_COUNTS[category] ?: 8
    val queries = AppCatalogConstants.ENCYCLOPEDIA_QUERIES[category].orEmpty()
    var queryFilter by remember { mutableStateOf("") }

    val itemsList = remember(category, queryFilter) {
        (1..count).map { idx ->
            Triple(
                idx,
                mainVm.x("en.$category.$idx.t"),
                mainVm.x("en.$category.$idx.d")
            )
        }.filter {
            queryFilter.isBlank() ||
                it.second.contains(queryFilter, ignoreCase = true) ||
                it.third.contains(queryFilter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = mainVm.x("t.e$category"), onBack = onBack) }
        item {
            OutlinedTextField(
                value = queryFilter,
                onValueChange = { queryFilter = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text(mainVm.tr("શોધો...")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(itemsList, key = { it.first }) { (idx, title, desc) ->
            val q = queries.getOrNull(idx - 1) ?: title
            SectionCard {
                Row(verticalAlignment = Alignment.Top) {
                    WikiPhotoBox(
                        query = q,
                        fallbackEmoji = "📘",
                        modifier = Modifier.size(92.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(desc, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun PestDiseaseLibraryScreen(
    mainVm: MainViewModel,
    kind: String, // "pest" or "dis"
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val queries = if (kind == "pest") AppCatalogConstants.PEST_QUERIES else AppCatalogConstants.DISEASE_QUERIES

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = mainVm.x(if (kind == "pest") "t.pest" else "t.dis"),
                onBack = onBack
            )
        }
        items((1..8).toList()) { idx ->
            val name = mainVm.x("$kind.$idx.n")
            val crops = mainVm.x("$kind.$idx.c")
            val dmg = mainVm.x("$kind.$idx.d")
            val ctrl = mainVm.x("$kind.$idx.x")
            val q = queries.getOrNull(idx - 1) ?: name

            SectionCard {
                WikiPhotoBox(
                    query = q,
                    fallbackEmoji = if (kind == "pest") "🐛" else "🍄",
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("🌱 $crops", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(4.dp))
                Text("⚠️ $dmg", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text("💊 $ctrl", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { onNavigate("doctor") }) {
                    Text("🩺 ${mainVm.tr("પાક રોગ તપાસ")}")
                }
            }
        }
    }
}

@Composable
fun GlossaryTipsFaqScreen(
    mainVm: MainViewModel,
    mode: String, // "glossary", "tips", "faq"
    onBack: (() -> Unit)? = null
) {
    var search by remember { mutableStateOf("") }
    var expandedFaq by remember { mutableIntStateOf(1) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val titleKey = when (mode) {
                "tips" -> "t.tip"
                "faq" -> "t.faq"
                else -> "t.gloss"
            }
            ScreenTopBar(title = mainVm.x(titleKey), onBack = onBack)
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                label = { Text(mainVm.tr("શોધો...")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (mode) {
            "glossary" -> {
                val list = (1..15).map { idx ->
                    Triple(idx, mainVm.x("gl.$idx.t"), mainVm.x("gl.$idx.d"))
                }.filter { search.isBlank() || it.second.contains(search, true) || it.third.contains(search, true) }
                items(list, key = { it.first }) { (idx, t, d) ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WikiPhotoBox(query = AppCatalogConstants.GLOSSARY_QUERIES.getOrNull(idx - 1) ?: t, fallbackEmoji = "📖", modifier = Modifier.size(64.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t, fontWeight = FontWeight.Bold)
                                Text(d, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            "tips" -> {
                val list = (1..20).map { idx -> idx to mainVm.x("tip.$idx") }
                    .filter { search.isBlank() || it.second.contains(search, true) }
                items(list, key = { it.first }) { (idx, tip) ->
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WikiPhotoBox(query = AppCatalogConstants.TIP_QUERIES.getOrNull(idx - 1) ?: "farming", fallbackEmoji = "💡", modifier = Modifier.size(64.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("#$idx • $tip", modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            else -> {
                val list = (1..10).map { idx -> Triple(idx, mainVm.x("faq.$idx.q"), mainVm.x("faq.$idx.a")) }
                    .filter { search.isBlank() || it.second.contains(search, true) || it.third.contains(search, true) }
                items(list, key = { it.first }) { (idx, q, a) ->
                    val isOpen = expandedFaq == idx
                    SectionCard {
                        Surface(onClick = { expandedFaq = if (isOpen) -1 else idx }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("❓ $q", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Icon(if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Toggle answer")
                            }
                        }
                        if (isOpen) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(a, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SowingCalendarScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val curMonth = remember { Calendar.getInstance().get(Calendar.MONTH) }
    var selectedMonth by remember { mutableIntStateOf(curMonth) }

    val monthNames = AppCatalogConstants.MONTH_NAMES_SHORT[uiState.language] ?: AppCatalogConstants.MONTH_NAMES_SHORT.getValue(com.example.data.model.AppLanguage.EN)
    val (cropCodes, workTriple) = AppCatalogConstants.MONTH_SOWING_AND_WORK[selectedMonth]
    val workText = when (uiState.language) {
        com.example.data.model.AppLanguage.GU -> workTriple.first
        com.example.data.model.AppLanguage.HI -> workTriple.second
        com.example.data.model.AppLanguage.EN -> workTriple.third
    }
    val inSeasonCrops = remember(crops, selectedMonth) {
        crops.filter { FarmCalculators.isInSeason(it.season, selectedMonth) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "🗓️ ${mainVm.x("t.cal")}", onBack = onBack) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                monthNames.chunked(4).forEachIndexed { rowIdx, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEachIndexed { colIdx, name ->
                            val mIdx = rowIdx * 4 + colIdx
                            FilterChip(
                                selected = selectedMonth == mIdx,
                                onClick = { selectedMonth = mIdx },
                                label = { Text(name) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard {
                WikiPhotoBox(
                    query = AppCatalogConstants.CALENDAR_QUERIES.getOrNull(selectedMonth) ?: "farming",
                    fallbackEmoji = "🗓️",
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("${mainVm.x("cal.m.$selectedMonth")}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("🛠️ ${mainVm.x("cal.work")}: $workText", fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("🌱 ${mainVm.x("cal.sow")}:", fontWeight = FontWeight.Bold)
                val labels = cropCodes.mapNotNull { code ->
                    AppCatalogConstants.SEASON_CROPS_DICTIONARY[code]?.let { t -> mainVm.l3(t.first, t.second, t.third) }
                }
                Text(labels.joinToString(" • "))
            }
        }
        item {
            Text("🌾 ${inSeasonCrops.size} ${mainVm.tr("પાક")} (${monthNames[selectedMonth]})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(inSeasonCrops.take(40), key = { it.nameEn }) { c ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌱"} ${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu}", fontWeight = FontWeight.Bold)
                        Text("${c.nameEn} • ${mainVm.tr(c.season)}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { onNavigate("full_guide:${c.nameEn}") }) {
                        Text(mainVm.l3("માહિતી", "जानकारी", "Guide"))
                    }
                }
            }
        }
    }
}

private sealed class GalleryEntry(val id: String) {
    data class Practice(val index: Int, val query: String, val title: String, val desc: String) : GalleryEntry("p_$index")
    data class CropOrSeed(val crop: CropInfo, val isSeed: Boolean, val displayTitle: String, val subtitle: String) : GalleryEntry("${if (isSeed) "s" else "c"}_${crop.nameEn}")
}

@Composable
fun PhotoGalleryScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val isSpeaking by mainVm.isSpeaking.collectAsStateWithLifecycle()

    var mode by remember { mutableStateOf("all") } // all, prac, plant, seed
    var selectedCategory by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(30) }
    var activeEntry by remember { mutableStateOf<GalleryEntry?>(null) }

    val practiceCount = AppCatalogConstants.GALLERY_PRACTICE_QUERIES.size
    val totalAllCount = practiceCount + crops.size * 2

    val allEntries = remember(crops, mode, selectedCategory, search, uiState.language) {
        val q = search.trim().lowercase()
        val list = mutableListOf<GalleryEntry>()
        if ((mode == "all" || mode == "prac") && selectedCategory == "ALL") {
            AppCatalogConstants.GALLERY_PRACTICE_QUERIES.forEachIndexed { idx, pq ->
                val num = idx + 1
                val title = mainVm.x("gp.$num.t")
                val desc = mainVm.x("gp.$num.d")
                if (q.isEmpty() || title.lowercase().contains(q) || desc.lowercase().contains(q) || pq.lowercase().contains(q)) {
                    list.add(GalleryEntry.Practice(num, pq, title, desc))
                }
            }
        }
        if (mode == "all" || mode == "plant") {
            crops.forEach { c ->
                val catOk = selectedCategory == "ALL" || c.category == selectedCategory
                val disp = locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu
                if (catOk && (q.isEmpty() || c.nameEn.lowercase().contains(q) || c.nameGu.lowercase().contains(q) || c.nameHi.lowercase().contains(q) || disp.lowercase().contains(q))) {
                    list.add(
                        GalleryEntry.CropOrSeed(
                            crop = c,
                            isSeed = false,
                            displayTitle = disp,
                            subtitle = "${AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌿"} ${locHelper?.categoryLabel(c.category, uiState.language) ?: c.category} • ${mainVm.tr(c.seed.seasonGuj)}"
                        )
                    )
                }
            }
        }
        if (mode == "all" || mode == "seed") {
            crops.forEach { c ->
                val catOk = selectedCategory == "ALL" || c.category == selectedCategory
                val disp = locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu
                if (catOk && (q.isEmpty() || c.nameEn.lowercase().contains(q) || c.nameGu.lowercase().contains(q) || c.nameHi.lowercase().contains(q) || disp.lowercase().contains(q))) {
                    list.add(
                        GalleryEntry.CropOrSeed(
                            crop = c,
                            isSeed = true,
                            displayTitle = "$disp 🌰",
                            subtitle = "${c.nameEn} • ${locHelper?.localizedSeed(c, uiState.language)?.rate ?: c.seed.rate}"
                        )
                    )
                }
            }
        }
        list
    }

    val shownEntries = remember(allEntries, visibleCount) {
        allEntries.take(visibleCount)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(12.dp))
        ScreenTopBar(title = "📷 ${mainVm.x("t.gal")} ($totalAllCount)", onBack = onBack)

        OutlinedTextField(
            value = search,
            onValueChange = { search = it; visibleCount = 30 },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = { Text(mainVm.x("gal.search")) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gallery_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = mode == "all",
                onClick = { mode = "all"; visibleCount = 30 },
                label = { Text("${mainVm.x("gal.cat.all")} ($totalAllCount)") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("gal_chip_all")
            )
            FilterChip(
                selected = mode == "prac",
                onClick = { mode = "prac"; selectedCategory = "ALL"; visibleCount = 30 },
                label = { Text("${mainVm.x("gal.cat.prac")} ($practiceCount)") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("gal_chip_prac")
            )
            FilterChip(
                selected = mode == "plant",
                onClick = { mode = "plant"; visibleCount = 30 },
                label = { Text("${mainVm.x("gal.cat.plant")} (${crops.size})") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("gal_chip_plant")
            )
            FilterChip(
                selected = mode == "seed",
                onClick = { mode = "seed"; visibleCount = 30 },
                label = { Text("${mainVm.x("gal.cat.seed")} (${crops.size})") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("gal_chip_seed")
            )
        }

        if (mode != "prac") {
            Spacer(modifier = Modifier.height(6.dp))
            val catCounts = remember(crops) { crops.groupingBy { it.category }.eachCount() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == "ALL",
                    onClick = { selectedCategory = "ALL"; visibleCount = 30 },
                    label = { Text("🌍 ${mainVm.tr("બધા")}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AppCatalogConstants.CATEGORY_ORDER.forEach { cat ->
                    val cnt = catCounts[cat] ?: 0
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat; visibleCount = 30 },
                        label = {
                            Text("${AppCatalogConstants.CATEGORY_EMOJI[cat] ?: ""} ${locHelper?.categoryLabel(cat, uiState.language) ?: cat} ($cnt)")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${allEntries.size} ${mainVm.x("gal.count")}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(bottom = 84.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            gridItems(shownEntries, key = { it.id }) { entry ->
                Card(
                    onClick = { activeEntry = entry },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_card_${entry.id}")
                ) {
                    Column {
                        when (entry) {
                            is GalleryEntry.Practice -> {
                                WikiPhotoBox(
                                    query = entry.query,
                                    fallbackEmoji = "📷",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                )
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entry.desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            is GalleryEntry.CropOrSeed -> {
                                WikiPhotoBox(
                                    wikiKey = entry.crop.wikiKey,
                                    query = entry.crop.nameEn,
                                    category = entry.crop.category,
                                    isSeed = entry.isSeed,
                                    fallbackEmoji = if (entry.isSeed) "🌰" else (AppCatalogConstants.CATEGORY_EMOJI[entry.crop.category] ?: "🌿"),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(116.dp)
                                )
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(entry.displayTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entry.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            if (allEntries.size > shownEntries.size) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val remaining = allEntries.size - shownEntries.size
                    Button(
                        onClick = { visibleCount += 30 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gallery_show_more_button")
                    ) {
                        Text("${mainVm.x("gal.more")} ($remaining)")
                    }
                }
            }
        }
    }

    activeEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { activeEntry = null },
            title = {
                val titleText = when (entry) {
                    is GalleryEntry.Practice -> entry.title
                    is GalleryEntry.CropOrSeed -> "${locHelper?.cropDisplayName(entry.crop, uiState.language) ?: entry.crop.nameGu} (${entry.crop.nameEn})" + if (entry.isSeed) " 🌰" else ""
                }
                Text(titleText, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (entry) {
                        is GalleryEntry.Practice -> {
                            WikiPhotoBox(
                                query = entry.query,
                                fallbackEmoji = "📷",
                                modifier = Modifier.fillMaxWidth().height(190.dp)
                            )
                            Text(mainVm.x("gal.what"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val dotIdx = entry.desc.indexOfFirst { it == '.' || it == '।' }
                            val whatPart = if (dotIdx > 0) entry.desc.substring(0, dotIdx + 1) else entry.desc
                            val howPart = if (dotIdx > 0 && dotIdx + 1 < entry.desc.length) entry.desc.substring(dotIdx + 1).trim() else ""
                            Text(whatPart)
                            if (howPart.isNotBlank()) {
                                Text(mainVm.x("gal.how"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(howPart)
                            }
                        }
                        is GalleryEntry.CropOrSeed -> {
                            val c = entry.crop
                            val s = locHelper?.localizedSeed(c, uiState.language) ?: c.seed
                            val disp = locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu
                            WikiPhotoBox(
                                wikiKey = c.wikiKey,
                                query = c.nameEn,
                                category = c.category,
                                isSeed = entry.isSeed,
                                fallbackEmoji = if (entry.isSeed) "🌰" else (AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌿"),
                                modifier = Modifier.fillMaxWidth().height(190.dp)
                            )
                            Text(mainVm.x("gal.what"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val rawCap = mainVm.x(if (entry.isSeed) "gal.cap.seed" else "gal.cap.plant")
                                .replace("{name}", "$disp (${c.nameEn})")
                                .replace("{season}", s.seasonGuj)
                                .replace("{care}", s.careGuj)
                                .replace("{harvest}", s.harvest)
                                .replace("{rate}", s.rate)
                                .replace("{look}", s.lookGuj)
                                .replace("{germ}", s.germ)
                            BulletListBlock(rawCap)
                            Text(mainVm.x("gal.how"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(mainVm.x(if (entry.isSeed) "gal.use.seed" else "gal.use.plant"))
                        }
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    if (entry is GalleryEntry.CropOrSeed) {
                        Button(
                            onClick = {
                                val cropEn = entry.crop.nameEn
                                activeEntry = null
                                onNavigate("full_guide:$cropEn")
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("📚 ${mainVm.x("t.fg")}")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (isSpeaking) {
                                    mainVm.stopSpeaking()
                                } else {
                                    val speakText = when (entry) {
                                        is GalleryEntry.Practice -> "${entry.title}. ${entry.desc}"
                                        is GalleryEntry.CropOrSeed -> {
                                            val c = entry.crop
                                            val s = locHelper?.localizedSeed(c, uiState.language) ?: c.seed
                                            "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu}. ${s.seasonGuj}. ${s.rate}"
                                        }
                                    }
                                    mainVm.speak(speakText)
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSpeaking) mainVm.tr("બંધ") else mainVm.x("v.on"))
                        }
                        TextButton(
                            onClick = { mainVm.stopSpeaking(); activeEntry = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(mainVm.tr("બંધ"))
                        }
                    }
                }
            }
        )
    }
}
