package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.payload.AppCatalogConstants
import com.example.ui.components.KpiPill
import com.example.ui.components.ScreenTopBar
import com.example.ui.components.SectionCard
import com.example.ui.components.WikiPhotoBox
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel

@Composable
fun QuizAndBadgesScreen(
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    farmVm: FarmToolsViewModel,
    onBack: (() -> Unit)? = null
) {
    val question by catalogVm.quizQuestion.collectAsStateWithLifecycle()
    val locHelper by mainVm.locHelper.collectAsStateWithLifecycle()
    val reminders by farmVm.reminders.collectAsStateWithLifecycle()
    var remTitle by remember { mutableStateOf("") }
    var remDate by remember { mutableStateOf(farmVm.todayIso()) }

    LaunchedEffect(uiState.language, locHelper) {
        if (question == null && locHelper != null) {
            catalogVm.loadNextQuizQuestion(uiState.language, locHelper)
        }
    }

    val curBadge = AppCatalogConstants.badgeFor(uiState.points)
    val nextBadge = AppCatalogConstants.BADGES.firstOrNull { it.minPoints > uiState.points }
    val pct = if (nextBadge != null) {
        val prevMin = curBadge.minPoints
        ((uiState.points - prevMin).toFloat() / (nextBadge.minPoints - prevMin).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    } else 1f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenTopBar(title = "🎓 ${mainVm.tr("કિસાન ક્વિઝ")} & Badges", onBack = onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(mainVm.l3("કુલ પોઈન્ટ", "कुल पॉइंट", "Points"), "${uiState.points}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                KpiPill(mainVm.l3("બેજ", "बैज", "Badge"), curBadge.label(uiState.language), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1.4f))
                KpiPill("Quiz", "${uiState.quizCorrect}/${uiState.quizTotal}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(0.9f))
            }
        }
        item {
            SectionCard {
                Text("🏆 ${curBadge.label(uiState.language)}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                if (nextBadge != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${mainVm.l3("આગળનો બેજ", "अगला बैज", "Next Badge")}: ${nextBadge.label(uiState.language)} (${nextBadge.minPoints} pts)", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            SectionCard {
                val q = question
                if (q == null) {
                    Text(mainVm.l3("પ્રશ્ન લોડ થઈ રહ્યો છે...", "प्रश्न लोड हो रहा है...", "Loading quiz question..."))
                } else {
                    Text(q.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    q.options.forEachIndexed { idx, opt ->
                        val answered = q.selectedIndex >= 0
                        val isCorrect = opt == q.correctAnswer
                        val isChosen = idx == q.selectedIndex
                        val bg = when {
                            !answered -> MaterialTheme.colorScheme.surfaceVariant
                            isCorrect -> MaterialTheme.colorScheme.primaryContainer
                            isChosen -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            onClick = { if (!answered) catalogVm.answerQuiz(idx) },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .heightIn(min = 48.dp)
                                .testTag("quiz_option_$idx")
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(opt, fontWeight = if (answered && isCorrect) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { catalogVm.loadNextQuizQuestion(uiState.language, locHelper) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("quiz_next_button")
                    ) { Text("➡️ ${mainVm.x("ui.next")}") }
                }
            }
        }

        item {
            SectionCard {
                Text("⏰ ${mainVm.l3("ખેતી રિમાઇન્ડર", "खेती रिमाइंडर", "Farm Reminders (${reminders.size})")}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = remTitle, onValueChange = { remTitle = it }, label = { Text(mainVm.l3("રિમાઇન્ડર વિગત", "रिमाइंडर विवरण", "Reminder note")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = remDate, onValueChange = { remDate = it }, label = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (remTitle.isNotBlank()) {
                            farmVm.addReminder(remTitle, remDate)
                            remTitle = ""
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+") }
                }
            }
        }
        items(reminders, key = { it.id }) { r ->
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = r.isDone, onCheckedChange = { farmVm.toggleReminder(r.id, it) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, fontWeight = FontWeight.SemiBold)
                        Text("📅 ${r.dueDateIso}", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { farmVm.deleteReminder(r.id) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete reminder")
                    }
                }
            }
        }
    }
}

@Composable
fun HowToPlayerScreen(
    mainVm: MainViewModel,
    categoryKey: String,
    onBack: (() -> Unit)? = null
) {
    val guideIds = AppCatalogConstants.HOW_CATEGORIES[categoryKey] ?: AppCatalogConstants.HOW_CATEGORIES.getValue("mkf")
    var selectedGuide by remember(categoryKey) { mutableStateOf(guideIds.first()) }
    var stepIndex by remember(selectedGuide) { mutableIntStateOf(0) } // 0..4 for steps 1..5, 5 for Pro Note (.x)
    val isSpeaking by mainVm.isSpeaking.collectAsStateWithLifecycle()

    val titleKey = when (categoryKey) {
        "mkp" -> "t.mkp"
        "mkt" -> "t.mkt"
        else -> "t.mkf"
    }
    val stepKey = if (stepIndex < 5) "h.$selectedGuide.${stepIndex + 1}" else "h.$selectedGuide.x"
    val stepText = mainVm.x(stepKey)
    val stepQuery = AppCatalogConstants.HOW_STEP_QUERIES[selectedGuide]?.getOrNull(stepIndex) ?: selectedGuide

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(
                title = mainVm.x(titleKey),
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = {
                            if (isSpeaking) mainVm.stopSpeaking()
                            else mainVm.speak("${mainVm.x("h.$selectedGuide.t")}. $stepText")
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read step aloud")
                    }
                }
            )
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                guideIds.forEach { gid ->
                    FilterChip(
                        selected = selectedGuide == gid,
                        onClick = { selectedGuide = gid; stepIndex = 0 },
                        label = { Text(mainVm.x("h.$gid.t")) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("howto_chip_$gid")
                    )
                }
            }
        }
        item {
            SectionCard {
                Text(mainVm.x("h.$selectedGuide.t"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (stepIndex + 1) / 6f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (stepIndex < 5) "Step ${stepIndex + 1} / 5" else "💡 ${mainVm.l3("ખાસ ટિપ", "खास टिप", "Pro Tip")}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))
                WikiPhotoBox(
                    query = stepQuery,
                    fallbackEmoji = "🪱",
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(stepText, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { if (stepIndex > 0) stepIndex-- },
                        enabled = stepIndex > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("howto_prev_button")
                    ) { Text("⬅️ ${mainVm.x("ui.prev")}") }
                    Button(
                        onClick = { if (stepIndex < 5) stepIndex++ else stepIndex = 0 },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("howto_next_button")
                    ) { Text(if (stepIndex < 5) "${mainVm.x("ui.next")} ➡️" else "↻ ${mainVm.l3("ફરી શરૂ", "फिर से", "Restart")}") }
                }
            }
        }
    }
}

@Composable
fun InfoGuideScreen(
    mainVm: MainViewModel,
    topic: String,
    onNavigate: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val count = AppCatalogConstants.INFO_SECTION_COUNTS[topic] ?: 5
    val queries = AppCatalogConstants.INFO_QUERIES[topic].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTopBar(title = mainVm.x("t.$topic"), onBack = onBack)
        }
        if (topic == "irr") {
            item {
                Button(
                    onClick = { onNavigate("calculators:irrigation") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("💧 ${mainVm.l3("સિંચાઈ પંપ કેલ્ક્યુલેટર ખોલો", "सिंचाई पंप कैलकुलेटर खोलें", "Open Irrigation Pump Calculator")}") }
            }
        } else if (topic == "scheme") {
            item {
                Button(
                    onClick = { onNavigate("loan_insurance") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("🏦 ${mainVm.l3("KCC / PMFBY / EMI કેલ્ક્યુલેટર ખોલો", "KCC / PMFBY / EMI कैलकुलेटर खोलें", "Open KCC / PMFBY / EMI Calculator")}") }
            }
        } else if (topic == "soil") {
            item {
                Button(
                    onClick = { onNavigate("calculators:soil") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("🧪 ${mainVm.l3("માટી ટેસ્ટ સલાહકાર ખોલો", "मिट्टी जांच सलाहकार खोलें", "Open Soil Health Advisor")}") }
            }
        }
        items((1..count).toList()) { idx ->
            val heading = mainVm.x("s.$topic.$idx.h")
            val body = mainVm.x("s.$topic.$idx.b")
            val q = queries.getOrNull(idx - 1) ?: "$topic farming"
            SectionCard {
                WikiPhotoBox(query = q, fallbackEmoji = "📖", modifier = Modifier.fillMaxWidth().height(150.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text(heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
