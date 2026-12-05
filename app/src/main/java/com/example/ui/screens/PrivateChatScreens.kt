package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.CloudChatMessage
import com.example.firebase.CloudConversation
import com.example.firebase.CloudFarmerProfile
import com.example.firebase.CloudUiState
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.PostMediaHelper
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PendingOutgoingMessage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConversationsScreen(
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onOpenChat: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ScreenTopBar(
                title = "💬 ${mainVm.l3("ખેડૂત પ્રાઇવેટ ચેટ", "किसान प्राइवेट चैट", "Farmer Messages")}",
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = onOpenDiscover,
                        modifier = Modifier.size(48.dp).testTag("chats_find_farmer_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonSearch,
                            contentDescription = "Find Farmer to Message",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
        ConversationsListContent(
            mainVm = mainVm,
            cloudVm = cloudVm,
            onOpenChat = onOpenChat,
            onOpenDiscover = onOpenDiscover,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
fun ConversationsListContent(
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onOpenChat: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val convState by cloudVm.conversationsState.collectAsStateWithLifecycle()
    val farmersState by cloudVm.publicFarmersState.collectAsStateWithLifecycle()
    val farmersList = (farmersState as? CloudUiState.Success)?.data.orEmpty()
    val farmerMap = remember(farmersList) { farmersList.associateBy { it.userId } }
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search chats") },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                label = {
                    Text(
                        mainVm.l3(
                            "નામ કે KJR-ID થી ચેટ શોધો...",
                            "नाम या KJR-ID से चैट खोजें...",
                            "Search conversations by name or KJR-ID"
                        )
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("chats_search_input")
            )
        }

        when (val state = convState) {
            is CloudUiState.Loading -> {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(mainVm.l3("ચેટ્સ લોડ થઈ રહી છે...", "चैट लोड हो रही हैं...", "Loading your messages..."))
                        }
                    }
                }
            }
            is CloudUiState.Error -> {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text("⚠️ ${state.message}", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            is CloudUiState.Success -> {
                val q = searchQuery.trim().lowercase(Locale.US)
                val filtered = state.data.filter { conv ->
                    val pUid = conv.partnerUid(cloudVm.currentUserId)
                    val partner = farmerMap[pUid]
                    val name = (partner?.displayName ?: conv.partnerName(cloudVm.currentUserId)).lowercase(Locale.US)
                    val fid = (partner?.farmerId ?: conv.partnerFarmerId(cloudVm.currentUserId))
                    q.isBlank() ||
                        name.contains(q) ||
                        matchesFarmerIdQuery(fid, q) ||
                        conv.lastMessageText.lowercase(Locale.US).contains(q)
                }

                if (filtered.isEmpty()) {
                    item {
                        SectionCard {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MarkChatUnread,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = mainVm.l3(
                                        "હજી કોઈ પ્રાઇવેટ ચેટ નથી",
                                        "अभी कोई प्राइवेट चैट नहीं है",
                                        "No private conversations yet"
                                    ),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mainVm.l3(
                                        "બીજા ખેડૂતની પ્રોફાઇલ ખોલીને સીધો મેસેજ મોકલો!",
                                        "दूसरे किसान की प्रोफ़ाइल खोलकर सीधा संदेश भेजें!",
                                        "Find any farmer by KJR-ID or crop and tap Message to start a real-time chat."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenDiscover,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("chats_empty_discover_button")
                                ) {
                                    Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(mainVm.l3("ખેડૂત શોધો", "किसान खोजें", "Find Farmers"))
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { conv ->
                        val pUid = conv.partnerUid(cloudVm.currentUserId)
                        val partner = farmerMap[pUid]
                        val displayName = partner?.displayName?.ifBlank { null } ?: conv.partnerName(cloudVm.currentUserId)
                        val farmerId = partner?.farmerId?.ifBlank { null } ?: conv.partnerFarmerId(cloudVm.currentUserId)
                        val unread = conv.myUnreadCount(cloudVm.currentUserId)
                        val isFromMe = conv.lastMessageSenderUid == cloudVm.currentUserId
                        val preview = when {
                            conv.lastMessageText.isBlank() -> mainVm.l3("ચેટ શરૂ કરો", "चैट शुरू करें", "Tap to start chatting")
                            isFromMe -> "${mainVm.l3("તમે", "आप", "You")}: ${conv.lastMessageText}"
                            else -> conv.lastMessageText
                        }

                        SectionCard(
                            containerColor = if (unread > 0) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(pUid) }
                                    .testTag("conversation_row_${farmerId}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val avatar = partner?.avatarData.orEmpty()
                                    if (avatar.isNotBlank()) {
                                        Base64PhotoImage(
                                            base64Data = avatar,
                                            contentDescription = displayName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text("👨‍🌾", fontSize = 22.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (partner?.isOfficer == true) "🧑‍🏫 $displayName" else displayName,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatChatTimestamp(conv.lastMessageAt?.toDate()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "🆔 $farmerId",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (unread > 0) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Badge {
                                                Text(if (unread > 99) "99+" else "$unread")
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
fun PrivateChatScreen(
    partnerUid: String,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val farmersState by cloudVm.publicFarmersState.collectAsStateWithLifecycle()
    val acceptedFollowing by cloudVm.acceptedFollowing.collectAsStateWithLifecycle()
    val acceptedFollowers by cloudVm.acceptedFollowers.collectAsStateWithLifecycle()
    val sentFollowRequests by cloudVm.sentFollowRequests.collectAsStateWithLifecycle()
    val incomingFollowRequests by cloudVm.incomingFollowRequests.collectAsStateWithLifecycle()
    val pendingFollowUids by cloudVm.pendingFollowUids.collectAsStateWithLifecycle()
    val outgoingQueue by cloudVm.outgoingQueue.collectAsStateWithLifecycle()
    val messages by remember(partnerUid) { cloudVm.observeChatMessages(partnerUid) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val feedback by cloudVm.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            mainVm.showToast(msg)
            cloudVm.clearFeedback()
        }
    }

    var fetchedPartner by remember(partnerUid) { mutableStateOf<CloudFarmerProfile?>(null) }
    val directoryMatch = (farmersState as? CloudUiState.Success)
        ?.data?.firstOrNull { it.userId == partnerUid }
    val partner = directoryMatch ?: fetchedPartner ?: CloudFarmerProfile(
        id = partnerUid,
        userId = partnerUid,
        farmerId = "KJR-ID",
        displayName = mainVm.l3("ખેડૂત", "किसान", "Farmer"),
        username = "kisan"
    )

    val isFollowingAccepted = remember(acceptedFollowing, partnerUid) {
        acceptedFollowing.any { it.targetUid == partnerUid }
    }
    val isFollowerAccepted = remember(acceptedFollowers, partnerUid) {
        acceptedFollowers.any { it.followerUid == partnerUid }
    }
    val outgoingPending = remember(sentFollowRequests, partnerUid) {
        sentFollowRequests.firstOrNull { it.targetUid == partnerUid }
    }
    val incomingPending = remember(incomingFollowRequests, partnerUid) {
        incomingFollowRequests.firstOrNull { it.followerUid == partnerUid }
    }
    val myPublicProfile by cloudVm.myPublicProfile.collectAsStateWithLifecycle()
    val isOfficerConsultation = partner.isOfficer || (myPublicProfile?.isOfficer == true)
    val isChatUnlocked = isFollowingAccepted || isFollowerAccepted || isOfficerConsultation

    LaunchedEffect(partnerUid, directoryMatch) {
        if (directoryMatch == null) {
            fetchedPartner = cloudVm.resolvePartnerProfile(partnerUid)
        }
    }

    DisposableEffect(partnerUid) {
        cloudVm.setActiveChatPartner(partnerUid)
        onDispose {
            cloudVm.setActiveChatPartner(null)
        }
    }

    LaunchedEffect(partner.userId, partner.displayName, isChatUnlocked) {
        if (isChatUnlocked && partner.userId.isNotBlank() && partner.userId != cloudVm.currentUserId) {
            cloudVm.ensureChatStarted(partner)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.status, partnerUid) {
        val hasUnreadForMe = messages.any {
            it.receiverUid == cloudVm.currentUserId && it.status != "READ"
        }
        cloudVm.markChatRead(partnerUid, if (hasUnreadForMe) messages else emptyList())
    }

    val pendingForThisChat = remember(outgoingQueue, partnerUid) {
        outgoingQueue.filter { it.partnerUid == partnerUid }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, pendingForThisChat.size) {
        val total = messages.size + pendingForThisChat.size
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    var inputText by remember { mutableStateOf("") }
    var pendingPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var zoomedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var showPartnerProfileDialog by remember { mutableStateOf(false) }

    val isFollowBusy = pendingFollowUids.contains(partnerUid)

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val encoded = PostMediaHelper.encodeImageUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimension = 640,
                    maxBase64Chars = 200_000
                )
                isProcessingPhoto = false
                if (encoded != null) {
                    pendingPhotoBase64 = encoded
                } else {
                    mainVm.showToast(mainVm.l3("ફોટો વાંચવામાં ભૂલ", "फोटो पढ़ने में त्रुटि", "Could not read selected photo"))
                }
            }
        }
    }

    zoomedPhotoBase64?.let { data ->
        AlertDialog(
            onDismissRequest = { zoomedPhotoBase64 = null },
            title = { Text(mainVm.l3("ચેટ ફોટો", "चैट फोटो", "Chat Photo"), fontWeight = FontWeight.Bold) },
            text = {
                Base64PhotoImage(
                    base64Data = data,
                    contentDescription = "Zoomed chat photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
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

    if (showPartnerProfileDialog) {
        FarmerPublicProfileDialog(
            farmer = partner,
            isSelf = false,
            isFollowing = isFollowingAccepted,
            isRequestSent = outgoingPending != null,
            incomingRequest = incomingPending,
            canMessage = isChatUnlocked,
            isFollowBusy = isFollowBusy,
            farmerPosts = emptyList(),
            mainVm = mainVm,
            onToggleFollow = {
                when {
                    isFollowingAccepted -> cloudVm.unfollowFarmer(partner, isPendingRequest = false)
                    outgoingPending != null -> cloudVm.unfollowFarmer(partner, isPendingRequest = true)
                    else -> cloudVm.followFarmer(partner)
                }
            },
            onAcceptRequest = incomingPending?.let { req -> { cloudVm.acceptFollowRequest(req) } },
            onDeclineRequest = incomingPending?.let { req ->
                { cloudVm.declineOrRemoveFollower(req.followerUid, req.followerName, isPending = true) }
            },
            onOpenChat = null,
            onDismiss = { showPartnerProfileDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Chat Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("chat_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showPartnerProfileDialog = true }
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (partner.avatarData.isNotBlank()) {
                            Base64PhotoImage(
                                base64Data = partner.avatarData,
                                contentDescription = partner.displayName,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("👨‍🌾", fontSize = 18.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (partner.isOfficer) "🧑‍🏫 ${partner.displayName}" else partner.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val loc = listOf(partner.district, partner.state).filter { it.isNotBlank() }.joinToString(", ")
                        val roleSuffix = if (partner.isOfficer) {
                            " • ${partner.officerSpecialty.ifBlank { mainVm.l3("કૃષિ અધિકારી", "कृषि अधिकारी", "Krishi Officer") }}"
                        } else ""
                        Text(
                            text = "🆔 ${partner.farmerId}$roleSuffix${if (loc.isNotBlank()) " • $loc" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        when {
                            incomingPending != null -> cloudVm.acceptFollowRequest(incomingPending)
                            isFollowingAccepted -> cloudVm.unfollowFarmer(partner, isPendingRequest = false)
                            outgoingPending != null -> cloudVm.unfollowFarmer(partner, isPendingRequest = true)
                            else -> cloudVm.followFarmer(partner)
                        }
                    },
                    enabled = !isFollowBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 40.dp).testTag("chat_header_follow_button")
                ) {
                    if (isFollowBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = when {
                                incomingPending != null -> mainVm.l3("✅ સ્વીકારો", "✅ स्वीकार", "✅ Accept")
                                isFollowingAccepted -> mainVm.l3("ફોલોઇંગ", "फ़ॉलोइंग", "Following")
                                outgoingPending != null -> mainVm.l3("⏳ વિનંતી", "⏳ अनुरोधित", "⏳ Requested")
                                else -> mainVm.l3("+ ફોલો", "+ फ़ॉलो", "+ Follow")
                            },
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Message List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!isChatUnlocked && messages.isEmpty()) {
                ChatFollowGateCard(
                    partner = partner,
                    incomingPending = incomingPending,
                    outgoingPending = outgoingPending,
                    isFollowBusy = isFollowBusy,
                    mainVm = mainVm,
                    cloudVm = cloudVm,
                    modifier = Modifier.align(Alignment.Center).padding(20.dp)
                )
            } else if (messages.isEmpty() && pendingForThisChat.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                ) {
                    Text("💬", fontSize = 38.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = mainVm.l3(
                            "${partner.displayName} સાથે સીધી વાત શરૂ કરો",
                            "${partner.displayName} के साथ सीधी बातचीत शुरू करें",
                            "Start chatting directly with ${partner.displayName}"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "🆔 ${partner.farmerId}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val starters = if (partner.isOfficer) {
                            listOf(
                                mainVm.l3("🙏 નમસ્તે સાહેબ, પાક વિશે સલાહ જોઈએ છે", "🙏 नमस्ते सर, फसल के बारे में सलाह चाहिए", "🙏 Namaste Sir, need crop advice"),
                                mainVm.l3("🍂 પાનમાં રોગ દેખાય છે, શું દવા વાપરું?", "🍂 पत्तों में रोग दिख रहा है, कौन सी दवा डालें?", "🍂 Leaf disease seen — which spray?"),
                                mainVm.l3("💧 ખાતર અને પિયતની યોગ્ય રીત જણાવો", "💧 खाद और सिंचाई की सही विधि बताएं", "💧 Advice on fertilizer & irrigation")
                            )
                        } else {
                            listOf(
                                mainVm.l3("🙏 નમસ્તે ભાઈ!", "🙏 नमस्ते भाई!", "🙏 Namaste!"),
                                mainVm.l3("🌾 કયો પાક વાવ્યો છે?", "🌾 कौन सी फसल बोई है?", "🌾 Which crop are you growing?"),
                                mainVm.l3("🏪 આજના મંડી ભાવ શું છે?", "🏪 आज के मंडी भाव क्या हैं?", "🏪 Any local mandi price updates?")
                            )
                        }
                        starters.forEach { sample ->
                            SuggestionChip(
                                onClick = { cloudVm.sendChatMessage(partner, sample, null) },
                                label = { Text(sample) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.createdAt}" } }) { msg ->
                        val isMine = msg.senderUid == cloudVm.currentUserId
                        ChatMessageBubble(
                            message = msg,
                            isMine = isMine,
                            mainVm = mainVm,
                            onZoomPhoto = { zoomedPhotoBase64 = it }
                        )
                    }
                    items(pendingForThisChat, key = { "pending_${it.localId}" }) { pending ->
                        PendingMessageBubble(
                            item = pending,
                            mainVm = mainVm,
                            onRetry = { cloudVm.retryFailedMessage(pending, partner) },
                            onDismiss = { cloudVm.dismissFailedMessage(pending.localId) }
                        )
                    }
                }
            }
        }

        if (!isChatUnlocked) {
            ChatFollowGateBannerBar(
                partner = partner,
                incomingPending = incomingPending,
                outgoingPending = outgoingPending,
                isFollowBusy = isFollowBusy,
                mainVm = mainVm,
                cloudVm = cloudVm
            )
        } else {
            // Photo preview & processing status
            if (isProcessingPhoto) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        mainVm.l3("ફોટો તૈયાર થઈ રહ્યો છે...", "फोटो तैयार हो रही है...", "Compressing photo..."),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            pendingPhotoBase64?.let { preview ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Base64PhotoImage(
                        base64Data = preview,
                        contentDescription = "Selected photo attachment",
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = mainVm.l3("મોકલવા માટે તૈયાર ફોટો", "भेजने के लिए तैयार फोटो", "Photo ready to send"),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { pendingPhotoBase64 = null }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Remove photo")
                    }
                }
            }

            // Bottom Composer Bar
            Surface(
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isProcessingPhoto,
                        modifier = Modifier.size(48.dp).testTag("chat_attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Attach photo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                mainVm.l3("સંદેશ લખો...", "संदेश लिखें...", "Type a message..."),
                                maxLines = 1
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    val canSend = (inputText.isNotBlank() || !pendingPhotoBase64.isNullOrBlank()) && !isProcessingPhoto
                    Surface(
                        onClick = {
                            if (canSend) {
                                cloudVm.sendChatMessage(partner, inputText, pendingPhotoBase64)
                                inputText = ""
                                pendingPhotoBase64 = null
                            }
                        },
                        enabled = canSend,
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp).testTag("chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatFollowGateCard(
    partner: CloudFarmerProfile,
    incomingPending: com.example.firebase.CloudFollowRelation?,
    outgoingPending: com.example.firebase.CloudFollowRelation?,
    isFollowBusy: Boolean,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    modifier: Modifier = Modifier
) {
    SectionCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.testTag("chat_follow_lock_banner")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Messaging Locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = mainVm.l3(
                    "🔒 મેસેજ લોક છે — ફોલો અને મંજૂરી જરૂરી",
                    "🔒 मैसेज लॉक है — फ़ॉलो और मंज़ूरी ज़रूरी है",
                    "🔒 Messaging Locked — Follow Approval Required"
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    incomingPending != null -> mainVm.l3(
                        "${partner.displayName} એ તમને ફોલો વિનંતી મોકલી છે. મેસેજ શરૂ કરવા વિનંતી સ્વીકારો.",
                        "${partner.displayName} ने आपको फ़ॉलो अनुरोध भेजा है। चैट शुरू करने के लिए स्वीकार करें।",
                        "${partner.displayName} sent you a follow request. Accept it to unlock private chat."
                    )
                    outgoingPending != null -> mainVm.l3(
                        "${partner.displayName} ને ફોલો વિનંતી મોકલાઈ ગઈ છે. તેઓ સ્વીકારે પછી જ મેસેજ મોકલી શકાશે.",
                        "${partner.displayName} को फ़ॉलो अनुरोध भेजा गया है। उनके स्वीकार करने के बाद ही चैट खुलेगी।",
                        "Follow request sent to ${partner.displayName}. Messaging unlocks once they accept."
                    )
                    else -> mainVm.l3(
                        "કોઈ પણ ખેડૂતને મેસેજ કરતા પહેલા ફોલો વિનંતી મોકલવી અને સામેના ખેડૂત દ્વારા સ્વીકારવી ફરજિયાત છે.",
                        "बिना फ़ॉलो किए और फ़ॉलो रिक्वेस्ट स्वीकार हुए कोई किसी को मैसेज नहीं कर सकता।",
                        "Nobody can message without sending a follow request and getting it accepted first."
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when {
                incomingPending != null -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { cloudVm.acceptFollowRequest(incomingPending) },
                            enabled = !isFollowBusy,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chat_lock_accept_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(mainVm.l3("સ્વીકારો", "स्वीकार करें", "Accept Request"))
                        }
                        OutlinedButton(
                            onClick = {
                                cloudVm.declineOrRemoveFollower(
                                    incomingPending.followerUid,
                                    incomingPending.followerName,
                                    isPending = true
                                )
                            },
                            enabled = !isFollowBusy,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(mainVm.l3("નકારો", "अस्वीकार", "Decline"))
                        }
                    }
                }
                outgoingPending != null -> {
                    OutlinedButton(
                        onClick = { cloudVm.unfollowFarmer(partner, isPendingRequest = true) },
                        enabled = !isFollowBusy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_lock_cancel_button")
                    ) {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(mainVm.l3("⏳ વિનંતી રદ કરો", "⏳ अनुरोध रद्द करें", "⏳ Pending — Cancel Request"))
                    }
                }
                else -> {
                    Button(
                        onClick = { cloudVm.followFarmer(partner) },
                        enabled = !isFollowBusy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_lock_send_follow_button")
                    ) {
                        if (isFollowBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("ફોલો વિનંતી મોકલો", "फ़ॉलो अनुरोध भेजें", "Send Follow Request"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatFollowGateBannerBar(
    partner: CloudFarmerProfile,
    incomingPending: com.example.firebase.CloudFollowRelation?,
    outgoingPending: com.example.firebase.CloudFollowRelation?,
    isFollowBusy: Boolean,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel
) {
    Surface(
        tonalElevation = 4.dp,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = when {
                    incomingPending != null -> mainVm.l3(
                        "ચેટ અનલોક કરવા ફોલો વિનંતી સ્વીકારો",
                        "चैट अनलॉक करने के लिए अनुरोध स्वीकार करें",
                        "Accept follow request to unlock messaging"
                    )
                    outgoingPending != null -> mainVm.l3(
                        "ફોલો મંજૂરીની રાહ જોઈ રહ્યાં છીએ...",
                        "फ़ॉलो मंज़ूरी की प्रतीक्षा है...",
                        "Waiting for ${partner.displayName} to accept..."
                    )
                    else -> mainVm.l3(
                        "મેસેજ કરવા માટે ફોલો મંજૂરી જરૂરી છે",
                        "मैसेज करने के लिए फ़ॉलो और मंज़ूरी ज़रूरी है",
                        "Follow approval required to message"
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            when {
                incomingPending != null -> {
                    Button(
                        onClick = { cloudVm.acceptFollowRequest(incomingPending) },
                        enabled = !isFollowBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(mainVm.l3("સ્વીકારો", "स्वीकार", "Accept"))
                    }
                }
                outgoingPending == null -> {
                    Button(
                        onClick = { cloudVm.followFarmer(partner) },
                        enabled = !isFollowBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(mainVm.l3("ફોલો", "फ़ॉलो", "Follow"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: CloudChatMessage,
    isMine: Boolean,
    mainVm: MainViewModel,
    onZoomPhoto: (String) -> Unit
) {
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val bubbleColor = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = if (isMine) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }

    Column(
        horizontalAlignment = alignment,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = bubbleColor,
            shape = shape,
            tonalElevation = if (isMine) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.mediaData.isNotBlank()) {
                    Base64PhotoImage(
                        base64Data = message.mediaData,
                        contentDescription = "Chat photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onZoomPhoto(message.mediaData) }
                    )
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = formatChatTimestamp(message.createdAt?.toDate()),
                        color = textColor.copy(alpha = 0.78f),
                        fontSize = 10.sp
                    )
                    if (isMine) {
                        val isRead = message.status == "READ"
                        Icon(
                            imageVector = if (isRead) Icons.Default.DoneAll else Icons.Default.Done,
                            contentDescription = if (isRead) "Read" else "Sent",
                            tint = if (isRead) Color(0xFFA7F3D0) else textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isRead) mainVm.l3("વાંચ્યું", "पढ़ा गया", "Read") else mainVm.l3("મોકલાયું", "भेजा गया", "Sent"),
                            color = textColor.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingMessageBubble(
    item: PendingOutgoingMessage,
    mainVm: MainViewModel,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (item.isFailed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val fg = if (item.isFailed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimary
                if (!item.mediaData.isNullOrBlank()) {
                    Base64PhotoImage(
                        base64Data = item.mediaData,
                        contentDescription = "Pending chat photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                if (item.text.isNotBlank()) {
                    Text(text = item.text, color = fg, style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (item.isFailed) {
                        Text(
                            text = mainVm.l3("⚠️ નિષ્ફળ", "⚠️ विफल", "⚠️ Failed"),
                            color = fg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(mainVm.l3("ફરી મોકલો", "पुनः भेजें", "Retry"), fontSize = 11.sp)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Discard", modifier = Modifier.size(14.dp))
                        }
                    } else {
                        Icon(Icons.Default.Schedule, contentDescription = "Sending", tint = fg, modifier = Modifier.size(13.dp))
                        Text(
                            text = mainVm.l3("મોકલાય છે...", "भेजा जा रहा है...", "Sending..."),
                            color = fg,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatChatTimestamp(date: Date?): String {
    if (date == null) return ""
    val fmt = SimpleDateFormat("hh:mm a", Locale.US)
    return fmt.format(date)
}
