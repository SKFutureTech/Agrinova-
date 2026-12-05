package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.model.FarmerProfile
import com.example.data.model.PostCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

class FirestoreSocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observePublicFarmers(limit: Long = 250L): Flow<List<CloudFarmerProfile>> = callbackFlow {
        val path = "farmer_profiles"
        val reg = db.collection(path)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(
                    CloudFarmerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyPublicProfile(uid: String): Flow<CloudFarmerProfile?> = callbackFlow {
        val path = "farmer_profiles/$uid"
        val reg = db.collection("farmer_profiles").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val prof = if (snap != null && snap.exists()) {
                    snap.toObject(
                        CloudFarmerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else null
                trySend(prof)
            }
        awaitClose { reg.remove() }
    }

    fun observeFollowing(uid: String): Flow<List<CloudFollowRelation>> = callbackFlow {
        val path = "follows"
        val reg = db.collection(path)
            .whereEqualTo("followerUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.toObjects(
                        CloudFollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeFollowers(uid: String): Flow<List<CloudFollowRelation>> = callbackFlow {
        val path = "follows"
        val reg = db.collection(path)
            .whereEqualTo("targetUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.toObjects(
                        CloudFollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunityPosts(limit: Long = 80L): Flow<List<CloudCommunityPost>> = callbackFlow {
        val path = "community_posts"
        val reg = db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.toObjects(
                        CloudCommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observePostComments(postId: String): Flow<List<CloudPostComment>> = callbackFlow {
        val path = "community_posts/$postId/comments"
        val reg = db.collection("community_posts").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.toObjects(
                        CloudPostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeCloudNotifications(uid: String): Flow<List<CloudUserNotification>> = callbackFlow {
        val path = "users/$uid/notifications"
        val reg = db.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snap?.toObjects(
                        CloudUserNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).orEmpty()
                )
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchLikedPostIds(postIds: List<String>): Set<String> {
        val uid = auth.currentUser?.uid ?: return emptySet()
        val liked = mutableSetOf<String>()
        for (pid in postIds.take(40)) {
            runCatching {
                val doc = db.collection("community_posts").document(pid)
                    .collection("likes").document(uid).get().awaitTask()
                if (doc.exists()) liked.add(pid)
            }
        }
        return liked
    }

    suspend fun upsertFarmerProfiles(
        localProfile: FarmerProfile,
        points: Int,
        backupJson: String? = null,
        avatarData: String? = null
    ): Result<Unit> {
        var currentPath = "farmer_profiles"
        return try {
            val uid = requireUserId()
            val safeFarmerId = localProfile.farmerId.ifBlank { "KJR-100001" }.take(24)
            val safeName = localProfile.name.trim().ifBlank { "Farmer" }.take(80)
            val safeUsername = localProfile.username.trim().ifBlank {
                safeName.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").ifBlank { "kisan" }
            }.take(40)

            val publicRef = db.collection("farmer_profiles").document(uid)
            currentPath = publicRef.path
            val existingPublic = publicRef.get().awaitTask()

            val publicVillage = if (localProfile.showVillagePublic) localProfile.village.trim().take(80) else ""
            val publicDistrict = if (localProfile.showDistrictPublic) localProfile.district.trim().take(80) else ""
            val publicCrops = if (localProfile.showCropsPublic) localProfile.cropsCultivated.trim().take(200) else ""
            val publicExp = if (localProfile.showExperiencePublic) localProfile.experienceYears.trim().take(40) else ""

            val normalizedRole = if (localProfile.isOfficer) "OFFICER" else "FARMER"
            val safeSpecialty = if (normalizedRole == "OFFICER") localProfile.officerSpecialty.trim().take(120) else ""

            if (!existingPublic.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "farmerId" to safeFarmerId,
                    "displayName" to safeName,
                    "username" to safeUsername,
                    "village" to publicVillage,
                    "district" to publicDistrict,
                    "state" to localProfile.state.trim().take(60),
                    "country" to localProfile.country.trim().ifBlank { "India" }.take(60),
                    "farmingInterests" to localProfile.farmingInterests.trim().take(200),
                    "cropsCultivated" to publicCrops,
                    "experienceYears" to publicExp,
                    "bio" to localProfile.bio.trim().take(300),
                    "role" to normalizedRole,
                    "officerSpecialty" to safeSpecialty,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!avatarData.isNullOrBlank()) {
                    createMap["avatarData"] = avatarData.take(80_000)
                }
                publicRef.set(createMap).awaitTask()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "farmerId" to safeFarmerId,
                    "displayName" to safeName,
                    "username" to safeUsername,
                    "village" to publicVillage,
                    "district" to publicDistrict,
                    "state" to localProfile.state.trim().take(60),
                    "country" to localProfile.country.trim().ifBlank { "India" }.take(60),
                    "farmingInterests" to localProfile.farmingInterests.trim().take(200),
                    "cropsCultivated" to publicCrops,
                    "experienceYears" to publicExp,
                    "bio" to localProfile.bio.trim().take(300),
                    "role" to normalizedRole,
                    "officerSpecialty" to safeSpecialty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (avatarData != null) {
                    updateMap["avatarData"] = avatarData.take(80_000)
                }
                publicRef.update(updateMap).awaitTask()
            }

            val privateRef = db.collection("users").document(uid)
                .collection("private_profile").document("main")
            currentPath = privateRef.path
            val existingPriv = privateRef.get().awaitTask()

            val basePrivate = mutableMapOf<String, Any>(
                "farmerId" to safeFarmerId,
                "name" to safeName,
                "village" to localProfile.village.trim().take(80),
                "taluka" to localProfile.taluka.trim().take(80),
                "district" to localProfile.district.trim().take(80),
                "state" to localProfile.state.trim().take(60),
                "bigha" to localProfile.bigha.coerceAtLeast(0.0),
                "mobile" to localProfile.mobile.trim().take(30),
                "bloodGroup" to localProfile.bloodGroup.trim().take(12),
                "role" to normalizedRole,
                "officerSpecialty" to safeSpecialty,
                "points" to points.coerceAtLeast(0).toLong(),
                "showVillagePublic" to localProfile.showVillagePublic,
                "showDistrictPublic" to localProfile.showDistrictPublic,
                "showCropsPublic" to localProfile.showCropsPublic,
                "showExperiencePublic" to localProfile.showExperiencePublic,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (backupJson != null) {
                basePrivate["backupJson"] = backupJson.take(190_000)
            }

            if (!existingPriv.exists()) {
                basePrivate["userId"] = uid
                basePrivate["createdAt"] = FieldValue.serverTimestamp()
                privateRef.set(basePrivate).awaitTask()
            } else {
                privateRef.update(basePrivate).awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicProfile(uid: String): Result<CloudFarmerProfile?> {
        val path = "farmer_profiles/$uid"
        return try {
            val snap = db.collection("farmer_profiles").document(uid).get().awaitTask()
            val prof = if (snap.exists()) {
                snap.toObject(
                    CloudFarmerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
            Result.success(prof)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPrivateProfile(): Result<Map<String, Any>?> {
        val uid = auth.currentUser?.uid ?: return Result.success(null)
        val path = "users/$uid/private_profile/main"
        return try {
            val snap = db.collection("users").document(uid)
                .collection("private_profile").document("main")
                .get().awaitTask()
            Result.success(snap.data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun followFarmer(
        myProfile: CloudFarmerProfile,
        target: CloudFarmerProfile
    ): Result<Unit> {
        val path = "follows"
        return try {
            val uid = requireUserId()
            require(target.userId.isNotBlank() && target.userId != uid) { "Invalid follow target." }
            val followId = "${uid}_${target.userId}"
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("farmer_profiles").document(uid)
            val targetRef = db.collection("farmer_profiles").document(target.userId)
            val notifRef = db.collection("users").document(target.userId)
                .collection("notifications").document("freq_${uid}_${System.currentTimeMillis()}")

            val myInitial = myRef.get().awaitTask()
            if (!myInitial.exists()) {
                myRef.set(
                    mapOf(
                        "userId" to uid,
                        "farmerId" to myProfile.farmerId.ifBlank { "KJR-100001" }.take(24),
                        "displayName" to myProfile.displayName.trim().ifBlank { "Farmer" }.take(80),
                        "username" to myProfile.username.trim().ifBlank { "kisan" }.take(40),
                        "village" to myProfile.village.trim().take(80),
                        "district" to myProfile.district.trim().take(80),
                        "state" to myProfile.state.trim().ifBlank { "Gujarat" }.take(60),
                        "country" to myProfile.country.trim().ifBlank { "India" }.take(60),
                        "farmingInterests" to myProfile.farmingInterests.trim().take(200),
                        "cropsCultivated" to myProfile.cropsCultivated.trim().take(200),
                        "experienceYears" to myProfile.experienceYears.trim().take(40),
                        "bio" to myProfile.bio.trim().take(300),
                        "role" to (if (myProfile.isOfficer) "OFFICER" else "FARMER"),
                        "officerSpecialty" to (if (myProfile.isOfficer) myProfile.officerSpecialty.trim().take(120) else ""),
                        "followersCount" to 0L,
                        "followingCount" to 0L,
                        "postsCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            }

            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (existingFollow.exists()) return@runTransaction null
                val targetSnap = tx.get(targetRef)
                if (!targetSnap.exists()) {
                    throw IllegalStateException("Target farmer profile was not found in directory.")
                }
                val mySnap = tx.get(myRef)

                val liveFollowerName = (mySnap.getString("displayName") ?: myProfile.displayName)
                    .trim().ifBlank { "Farmer" }.take(80)
                val liveFollowerId = (mySnap.getString("farmerId") ?: myProfile.farmerId)
                    .trim().ifBlank { "KJR-100001" }.take(24)
                val liveTargetName = (targetSnap.getString("displayName") ?: target.displayName)
                    .trim().ifBlank { "Farmer" }.take(80)
                val liveTargetId = (targetSnap.getString("farmerId") ?: target.farmerId)
                    .trim().ifBlank { "KJR-100001" }.take(24)

                tx.set(
                    followRef,
                    mapOf(
                        "followerUid" to uid,
                        "targetUid" to target.userId,
                        "followerName" to liveFollowerName,
                        "followerFarmerId" to liveFollowerId,
                        "targetName" to liveTargetName,
                        "targetFarmerId" to liveTargetId,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "type" to "FOLLOW_REQUEST",
                        "fromUid" to uid,
                        "fromFarmerId" to liveFollowerId,
                        "fromName" to liveFollowerName,
                        "message" to "$liveFollowerName ($liveFollowerId) sent you a follow request".take(300),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFollowRequest(
        request: CloudFollowRelation,
        myProfile: CloudFarmerProfile
    ): Result<Unit> {
        val path = "follows"
        return try {
            val uid = requireUserId()
            require(request.targetUid == uid && request.followerUid.isNotBlank() && request.followerUid != uid) {
                "Invalid follow request."
            }
            val followId = "${request.followerUid}_$uid"
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("farmer_profiles").document(uid)
            val followerRef = db.collection("farmer_profiles").document(request.followerUid)
            val notifRef = db.collection("users").document(request.followerUid)
                .collection("notifications").document("facc_${uid}_${System.currentTimeMillis()}")

            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (!existingFollow.exists()) {
                    throw IllegalStateException("Follow request is no longer active.")
                }
                if (existingFollow.getString("status") != "PENDING") {
                    return@runTransaction null
                }
                val mySnap = tx.get(myRef)
                val followerSnap = tx.get(followerRef)

                val liveMyName = (mySnap.getString("displayName") ?: myProfile.displayName)
                    .trim().ifBlank { "Farmer" }.take(80)
                val liveMyId = (mySnap.getString("farmerId") ?: myProfile.farmerId)
                    .trim().ifBlank { "KJR-100001" }.take(24)

                tx.update(followRef, mapOf("status" to "ACCEPTED"))
                if (mySnap.exists()) {
                    val nextFollowers = (mySnap.getLong("followersCount") ?: 0L).coerceAtLeast(0L) + 1L
                    tx.update(
                        myRef,
                        mapOf(
                            "followersCount" to nextFollowers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (followerSnap.exists()) {
                    val nextFollowing = (followerSnap.getLong("followingCount") ?: 0L).coerceAtLeast(0L) + 1L
                    tx.update(
                        followerRef,
                        mapOf(
                            "followingCount" to nextFollowing,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    notifRef,
                    mapOf(
                        "type" to "FOLLOW_ACCEPTED",
                        "fromUid" to uid,
                        "fromFarmerId" to liveMyId,
                        "fromName" to liveMyName,
                        "message" to "$liveMyName ($liveMyId) accepted your follow request".take(300),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unfollowFarmer(
        myProfile: CloudFarmerProfile,
        target: CloudFarmerProfile
    ): Result<Unit> {
        val path = "follows"
        return try {
            val uid = requireUserId()
            require(target.userId.isNotBlank() && target.userId != uid) { "Invalid unfollow target." }
            val followId = "${uid}_${target.userId}"
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("farmer_profiles").document(uid)
            val targetRef = db.collection("farmer_profiles").document(target.userId)

            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (!existingFollow.exists()) return@runTransaction null
                val wasAccepted = existingFollow.getString("status") != "PENDING"
                val targetSnap = tx.get(targetRef)
                val mySnap = tx.get(myRef)

                tx.delete(followRef)
                if (wasAccepted) {
                    if (targetSnap.exists()) {
                        val currTarget = targetSnap.getLong("followersCount") ?: 0L
                        if (currTarget >= 1L) {
                            tx.update(
                                targetRef,
                                mapOf(
                                    "followersCount" to (currTarget - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    if (mySnap.exists()) {
                        val currMy = mySnap.getLong("followingCount") ?: 0L
                        if (currMy >= 1L) {
                            tx.update(
                                myRef,
                                mapOf(
                                    "followingCount" to (currMy - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                null
            }.awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun declineOrRemoveFollower(followerUid: String): Result<Unit> {
        val path = "follows"
        return try {
            val uid = requireUserId()
            require(followerUid.isNotBlank() && followerUid != uid) { "Invalid follower UID." }
            val followId = "${followerUid}_$uid"
            val followRef = db.collection("follows").document(followId)
            val myRef = db.collection("farmer_profiles").document(uid)
            val followerRef = db.collection("farmer_profiles").document(followerUid)

            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (!existingFollow.exists()) return@runTransaction null
                val wasAccepted = existingFollow.getString("status") != "PENDING"
                val mySnap = tx.get(myRef)
                val followerSnap = tx.get(followerRef)

                tx.delete(followRef)
                if (wasAccepted) {
                    if (mySnap.exists()) {
                        val currFollowers = mySnap.getLong("followersCount") ?: 0L
                        if (currFollowers >= 1L) {
                            tx.update(
                                myRef,
                                mapOf(
                                    "followersCount" to (currFollowers - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    if (followerSnap.exists()) {
                        val currFollowing = followerSnap.getLong("followingCount") ?: 0L
                        if (currFollowing >= 1L) {
                            tx.update(
                                followerRef,
                                mapOf(
                                    "followingCount" to (currFollowing - 1L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                null
            }.awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createCommunityPost(
        localProfile: FarmerProfile,
        myCloudProfile: CloudFarmerProfile?,
        category: PostCategory,
        content: String,
        mediaData: String? = null
    ): Result<Unit> {
        val cleanMedia = mediaData?.takeIf { it.isNotBlank() }?.take(250_000)
        val trimmed = content.trim().ifBlank {
            if (cleanMedia != null) "📸 Farm Photo" else ""
        }.take(1000)
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Post content cannot be empty."))
        var docPath = "community_posts"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("community_posts").document()
            docPath = postRef.path
            val postPayload = mutableMapOf<String, Any>(
                "authorUid" to uid,
                "farmerId" to localProfile.farmerId.ifBlank { "KJR-100001" }.take(24),
                "authorName" to localProfile.name.trim().ifBlank { "Farmer" }.take(80),
                "district" to (if (localProfile.showDistrictPublic) localProfile.district.trim().take(80) else ""),
                "state" to localProfile.state.trim().take(60),
                "category" to category.name,
                "content" to trimmed,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "reportCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanMedia != null) {
                postPayload["mediaData"] = cleanMedia
            }
            val batch = db.batch()
            batch.set(postRef, postPayload)
            if (myCloudProfile != null) {
                batch.update(
                    db.collection("farmer_profiles").document(uid),
                    mapOf(
                        "postsCount" to (myCloudProfile.postsCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityPost(
        postId: String,
        category: PostCategory,
        newContent: String,
        mediaData: String? = null
    ): Result<Unit> {
        val trimmed = newContent.trim().take(1000)
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Post content cannot be empty."))
        val path = "community_posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            val updateMap = mutableMapOf<String, Any>(
                "category" to category.name,
                "content" to trimmed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (mediaData != null) {
                updateMap["mediaData"] = mediaData.take(250_000)
            }
            db.collection("community_posts").document(postId)
                .update(updateMap).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(postId: String, myCloudProfile: CloudFarmerProfile?): Result<Unit> {
        val path = "community_posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank())
            val batch = db.batch()
            batch.delete(db.collection("community_posts").document(postId))
            if (myCloudProfile != null && myCloudProfile.postsCount > 0) {
                batch.update(
                    db.collection("farmer_profiles").document(uid),
                    mapOf(
                        "postsCount" to (myCloudProfile.postsCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(post: CloudCommunityPost, currentlyLiked: Boolean): Result<Unit> {
        val path = "community_posts/${post.id}"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("community_posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to (post.likesCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to (post.likesCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPostComment(
        post: CloudCommunityPost,
        localProfile: FarmerProfile,
        commentText: String
    ): Result<Unit> {
        val trimmed = commentText.trim().take(400)
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        val path = "community_posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("community_posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorUid" to uid,
                    "farmerId" to localProfile.farmerId.ifBlank { "KJR-100001" }.take(24),
                    "authorName" to localProfile.name.trim().ifBlank { "Farmer" }.take(80),
                    "commentText" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to (post.commentsCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportPost(post: CloudCommunityPost): Result<Unit> {
        val path = "community_posts/${post.id}"
        return try {
            requireUserId()
            db.collection("community_posts").document(post.id)
                .update(
                    mapOf(
                        "reportCount" to (post.reportCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markCloudNotificationRead(notifId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notifId"
        return try {
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update(mapOf("read" to true)).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudNotification(notifId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notifId"
        return try {
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(uid: String): Flow<List<CloudConversation>> = callbackFlow {
        val path = "conversations"
        val reg = db.collection(path)
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val sorted = snap?.toObjects(
                    CloudConversation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).orEmpty().sortedByDescending { it.lastMessageAt?.toDate()?.time ?: 0L }
                trySend(sorted)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(convId: String, uid: String): Flow<List<CloudChatMessage>> = callbackFlow {
        val path = "conversations/$convId/messages"
        val reg = db.collection("conversations").document(convId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    close(error)
                    return@addSnapshotListener
                }
                val sorted = snap?.toObjects(
                    CloudChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).orEmpty().sortedWith(
                    compareBy<CloudChatMessage> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        .thenBy { it.id }
                )
                trySend(sorted)
            }
        awaitClose { reg.remove() }
    }

    private suspend fun hasAcceptedFollowOrOfficerConnection(uid: String, partner: CloudFarmerProfile): Boolean {
        if (partner.isOfficer) return true
        val partnerSnap = db.collection("farmer_profiles").document(partner.userId).get().awaitTask()
        if (partnerSnap.exists() && partnerSnap.getString("role").equals("OFFICER", ignoreCase = true)) {
            return true
        }
        val mySnap = db.collection("farmer_profiles").document(uid).get().awaitTask()
        if (mySnap.exists() && mySnap.getString("role").equals("OFFICER", ignoreCase = true)) {
            return true
        }
        val outSnap = db.collection("follows").document("${uid}_${partner.userId}").get().awaitTask()
        if (outSnap.exists() && outSnap.getString("status") != "PENDING") return true
        val inSnap = db.collection("follows").document("${partner.userId}_$uid").get().awaitTask()
        return inSnap.exists() && inSnap.getString("status") != "PENDING"
    }

    suspend fun getOrCreateConversation(
        myProfile: CloudFarmerProfile,
        partner: CloudFarmerProfile
    ): Result<String> {
        val path = "conversations"
        return try {
            val uid = requireUserId()
            require(partner.userId.isNotBlank() && partner.userId != uid) { "Invalid chat recipient." }
            if (!hasAcceptedFollowOrOfficerConnection(uid, partner)) {
                return Result.failure(IllegalStateException("Follow request must be accepted before messaging."))
            }
            val (convId, u1, u2) = canonicalConversationId(uid, partner.userId)
            val convRef = db.collection("conversations").document(convId)
            val existing = convRef.get().awaitTask()
            if (!existing.exists()) {
                val p1 = if (u1 == uid) myProfile else partner
                val p2 = if (u2 == uid) myProfile else partner
                convRef.set(
                    mapOf(
                        "user1Uid" to u1,
                        "user2Uid" to u2,
                        "participantUids" to listOf(u1, u2),
                        "user1Name" to p1.displayName.trim().ifBlank { "Farmer" }.take(80),
                        "user1FarmerId" to p1.farmerId.trim().ifBlank { "KJR-100001" }.take(24),
                        "user2Name" to p2.displayName.trim().ifBlank { "Farmer" }.take(80),
                        "user2FarmerId" to p2.farmerId.trim().ifBlank { "KJR-100001" }.take(24),
                        "lastMessageText" to "",
                        "lastMessageSenderUid" to "",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "user1UnreadCount" to 0L,
                        "user2UnreadCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendPrivateMessage(
        myProfile: CloudFarmerProfile,
        partner: CloudFarmerProfile,
        text: String,
        mediaData: String? = null
    ): Result<String> {
        val cleanMedia = mediaData?.takeIf { it.isNotBlank() }?.take(220_000)
        val trimmedText = text.trim().take(1000)
        if (trimmedText.isBlank() && cleanMedia == null) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val (convId, u1, u2) = canonicalConversationId(uid, partner.userId)
        val path = "conversations/$convId/messages"
        return try {
            require(partner.userId.isNotBlank() && partner.userId != uid) { "Invalid chat recipient." }
            getOrCreateConversation(myProfile, partner).getOrThrow()

            val convRef = db.collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            val preview = trimmedText.ifBlank { "📷 Photo" }.take(300)
            val myName = myProfile.displayName.trim().ifBlank { "Farmer" }.take(80)
            val myFid = myProfile.farmerId.trim().ifBlank { "KJR-100001" }.take(24)
            val partnerName = partner.displayName.trim().ifBlank { "Farmer" }.take(80)
            val partnerFid = partner.farmerId.trim().ifBlank { "KJR-100001" }.take(24)

            db.runTransaction { tx ->
                val cSnap = tx.get(convRef)
                val currU1Unread = (cSnap.getLong("user1UnreadCount") ?: 0L).coerceAtLeast(0L)
                val currU2Unread = (cSnap.getLong("user2UnreadCount") ?: 0L).coerceAtLeast(0L)
                val nextU1Unread = if (uid == u1) 0L else currU1Unread + 1L
                val nextU2Unread = if (uid == u2) 0L else currU2Unread + 1L

                val msgMap = mutableMapOf<String, Any>(
                    "conversationId" to convId,
                    "participantUids" to listOf(u1, u2),
                    "senderUid" to uid,
                    "receiverUid" to partner.userId,
                    "senderName" to myName,
                    "senderFarmerId" to myFid,
                    "text" to trimmedText,
                    "status" to "SENT",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (cleanMedia != null) {
                    msgMap["mediaData"] = cleanMedia
                }
                tx.set(msgRef, msgMap)
                tx.update(
                    convRef,
                    mapOf(
                        "user1Name" to if (uid == u1) myName else partnerName,
                        "user1FarmerId" to if (uid == u1) myFid else partnerFid,
                        "user2Name" to if (uid == u2) myName else partnerName,
                        "user2FarmerId" to if (uid == u2) myFid else partnerFid,
                        "lastMessageText" to preview,
                        "lastMessageSenderUid" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "user1UnreadCount" to nextU1Unread,
                        "user2UnreadCount" to nextU2Unread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                msgRef.id
            }.awaitTask()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        convId: String,
        unreadPartnerMessages: List<CloudChatMessage>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "conversations/$convId"
        return try {
            val convRef = db.collection("conversations").document(convId)
            val snap = convRef.get().awaitTask()
            if (!snap.exists()) return Result.success(Unit)

            val u1 = snap.getString("user1Uid").orEmpty()
            val u2 = snap.getString("user2Uid").orEmpty()
            val myUnreadField = when (uid) {
                u1 -> "user1UnreadCount"
                u2 -> "user2UnreadCount"
                else -> return Result.success(Unit)
            }
            val currentUnread = snap.getLong(myUnreadField) ?: 0L
            val toMarkRead = unreadPartnerMessages
                .filter { it.id.isNotBlank() && it.receiverUid == uid && it.status != "READ" }
                .take(25)

            if (currentUnread <= 0L && toMarkRead.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            if (currentUnread > 0L) {
                batch.update(
                    convRef,
                    mapOf(
                        myUnreadField to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            for (m in toMarkRead) {
                batch.update(
                    convRef.collection("messages").document(m.id),
                    mapOf("status" to "READ")
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
