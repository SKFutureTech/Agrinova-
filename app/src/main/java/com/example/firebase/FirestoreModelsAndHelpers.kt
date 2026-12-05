package com.example.firebase

import android.util.Log
import androidx.annotation.Keep
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

suspend fun <T> Task<T>.awaitTask(): T {
    if (isComplete) {
        val e = exception
        return if (e == null) {
            @Suppress("UNCHECKED_CAST")
            result as T
        } else {
            throw e
        }
    }
    return suspendCancellableCoroutine { cont ->
        addOnSuccessListener { res ->
            if (cont.isActive) cont.resume(res)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CloudFarmerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val farmerId: String = "",
    val displayName: String = "",
    val username: String = "",
    val village: String = "",
    val district: String = "",
    val state: String = "",
    val country: String = "India",
    val farmingInterests: String = "",
    val cropsCultivated: String = "",
    val experienceYears: String = "",
    val bio: String = "",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val avatarData: String = "",
    val role: String = "FARMER",
    val officerSpecialty: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isOfficer: Boolean get() = role.equals("OFFICER", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class CloudFollowRelation(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    val followerName: String = "",
    val followerFarmerId: String = "",
    val targetName: String = "",
    val targetFarmerId: String = "",
    val status: String = "ACCEPTED",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val isPending: Boolean get() = status == "PENDING"
    val isAccepted: Boolean get() = status != "PENDING"
}

@Keep
@IgnoreExtraProperties
data class CloudCommunityPost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val farmerId: String = "",
    val authorName: String = "",
    val district: String = "",
    val state: String = "",
    val category: String = "CROP_UPDATE",
    val content: String = "",
    val mediaData: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val reportCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPostComment(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val farmerId: String = "",
    val authorName: String = "",
    val commentText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudUserNotification(
    @DocumentId val id: String = "",
    val type: String = "NEW_FOLLOWER",
    val fromUid: String = "",
    val fromFarmerId: String = "",
    val fromName: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun canonicalConversationId(uidA: String, uidB: String): Triple<String, String, String> {
    val (u1, u2) = if (uidA <= uidB) uidA to uidB else uidB to uidA
    return Triple("${u1}_${u2}", u1, u2)
}

@Keep
@IgnoreExtraProperties
data class CloudConversation(
    @DocumentId val id: String = "",
    val user1Uid: String = "",
    val user2Uid: String = "",
    val participantUids: List<String> = emptyList(),
    val user1Name: String = "",
    val user1FarmerId: String = "",
    val user2Name: String = "",
    val user2FarmerId: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val user1UnreadCount: Long = 0L,
    val user2UnreadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun partnerUid(myUid: String): String = if (user1Uid == myUid) user2Uid else user1Uid
    fun partnerName(myUid: String): String = if (user1Uid == myUid) user2Name else user1Name
    fun partnerFarmerId(myUid: String): String = if (user1Uid == myUid) user2FarmerId else user1FarmerId
    fun myUnreadCount(myUid: String): Int =
        (if (user1Uid == myUid) user1UnreadCount else user2UnreadCount).toInt().coerceAtLeast(0)
}

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val receiverUid: String = "",
    val senderName: String = "",
    val senderFarmerId: String = "",
    val text: String = "",
    val mediaData: String = "",
    val status: String = "SENT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

