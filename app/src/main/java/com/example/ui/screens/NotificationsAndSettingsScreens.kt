package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.SystemUpdate
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.CommunityProfileViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.update.AppUpdateConfig
import com.example.update.AppUpdateUiState
import com.example.update.AppUpdateViewModel
import kotlinx.coroutines.launch

@Composable
fun NotificationCenterScreen(
    mainVm: MainViewModel,
    communityVm: CommunityProfileViewModel,
    cloudVm: CloudCommunityViewModel? = null,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val notifications by communityVm.notifications.collectAsStateWithLifecycle()
    val cloudNotifs by (cloudVm?.cloudNotifications?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptyList()) })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = "🔔 ${mainVm.l3("નોટિફિકેશન", "सूचनाएं", "Notifications")}",
                onBack = onBack,
                trailing = {
                    if (notifications.isNotEmpty()) {
                        IconButton(onClick = { communityVm.markAllNotificationsRead() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark all read")
                        }
                    }
                }
            )
        }
        item {
            OutlinedButton(
                onClick = {
                    communityVm.triggerManualAlertCheck(context)
                    mainVm.showToast(mainVm.l3("રિમાઇન્ડર અને હવામાન ચેતવણી તપાસાઈ!", "रिमाइंडर और मौसम अलर्ट जांचे गए!", "Checked farm reminders & weather alerts"))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(mainVm.l3("રિમાઇન્ડર હમણાં તપાસો", "रिमाइंडर अभी जांचें", "Run Alert Check Now"))
            }
        }
        if (cloudNotifs.isNotEmpty()) {
            item {
                Text(
                    text = "🤝 ${mainVm.l3("સમુદાય અને ફોલોઅર સૂચનાઓ", "समुदाय और फ़ॉलोअर सूचनाएं", "Community & Follower Alerts")}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(cloudNotifs, key = { "cloud_${it.id}" }) { cn ->
                SectionCard(
                    containerColor = if (cn.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cn.fromName} (${cn.fromFarmerId})", fontWeight = FontWeight.Bold)
                            Text(cn.message, style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    cloudVm?.markCloudNotificationRead(cn.id)
                                    onNavigate("community")
                                }) { Text(mainVm.l3("ખોલો", "खोलें", "View Community")) }
                                if (!cn.read) {
                                    TextButton(onClick = { cloudVm?.markCloudNotificationRead(cn.id) }) {
                                        Text(mainVm.l3("વાંચેલ", "पढ़ा गया", "Mark Read"))
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { cloudVm?.deleteCloudNotification(cn.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete cloud notification")
                        }
                    }
                }
            }
        }
        if (notifications.isEmpty() && cloudNotifs.isEmpty()) {
            item {
                SectionCard {
                    Text(mainVm.l3("હજી કોઈ નોટિફિકેશન નથી.", "अभी कोई सूचना नहीं है।", "No notifications yet. Farm, follower, and weather alerts appear here."))
                }
            }
        }
        items(notifications, key = { it.id }) { n ->
            SectionCard(
                containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(n.title, fontWeight = FontWeight.Bold)
                        Text(n.body, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (n.targetRoute.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    communityVm.markNotificationRead(n.id)
                                    onNavigate(n.targetRoute)
                                }) { Text(mainVm.l3("ખોલો", "खोलें", "Open")) }
                            }
                            if (!n.isRead) {
                                TextButton(onClick = { communityVm.markNotificationRead(n.id) }) {
                                    Text(mainVm.l3("વાંચેલ", "पढ़ा गया", "Mark Read"))
                                }
                            }
                        }
                    }
                    IconButton(onClick = { communityVm.deleteNotification(n.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete notification")
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    communityVm: CommunityProfileViewModel,
    cloudVm: CloudCommunityViewModel? = null,
    updateVm: AppUpdateViewModel? = null,
    onNavigate: ((String) -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    onTriggerVoiceMic: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifPrefs by communityVm.notificationPrefs.collectAsStateWithLifecycle()
    val updateState by (updateVm?.uiState?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(AppUpdateUiState.Hidden) })
    val updateBanner by (updateVm?.statusBanner?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) })
    val configuredVersionUrl by (updateVm?.configuredVersionUrl?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(AppUpdateConfig.DEFAULT_VERSION_URL) })

    var pinInput by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showEditUpdateUrlDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var draftVersionUrl by remember(configuredVersionUrl) { mutableStateOf(configuredVersionUrl) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        mainVm.showToast(if (granted) "Notification permission granted" else "Notification permission denied")
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("⚠️ ${mainVm.l3("બધો ડેટા સાફ કરો?", "सारा डेटा साफ करें?", "Clear All Local Data?")}") },
            text = { Text(mainVm.l3("તમારો હિસાબ, ડાયરી, ટ્રેકર અને પ્રોફાઇલ ભૂંસાઈ જશે.", "आपका हिसाब, डायरी, ट्रैकर और प्रोफाइल मिट जाएगा।", "This clears your ledger, diary, tracked crops, posts, and profile.")) },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    mainVm.clearAllLocalData()
                }) { Text(mainVm.l3("હા, સાફ કરો", "हाँ, साफ करें", "Clear")) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(mainVm.l3("રદ", "रद्द", "Cancel")) }
            }
        )
    }

    if (showEditUpdateUrlDialog && updateVm != null) {
        AlertDialog(
            onDismissRequest = { showEditUpdateUrlDialog = false },
            title = { Text(mainVm.l3("અપડેટ URL સેટ કરો", "अपडेट URL सेट करें", "GitHub Repo / version.json")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter GitHub 'username/repo' (e.g. kartik/AgriNova), GitHub repo link, or raw version.json HTTPS URL:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = draftVersionUrl,
                        onValueChange = { draftVersionUrl = it },
                        singleLine = true,
                        label = { Text("username/repo or version.json URL") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_update_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = AppUpdateConfig.normalizeGitHubRepoOrUrl(draftVersionUrl)
                        updateVm.setVersionUrl(normalized)
                        showEditUpdateUrlDialog = false
                        mainVm.showToast(mainVm.l3("અપડેટ URL સાચવ્યું", "अपडेट URL सेव हुआ", "Update URL saved"))
                    },
                    modifier = Modifier.testTag("settings_save_update_url_button")
                ) {
                    Text(mainVm.l3("સાચવો", "सेव करें", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditUpdateUrlDialog = false }) {
                    Text(mainVm.l3("રદ", "रद्द", "Cancel"))
                }
            }
        )
    }

    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            icon = { Icon(Icons.Default.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(mainVm.l3("પ્રાઇવસી પોલિસી", "प्राइवेसी पॉलिसी", "Privacy Policy")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AgriNova respects your privacy. Google Sign-In and Firestore are used only to restore your farmer profile, KJR ID, and community features across reinstalls.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Private chats are locked behind accepted follow requests. Camera, Location, Microphone, and Install Packages permissions are used only when you explicitly start those actions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Developer: S_Kartik • Contact: tunemaster20@gmail.com",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyPolicyDialog = false },
                    modifier = Modifier.testTag("settings_privacy_close_button")
                ) {
                    Text(mainVm.l3("બરાબર", "ठीक है", "Close"))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "⚙️ ${mainVm.x("t.set")}", onBack = onBack) }

        if (onNavigate != null) {
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "👤 ${uiState.profile.name.ifBlank { "Farmer" }}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${uiState.profile.farmerId.ifBlank { "KJR-100001" }} • @${uiState.profile.username.ifBlank { "kisan" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (uiState.profile.village.isNotBlank()) {
                                Text(
                                    text = "🏡 ${uiState.profile.village}, ${uiState.profile.state}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = { onNavigate("profile") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_edit_profile_button")
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("પ્રોફાઇલ બદલો", "प्रोफ़ाइल बदलें", "Edit Profile"))
                        }
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("🌐 ${mainVm.tr("ભાષા પસંદ કરો")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = uiState.language == lang,
                            onClick = { mainVm.setLanguage(lang) },
                            label = { Text(lang.nativeName) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lang_${lang.code}")
                        )
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("🎨 ${mainVm.l3("થીમ અને ફોન્ટ સાઇઝ", "थीम और फॉन्ट साइज", "Theme & Font Scale (${uiState.fontScalePercent}%)")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        ThemePreference.SYSTEM to mainVm.l3("સિસ્ટમ", "सिस्टम", "System"),
                        ThemePreference.LIGHT to mainVm.l3("લાઇટ", "लाइट", "Light"),
                        ThemePreference.DARK to mainVm.l3("ડાર્ક", "डार्क", "Dark")
                    ).forEach { (pref, lbl) ->
                        FilterChip(
                            selected = uiState.theme == pref,
                            onClick = { mainVm.setTheme(pref) },
                            label = { Text(lbl) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_theme_${pref.code}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { mainVm.adjustFontScale(-10) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_font_dec")) {
                        Text("A-")
                    }
                    OutlinedButton(onClick = { mainVm.adjustFontScale(10) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_font_inc")) {
                        Text("A+")
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("🎙️ ${mainVm.l3("વોઇસ સહાયક", "वॉइस असिस्टेंट", "Voice Assistant")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onTriggerVoiceMic,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_voice_mic_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(mainVm.l3("વોઇસ કમાન્ડ બોલો", "वॉइस कमांड बोलें", "Speak Voice Command"))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(mainVm.x("v.help"), style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            SectionCard {
                Text("🔒 ${mainVm.l3("4-અંકનું PIN લોક", "4-अंक PIN लॉक", "4-Digit App PIN Lock")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("settings_pin_input")
                    )
                    Button(
                        onClick = {
                            if (pinInput.length == 4) {
                                mainVm.setPin(pinInput)
                                pinInput = ""
                            } else {
                                mainVm.showToast(mainVm.l3("4 અંકનો PIN લખો", "4 अंक का PIN दर्ज करें", "Enter 4 digits"))
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(mainVm.l3("સેટ", "सेट", "Set")) }
                }
                if (uiState.isPinProtected) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = { mainVm.setPin(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(mainVm.l3("PIN લોક હટાવો", "PIN लॉक हटाएं", "Remove PIN Lock"))
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("🔔 ${mainVm.l3("ચેતવણી અને પરવાનગી", "अलर्ट और अनुमति", "Alerts & Permissions")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                NotifSwitchRow(mainVm.l3("ખેતી રિમાઇન્ડર", "खेती रिमाइंडर", "Farm Reminders"), notifPrefs.farmRemindersEnabled) {
                    communityVm.updateNotificationPrefs(notifPrefs.copy(farmRemindersEnabled = it))
                }
                NotifSwitchRow(mainVm.l3("હવામાન ચેતવણી", "मौसम चेतावनी", "Weather Alerts"), notifPrefs.weatherAlertsEnabled) {
                    communityVm.updateNotificationPrefs(notifPrefs.copy(weatherAlertsEnabled = it))
                }
                NotifSwitchRow(mainVm.l3("પશુ રસીકરણ", "पशु टीकाकरण", "Livestock Vaccines"), notifPrefs.vaccineAlertsEnabled) {
                    communityVm.updateNotificationPrefs(notifPrefs.copy(vaccineAlertsEnabled = it))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(mainVm.l3("નોટિફિકેશન પરવાનગી આપો", "नोटिफिकेशन अनुमति दें", "Grant Notification Permission"))
                        }
                    }
                }
            }
        }

        item {
            SectionCard {
                Text("💾 ${mainVm.l3("બેકઅપ અને ડેટા", "बैकअप और डेटा", "Backup & Data")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val json = mainVm.exportBackupJson()
                                AndroidIntentHelpers.shareText(context, "AgriNova Backup JSON", json)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("JSON Backup")
                    }
                    Button(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(mainVm.l3("ડેટા સાફ", "डेटा साफ", "Clear Data")) }
                }
                if (cloudVm != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val json = mainVm.exportBackupJson()
                                    cloudVm.syncProfileAndBackup(uiState.profile, uiState.points, backupJson = json, successMsg = "Cloud backup synced")
                                    mainVm.showToast("✅ ${mainVm.l3("ક્લાઉડ બેકઅપ સાચવ્યું", "क्लाउड बैकअप सेव हुआ", "Cloud backup synced")}")
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("ક્લાઉડ બેકઅપ", "क्लाउड बैकअप", "Cloud Backup"))
                        }
                        if (onSignOut != null) {
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(mainVm.l3("સાઇન આઉટ", "साइन आउट", "Sign Out"))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("AgriNova • Built with ❤️ for Farmers — S_Kartik", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item {
            val installedVer = updateVm?.installedVersion
            val versionNameText = installedVer?.versionName ?: com.example.BuildConfig.VERSION_NAME
            val versionCodeText = installedVer?.versionCode ?: com.example.BuildConfig.VERSION_CODE.toLong()
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = mainVm.l3("એપ માહિતી અને અપડેટ્સ", "ऐप जानकारी और अपडेट", "About & App Updates"),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (updateVm != null) {
                        IconButton(
                            onClick = {
                                draftVersionUrl = configuredVersionUrl
                                showEditUpdateUrlDialog = true
                            },
                            modifier = Modifier.size(48.dp).testTag("settings_edit_update_url_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Update URL")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Version: v$versionNameText (Code: $versionCodeText)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("settings_app_version_text")
                )
                Text(
                    text = "Source: $configuredVersionUrl",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                if (!updateBanner.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = updateBanner!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (updateVm != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { updateVm.checkForUpdatesManually() },
                        enabled = updateState !is AppUpdateUiState.Checking && updateState !is AppUpdateUiState.Downloading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_check_update_button")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(mainVm.l3("અપડેટ તપાસો", "अपडेट जांचें", "Check for Update"))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showPrivacyPolicyDialog = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_privacy_policy_button")
                ) {
                    Icon(Icons.Default.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(mainVm.l3("પ્રાઇવસી પોલિસી", "प्राइवेसी पॉलिसी", "Privacy Policy"))
                }
            }
        }
    }
}

@Composable
private fun NotifSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
