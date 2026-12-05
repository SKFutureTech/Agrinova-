package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.payload.AppCatalogConstants
import com.example.ui.components.AppDropdownSelector
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.PostMediaHelper
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.CommunityProfileViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    communityVm: CommunityProfileViewModel,
    cloudVm: CloudCommunityViewModel? = null,
    onNavigate: (String) -> Unit,
    onSignOut: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prof = uiState.profile
    val myCloud = if (cloudVm != null) {
        cloudVm.myPublicProfile.collectAsStateWithLifecycle().value
    } else null
    val cloudBusy = if (cloudVm != null) {
        cloudVm.busy.collectAsStateWithLifecycle().value
    } else false
    val cloudFeedback = if (cloudVm != null) {
        cloudVm.feedbackMessage.collectAsStateWithLifecycle().value
    } else null

    LaunchedEffect(cloudFeedback) {
        val msg = cloudFeedback
        if (!msg.isNullOrBlank() && cloudVm != null) {
            mainVm.showToast(msg)
            cloudVm.clearFeedback()
        }
    }

    val lockedFarmerId = prof.farmerId.ifBlank { "KJR-100001" }

    var name by remember(prof.name) { mutableStateOf(prof.name) }
    var username by remember(prof.username) { mutableStateOf(prof.username) }
    var village by remember(prof.village) { mutableStateOf(prof.village) }
    var taluka by remember(prof.taluka) { mutableStateOf(prof.taluka) }
    var district by remember(prof.district) { mutableStateOf(prof.district) }
    var state by remember(prof.state) { mutableStateOf(prof.state.ifBlank { "Gujarat" }) }
    var bighaText by remember(prof.bigha) { mutableStateOf(if (prof.bigha > 0) prof.bigha.toString() else "1.0") }
    var mobile by remember(prof.mobile) { mutableStateOf(prof.mobile) }
    var bloodGroup by remember(prof.bloodGroup) { mutableStateOf(prof.bloodGroup) }
    var crops by remember(prof.cropsCultivated) { mutableStateOf(prof.cropsCultivated) }
    var interests by remember(prof.farmingInterests) { mutableStateOf(prof.farmingInterests) }
    var experience by remember(prof.experienceYears) { mutableStateOf(prof.experienceYears) }
    var bio by remember(prof.bio) { mutableStateOf(prof.bio) }

    var showVillagePublic by remember(prof.showVillagePublic) { mutableStateOf(prof.showVillagePublic) }
    var showDistrictPublic by remember(prof.showDistrictPublic) { mutableStateOf(prof.showDistrictPublic) }
    var showCropsPublic by remember(prof.showCropsPublic) { mutableStateOf(prof.showCropsPublic) }
    var showExperiencePublic by remember(prof.showExperiencePublic) { mutableStateOf(prof.showExperiencePublic) }
    var role by remember(prof.role) { mutableStateOf(prof.role.ifBlank { "FARMER" }) }
    var officerSpecialty by remember(prof.officerSpecialty) { mutableStateOf(prof.officerSpecialty) }

    var avatarUri by remember(prof.avatarUri) { mutableStateOf(prof.avatarUri) }
    var pendingAvatarBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var showSelfieCamera by remember { mutableStateOf(false) }

    fun handlePickedAvatarUri(uri: Uri) {
        scope.launch {
            isProcessingPhoto = true
            val storedUri = PostMediaHelper.persistUriToInternalFile(context, uri, "avatar") ?: uri.toString()
            val thumb = PostMediaHelper.encodeImageUriToBase64(context, uri, maxDimension = 240, maxBase64Chars = 70_000)
            avatarUri = storedUri
            pendingAvatarBase64 = thumb
            isProcessingPhoto = false

            val updatedWithPhoto = prof.copy(
                farmerId = lockedFarmerId,
                name = name.trim().ifBlank { prof.name },
                username = username.trim(),
                village = village.trim(),
                taluka = taluka.trim(),
                district = district.trim(),
                state = state,
                bigha = bighaText.toDoubleOrNull()?.takeIf { it > 0 } ?: prof.bigha,
                mobile = mobile.trim(),
                bloodGroup = bloodGroup.trim(),
                cropsCultivated = crops.trim(),
                farmingInterests = interests.trim(),
                experienceYears = experience.trim(),
                bio = bio.trim(),
                avatarUri = storedUri,
                showVillagePublic = showVillagePublic,
                showDistrictPublic = showDistrictPublic,
                showCropsPublic = showCropsPublic,
                showExperiencePublic = showExperiencePublic,
                role = role,
                officerSpecialty = if (role == "OFFICER") officerSpecialty.trim() else ""
            )
            if (cloudVm != null) {
                cloudVm.syncProfileAndBackup(
                    updatedProfile = updatedWithPhoto,
                    points = uiState.points,
                    avatarData = thumb,
                    successMsg = mainVm.l3("ફોટો અપડેટ થયો", "फोटो अपडेट हुआ", "Profile photo updated")
                )
            } else {
                communityVm.saveProfile(updatedWithPhoto, thumb)
                mainVm.showToast("✅ ${mainVm.l3("ફોટો અપડેટ થયો", "फोटो अपडेट हुआ", "Profile photo updated")}")
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showSelfieCamera = true
        else mainVm.showToast(mainVm.l3("કેમેરા પરવાનગી જરૂરી છે", "कैमरा अनुमति आवश्यक है", "Camera permission denied"))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handlePickedAvatarUri(uri)
    }

    if (showSelfieCamera) {
        CameraCaptureDialog(
            initialFrontCamera = true,
            onCaptured = { uri ->
                showSelfieCamera = false
                handlePickedAvatarUri(uri)
            },
            onError = { err ->
                showSelfieCamera = false
                mainVm.showToast(err)
            },
            onDismiss = { showSelfieCamera = false }
        )
    }

    fun saveAllProfileChanges() {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            mainVm.showToast(
                mainVm.l3(
                    "કૃપા કરીને તમારું સાચું નામ લખો",
                    "कृपया अपना सही नाम दर्ज करें",
                    "Please enter your official name"
                )
            )
            return
        }
        val cleanUsername = username.trim().ifBlank {
            trimmedName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "kisan" }
        }
        val parsedBigha = bighaText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: prof.bigha.coerceAtLeast(1.0)
        val updated = prof.copy(
            farmerId = lockedFarmerId,
            name = trimmedName,
            username = cleanUsername,
            village = village.trim(),
            taluka = taluka.trim(),
            district = district.trim(),
            state = state.ifBlank { "Gujarat" },
            bigha = parsedBigha,
            mobile = mobile.trim(),
            bloodGroup = bloodGroup.trim(),
            cropsCultivated = crops.trim(),
            farmingInterests = interests.trim(),
            experienceYears = experience.trim(),
            bio = bio.trim(),
            avatarUri = avatarUri,
            showVillagePublic = showVillagePublic,
            showDistrictPublic = showDistrictPublic,
            showCropsPublic = showCropsPublic,
            showExperiencePublic = showExperiencePublic,
            role = role,
            officerSpecialty = if (role == "OFFICER") officerSpecialty.trim() else ""
        )
        if (cloudVm != null) {
            cloudVm.syncProfileAndBackup(
                updatedProfile = updated,
                points = uiState.points,
                avatarData = pendingAvatarBase64,
                successMsg = mainVm.l3("પ્રોફાઇલ સાચવ્યું અને અપડેટ થયું", "प्रोफाइल सहेजा और अपडेट किया गया", "Profile saved & synced")
            )
        } else {
            communityVm.saveProfile(updated, pendingAvatarBase64)
            mainVm.showToast("✅ ${mainVm.l3("પ્રોફાઇલ સાચવ્યું", "प्रोफाइल सहेजा गया", "Profile saved")}")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "👤 ${mainVm.l3("મારી પ્રોફાઇલ", "मेरी प्रोफाइल", "My Profile")}",
                onBack = onBack,
                trailing = {
                    OutlinedButton(
                        onClick = { onNavigate("kisan_card") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("profile_kisan_card_button")
                    ) {
                        Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ID Card", fontSize = 12.sp)
                    }
                }
            )
        }

        // Photo & Locked Farmer ID Card
        item {
            SectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            !pendingAvatarBase64.isNullOrBlank() -> {
                                Base64PhotoImage(
                                    base64Data = pendingAvatarBase64.orEmpty(),
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            avatarUri.isNotBlank() -> {
                                AsyncImage(
                                    model = Uri.parse(avatarUri),
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            !myCloud?.avatarData.isNullOrBlank() -> {
                                Base64PhotoImage(
                                    base64Data = myCloud?.avatarData.orEmpty(),
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> Text("👨‍🌾", fontSize = 38.sp)
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = name.ifBlank { prof.name.ifBlank { "Farmer" } },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "@${username.ifBlank { "kisan" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("profile_locked_farmer_id")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Locked Farmer ID",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$lockedFarmerId (${mainVm.l3("કાયમી ID", "स्थायी ID", "Locked ID")})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = mainVm.l3(
                        "🔒 તમારો KJR નંબર કાયમી છે અને બદલી શકાતો નથી. બાકીની બધી વિગતો અને ફોટો અહીં બદલી શકો છો.",
                        "🔒 आपका KJR किसान नंबर स्थायी है और बदला नहीं जा सकता। बाकी नाम, गांव, यूज़रनेम और फोटो सब यहाँ बदल सकते हैं।",
                        "🔒 Your KJR Farmer ID is permanent and locked. You can edit your official name, username, village, details, and photo below."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isProcessingPhoto) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Text(mainVm.l3("ફોટો તૈયાર થઈ રહ્યો છે...", "फोटो तैयार हो रही है...", "Updating photo..."), style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) showSelfieCamera = true else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = !cloudBusy && !isProcessingPhoto,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_camera_photo_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("સેલ્ફી લો", "सेल्फी लें", "Camera"))
                    }
                    OutlinedButton(
                        onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !cloudBusy && !isProcessingPhoto,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_gallery_photo_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("ગેલેરી ફોટો", "गैलरी फोटो", "Gallery"))
                    }
                }
            }
        }

        // Official Name, Username & Bio
        item {
            SectionCard {
                Text(
                    text = "🪪 ${mainVm.l3("ઓળખ અને નામ", "पहचान और नाम", "Identity & Name")}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = lockedFarmerId,
                    onValueChange = {},
                    enabled = false,
                    readOnly = true,
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Locked ID") },
                    label = { Text(mainVm.l3("ખેડૂત ID (લોક્ડ)", "किसान ID (लॉक्ड)", "Farmer ID (Locked)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_farmer_id_readonly")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(mainVm.l3("ઓફિશિયલ / પૂરું નામ *", "आधिकारिक / पूरा नाम *", "Official Full Name *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(mainVm.l3("યુઝરનેમ", "यूज़रनेम", "Username")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_username_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(mainVm.l3("તમારા વિશે (Bio)", "आपके बारे में (Bio)", "Bio / About Your Farm")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "🧑‍🏫 ${mainVm.l3("ભૂમિકા (Farmer / Krishi Officer)", "भूमिका (Farmer / Krishi Officer)", "Account Role")}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = role == "FARMER",
                        onClick = { role = "FARMER" },
                        label = { Text(mainVm.l3("👨‍🌾 ખેડૂત", "👨‍🌾 किसान", "👨‍🌾 Farmer")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_role_farmer")
                    )
                    FilterChip(
                        selected = role == "OFFICER",
                        onClick = { role = "OFFICER" },
                        label = { Text(mainVm.l3("🧑‍🏫 કૃષિ અધિકારી", "🧑‍🏫 कृषि अधिकारी", "🧑‍🏫 Krishi Officer")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_role_officer")
                    )
                }
                if (role == "OFFICER") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = officerSpecialty,
                        onValueChange = { officerSpecialty = it },
                        label = {
                            Text(
                                mainVm.l3(
                                    "કૃષિ વિષય / હોદ્દો",
                                    "कृषि विशेषज्ञता / पद",
                                    "Officer Specialty / Designation"
                                )
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_officer_specialty_input")
                    )
                }
            }
        }

        // Village, District, State & Farm Land
        item {
            SectionCard {
                Text(
                    text = "🏡 ${mainVm.l3("ગામ, જિલ્લો અને જમીન", "गाँव, ज़िला और ज़मीन", "Village, Location & Land")}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = village,
                        onValueChange = { village = it },
                        label = { Text(mainVm.l3("ગામનું નામ", "गाँव का नाम", "Village")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_village_input")
                    )
                    OutlinedTextField(
                        value = taluka,
                        onValueChange = { taluka = it },
                        label = { Text(mainVm.l3("તાલુકો", "तहसील", "Taluka")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_taluka_input")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(mainVm.l3("જિલ્લો", "ज़िला", "District")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_district_input")
                    )
                    OutlinedTextField(
                        value = bighaText,
                        onValueChange = { bighaText = it },
                        label = { Text(mainVm.l3("જમીન (વીઘા)", "ज़मीन (बीघा)", "Land (Bigha)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_bigha_input")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                AppDropdownSelector(
                    label = mainVm.l3("રાજ્ય", "राज्य", "State"),
                    items = AppCatalogConstants.MANDI_STATES,
                    selectedItem = state,
                    itemLabel = { it },
                    onSelect = { state = it },
                    testTag = "profile_state_dropdown"
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text(mainVm.l3("મોબાઇલ નં.", "मोबाइल नं.", "Mobile")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_mobile_input")
                    )
                    OutlinedTextField(
                        value = bloodGroup,
                        onValueChange = { bloodGroup = it },
                        label = { Text("Blood Group") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_blood_input")
                    )
                }
            }
        }

        // Crops, Interests & Privacy Controls
        item {
            SectionCard {
                Text(
                    text = "🌾 ${mainVm.l3("ખેતી વિગત અને ગોપનીયતા", "खेती विवरण और गोपनीयता", "Farming Details & Privacy")}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = crops,
                    onValueChange = { crops = it },
                    label = { Text(mainVm.l3("ઉગાડતા પાક", "उगाई जाने वाली फसलें", "Crops Cultivated")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_crops_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = interests,
                    onValueChange = { interests = it },
                    label = { Text(mainVm.l3("રસના વિષયો", "रुचियाँ", "Farming Interests")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_interests_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = experience,
                    onValueChange = { experience = it },
                    label = { Text(mainVm.l3("ખેતી અનુભવ (વર્ષ)", "खेती अनुभव (वर्ष)", "Farming Experience (Years)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_experience_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("🔒 ${mainVm.l3("જાહેર ગોપનીયતા", "सार्वजनिक गोपनीयता", "Public Network Visibility")}", fontWeight = FontWeight.SemiBold)
                ProfileSwitchRow(mainVm.l3("ગામ બતાવો", "गाँव दिखाएं", "Show Village Publicly"), showVillagePublic) { showVillagePublic = it }
                ProfileSwitchRow(mainVm.l3("જિલ્લો બતાવો", "ज़िला दिखाएं", "Show District Publicly"), showDistrictPublic) { showDistrictPublic = it }
                ProfileSwitchRow(mainVm.l3("પાક બતાવો", "फसलें दिखाएं", "Show Crops Publicly"), showCropsPublic) { showCropsPublic = it }
                ProfileSwitchRow(mainVm.l3("અનુભવ બતાવો", "अनुभव दिखाएं", "Show Experience Publicly"), showExperiencePublic) { showExperiencePublic = it }
            }
        }

        // Save & Sign Out Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { saveAllProfileChanges() },
                    enabled = !cloudBusy && !isProcessingPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("profile_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = mainVm.l3("બધી વિગતો સાચવો", "सभी विवरण सहेजें", "Save Profile Changes"),
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onSignOut != null) {
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_screen_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(mainVm.l3("સાઇન આઉટ", "साइन आउट", "Sign Out"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
