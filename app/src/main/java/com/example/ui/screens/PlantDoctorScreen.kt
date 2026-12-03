package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CropInfo
import com.example.data.payload.AppCatalogConstants
import com.example.data.remote.GeminiVisionResult
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.MedicineBottleAvatar
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.SmartPlantReportCard
import com.example.ui.components.WikiPhotoBox
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlin.math.roundToInt

@Composable
fun PlantDoctorScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    preselectedCropNameEn: String? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val crops by catalogVm.cropsFlow.collectAsStateWithLifecycle()
    val favorites by catalogVm.favoriteCropNames.collectAsStateWithLifecycle()
    val symptomReport by catalogVm.selectedSymptomReport.collectAsStateWithLifecycle()
    val leafBitmap by catalogVm.leafBitmap.collectAsStateWithLifecycle()
    val colorAnalysis by catalogVm.leafColorAnalysis.collectAsStateWithLifecycle()
    val geminiLoading by catalogVm.geminiVisionLoading.collectAsStateWithLifecycle()
    val geminiResult by catalogVm.geminiVisionResult.collectAsStateWithLifecycle()
    val smartReportLoading by catalogVm.smartReportLoading.collectAsStateWithLifecycle()
    val smartPlantReport by catalogVm.smartPlantReport.collectAsStateWithLifecycle()
    val history by catalogVm.diagnosisHistory.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCrop by remember(crops, preselectedCropNameEn) {
        mutableStateOf(
            crops.firstOrNull { it.nameEn == preselectedCropNameEn } ?: crops.firstOrNull()
        )
    }
    var selectedSymptomKey by remember { mutableStateOf("") }
    var photoCropHint by remember { mutableStateOf("") }
    var showCamera by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
        else mainVm.showToast(mainVm.l3("કેમેરા પરવાનગી મળી નથી", "कैमरा अनुमति नहीं मिली", "Camera permission denied"))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            catalogVm.analyzeLeafUri(uri, photoCropHint, uiState.language, locHelper)
        }
    }

    if (showCamera) {
        CameraCaptureDialog(
            initialFrontCamera = false,
            onCaptured = { uri ->
                showCamera = false
                catalogVm.analyzeLeafUri(uri, photoCropHint, uiState.language, locHelper)
            },
            onError = { msg ->
                showCamera = false
                mainVm.showToast(msg)
            },
            onDismiss = { showCamera = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🩺 ${mainVm.tr("પાક રોગ નિદાન")} — Plant Doctor",
                onBack = onBack
            )
        }

        item {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("🩺 ${mainVm.l3("લક્ષણ", "लक्षण", "Symptoms")}") },
                    modifier = Modifier.testTag("doctor_tab_symptoms")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("📸 ${mainVm.l3("ફોટો સ્કેન", "फोटो स्कैन", "Photo Scan")}") },
                    modifier = Modifier.testTag("doctor_tab_photo")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("📜 ${history.size}") },
                    modifier = Modifier.testTag("doctor_tab_history")
                )
            }
        }

        if (selectedTab == 0) {
            item {
                SectionCard {
                    AppDropdownSelector(
                        label = "🌱 ${mainVm.tr("૧. પાક પસંદ કરો")}",
                        items = crops,
                        selectedItem = selectedCrop,
                        itemLabel = { c -> "${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})" },
                        onSelect = { selectedCrop = it },
                        testTag = "doctor_crop_dropdown"
                    )
                    selectedCrop?.let { c ->
                        Spacer(modifier = Modifier.height(10.dp))
                        WikiPhotoBox(
                            wikiKey = c.wikiKey,
                            query = c.nameEn,
                            category = c.category,
                            fallbackEmoji = AppCatalogConstants.CATEGORY_EMOJI[c.category] ?: "🌱",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "🔍 ${mainVm.tr("૨. લક્ષણ પસંદ કરો")}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val symEntries = AppCatalogConstants.SYMPTOM_LABELS_GU.entries.toList()
                    symEntries.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { (key, guLabel) ->
                                FilterChip(
                                    selected = selectedSymptomKey == key,
                                    onClick = { selectedSymptomKey = key },
                                    label = { Text(mainVm.tr(guLabel), maxLines = 2) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("doctor_symptom_$key")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val c = selectedCrop
                            if (c == null || selectedSymptomKey.isBlank()) {
                                mainVm.showToast(mainVm.tr("કૃપા કરીને પહેલા પાક અને લક્ષણ બંને પસંદ કરો!"))
                            } else {
                                catalogVm.diagnoseBySymptom(c, selectedSymptomKey, uiState.language, locHelper)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("doctor_diagnose_button")
                    ) {
                        Text("⚡ ${mainVm.tr("નિદાન અને ઉપચાર જુઓ")}")
                    }
                }
            }

            symptomReport?.let { rep ->
                item {
                    val s = rep.symptom
                    val c = rep.crop
                    val isFav = favorites.contains(c.nameEn)
                    val med = rep.matchedMedicine
                    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                        Text(
                            text = "📋 ${locHelper?.cropDisplayName(c, uiState.language) ?: c.nameGu} (${c.nameEn})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("📌 ${mainVm.tr(s.problemGu)} (${s.problem})", fontWeight = FontWeight.SemiBold)
                        Text("⚠️ ${mainVm.l3("તીવ્રતા", "तीव्रता", "Severity")}: ${mainVm.tr(s.severity)} | 📅 ${mainVm.tr(c.season)}")
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("🏡 ${mainVm.tr("ઘરેલું ઉપાય")}: ${mainVm.tr(s.home)}")
                                Text("💰 ${mainVm.tr(s.homeCost)}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("💊 ${mainVm.tr("બજારની દવા")}: ${mainVm.tr(s.market)}")
                                Text("💰 ${mainVm.tr(s.marketCost)}", style = MaterialTheme.typography.labelMedium)
                                if (med != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        MedicineBottleAvatar(med.typeGu, med.nameEn)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(med.nameEn, fontWeight = FontWeight.Bold)
                                            Text("${mainVm.tr(med.nameGu)} • ₹${med.price100}/100ml")
                                            Text("${mainVm.tr(med.safety)} | Wait ${med.waitDays}d", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(
                                        onClick = {
                                            catalogVm.addToCart(med.nameEn)
                                            mainVm.showToast("🛒 ${mainVm.tr("કાર્ટમાં ઉમેર્યું")}")
                                        },
                                        modifier = Modifier.testTag("doctor_add_cart_button")
                                    ) {
                                        Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(mainVm.tr("કાર્ટમાં ઉમેરો"))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("🛡️ ${mainVm.tr("નિવારણ")}: ${mainVm.tr(s.prevention)}")
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { catalogVm.toggleFavoriteCrop(c.nameEn) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(if (isFav) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isFav) mainVm.l3("ફેવરિટ ✓", "पसंदीदा ✓", "Favorited") else mainVm.tr("ફેવરિટ"))
                            }
                            OutlinedButton(
                                onClick = { AndroidIntentHelpers.shareText(context, "Plant Doctor Report", rep.shareText) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(mainVm.l3("શેર", "शेयर", "Share"))
                            }
                        }
                    }
                }
            }
        } else if (selectedTab == 1) {
            item {
                SectionCard {
                    Image(
                        painter = painterResource(R.drawable.img_plant_doctor),
                        contentDescription = "Leaf inspection",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = photoCropHint,
                        onValueChange = { photoCropHint = it },
                        label = { Text(mainVm.l3("પાકનું નામ (વૈકલ્પિક)", "फसल का नाम (वैकल्पिक)", "Crop name (optional)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("doctor_photo_crop_hint")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (granted) showCamera = true else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("doctor_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("કેમેરા", "कैमरा", "Camera"))
                        }
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("doctor_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("ગેલેરી", "गैलरी", "Gallery"))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = mainVm.l3(
                            "ફોટો લેતા જ ફોનમાં HSV રંગ-વિશ્લેષણ ઑફલાઇન થાય છે.",
                            "फोटो लेते ही फोन में HSV रंग-विश्लेषण ऑफलाइन होता है।",
                            "On-device HSV pixel colour analysis runs instantly offline on your leaf photo."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            leafBitmap?.let { bmp ->
                item {
                    SectionCard {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Captured leaf preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }
            }

            colorAnalysis?.let { ca ->
                item {
                    if (ca.isUnclear) {
                        SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)) {
                            Text(
                                text = "🚫 ${mainVm.l3("ફક્ત છોડના પાન સ્કેન કરો", "केवल पौधे के पत्ते स्कैन करें", "Only Plant Leaves Can Be Scanned")}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ca.findings.forEach { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (granted) showCamera = true else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("doctor_retake_leaf_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("📸 ${mainVm.l3("ફરી છોડના પાનનો ફોટો લો", "पत्ते की फोटो फिर से लें", "Retake Leaf Photo")}")
                            }
                        }
                    } else {
                        SectionCard {
                            Text(
                                text = "🔬 ${mainVm.l3("ફોનમાં થયેલું રંગ-વિશ્લેષણ", "फोन में हुआ रंग-विश्लेषण", "On-Phone Colour Analysis")}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ColorBarRow("🟢 ${mainVm.l3("લીલું", "हरा", "Green")}", ca.greenRatio, Color(0xFF2D9D5F))
                            ColorBarRow("🟡 ${mainVm.l3("પીળું", "पीला", "Yellow")}", ca.yellowRatio, Color(0xFFE9C46A))
                            ColorBarRow("🟤 ${mainVm.l3("ભૂરું", "भूरा", "Brown")}", ca.brownRatio, Color(0xFF8D5524))
                            ColorBarRow("⚪ ${mainVm.l3("સફેદ", "सफेद", "White")}", ca.whiteRatio, Color(0xFF9E9E9E))
                            ColorBarRow("🟣 ${mainVm.l3("લાલાશ/જાંબલી", "लाली/बैंगनी", "Red/Purple")}", ca.redPurpleRatio, Color(0xFF8E24AA))
                            Spacer(modifier = Modifier.height(8.dp))
                            ca.findings.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            if (ca.actions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("🛠️ ${mainVm.l3("શું કરવું", "क्या करें", "Recommended Actions")}:", fontWeight = FontWeight.Bold)
                                ca.actions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    catalogVm.refreshSmartPlantReport(photoCropHint, uiState.language, locHelper)
                                },
                                enabled = !smartReportLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("doctor_smart_report_button")
                            ) {
                                if (smartReportLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("✨ ${mainVm.l3("લાઇવ ઇન્ટરનેટ કલરફુલ રિપોર્ટ", "लाइव इंटरनेट कलरफुल रिपोर्ट", "Live Plant Health Report")}")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { catalogVm.runGeminiVisionReport(photoCropHint, uiState.language) },
                                enabled = !geminiLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("doctor_gemini_vision_button")
                            ) {
                                if (geminiLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("🤖 ${mainVm.l3("Gemini AI વિઝન (વૈકલ્પિક)", "Gemini AI विजन (वैकल्पिक)", "Gemini AI Vision (Optional)")}")
                            }
                        }
                    }
                }
            }

            if (smartReportLoading && smartPlantReport == null) {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = mainVm.l3(
                                    "લાઇવ હવામાન, દવા અને છોડનો ઇન્ટરનેટ રિપોર્ટ તૈયાર થઈ રહ્યો છે...",
                                    "लाइव मौसम, दवा और पौधे की इंटरनेट रिपोर्ट तैयार हो रही है...",
                                    "Building live weather, treatment & botanical report..."
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            smartPlantReport?.let { rep ->
                item {
                    SmartPlantReportCard(
                        report = rep,
                        lang = uiState.language,
                        locHelper = locHelper,
                        onAddToCart = { medName ->
                            catalogVm.addToCart(medName)
                            mainVm.showToast("🛒 ${mainVm.tr("કાર્ટમાં ઉમેર્યું")}")
                        },
                        onSpeakReport = { text -> mainVm.speak(text) },
                        onRefresh = { catalogVm.refreshSmartPlantReport(photoCropHint, uiState.language, locHelper) }
                    )
                }
            }

            geminiResult?.let { gr ->
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                        when (gr) {
                            is GeminiVisionResult.Success -> {
                                Text("🤖 Gemini AI Vision", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(gr.reportMarkdown, style = MaterialTheme.typography.bodyMedium)
                            }
                            is GeminiVisionResult.Error -> {
                                Text("⚠️ ${gr.message}", color = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = mainVm.l3(
                                        "ઉપરનો લાઇવ ઇન્ટરનેટ રિપોર્ટ કોઈપણ ટોકન વગર પૂરો અને સચોટ ચાલે છે.",
                                        "ऊपर वाली लाइव इंटरनेट रिपोर्ट बिना किसी टोकन के पूरी और सही काम करती है।",
                                        "Use the Live Plant Health Report above — it works cleanly without any App Check token."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                if (history.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { catalogVm.clearDiagnosisHistory() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("🗑️ ${mainVm.tr("ઇતિહાસ સાફ")}")
                    }
                } else {
                    Text(mainVm.tr("હજી કોઈ નિદાન નથી"))
                }
            }
            items(history, key = { it.id }) { h ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${h.cropNameLocal} (${h.cropNameEn})", fontWeight = FontWeight.Bold)
                            Text(h.symptomLabel, style = MaterialTheme.typography.bodySmall)
                            Text("${mainVm.tr(h.severity)}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = { catalogVm.deleteDiagnosisHistory(h.id) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete history")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorBarRow(label: String, ratio: Float, color: Color) {
    val pct = (ratio * 100f).roundToInt().coerceIn(0, 100)
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$pct%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (pct / 100f).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
