package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.AgriNovaApplication
import com.example.data.local.NotificationEntity
import com.example.data.model.AppLanguage
import com.example.data.model.NotificationCategory
import com.example.data.remote.WeatherLoadResult
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FarmReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AgriNovaApplication ?: return Result.success()
        val prefs = app.container.userPrefs
        val dao = app.container.database.farmRecordDao()
        val communityDao = app.container.database.communityAndCacheDao()

        val profile = prefs.profileFlow.first()
        if (profile.name.isBlank()) return Result.success()

        val lang = prefs.languageFlow.first()
        val ntfPrefs = prefs.notificationPrefsFlow.first()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val dueItems = mutableListOf<String>()
        if (ntfPrefs.farmRemindersEnabled) {
            dao.getPendingTasks().filter { it.dueDateIso.isNotBlank() && it.dueDateIso <= today }.forEach {
                dueItems.add("✅ ${it.title}")
            }
            dao.getPendingReminders().filter { it.dueDateIso <= today }.forEach {
                dueItems.add("⏰ ${it.title}")
            }
            dao.getAllIrrigation().forEach { irr ->
                val nextDate = addDaysIso(irr.lastWateredIso, irr.intervalDays)
                if (nextDate <= today) {
                    dueItems.add("💧 ${irr.cropOrField}")
                }
            }
        }
        if (ntfPrefs.vaccineAlertsEnabled) {
            dao.getAllLivestock().forEach { animal ->
                val daysUntil = daysBetweenIso(today, animal.nextVaccineIso)
                if (daysUntil <= 3) {
                    dueItems.add("💉 ${animal.nameOrTag}")
                }
            }
        }

        if (dueItems.isNotEmpty()) {
            val l3 = { gu: String, hi: String, en: String ->
                when (lang) { AppLanguage.GU -> gu; AppLanguage.HI -> hi; AppLanguage.EN -> en }
            }
            val title = "🌿 " + l3("આજના ખેતી કામ", "आज के खेती काम", "Today's Farm Work")
            val body = dueItems.take(4).joinToString(" | ")
            val inserted = communityDao.insertNotificationIfNew(
                NotificationEntity(
                    dedupeKey = "due|$today|${dueItems.size}",
                    category = NotificationCategory.FARM_REMINDER.name,
                    title = title,
                    body = body,
                    targetRoute = "today"
                )
            )
            if (inserted > 0) {
                NotificationHelper.showNotification(
                    context = applicationContext,
                    channelId = NotificationHelper.CHANNEL_REMINDERS,
                    notificationId = 2001,
                    title = title,
                    body = body,
                    targetRoute = "today"
                )
            }
        }

        if (ntfPrefs.weatherAlertsEnabled && profile.lat != null && profile.lon != null) {
            val res = app.container.weatherService.fetchForecast(
                lat = profile.lat,
                lon = profile.lon,
                placeLabel = profile.placeLabel.ifBlank { profile.village },
                forceRefresh = false
            )
            if (res is WeatherLoadResult.Success) {
                val f = res.forecast
                val todayIdx = f.dailyDates.indexOf(f.currentTimeIso.take(10)).let { if (it >= 0) it else 0 }
                val alerts = mutableListOf<String>()
                val l3 = { gu: String, hi: String, en: String ->
                    when (lang) { AppLanguage.GU -> gu; AppLanguage.HI -> hi; AppLanguage.EN -> en }
                }
                for (offset in 0..1) {
                    val idx = todayIdx + offset
                    if (idx < f.dailyDates.size) {
                        val dayLbl = if (offset == 0) l3("આજે", "आज", "Today") else l3("કાલે", "कल", "Tomorrow")
                        val rain = f.dailyPrecipSum.getOrElse(idx) { 0.0 }
                        val minC = f.dailyTempMin.getOrElse(idx) { 20.0 }
                        val maxC = f.dailyTempMax.getOrElse(idx) { 30.0 }
                        if (rain >= 10.0) alerts.add("🌧️ $dayLbl: ${l3("ભારે વરસાદ", "भारी बारिश", "Heavy rain")} ${rain.toInt()} mm")
                        if (minC <= 5.0) alerts.add("🥶 $dayLbl: ${l3("ઠંડી/હિમનો ખતરો", "पाला/ठंड का खतरा", "Frost/cold risk")} ${minC.toInt()}°C")
                        if (maxC >= 42.0) alerts.add("🔥 $dayLbl: ${l3("અતિ ગરમી", "भीषण गर्मी", "Extreme heat")} ${maxC.toInt()}°C")
                    }
                }
                if (alerts.isNotEmpty()) {
                    val title = "⚠️ " + l3("હવામાન ચેતવણી", "मौसम चेतावनी", "Weather Alert")
                    val body = alerts.joinToString(" | ")
                    val inserted = communityDao.insertNotificationIfNew(
                        NotificationEntity(
                            dedupeKey = "wx|$today",
                            category = NotificationCategory.WEATHER_ALERT.name,
                            title = title,
                            body = body,
                            targetRoute = "weather"
                        )
                    )
                    if (inserted > 0) {
                        NotificationHelper.showNotification(
                            context = applicationContext,
                            channelId = NotificationHelper.CHANNEL_WEATHER,
                            notificationId = 2002,
                            title = title,
                            body = body,
                            targetRoute = "weather"
                        )
                    }
                }
            }
        }

        return Result.success()
    }

    companion object {
        fun addDaysIso(isoDate: String, days: Int): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val d = runCatching { fmt.parse(isoDate) }.getOrNull() ?: Date()
            val cal = Calendar.getInstance().apply {
                time = d
                add(Calendar.DAY_OF_YEAR, days)
            }
            return fmt.format(cal.time)
        }

        fun daysBetweenIso(fromIso: String, toIso: String): Int {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val a = runCatching { fmt.parse(fromIso)?.time }.getOrNull() ?: return 0
            val b = runCatching { fmt.parse(toIso)?.time }.getOrNull() ?: return 0
            return ((b - a) / 86_400_000L).toInt()
        }
    }
}
