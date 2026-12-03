package com.example.update

import com.example.BuildConfig
import org.json.JSONObject

object AppUpdateConfig {
    // Automatically populated on GitHub Actions builds via GITHUB_REPOSITORY,
    // or edit directly / via Settings -> About & App Updates -> Edit icon.
    val DEFAULT_VERSION_URL: String
        get() = BuildConfig.UPDATE_VERSION_URL

    const val UPDATES_CACHE_DIR = "updates"
    const val DOWNLOADED_APK_NAME = "agrinova-update.apk"

    fun normalizeGitHubRepoOrUrl(rawInput: String): String {
        val trimmed = rawInput.trim().removeSuffix("/")
        if (trimmed.isBlank()) return ""
        if (trimmed.endsWith(".json", ignoreCase = true) && isValidHttpsUrl(trimmed)) {
            return trimmed
        }
        val ghPrefixRegex = Regex("""^https?://(?:www\.)?github\.com/([^/]+/[^/]+?)(?:\.git)?/?$""", RegexOption.IGNORE_CASE)
        ghPrefixRegex.find(trimmed)?.let { match ->
            return "https://raw.githubusercontent.com/${match.groupValues[1]}/main/version.json"
        }
        val shortRepoRegex = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
        if (shortRepoRegex.matches(trimmed)) {
            return "https://raw.githubusercontent.com/$trimmed/main/version.json"
        }
        return trimmed
    }

    fun isPlaceholderUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isBlank() ||
            trimmed.contains("YOUR_GITHUB_USERNAME", ignoreCase = true) ||
            trimmed.contains("YOUR_REPO_NAME", ignoreCase = true)
    }

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10
    }
}

data class InstalledAppVersion(
    val versionCode: Long,
    val versionName: String
)

data class AppUpdateInfo(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean
) {
    companion object {
        fun fromJson(rawJson: String): AppUpdateInfo {
            val obj = JSONObject(rawJson)
            val code = obj.optLong("latestVersionCode", 0L)
            val name = obj.optString("latestVersionName", "").trim()
            val apkUrl = obj.optString("apkUrl", "").trim()
            val notes = obj.optString("releaseNotes", "").trim()
            val force = obj.optBoolean("forceUpdate", false)
            require(code > 0L) { "Invalid latestVersionCode in version.json" }
            require(name.isNotBlank()) { "Missing latestVersionName in version.json" }
            require(AppUpdateConfig.isValidHttpsUrl(apkUrl)) { "apkUrl must be a valid HTTPS URL" }
            return AppUpdateInfo(
                latestVersionCode = code,
                latestVersionName = name,
                apkUrl = apkUrl,
                releaseNotes = notes,
                forceUpdate = force
            )
        }
    }
}

sealed interface AppUpdateUiState {
    data object Hidden : AppUpdateUiState

    data object Checking : AppUpdateUiState

    data class UpToDate(
        val currentVersionCode: Long,
        val currentVersionName: String
    ) : AppUpdateUiState

    data class UpdateAvailable(
        val info: AppUpdateInfo,
        val currentVersionCode: Long,
        val currentVersionName: String
    ) : AppUpdateUiState

    data class Downloading(
        val info: AppUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateUiState

    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkPath: String,
        val needsInstallPermission: Boolean
    ) : AppUpdateUiState

    data class Error(
        val info: AppUpdateInfo?,
        val message: String,
        val forceUpdate: Boolean = false
    ) : AppUpdateUiState
}
