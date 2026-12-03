package com.example

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AgriNovaDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.payload.PayloadRepository
import com.example.data.remote.MandiService
import com.example.data.remote.NewsService
import com.example.data.remote.PlantDoctorService
import com.example.data.remote.WeatherService
import com.example.data.remote.WikiImageResolver
import com.example.firebase.FirestoreSocialRepository
import com.example.notifications.FarmReminderWorker
import com.example.notifications.NotificationHelper
import com.example.update.AppUpdateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request()
                val updated = if (req.header("User-Agent").isNullOrBlank()) {
                    req.newBuilder()
                        .header("User-Agent", "AgriNova-Android/1.0 (https://agrinova.app; agrotech-catalog)")
                        .build()
                } else req
                chain.proceed(updated)
            }
            .build()
    }
    val database: AgriNovaDatabase by lazy { AgriNovaDatabase.getInstance(context) }
    val userPrefs: UserPreferencesRepository by lazy { UserPreferencesRepository(context) }
    val payloadRepository: PayloadRepository by lazy { PayloadRepository(context, database.catalogDao()) }
    val socialRepository: FirestoreSocialRepository by lazy { FirestoreSocialRepository(context) }
    val weatherService: WeatherService by lazy { WeatherService(httpClient, database.communityAndCacheDao()) }
    val newsService: NewsService by lazy { NewsService(httpClient, database.communityAndCacheDao()) }
    val mandiService: MandiService by lazy { MandiService(httpClient) }
    val plantDoctorService: PlantDoctorService by lazy { PlantDoctorService(context, httpClient) }
    val wikiImageResolver: WikiImageResolver by lazy { WikiImageResolver(context, httpClient) }
    val appUpdateRepository: AppUpdateRepository by lazy { AppUpdateRepository(context, httpClient) }
}

class AgriNovaApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)

        appScope.launch {
            container.payloadRepository.ensureDatabaseSeeded()
        }

        val periodicWork = PeriodicWorkRequestBuilder<FarmReminderWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build()
            )
            .build()

        runCatching {
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(this, Configuration.Builder().build())
            }
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "agrinova_farm_reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { container.httpClient }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    fun triggerImmediateReminderCheck() {
        runCatching {
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(this, Configuration.Builder().build())
            }
            WorkManager.getInstance(this).enqueue(
                OneTimeWorkRequestBuilder<FarmReminderWorker>().build()
            )
        }
    }
}
