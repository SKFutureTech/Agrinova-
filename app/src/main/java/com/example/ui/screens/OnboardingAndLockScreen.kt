package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.payload.AppCatalogConstants
import com.example.ui.components.AppDropdownSelector
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel
) {
    var name by remember { mutableStateOf(uiState.profile.name) }
    var village by remember { mutableStateOf(uiState.profile.village) }
    var district by remember { mutableStateOf(uiState.profile.district) }
    var state by remember { mutableStateOf(uiState.profile.state.ifBlank { "Gujarat" }) }
    var bighaText by remember {
        mutableStateOf(if (uiState.profile.bigha > 0 && uiState.profile.name.isNotBlank()) uiState.profile.bigha.toString() else "")
    }
    var morningVoice by remember { mutableStateOf(uiState.morningVoice) }
    var selectedRole by remember { mutableStateOf(uiState.profile.role.ifBlank { "FARMER" }) }
    var officerSpecialty by remember { mutableStateOf(uiState.profile.officerSpecialty) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.profile.name) {
        if (name.isBlank() && uiState.profile.name.isNotBlank()) {
            name = uiState.profile.name
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_agrinova_mark),
                    contentDescription = "AgriNova logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
                Text(
                    text = "${mainVm.tr("સ્વાગત છે")} — AgriNova",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = mainVm.tr("શરૂ કરતા પહેલા તમારી માહિતી આપો"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (uiState.profile.farmerId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "Farmer ID",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Farmer ID: ${uiState.profile.farmerId}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = "🌐 ${mainVm.tr("ભાષા પસંદ કરો")}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.Start)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = uiState.language == lang,
                            onClick = { mainVm.setLanguage(lang) },
                            label = { Text(lang.nativeName) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("onboard_lang_${lang.code}")
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("👨‍🌾 ${mainVm.tr("ખેડૂતનું નામ")}") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboard_name_input")
                )

                OutlinedTextField(
                    value = village,
                    onValueChange = { village = it; errorMsg = null },
                    label = { Text("🏡 ${mainVm.tr("ગામનું નામ")}") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboard_village_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(mainVm.l3("જિલ્લો", "जिला", "District")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bighaText,
                        onValueChange = { bighaText = it; errorMsg = null },
                        label = { Text("🌾 ${mainVm.tr("કુલ ખેતર વીઘામાં")}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboard_bigha_input")
                    )
                }

                AppDropdownSelector(
                    label = mainVm.l3("રાજ્ય", "राज्य", "State"),
                    items = AppCatalogConstants.MANDI_STATES,
                    selectedItem = state,
                    itemLabel = { it },
                    onSelect = { state = it },
                    testTag = "onboard_state_dropdown"
                )

                Text(
                    text = "🧑‍🏫 ${mainVm.l3("તમારી ભૂમિકા પસંદ કરો", "अपनी भूमिका चुनें", "Select Your Role")}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.Start)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedRole == "FARMER",
                        onClick = { selectedRole = "FARMER" },
                        label = { Text(mainVm.l3("👨‍🌾 ખેડૂત (Farmer)", "👨‍🌾 किसान (Farmer)", "👨‍🌾 Farmer")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboard_role_farmer")
                    )
                    FilterChip(
                        selected = selectedRole == "OFFICER",
                        onClick = { selectedRole = "OFFICER" },
                        label = { Text(mainVm.l3("🧑‍🏫 કૃષિ અધિકારી", "🧑‍🏫 कृषि अधिकारी", "🧑‍🏫 Krishi Officer")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboard_role_officer")
                    )
                }

                if (selectedRole == "OFFICER") {
                    OutlinedTextField(
                        value = officerSpecialty,
                        onValueChange = { officerSpecialty = it },
                        label = {
                            Text(
                                mainVm.l3(
                                    "કૃષિ વિષય / હોદ્દો (દા.ત. Agronomy Prof, KVK)",
                                    "कृषि विशेषज्ञता / पद (जैसे Agronomy Prof, KVK)",
                                    "Designation / Specialty (e.g. Soil Prof, KVK Officer)"
                                )
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboard_officer_specialty_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = morningVoice,
                        onCheckedChange = { morningVoice = it },
                        modifier = Modifier.testTag("onboard_morning_voice_checkbox")
                    )
                    Text(
                        text = mainVm.x("v.morning"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Button(
                    onClick = {
                        val b = bighaText.toDoubleOrNull()
                        if (name.isBlank() || village.isBlank() || b == null || b <= 0.0) {
                            errorMsg = mainVm.tr("કૃપા કરીને નામ ગામ અને વીઘા સાચી રીતે લખો")
                        } else {
                            mainVm.saveOnboarding(
                                name = name,
                                village = village,
                                bigha = b,
                                district = district,
                                state = state,
                                morningVoice = morningVoice,
                                role = selectedRole,
                                officerSpecialty = officerSpecialty
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("onboard_submit_button")
                ) {
                    Text(
                        text = "🚀 ${mainVm.tr("એપ ખોલો")}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        val b = bighaText.toDoubleOrNull()
                        if (name.isBlank() || village.isBlank() || b == null || b <= 0.0) {
                            errorMsg = mainVm.tr("કૃપા કરીને નામ ગામ અને વીઘા સાચી રીતે લખો")
                        } else {
                            mainVm.saveOnboarding(
                                name = name,
                                village = village,
                                bigha = b,
                                district = district,
                                state = state,
                                morningVoice = morningVoice,
                                role = selectedRole,
                                officerSpecialty = officerSpecialty,
                                navigateToAfterSave = "krishi_officer"
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("onboard_ask_officer_button")
                ) {
                    Icon(Icons.Default.School, contentDescription = null)
                    Text(
                        text = " " + mainVm.l3(
                            "સેવ કરી કૃષિ અધિકારી / પ્રોફેસરને પૂછો",
                            "सेव कर कृषि अधिकारी / प्रोफ़ेसर से पूछें",
                            "Save & Ask Krishi Professor"
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun PinLockScreen(
    mainVm: MainViewModel
) {
    var entered by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = mainVm.x("lk.title"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (i in 0 until 4) {
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                }
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "⌫")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            row.forEach { key ->
                                if (key.isEmpty()) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            if (key == "⌫") {
                                                if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            } else if (entered.length < 4) {
                                                val next = entered + key
                                                entered = next
                                                if (next.length == 4) {
                                                    scope.launch {
                                                        val ok = mainVm.checkPinSync(next)
                                                        if (!ok) entered = ""
                                                    }
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 56.dp)
                                            .testTag("pin_key_$key")
                                    ) {
                                        if (key == "⌫") {
                                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
                                        } else {
                                            Text(key, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
