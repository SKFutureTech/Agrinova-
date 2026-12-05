package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.example.notifications.NotificationHelper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AgriNovaApplication
import com.example.data.model.ThemePreference
import com.example.ui.components.CreatedByFooter
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.CropRotationScreen
import com.example.ui.screens.CropTrackerScreen
import com.example.ui.screens.CropsCatalogScreen
import com.example.ui.screens.EncyclopediaScreen
import com.example.ui.screens.FullCropGuideScreen
import com.example.ui.screens.GlossaryTipsFaqScreen
import com.example.ui.screens.GpsFieldAreaScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HowToPlayerScreen
import com.example.ui.screens.InfoGuideScreen
import com.example.ui.screens.IrrigationScheduleScreen
import com.example.ui.screens.KisanCardScreen
import com.example.ui.screens.KrishiProfessorScreen
import com.example.ui.screens.LabourAndContactsScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.LivestockScreen
import com.example.ui.screens.LoanAndInsuranceScreen
import com.example.ui.screens.MandiScreen
import com.example.ui.screens.MedicinesShopScreen
import com.example.ui.screens.MonthlySummaryScreen
import com.example.ui.screens.MoreInfoScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.PestDiseaseLibraryScreen
import com.example.ui.screens.PhotoGalleryScreen
import com.example.ui.screens.PlantDoctorScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuizAndBadgesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SocialCommunityScreen
import com.example.ui.screens.SowingCalendarScreen
import com.example.ui.screens.SprayAdvisorScreen
import com.example.ui.screens.TankMixScreen
import com.example.ui.screens.TodayTasksAndCalendarScreen
import com.example.ui.screens.WeatherScreen
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.CloudCommunityViewModel
import com.example.ui.viewmodel.CommunityProfileViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainAppUiState
import com.example.ui.viewmodel.MainViewModel

private data class BottomTab(
    val route: String,
    val labelGu: String,
    val labelHi: String,
    val labelEn: String,
    val icon: ImageVector
)

private fun normalizeRoute(rawRoute: String): String {
    if (rawRoute == "input_planner") return "calculators/planner"
    if (rawRoute.contains(":")) {
        val parts = rawRoute.split(":", limit = 2)
        val prefix = parts[0]
        val arg = Uri.encode(parts[1])
        return "$prefix/$arg"
    }
    return rawRoute
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgriNovaMainShell(
    currentUserId: String,
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    liveVm: LiveServicesViewModel,
    farmVm: FarmToolsViewModel,
    communityVm: CommunityProfileViewModel,
    updateVm: com.example.update.AppUpdateViewModel? = null,
    pendingDeepLinkRoute: String?,
    onConsumeDeepLink: () -> Unit,
    onTriggerVoiceMic: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val cloudVm: CloudCommunityViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = context.applicationContext as AgriNovaApplication
                CloudCommunityViewModel(
                    repository = app.container.socialRepository,
                    userPrefs = app.container.userPrefs,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMsg by mainVm.toastMessage.collectAsStateWithLifecycle()
    val voiceNav by mainVm.voiceNavEvent.collectAsStateWithLifecycle()
    val isSpeaking by mainVm.isSpeaking.collectAsStateWithLifecycle()
    val totalUnreadChats by cloudVm.totalUnreadChats.collectAsStateWithLifecycle()

    LaunchedEffect(cloudVm) {
        cloudVm.chatNotificationEvents.collect { ev ->
            NotificationHelper.showChatNotification(
                context = context,
                senderUid = ev.senderUid,
                senderName = ev.senderName,
                senderFarmerId = ev.senderFarmerId,
                messagePreview = ev.preview
            )
        }
    }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainVm.clearToast()
        }
    }

    LaunchedEffect(voiceNav) {
        val target = voiceNav
        if (!target.isNullOrBlank()) {
            navController.navigate(normalizeRoute(target)) { launchSingleTop = true }
            mainVm.consumeVoiceNavEvent()
        }
    }

    val postOnboardingRoute by mainVm.postOnboardingRoute.collectAsStateWithLifecycle()

    LaunchedEffect(pendingDeepLinkRoute) {
        val target = pendingDeepLinkRoute
        if (!target.isNullOrBlank()) {
            navController.navigate(normalizeRoute(target)) { launchSingleTop = true }
            onConsumeDeepLink()
        }
    }

    LaunchedEffect(postOnboardingRoute) {
        val target = postOnboardingRoute
        if (!target.isNullOrBlank()) {
            navController.navigate(normalizeRoute(target)) { launchSingleTop = true }
            mainVm.consumePostOnboardingRoute()
        }
    }

    val tabs = remember {
        listOf(
            BottomTab("home", "હોમ", "होम", "Home", Icons.Default.Home),
            BottomTab("doctor", "ડોક્ટર", "डॉक्टर", "Doctor", Icons.Default.LocalHospital),
            BottomTab("crops", "પાક", "फसल", "Crops", Icons.Default.Grass),
            BottomTab("meds", "દવા", "दवा", "Meds", Icons.Default.Medication),
            BottomTab("calculators", "સાધનો", "औज़ार", "Tools", Icons.Default.Build),
            BottomTab("community", "નેટવર્ક", "नेटवर्क", "Network", Icons.Default.Groups)
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val inChatRoom = currentRoute.startsWith("chat/")
    val navigateTo: (String) -> Unit = { raw ->
        val dest = normalizeRoute(raw)
        if (tabs.any { it.route == dest }) {
            navController.navigate(dest) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(dest) { launchSingleTop = true }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🌿 AgriNova", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { mainVm.cycleLanguage() },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("topbar_lang_chip")
                            ) {
                                Text(
                                    text = uiState.language.shortBadge,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (isSpeaking) mainVm.stopSpeaking()
                                else mainVm.speak("${uiState.profile.name}, ${mainVm.x("v.help")}")
                            },
                            modifier = Modifier.size(48.dp).testTag("topbar_tts_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Stop speaking" else "Read aloud"
                            )
                        }
                        IconButton(
                            onClick = onTriggerVoiceMic,
                            modifier = Modifier.size(48.dp).testTag("topbar_voice_mic_button")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice command")
                        }
                        IconButton(
                            onClick = { mainVm.toggleDarkLightTheme() },
                            modifier = Modifier.size(48.dp).testTag("topbar_theme_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.theme == ThemePreference.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle theme"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail && !inChatRoom) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route || currentRoute.startsWith("${tab.route}/")
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab.route == "community" && totalUnreadChats > 0) {
                                                Badge {
                                                    Text(if (totalUnreadChats > 99) "99+" else "$totalUnreadChats")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.labelEn)
                                    }
                                },
                                label = { Text(mainVm.l3(tab.labelGu, tab.labelHi, tab.labelEn), maxLines = 1) },
                                modifier = Modifier.testTag("bottom_nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && !inChatRoom) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route || currentRoute.startsWith("${tab.route}/")
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab.route == "community" && totalUnreadChats > 0) {
                                                Badge {
                                                    Text(if (totalUnreadChats > 99) "99+" else "$totalUnreadChats")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.labelEn)
                                    }
                                },
                                label = { Text(mainVm.l3(tab.labelGu, tab.labelHi, tab.labelEn), maxLines = 1) }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AgriNovaNavGraph(
                            navController = navController,
                            uiState = uiState,
                            mainVm = mainVm,
                            catalogVm = catalogVm,
                            liveVm = liveVm,
                            farmVm = farmVm,
                            communityVm = communityVm,
                            cloudVm = cloudVm,
                            updateVm = updateVm,
                            unreadChatCount = totalUnreadChats,
                            onNavigate = navigateTo,
                            onTriggerVoiceMic = onTriggerVoiceMic,
                            onSignOut = onSignOut
                        )
                    }
                    CreatedByFooter()
                }
            }
        }
    }
}

@Composable
private fun AgriNovaNavGraph(
    navController: NavHostController,
    uiState: MainAppUiState,
    mainVm: MainViewModel,
    catalogVm: CatalogAndDoctorViewModel,
    liveVm: LiveServicesViewModel,
    farmVm: FarmToolsViewModel,
    communityVm: CommunityProfileViewModel,
    cloudVm: CloudCommunityViewModel,
    updateVm: com.example.update.AppUpdateViewModel?,
    unreadChatCount: Int,
    onNavigate: (String) -> Unit,
    onTriggerVoiceMic: () -> Unit,
    onSignOut: () -> Unit
) {
    val goBack: () -> Unit = { navController.popBackStack() }
    val openPrivateChat: (String) -> Unit = { uid ->
        val encoded = Uri.encode(uid)
        navController.navigate("chat/$encoded") { launchSingleTop = true }
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                uiState = uiState,
                mainVm = mainVm,
                liveVm = liveVm,
                onNavigate = onNavigate,
                unreadChatCount = unreadChatCount
            )
        }
        composable("doctor") {
            PlantDoctorScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onBack = goBack)
        }
        composable(
            "doctor/{cropName}",
            arguments = listOf(navArgument("cropName") { type = NavType.StringType })
        ) { back ->
            PlantDoctorScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                preselectedCropNameEn = back.arguments?.getString("cropName"),
                onBack = goBack
            )
        }
        composable("crops") {
            CropsCatalogScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                seedsMode = false,
                onOpenDoctorForCrop = { onNavigate("doctor:$it") },
                onOpenFullGuide = { onNavigate("full_guide:$it") },
                onBack = goBack
            )
        }
        composable("seeds") {
            CropsCatalogScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                seedsMode = true,
                onOpenDoctorForCrop = { onNavigate("doctor:$it") },
                onOpenFullGuide = { onNavigate("full_guide:$it") },
                onBack = goBack
            )
        }
        composable("meds") {
            MedicinesShopScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onBack = goBack)
        }
        composable("full_guide") {
            FullCropGuideScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onBack = goBack)
        }
        composable(
            "full_guide/{cropName}",
            arguments = listOf(navArgument("cropName") { type = NavType.StringType })
        ) { back ->
            FullCropGuideScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                initialCropNameEn = back.arguments?.getString("cropName"),
                onBack = goBack
            )
        }
        composable("rotation") {
            CropRotationScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                onOpenFullGuide = { onNavigate("full_guide:$it") },
                onBack = goBack
            )
        }
        composable("weather") {
            WeatherScreen(uiState = uiState, mainVm = mainVm, liveVm = liveVm, onBack = goBack)
        }
        composable("news") {
            NewsScreen(uiState = uiState, mainVm = mainVm, liveVm = liveVm, onBack = goBack)
        }
        composable("mandi") {
            MandiScreen(uiState = uiState, mainVm = mainVm, liveVm = liveVm, farmVm = farmVm, onBack = goBack)
        }
        composable("calculators") {
            CalculatorsScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, liveVm = liveVm, onNavigate = onNavigate, onBack = goBack)
        }
        composable(
            "calculators/{section}",
            arguments = listOf(navArgument("section") { type = NavType.StringType })
        ) { back ->
            CalculatorsScreen(
                uiState = uiState,
                mainVm = mainVm,
                catalogVm = catalogVm,
                liveVm = liveVm,
                initialSection = back.arguments?.getString("section") ?: "fert",
                onNavigate = onNavigate,
                onBack = goBack
            )
        }
        composable("loan_insurance") { LoanAndInsuranceScreen(mainVm = mainVm, onBack = goBack) }
        composable("tank_mix") { TankMixScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onBack = goBack) }
        composable("spray_advisor") { SprayAdvisorScreen(mainVm = mainVm, liveVm = liveVm, onBack = goBack) }
        composable("gps_area") { GpsFieldAreaScreen(mainVm = mainVm, farmVm = farmVm, onBack = goBack) }
        composable("tracker") { CropTrackerScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, farmVm = farmVm, onNavigate = onNavigate, onBack = goBack) }
        composable("today") { TodayTasksAndCalendarScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, farmVm = farmVm, autoCalendarMode = false, onBack = goBack) }
        composable("auto_calendar") { TodayTasksAndCalendarScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, farmVm = farmVm, autoCalendarMode = true, onBack = goBack) }
        composable("irrigation") { IrrigationScheduleScreen(mainVm = mainVm, farmVm = farmVm, onBack = goBack) }
        composable("livestock") { LivestockScreen(mainVm = mainVm, farmVm = farmVm, onBack = goBack) }
        composable("labour") { LabourAndContactsScreen(mainVm = mainVm, farmVm = farmVm, onBack = goBack) }
        composable("ledger") { LedgerScreen(uiState = uiState, mainVm = mainVm, farmVm = farmVm, onBack = goBack) }
        composable("dashboard") { AnalyticsDashboardScreen(uiState = uiState, mainVm = mainVm, farmVm = farmVm, catalogVm = catalogVm, onBack = goBack) }
        composable("summary") { MonthlySummaryScreen(mainVm = mainVm, onBack = goBack) }
        composable("more") { MoreInfoScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, farmVm = farmVm, onNavigate = onNavigate, onBack = goBack) }
        composable("kisan_card") {
            KisanCardScreen(
                uiState = uiState,
                mainVm = mainVm,
                communityVm = communityVm,
                cloudVm = cloudVm,
                onOpenProfile = { onNavigate("profile") },
                onBack = goBack
            )
        }
        composable("profile") {
            ProfileScreen(
                uiState = uiState,
                mainVm = mainVm,
                communityVm = communityVm,
                cloudVm = cloudVm,
                onNavigate = onNavigate,
                onSignOut = onSignOut,
                onBack = goBack
            )
        }
        composable("community") {
            SocialCommunityScreen(
                uiState = uiState,
                mainVm = mainVm,
                cloudVm = cloudVm,
                onNavigate = onNavigate,
                onSignOut = onSignOut,
                onOpenChat = openPrivateChat,
                onBack = goBack
            )
        }
        composable("chats") {
            ConversationsScreen(
                mainVm = mainVm,
                cloudVm = cloudVm,
                onOpenChat = openPrivateChat,
                onOpenDiscover = { onNavigate("community") },
                onBack = goBack
            )
        }
        composable(
            "chat/{targetUid}",
            arguments = listOf(navArgument("targetUid") { type = NavType.StringType })
        ) { back ->
            val targetUid = Uri.decode(back.arguments?.getString("targetUid").orEmpty())
            PrivateChatScreen(
                partnerUid = targetUid,
                mainVm = mainVm,
                cloudVm = cloudVm,
                onBack = goBack
            )
        }
        composable("krishi_officer") {
            KrishiProfessorScreen(
                uiState = uiState,
                mainVm = mainVm,
                cloudVm = cloudVm,
                onOpenOfficerChat = openPrivateChat,
                onOpenProfile = { onNavigate("profile") },
                onBack = goBack
            )
        }
        composable("notifications") { NotificationCenterScreen(mainVm = mainVm, communityVm = communityVm, cloudVm = cloudVm, onNavigate = onNavigate, onBack = goBack) }
        composable("settings") {
            SettingsScreen(
                uiState = uiState,
                mainVm = mainVm,
                communityVm = communityVm,
                cloudVm = cloudVm,
                updateVm = updateVm,
                onNavigate = onNavigate,
                onSignOut = onSignOut,
                onTriggerVoiceMic = onTriggerVoiceMic,
                onBack = goBack
            )
        }
        composable("quiz") { QuizAndBadgesScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, farmVm = farmVm, onBack = goBack) }
        composable("calendar") { SowingCalendarScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onNavigate = onNavigate, onBack = goBack) }
        composable("gallery") { PhotoGalleryScreen(uiState = uiState, mainVm = mainVm, catalogVm = catalogVm, onNavigate = onNavigate, onBack = goBack) }
        composable("glossary") { GlossaryTipsFaqScreen(mainVm = mainVm, mode = "glossary", onBack = goBack) }
        composable("tips") { GlossaryTipsFaqScreen(mainVm = mainVm, mode = "tips", onBack = goBack) }
        composable("faq") { GlossaryTipsFaqScreen(mainVm = mainVm, mode = "faq", onBack = goBack) }
        composable(
            "howto/{category}",
            arguments = listOf(navArgument("category") { type = NavType.StringType })
        ) { back ->
            HowToPlayerScreen(mainVm = mainVm, categoryKey = back.arguments?.getString("category") ?: "mkf", onBack = goBack)
        }
        composable(
            "enc/{category}",
            arguments = listOf(navArgument("category") { type = NavType.StringType })
        ) { back ->
            EncyclopediaScreen(mainVm = mainVm, category = back.arguments?.getString("category") ?: "fert", onBack = goBack)
        }
        composable(
            "lib/{kind}",
            arguments = listOf(navArgument("kind") { type = NavType.StringType })
        ) { back ->
            PestDiseaseLibraryScreen(mainVm = mainVm, kind = back.arguments?.getString("kind") ?: "pest", onNavigate = onNavigate, onBack = goBack)
        }
        composable(
            "info/{topic}",
            arguments = listOf(navArgument("topic") { type = NavType.StringType })
        ) { back ->
            InfoGuideScreen(mainVm = mainVm, topic = back.arguments?.getString("topic") ?: "soil", onNavigate = onNavigate, onBack = goBack)
        }
    }
}
