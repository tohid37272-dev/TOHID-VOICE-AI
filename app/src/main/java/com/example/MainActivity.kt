package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.GenerationRecord
import com.example.ui.components.MiniPlayerBar
import com.example.ui.navigation.AboutRoute
import com.example.ui.navigation.AudioPlayerRoute
import com.example.ui.navigation.HistoryRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.TtsRoute
import com.example.ui.navigation.VoiceCloneRoute
import com.example.ui.navigation.VoiceLibraryRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TtsScreen
import com.example.ui.screens.VoiceCloneScreen
import com.example.ui.screens.VoiceLibraryScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TohidVoiceTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.TtsViewModel
import com.example.ui.viewmodel.VoiceCloneViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TohidVoiceApplication).container

        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    repository = container.repository,
                    audioPlayer = container.audioPlayer,
                    exportManager = container.exportManager
                )
            )
            val ttsViewModel: TtsViewModel = viewModel(
                factory = TtsViewModel.Factory(container.repository)
            )
            val cloneViewModel: VoiceCloneViewModel = viewModel(
                factory = VoiceCloneViewModel.Factory(
                    repository = container.repository,
                    recorder = container.audioRecorder,
                    exportManager = container.exportManager
                )
            )

            val settings by mainViewModel.settings.collectAsStateWithLifecycle()

            TohidVoiceTheme(themeMode = settings.themeMode) {
                TohidVoiceApp(
                    mainViewModel = mainViewModel,
                    ttsViewModel = ttsViewModel,
                    cloneViewModel = cloneViewModel,
                    onLaunchShareIntent = { intent ->
                        startActivity(Intent.createChooser(intent, "Share Audio"))
                    }
                )
            }
        }
    }
}

private data class TopNavItem(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
private fun TohidVoiceApp(
    mainViewModel: MainViewModel,
    ttsViewModel: TtsViewModel,
    cloneViewModel: VoiceCloneViewModel,
    onLaunchShareIntent: (Intent) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val backendHealth by mainViewModel.backendHealth.collectAsStateWithLifecycle()
    val history by mainViewModel.history.collectAsStateWithLifecycle()
    val voices by mainViewModel.voices.collectAsStateWithLifecycle()
    val playerState by mainViewModel.playerState.collectAsStateWithLifecycle()
    val storageBytes by mainViewModel.storageUsedBytes.collectAsStateWithLifecycle()
    val bannerMessage by mainViewModel.statusBannerMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportRecord by remember { mutableStateOf<GenerationRecord?>(null) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/*")
    ) { uri ->
        val record = pendingExportRecord
        if (uri != null && record != null) {
            mainViewModel.exportRecordToUri(record, uri)
        }
        pendingExportRecord = null
    }

    val startExport: (GenerationRecord) -> Unit = { record ->
        pendingExportRecord = record
        val safeName = record.title.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(28).ifBlank { "tohid_audio" }
        exportLauncher.launch("${safeName}.${record.format.extension}")
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        mainViewModel.clearBannerMessage()
    }

    LaunchedEffect(playerState.errorMessage) {
        val err = playerState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(err)
        mainViewModel.audioPlayer.clearError()
    }

    val topDestinations = remember {
        listOf(
            TopNavItem("Home", Icons.Filled.Home, HomeRoute, "nav_home"),
            TopNavItem("Speak", Icons.Filled.RecordVoiceOver, TtsRoute(), "nav_tts"),
            TopNavItem("Clone", Icons.Filled.Mic, VoiceCloneRoute, "nav_clone"),
            TopNavItem("Voices", Icons.Filled.LibraryMusic, VoiceLibraryRoute, "nav_library"),
            TopNavItem("History", Icons.Filled.History, HistoryRoute, "nav_history")
        )
    }

    val showChrome = !showSplash &&
        destination != null &&
        !destination.hasRoute<SettingsRoute>() &&
        !destination.hasRoute<AboutRoute>() &&
        !destination.hasRoute<AudioPlayerRoute>()

    val showMiniPlayer = !showSplash &&
        destination != null &&
        !destination.hasRoute<AudioPlayerRoute>() &&
        playerState.currentTrackId != null

    val navigateTopLevel: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo<HomeRoute> {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 640.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isWideScreen && showChrome) {
                    Column {
                        if (showMiniPlayer) {
                            MiniPlayerBar(
                                playerState = playerState,
                                onTogglePlay = { mainViewModel.audioPlayer.togglePlayPause() },
                                onOpenPlayer = {
                                    navController.navigate(AudioPlayerRoute(playerState.currentTrackId))
                                }
                            )
                        }
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            tonalElevation = 0.dp
                        ) {
                            topDestinations.forEach { item ->
                                val selected = when (item.route) {
                                    is HomeRoute -> destination.hasRoute<HomeRoute>()
                                    is TtsRoute -> destination.hasRoute<TtsRoute>()
                                    is VoiceCloneRoute -> destination.hasRoute<VoiceCloneRoute>()
                                    is VoiceLibraryRoute -> destination.hasRoute<VoiceLibraryRoute>()
                                    is HistoryRoute -> destination.hasRoute<HistoryRoute>()
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanPrimary,
                                        selectedTextColor = CyanPrimary,
                                        indicatorColor = CyanContainer
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && showChrome) {
                    NavigationRail(
                        containerColor = ObsidianVoid,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topDestinations.forEach { item ->
                            val selected = when (item.route) {
                                is HomeRoute -> destination.hasRoute<HomeRoute>()
                                is TtsRoute -> destination.hasRoute<TtsRoute>()
                                is VoiceCloneRoute -> destination.hasRoute<VoiceCloneRoute>()
                                is VoiceLibraryRoute -> destination.hasRoute<VoiceLibraryRoute>()
                                is HistoryRoute -> destination.hasRoute<HistoryRoute>()
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyanPrimary,
                                    selectedTextColor = CyanPrimary,
                                    indicatorColor = CyanContainer
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 780.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            NavHost(
                                navController = navController,
                                startDestination = HomeRoute,
                                enterTransition = {
                                    fadeIn(animationSpec = tween(220)) + slideInHorizontally(animationSpec = tween(220)) { it / 18 }
                                },
                                exitTransition = {
                                    fadeOut(animationSpec = tween(180))
                                },
                                popEnterTransition = {
                                    fadeIn(animationSpec = tween(220))
                                },
                                popExitTransition = {
                                    fadeOut(animationSpec = tween(180)) + slideOutHorizontally(animationSpec = tween(180)) { it / 18 }
                                }
                            ) {
                                composable<HomeRoute> {
                                    HomeScreen(
                                        settings = settings,
                                        backendHealth = backendHealth,
                                        recentHistory = history,
                                        voices = voices,
                                        onRefreshStatus = mainViewModel::refreshBackendStatus,
                                        onOpenTts = { lang ->
                                            navController.navigate(
                                                TtsRoute(preselectedLanguageCode = lang?.code)
                                            )
                                        },
                                        onOpenClone = { navigateTopLevel(VoiceCloneRoute) },
                                        onOpenLibrary = { navigateTopLevel(VoiceLibraryRoute) },
                                        onOpenHistory = { navigateTopLevel(HistoryRoute) },
                                        onOpenSettings = { navController.navigate(SettingsRoute) },
                                        onOpenAbout = { navController.navigate(AboutRoute) },
                                        onPlayRecord = { rec ->
                                            mainViewModel.playRecord(rec)
                                            navController.navigate(AudioPlayerRoute(rec.id))
                                        }
                                    )
                                }

                                composable<TtsRoute> { entry ->
                                    val args = entry.toRoute<TtsRoute>()
                                    val ttsState by ttsViewModel.uiState.collectAsStateWithLifecycle()

                                    LaunchedEffect(args.preselectedVoiceId, args.preselectedLanguageCode, voices) {
                                        ttsViewModel.applyPreselection(
                                            voiceId = args.preselectedVoiceId,
                                            languageCode = args.preselectedLanguageCode,
                                            availableVoices = voices
                                        )
                                    }

                                    TtsScreen(
                                        uiState = ttsState,
                                        settings = settings,
                                        backendHealth = backendHealth,
                                        voices = voices,
                                        playerState = playerState,
                                        onTextChange = ttsViewModel::updateText,
                                        onSelectLanguage = { lang -> ttsViewModel.selectLanguage(lang, voices) },
                                        onSelectVoice = ttsViewModel::selectVoice,
                                        onSpeedChange = ttsViewModel::updateSpeed,
                                        onSelectEmotion = ttsViewModel::selectEmotion,
                                        onInstructionsChange = ttsViewModel::updateInstructions,
                                        onSelectFormat = ttsViewModel::selectFormat,
                                        onInsertSample = ttsViewModel::insertSamplePrompt,
                                        onApplySampleText = ttsViewModel::applySampleText,
                                        onGenerate = {
                                            val model = backendHealth.activeModels.firstOrNull {
                                                it.modelId.equals(ttsState.selectedModelId, true)
                                            }
                                            ttsViewModel.generate(voices, model) { generated ->
                                                mainViewModel.refreshStorageStats()
                                                mainViewModel.playRecord(generated)
                                            }
                                        },
                                        onPlayGenerated = mainViewModel::playRecord,
                                        onSeekFraction = { frac ->
                                            val dur = playerState.durationMs
                                            if (dur > 0) mainViewModel.audioPlayer.seekTo((dur * frac).toLong())
                                        },
                                        onExportRecord = startExport,
                                        onOpenSettings = { navController.navigate(SettingsRoute) },
                                        onRefreshStatus = mainViewModel::refreshBackendStatus
                                    )
                                }

                                composable<VoiceCloneRoute> {
                                    val cloneState by cloneViewModel.uiState.collectAsStateWithLifecycle()
                                    val recState by cloneViewModel.recorderState.collectAsStateWithLifecycle()
                                    VoiceCloneScreen(
                                        uiState = cloneState,
                                        recorderState = recState,
                                        settings = settings,
                                        onVoiceNameChange = cloneViewModel::updateVoiceName,
                                        onSelectLanguage = cloneViewModel::selectLanguage,
                                        onGenderChange = cloneViewModel::updateGender,
                                        onTranscriptChange = cloneViewModel::updateTranscript,
                                        onConsentChange = cloneViewModel::setConsentConfirmed,
                                        onStartRecord = cloneViewModel::startMicRecording,
                                        onStopRecord = cloneViewModel::stopMicRecording,
                                        onImportAudioUri = cloneViewModel::importAudioFromUri,
                                        onClearFile = cloneViewModel::clearSelectedFile,
                                        onPreviewFile = { file ->
                                            mainViewModel.audioPlayer.playFile(
                                                trackId = "ref_preview_${file.name}",
                                                title = "Voice Reference Preview",
                                                subtitle = file.name,
                                                file = file,
                                                isMock = false,
                                                waveformPeaks = com.example.data.audio.WaveformExtractor.extractPeaks(file)
                                            )
                                        },
                                        onSubmitClone = {
                                            cloneViewModel.submitClone {
                                                mainViewModel.refreshStorageStats()
                                            }
                                        },
                                        onOpenSettings = { navController.navigate(SettingsRoute) }
                                    )
                                }

                                composable<VoiceLibraryRoute> {
                                    VoiceLibraryScreen(
                                        voices = voices,
                                        playerState = playerState,
                                        onPlaySample = mainViewModel::playVoiceSample,
                                        onUseVoice = { voice ->
                                            navController.navigate(
                                                TtsRoute(
                                                    preselectedVoiceId = voice.id,
                                                    preselectedLanguageCode = voice.language.code
                                                )
                                            )
                                        },
                                        onDeleteVoice = mainViewModel::deleteVoice,
                                        onOpenClone = { navigateTopLevel(VoiceCloneRoute) }
                                    )
                                }

                                composable<AudioPlayerRoute> { entry ->
                                    val args = entry.toRoute<AudioPlayerRoute>()
                                    val targetRecord = history.firstOrNull { it.id == args.recordId }
                                        ?: history.firstOrNull { it.id == playerState.currentTrackId }
                                    AudioPlayerScreen(
                                        record = targetRecord,
                                        playerState = playerState,
                                        onBack = { navController.popBackStack() },
                                        onPlayRecord = mainViewModel::playRecord,
                                        onTogglePlayPause = { mainViewModel.audioPlayer.togglePlayPause() },
                                        onSeekToMs = { ms -> mainViewModel.audioPlayer.seekTo(ms) },
                                        onSpeedChange = { spd -> mainViewModel.audioPlayer.setPlaybackSpeed(spd) },
                                        onExport = startExport,
                                        onShare = { rec ->
                                            mainViewModel.createShareIntent(rec)?.let(onLaunchShareIntent)
                                        }
                                    )
                                }

                                composable<HistoryRoute> {
                                    HistoryScreen(
                                        history = history,
                                        playerState = playerState,
                                        onPlayRecord = mainViewModel::playRecord,
                                        onOpenPlayer = { rec ->
                                            navController.navigate(AudioPlayerRoute(rec.id))
                                        },
                                        onRenameRecord = mainViewModel::renameHistory,
                                        onDeleteRecord = mainViewModel::deleteHistory,
                                        onExportRecord = startExport
                                    )
                                }

                                composable<SettingsRoute> {
                                    SettingsScreen(
                                        settings = settings,
                                        backendHealth = backendHealth,
                                        storageUsedBytes = storageBytes,
                                        onBack = { navController.popBackStack() },
                                        onSaveServerConfig = mainViewModel::saveServerConfig,
                                        onClearApiToken = mainViewModel::clearApiToken,
                                        onDemoModeToggle = mainViewModel::setDemoModeEnabled,
                                        onLanguageSelect = mainViewModel::setPreferredLanguage,
                                        onThemeSelect = mainViewModel::setThemeMode,
                                        onFormatSelect = mainViewModel::setDefaultFormat,
                                        onAutoSaveToggle = mainViewModel::setAutoSaveHistory,
                                        onRefreshStatus = mainViewModel::refreshBackendStatus,
                                        onClearHistory = mainViewModel::clearAllHistory,
                                        onDeleteClonedVoices = mainViewModel::deleteAllClonedVoices,
                                        onOpenAbout = { navController.navigate(AboutRoute) }
                                    )
                                }

                                composable<AboutRoute> {
                                    AboutScreen(onBack = { navController.popBackStack() })
                                }
                            }
                        }

                        if (isWideScreen && showMiniPlayer) {
                            MiniPlayerBar(
                                playerState = playerState,
                                onTogglePlay = { mainViewModel.audioPlayer.togglePlayPause() },
                                onOpenPlayer = {
                                    navController.navigate(AudioPlayerRoute(playerState.currentTrackId))
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(260))
        ) {
            SplashScreen(onFinished = { showSplash = false })
        }
    }
}
