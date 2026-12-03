package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.FarmerProfile
import com.example.data.payload.AppCatalogConstants
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.PostMediaHelper
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.CommunityProfileViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun KisanCardScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    communityVm: CommunityProfileViewModel,
    cloudVm: CloudCommunityViewModel? = null,
    onOpenProfile: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prof = uiState.profile
    val badge = AppCatalogConstants.badgeFor(uiState.points)

    var showBackSide by remember { mutableStateOf(false) }
    var showSelfieCam by remember { mutableStateOf(false) }
    var villageEdit by remember(prof.village) { mutableStateOf(prof.village) }
    var talukaEdit by remember(prof.taluka) { mutableStateOf(prof.taluka) }
    var districtEdit by remember(prof.district) { mutableStateOf(prof.district) }
    var mobileEdit by remember(prof.mobile) { mutableStateOf(prof.mobile) }
    var bloodEdit by remember(prof.bloodGroup) { mutableStateOf(prof.bloodGroup) }
    var cropsEdit by remember(prof.cropsCultivated) { mutableStateOf(prof.cropsCultivated) }

    fun applyPickedAvatar(uri: Uri) {
        scope.launch {
            val saved = communityVm.persistPickedImageToInternal(uri, "avatar")
            val thumb = PostMediaHelper.encodeImageUriToBase64(context, uri, maxDimension = 240, maxBase64Chars = 70_000)
            if (saved != null) {
                val updated = prof.copy(avatarUri = saved)
                if (cloudVm != null) {
                    cloudVm.syncProfileAndBackup(
                        updatedProfile = updated,
                        points = uiState.points,
                        avatarData = thumb,
                        successMsg = mainVm.l3("ફોટો અપડેટ થયો", "फोटो अपडेट हुआ", "Profile photo updated")
                    )
                } else {
                    communityVm.saveProfile(updated, thumb)
                }
            }
        }
    }

    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showSelfieCam = true else mainVm.showToast("Camera permission denied")
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) applyPickedAvatar(uri)
    }

    if (showSelfieCam) {
        CameraCaptureDialog(
            initialFrontCamera = true,
            onCaptured = { uri ->
                showSelfieCam = false
                applyPickedAvatar(uri)
            },
            onError = { showSelfieCam = false; mainVm.showToast(it) },
            onDismiss = { showSelfieCam = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🪪 ${mainVm.l3("ડિજિટલ કિસાન કાર્ડ", "डिजिटल किसान कार्ड", "Digital Kisan Card")}",
                onBack = onBack,
                trailing = {
                    if (onOpenProfile != null) {
                        OutlinedButton(
                            onClick = onOpenProfile,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("kisan_card_edit_profile_button")
                        ) {
                            Text("👤 ${mainVm.l3("પ્રોફાઇલ", "प्रोफ़ाइल", "Profile")}", fontSize = 12.sp)
                        }
                    }
                }
            )
        }
        item {
            Surface(
                onClick = { showBackSide = !showBackSide },
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp)
                    .testTag("kisan_card_preview")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0B3D2E), Color(0xFF1B5E20), Color(0xFF2D6A4F))
                            )
                        )
                        .padding(18.dp)
                ) {
                    if (!showBackSide) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("🌾 AGRINOVA KISAN ID", color = Color(0xFFFFD166), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(prof.farmerId.ifBlank { "KJR-100001" }, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (prof.avatarUri.isNotBlank()) {
                                        AsyncImage(model = Uri.parse(prof.avatarUri), contentDescription = "Kisan Photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text("👨‍🌾", fontSize = 36.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(prof.name.ifBlank { "Farmer" }, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("🏡 ${prof.village}${if (prof.district.isNotBlank()) ", ${prof.district}" else ""}", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                                    Text("📍 ${prof.state}, ${prof.country}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                    Text("🌾 ${prof.bigha} Bigha (${String.format(Locale.US, "%.1f", prof.acres)} ac)", color = Color(0xFFFFD166), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(badge.label(uiState.language), color = Color.White, fontSize = 12.sp)
                                Text(mainVm.l3("પાછળ જોવા ટેપ કરો ↻", "पीछे देखने टैप करें ↻", "Tap to flip ↻"), color = Color(0xFFFFD166), fontSize = 11.sp)
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Text("AgriNova Farmer Identity — Back", color = Color(0xFFFFD166), fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Taluka: ${prof.taluka.ifBlank { "-" }} | District: ${prof.district.ifBlank { "-" }}", color = Color.White, fontSize = 13.sp)
                                Text("Crops: ${prof.cropsCultivated.ifBlank { "-" }}", color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("Blood Group: ${prof.bloodGroup.ifBlank { "-" }} | Mobile: ${prof.mobile.ifBlank { "-" }}", color = Color.White, fontSize = 13.sp)
                                Text("Issued: ${prof.cardIssuedDate.ifBlank { "2026" }} | Kisan Helpline: 1800-180-1551", color = Color(0xFFFFD166), fontSize = 12.sp)
                            }
                            Text(mainVm.l3("આગળ જોવા ટેપ કરો ↻", "आगे देखने टैप करें ↻", "Tap to flip ↻"), color = Color(0xFFFFD166), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) showSelfieCam = true else camPerm.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(mainVm.l3("સેલ્ફી", "सेल्फी", "Selfie"))
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(mainVm.l3("ફોટો", "फोटो", "Photo"))
                }
                Button(
                    onClick = {
                        scope.launch {
                            val file = renderKisanCardPng(context, prof, badge.label(uiState.language))
                            if (file != null) AndroidIntentHelpers.shareImageFile(context, file, "Share Kisan Card")
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("kisan_card_share_png")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PNG")
                }
            }
        }
        item {
            SectionCard {
                Text("✏️ ${mainVm.l3("કાર્ડ વિગત અપડેટ કરો", "कार्ड विवरण अपडेट करें", "Update Card Details")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = villageEdit, onValueChange = { villageEdit = it }, label = { Text(mainVm.tr("ગામ")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = talukaEdit, onValueChange = { talukaEdit = it }, label = { Text(mainVm.l3("તાલુકો", "तहसील", "Taluka")) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = districtEdit, onValueChange = { districtEdit = it }, label = { Text(mainVm.l3("જિલ્લો", "जिला", "District")) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bloodEdit, onValueChange = { bloodEdit = it }, label = { Text("Blood Group") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = mobileEdit, onValueChange = { mobileEdit = it }, label = { Text("Mobile (Private Card Only)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = cropsEdit, onValueChange = { cropsEdit = it }, label = { Text(mainVm.l3("મુખ્ય પાક", "मुख्य फसलें", "Crops Cultivated")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        communityVm.saveProfile(
                            prof.copy(
                                village = villageEdit.trim(),
                                taluka = talukaEdit.trim(),
                                district = districtEdit.trim(),
                                mobile = mobileEdit.trim(),
                                bloodGroup = bloodEdit.trim(),
                                cropsCultivated = cropsEdit.trim()
                            )
                        )
                        mainVm.showToast("✅ ${mainVm.l3("કિસાન કાર્ડ અપડેટ થયું", "किसान कार्ड अपडेट हुआ", "Kisan Card saved")}")
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("💾 ${mainVm.l3("સાચવો", "सहेजें", "Save Card Details")}") }
            }
        }
    }
}

private suspend fun renderKisanCardPng(context: Context, prof: FarmerProfile, badgeLabel: String): File? =
    withContext(Dispatchers.IO) {
        runCatching {
            val w = 1011
            val h = 638
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val bgPaint = Paint().apply {
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF0B3D2E.toInt(), 0xFF2D6A4F.toInt(), Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 36f, 36f, bgPaint)

            val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD166.toInt(); textSize = 30f; typeface = Typeface.DEFAULT_BOLD }
            val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 44f; typeface = Typeface.DEFAULT_BOLD }
            val whiteBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8F5E9.toInt(); textSize = 28f }

            c.drawText("AGRINOVA KISAN IDENTITY CARD", 48f, 76f, goldPaint)
            c.drawText(prof.farmerId.ifBlank { "KJR-100001" }, 740f, 76f, whiteBold.apply { textSize = 30f })

            if (prof.avatarUri.isNotBlank()) {
                runCatching {
                    val uri = Uri.parse(prof.avatarUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let { raw ->
                            val scaled = Bitmap.createScaledBitmap(raw, 190, 190, true)
                            c.drawBitmap(scaled, 48f, 130f, null)
                        }
                    }
                }
            }
            val tx = if (prof.avatarUri.isNotBlank()) 275f else 48f
            c.drawText(prof.name.ifBlank { "Kisan" }, tx, 185f, whiteBold.apply { textSize = 44f })
            c.drawText("Village: ${prof.village}, ${prof.district}", tx, 245f, whiteBody)
            c.drawText("State: ${prof.state}, ${prof.country}", tx, 292f, whiteBody)
            c.drawText("Land: ${prof.bigha} Bigha (${String.format(Locale.US, "%.1f", prof.acres)} Acres)", tx, 342f, goldPaint.apply { textSize = 26f })
            c.drawText("Crops: ${prof.cropsCultivated.ifBlank { "-" }}", 48f, 445f, whiteBody)
            c.drawText("Badge: $badgeLabel", 48f, 510f, whiteBody)
            c.drawText("Issued: ${prof.cardIssuedDate.ifBlank { "2026" }} | Helpline: 1800-180-1551", 48f, 578f, goldPaint.apply { textSize = 22f })

            val out = File(context.cacheDir, "kisan_card_${prof.farmerId.ifBlank { "id" }}.png")
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
            out
        }.getOrNull()
    }
