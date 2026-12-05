package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class AppUpdateRepository(
    private val context: Context,
    private val httpClient: OkHttpClient
) {
    fun getInstalledAppVersion(): InstalledAppVersion {
        return runCatching {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            InstalledAppVersion(
                versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
                versionName = pkgInfo.versionName.orEmpty().ifBlank { BuildConfig.VERSION_NAME }
            )
        }.getOrElse {
            InstalledAppVersion(
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                versionName = BuildConfig.VERSION_NAME
            )
        }
    }

    suspend fun fetchLatestVersion(versionUrl: String): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = versionUrl.trim()
            require(AppUpdateConfig.isValidHttpsUrl(cleanUrl)) {
                "Version URL must start with https://"
            }
            val request = Request.Builder()
                .url(cleanUrl)
                .header("Cache-Control", "no-cache")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    error("HTTP 404: version.json not found. Make sure GitHub repo is Public and version.json exists on main branch.")
                }
                if (!response.isSuccessful) {
                    error("Server returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                require(body.isNotBlank()) { "Empty version.json response" }
                AppUpdateInfo.fromJson(body)
            }
        }
    }

    suspend fun downloadApk(
        apkUrl: String,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = apkUrl.trim()
            require(AppUpdateConfig.isValidHttpsUrl(cleanUrl)) {
                "APK download URL must start with https://"
            }
            val updatesDir = File(context.cacheDir, AppUpdateConfig.UPDATES_CACHE_DIR).apply {
                mkdirs()
            }
            val tempFile = File(updatesDir, "${AppUpdateConfig.DOWNLOADED_APK_NAME}.part")
            val finalFile = File(updatesDir, AppUpdateConfig.DOWNLOADED_APK_NAME)
            if (tempFile.exists()) tempFile.delete()

            val request = Request.Builder()
                .url(cleanUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    error("HTTP 404: Release APK not found. Make sure your GitHub repo is Public and the Release asset is published.")
                }
                if (!response.isSuccessful) {
                    error("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: error("Empty APK response body")
                val totalBytes = body.contentLength()
                var downloadedBytes = 0L
                var lastReportedPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val percent = if (totalBytes > 0L) {
                                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            if (percent != lastReportedPercent || percent == 100) {
                                lastReportedPercent = percent
                                onProgress(percent, downloadedBytes, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (tempFile.length() <= 0L) {
                tempFile.delete()
                error("Downloaded APK file is empty")
            }
            if (finalFile.exists()) finalFile.delete()
            check(tempFile.renameTo(finalFile)) { "Could not finalize APK file" }
            finalFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun launchApkInstaller(apkFile: File): Result<Unit> = runCatching {
        require(apkFile.exists() && apkFile.length() > 0L) { "APK file not found" }
        val authority = "${context.packageName}.fileprovider"
        val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
