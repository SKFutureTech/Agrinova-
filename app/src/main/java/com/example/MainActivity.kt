package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutWithCleanup
import com.example.notifications.NotificationHelper
import com.example.ui.components.AppUpdateDialogHost
import com.example.ui.components.CreatedByFooter
import com.example.ui.navigation.AgriNovaMainShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.theme.AgriNovaTheme
import com.example.ui.viewmodel.CatalogAndDoctorViewModel
import com.example.ui.viewmodel.CommunityProfileViewModel
import com.example.ui.viewmodel.FarmToolsViewModel
import com.example.ui.viewmodel.LiveServicesViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.update.AppUpdateViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val mainVm: MainViewModel by viewModels { MainViewModel.Factory(application) }
    private val updateVm: AppUpdateViewModel by viewModels { AppUpdateViewModel.Factory(application) }
    private val catalogVm: CatalogAndDoctorViewModel by viewModels()
    private val liveVm: LiveServicesViewModel by viewModels()
    private val farmVm: FarmToolsViewModel by viewModels()
    private val communityVm: CommunityProfileViewModel by viewModels()

    private var deepLinkRouteState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST be configured first before ViewModels, Firebase calls, or setContent.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        deepLinkRouteState = intent?.getStringExtra(NotificationHelper.EXTRA_TARGET_ROUTE)

        setContent {
            val uiState by mainVm.uiState.collectAsStateWithLifecycle()
            val updateState by updateVm.uiState.collectAsStateWithLifecycle()
            val restoredAuthUid by mainVm.restoredAuthUid.collectAsStateWithLifecycle()
            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val credentialManager = remember { CredentialManager.create(this) }
            val authScope = rememberCoroutineScope()
            var signedOutThisSession by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                updateVm.checkForUpdatesOnLaunch()
            }

            LaunchedEffect(currentUser?.uid) {
                val signedInUser = currentUser
                if (signedInUser != null) {
                    signedOutThisSession = false
                    mainVm.restoreSignedInSession(signedInUser.uid, signedInUser.displayName)
                } else {
                    mainVm.clearRestoredAuthUid()
                }
            }

            val darkTheme = when (uiState.theme) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            val speechRecognizer = remember {
                if (SpeechRecognizer.isRecognitionAvailable(this)) {
                    SpeechRecognizer.createSpeechRecognizer(this)
                } else null
            }

            DisposableEffect(speechRecognizer) {
                onDispose { speechRecognizer?.destroy() }
            }

            fun startListening() {
                if (speechRecognizer == null) {
                    mainVm.showToast(mainVm.x("v.nosupport"))
                    return
                }
                speechRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        mainVm.showToast(mainVm.x("v.listening"))
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        mainVm.showToast(mainVm.x("v.err"))
                    }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) {
                            mainVm.showToast("${mainVm.x("v.heard")} \"$spoken\"")
                            mainVm.routeVoiceCommand(spoken)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val langTag = when (uiState.language) {
                    AppLanguage.GU -> "gu-IN"
                    AppLanguage.HI -> "hi-IN"
                    AppLanguage.EN -> "en-IN"
                }
                val recIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                speechRecognizer.startListening(recIntent)
            }

            val micPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) startListening() else mainVm.showToast("Microphone permission denied")
            }

            val triggerVoiceMic = {
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (hasMic) startListening() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }

            val handleSignOut: () -> Unit = {
                signedOutThisSession = true
                mainVm.clearRestoredAuthUid()
                signOutWithCleanup(
                    credentialManager = credentialManager,
                    scope = authScope
                )
            }

            AgriNovaTheme(
                darkTheme = darkTheme,
                fontScale = uiState.fontScalePercent / 100f
            ) {
                Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    val user = currentUser
                    when {
                        !uiState.isReady -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        user == null -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    AuthScreen(
                                        uiState = uiState,
                                        mainVm = mainVm,
                                        skipAutoSignIn = signedOutThisSession
                                    )
                                }
                                CreatedByFooter()
                            }
                        }
                        restoredAuthUid != user.uid -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = mainVm.l3(
                                                "તમારું AgriNova એકાઉન્ટ રિસ્ટોર થઈ રહ્યું છે...",
                                                "आपका AgriNova अकाउंट रीस्टोर हो रहा है...",
                                                "Restoring your AgriNova account..."
                                            )
                                        )
                                    }
                                }
                                CreatedByFooter()
                            }
                        }
                        uiState.isPinProtected && !uiState.isPinUnlocked -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    PinLockScreen(mainVm = mainVm)
                                }
                                CreatedByFooter()
                            }
                        }
                        !uiState.isOnboarded -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    OnboardingScreen(uiState = uiState, mainVm = mainVm)
                                }
                                CreatedByFooter()
                            }
                        }
                        else -> {
                            key(user.uid) {
                                AgriNovaMainShell(
                                    currentUserId = user.uid,
                                    uiState = uiState,
                                    mainVm = mainVm,
                                    catalogVm = catalogVm,
                                    liveVm = liveVm,
                                    farmVm = farmVm,
                                    communityVm = communityVm,
                                    updateVm = updateVm,
                                    pendingDeepLinkRoute = deepLinkRouteState,
                                    onConsumeDeepLink = { deepLinkRouteState = null },
                                    onTriggerVoiceMic = triggerVoiceMic,
                                    onSignOut = handleSignOut
                                )
                            }
                        }
                    }
                    AppUpdateDialogHost(
                        updateState = updateState,
                        updateVm = updateVm,
                        l3 = mainVm::l3
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        intent.getStringExtra(NotificationHelper.EXTRA_TARGET_ROUTE)?.let {
            deepLinkRouteState = it
        }
    }
}
