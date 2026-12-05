package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.AppLanguage
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AuthScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    skipAutoSignIn: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var signingIn by remember { mutableStateOf(!skipAutoSignIn) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(skipAutoSignIn) {
        if (skipAutoSignIn) {
            signingIn = false
        } else {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { signingIn = false },
                onUnauthenticated = { signingIn = false },
                scope = scope,
                allowUnfilteredFallback = true
            )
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
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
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
                    text = "🌿 AgriNova",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = mainVm.l3(
                        "ખેડૂત સમુદાય, લાઈવ AI પાક ડોક્ટર અને ક્લાઉડ બેકઅપ માટે Google થી સાઇન-ઇન કરો",
                        "किसान समुदाय, लाइव AI फसल डॉक्टर और क्लाउड बैकअप के लिए Google से साइन-इन करें",
                        "Sign in with Google for Farmer Community, AI Crop Doctor & Cloud Backup"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Image(
                    painter = painterResource(R.drawable.img_community_banner),
                    contentDescription = "AgriNova community",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(16.dp))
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
                                .testTag("auth_lang_${lang.code}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_krishi_officer_highlight")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = "Krishi Officer Desk",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mainVm.l3(
                                    "🧑‍🏫 કૃષિ અધિકારી અને ખેતી નિષ્ણાત પ્રોફેસર ડેસ્ક",
                                    "🧑‍🏫 कृषि अधिकारी और खेती विशेषज्ञ प्रोफ़ेसर डेस्क",
                                    "🧑‍🏫 Krishi Officer & Professor Consultation Desk"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = mainVm.l3(
                                    "લોગિન કરતા જ ખેડૂતો કૃષિ અધિકારી કે પ્રોફેસરને ડાયરેક્ટ મેસેજ કરીને ખેતીની માહિતી પૂછી શકે છે.",
                                    "लॉगिन करते ही किसान कृषि अधिकारी व प्रोफ़ेसर को डायरेक्ट मैसेज करके खेती की जानकारी पूछ सकते हैं।",
                                    "Right after sign-in, farmers can direct-message Krishi Officers or ask the 24×7 AI Krishi Professor."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = mainVm.l3(
                                "ગોપનીયતા ખાતરી: તમારું Google ઈમેલ કે એકાઉન્ટ ID ક્યારેય જાહેરમાં બતાવાશે નહીં — ફક્ત તમારું અનન્ય KJR-ID દેખાશે.",
                                "गोपनीयता सुरक्षा: आपका Google ईमेल या अकाउंट ID कभी सार्वजनिक नहीं दिखाया जाएगा — केवल आपकी KJR-ID दिखेगी।",
                                "Privacy First: Your Google email & account ID are never shown publicly — only your unique KJR-ID."
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMsg = null
                        signingIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { signingIn = false },
                            onAuthError = { err ->
                                signingIn = false
                                errorMsg = err
                            },
                            scope = scope,
                            onAuthCancelled = { signingIn = false }
                        )
                    },
                    enabled = !signingIn,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (signingIn) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(mainVm.l3("સાઇન-ઇન થઈ રહ્યું છે...", "साइन-इन हो रहा है...", "Signing in..."))
                    } else {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = mainVm.l3("Google થી સાઇન-ઇન કરો", "Google से साइन-इन करें", "Sign in with Google"),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
