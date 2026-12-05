package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.CloudFarmerProfile
import com.example.firebase.CloudUiState
import com.example.ui.components.Base64PhotoImage
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.KrishiProfessorViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ProfessorUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KrishiProfessorScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onOpenOfficerChat: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onBack: () -> Unit
) {
    val profVm: KrishiProfessorViewModel = viewModel()
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ScreenTopBar(
                title = "🧑‍🏫 ${mainVm.l3("કૃષિ નિષ્ણાત & પ્રોફેસર", "कृषि अधिकारी & प्रोफ़ेसर", "Krishi Officer & Professor")}",
                onBack = onBack,
                trailing = {
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = { profVm.clearConversation() },
                            modifier = Modifier.size(48.dp).testTag("krishi_prof_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear professor chat"
                            )
                        }
                    }
                }
            )
        }

        val tabs = listOf(
            mainVm.l3("🧑‍🏫 AI કૃષિ પ્રોફેસર", "🧑‍🏫 AI कृषि प्रोफ़ेसर", "🧑‍🏫 Krishi Professor AI"),
            mainVm.l3("👨‍🏫 કૃષિ અધિકારીઓ", "👨‍🏫 कृषि अधिकारी", "👨‍🏫 Krishi Officers")
        )
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("krishi_desk_tab_$idx")
                )
            }
        }

        if (selectedTab == 0) {
            KrishiProfessorAiTab(
                uiState = uiState,
                mainVm = mainVm,
                profVm = profVm,
                onSwitchToOfficers = { selectedTab = 1 },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            KrishiOfficersDirectoryTab(
                mainVm = mainVm,
                cloudVm = cloudVm,
                onOpenOfficerChat = onOpenOfficerChat,
                onOpenProfile = onOpenProfile,
                onAskAiProfessor = { selectedTab = 0 },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

@Composable
private fun KrishiProfessorAiTab(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    profVm: KrishiProfessorViewModel,
    onSwitchToOfficers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val turns by profVm.turns.collectAsStateWithLifecycle()
    val aiState by profVm.uiState.collectAsStateWithLifecycle()
    val attachedBitmap by profVm.attachedBitmap.collectAsStateWithLifecycle()
    var questionText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isBusy = aiState is ProfessorUiState.Loading || aiState is ProfessorUiState.Streaming

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            profVm.attachImageFromUri(context, uri) {
                mainVm.showToast(
                    mainVm.l3("ફોટો વાંચવામાં ભૂલ", "फोटो पढ़ने में त्रुटि", "Unable to load selected photo")
                )
            }
        }
    }

    val streamingText = (aiState as? ProfessorUiState.Streaming)?.partialText
    LaunchedEffect(turns.size, streamingText?.length, aiState) {
        val total = turns.size + if (streamingText != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (turns.isEmpty() && aiState !is ProfessorUiState.Loading && aiState !is ProfessorUiState.Streaming) {
                item {
                    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mainVm.l3(
                                        "ખેતી નિષ્ણાત અને કૃષિ પ્રોફેસર ડેસ્ક",
                                        "खेती विशेषज्ञ और कृषि प्रोफ़ेसर डेस्क",
                                        "Kheti Nishnat & Krishi Professor Desk"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mainVm.l3(
                                        "પાક, ખાતર, જીવાત, સિંચાઈ કે યોજના વિશે ગમે ત્યારે સીધો સવાલ પૂછો અથવા પાકનો ફોટો મોકલો.",
                                        "फसल, खाद, कीट, सिंचाई या योजना के बारे में सीधे सवाल पूछें या फसल की फोटो भेजें।",
                                        "Ask any farming question or attach a crop photo for 24×7 professor guidance."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onSwitchToOfficers,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("krishi_switch_to_officers_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                mainVm.l3(
                                    "નોંધાયેલા કૃષિ અધિકારીને ડાયરેક્ટ મેસેજ કરો",
                                    "पंजीकृत कृषि अधिकारी को डायरेक्ट मैसेज करें",
                                    "Direct Message Registered Krishi Officers"
                                )
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = mainVm.l3("ઝડપી સવાલો (ટેપ કરીને પૂછો)", "त्वरित सवाल (टैप करके पूछें)", "Quick Questions"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val quickPrompts = listOf(
                        mainVm.l3(
                            "કપાસમાં ગુલાબી ઇયળના નિયંત્રણ માટે શું દવા વાપરવી?",
                            "कपास में गुलाबी इल्ली नियंत्रण के लिए कौन सी दवा डालें?",
                            "How to control pink bollworm in cotton?"
                        ),
                        mainVm.l3(
                            "મગફળીમાં પીળા પાન પડે તો કયું ખાતર આપવું?",
                            "मूंगफली के पत्ते पीले पड़ रहे हैं तो कौन सा खाद दें?",
                            "Groundnut leaves turning yellow — which fertilizer to apply?"
                        ),
                        mainVm.l3(
                            "ઘઉંમાં પ્રથમ પિયત અને યુરિયા ક્યારે આપવું?",
                            "गेहूं में पहली सिंचाई और यूरिया कब दें?",
                            "Best timing for first irrigation and urea in wheat?"
                        ),
                        mainVm.l3(
                            "માટીની તંદુરસ્તી સુધારવા જીવામૃત કેવી રીતે બનાવવું?",
                            "मिट्टी की उर्वरता के लिए जीवामृत कैसे बनाएं?",
                            "How to prepare Jeevamrut for organic soil health?"
                        )
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPrompts.forEachIndexed { idx, prompt ->
                            SuggestionChip(
                                onClick = { profVm.askProfessor(prompt, uiState.language, uiState.profile) },
                                label = { Text(prompt, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.widthIn(max = 250.dp).testTag("krishi_quick_prompt_$idx")
                            )
                        }
                    }
                }
            }

            items(turns, key = { it.id }) { turn ->
                ProfessorBubble(
                    text = turn.text,
                    isUser = turn.isUser,
                    hasPhoto = turn.hasPhoto,
                    isStreaming = false,
                    onSpeak = if (!turn.isUser) {
                        { mainVm.speak(turn.text) }
                    } else null
                )
            }

            if (aiState is ProfessorUiState.Loading) {
                item(key = "prof_loading") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.widthIn(max = 280.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = mainVm.l3(
                                    "કૃષિ પ્રોફેસર જવાબ તૈયાર કરી રહ્યા છે...",
                                    "कृषि प्रोफ़ेसर उत्तर तैयार कर रहे हैं...",
                                    "Krishi Professor is analyzing..."
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            if (streamingText != null) {
                item(key = "prof_streaming") {
                    ProfessorBubble(
                        text = streamingText,
                        isUser = false,
                        hasPhoto = false,
                        isStreaming = true,
                        onSpeak = null
                    )
                }
            }

            if (aiState is ProfessorUiState.Error) {
                val errMsg = (aiState as ProfessorUiState.Error).message
                item(key = "prof_error") {
                    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = "⚠️ $errMsg",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { profVm.retryLastQuestion(uiState.language, uiState.profile) },
                            modifier = Modifier.heightIn(min = 44.dp).testTag("krishi_prof_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mainVm.l3("ફરી પ્રયાસ કરો", "पुनः प्रयास करें", "Retry"))
                        }
                    }
                }
            }
        }

        attachedBitmap?.let { bmp ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Attached crop photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = mainVm.l3("ફોટો તપાસ માટે જોડાયેલ છે", "फ़ोटो जांच के लिए जोड़ी गई", "Crop photo attached"),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { profVm.clearAttachedImage() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attached photo")
                }
            }
        }

        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isBusy,
                    modifier = Modifier.size(48.dp).testTag("krishi_prof_attach_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Attach crop photo",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    placeholder = {
                        Text(
                            mainVm.l3(
                                "ખેતી વિશે પ્રોફેસરને પૂછો...",
                                "खेती के बारे में प्रोफ़ेसर से पूछें...",
                                "Ask Krishi Professor..."
                            ),
                            maxLines = 1
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("krishi_prof_input")
                )
                val canSend = (questionText.isNotBlank() || attachedBitmap != null) && !isBusy
                Surface(
                    onClick = {
                        if (canSend) {
                            val q = questionText
                            questionText = ""
                            profVm.askProfessor(q, uiState.language, uiState.profile)
                        }
                    },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp).testTag("krishi_prof_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Ask Krishi Professor",
                            tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfessorBubble(
    text: String,
    isUser: Boolean,
    hasPhoto: Boolean,
    isStreaming: Boolean,
    onSpeak: (() -> Unit)?
) {
    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = if (isUser) {
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
            } else {
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
            },
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            val fg = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isStreaming) "Krishi Professor •••" else "Krishi Professor",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                } else if (hasPhoto) {
                    Text(
                        text = "📷 Crop photo attached",
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = text,
                    color = fg,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (onSpeak != null) {
                    Row(modifier = Modifier.align(Alignment.End)) {
                        TextButton(
                            onClick = onSpeak,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Listen", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KrishiOfficersDirectoryTab(
    mainVm: MainViewModel,
    cloudVm: CloudCommunityViewModel,
    onOpenOfficerChat: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onAskAiProfessor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val farmersState by cloudVm.publicFarmersState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
                Text(
                    text = mainVm.l3(
                        "👨‍🏫 નોંધાયેલા કૃષિ અધિકારી / પ્રોફેસર",
                        "👨‍🏫 पंजीकृत कृषि अधिकारी / प्रोफ़ेसर",
                        "👨‍🏫 Registered Krishi Officers & Professors"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = mainVm.l3(
                        "અહીં નોંધાયેલા કૃષિ અધિકારીઓને ખેડૂતો ફોલો મંજૂરી વગર સીધો મેસેજ (Direct Message) કરીને સવાલ પૂછી શકે છે.",
                        "यहाँ पंजीकृत कृषि अधिकारियों को किसान बिना फ़ॉलो प्रतीक्षा के सीधा मैसेज (Direct Message) भेज सकते हैं।",
                        "Farmers can directly message any registered Krishi Officer here to ask for agricultural guidance."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search officers") },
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
                            "નામ, વિષય કે જિલ્લો શોધો...",
                            "नाम, विशेषज्ञता या ज़िला खोजें...",
                            "Search officer name, specialty, or district"
                        )
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("krishi_officers_search_input")
            )
        }

        when (val state = farmersState) {
            is CloudUiState.Loading -> {
                item {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(mainVm.l3("કૃષિ અધિકારીઓ લોડ થઈ રહ્યા છે...", "कृषि अधिकारी लोड हो रहे हैं...", "Loading Krishi Officers..."))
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
                val officers = state.data
                    .filter { it.isOfficer }
                    .filter { off ->
                        q.isBlank() ||
                            off.displayName.lowercase(Locale.US).contains(q) ||
                            off.officerSpecialty.lowercase(Locale.US).contains(q) ||
                            off.district.lowercase(Locale.US).contains(q) ||
                            off.state.lowercase(Locale.US).contains(q) ||
                            matchesFarmerIdQuery(off.farmerId, q)
                    }

                if (officers.isEmpty()) {
                    item {
                        SectionCard {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = mainVm.l3(
                                        "હજી કોઈ કૃષિ અધિકારી પ્રોફાઇલ ઓનલાઇન નથી",
                                        "अभी कोई कृषि अधिकारी प्रोफ़ाइल उपलब्ध नहीं है",
                                        "No registered Krishi Officers found yet"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mainVm.l3(
                                        "તમે પ્રોફાઇલમાં જઈને 'Krishi Officer / Professor' રોલ પસંદ કરી શકો છો અથવા 24×7 AI કૃષિ પ્રોફેસરને તરત પૂછી શકો છો.",
                                        "आप प्रोफ़ाइल में 'Krishi Officer / Professor' भूमिका चुन सकते हैं या अभी 24×7 AI कृषि प्रोफ़ेसर से पूछ सकते हैं।",
                                        "If you are an agronomist/professor, set your role in Profile — or ask the 24×7 Live Krishi Professor AI right now."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onAskAiProfessor,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("krishi_empty_ask_ai_button")
                                    ) {
                                        Text(mainVm.l3("AI પ્રોફેસરને પૂછો", "AI प्रोफ़ेसर से पूछें", "Ask AI Professor"))
                                    }
                                    OutlinedButton(
                                        onClick = onOpenProfile,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("krishi_empty_set_role_button")
                                    ) {
                                        Text(mainVm.l3("રોલ સેટ કરો", "रोल सेट करें", "Officer Setup"))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(officers, key = { it.userId.ifBlank { it.id } }) { officer ->
                        OfficerProfileRow(
                            officer = officer,
                            isSelf = officer.userId == cloudVm.currentUserId,
                            mainVm = mainVm,
                            onDirectMessage = { onOpenOfficerChat(officer.userId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficerProfileRow(
    officer: CloudFarmerProfile,
    isSelf: Boolean,
    mainVm: MainViewModel,
    onDirectMessage: () -> Unit
) {
    SectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (officer.avatarData.isNotBlank()) {
                    Base64PhotoImage(
                        base64Data = officer.avatarData,
                        contentDescription = officer.displayName,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("🧑‍🏫", fontSize = 24.sp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${officer.displayName}${if (isSelf) " (You)" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Krishi Officer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = officer.officerSpecialty.ifBlank {
                            mainVm.l3("કૃષિ નિષ્ણાત / પ્રોફેસર", "कृषि अधिकारी / प्रोफ़ेसर", "Krishi Officer / Professor")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                val loc = listOf(officer.village, officer.district, officer.state).filter { it.isNotBlank() }.joinToString(", ")
                if (loc.isNotBlank()) {
                    Text("📍 $loc", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = "🆔 ${officer.farmerId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isSelf) {
                Button(
                    onClick = onDirectMessage,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("officer_dm_${officer.farmerId}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(mainVm.l3("પૂછો", "पूछें", "Ask DM"))
                }
            }
        }
    }
}
