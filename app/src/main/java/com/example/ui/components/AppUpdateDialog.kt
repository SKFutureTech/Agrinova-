package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.update.AppUpdateUiState
import com.example.update.AppUpdateViewModel

@Composable
fun AppUpdateDialogHost(
    updateState: AppUpdateUiState,
    updateVm: AppUpdateViewModel,
    l3: (gu: String, hi: String, en: String) -> String
) {
    if (updateState is AppUpdateUiState.Hidden) return

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        updateVm.onReturnedFromInstallPermissionSettings()
    }

    val isForced = when (updateState) {
        is AppUpdateUiState.UpdateAvailable -> updateState.info.forceUpdate
        is AppUpdateUiState.Downloading -> updateState.info.forceUpdate
        is AppUpdateUiState.ReadyToInstall -> updateState.info.forceUpdate
        is AppUpdateUiState.Error -> updateState.forceUpdate
        else -> false
    }

    AlertDialog(
        onDismissRequest = { if (!isForced) updateVm.dismissDialog() },
        properties = DialogProperties(
            dismissOnBackPress = !isForced,
            dismissOnClickOutside = !isForced
        ),
        icon = {
            val icon = when (updateState) {
                is AppUpdateUiState.UpToDate -> Icons.Default.CheckCircle
                is AppUpdateUiState.Error -> Icons.Default.ErrorOutline
                is AppUpdateUiState.ReadyToInstall -> if (updateState.needsInstallPermission) Icons.Default.Security else Icons.Default.SystemUpdate
                else -> Icons.Default.SystemUpdate
            }
            val tint = when (updateState) {
                is AppUpdateUiState.Error -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
        },
        title = {
            Text(
                text = when (updateState) {
                    is AppUpdateUiState.Checking -> l3("અપડેટ તપાસી રહ્યું છે...", "अपडेट जांच रहे हैं...", "Checking for Update")
                    is AppUpdateUiState.UpToDate -> l3("એપ અપ-ટુ-ડેટ છે", "ऐप अप-टू-डेट है", "App is Up to Date")
                    is AppUpdateUiState.UpdateAvailable -> l3(
                        "નવું અપડેટ ઉપલબ્ધ છે (v${updateState.info.latestVersionName})",
                        "नया अपडेट उपलब्ध है (v${updateState.info.latestVersionName})",
                        "Update Available (v${updateState.info.latestVersionName})"
                    )
                    is AppUpdateUiState.Downloading -> l3(
                        "અપડેટ ડાઉનલોડ થઈ રહ્યું છે...",
                        "अपडेट डाउनलोड हो रहा है...",
                        "Downloading Update..."
                    )
                    is AppUpdateUiState.ReadyToInstall -> if (updateState.needsInstallPermission) {
                        l3("ઇન્સ્ટોલ પરવાનગી જરૂરી છે", "इंस्टॉल अनुमति आवश्यक है", "Allow App Installation")
                    } else {
                        l3("ઇન્સ્ટોલ કરવા માટે તૈયાર", "इंस्टॉल के लिए तैयार", "Ready to Install")
                    }
                    is AppUpdateUiState.Error -> l3("અપડેટ નિષ્ફળ", "अपडेट विफल", "Update Check Failed")
                    is AppUpdateUiState.Hidden -> ""
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            when (updateState) {
                is AppUpdateUiState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(l3("GitHub રિલીઝ તપાસી રહ્યા છીએ...", "GitHub रिलीज़ जांच रहे हैं...", "Fetching latest release info..."))
                    }
                }
                is AppUpdateUiState.UpToDate -> {
                    Text(
                        l3(
                            "તમે હાલ નવીનતમ વર્ઝન v${updateState.currentVersionName} (Code ${updateState.currentVersionCode}) વાપરી રહ્યા છો.",
                            "आप पहले से नवीनतम वर्ज़न v${updateState.currentVersionName} (Code ${updateState.currentVersionCode}) चला रहे हैं।",
                            "You are already running the latest version v${updateState.currentVersionName} (Code ${updateState.currentVersionCode})."
                        )
                    )
                }
                is AppUpdateUiState.UpdateAvailable -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "v${updateState.currentVersionName} (${updateState.currentVersionCode}) → v${updateState.info.latestVersionName} (${updateState.info.latestVersionCode})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (updateState.info.forceUpdate) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = l3("ફરજિયાત અપડેટ", "जरूरी अपडेट", "Required Update"),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (updateState.info.releaseNotes.isNotBlank()) {
                            Text(
                                text = updateState.info.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                is AppUpdateUiState.Downloading -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "AgriNova v${updateState.info.latestVersionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (updateState.progressPercent in 0..100) {
                            LinearProgressIndicator(
                                progress = { updateState.progressPercent / 100f },
                                modifier = Modifier.fillMaxWidth().testTag("update_download_progress")
                            )
                            val downloadedMb = updateState.downloadedBytes / (1024.0 * 1024.0)
                            val totalMb = if (updateState.totalBytes > 0L) updateState.totalBytes / (1024.0 * 1024.0) else 0.0
                            Text(
                                text = if (totalMb > 0.0) {
                                    "${updateState.progressPercent}% (${String.format("%.1f", downloadedMb)} / ${String.format("%.1f", totalMb)} MB)"
                                } else {
                                    "${updateState.progressPercent}%"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().testTag("update_download_progress")
                            )
                            val downloadedMb = updateState.downloadedBytes / (1024.0 * 1024.0)
                            Text(
                                text = "${String.format("%.1f", downloadedMb)} MB downloaded...",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                is AppUpdateUiState.ReadyToInstall -> {
                    if (updateState.needsInstallPermission) {
                        Text(
                            l3(
                                "APK ઇન્સ્ટોલ કરવા માટે કૃપા કરીને સેટિંગ્સમાં 'Install unknown apps' ચાલુ કરો.",
                                "नया APK इंस्टॉल करने के लिए कृपया सेटिंग्स में 'Install unknown apps' की अनुमति दें।",
                                "To install the downloaded update APK, enable 'Allow from this source' in Android Settings."
                            )
                        )
                    } else {
                        Text(
                            l3(
                                "AgriNova v${updateState.info.latestVersionName} ડાઉનલોડ થઈ ગયું છે. હવે 'Install Now' દબાવો.",
                                "AgriNova v${updateState.info.latestVersionName} डाउनलोड हो गया है। अब 'Install Now' दबाएं।",
                                "AgriNova v${updateState.info.latestVersionName} is ready. Tap 'Install Now' to complete the update."
                            )
                        )
                    }
                }
                is AppUpdateUiState.Error -> {
                    Text(updateState.message, style = MaterialTheme.typography.bodyMedium)
                }
                is AppUpdateUiState.Hidden -> Unit
            }
        },
        confirmButton = {
            when (updateState) {
                is AppUpdateUiState.UpdateAvailable -> {
                    Button(
                        onClick = { updateVm.startDownload(updateState.info) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("update_now_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(l3("હમણાં અપડેટ કરો", "अभी अपडेट करें", "Update Now"))
                    }
                }
                is AppUpdateUiState.ReadyToInstall -> {
                    Button(
                        onClick = {
                            if (updateState.needsInstallPermission) {
                                unknownSourcesLauncher.launch(updateVm.unknownSourcesSettingsIntent())
                            } else {
                                updateVm.installDownloadedApkNow()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("update_install_button")
                    ) {
                        Text(
                            if (updateState.needsInstallPermission) {
                                l3("સેટિંગ્સ ખોલો", "सेटिंग्स खोलें", "Allow in Settings")
                            } else {
                                l3("ઇન્સ્ટોલ કરો", "इंस्टॉल करें", "Install Now")
                            }
                        )
                    }
                }
                is AppUpdateUiState.Error -> {
                    if (updateState.info != null) {
                        Button(
                            onClick = { updateVm.startDownload(updateState.info) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("update_retry_button")
                        ) {
                            Text(l3("ફરી પ્રયાસ કરો", "फिर कोशिश करें", "Retry"))
                        }
                    } else {
                        TextButton(onClick = { updateVm.dismissDialog() }) {
                            Text(l3("બંધ કરો", "बंद करें", "OK"))
                        }
                    }
                }
                is AppUpdateUiState.UpToDate -> {
                    TextButton(onClick = { updateVm.dismissDialog() }) {
                        Text(l3("બરાબર", "ठीक है", "OK"))
                    }
                }
                else -> Unit
            }
        },
        dismissButton = {
            if (!isForced && updateState !is AppUpdateUiState.UpToDate && updateState !is AppUpdateUiState.Checking && (updateState !is AppUpdateUiState.Error || updateState.info != null)) {
                TextButton(
                    onClick = { updateVm.dismissDialog() },
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text(l3("પછી", "बाद में", "Later"))
                }
            }
        }
    )
}
