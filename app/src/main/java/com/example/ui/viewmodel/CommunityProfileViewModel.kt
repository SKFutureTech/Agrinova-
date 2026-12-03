package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AgriNovaApplication
import com.example.data.local.CommunityPostEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PostCommentEntity
import com.example.data.model.FarmerProfile
import com.example.data.model.NotificationPreferences
import com.example.data.model.PostCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CommunityProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AgriNovaApplication
    private val prefs = app.container.userPrefs
    private val communityDao = app.container.database.communityAndCacheDao()

    val posts: StateFlow<List<CommunityPostEntity>> = communityDao.observePosts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = communityDao.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notificationPrefs: StateFlow<NotificationPreferences> = prefs.notificationPrefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationPreferences())

    private val _selectedCategory = MutableStateFlow<PostCategory?>(null)
    val selectedCategory: StateFlow<PostCategory?> = _selectedCategory.asStateFlow()

    fun setFilterCategory(category: PostCategory?) {
        _selectedCategory.value = category
    }

    fun observeComments(postId: Long): Flow<List<PostCommentEntity>> = communityDao.observeComments(postId)

    fun saveProfile(updated: FarmerProfile, avatarData: String? = null) {
        viewModelScope.launch {
            prefs.updateProfile(updated)
            val committed = prefs.profileFlow.first()
            if (Firebase.auth.currentUser != null) {
                app.container.socialRepository.upsertFarmerProfiles(
                    localProfile = committed,
                    points = prefs.pointsFlow.first(),
                    avatarData = avatarData
                )
            }
        }
    }

    suspend fun persistPickedImageToInternal(uri: Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(app.filesDir, "media").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            app.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            Uri.fromFile(outFile).toString()
        }.getOrNull()
    }

    fun createPost(category: PostCategory, content: String, imageUri: Uri?) {
        if (content.isBlank() && imageUri == null) return
        viewModelScope.launch {
            val prof = prefs.profileFlow.first()
            val storedUri = if (imageUri != null) {
                persistPickedImageToInternal(imageUri, "post").orEmpty()
            } else ""
            communityDao.insertPost(
                CommunityPostEntity(
                    farmerId = prof.farmerId.ifBlank { "KJR-100001" },
                    authorName = prof.name.ifBlank { "Kisan" },
                    district = if (prof.showDistrictPublic) prof.district else "",
                    state = prof.state,
                    category = category.name,
                    content = content.trim(),
                    imageUri = storedUri
                )
            )
            prefs.addPoints(2)
        }
    }

    fun updatePostContent(post: CommunityPostEntity, newContent: String) {
        if (newContent.isBlank()) return
        viewModelScope.launch {
            communityDao.updatePost(
                post.copy(
                    content = newContent.trim(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deletePost(postId: Long) = viewModelScope.launch { communityDao.deletePost(postId) }
    fun toggleLike(post: CommunityPostEntity) = viewModelScope.launch { communityDao.toggleLike(post.id, !post.isLiked) }
    fun toggleBookmark(post: CommunityPostEntity) = viewModelScope.launch { communityDao.toggleBookmarkPost(post.id, !post.isBookmarked) }

    fun addComment(postId: Long, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val prof = prefs.profileFlow.first()
            communityDao.insertComment(
                PostCommentEntity(
                    postId = postId,
                    authorName = prof.name.ifBlank { "Kisan" },
                    farmerId = prof.farmerId.ifBlank { "KJR-100001" },
                    commentText = text.trim()
                )
            )
        }
    }

    fun markNotificationRead(id: Long) = viewModelScope.launch { communityDao.markNotificationRead(id) }
    fun markAllNotificationsRead() = viewModelScope.launch { communityDao.markAllNotificationsRead() }
    fun deleteNotification(id: Long) = viewModelScope.launch { communityDao.deleteNotification(id) }
    fun updateNotificationPrefs(newPrefs: NotificationPreferences) = viewModelScope.launch { prefs.setNotificationPrefs(newPrefs) }
    fun triggerManualAlertCheck(context: Context) {
        app.triggerImmediateReminderCheck()
    }
}
