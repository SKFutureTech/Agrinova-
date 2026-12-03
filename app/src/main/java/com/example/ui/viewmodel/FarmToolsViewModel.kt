package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import com.example.data.local.ContactEntity
import com.example.data.local.CropTrackerEntity
import com.example.data.local.DiaryEntryEntity
import com.example.data.local.FarmTaskEntity
import com.example.data.local.FieldPolygonPointEntity
import com.example.data.local.IrrigationScheduleEntity
import com.example.data.local.LabourLogEntity
import com.example.data.local.LedgerEntryEntity
import com.example.data.local.LivestockEntity
import com.example.data.local.MandiLogEntity
import com.example.data.local.MilkLogEntity
import com.example.data.local.ReminderEntity
import com.example.data.model.AppLanguage
import com.example.data.model.CropInfo
import com.example.data.model.LatLonPoint
import com.example.data.model.PolygonMeasurement
import com.example.data.payload.AutoCalendarCrop
import com.example.domain.calculators.FarmCalculators
import com.example.notifications.FarmReminderWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FarmToolsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    private val dao = app.container.database.farmRecordDao()
    private val prefs = app.container.userPrefs

    val ledgerEntries: StateFlow<List<LedgerEntryEntity>> = dao.observeLedger()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trackerEntries: StateFlow<List<CropTrackerEntity>> = dao.observeTracker()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = dao.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val farmTasks: StateFlow<List<FarmTaskEntity>> = dao.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayDoneKeys: StateFlow<Set<String>> = prefs.todayDoneKeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val diaryEntries: StateFlow<List<DiaryEntryEntity>> = dao.observeDiary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val irrigationSchedules: StateFlow<List<IrrigationScheduleEntity>> = dao.observeIrrigation()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val livestockList: StateFlow<List<LivestockEntity>> = dao.observeLivestock()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val milkLogs: StateFlow<List<MilkLogEntity>> = dao.observeMilkLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val labourLogs: StateFlow<List<LabourLogEntity>> = dao.observeLabourLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contacts: StateFlow<List<ContactEntity>> = dao.observeContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mandiLogs: StateFlow<List<MandiLogEntity>> = dao.observeMandiLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val polygonPoints: StateFlow<List<FieldPolygonPointEntity>> = dao.observePolygonPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val polygonMeasurement: StateFlow<PolygonMeasurement> = polygonPoints
        .map { pts ->
            FarmCalculators.calculatePolygonArea(
                pts.map { LatLonPoint(it.latitude, it.longitude, it.accuracyMeters) }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PolygonMeasurement(0.0, 0.0, emptyList()))

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // Ledger
    fun addLedger(kind: String, amount: Double, categoryKey: String, note: String, dateIso: String = todayIso()) {
        if (amount <= 0) return
        viewModelScope.launch {
            dao.insertLedger(LedgerEntryEntity(kind = kind, amount = amount, categoryKey = categoryKey, note = note.trim(), dateIso = dateIso))
            prefs.addPoints(2)
        }
    }

    fun deleteLedger(id: Long) = viewModelScope.launch { dao.deleteLedger(id) }

    // Crop Tracker + auto harvest reminder
    fun addTrackedCrop(crop: CropInfo, sowingIso: String, bigha: Double) {
        viewModelScope.launch {
            dao.insertTracker(CropTrackerEntity(cropNameEn = crop.nameEn, sowingDateIso = sowingIso, bigha = bigha))
            val harvestRange = FarmCalculators.parseHarvestDays(crop.seed.harvest)
            if (harvestRange != null) {
                val dueIso = FarmReminderWorker.addDaysIso(sowingIso, harvestRange.first)
                dao.insertReminder(
                    ReminderEntity(
                        title = "🌾 ${crop.nameGu} Harvest",
                        cropNameEn = crop.nameEn,
                        dueDateIso = dueIso
                    )
                )
            }
            prefs.addPoints(3)
        }
    }

    fun deleteTrackedCrop(id: Long) = viewModelScope.launch { dao.deleteTracker(id) }

    // Reminders
    fun addReminder(title: String, dueIso: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dao.insertReminder(ReminderEntity(title = title.trim(), dueDateIso = dueIso))
            prefs.addPoints(1)
        }
    }

    fun toggleReminder(id: Long, done: Boolean) = viewModelScope.launch { dao.setReminderDone(id, done) }
    fun deleteReminder(id: Long) = viewModelScope.launch { dao.deleteReminder(id) }

    // Tasks + Today checklist
    fun addTask(title: String, dueIso: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dao.insertTask(FarmTaskEntity(title = title.trim(), dueDateIso = dueIso))
        }
    }

    fun toggleTask(id: Long, done: Boolean) = viewModelScope.launch { dao.setTaskDone(id, done) }
    fun deleteTask(id: Long) = viewModelScope.launch { dao.deleteTask(id) }
    fun toggleTodayTaskKey(key: String) = viewModelScope.launch { prefs.toggleTodayTask(key) }

    // Auto Calendar
    fun generateAutoCalendar(
        crop: AutoCalendarCrop,
        sowingIso: String,
        irrigateEveryDays: Int,
        lang: AppLanguage
    ): String {
        val tasks = FarmCalculators.generateAutoCalendarTasks(crop, sowingIso, lang) { iso, d ->
            FarmReminderWorker.addDaysIso(iso, d)
        }
        viewModelScope.launch {
            tasks.forEach { (title, due) ->
                dao.insertTask(FarmTaskEntity(title = title, dueDateIso = due))
            }
            if (irrigateEveryDays > 0) {
                dao.insertIrrigation(
                    IrrigationScheduleEntity(
                        cropOrField = crop.label(lang),
                        intervalDays = irrigateEveryDays,
                        lastWateredIso = sowingIso
                    )
                )
            }
        }
        return FarmReminderWorker.addDaysIso(sowingIso, crop.offsets.last())
    }

    // Diary
    fun addDiaryNote(note: String) {
        if (note.isBlank()) return
        viewModelScope.launch {
            dao.insertDiary(DiaryEntryEntity(note = note.trim(), dateIso = todayIso()))
            prefs.addPoints(1)
        }
    }

    fun deleteDiary(id: Long) = viewModelScope.launch { dao.deleteDiary(id) }

    // Irrigation
    fun addIrrigation(cropOrField: String, everyDays: Int, lastWateredIso: String) {
        if (cropOrField.isBlank()) return
        viewModelScope.launch {
            dao.insertIrrigation(
                IrrigationScheduleEntity(
                    cropOrField = cropOrField.trim(),
                    intervalDays = everyDays.coerceAtLeast(1),
                    lastWateredIso = lastWateredIso
                )
            )
        }
    }

    fun markWateredToday(id: Long) = viewModelScope.launch { dao.markWatered(id, todayIso()) }
    fun deleteIrrigation(id: Long) = viewModelScope.launch { dao.deleteIrrigation(id) }

    // Livestock & Milk
    fun addLivestock(nameOrTag: String, nextVaccineIso: String) {
        if (nameOrTag.isBlank()) return
        viewModelScope.launch { dao.insertLivestock(LivestockEntity(nameOrTag = nameOrTag.trim(), nextVaccineIso = nextVaccineIso)) }
    }

    fun markVaccineDone(id: Long) {
        val next = FarmReminderWorker.addDaysIso(todayIso(), 180)
        viewModelScope.launch { dao.updateVaccineDate(id, next) }
    }

    fun deleteLivestock(id: Long) = viewModelScope.launch { dao.deleteLivestock(id) }

    fun addMilkLog(litres: Double, pricePerLitre: Double, dateIso: String) {
        if (litres <= 0) return
        viewModelScope.launch { dao.insertMilkLog(MilkLogEntity(litres = litres, pricePerLitre = pricePerLitre, dateIso = dateIso)) }
    }

    fun deleteMilkLog(id: Long) = viewModelScope.launch { dao.deleteMilkLog(id) }

    // Labour
    fun addLabourLog(workerName: String, dailyWage: Double, fraction: Double, dateIso: String) {
        if (workerName.isBlank() || dailyWage <= 0) return
        viewModelScope.launch {
            dao.insertLabourLog(LabourLogEntity(workerName = workerName.trim(), dailyWage = dailyWage, dayFraction = fraction, dateIso = dateIso))
        }
    }

    fun clearWorkerLabour(workerName: String) = viewModelScope.launch { dao.clearWorkerLabour(workerName) }
    fun deleteLabourLog(id: Long) = viewModelScope.launch { dao.deleteLabourLog(id) }

    // Contacts
    fun addContact(name: String, role: String, phone: String) {
        if (name.isBlank() || phone.isBlank()) return
        viewModelScope.launch { dao.insertContact(ContactEntity(name = name.trim(), role = role.trim(), phone = phone.trim())) }
    }

    fun deleteContact(id: Long) = viewModelScope.launch { dao.deleteContact(id) }

    // Mandi Price Log
    fun addMandiLog(cropLabel: String, pricePerQuintal: Double, dateIso: String = todayIso()) {
        if (cropLabel.isBlank() || pricePerQuintal <= 0) return
        viewModelScope.launch {
            dao.insertMandiLog(MandiLogEntity(cropLabel = cropLabel.trim(), pricePerQuintal = pricePerQuintal, dateIso = dateIso))
        }
    }

    fun deleteMandiLog(id: Long) = viewModelScope.launch { dao.deleteMandiLog(id) }

    // GPS Polygon Area
    fun addPolygonPoint(lat: Double, lon: Double, accuracyMeters: Int) {
        viewModelScope.launch {
            dao.insertPolygonPoint(FieldPolygonPointEntity(latitude = lat, longitude = lon, accuracyMeters = accuracyMeters))
        }
    }

    fun undoPolygonPoint() = viewModelScope.launch { dao.undoLastPolygonPoint() }
    fun clearPolygonPoints() = viewModelScope.launch { dao.clearPolygonPoints() }
    fun saveMeasuredBighaToProfile(bigha: Double) = viewModelScope.launch { prefs.updateBigha(bigha) }
}
