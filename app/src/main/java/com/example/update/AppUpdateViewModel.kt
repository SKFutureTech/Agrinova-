package com.example.update

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    private val repository = app.container.appUpdateRepository
    private val prefs = app.container.userPrefs

    val installedVersion: InstalledAppVersion = repository.getInstalledAppVersion()

    val configuredVersionUrl: StateFlow<String> = prefs.updateVersionUrlFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUpdateConfig.DEFAULT_VERSION_URL
    )

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Hidden)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var startupChecked = false
    private var downloadJob: Job? = null

    fun setVersionUrl(url: String) {
        viewModelScope.launch {
            prefs.setUpdateVersionUrl(url.trim())
            _statusBanner.value = null
        }
    }

    fun checkForUpdatesOnLaunch() {
        if (startupChecked) return
        startupChecked = true
        viewModelScope.launch {
            val url = prefs.updateVersionUrlFlow.first()
            if (AppUpdateConfig.isPlaceholderUrl(url) || !AppUpdateConfig.isValidHttpsUrl(url)) {
                return@launch
            }
            performUpdateCheck(url = url, isManual = false)
        }
    }

    fun checkForUpdatesManually() {
        viewModelScope.launch {
            val url = prefs.updateVersionUrlFlow.first()
            if (AppUpdateConfig.isPlaceholderUrl(url)) {
                _uiState.value = AppUpdateUiState.Error(
                    info = null,
                    message = "Set your GitHub repository URL in AppUpdateConfig.DEFAULT_VERSION_URL (or below in Update Source URL) before checking for updates."
                )
                return@launch
            }
            if (!AppUpdateConfig.isValidHttpsUrl(url)) {
                _uiState.value = AppUpdateUiState.Error(
                    info = null,
                    message = "Update URL must start with https://"
                )
                return@launch
            }
            performUpdateCheck(url = url, isManual = true)
        }
    }

    private suspend fun performUpdateCheck(url: String, isManual: Boolean) {
        if (isManual) {
            _uiState.value = AppUpdateUiState.Checking
        }
        val result = repository.fetchLatestVersion(url)
        result.onSuccess { remote ->
            if (remote.latestVersionCode > installedVersion.versionCode) {
                _statusBanner.value = "Update v${remote.latestVersionName} available"
                _uiState.value = AppUpdateUiState.UpdateAvailable(
                    info = remote,
                    currentVersionCode = installedVersion.versionCode,
                    currentVersionName = installedVersion.versionName
                )
            } else if (isManual) {
                _statusBanner.value = "You are on the latest version (v${installedVersion.versionName})"
                _uiState.value = AppUpdateUiState.UpToDate(
                    currentVersionCode = installedVersion.versionCode,
                    currentVersionName = installedVersion.versionName
                )
            }
        }.onFailure { err ->
            if (isManual) {
                _uiState.value = AppUpdateUiState.Error(
                    info = null,
                    message = err.localizedMessage ?: "Failed to check for updates"
                )
            }
        }
    }

    fun startDownload(info: AppUpdateInfo) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.value = AppUpdateUiState.Downloading(
                info = info,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = -1L
            )
            val result = repository.downloadApk(info.apkUrl) { pct, downloaded, total ->
                _uiState.value = AppUpdateUiState.Downloading(
                    info = info,
                    progressPercent = pct,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }
            result.onSuccess { apkFile ->
                val needsPerm = !repository.canRequestPackageInstalls()
                _uiState.value = AppUpdateUiState.ReadyToInstall(
                    info = info,
                    apkPath = apkFile.absolutePath,
                    needsInstallPermission = needsPerm
                )
                if (!needsPerm) {
                    launchInstaller(apkFile, info)
                }
            }.onFailure { err ->
                _uiState.value = AppUpdateUiState.Error(
                    info = info,
                    message = err.localizedMessage ?: "Failed to download APK",
                    forceUpdate = info.forceUpdate
                )
            }
        }
    }

    fun unknownSourcesSettingsIntent(): Intent = repository.createUnknownSourcesSettingsIntent()

    fun onReturnedFromInstallPermissionSettings() {
        val current = _uiState.value as? AppUpdateUiState.ReadyToInstall ?: return
        val needsPerm = !repository.canRequestPackageInstalls()
        _uiState.value = current.copy(needsInstallPermission = needsPerm)
        if (!needsPerm) {
            launchInstaller(File(current.apkPath), current.info)
        }
    }

    fun installDownloadedApkNow() {
        val current = _uiState.value as? AppUpdateUiState.ReadyToInstall ?: return
        if (!repository.canRequestPackageInstalls()) {
            _uiState.value = current.copy(needsInstallPermission = true)
            return
        }
        launchInstaller(File(current.apkPath), current.info)
    }

    private fun launchInstaller(apkFile: File, info: AppUpdateInfo) {
        repository.launchApkInstaller(apkFile).onFailure { err ->
            _uiState.value = AppUpdateUiState.Error(
                info = info,
                message = err.localizedMessage ?: "Could not open package installer",
                forceUpdate = info.forceUpdate
            )
        }
    }

    fun dismissDialog() {
        val state = _uiState.value
        val isForced = when (state) {
            is AppUpdateUiState.UpdateAvailable -> state.info.forceUpdate
            is AppUpdateUiState.Downloading -> state.info.forceUpdate
            is AppUpdateUiState.ReadyToInstall -> state.info.forceUpdate
            is AppUpdateUiState.Error -> state.forceUpdate
            else -> false
        }
        if (isForced) return
        downloadJob?.cancel()
        _uiState.value = AppUpdateUiState.Hidden
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppUpdateViewModel(application) as T
        }
    }
}
