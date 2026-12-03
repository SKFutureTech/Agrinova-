package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.FarmerProfile
import com.example.data.model.PostCategory
import com.example.firebase.CloudCommunityPost
import com.example.firebase.CloudFarmerProfile
import com.example.firebase.CloudFollowRelation
import com.example.firebase.CloudUiState
import com.example.ui.components.AndroidIntentHelpers
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.PostMediaHelper
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun SocialCommunityScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit,
    onOpenChat: (String) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val farmersState by cloudVm.publicFarmersState.collectAsStateWithLifecycle()
    val myCloudProfile by cloudVm.myPublicProfile.collectAsStateWithLifecycle()
    val acceptedFollowing by cloudVm.acceptedFollowing.collectAsStateWithLifecycle()
    val acceptedFollowers by cloudVm.acceptedFollowers.collectAsStateWithLifecycle()
    val sentFollowRequests by cloudVm.sentFollowRequests.collectAsStateWithLifecycle()
    val incomingFollowRequests by cloudVm.incomingFollowRequests.collectAsStateWithLifecycle()
    val pendingFollowUids by cloudVm.pendingFollowUids.collectAsStateWithLifecycle()
    val totalUnreadChats by cloudVm.totalUnreadChats.collectAsStateWithLifecycle()
    val postsState by cloudVm.postsState.collectAsStateWithLifecycle()
    val likedIds by cloudVm.likedPostIds.collectAsStateWithLifecycle()
    val feedback by cloudVm.feedbackMessage.collectAsStateWithLifecycle()
    val busy by cloudVm.busy.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            mainVm.showToast(msg)
            cloudVm.clearFeedback()
        }
    }

    // Tabs: 0 = Feed, 1 = Chats, 2 = Discover, 3 = Network, 4 = My Hub
    var selectedTab by remember { mutableIntStateOf(0) }
    var networkSubMode by remember { mutableIntStateOf(0) } // 0 = Followers, 1 = Following, 2 = All Farmers

    var filterCategory by remember { mutableStateOf<PostCategory?>(null) }
    var followingOnly by remember { mutableStateOf(false) }
    var photosOnly by remember { mutableStateOf(false) }
    var feedQuery by remember { mutableStateOf("") }

    var postCategory by remember { mutableStateOf(PostCategory.CROP_UPDATE) }
    var postText by remember { mutableStateOf("") }
    var pendingPostPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    var commentTarget by remember { mutableStateOf<CloudCommunityPost?>(null) }
    var editTarget by remember { mutableStateOf<CloudCommunityPost?>(null) }
    var showIdSearchDialog by remember { mutableStateOf(false) }
    var inspectedFarmer by remember { mutableStateOf<CloudFarmerProfile?>(null) }
    var zoomedPhotoBase64 by remember { mutableStateOf<String?>(null) }

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            isProcessingPhoto = true
            val encoded = PostMediaHelper.encodeImageUriToBase64(context, uri, maxDimension = 640, maxBase64Chars = 220_000)
            isProcessingPhoto = false
            if (encoded != null) {
                pendingPostPhotoBase64 = encoded
            } else {
                mainVm.showToast(mainVm.l3("ફોટો વાંચવામાં ભૂલ", "फोटो पढ़ने में त्रुटि", "Could not read selected photo"))
            }
        }
    }

    val postGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    val postCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) handlePickedUri(cameraTempUri)
    }

    fun createCameraFileUri(ctx: Context): Uri {
        val file = File(ctx.cacheDir, "post_cam_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val tempUri = createCameraFileUri(context)
            cameraTempUri = tempUri
            postCameraLauncher.launch(tempUri)
        } else {
            mainVm.showToast(mainVm.l3("કેમેરા પરવાનગી જરૂરી છે", "कैमरा अनुमति आवश्यक है", "Camera permission required"))
        }
    }

    val avatarGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedUri = PostMediaHelper.persistUriToInternalFile(context, uri, "avatar") ?: uri.toString()
                val thumb = PostMediaHelper.encodeImageUriToBase64(context, uri, maxDimension = 240, maxBase64Chars = 70_000)
                val updated = uiState.profile.copy(avatarUri = savedUri)
                cloudVm.syncProfileAndBackup(
                    updatedProfile = updated,
                    points = uiState.points,
                    avatarData = thumb,
                    successMsg = mainVm.l3("પ્રોફાઇલ ફોટો અપડેટ થયો", "प्रोफ़ाइल फोटो अपडेट हुआ", "Profile photo updated")
                )
            }
        }
    }

    val followingIds = remember(acceptedFollowing) { acceptedFollowing.map { it.targetUid }.toSet() }
    val followerIds = remember(acceptedFollowers) { acceptedFollowers.map { it.followerUid }.toSet() }
    val sentRequestIds = remember(sentFollowRequests) { sentFollowRequests.map { it.targetUid }.toSet() }
    val incomingRequestMap = remember(incomingFollowRequests) { incomingFollowRequests.associateBy { it.followerUid } }
    val allFarmers = (farmersState as? CloudUiState.Success)?.data.orEmpty()
    val farmerMap = remember(allFarmers) { allFarmers.associateBy { it.userId } }
    val allPosts = (postsState as? CloudUiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, cloudVm.currentUserId) {
        allPosts.filter { it.authorUid == cloudVm.currentUserId }
    }
    val myFarmerIdDisplay = myCloudProfile?.farmerId?.ifBlank { null }
        ?: uiState.profile.farmerId.ifBlank { "KJR-100001" }

    val followersDisplayCount = maxOf((myCloudProfile?.followersCount ?: 0L).toInt(), acceptedFollowers.size)
    val followingDisplayCount = maxOf((myCloudProfile?.followingCount ?: 0L).toInt(), acceptedFollowing.size)
    val postsDisplayCount = maxOf((myCloudProfile?.postsCount ?: 0L).toInt(), myPosts.size)

    zoomedPhotoBase64?.let { imgData ->
        AlertDialog(
            onDismissRequest = { zoomedPhotoBase64 = null },
            title = { Text(mainVm.l3("પોસ્ટ ફોટો", "पोस्ट फोटो", "Post Photo"), fontWeight = FontWeight.Bold) },
            text = {
                Base64PhotoImage(
                    base64Data = imgData,
                    contentDescription = "Zoomed farmer post photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 380.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { zoomedPhotoBase64 = null }) {
                    Text(mainVm.l3("બંધ", "बंद", "Close"))
                }
            }
        )
    }

    if (showIdSearchDialog) {
        FarmerIdSearchDialog(
            farmersState = farmersState,
            currentUserId = cloudVm.currentUserId,
            followingIds = followingIds,
            followerIds = followerIds,
            sentRequestIds = sentRequestIds,
            incomingRequestMap = incomingRequestMap,
            pendingFollowUids = pendingFollowUids,
            mainVm = mainVm,
            onFollowToggle = { target ->
                when {
                    followingIds.contains(target.userId) -> cloudVm.unfollowFarmer(target, isPendingRequest = false)
                    sentRequestIds.contains(target.userId) -> cloudVm.unfollowFarmer(target, isPendingRequest = true)
                    else -> cloudVm.followFarmer(target)
                }
            },
            onAcceptRequest = { req -> cloudVm.acceptFollowRequest(req) },
            onChatFarmer = { target ->
                showIdSearchDialog = false
                onOpenChat(target.userId)
            },
            onInspectFarmer = { target ->
                showIdSearchDialog = false
                inspectedFarmer = target
            },
            onDismiss = { showIdSearchDialog = false }
        )
    }

    inspectedFarmer?.let { target ->
        val incomingReq = incomingRequestMap[target.userId]
        val isFollowingTarget = followingIds.contains(target.userId)
        val isReqSent = sentRequestIds.contains(target.userId)
        val canChat = isFollowingTarget || followerIds.contains(target.userId)
        FarmerPublicProfileDialog(
            farmer = target,
            isSelf = target.userId == cloudVm.currentUserId,
            isFollowing = isFollowingTarget,
            isRequestSent = isReqSent,
            incomingRequest = incomingReq,
            canMessage = canChat,
            isFollowBusy = pendingFollowUids.contains(target.userId),
            farmerPosts = allPosts.filter { it.authorUid == target.userId },
            mainVm = mainVm,
            onToggleFollow = {
                when {
                    isFollowingTarget -> cloudVm.unfollowFarmer(target, isPendingRequest = false)
                    isReqSent -> cloudVm.unfollowFarmer(target, isPendingRequest = true)
                    else -> cloudVm.followFarmer(target)
                }
            },
            onAcceptRequest = incomingReq?.let { req -> { cloudVm.acceptFollowRequest(req) } },
            onDeclineRequest = incomingReq?.let { req ->
                { cloudVm.declineOrRemoveFollower(req.followerUid, req.followerName, isPending = true) }
            },
            onOpenChat = {
                inspectedFarmer = null
                onOpenChat(target.userId)
            },
            onDismiss = { inspectedFarmer = null }
        )
    }

    commentTarget?.let { target ->
        CloudCommentsDialog(
            post = target,
            cloudVm = cloudVm,
            mainVm = mainVm,
            onDismiss = { commentTarget = null }
        )
    }

    editTarget?.let { target ->
        var edited by remember(target.id) { mutableStateOf(target.content) }
        val cat = PostCategory.entries.firstOrNull { it.name == target.category } ?: PostCategory.CROP_UPDATE
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text(mainVm.l3("પોસ્ટ સુધારો", "पोस्ट संपादित करें", "Edit Post")) },
            text = { OutlinedTextField(value = edited, onValueChange = { edited = it }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = {
                    cloudVm.editPost(target.id, cat, edited)
                    editTarget = null
                }) { Text(mainVm.l3("સાચવો", "सहेजें", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text(mainVm.l3("રદ", "रद्द", "Cancel")) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact Farmer Network Hub Header
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScreenTopBar(
                title = "🤝 ${mainVm.l3("કિસાન નેટવર્ક હબ", "किसान नेटवर्क हब", "Farmer Network Hub")}",
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = { showIdSearchDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("network_id_search_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonSearch,
                            contentDescription = "Search Farmer by ID",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )

            // Compact Farmer Identity + Clickable Network Stats Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .testTag("network_my_id_banner")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                .clickable { selectedTab = 4 },
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                !myCloudProfile?.avatarData.isNullOrBlank() -> {
                                    Base64PhotoImage(
                                        base64Data = myCloudProfile?.avatarData.orEmpty(),
                                        contentDescription = uiState.profile.name,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                uiState.profile.avatarUri.isNotBlank() -> {
                                    AsyncImage(
                                        model = Uri.parse(uiState.profile.avatarUri),
                                        contentDescription = uiState.profile.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> Text("👨‍🌾", fontSize = 22.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.profile.name.ifBlank { "Farmer" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = { showIdSearchDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "🆔 $myFarmerIdDisplay",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = listOf(uiState.profile.village, uiState.profile.district)
                                        .filter { it.isNotBlank() }
                                        .joinToString(", ")
                                        .ifBlank { uiState.profile.state },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigate("kisan_card") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("🪪 Card", fontSize = 12.sp)
                        }
                    }

                    // 3 Interactive Stat Pills: Posts, Followers, Following
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetworkStatChip(
                            label = mainVm.l3("પોસ્ટ", "पोस्ट", "Posts"),
                            count = postsDisplayCount,
                            selected = selectedTab == 4,
                            onClick = { selectedTab = 4 },
                            modifier = Modifier.weight(1f).testTag("network_stat_posts")
                        )
                        NetworkStatChip(
                            label = mainVm.l3("ફોલોઅર્સ", "फ़ॉलोअर्स", "Followers"),
                            count = followersDisplayCount,
                            selected = selectedTab == 3 && networkSubMode == 0,
                            onClick = {
                                networkSubMode = 0
                                selectedTab = 3
                            },
                            modifier = Modifier.weight(1f).testTag("network_stat_followers")
                        )
                        NetworkStatChip(
                            label = mainVm.l3("ફોલોઇંગ", "फ़ॉलोइंग", "Following"),
                            count = followingDisplayCount,
                            selected = selectedTab == 3 && networkSubMode == 1,
                            onClick = {
                                networkSubMode = 1
                                selectedTab = 3
                            },
                            modifier = Modifier.weight(1f).testTag("network_stat_following")
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "📝 ${mainVm.l3("પોસ્ટ્સ", "पोस्ट", "Feed")}",
                            maxLines = 1,
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.testTag("social_tab_feed")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "💬 ${mainVm.l3("ચેટ", "चैट", "Chats")}",
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                            if (totalUnreadChats > 0) {
                                Badge {
                                    Text(
                                        text = if (totalUnreadChats > 99) "99+" else "$totalUnreadChats",
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("social_tab_chats")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = "🔍 ${mainVm.l3("ખોજો", "खोजें", "Discover")}",
                            maxLines = 1,
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.testTag("social_tab_discover")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "👥 ${mainVm.l3("નેટવર્ક", "नेटवर्क", "Network")}",
                                maxLines = 1,
                                fontSize = 12.sp
                            )
                            if (incomingFollowRequests.isNotEmpty()) {
                                Badge {
                                    Text(
                                        text = "${incomingFollowRequests.size}",
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("social_tab_connections")
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = {
                        Text(
                            text = "👤 ${mainVm.l3("મારું", "मेरा", "My Hub")}",
                            maxLines = 1,
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.testTag("social_tab_profile")
                )
            }
        }

        when (selectedTab) {
            // TAB 0: FEED & FULL PHOTO/TEXT POST COMPOSER
            0 -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Create Post Card WITH Gallery & Camera Photo Upload
                    item {
                        SectionCard {
                            Text(
                                text = "✍️ ${mainVm.l3("નવી પોસ્ટ અને ફોટો અપલોડ કરો", "नई पोस्ट और फोटो अपलोड करें", "Create Post & Upload Photo")}",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PostCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = postCategory == cat,
                                        onClick = { postCategory = cat },
                                        label = { Text(cat.label(uiState.language)) },
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = postText,
                                onValueChange = { postText = it },
                                label = {
                                    Text(
                                        mainVm.l3(
                                            "પાક, ફૂલ-ફળ, લણણી કે પ્રશ્ન લખો...",
                                            "फसल, फूल-फल, कटाई या सवाल लिखें...",
                                            "Write about your crop, harvest, question, or rate..."
                                        )
                                    )
                                },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("community_post_input")
                            )

                            if (isProcessingPhoto) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                    Text(
                                        mainVm.l3("ફોટો તૈયાર થઈ રહ્યો છે...", "फोटो तैयार हो रही है...", "Preparing photo for upload..."),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            pendingPostPhotoBase64?.let { previewData ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Base64PhotoImage(
                                        base64Data = previewData,
                                        contentDescription = "Selected post photo preview",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Surface(
                                        onClick = { pendingPostPhotoBase64 = null },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove photo",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        postGalleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !busy && !isProcessingPhoto,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("community_pick_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(mainVm.l3("ફોટો", "फोटो", "Photo"))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val tempUri = createCameraFileUri(context)
                                            cameraTempUri = tempUri
                                            postCameraLauncher.launch(tempUri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    enabled = !busy && !isProcessingPhoto,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("community_camera_photo_button")
                                ) {
                                    Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(mainVm.l3("કેમેરા", "कैमरा", "Cam"))
                                }
                                Button(
                                    onClick = {
                                        if (postText.isBlank() && pendingPostPhotoBase64.isNullOrBlank()) {
                                            mainVm.showToast(mainVm.l3("પોસ્ટ માટે ટેક્સ્ટ કે ફોટો પસંદ કરો", "पोस्ट लिखें या फोटो चुनें", "Enter text or attach a photo"))
                                        } else {
                                            cloudVm.createPost(postCategory, postText, pendingPostPhotoBase64)
                                            postText = ""
                                            pendingPostPhotoBase64 = null
                                        }
                                    },
                                    enabled = !busy && !isProcessingPhoto,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("community_publish_button")
                                ) {
                                    Text("📤 ${mainVm.l3("પોસ્ટ કરો", "पोस्ट करें", "Post")}")
                                }
                            }
                        }
                    }

                    // Search Posts by KJR-ID / Name / Keyword
                    item {
                        OutlinedTextField(
                            value = feedQuery,
                            onValueChange = { feedQuery = it },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = "Filter by Farmer ID") },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (feedQuery.isNotBlank()) {
                                        IconButton(onClick = { feedQuery = "" }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear")
                                        }
                                    }
                                    IconButton(
                                        onClick = { showIdSearchDialog = true },
                                        modifier = Modifier.size(48.dp).testTag("feed_id_search_icon")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PersonSearch,
                                            contentDescription = "Open Farmer ID Search",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            label = {
                                Text(
                                    mainVm.l3(
                                        "KJR-ID, નામ કે પોસ્ટ શોધો...",
                                        "KJR-ID, नाम या पोस्ट खोजें...",
                                        "Search posts by KJR-ID or farmer..."
                                    )
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("feed_id_search_input")
                        )
                    }

                    // Feed Filter Chips
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = !followingOnly && !photosOnly && filterCategory == null,
                                onClick = { followingOnly = false; photosOnly = false; filterCategory = null },
                                label = { Text(mainVm.tr("બધા")) },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                            FilterChip(
                                selected = followingOnly,
                                onClick = { followingOnly = !followingOnly },
                                label = { Text("Following (${acceptedFollowing.size})") },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                            FilterChip(
                                selected = photosOnly,
                                onClick = { photosOnly = !photosOnly },
                                label = { Text("📸 ${mainVm.l3("ફોટો સાથે", "फोटो वाली", "With Photos")}") },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                            PostCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = filterCategory == cat,
                                    onClick = { filterCategory = if (filterCategory == cat) null else cat },
                                    label = { Text(cat.label(uiState.language)) },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                )
                            }
                        }
                    }

                    when (val ps = postsState) {
                        is CloudUiState.Loading -> {
                            item {
                                SectionCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(mainVm.l3("સમુદાય ફીડ લોડ થઈ રહ્યું છે...", "कम्युनिटी फ़ीड लोड हो रहा है...", "Loading live feed..."))
                                    }
                                }
                            }
                        }
                        is CloudUiState.Error -> {
                            item {
                                SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                                    Text("⚠️ ${ps.message}", color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }
                        is CloudUiState.Success -> {
                            val q = feedQuery.trim().lowercase(Locale.US)
                            val shown = ps.data.filter { p ->
                                val matchCat = filterCategory == null || p.category == filterCategory?.name
                                val matchFollow = !followingOnly || followingIds.contains(p.authorUid) || p.authorUid == cloudVm.currentUserId
                                val matchPhoto = !photosOnly || p.mediaData.isNotBlank()
                                val matchQuery = q.isBlank() ||
                                    matchesFarmerIdQuery(p.farmerId, q) ||
                                    p.authorName.lowercase(Locale.US).contains(q) ||
                                    p.content.lowercase(Locale.US).contains(q) ||
                                    p.district.lowercase(Locale.US).contains(q) ||
                                    p.state.lowercase(Locale.US).contains(q)
                                matchCat && matchFollow && matchPhoto && matchQuery
                            }
                            if (shown.isEmpty()) {
                                item {
                                    SectionCard {
                                        Text(
                                            mainVm.l3(
                                                "હજી કોઈ પોસ્ટ નથી — ફોટો સાથે પહેલી પોસ્ટ શેર કરો!",
                                                "अभी कोई पोस्ट नहीं है — फोटो के साथ पहली पोस्ट डालें!",
                                                "No matching posts yet — upload a post or clear filters!"
                                            )
                                        )
                                    }
                                }
                            } else {
                                items(shown, key = { it.id }) { post ->
                                    CommunityPostCard(
                                        post = post,
                                        authorProfile = farmerMap[post.authorUid],
                                        isAuthor = post.authorUid == cloudVm.currentUserId,
                                        isFollowingAuthor = followingIds.contains(post.authorUid),
                                        isRequestSentToAuthor = sentRequestIds.contains(post.authorUid),
                                        incomingRequestFromAuthor = incomingRequestMap[post.authorUid],
                                        canMessageAuthor = followingIds.contains(post.authorUid) || followerIds.contains(post.authorUid),
                                        isFollowBusy = pendingFollowUids.contains(post.authorUid),
                                        isLiked = likedIds.contains(post.id),
                                        uiState = uiState,
                                        mainVm = mainVm,
                                        onInspectAuthor = {
                                            inspectedFarmer = farmerMap[post.authorUid] ?: CloudFarmerProfile(
                                                id = post.authorUid,
                                                userId = post.authorUid,
                                                farmerId = post.farmerId,
                                                displayName = post.authorName,
                                                username = "kisan",
                                                district = post.district,
                                                state = post.state
                                            )
                                        },
                                        onFollowAuthor = { author ->
                                            val incoming = incomingRequestMap[author.userId]
                                            when {
                                                incoming != null -> cloudVm.acceptFollowRequest(incoming)
                                                sentRequestIds.contains(author.userId) -> cloudVm.unfollowFarmer(author, isPendingRequest = true)
                                                else -> cloudVm.followFarmer(author)
                                            }
                                        },
                                        onChatAuthor = { onOpenChat(post.authorUid) },
                                        onEdit = { editTarget = post },
                                        onDelete = { cloudVm.deletePost(post.id) },
                                        onToggleLike = { cloudVm.toggleLike(post) },
                                        onComment = { commentTarget = post },
                                        onShare = {
                                            AndroidIntentHelpers.shareText(
                                                context,
                                                "AgriNova Farmer Update",
                                                "${post.authorName} (${post.farmerId}):\n${post.content}"
                                            )
                                        },
                                        onReport = { cloudVm.reportPost(post) },
                                        onZoomPhoto = { data -> zoomedPhotoBase64 = data }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: REAL-TIME 1-TO-1 PRIVATE CHATS
            1 -> {
                ConversationsListContent(
                    mainVm = mainVm,
                    cloudVm = cloudVm,
                    onOpenChat = onOpenChat,
                    onOpenDiscover = { selectedTab = 2 },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            // TAB 2: DISCOVER FARMERS BY ID / LOCATION / CROPS
            2 -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    FarmerDiscoveryContent(
                        myProfile = uiState.profile,
                        farmersState = farmersState,
                        following = acceptedFollowing,
                        followers = acceptedFollowers,
                        posts = allPosts,
                        mainVm = mainVm,
                        cloudVm = cloudVm,
                        onOpenChat = { target -> onOpenChat(target.userId) }
                    )
                }
            }

            // TAB 3: DEDICATED FOLLOW REQUESTS, FOLLOWERS & FOLLOWING NETWORK VIEW
            3 -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    FarmerConnectionsTab(
                        subMode = networkSubMode,
                        onSubModeChange = { networkSubMode = it },
                        followers = acceptedFollowers,
                        following = acceptedFollowing,
                        incomingRequests = incomingFollowRequests,
                        sentRequests = sentFollowRequests,
                        pendingFollowUids = pendingFollowUids,
                        allFarmers = allFarmers,
                        farmerMap = farmerMap,
                        currentUserId = cloudVm.currentUserId,
                        mainVm = mainVm,
                        onAcceptRequest = { req -> cloudVm.acceptFollowRequest(req) },
                        onDeclineOrRemoveFollower = { uid, name, isPending ->
                            cloudVm.declineOrRemoveFollower(uid, name, isPending)
                        },
                        onFollowToggle = { target, isCurrentlyFollowing ->
                            when {
                                isCurrentlyFollowing -> cloudVm.unfollowFarmer(target, isPendingRequest = false)
                                sentRequestIds.contains(target.userId) -> cloudVm.unfollowFarmer(target, isPendingRequest = true)
                                else -> cloudVm.followFarmer(target)
                            }
                        },
                        onOpenChat = { target -> onOpenChat(target.userId) },
                        onInspectFarmer = { inspectedFarmer = it }
                    )
                }
            }

            // TAB 3: MY HUB — MY UPLOADED POSTS + PROFILE + PHOTO + BACKUP + SIGN OUT
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "📸 ${mainVm.l3("મારી અપલોડ કરેલી પોસ્ટ્સ (${myPosts.size})", "मेरी अपलोड की गई पोस्ट (${myPosts.size})", "My Uploaded Posts (${myPosts.size})")}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = { selectedTab = 0 }) {
                                    Text("+ ${mainVm.l3("નવી પોસ્ટ", "नई पोस्ट", "New Post")}")
                                }
                            }
                            if (myPosts.isEmpty()) {
                                Text(
                                    text = mainVm.l3(
                                        "તમે હજી કોઈ પોસ્ટ અપલોડ કરી નથી — 'પોસ્ટ્સ' ટેબમાં જઈ ફોટો અને માહિતી શેર કરો!",
                                        "आपने अभी तक कोई पोस्ट अपलोड नहीं की है — 'पोस्ट' टैब में जाकर फोटो और जानकारी शेयर करें!",
                                        "You haven't uploaded any posts yet — switch to Feed to share photos and crop updates!"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(myPosts, key = { "my_${it.id}" }) { post ->
                        CommunityPostCard(
                            post = post,
                            authorProfile = myCloudProfile ?: farmerMap[post.authorUid],
                            isAuthor = true,
                            isFollowingAuthor = false,
                            isRequestSentToAuthor = false,
                            incomingRequestFromAuthor = null,
                            canMessageAuthor = false,
                            isFollowBusy = false,
                            isLiked = likedIds.contains(post.id),
                            uiState = uiState,
                            mainVm = mainVm,
                            onInspectAuthor = {
                                myCloudProfile?.let { inspectedFarmer = it }
                            },
                            onFollowAuthor = {},
                            onChatAuthor = {},
                            onEdit = { editTarget = post },
                            onDelete = { cloudVm.deletePost(post.id) },
                            onToggleLike = { cloudVm.toggleLike(post) },
                            onComment = { commentTarget = post },
                            onShare = {
                                AndroidIntentHelpers.shareText(
                                    context,
                                    "AgriNova Farmer Update",
                                    "${post.authorName} (${post.farmerId}):\n${post.content}"
                                )
                            },
                            onReport = {},
                            onZoomPhoto = { data -> zoomedPhotoBase64 = data }
                        )
                    }

                    item {
                        CloudFarmerProfileEditor(
                            prof = uiState.profile,
                            myCloud = myCloudProfile,
                            points = uiState.points,
                            busy = busy,
                            mainVm = mainVm,
                            onChangeProfilePhoto = {
                                avatarGalleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onSaveAndSync = { updated ->
                                cloudVm.syncProfileAndBackup(updated, uiState.points)
                            },
                            onCloudBackup = { updated ->
                                scope.launch {
                                    val json = mainVm.exportBackupJson()
                                    cloudVm.syncProfileAndBackup(
                                        updatedProfile = updated,
                                        points = uiState.points,
                                        backupJson = json,
                                        successMsg = "Cloud backup saved"
                                    )
                                }
                            },
                            onOpenFullProfile = { onNavigate("profile") },
                            onOpenKisanCard = { onNavigate("kisan_card") },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkStatChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FarmerConnectionsTab(
    subMode: Int,
    onSubModeChange: (Int) -> Unit,
    followers: List<CloudFollowRelation>,
    following: List<CloudFollowRelation>,
    incomingRequests: List<CloudFollowRelation>,
    sentRequests: List<CloudFollowRelation>,
    pendingFollowUids: Set<String>,
    allFarmers: List<CloudFarmerProfile>,
    farmerMap: Map<String, CloudFarmerProfile>,
    currentUserId: String,
    mainVm: MainViewModel,
    onAcceptRequest: (CloudFollowRelation) -> Unit,
    onDeclineOrRemoveFollower: (String, String, Boolean) -> Unit,
    onFollowToggle: (CloudFarmerProfile, Boolean) -> Unit,
    onOpenChat: (CloudFarmerProfile) -> Unit,
    onInspectFarmer: (CloudFarmerProfile) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val followingIds = remember(following) { following.map { it.targetUid }.toSet() }
    val followerIds = remember(followers) { followers.map { it.followerUid }.toSet() }
    val sentIds = remember(sentRequests) { sentRequests.map { it.targetUid }.toSet() }
    val incomingMap = remember(incomingRequests) { incomingRequests.associateBy { it.followerUid } }

    val resolvedFollowers = remember(followers, farmerMap) {
        followers.map { rel ->
            farmerMap[rel.followerUid] ?: CloudFarmerProfile(
                id = rel.followerUid,
                userId = rel.followerUid,
                farmerId = rel.followerFarmerId.ifBlank { "KJR-100001" },
                displayName = rel.followerName.ifBlank { "Farmer" },
                username = "kisan"
            )
        }
    }
    val resolvedFollowing = remember(following, farmerMap) {
        following.map { rel ->
            farmerMap[rel.targetUid] ?: CloudFarmerProfile(
                id = rel.targetUid,
                userId = rel.targetUid,
                farmerId = rel.targetFarmerId.ifBlank { "KJR-100001" },
                displayName = rel.targetName.ifBlank { "Farmer" },
                username = "kisan"
            )
        }
    }

    val activeList = when (subMode) {
        0 -> resolvedFollowers
        1 -> resolvedFollowing
        else -> allFarmers
    }

    val q = search.trim().lowercase(Locale.US)
    val filtered = activeList.filter { f ->
        q.isBlank() ||
            matchesFarmerIdQuery(f.farmerId, q) ||
            f.displayName.lowercase(Locale.US).contains(q) ||
            f.username.lowercase(Locale.US).contains(q) ||
            f.district.lowercase(Locale.US).contains(q) ||
            f.state.lowercase(Locale.US).contains(q) ||
            f.cropsCultivated.lowercase(Locale.US).contains(q)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (incomingRequests.isNotEmpty()) {
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "🔔 " + mainVm.l3(
                            "ફોલો વિનંતીઓ (${incomingRequests.size})",
                            "फ़ॉलो अनुरोध (${incomingRequests.size})",
                            "Incoming Follow Requests (${incomingRequests.size})"
                        ),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = mainVm.l3(
                            "તમે સ્વીકારો પછી જ આ ખેડૂત તમને મેસેજ કરી શકશે.",
                            "आप स्वीकार करेंगे तभी यह किसान आपको मैसेज कर पाएगा।",
                            "Messaging is blocked until you accept their follow request."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        incomingRequests.forEach { req ->
                            val isBusy = pendingFollowUids.contains(req.followerUid)
                            val reqFarmer = farmerMap[req.followerUid]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = reqFarmer?.displayName ?: req.followerName,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "🆔 ${reqFarmer?.farmerId ?: req.followerFarmerId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onDeclineOrRemoveFollower(req.followerUid, req.followerName, true)
                                            },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 42.dp).testTag("decline_follow_${req.followerFarmerId}")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                                        }
                                        Button(
                                            onClick = { onAcceptRequest(req) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 42.dp).testTag("accept_follow_${req.followerFarmerId}")
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            } else {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(mainVm.l3("સ્વીકારો", "स्वीकार", "Accept"), fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = subMode == 0,
                    onClick = { onSubModeChange(0) },
                    label = { Text("👥 ${mainVm.l3("ફોલોઅર્સ", "फ़ॉलोअर्स", "Followers")} (${resolvedFollowers.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("connections_followers_chip")
                )
                FilterChip(
                    selected = subMode == 1,
                    onClick = { onSubModeChange(1) },
                    label = { Text("🤝 ${mainVm.l3("ફોલોઇંગ", "फ़ॉलोइंग", "Following")} (${resolvedFollowing.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("connections_following_chip")
                )
                FilterChip(
                    selected = subMode == 2,
                    onClick = { onSubModeChange(2) },
                    label = { Text("🌐 ${mainVm.l3("બધા ખેડૂતો", "सभी किसान", "All Farmers")} (${allFarmers.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("connections_all_chip")
                )
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search connections") },
                trailingIcon = {
                    if (search.isNotBlank()) {
                        IconButton(onClick = { search = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                label = { Text(mainVm.l3("નામ કે KJR-ID શોધો", "नाम या KJR-ID खोजें", "Search follower/following by name or ID")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("connections_search_input")
            )
        }

        if (filtered.isEmpty()) {
            item {
                SectionCard {
                    val emptyMsg = when (subMode) {
                        0 -> mainVm.l3("હજી કોઈ ફોલોઅર્સ નથી.", "अभी कोई फ़ॉलोअर नहीं है।", "No accepted followers yet. Accept incoming requests above!")
                        1 -> mainVm.l3("તમે હજી કોઈ ખેડૂતને ફોલો કર્યા નથી.", "आपने अभी किसी किसान को फ़ॉलो नहीं किया है।", "No accepted following yet. Tap All Farmers to send a follow request!")
                        else -> mainVm.l3("કોઈ ખેડૂત મળ્યા નથી.", "कोई किसान नहीं मिला।", "No farmers matched your search.")
                    }
                    Text(emptyMsg)
                }
            }
        } else {
            items(filtered, key = { "conn_${subMode}_${it.userId}" }) { farmer ->
                val isSelf = farmer.userId == currentUserId
                val isFollowing = followingIds.contains(farmer.userId)
                val isReqSent = sentIds.contains(farmer.userId)
                val incomingReq = incomingMap[farmer.userId]
                val canChat = isFollowing || followerIds.contains(farmer.userId)
                SectionCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onInspectFarmer(farmer) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (farmer.avatarData.isNotBlank()) {
                                Base64PhotoImage(
                                    base64Data = farmer.avatarData,
                                    contentDescription = farmer.displayName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("👨‍🌾")
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${farmer.displayName}${if (isSelf) " (You)" else ""}",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "🆔 ${farmer.farmerId} • @${farmer.username.ifBlank { "kisan" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            val loc = listOf(farmer.village, farmer.district, farmer.state).filter { it.isNotBlank() }.joinToString(", ")
                            if (loc.isNotBlank()) {
                                Text("📍 $loc", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                "${farmer.followersCount} Followers • ${farmer.followingCount} Following • ${farmer.postsCount} Posts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isSelf) {
                            val isBusy = pendingFollowUids.contains(farmer.userId)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onOpenChat(farmer) },
                                    modifier = Modifier.size(48.dp).testTag("network_chat_${farmer.farmerId}")
                                ) {
                                    Icon(
                                        imageVector = if (canChat) Icons.AutoMirrored.Filled.Chat else Icons.Default.Lock,
                                        contentDescription = mainVm.l3("મેસેજ", "मैसेज", "Message"),
                                        tint = if (canChat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                when {
                                    incomingReq != null -> {
                                        Button(
                                            onClick = { onAcceptRequest(incomingReq) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(mainVm.l3("સ્વીકારો", "स्वीकार", "Accept"))
                                        }
                                    }
                                    isFollowing -> {
                                        OutlinedButton(
                                            onClick = { onFollowToggle(farmer, true) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(mainVm.l3("અનફોલો", "अनफॉलो", "Unfollow"))
                                            }
                                        }
                                    }
                                    isReqSent -> {
                                        OutlinedButton(
                                            onClick = { onFollowToggle(farmer, false) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Default.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(mainVm.l3("વિનંતી", "अनुरोधित", "Requested"))
                                            }
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onFollowToggle(farmer, false) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            if (isBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            } else {
                                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(mainVm.l3("ફોલો", "फ़ॉलो", "Follow"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityPostCard(
    post: CloudCommunityPost,
    authorProfile: CloudFarmerProfile?,
    isAuthor: Boolean,
    isFollowingAuthor: Boolean,
    isRequestSentToAuthor: Boolean,
    incomingRequestFromAuthor: CloudFollowRelation?,
    canMessageAuthor: Boolean,
    isFollowBusy: Boolean,
    isLiked: Boolean,
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    onInspectAuthor: () -> Unit,
    onFollowAuthor: (CloudFarmerProfile) -> Unit,
    onChatAuthor: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleLike: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onZoomPhoto: (String) -> Unit
) {
    val catLabel = PostCategory.entries.firstOrNull { it.name == post.category }?.label(uiState.language) ?: post.category
    val showFollowChip = !isAuthor && !isFollowingAuthor && authorProfile != null

    SectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onInspectAuthor() }
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val avatarData = authorProfile?.avatarData.orEmpty()
                if (avatarData.isNotBlank()) {
                    Base64PhotoImage(
                        base64Data = avatarData,
                        contentDescription = post.authorName,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("👨‍🌾")
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(post.authorName, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "🆔 ${post.farmerId}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                val loc = listOf(post.district, post.state).filter { it.isNotBlank() }.joinToString(", ")
                Text("$catLabel${if (loc.isNotBlank()) " • $loc" else ""}", style = MaterialTheme.typography.labelSmall)
            }
            if (!isAuthor) {
                IconButton(onClick = onChatAuthor, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (canMessageAuthor) Icons.AutoMirrored.Filled.Chat else Icons.Default.Lock,
                        contentDescription = mainVm.l3("મેસેજ", "मैसेज", "Message author"),
                        tint = if (canMessageAuthor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showFollowChip && authorProfile != null) {
                TextButton(
                    onClick = { onFollowAuthor(authorProfile) },
                    enabled = !isFollowBusy
                ) {
                    if (isFollowBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = when {
                                incomingRequestFromAuthor != null -> Icons.Default.Check
                                isRequestSentToAuthor -> Icons.Default.HourglassTop
                                else -> Icons.Default.PersonAdd
                            },
                            contentDescription = "Follow request",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            when {
                                incomingRequestFromAuthor != null -> mainVm.l3("સ્વીકારો", "स्वीकार", "Accept")
                                isRequestSentToAuthor -> mainVm.l3("વિનંતી", "अनुरोधित", "Requested")
                                else -> mainVm.l3("ફોલો", "फ़ॉलो", "Follow")
                            }
                        )
                    }
                }
            }
            if (isAuthor) {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit post")
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete post")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(post.content)

        if (post.mediaData.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Base64PhotoImage(
                base64Data = post.mediaData,
                contentDescription = "Farmer post photo",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onZoomPhoto(post.mediaData) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onToggleLike) {
                Icon(if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Like")
                Spacer(modifier = Modifier.width(4.dp))
                Text("${post.likesCount}")
            }
            TextButton(onClick = onComment) {
                Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = "Comments")
                Spacer(modifier = Modifier.width(4.dp))
                Text("${post.commentsCount}")
            }
            IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Share, contentDescription = "Share post")
            }
            if (!isAuthor) {
                IconButton(onClick = onReport, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Flag, contentDescription = "Report post")
                }
            }
        }
    }
}

@Composable
private fun FarmerIdSearchDialog(
    farmersState: CloudUiState<List<CloudFarmerProfile>>,
    currentUserId: String,
    followingIds: Set<String>,
    followerIds: Set<String>,
    sentRequestIds: Set<String>,
    incomingRequestMap: Map<String, CloudFollowRelation>,
    pendingFollowUids: Set<String>,
    mainVm: MainViewModel,
    onFollowToggle: (CloudFarmerProfile) -> Unit,
    onAcceptRequest: (CloudFollowRelation) -> Unit,
    onChatFarmer: (CloudFarmerProfile) -> Unit,
    onInspectFarmer: (CloudFarmerProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var idQuery by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.PersonSearch, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = mainVm.l3("ખેડૂત ID થી શોધો", "किसान ID से खोजें", "Search Farmer by ID"),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = idQuery,
                    onValueChange = { idQuery = it },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = "Farmer ID") },
                    trailingIcon = {
                        if (idQuery.isNotBlank()) {
                            IconButton(onClick = { idQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    label = { Text(mainVm.l3("KJR-ID કે નામ લખો", "KJR-ID या नाम लिखें", "Enter KJR-ID or farmer name")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_farmer_id_search_input")
                )

                when (farmersState) {
                    is CloudUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mainVm.l3("ખેડૂત યાદી લોડ થઈ રહી છે...", "किसान सूची लोड हो रही है...", "Loading farmers..."))
                        }
                    }
                    is CloudUiState.Error -> {
                        Text("⚠️ ${farmersState.message}", color = MaterialTheme.colorScheme.error)
                    }
                    is CloudUiState.Success -> {
                        val q = idQuery.trim().lowercase(Locale.US)
                        val matched = farmersState.data.filter { f ->
                            q.isBlank() ||
                                matchesFarmerIdQuery(f.farmerId, q) ||
                                f.displayName.lowercase(Locale.US).contains(q) ||
                                f.username.lowercase(Locale.US).contains(q)
                        }
                        if (matched.isEmpty()) {
                            Text(mainVm.l3("કોઈ ખેડૂત ID મળ્યું નથી.", "कोई किसान ID नहीं मिली।", "No matching Farmer ID found."))
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(matched, key = { it.userId.ifBlank { it.id } }) { farmer ->
                                    val isSelf = farmer.userId == currentUserId
                                    val isFollowing = followingIds.contains(farmer.userId)
                                    val isSent = sentRequestIds.contains(farmer.userId)
                                    val incomingReq = incomingRequestMap[farmer.userId]
                                    val canChat = isFollowing || followerIds.contains(farmer.userId)
                                    Surface(
                                        onClick = { onInspectFarmer(farmer) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "${farmer.displayName}${if (isSelf) " (You)" else ""}",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Text(
                                                    text = "🆔 ${farmer.farmerId} • @${farmer.username}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                val loc = listOf(farmer.district, farmer.state).filter { it.isNotBlank() }.joinToString(", ")
                                                if (loc.isNotBlank()) {
                                                    Text("📍 $loc", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (!isSelf) {
                                                val isBusy = pendingFollowUids.contains(farmer.userId)
                                                IconButton(
                                                    onClick = { onChatFarmer(farmer) },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (canChat) Icons.AutoMirrored.Filled.Chat else Icons.Default.Lock,
                                                        contentDescription = "Message",
                                                        tint = if (canChat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (incomingReq != null) onAcceptRequest(incomingReq)
                                                        else onFollowToggle(farmer)
                                                    },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    if (isBusy) {
                                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Icon(
                                                            imageVector = when {
                                                                incomingReq != null -> Icons.Default.Check
                                                                isFollowing -> Icons.Default.PersonRemove
                                                                isSent -> Icons.Default.HourglassTop
                                                                else -> Icons.Default.PersonAdd
                                                            },
                                                            contentDescription = when {
                                                                incomingReq != null -> "Accept"
                                                                isFollowing -> "Unfollow"
                                                                isSent -> "Cancel Request"
                                                                else -> "Follow"
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(mainVm.l3("બંધ", "बंद", "Close"))
            }
        }
    )
}

@Composable
private fun CloudFarmerProfileEditor(
    prof: FarmerProfile,
    myCloud: CloudFarmerProfile?,
    points: Int,
    busy: Boolean,
    mainVm: MainViewModel,
    onChangeProfilePhoto: () -> Unit,
    onSaveAndSync: (FarmerProfile) -> Unit,
    onCloudBackup: (FarmerProfile) -> Unit,
    onOpenFullProfile: () -> Unit,
    onOpenKisanCard: () -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember(prof.name) { mutableStateOf(prof.name) }
    var username by remember(prof.username) { mutableStateOf(prof.username) }
    var village by remember(prof.village) { mutableStateOf(prof.village) }
    var district by remember(prof.district) { mutableStateOf(prof.district) }
    var state by remember(prof.state) { mutableStateOf(prof.state.ifBlank { "Gujarat" }) }
    var experience by remember(prof.experienceYears) { mutableStateOf(prof.experienceYears) }
    var interests by remember(prof.farmingInterests) { mutableStateOf(prof.farmingInterests) }
    var crops by remember(prof.cropsCultivated) { mutableStateOf(prof.cropsCultivated) }
    var bio by remember(prof.bio) { mutableStateOf(prof.bio) }
    var showVillage by remember(prof.showVillagePublic) { mutableStateOf(prof.showVillagePublic) }
    var showDistrict by remember(prof.showDistrictPublic) { mutableStateOf(prof.showDistrictPublic) }
    var showCrops by remember(prof.showCropsPublic) { mutableStateOf(prof.showCropsPublic) }
    var showExp by remember(prof.showExperiencePublic) { mutableStateOf(prof.showExperiencePublic) }

    fun currentEdited() = prof.copy(
        name = name.trim().ifBlank { prof.name },
        username = username.trim(),
        village = village.trim(),
        district = district.trim(),
        state = state.trim().ifBlank { "Gujarat" },
        experienceYears = experience.trim(),
        farmingInterests = interests.trim(),
        cropsCultivated = crops.trim(),
        bio = bio.trim(),
        showVillagePublic = showVillage,
        showDistrictPublic = showDistrict,
        showCropsPublic = showCrops,
        showExperiencePublic = showExp
    )

    SectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${prof.name} (🔒 ${prof.farmerId.ifBlank { "KJR-100001" }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${prof.village}, ${prof.state} • $points pts", style = MaterialTheme.typography.bodySmall)
                if (myCloud != null) {
                    Text(
                        "${myCloud.followersCount} Followers • ${myCloud.followingCount} Following • ${myCloud.postsCount} Posts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onOpenFullProfile, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("👤 Edit")
                }
                OutlinedButton(onClick = onOpenKisanCard, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("🪪 Card")
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onChangeProfilePhoto,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(mainVm.l3("પ્રોફાઇલ ફોટો બદલો / અપલોડ કરો", "प्रोफ़ाइल फोटो बदलें / अपलोड करें", "Upload / Update Profile Photo"))
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(mainVm.l3("ઓફિશિયલ નામ", "आधिकारिक नाम", "Official Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = village, onValueChange = { village = it }, label = { Text(mainVm.tr("ગામ")) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text(mainVm.l3("જિલ્લો", "ज़िला", "District")) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text(mainVm.l3("રાજ્ય", "राज्य", "State")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = crops, onValueChange = { crops = it }, label = { Text(mainVm.l3("ઉગાડતા પાક", "उगाई जाने वाली फसलें", "Crops Cultivated")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = interests, onValueChange = { interests = it }, label = { Text(mainVm.l3("રસના વિષયો", "रुचियाँ", "Farming Interests")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = experience, onValueChange = { experience = it }, label = { Text(mainVm.l3("ખેતી અનુભવ (વર્ષ)", "खेती अनुभव (वर्ष)", "Farming Experience (Years)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(10.dp))
        Text("🔒 ${mainVm.l3("જાહેર ગોપનીયતા નિયંત્રણ", "सार्वजनिक गोपनीयता नियंत्रण", "Public Visibility Controls")}", fontWeight = FontWeight.Bold)
        PrivacyToggleRow(mainVm.l3("ગામ બતાવો", "गाँव दिखाएं", "Show Village"), showVillage) { showVillage = it }
        PrivacyToggleRow(mainVm.l3("જિલ્લો બતાવો", "ज़िला दिखाएं", "Show District"), showDistrict) { showDistrict = it }
        PrivacyToggleRow(mainVm.l3("પાક બતાવો", "फसलें दिखाएं", "Show Crops"), showCrops) { showCrops = it }
        PrivacyToggleRow(mainVm.l3("અનુભવ બતાવો", "अनुभव दिखाएं", "Show Experience"), showExp) { showExp = it }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { onSaveAndSync(currentEdited()) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_sync_button")
        ) { Text("☁️ ${mainVm.l3("પ્રોફાઇલ સાચવો અને સિંક કરો", "प्रोफ़ाइल सहेजें और सिंक करें", "Save & Sync Public Profile")}") }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onCloudBackup(currentEdited()) },
                enabled = !busy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(mainVm.l3("ક્લાઉડ બેકઅપ", "क्लाउड बैकअप", "Cloud Backup"))
            }
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(mainVm.l3("સાઇન આઉટ", "साइन आउट", "Sign Out"))
            }
        }
    }
}

@Composable
private fun PrivacyToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CloudCommentsDialog(
    post: CloudCommunityPost,
    cloudVm: CloudCommunityViewModel,
    mainVm: MainViewModel,
    onDismiss: () -> Unit
) {
    val comments by cloudVm.observeComments(post.id).collectAsStateWithLifecycle(emptyList())
    var commentText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💬 ${mainVm.l3("ટિપ્પણીઓ", "टिप्पणियाँ", "Comments (${comments.size})")}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                comments.forEach { c ->
                    Text("• ${c.authorName} (${c.farmerId}): ${c.commentText}", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text(mainVm.l3("ટિપ્પણી લખો", "टिप्पणी लिखें", "Write comment...")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (commentText.isNotBlank()) {
                    cloudVm.addComment(post, commentText)
                    commentText = ""
                }
            }) { Text(mainVm.l3("મોકલો", "भेजें", "Send")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(mainVm.l3("બંધ", "बंद", "Close")) }
        }
    )
}
