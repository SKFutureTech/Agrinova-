package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CropInfo
import com.example.data.model.MedicineInfo
import com.example.data.payload.AppCatalogConstants
import com.example.domain.calculators.FarmCalculators
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.BulletListBlock
import com.example.ui.components.MedicineBottleAvatar
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.WikiPhotoBox
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.Calendar

@Composable
fun CropsCatalogScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    seedsMode: Boolean = false,
    onOpenDoctorForCrop: (String) -> Unit,
    onOpenFullGuide: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val favorites by catalogVm.favoriteCropNames.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var activeCrop by remember { mutableStateOf<CropInfo?>(null) }

    val filtered = remember(crops, query, selectedCategory, uiState.language) {
        val q = query.trim().lowercase()
        crops.filter { c ->
            val catOk = selectedCategory == "ALL" || c.category == selectedCategory
            if (!catOk) return@filter false
            if (q.isEmpty()) return@filter true
            c.nameEn.lowercase().contains(q) ||
                c.nameGu.lowercase().contains(q) ||
                c.nameHi.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(12.dp))
        ScreenTopBar(
            title = if (seedsMode) "🌰 ${mainVm.tr("બીજ સંગ્રહ")} (${crops.size})"
            else "🌱 ${mainVm.tr("પાક")} (${crops.size})",
            onBack = onBack
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = {
                Text(
                    if (seedsMode) mainVm.tr("બીજ શોધો")
                    else mainVm.tr("પાક શોધો (Neem / લીમડો)")
                )
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(if (seedsMode) "seeds_search_input" else "crops_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        val categoryCounts = remember(crops) { crops.groupingBy { it.category }.eachCount() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == "ALL",
                onClick = { selectedCategory = "ALL" },
                label = { Text("🌍 ${mainVm.tr("બધા")} (${crops.size})") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            AppCatalogConstants.CATEGORY_ORDER.forEach { cat ->
                val count = categoryCounts[cat] ?: 0
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = {
                        Text("${AppCatalogConstants.CATEGORY_EMOJI[cat] ?: ""} ${locHelper?.categoryLabel(cat, uiState.language) ?: cat} ($count)")
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(mainVm.tr(if (seedsMode) "કોઈ બીજ મળ્યું નહીં" else "કોઈ પાક મળ્યો નહીં"))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(bottom = 84.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.nameEn }) { c ->
                    val disp = locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu
                    val s = locHelper?.localizedSeed(c, uiState.language) ?: c.seed
                    val isFav = favorites.contains(c.nameEn)
                    Card(
                        onClick = { activeCrop = c },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("crop_card_${c.nameEn}")
                    ) {
                        Column {
                            WikiPhotoBox(
                                wikiKey = c.wikiKey,
                                query = c.nameEn,
                                category = c.category,
                                isSeed = seedsMode,
                                fallbackEmoji = if (seedsMode) "🌰" else (AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌱"),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(108.dp)
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = (if (isFav && !seedsMode) "⭐ " else "") + disp,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (seedsMode) s.rate else c.nameEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    activeCrop?.let { c ->
        val disp = locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu
        val s = locHelper?.localizedSeed(c, uiState.language) ?: c.seed
        val isFav = favorites.contains(c.nameEn)
        val farmQty = FarmCalculators.calculateSeedQuantityForAcres(c.seed.rate, uiState.profile.acres)

        AlertDialog(
            onDismissRequest = { activeCrop = null },
            title = { Text("$disp (${c.nameEn}) ${s.special}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WikiPhotoBox(
                        wikiKey = c.wikiKey,
                        query = c.nameEn,
                        category = c.category,
                        isSeed = seedsMode,
                        fallbackEmoji = if (seedsMode) "🌰" else (AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌱"),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("🌰 ${mainVm.tr("બીજ")}: ${s.seedGuj}")
                    Text("👁️ ${mainVm.tr("દેખાવ")}: ${s.lookGuj}")
                    Text("⚖️ ${mainVm.tr("બીજ દર")}: ${s.rate}")
                    if (farmQty.isNotBlank()) {
                        Text(
                            text = "🌾 ${mainVm.tr("તમારા ખેતર માટે જથ્થો")}: $farmQty",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text("⏱️ ${mainVm.tr("ઉગવાનો સમય")}: ${s.germ}")
                    Text("📅 ${mainVm.tr("વાવેતર સમય")}: ${s.seasonGuj}")
                    if (!seedsMode) {
                        Text("🌾 ${mainVm.tr("લણણી")}: ${s.harvest}")
                        Text("💧 ${mainVm.tr("સંભાળ")}: ${s.careGuj}")
                        Text("📖 ${mainVm.tr("પદ્ધતિ")}: ${s.methodGuj}")
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val name = c.nameEn
                            activeCrop = null
                            onOpenDoctorForCrop(name)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🩺 ${mainVm.tr("આ પાકનું નિદાન કરો")}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val name = c.nameEn
                                activeCrop = null
                                onOpenFullGuide(name)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📚 Guide")
                        }
                        OutlinedButton(
                            onClick = { catalogVm.toggleFavoriteCrop(c.nameEn) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (isFav) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFav) mainVm.l3("ફેવરિટ ✓", "पसंदीदा ✓", "Saved") else mainVm.tr("ફેવરિટ"))
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { activeCrop = null }) {
                    Text(mainVm.tr("બંધ"))
                }
            }
        )
    }
}

@Composable
fun MedicinesShopScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val meds by catalogVm.medicinesFlow.collectAsStateWithLifecycle()
    val cartItems by catalogVm.cartItems.collectAsStateWithLifecycle()
    val cartTotal by catalogVm.cartTotalRupees.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()

    var selectedType by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var showCartModal by remember { mutableStateOf(false) }

    val totalCount = cartItems.sumOf { it.quantity }
    val medTypes = remember(meds) {
        listOf("કીટકનાશક", "ફૂગનાશક", "નીંદણનાશક", "માટી સુધારક") +
            meds.map { it.typeGu }.distinct().filterNot { it in listOf("કીટકનાશક", "ફૂગનાશક", "નીંદણનાશક", "માટી સુધારક") }
    }

    val filtered = remember(meds, selectedType, search) {
        val q = search.trim().lowercase()
        meds.filter { m ->
            (selectedType == "ALL" || m.typeGu == selectedType) &&
                (q.isEmpty() || m.nameEn.lowercase().contains(q) || m.nameGu.lowercase().contains(q) || m.target.lowercase().contains(q))
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(12.dp))
        ScreenTopBar(
            title = "💊 ${mainVm.tr("દવા દુકાન")} (${meds.size})",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { showCartModal = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("meds_open_cart_button")
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = "Cart", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("$totalCount")
                }
            }
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = { Text(mainVm.l3("દવા કે જીવાત શોધો", "दवा या कीट खोजें", "Search medicine or pest")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("meds_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == "ALL",
                onClick = { selectedType = "ALL" },
                label = { Text("🏪 ${mainVm.tr("બધા")}") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            medTypes.forEach { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    label = { Text("${AppCatalogConstants.MEDICINE_TYPE_EMOJI[t] ?: "🧪"} ${mainVm.tr(t)}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.nameEn }) { m ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MedicineBottleAvatar(m.typeGu, m.nameEn)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.nameEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = locHelper?.medicineDisplayName(m, uiState.language) ?: m.nameGu,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("${mainVm.tr(m.typeGu)} | ${mainVm.tr("ડોઝ")}: ${mainVm.tr(m.dosage)}", style = MaterialTheme.typography.bodySmall)
                            Text("🎯 ${mainVm.tr(m.target)}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "₹${m.price100}/100ml | ₹${m.price1L}/1L • ${mainVm.tr(m.safety)} | ${mainVm.tr("રાહ")} ${m.waitDays} ${mainVm.tr("દિવસ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    catalogVm.addToCart(m.nameEn)
                                    mainVm.showToast("🛒 ${mainVm.tr("કાર્ટમાં ઉમેર્યું")}")
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("med_add_${m.nameEn}")
                            ) {
                                Text("🛒 ${mainVm.tr("ઉમેરો")}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCartModal) {
        val medMap = remember(meds) { meds.associateBy { it.nameEn } }
        AlertDialog(
            onDismissRequest = { showCartModal = false },
            title = { Text("🛒 ${mainVm.tr("ખરીદી કાર્ટ")} ($totalCount)") },
            text = {
                if (cartItems.isEmpty()) {
                    Text(mainVm.tr("કાર્ટ ખાલી છે"))
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cartItems.forEach { ci ->
                            val price = (medMap[ci.medicineNameEn]?.price100 ?: 0) * ci.quantity
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("${ci.medicineNameEn} × ${ci.quantity}", modifier = Modifier.weight(1f))
                                Text("₹$price", fontWeight = FontWeight.Bold)
                                IconButton(onClick = { catalogVm.removeFromCart(ci.medicineNameEn) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove item")
                                }
                            }
                        }
                        Text(
                            text = "${mainVm.tr("કુલ")}: ₹$cartTotal (100ml)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cartItems.isNotEmpty()) {
                        OutlinedButton(onClick = {
                            val listText = cartItems.joinToString("\n") { "${it.medicineNameEn} x${it.quantity}" }
                            AndroidIntentHelpers.shareText(context, "AgriNova Cart", "AgriNova Cart (Est ₹$cartTotal):\n$listText")
                        }) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(mainVm.l3("શેર", "शेयर", "Share"))
                        }
                        OutlinedButton(onClick = { catalogVm.clearCart() }) {
                            Text(mainVm.tr("ખાલી કરો"))
                        }
                    }
                    Button(onClick = { showCartModal = false }) {
                        Text(mainVm.tr("બંધ"))
                    }
                }
            }
        )
    }
}

@Composable
fun FullCropGuideScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    initialCropNameEn: String? = null,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val sortedCrops = remember(crops, uiState.language) {
        crops.sortedBy { locHelper?.cropDisplayName(it, uiState.language) ?: it.nameEn }
    }
    var selected by remember(sortedCrops, initialCropNameEn) {
        mutableStateOf(sortedCrops.firstOrNull { it.nameEn == initialCropNameEn } ?: sortedCrops.firstOrNull { it.nameEn == "Wheat" } ?: sortedCrops.firstOrNull())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = "📚 ${mainVm.x("t.fg")}", onBack = onBack)
        }
        item {
            SectionCard {
                AppDropdownSelector(
                    label = "🌱 ${mainVm.x("fg.pick")}",
                    items = sortedCrops,
                    selectedItem = selected,
                    itemLabel = { c -> "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})" },
                    onSelect = { selected = it },
                    testTag = "full_guide_crop_dropdown"
                )
                selected?.let { c ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        WikiPhotoBox(
                            wikiKey = c.wikiKey,
                            query = c.nameEn,
                            category = c.category,
                            modifier = Modifier.weight(1f).height(120.dp)
                        )
                        WikiPhotoBox(
                            wikiKey = c.wikiKey,
                            query = c.nameEn,
                            category = c.category,
                            isSeed = true,
                            fallbackEmoji = "🌰",
                            modifier = Modifier.weight(1f).height(120.dp)
                        )
                    }
                }
            }
        }

        selected?.let { c ->
            val catKey = AppCatalogConstants.FG_CATEGORY_KEYS[c.category] ?: "tree"
            val s = locHelper?.localizedSeed(c, uiState.language) ?: c.seed
            val fertList = uiState.payload?.fertNpk?.get(c.nameEn)
            val npkText = if (fertList != null && fertList.size >= 3) {
                "NPK ${fertList.joinToString("-")} ${mainVm.x("fg.acre")}"
            } else {
                mainVm.x("fg.npk.$catKey")
            }
            fun interp(key: String): String {
                return mainVm.x(key)
                    .replace("{seed}", s.seedGuj)
                    .replace("{rate}", s.rate)
                    .replace("{germ}", s.germ)
                    .replace("{season}", s.seasonGuj)
                    .replace("{method}", s.methodGuj)
                    .replace("{care}", s.careGuj)
                    .replace("{harvest}", s.harvest)
                    .replace("{npk}", npkText)
            }
            val sections = listOf(
                "fg.h1" to "fg.1.$catKey",
                "fg.h2" to "fg.2",
                "fg.h3" to "fg.3",
                "fg.h4" to "fg.4.$catKey",
                "fg.h5" to "fg.5",
                "fg.h6" to "fg.6",
                "fg.h7" to "fg.7.$catKey",
                "fg.h8" to "fg.8"
            )
            items(sections) { (headKey, bodyKey) ->
                SectionCard {
                    Text(mainVm.x(headKey), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    BulletListBlock(interp(bodyKey))
                }
            }
        }
    }
}

@Composable
fun CropRotationScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    onOpenFullGuide: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val sorted = remember(crops, uiState.language) {
        crops.sortedBy { locHelper?.cropDisplayName(it, uiState.language) ?: it.nameEn }
    }
    var selected by remember(sorted) {
        mutableStateOf(sorted.firstOrNull { it.nameEn == "Wheat" } ?: sorted.firstOrNull())
    }
    val curMonth = remember { Calendar.getInstance().get(Calendar.MONTH) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "🔄 ${mainVm.x("t.rot")}", onBack = onBack) }
        item {
            SectionCard {
                AppDropdownSelector(
                    label = "🌱 ${mainVm.x("rot.pick")}",
                    items = sorted,
                    selectedItem = selected,
                    itemLabel = { c -> "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})" },
                    onSelect = { selected = it },
                    testTag = "rotation_crop_dropdown"
                )
            }
        }
        selected?.let { c ->
            val catKey = AppCatalogConstants.FG_CATEGORY_KEYS[c.category] ?: "tree"
            val nextCategories = AppCatalogConstants.ROTATION_MAP[c.category].orEmpty()
            val suggestions = crops.filter { x ->
                x.category in nextCategories && x.nameEn != c.nameEn && (
                    FarmCalculators.isInSeason(x.season, curMonth) ||
                        FarmCalculators.isInSeason(x.season, (curMonth + 1) % 12) ||
                        FarmCalculators.isInSeason(x.season, (curMonth + 2) % 12)
                    )
            }.take(16)

            item {
                SectionCard {
                    Text(mainVm.x("rot.why"), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(mainVm.x("rot.$catKey"))
                }
            }
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                    Text("✅ ${mainVm.x("rot.next")}", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        nextCategories.joinToString(" • ") { cat ->
                            "${AppCatalogConstants.CATEGORY_EMOJI[cat] ?: ""} ${locHelper?.categoryLabel(cat, uiState.language) ?: cat}"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("⚠️ ${mainVm.x("rot.avoid")}", fontWeight = FontWeight.Bold)
                    Text("${AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: ""} ${locHelper?.categoryLabel(c.category, uiState.language) ?: c.category}")
                }
            }
            item {
                Text("🌾 ${mainVm.x("rot.sug")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (suggestions.isEmpty()) {
                item { Text(mainVm.x("rot.none")) }
            } else {
                items(suggestions, key = { it.nameEn }) { sug ->
                    Surface(
                        onClick = { onOpenFullGuide(sug.nameEn) },
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            WikiPhotoBox(
                                wikiKey = sug.wikiKey,
                                query = sug.nameEn,
                                category = sug.category,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(locHelper?.cropDisplayName(sug, uiState.language) ?: sug.nameGu, fontWeight = FontWeight.Bold)
                                Text(mainVm.tr(sug.seed.seasonGuj), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
