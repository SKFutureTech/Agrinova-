package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CropEntity::class,
        MedicineEntity::class,
        DiagnosisHistoryEntity::class,
        CartItemEntity::class,
        DiaryEntryEntity::class,
        LedgerEntryEntity::class,
        CropTrackerEntity::class,
        ReminderEntity::class,
        FarmTaskEntity::class,
        IrrigationScheduleEntity::class,
        LivestockEntity::class,
        MilkLogEntity::class,
        LabourLogEntity::class,
        ContactEntity::class,
        MandiLogEntity::class,
        FieldPolygonPointEntity::class,
        CommunityPostEntity::class,
        PostCommentEntity::class,
        NotificationEntity::class,
        CachedNewsEntity::class,
        CachedWeatherEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AgriNovaDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun farmRecordDao(): FarmRecordDao
    abstract fun communityAndCacheDao(): CommunityAndCacheDao

    companion object {
        @Volatile
        private var INSTANCE: AgriNovaDatabase? = null

        fun getInstance(context: Context): AgriNovaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgriNovaDatabase::class.java,
                    "agrinova_database.db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
