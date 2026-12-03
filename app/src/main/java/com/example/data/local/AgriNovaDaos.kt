package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM crops ORDER BY id ASC")
    fun observeAllCrops(): Flow<List<CropEntity>>

    @Query("SELECT COUNT(*) FROM crops")
    suspend fun getCropCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrops(crops: List<CropEntity>)

    @Query("UPDATE crops SET isFavorite = :favorite WHERE nameEn = :nameEn")
    suspend fun setCropFavorite(nameEn: String, favorite: Boolean)

    @Query("SELECT * FROM crops WHERE isFavorite = 1 ORDER BY nameEn ASC")
    fun observeFavoriteCrops(): Flow<List<CropEntity>>

    @Query("SELECT * FROM medicines ORDER BY id ASC")
    fun observeAllMedicines(): Flow<List<MedicineEntity>>

    @Query("SELECT COUNT(*) FROM medicines")
    suspend fun getMedicineCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMedicines(medicines: List<MedicineEntity>)
}

@Dao
interface FarmRecordDao {
    // Diagnosis History
    @Query("SELECT * FROM diagnosis_history ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeDiagnosisHistory(): Flow<List<DiagnosisHistoryEntity>>

    @Insert
    suspend fun insertDiagnosis(entry: DiagnosisHistoryEntity)

    @Query("DELETE FROM diagnosis_history WHERE id = :id")
    suspend fun deleteDiagnosis(id: Long)

    @Query("DELETE FROM diagnosis_history")
    suspend fun clearDiagnosisHistory()

    // Cart
    @Query("SELECT * FROM cart_items ORDER BY medicineNameEn ASC")
    fun observeCart(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE medicineNameEn = :name LIMIT 1")
    suspend fun getCartItem(name: String): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE medicineNameEn = :name")
    suspend fun deleteCartItem(name: String)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()

    // Diary
    @Query("SELECT * FROM diary_entries ORDER BY createdAtMillis DESC")
    fun observeDiary(): Flow<List<DiaryEntryEntity>>

    @Insert
    suspend fun insertDiary(entry: DiaryEntryEntity)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteDiary(id: Long)

    // Ledger
    @Query("SELECT * FROM ledger_entries ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeLedger(): Flow<List<LedgerEntryEntity>>

    @Insert
    suspend fun insertLedger(entry: LedgerEntryEntity)

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteLedger(id: Long)

    // Crop Tracker
    @Query("SELECT * FROM crop_tracker ORDER BY createdAtMillis DESC")
    fun observeTracker(): Flow<List<CropTrackerEntity>>

    @Insert
    suspend fun insertTracker(entry: CropTrackerEntity)

    @Query("DELETE FROM crop_tracker WHERE id = :id")
    suspend fun deleteTracker(id: Long)

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY isDone ASC, dueDateIso ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isDone = 0")
    suspend fun getPendingReminders(): List<ReminderEntity>

    @Insert
    suspend fun insertReminder(entry: ReminderEntity)

    @Query("UPDATE reminders SET isDone = :done WHERE id = :id")
    suspend fun setReminderDone(id: Long, done: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    // Farm Tasks
    @Query("SELECT * FROM farm_tasks ORDER BY isDone ASC, dueDateIso ASC")
    fun observeTasks(): Flow<List<FarmTaskEntity>>

    @Query("SELECT * FROM farm_tasks WHERE isDone = 0")
    suspend fun getPendingTasks(): List<FarmTaskEntity>

    @Insert
    suspend fun insertTask(entry: FarmTaskEntity)

    @Query("UPDATE farm_tasks SET isDone = :done WHERE id = :id")
    suspend fun setTaskDone(id: Long, done: Boolean)

    @Query("DELETE FROM farm_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    // Irrigation
    @Query("SELECT * FROM irrigation_schedules ORDER BY lastWateredIso ASC")
    fun observeIrrigation(): Flow<List<IrrigationScheduleEntity>>

    @Query("SELECT * FROM irrigation_schedules")
    suspend fun getAllIrrigation(): List<IrrigationScheduleEntity>

    @Insert
    suspend fun insertIrrigation(entry: IrrigationScheduleEntity)

    @Query("UPDATE irrigation_schedules SET lastWateredIso = :dateIso WHERE id = :id")
    suspend fun markWatered(id: Long, dateIso: String)

    @Query("DELETE FROM irrigation_schedules WHERE id = :id")
    suspend fun deleteIrrigation(id: Long)

    // Livestock & Milk
    @Query("SELECT * FROM livestock ORDER BY nextVaccineIso ASC")
    fun observeLivestock(): Flow<List<LivestockEntity>>

    @Query("SELECT * FROM livestock")
    suspend fun getAllLivestock(): List<LivestockEntity>

    @Insert
    suspend fun insertLivestock(entry: LivestockEntity)

    @Query("UPDATE livestock SET nextVaccineIso = :nextDate WHERE id = :id")
    suspend fun updateVaccineDate(id: Long, nextDate: String)

    @Query("DELETE FROM livestock WHERE id = :id")
    suspend fun deleteLivestock(id: Long)

    @Query("SELECT * FROM milk_logs ORDER BY dateIso DESC, id DESC")
    fun observeMilkLogs(): Flow<List<MilkLogEntity>>

    @Insert
    suspend fun insertMilkLog(entry: MilkLogEntity)

    @Query("DELETE FROM milk_logs WHERE id = :id")
    suspend fun deleteMilkLog(id: Long)

    // Labour
    @Query("SELECT * FROM labour_logs ORDER BY dateIso DESC, id DESC")
    fun observeLabourLogs(): Flow<List<LabourLogEntity>>

    @Insert
    suspend fun insertLabourLog(entry: LabourLogEntity)

    @Query("DELETE FROM labour_logs WHERE id = :id")
    suspend fun deleteLabourLog(id: Long)

    @Query("DELETE FROM labour_logs WHERE LOWER(workerName) = LOWER(:workerName)")
    suspend fun clearWorkerLabour(workerName: String)

    // Contacts
    @Query("SELECT * FROM farm_contacts ORDER BY name ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Insert
    suspend fun insertContact(entry: ContactEntity)

    @Query("DELETE FROM farm_contacts WHERE id = :id")
    suspend fun deleteContact(id: Long)

    // Mandi Log
    @Query("SELECT * FROM mandi_logs ORDER BY dateIso ASC, id ASC")
    fun observeMandiLogs(): Flow<List<MandiLogEntity>>

    @Insert
    suspend fun insertMandiLog(entry: MandiLogEntity)

    @Query("DELETE FROM mandi_logs WHERE id = :id")
    suspend fun deleteMandiLog(id: Long)

    // Polygon Area
    @Query("SELECT * FROM field_polygon_points ORDER BY id ASC")
    fun observePolygonPoints(): Flow<List<FieldPolygonPointEntity>>

    @Insert
    suspend fun insertPolygonPoint(pt: FieldPolygonPointEntity)

    @Query("DELETE FROM field_polygon_points WHERE id = (SELECT MAX(id) FROM field_polygon_points)")
    suspend fun undoLastPolygonPoint()

    @Query("DELETE FROM field_polygon_points")
    suspend fun clearPolygonPoints()
}

@Dao
interface CommunityAndCacheDao {
    // Community Posts & Comments
    @Query("SELECT * FROM community_posts ORDER BY createdAtMillis DESC")
    fun observePosts(): Flow<List<CommunityPostEntity>>

    @Insert
    suspend fun insertPost(post: CommunityPostEntity): Long

    @Update
    suspend fun updatePost(post: CommunityPostEntity)

    @Query("DELETE FROM community_posts WHERE id = :postId")
    suspend fun deletePost(postId: Long)

    @Query("UPDATE community_posts SET isLiked = :liked, likesCount = CASE WHEN :liked THEN likesCount + 1 ELSE MAX(0, likesCount - 1) END WHERE id = :postId")
    suspend fun toggleLike(postId: Long, liked: Boolean)

    @Query("UPDATE community_posts SET isBookmarked = :bookmarked WHERE id = :postId")
    suspend fun toggleBookmarkPost(postId: Long, bookmarked: Boolean)

    @Query("SELECT * FROM post_comments WHERE postId = :postId ORDER BY createdAtMillis ASC")
    fun observeComments(postId: Long): Flow<List<PostCommentEntity>>

    @Insert
    suspend fun insertComment(comment: PostCommentEntity)

    // Notifications
    @Query("SELECT * FROM notifications ORDER BY createdAtMillis DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadNotificationCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotificationIfNew(notification: NotificationEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteNotification(id: Long)

    // News Cache
    @Query("SELECT * FROM cached_news WHERE regionKey = :regionKey AND langCode = :langCode ORDER BY publishedAtMillis DESC")
    fun observeNews(regionKey: String, langCode: String): Flow<List<CachedNewsEntity>>

    @Query("SELECT * FROM cached_news WHERE isBookmarked = 1 ORDER BY publishedAtMillis DESC")
    fun observeBookmarkedNews(): Flow<List<CachedNewsEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewsArticles(items: List<CachedNewsEntity>)

    @Query("UPDATE cached_news SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setNewsBookmark(id: String, bookmarked: Boolean)

    @Query("UPDATE cached_news SET translatedTitle = :translated, isAiTranslated = 1 WHERE id = :id")
    suspend fun updateTranslatedTitle(id: String, translated: String)

    // Weather Cache
    @Query("SELECT * FROM cached_weather WHERE locationKey = :key LIMIT 1")
    suspend fun getCachedWeather(key: String): CachedWeatherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCachedWeather(entry: CachedWeatherEntity)
}
