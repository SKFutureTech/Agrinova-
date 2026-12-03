package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "crops", indices = [Index(value = ["nameEn"], unique = true)])
data class CropEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameHi: String,
    val wikiKey: String,
    val nameGu: String,
    val category: String,
    val season: String,
    val seedGuj: String,
    val lookGuj: String,
    val rate: String,
    val germ: String,
    val methodGuj: String,
    val seasonGuj: String,
    val careGuj: String,
    val harvest: String,
    val special: String,
    val seedHin: String,
    val lookHin: String,
    val methodHin: String,
    val isFavorite: Boolean = false
)

@Entity(tableName = "medicines", indices = [Index(value = ["nameEn"], unique = true)])
data class MedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameGu: String,
    val typeGu: String,
    val price100: Int,
    val price1L: Int,
    val dosage: String,
    val target: String,
    val safety: String,
    val waitDays: Int
)

@Entity(tableName = "diagnosis_history")
data class DiagnosisHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropNameEn: String,
    val cropNameLocal: String,
    val symptomLabel: String,
    val severity: String,
    val summaryText: String,
    val imageUri: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val medicineNameEn: String,
    val quantity: Int = 1
)

@Entity(tableName = "diary_entries")
data class DiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val note: String,
    val dateIso: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "in" or "out"
    val amount: Double,
    val categoryKey: String,
    val note: String,
    val dateIso: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "crop_tracker")
data class CropTrackerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropNameEn: String,
    val sowingDateIso: String,
    val bigha: Double,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val cropNameEn: String? = null,
    val dueDateIso: String,
    val isDone: Boolean = false
)

@Entity(tableName = "farm_tasks")
data class FarmTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueDateIso: String,
    val isDone: Boolean = false
)

@Entity(tableName = "irrigation_schedules")
data class IrrigationScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropOrField: String,
    val intervalDays: Int,
    val lastWateredIso: String
)

@Entity(tableName = "livestock")
data class LivestockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameOrTag: String,
    val nextVaccineIso: String
)

@Entity(tableName = "milk_logs")
data class MilkLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val litres: Double,
    val pricePerLitre: Double,
    val dateIso: String
)

@Entity(tableName = "labour_logs")
data class LabourLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workerName: String,
    val dailyWage: Double,
    val dayFraction: Double, // 1.0 Full, 0.5 Half
    val dateIso: String
)

@Entity(tableName = "farm_contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String,
    val phone: String
)

@Entity(tableName = "mandi_logs")
data class MandiLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cropLabel: String,
    val pricePerQuintal: Double,
    val dateIso: String
)

@Entity(tableName = "field_polygon_points")
data class FieldPolygonPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Int
)

@Entity(tableName = "community_posts")
data class CommunityPostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val farmerId: String,
    val authorName: String,
    val district: String,
    val state: String,
    val category: String,
    val content: String,
    val imageUri: String = "",
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "post_comments")
data class PostCommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val postId: Long,
    val authorName: String,
    val farmerId: String,
    val commentText: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications", indices = [Index(value = ["dedupeKey"], unique = true)])
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupeKey: String,
    val category: String,
    val title: String,
    val body: String,
    val targetRoute: String,
    val isRead: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_news")
data class CachedNewsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val translatedTitle: String?,
    val source: String,
    val link: String,
    val publishedAtMillis: Long,
    val regionKey: String,
    val langCode: String,
    val isBookmarked: Boolean = false,
    val isAiTranslated: Boolean = false
)

@Entity(tableName = "cached_weather")
data class CachedWeatherEntity(
    @PrimaryKey val locationKey: String,
    val payloadJson: String,
    val placeLabel: String,
    val fetchedAtMillis: Long
)
