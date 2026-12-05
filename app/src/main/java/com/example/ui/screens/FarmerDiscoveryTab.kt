package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FarmerProfile
import com.example.firebase.CloudCommunityPost
import com.example.firebase.CloudFarmerProfile
import com.example.firebase.CloudFollowRelation
import com.example.firebase.CloudUiState
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.MainViewModel
import java.util.Locale

private enum class DiscoverFilter {
    ALL, OFFICERS, BY_ID, SAME_STATE, SAME_DISTRICT, SIMILAR_CROPS, FOLLOWING, FOLLOWERS
}

fun matchesFarmerIdQuery(farmerId: String, rawQuery: String): Boolean {
    val q = rawQuery.trim().lowercase(Locale.US)
    if (q.isBlank()) return true
    val fid = farmerId.trim().lowercase(Locale.US)
    if (fid.contains(q)) return true
    val normalizedQuery = q
        .removePrefix("kjr-").removePrefix("kjr")
        .removePrefix("agri-").removePrefix("agri")
        .trim()
    val normalizedFid = fid.removePrefix("kjr-").removePrefix("agri-")
    return normalizedQuery.isNotBlank() && normalizedFid.contains(normalizedQuery)
}

@Composable
fun FarmerDiscoveryContent(
    myProfile: FarmerProfile,
    farmersState: CloudUiState<List<CloudFarmerProfile>>,
    following: List<CloudFollowRelation>,
    followers: List<CloudFollowRelation>,
    posts: List<CloudCommunityPost>,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    initialFocusIdSearch: Boolean = false,
    onOpenChat: (CloudFarmerProfile) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var filter by remember(initialFocusIdSearch) {
        mutableStateOf(if (initialFocusIdSearch) DiscoverFilter.BY_ID else DiscoverFilter.ALL)
    }
    var selectedFarmer by remember { mutableStateOf<CloudFarmerProfile?>(null) }

    val pendingFollowUids by cloudVm.pendingFollowUids.collectAsStateWithLifecycle()
    val acceptedFollowing by cloudVm.acceptedFollowing.collectAsStateWithLifecycle()
    val acceptedFollowers by cloudVm.acceptedFollowers.collectAsStateWithLifecycle()
    val sentFollowRequests by cloudVm.sentFollowRequests.collectAsStateWithLifecycle()
    val incomingFollowRequests by cloudVm.incomingFollowRequests.collectAsStateWithLifecycle()

    val followingIds = remember(acceptedFollowing) { acceptedFollowing.map { it.targetUid }.toSet() }
    val followerIds = remember(acceptedFollowers) { acceptedFollowers.map { it.followerUid }.toSet() }
    val sentRequestIds = remember(sentFollowRequests) { sentFollowRequests.map { it.targetUid }.toSet() }
    val incomingRequestMap = remember(incomingFollowRequests) { incomingFollowRequests.associateBy { it.followerUid } }
    val myCropTokens = remember(myProfile.cropsCultivated, myProfile.farmingInterests) {
        (myProfile.cropsCultivated + "," + myProfile.farmingInterests)
            .split(",", " ", "/")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 3 }
            .toSet()
    }

    val myCloudProfile by cloudVm.myPublicProfile.collectAsStateWithLifecycle()

    selectedFarmer?.let { target ->
        val incomingReq = incomingRequestMap[target.userId]
        val isFollowingTarget = followingIds.contains(target.userId)
        val isReqSent = sentRequestIds.contains(target.userId)
        val canChat = isFollowingTarget || followerIds.contains(target.userId) || target.isOfficer || (myCloudProfile?.isOfficer == true)
        FarmerPublicProfileDialog(
            farmer = target,
            isSelf = target.userId == cloudVm.currentUserId,
            isFollowing = isFollowingTarget,
            isRequestSent = isReqSent,
            incomingRequest = incomingReq,
            canMessage = canChat,
            isFollowBusy = pendingFollowUids.contains(target.userId),
            farmerPosts = posts.filter { it.authorUid == target.userId },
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
                selectedFarmer = null
                onOpenChat(target)
            },
            onDismiss = { selectedFarmer = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = {
                    Icon(
                        imageVector = if (filter == DiscoverFilter.BY_ID) Icons.Default.Badge else Icons.Default.Search,
                        contentDescription = if (filter == DiscoverFilter.BY_ID) "Farmer ID Search" else "Search"
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotBlank()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                        IconButton(
                            onClick = {
                                filter = if (filter == DiscoverFilter.BY_ID) DiscoverFilter.ALL else DiscoverFilter.BY_ID
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("discover_id_search_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonSearch,
                                contentDescription = "Search by Farmer ID",
                                tint = if (filter == DiscoverFilter.BY_ID) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                label = {
                    Text(
                        if (filter == DiscoverFilter.BY_ID) {
                            mainVm.l3(
                                "ખેડૂત ID લખો (દા.ત. KJR-123456)",
                                "किसान ID लिखें (जैसे KJR-123456)",
                                "Enter Farmer ID (e.g. KJR-123456)"
                            )
                        } else {
                            mainVm.l3(
                                "નામ, KJR-ID, username કે પાકથી શોધો",
                                "नाम, KJR-ID, username या फसल से खोजें",
                                "Search name, KJR-ID, username, or crop"
                            )
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_farmers_search")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filter == DiscoverFilter.ALL,
                    onClick = { filter = DiscoverFilter.ALL },
                    label = { Text(mainVm.tr("બધા")) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = filter == DiscoverFilter.OFFICERS,
                    onClick = { filter = DiscoverFilter.OFFICERS },
                    label = { Text("🧑‍🏫 ${mainVm.l3("કૃષિ અધિકારી", "कृषि अधिकारी", "Krishi Officers")}") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("discover_chip_officers")
                )
                FilterChip(
                    selected = filter == DiscoverFilter.BY_ID,
                    onClick = { filter = DiscoverFilter.BY_ID },
                    leadingIcon = {
                        Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("KJR-ID") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("discover_chip_by_id")
                )
                FilterChip(
                    selected = filter == DiscoverFilter.SAME_STATE,
                    onClick = { filter = DiscoverFilter.SAME_STATE },
                    label = { Text("🗺️ ${myProfile.state.ifBlank { "State" }}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                if (myProfile.district.isNotBlank()) {
                    FilterChip(
                        selected = filter == DiscoverFilter.SAME_DISTRICT,
                        onClick = { filter = DiscoverFilter.SAME_DISTRICT },
                        label = { Text("📍 ${myProfile.district}") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                FilterChip(
                    selected = filter == DiscoverFilter.SIMILAR_CROPS,
                    onClick = { filter = DiscoverFilter.SIMILAR_CROPS },
                    label = { Text("🌾 ${mainVm.l3("સમાન પાક", "समान फसलें", "Similar Crops")}") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = filter == DiscoverFilter.FOLLOWING,
                    onClick = { filter = DiscoverFilter.FOLLOWING },
                    label = { Text("Following (${followingIds.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = filter == DiscoverFilter.FOLLOWERS,
                    onClick = { filter = DiscoverFilter.FOLLOWERS },
                    label = { Text("Followers (${followerIds.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        when (farmersState) {
            is CloudUiState.Loading -> {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(mainVm.l3("ખેડૂતો લોડ થઈ રહ્યા છે...", "किसान लोड हो रहे हैं...", "Loading farmer directory..."))
                        }
                    }
                }
            }
            is CloudUiState.Error -> {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text("⚠️ ${farmersState.message}", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            is CloudUiState.Success -> {
                val filtered = farmersState.data.filter { f ->
                    val matchesFilter = when (filter) {
                        DiscoverFilter.ALL, DiscoverFilter.BY_ID -> true
                        DiscoverFilter.OFFICERS -> f.isOfficer
                        DiscoverFilter.SAME_STATE -> f.state.equals(myProfile.state, ignoreCase = true)
                        DiscoverFilter.SAME_DISTRICT -> f.district.isNotBlank() && f.district.equals(myProfile.district, ignoreCase = true)
                        DiscoverFilter.SIMILAR_CROPS -> {
                            val combined = (f.cropsCultivated + " " + f.farmingInterests).lowercase(Locale.US)
                            myCropTokens.any { combined.contains(it) } || f.state.equals(myProfile.state, ignoreCase = true)
                        }
                        DiscoverFilter.FOLLOWING -> followingIds.contains(f.userId)
                        DiscoverFilter.FOLLOWERS -> followerIds.contains(f.userId)
                    }
                    val q = query.trim().lowercase(Locale.US)
                    val matchesQuery = when {
                        q.isBlank() -> true
                        filter == DiscoverFilter.BY_ID -> matchesFarmerIdQuery(f.farmerId, q)
                        else -> matchesFarmerIdQuery(f.farmerId, q) ||
                            f.displayName.lowercase(Locale.US).contains(q) ||
                            f.username.lowercase(Locale.US).contains(q) ||
                            f.district.lowercase(Locale.US).contains(q) ||
                            f.state.lowercase(Locale.US).contains(q) ||
                            f.cropsCultivated.lowercase(Locale.US).contains(q) ||
                            f.farmingInterests.lowercase(Locale.US).contains(q)
                    }
                    matchesFilter && matchesQuery
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = mainVm.l3(
                                    "🆔 નોંધાયેલા ખેડૂતો (${filtered.size}/${farmersState.data.size})",
                                    "🆔 पंजीकृत किसान (${filtered.size}/${farmersState.data.size})",
                                    "🆔 Registered Farmers (${filtered.size}/${farmersState.data.size})"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = myProfile.farmerId.ifBlank { "KJR-100001" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        SectionCard {
                            Text(
                                mainVm.l3(
                                    "કોઈ મેળ ખાતું ખેડૂત ID મળ્યું નથી.",
                                    "कोई मेल खाने वाली किसान ID नहीं मिली।",
                                    "No matching farmer ID or profile found."
                                )
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.userId.ifBlank { it.id } }) { farmer ->
                        val isSelf = farmer.userId == cloudVm.currentUserId
                        val isFollowing = followingIds.contains(farmer.userId)
                        SectionCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFarmer = farmer }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (farmer.avatarData.isNotBlank()) {
                                        com.example.ui.components.Base64PhotoImage(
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
                                        text = "${if (farmer.isOfficer) "🧑‍🏫 " else ""}${farmer.displayName}${if (isSelf) " (You)" else ""}",
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (farmer.isOfficer) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = "🧑‍🏫 ${farmer.officerSpecialty.ifBlank { mainVm.l3("કૃષિ અધિકારી", "कृषि अधिकारी", "Krishi Officer") }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "🆔 ${farmer.farmerId.ifBlank { "KJR-ID" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = "@${farmer.username.ifBlank { "kisan" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val loc = listOf(farmer.village, farmer.district, farmer.state).filter { it.isNotBlank() }.joinToString(", ")
                                    if (loc.isNotBlank()) {
                                        Text("📍 $loc", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (farmer.cropsCultivated.isNotBlank()) {
                                        Text("🌾 ${farmer.cropsCultivated}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    }
                                    Text(
                                        "${farmer.followersCount} Followers • ${farmer.followingCount} Following • ${farmer.postsCount} Posts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isSelf) {
                                    val isBusy = pendingFollowUids.contains(farmer.userId)
                                    val isSentPending = sentRequestIds.contains(farmer.userId)
                                    val incomingReq = incomingRequestMap[farmer.userId]
                                    val canChat = isFollowing || followerIds.contains(farmer.userId) || farmer.isOfficer || (myCloudProfile?.isOfficer == true)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { onOpenChat(farmer) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("discover_chat_${farmer.farmerId}")
                                        ) {
                                            Icon(
                                                imageVector = if (canChat) Icons.AutoMirrored.Filled.Chat else Icons.Default.Lock,
                                                contentDescription = if (canChat) {
                                                    mainVm.l3("મેસેજ", "मैसेज", "Message")
                                                } else {
                                                    mainVm.l3("મેસેજ લોક (ફોલો મંજૂરી જરૂરી)", "मैसेज लॉक (फ़ॉलो मंज़ूरी ज़रूरी)", "Message Locked")
                                                },
                                                tint = if (canChat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        when {
                                            incomingReq != null -> {
                                                Button(
                                                    onClick = { cloudVm.acceptFollowRequest(incomingReq) },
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
                                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(mainVm.l3("સ્વીકારો", "स्वीकार करें", "Accept"))
                                                    }
                                                }
                                            }
                                            isFollowing -> {
                                                OutlinedButton(
                                                    onClick = { cloudVm.unfollowFarmer(farmer, isPendingRequest = false) },
                                                    enabled = !isBusy,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    if (isBusy) {
                                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(mainVm.l3("અનફોલો", "अनफॉलो", "Following"))
                                                    }
                                                }
                                            }
                                            isSentPending -> {
                                                OutlinedButton(
                                                    onClick = { cloudVm.unfollowFarmer(farmer, isPendingRequest = true) },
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
                                                    onClick = { cloudVm.followFarmer(farmer) },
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
    }
}

@Composable
fun FarmerPublicProfileDialog(
    farmer: CloudFarmerProfile,
    isSelf: Boolean,
    isFollowing: Boolean,
    farmerPosts: List<CloudCommunityPost>,
    mainVm: MainViewModel,
    onToggleFollow: () -> Unit,
    onDismiss: () -> Unit,
    isFollowBusy: Boolean = false,
    onOpenChat: (() -> Unit)? = null,
    isRequestSent: Boolean = false,
    incomingRequest: CloudFollowRelation? = null,
    canMessage: Boolean = isFollowing,
    onAcceptRequest: (() -> Unit)? = null,
    onDeclineRequest: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${if (farmer.isOfficer) "🧑‍🏫" else "👨‍🌾"} ${farmer.displayName}", fontWeight = FontWeight.Bold)
                if (farmer.isOfficer) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "🧑‍🏫 ${farmer.officerSpecialty.ifBlank { mainVm.l3("કૃષિ અધિકારી / પ્રોફેસર", "कृषि अधिकारी / प्रोफ़ेसर", "Krishi Officer / Professor") }}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "🆔 ${farmer.farmerId} • @${farmer.username}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val loc = listOf(farmer.village, farmer.district, farmer.state, farmer.country)
                    .filter { it.isNotBlank() }.joinToString(", ")
                if (loc.isNotBlank()) Text("📍 $loc")
                if (farmer.cropsCultivated.isNotBlank()) Text("🌾 Crops: ${farmer.cropsCultivated}")
                if (farmer.farmingInterests.isNotBlank()) Text("🌿 Interests: ${farmer.farmingInterests}")
                if (farmer.experienceYears.isNotBlank()) Text("⏳ Experience: ${farmer.experienceYears}")
                if (farmer.bio.isNotBlank()) Text("📝 ${farmer.bio}")
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${farmer.followersCount} Followers  •  ${farmer.followingCount} Following  •  ${farmer.postsCount} Posts",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                if (!isSelf && !canMessage) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🔒 " + mainVm.l3(
                                "મેસેજ મોકલવા માટે ફોલો વિનંતી અને સ્વીકૃતિ જરૂરી છે.",
                                "मैसेज भेजने के लिए फ़ॉलो और मंज़ूरी ज़रूरी है।",
                                "Messaging requires an accepted follow request."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (farmerPosts.isNotEmpty()) {
                    Text(mainVm.l3("તાજેતરની પોસ્ટ્સ", "हाल की पोस्ट", "Recent Public Posts"), fontWeight = FontWeight.Bold)
                    farmerPosts.take(3).forEach { p ->
                        Text("• ${p.content.take(90)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (!isSelf) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenChat != null && canMessage) {
                        Button(
                            onClick = onOpenChat,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(mainVm.l3("મેસેજ", "मैसेज", "Message"))
                        }
                    }
                    when {
                        incomingRequest != null && onAcceptRequest != null -> {
                            Button(
                                onClick = onAcceptRequest,
                                enabled = !isFollowBusy,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(mainVm.l3("✅ સ્વીકારો", "✅ स्वीकार", "✅ Accept"))
                            }
                            if (onDeclineRequest != null) {
                                TextButton(onClick = onDeclineRequest, enabled = !isFollowBusy) {
                                    Text(mainVm.l3("નકારો", "अस्वीकार", "Decline"))
                                }
                            }
                        }
                        else -> {
                            TextButton(onClick = onToggleFollow, enabled = !isFollowBusy) {
                                if (isFollowBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when {
                                            isFollowing -> mainVm.l3("અનફોલો", "अनफॉलो", "Unfollow")
                                            isRequestSent -> mainVm.l3("વિનંતી રદ", "अनुरोध रद्द", "Cancel Request")
                                            else -> mainVm.l3("ફોલો વિનંતી", "फ़ॉलो अनुरोध", "Send Request")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(mainVm.l3("બંધ", "बंद", "Close")) }
        }
    )
}
