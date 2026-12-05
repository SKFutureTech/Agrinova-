package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.FarmerProfile
import com.example.data.model.PostCategory
import com.example.firebase.CloudChatMessage
import com.example.firebase.CloudCommunityPost
import com.example.firebase.CloudConversation
import com.example.firebase.CloudFarmerProfile
import com.example.firebase.CloudFollowRelation
import com.example.firebase.CloudPostComment
import com.example.firebase.CloudUiState
import com.example.firebase.CloudUserNotification
import com.example.firebase.FirestoreSocialRepository
import com.example.firebase.canonicalConversationId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingOutgoingMessage(
    val localId: String,
    val partnerUid: String,
    val text: String,
    val mediaData: String?,
    val isFailed: Boolean = false,
    val errorMessage: String? = null
)

data class ChatNotificationEvent(
    val senderUid: String,
    val senderName: String,
    val senderFarmerId: String,
    val preview: String
)

class CloudCommunityViewModel(
    private val repository: FirestoreSocialRepository,
    private val userPrefs: UserPreferencesRepository,
    val currentUserId: String
) : ViewModel() {

    val publicFarmersState: StateFlow<CloudUiState<List<CloudFarmerProfile>>> =
        repository.observePublicFarmers()
            .map<List<CloudFarmerProfile>, CloudUiState<List<CloudFarmerProfile>>> { CloudUiState.Success(it) }
            .catch { emit(CloudUiState.Error(it.localizedMessage ?: "Failed to load farmer directory.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val myPublicProfile: StateFlow<CloudFarmerProfile?> =
        repository.observeMyPublicProfile(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val following: StateFlow<List<CloudFollowRelation>> =
        repository.observeFollowing(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val followers: StateFlow<List<CloudFollowRelation>> =
        repository.observeFollowers(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val acceptedFollowing: StateFlow<List<CloudFollowRelation>> = following
        .map { list -> list.filter { it.isAccepted } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val acceptedFollowers: StateFlow<List<CloudFollowRelation>> = followers
        .map { list -> list.filter { it.isAccepted } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sentFollowRequests: StateFlow<List<CloudFollowRelation>> = following
        .map { list -> list.filter { it.isPending } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val incomingFollowRequests: StateFlow<List<CloudFollowRelation>> = followers
        .map { list -> list.filter { it.isPending } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val postsState: StateFlow<CloudUiState<List<CloudCommunityPost>>> =
        repository.observeCommunityPosts()
            .map<List<CloudCommunityPost>, CloudUiState<List<CloudCommunityPost>>> { CloudUiState.Success(it) }
            .catch { emit(CloudUiState.Error(it.localizedMessage ?: "Failed to load community feed.")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudUiState.Loading)

    val cloudNotifications: StateFlow<List<CloudUserNotification>> =
        repository.observeCloudNotifications(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conversationsState: StateFlow<CloudUiState<List<CloudConversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<CloudConversation>, CloudUiState<List<CloudConversation>>> { CloudUiState.Success(it) }
            .catch { emit(CloudUiState.Error(it.localizedMessage ?: "Failed to load chats.")) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, CloudUiState.Loading)

    val totalUnreadChats: StateFlow<Int> = conversationsState
        .map { state ->
            (state as? CloudUiState.Success)?.data?.sumOf { it.myUnreadCount(currentUserId) } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _pendingFollowUids = MutableStateFlow<Set<String>>(emptySet())
    val pendingFollowUids: StateFlow<Set<String>> = _pendingFollowUids.asStateFlow()

    private val _outgoingQueue = MutableStateFlow<List<PendingOutgoingMessage>>(emptyList())
    val outgoingQueue: StateFlow<List<PendingOutgoingMessage>> = _outgoingQueue.asStateFlow()

    private val _activeChatPartnerUid = MutableStateFlow<String?>(null)
    private val _chatNotificationEvents = MutableSharedFlow<ChatNotificationEvent>(extraBufferCapacity = 8)
    val chatNotificationEvents: SharedFlow<ChatNotificationEvent> = _chatNotificationEvents.asSharedFlow()

    private var initialConvBaselineCaptured = false
    private val lastSeenConvUnread = mutableMapOf<String, Int>()
    private val lastSeenConvTimestamp = mutableMapOf<String, Long>()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            ensureProfileSynchronizedIfOnboarded()
        }
        viewModelScope.launch {
            postsState.collect { state ->
                if (state is CloudUiState.Success) {
                    val ids = state.data.map { it.id }.filter { it.isNotBlank() }
                    if (ids.isNotEmpty()) {
                        _likedPostIds.value = repository.fetchLikedPostIds(ids)
                    }
                }
            }
        }
        viewModelScope.launch {
            conversationsState.collect { state ->
                if (state is CloudUiState.Success) {
                    val list = state.data
                    if (!initialConvBaselineCaptured) {
                        list.forEach { c ->
                            lastSeenConvUnread[c.id] = c.myUnreadCount(currentUserId)
                            lastSeenConvTimestamp[c.id] = c.lastMessageAt?.toDate()?.time ?: 0L
                        }
                        initialConvBaselineCaptured = true
                    } else {
                        list.forEach { c ->
                            val unread = c.myUnreadCount(currentUserId)
                            val ts = c.lastMessageAt?.toDate()?.time ?: 0L
                            val prevUnread = lastSeenConvUnread[c.id] ?: 0
                            val prevTs = lastSeenConvTimestamp[c.id] ?: 0L
                            val partnerUid = c.partnerUid(currentUserId)
                            val isNewIncoming = unread > 0 &&
                                c.lastMessageSenderUid.isNotBlank() &&
                                c.lastMessageSenderUid != currentUserId &&
                                (unread > prevUnread || ts > prevTs) &&
                                _activeChatPartnerUid.value != partnerUid

                            if (isNewIncoming) {
                                _chatNotificationEvents.tryEmit(
                                    ChatNotificationEvent(
                                        senderUid = partnerUid,
                                        senderName = c.partnerName(currentUserId),
                                        senderFarmerId = c.partnerFarmerId(currentUserId),
                                        preview = c.lastMessageText
                                    )
                                )
                            }
                            lastSeenConvUnread[c.id] = unread
                            lastSeenConvTimestamp[c.id] = ts
                        }
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setActiveChatPartner(partnerUid: String?) {
        _activeChatPartnerUid.value = partnerUid
    }

    fun observeComments(postId: String): Flow<List<CloudPostComment>> =
        repository.observePostComments(postId).catch { emit(emptyList()) }

    fun observeChatMessages(partnerUid: String): Flow<List<CloudChatMessage>> {
        val convId = canonicalConversationId(currentUserId, partnerUid).first
        return repository.observeMessages(convId, currentUserId).catch { emit(emptyList()) }
    }

    suspend fun resolvePartnerProfile(partnerUid: String): CloudFarmerProfile? {
        val fromCache = (publicFarmersState.value as? CloudUiState.Success)
            ?.data?.firstOrNull { it.userId == partnerUid }
        return fromCache ?: repository.fetchPublicProfile(partnerUid).getOrNull()
    }

    suspend fun ensureProfileSynchronizedIfOnboarded(): CloudFarmerProfile? {
        myPublicProfile.value?.let { return it }
        var prof = userPrefs.profileFlow.first()
        if (prof.name.isBlank() || prof.farmerId.isBlank()) {
            prof = userPrefs.prepareSessionForAuthUser(
                uid = currentUserId,
                displayNameHint = Firebase.auth.currentUser?.displayName
            )
            val priv = repository.fetchPrivateProfile().getOrNull()
            if (priv != null) {
                val restoredName = (priv["name"] as? String).orEmpty()
                if (restoredName.isNotBlank()) {
                    val restored = FarmerProfile(
                        farmerId = (priv["farmerId"] as? String).orEmpty()
                            .ifBlank { UserPreferencesRepository.generateUniqueFarmerIdForUid(currentUserId) },
                        name = restoredName,
                        village = (priv["village"] as? String).orEmpty(),
                        taluka = (priv["taluka"] as? String).orEmpty(),
                        district = (priv["district"] as? String).orEmpty(),
                        state = (priv["state"] as? String).orEmpty().ifBlank { "Gujarat" },
                        bigha = (priv["bigha"] as? Number)?.toDouble() ?: 1.0,
                        mobile = (priv["mobile"] as? String).orEmpty(),
                        bloodGroup = (priv["bloodGroup"] as? String).orEmpty(),
                        showVillagePublic = priv["showVillagePublic"] as? Boolean ?: true,
                        showDistrictPublic = priv["showDistrictPublic"] as? Boolean ?: true,
                        showCropsPublic = priv["showCropsPublic"] as? Boolean ?: true,
                        showExperiencePublic = priv["showExperiencePublic"] as? Boolean ?: true,
                        role = ((priv["role"] as? String).orEmpty())
                            .let { if (it.equals("OFFICER", ignoreCase = true)) "OFFICER" else "FARMER" },
                        officerSpecialty = (priv["officerSpecialty"] as? String).orEmpty()
                    )
                    userPrefs.restoreCloudProfile(
                        uid = currentUserId,
                        profile = restored,
                        points = (priv["points"] as? Number)?.toInt(),
                        markOnboarded = restoredName.isNotBlank() && !restoredName.equals("Farmer", ignoreCase = true)
                    )
                    prof = restored
                }
            }
        }

        val effectiveProf = prof.copy(
            farmerId = prof.farmerId.ifBlank { UserPreferencesRepository.generateUniqueFarmerIdForUid(currentUserId) },
            name = prof.name.ifBlank { Firebase.auth.currentUser?.displayName?.trim().orEmpty().ifBlank { "Farmer" } }
        )
        val pts = userPrefs.pointsFlow.first()
        repository.upsertFarmerProfiles(effectiveProf, pts)
        return CloudFarmerProfile(
            id = currentUserId,
            userId = currentUserId,
            farmerId = effectiveProf.farmerId,
            displayName = effectiveProf.name,
            username = effectiveProf.username.ifBlank { "kisan" },
            village = if (effectiveProf.showVillagePublic) effectiveProf.village else "",
            district = if (effectiveProf.showDistrictPublic) effectiveProf.district else "",
            state = effectiveProf.state,
            country = effectiveProf.country,
            farmingInterests = effectiveProf.farmingInterests,
            cropsCultivated = if (effectiveProf.showCropsPublic) effectiveProf.cropsCultivated else "",
            experienceYears = if (effectiveProf.showExperiencePublic) effectiveProf.experienceYears else "",
            bio = effectiveProf.bio,
            role = effectiveProf.role,
            officerSpecialty = effectiveProf.officerSpecialty
        )
    }

    fun syncProfileAndBackup(
        updatedProfile: FarmerProfile,
        points: Int,
        backupJson: String? = null,
        avatarData: String? = null,
        successMsg: String = "Synced to AgriNova Cloud"
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                userPrefs.updateProfile(updatedProfile)
                val committed = userPrefs.profileFlow.first()
                val res = repository.upsertFarmerProfiles(committed, points, backupJson, avatarData)
                res.onSuccess {
                    _feedbackMessage.value = successMsg
                }.onFailure { err ->
                    _feedbackMessage.value = "Sync failed: ${friendlyError(err)}"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _busy.value = false
            }
        }
    }

    fun createPost(category: PostCategory, content: String, mediaData: String? = null) {
        if (content.isBlank() && mediaData.isNullOrBlank()) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val prof = userPrefs.profileFlow.first()
                val myCloud = ensureProfileSynchronizedIfOnboarded()
                val res = repository.createCommunityPost(prof, myCloud, category, content, mediaData)
                res.onSuccess {
                    userPrefs.addPoints(2)
                    _feedbackMessage.value = "Post published to community (+2 pts)"
                }.onFailure { err ->
                    _feedbackMessage.value = "Could not publish: ${friendlyError(err)}"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _busy.value = false
            }
        }
    }

    fun editPost(postId: String, category: PostCategory, content: String, mediaData: String? = null) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.updateCommunityPost(postId, category, content, mediaData)
                .onSuccess { _feedbackMessage.value = "Post updated" }
                .onFailure { _feedbackMessage.value = "Update failed: ${friendlyError(it)}" }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deleteCommunityPost(postId, myPublicProfile.value)
                .onSuccess { _feedbackMessage.value = "Post deleted" }
                .onFailure { _feedbackMessage.value = "Delete failed: ${friendlyError(it)}" }
        }
    }

    fun toggleLike(post: CloudCommunityPost) {
        val currentlyLiked = _likedPostIds.value.contains(post.id)
        viewModelScope.launch {
            repository.togglePostLike(post, currentlyLiked)
                .onSuccess {
                    _likedPostIds.value = if (currentlyLiked) {
                        _likedPostIds.value - post.id
                    } else {
                        _likedPostIds.value + post.id
                    }
                }
                .onFailure { _feedbackMessage.value = "Like failed: ${friendlyError(it)}" }
        }
    }

    fun addComment(post: CloudCommunityPost, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val prof = userPrefs.profileFlow.first()
            repository.addPostComment(post, prof, text)
                .onFailure { _feedbackMessage.value = "Comment failed: ${friendlyError(it)}" }
        }
    }

    fun reportPost(post: CloudCommunityPost) {
        viewModelScope.launch {
            repository.reportPost(post)
                .onSuccess { _feedbackMessage.value = "Post reported for review" }
                .onFailure { _feedbackMessage.value = "Report failed: ${friendlyError(it)}" }
        }
    }

    fun canMessageUser(partnerUid: String, partnerIsOfficer: Boolean = false): Boolean {
        if (partnerUid.isBlank() || partnerUid == currentUserId) return false
        if (partnerIsOfficer || myPublicProfile.value?.isOfficer == true) return true
        val dirPartner = (publicFarmersState.value as? CloudUiState.Success)
            ?.data?.firstOrNull { it.userId == partnerUid }
        if (dirPartner?.isOfficer == true) return true
        return acceptedFollowing.value.any { it.targetUid == partnerUid } ||
            acceptedFollowers.value.any { it.followerUid == partnerUid }
    }

    fun followFarmer(target: CloudFarmerProfile) {
        if (_pendingFollowUids.value.contains(target.userId)) return
        viewModelScope.launch {
            _pendingFollowUids.value = _pendingFollowUids.value + target.userId
            try {
                val myProfile = ensureProfileSynchronizedIfOnboarded()
                    ?: throw IllegalStateException("Please complete your farmer profile first.")
                repository.followFarmer(myProfile, target)
                    .onSuccess { _feedbackMessage.value = "Follow request sent to ${target.displayName}" }
                    .onFailure { _feedbackMessage.value = "Follow request failed: ${friendlyError(it)}" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = friendlyError(e)
            } finally {
                _pendingFollowUids.value = _pendingFollowUids.value - target.userId
            }
        }
    }

    fun acceptFollowRequest(request: CloudFollowRelation) {
        val followerUid = request.followerUid
        if (followerUid.isBlank() || _pendingFollowUids.value.contains(followerUid)) return
        viewModelScope.launch {
            _pendingFollowUids.value = _pendingFollowUids.value + followerUid
            try {
                val myProfile = ensureProfileSynchronizedIfOnboarded()
                    ?: throw IllegalStateException("Please complete your farmer profile first.")
                repository.acceptFollowRequest(request, myProfile)
                    .onSuccess {
                        _feedbackMessage.value = "Accepted ${request.followerName}'s follow request — messaging unlocked!"
                    }
                    .onFailure { _feedbackMessage.value = "Accept failed: ${friendlyError(it)}" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = friendlyError(e)
            } finally {
                _pendingFollowUids.value = _pendingFollowUids.value - followerUid
            }
        }
    }

    fun declineOrRemoveFollower(followerUid: String, displayName: String, isPending: Boolean) {
        if (followerUid.isBlank() || _pendingFollowUids.value.contains(followerUid)) return
        viewModelScope.launch {
            _pendingFollowUids.value = _pendingFollowUids.value + followerUid
            try {
                repository.declineOrRemoveFollower(followerUid)
                    .onSuccess {
                        _feedbackMessage.value = if (isPending) {
                            "Declined $displayName's follow request"
                        } else {
                            "Removed $displayName from followers"
                        }
                    }
                    .onFailure { _feedbackMessage.value = "Action failed: ${friendlyError(it)}" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = friendlyError(e)
            } finally {
                _pendingFollowUids.value = _pendingFollowUids.value - followerUid
            }
        }
    }

    fun unfollowFarmer(target: CloudFarmerProfile, isPendingRequest: Boolean = false) {
        if (_pendingFollowUids.value.contains(target.userId)) return
        viewModelScope.launch {
            _pendingFollowUids.value = _pendingFollowUids.value + target.userId
            try {
                val myProfile = ensureProfileSynchronizedIfOnboarded()
                    ?: return@launch
                repository.unfollowFarmer(myProfile, target)
                    .onSuccess {
                        _feedbackMessage.value = if (isPendingRequest) {
                            "Cancelled follow request to ${target.displayName}"
                        } else {
                            "Unfollowed ${target.displayName}"
                        }
                    }
                    .onFailure { _feedbackMessage.value = "Unfollow failed: ${friendlyError(it)}" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = friendlyError(e)
            } finally {
                _pendingFollowUids.value = _pendingFollowUids.value - target.userId
            }
        }
    }

    fun ensureChatStarted(partner: CloudFarmerProfile) {
        if (!canMessageUser(partner.userId, partner.isOfficer)) return
        viewModelScope.launch {
            runCatching {
                val myProfile = ensureProfileSynchronizedIfOnboarded() ?: return@launch
                repository.getOrCreateConversation(myProfile, partner)
            }
        }
    }

    fun sendChatMessage(partner: CloudFarmerProfile, rawText: String, mediaData: String? = null) {
        if (!canMessageUser(partner.userId, partner.isOfficer)) {
            _feedbackMessage.value = "Follow & acceptance required before messaging ${partner.displayName}."
            return
        }
        val text = rawText.trim()
        if (text.isBlank() && mediaData.isNullOrBlank()) return
        val localId = UUID.randomUUID().toString()
        val optimistic = PendingOutgoingMessage(
            localId = localId,
            partnerUid = partner.userId,
            text = text,
            mediaData = mediaData,
            isFailed = false
        )
        _outgoingQueue.value = _outgoingQueue.value + optimistic

        viewModelScope.launch {
            try {
                val myProfile = ensureProfileSynchronizedIfOnboarded()
                    ?: throw IllegalStateException("Please complete your farmer profile first.")
                repository.sendPrivateMessage(myProfile, partner, text, mediaData)
                    .onSuccess {
                        _outgoingQueue.value = _outgoingQueue.value.filterNot { it.localId == localId }
                    }
                    .onFailure { err ->
                        val msg = friendlyError(err)
                        _outgoingQueue.value = _outgoingQueue.value.map {
                            if (it.localId == localId) it.copy(isFailed = true, errorMessage = msg) else it
                        }
                        _feedbackMessage.value = "Message failed: $msg"
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = friendlyError(e)
                _outgoingQueue.value = _outgoingQueue.value.map {
                    if (it.localId == localId) it.copy(isFailed = true, errorMessage = msg) else it
                }
                _feedbackMessage.value = "Message failed: $msg"
            }
        }
    }

    fun retryFailedMessage(item: PendingOutgoingMessage, partner: CloudFarmerProfile) {
        _outgoingQueue.value = _outgoingQueue.value.filterNot { it.localId == item.localId }
        sendChatMessage(partner, item.text, item.mediaData)
    }

    fun dismissFailedMessage(localId: String) {
        _outgoingQueue.value = _outgoingQueue.value.filterNot { it.localId == localId }
    }

    fun markChatRead(partnerUid: String, messages: List<CloudChatMessage>) {
        val convId = canonicalConversationId(currentUserId, partnerUid).first
        viewModelScope.launch {
            repository.markConversationRead(convId, messages)
        }
    }

    fun markCloudNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markCloudNotificationRead(notifId)
        }
    }

    fun deleteCloudNotification(notifId: String) {
        viewModelScope.launch {
            repository.deleteCloudNotification(notifId)
        }
    }

    private fun friendlyError(t: Throwable): String {
        val root = generateSequence(t) { it.cause }.firstOrNull { it is FirebaseFirestoreException } ?: t
        return root.localizedMessage ?: "Firestore operation failed."
    }
}
