package com.example

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hardware.FlicEventBus
import com.example.hardware.TvSenderBus
import com.example.ui.AppRoute
import com.example.ui.LensLinkViewModel
import com.example.ui.components.FlicControlDock
import com.example.ui.components.LensLinkTopBar
import com.example.ui.screens.AmbientAiScreen
import com.example.ui.screens.CameraVisionScreen
import com.example.ui.screens.CommandMenuScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.FlicHubScreen
import com.example.ui.screens.G1MicChecklistScreen
import com.example.ui.screens.GlassesBrowserScreen
import com.example.ui.screens.GlassesHudScreen
import com.example.ui.screens.LiveCaptionsScreen
import com.example.ui.screens.LiveTranslatorScreen
import com.example.ui.screens.MediaSmartHomeScreen
import com.example.ui.screens.MeetingTranscriberScreen
import com.example.ui.screens.MiniAppsScreen
import com.example.ui.screens.NavigationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeedDashboardScreen
import com.example.ui.screens.StepGuideScreen
import com.example.ui.screens.TeleprompterScreen
import com.example.ui.screens.TvSubtitlesScreen
import com.example.ui.screens.VoiceAiScreen
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.LensLinkTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface

class MainActivity : ComponentActivity() {

    private val viewModel: LensLinkViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.flicBridge.handleIncomingActivityIntent(intent)
        setContent {
            LensLinkTheme {
                LensLinkApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.flicBridge.handleIncomingActivityIntent(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (viewModel.dispatchHardwareKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
fun LensLinkApp(viewModel: LensLinkViewModel) {
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val focusedMenuIndex by viewModel.focusedMenuIndex.collectAsStateWithLifecycle()
    val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
    val flicMapping by viewModel.flicMapping.collectAsStateWithLifecycle()
    val hudSettings by viewModel.hudSettings.collectAsStateWithLifecycle()
    val hudPayload by viewModel.hudProjection.collectAsStateWithLifecycle()
    val g1Status by viewModel.bleHub.g1Status.collectAsStateWithLifecycle()
    val isExternalDisplayActive by viewModel.presentationManager.isProjecting.collectAsStateWithLifecycle()
    val lastFlicEvent by viewModel.flicBridge.lastEvent.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceEngine.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val audioLevel by viewModel.voiceEngine.audioLevel.collectAsStateWithLifecycle()
    val partialVoiceText by viewModel.voiceEngine.partialText.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceEngine.errorText.collectAsStateWithLifecycle()
    val toastBanner by viewModel.toastBanner.collectAsStateWithLifecycle()
    val glassesMenuOpen by viewModel.glassesMenuOpen.collectAsStateWithLifecycle()

    BackHandler(enabled = currentRoute != AppRoute.MENU || glassesMenuOpen) {
        if (glassesMenuOpen) {
            viewModel.toggleGlassesMenu()
        } else {
            viewModel.navigateBackToMenu()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, ObsidianSurface, ObsidianBg)
                )
            )
    ) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                Box(modifier = Modifier.statusBarsPadding()) {
                    LensLinkTopBar(
                        title = currentRoute.title,
                        subtitle = currentRoute.subtitle,
                        showBack = currentRoute != AppRoute.MENU,
                        onBack = { viewModel.navigateBackToMenu() },
                        g1Status = g1Status,
                        isExternalDisplayActive = isExternalDisplayActive,
                        onDevicesClick = { viewModel.navigateTo(AppRoute.DEVICES) }
                    )
                }
            },
            bottomBar = {
                FlicControlDock(
                    mapping = flicMapping,
                    lastEvent = lastFlicEvent,
                    isListeningVoice = isListening,
                    onTriggerGesture = { gesture -> viewModel.triggerVirtualFlic(gesture) },
                    onQuickVoiceAi = {
                        if (currentRoute != AppRoute.AI) {
                            viewModel.navigateTo(AppRoute.AI)
                        }
                        viewModel.toggleVoiceAiListening()
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentRoute) {
                    AppRoute.MENU -> {
                        CommandMenuScreen(
                            destinations = viewModel.menuDestinations,
                            focusedIndex = focusedMenuIndex,
                            aiConfig = aiConfig,
                            g1Status = g1Status,
                            hudPayload = hudPayload,
                            hudSettings = hudSettings,
                            glassesMenuOpen = glassesMenuOpen,
                            onToggleGlassesMenu = { viewModel.toggleGlassesMenu() },
                            onSelectDestination = { viewModel.navigateTo(it) },
                            onOpenHud = { viewModel.navigateTo(AppRoute.HUD) }
                        )
                    }

                    AppRoute.CAMERA_VISION -> {
                        val camMode by viewModel.cameraMode.collectAsStateWithLifecycle()
                        val camResult by viewModel.cameraResultText.collectAsStateWithLifecycle()
                        val camAnalyzing by viewModel.cameraAnalyzing.collectAsStateWithLifecycle()
                        val camOcr by viewModel.cameraOcrText.collectAsStateWithLifecycle()
                        val camFaces by viewModel.cameraFaces.collectAsStateWithLifecycle()
                        val savedFaces by viewModel.savedFaceProfiles.collectAsStateWithLifecycle()

                        CameraVisionScreen(
                            mode = camMode,
                            aiConfig = aiConfig,
                            resultText = camResult,
                            isAnalyzing = camAnalyzing,
                            ocrText = camOcr,
                            detectedFaces = camFaces,
                            savedProfiles = savedFaces,
                            captureSignal = viewModel.cameraCaptureSignal,
                            onSelectMode = { viewModel.selectCameraMode(it) },
                            onAnalyzeImage = { b64, q -> viewModel.analyzeCameraFrame(b64, q) },
                            onVoiceAskCamera = { viewModel.askCameraWithVoice() },
                            onFacesDetected = { viewModel.onCameraFacesDetected(it) },
                            onOcrUpdated = { viewModel.onCameraOcrUpdated(it) },
                            onPushOcrToGlasses = { viewModel.pushCameraOcrToGlasses() },
                            onSaveFaceProfile = { n, note, sig -> viewModel.saveFaceProfile(n, note, sig) },
                            onDeleteFaceProfile = { viewModel.deleteFaceProfile(it) }
                        )
                    }

                    AppRoute.NAVIGATION -> {
                        val navState by viewModel.navigationManager.state.collectAsStateWithLifecycle()
                        NavigationScreen(
                            navState = navState,
                            hasLocationPermission = viewModel.navigationManager.hasLocationPermission(),
                            useG1BmpGraphics = hudSettings.useG1BmpGraphics,
                            onToggleG1BmpGraphics = { enabled ->
                                viewModel.saveHudSettings(hudSettings.copy(useG1BmpGraphics = enabled))
                            },
                            onStartSensors = { viewModel.navigationManager.startSensorsAndGps() },
                            onSearchRoute = { q, mode -> viewModel.searchRoute(q, mode) },
                            onSelectTravelMode = { viewModel.navigationManager.setTravelMode(it) },
                            onStepBack = { viewModel.stepNavigation(-1) },
                            onStepForward = { viewModel.stepNavigation(1) }
                        )
                    }

                    AppRoute.BIKE_CAR_HUD -> {
                        val navState by viewModel.navigationManager.state.collectAsStateWithLifecycle()
                        val ticker by viewModel.miniApps.ticker.collectAsStateWithLifecycle()
                        SpeedDashboardScreen(
                            navState = navState,
                            hasLocationPermission = viewModel.navigationManager.hasLocationPermission(),
                            outsideTemp = ticker.tempCelsius,
                            onStartSensors = { viewModel.navigationManager.startSensorsAndGps() },
                            onResetTrip = { viewModel.resetTripStats() },
                            onPushDashToGlasses = { viewModel.syncSpeedDashboardToGlasses() }
                        )
                    }

                    AppRoute.TRANSLATOR -> {
                        val srcLang by viewModel.translatorSourceLang.collectAsStateWithLifecycle()
                        val tgtLang by viewModel.translatorTargetLang.collectAsStateWithLifecycle()
                        val transListening by viewModel.translatorListening.collectAsStateWithLifecycle()
                        val transTranslating by viewModel.translatorTranslating.collectAsStateWithLifecycle()
                        val transSpeak by viewModel.translatorSpeak.collectAsStateWithLifecycle()
                        val entries by viewModel.translationEntries.collectAsStateWithLifecycle()

                        LiveTranslatorScreen(
                            sourceLang = srcLang,
                            targetLang = tgtLang,
                            isListening = transListening,
                            isTranslating = transTranslating,
                            speakTranslation = transSpeak,
                            partialHeard = partialVoiceText,
                            entries = entries,
                            onSelectSource = { viewModel.selectTranslatorSource(it) },
                            onSelectTarget = { viewModel.selectTranslatorTarget(it) },
                            onSwapLanguages = { viewModel.swapTranslatorLanguages() },
                            onToggleListening = { viewModel.toggleTranslatorListening() },
                            onToggleSpeak = { viewModel.setTranslatorSpeak(it) },
                            onTranslateManual = { viewModel.translatePhrase(it) }
                        )
                    }

                    AppRoute.STEP_GUIDE -> {
                        val guide by viewModel.stepGuide.collectAsStateWithLifecycle()
                        val stepIdx by viewModel.stepGuideIndex.collectAsStateWithLifecycle()
                        val timerLeft by viewModel.stepTimerSecondsLeft.collectAsStateWithLifecycle()
                        val loading by viewModel.stepGuideLoading.collectAsStateWithLifecycle()

                        StepGuideScreen(
                            guide = guide,
                            currentStepIndex = stepIdx,
                            timerSecondsLeft = timerLeft,
                            isLoading = loading,
                            onGenerateGuide = { viewModel.generateStepGuide(it) },
                            onStepDelta = { viewModel.moveStepGuide(it) },
                            onStartStepTimerOrRead = { viewModel.startStepTimerOrRead() }
                        )
                    }

                    AppRoute.MEDIA_HOME -> {
                        val mediaState by viewModel.mediaController.state.collectAsStateWithLifecycle()
                        val smartCfg by viewModel.smartHomeConfig.collectAsStateWithLifecycle()
                        val selectedSceneIdx by viewModel.selectedSceneIndex.collectAsStateWithLifecycle()

                        MediaSmartHomeScreen(
                            mediaState = mediaState,
                            smartHomeConfig = smartCfg,
                            selectedSceneIndex = selectedSceneIdx,
                            onMediaKey = { code, lbl -> viewModel.sendMediaKey(code, lbl) },
                            onAdjustVolume = { viewModel.adjustMediaVolume(it) },
                            onSelectScene = { viewModel.selectSmartHomeScene(it) },
                            onTriggerScene = { viewModel.triggerSmartHomeScene(it) },
                            onSaveSmartHomeConfig = { viewModel.saveSmartHomeConfig(it) }
                        )
                    }

                    AppRoute.G1_MIC -> {
                        val chkGenerating by viewModel.checklistGenerating.collectAsStateWithLifecycle()
                        val checklist by viewModel.g1Checklist.collectAsStateWithLifecycle()

                        G1MicChecklistScreen(
                            g1Status = g1Status,
                            isListeningVoice = isListening,
                            isGeneratingChecklist = chkGenerating,
                            partialVoice = partialVoiceText,
                            checklist = checklist,
                            onToggleG1BleMic = { viewModel.toggleG1BleMic(it) },
                            onVoiceNoteToChecklist = { viewModel.dictateChecklistFromVoice() },
                            onManualNoteToChecklist = { viewModel.createChecklistFromNote(it) },
                            onToggleItemDone = { viewModel.toggleChecklistItem(it) },
                            onDeleteItem = { viewModel.deleteChecklistItem(it) },
                            onClearCompleted = { viewModel.clearCompletedChecklist() }
                        )
                    }

                    AppRoute.AMBIENT_AI -> {
                        val ambientCfg by viewModel.ambientConfig.collectAsStateWithLifecycle()
                        val buffer by viewModel.ambientTranscriptBuffer.collectAsStateWithLifecycle()
                        val insights by viewModel.ambientInsights.collectAsStateWithLifecycle()
                        val thinking by viewModel.ambientThinking.collectAsStateWithLifecycle()

                        AmbientAiScreen(
                            ambientConfig = ambientCfg,
                            aiConfig = aiConfig,
                            isListening = isListening,
                            partialText = partialVoiceText,
                            transcriptBuffer = buffer,
                            insights = insights,
                            isThinking = thinking,
                            onToggleEnabled = { viewModel.toggleAmbientEnabled() },
                            onUpdateConfig = { viewModel.updateAmbientConfig(it) },
                            onRequestSuggestionNow = { viewModel.requestAmbientSuggestionNow() },
                            onAskDirectQuestion = { viewModel.askAmbientDirectQuestion(it) },
                            onOpenSettings = { viewModel.navigateTo(AppRoute.SETTINGS) }
                        )
                    }

                    AppRoute.MEETING -> {
                        val recording by viewModel.meetingRecording.collectAsStateWithLifecycle()
                        val segments by viewModel.meetingSegments.collectAsStateWithLifecycle()
                        val summary by viewModel.meetingSummary.collectAsStateWithLifecycle()
                        val summarizing by viewModel.meetingSummarizing.collectAsStateWithLifecycle()

                        MeetingTranscriberScreen(
                            isRecording = recording,
                            partialText = partialVoiceText,
                            segments = segments,
                            meetingSummary = summary,
                            isSummarizing = summarizing,
                            onToggleRecording = { viewModel.toggleMeetingRecording() },
                            onToggleStar = { viewModel.toggleMeetingStar(it) },
                            onSummarizeMeeting = { viewModel.summarizeMeeting() },
                            onClearMeeting = { viewModel.clearMeeting() }
                        )
                    }

                    AppRoute.MINI_APPS -> {
                        val ma = viewModel.miniApps
                        val activeApp by ma.activeApp.collectAsStateWithLifecycle()
                        val playerY by ma.runnerPlayerY.collectAsStateWithLifecycle()
                        val obstacleX by ma.runnerObstacleX.collectAsStateWithLifecycle()
                        val score by ma.runnerScore.collectAsStateWithLifecycle()
                        val gameOver by ma.runnerGameOver.collectAsStateWithLifecycle()
                        val runnerRunning by ma.runnerRunning.collectAsStateWithLifecycle()
                        val pomSecs by ma.pomodoroSecondsLeft.collectAsStateWithLifecycle()
                        val pomBreak by ma.pomodoroIsBreak.collectAsStateWithLifecycle()
                        val pomRun by ma.pomodoroRunning.collectAsStateWithLifecycle()
                        val cardIdx by ma.flashcardIndex.collectAsStateWithLifecycle()
                        val cardRev by ma.flashcardRevealed.collectAsStateWithLifecycle()
                        val ticker by ma.ticker.collectAsStateWithLifecycle()
                        val hiitSecs by ma.hiitSecondsLeft.collectAsStateWithLifecycle()
                        val hiitRest by ma.hiitIsRest.collectAsStateWithLifecycle()
                        val hiitRound by ma.hiitRound.collectAsStateWithLifecycle()
                        val hiitRun by ma.hiitRunning.collectAsStateWithLifecycle()
                        val riddleText by ma.riddleText.collectAsStateWithLifecycle()
                        val riddleLoading by ma.riddleLoading.collectAsStateWithLifecycle()

                        MiniAppsScreen(
                            activeApp = activeApp,
                            runnerPlayerY = playerY,
                            runnerObstacleX = obstacleX,
                            runnerScore = score,
                            runnerGameOver = gameOver,
                            runnerRunning = runnerRunning,
                            pomodoroSecondsLeft = pomSecs,
                            pomodoroIsBreak = pomBreak,
                            pomodoroRunning = pomRun,
                            flashcards = ma.flashcards,
                            flashcardIndex = cardIdx,
                            flashcardRevealed = cardRev,
                            ticker = ticker,
                            hiitSecondsLeft = hiitSecs,
                            hiitIsRest = hiitRest,
                            hiitRound = hiitRound,
                            hiitRunning = hiitRun,
                            riddleText = riddleText,
                            riddleLoading = riddleLoading,
                            onSelectApp = { ma.selectApp(it) },
                            onRunnerJumpOrRestart = { ma.runnerJumpOrRestart() },
                            onRunnerTogglePause = { ma.toggleRunnerPause() },
                            onPomodoroToggle = { ma.togglePomodoro() },
                            onPomodoroResetSwitch = { ma.resetAndSwitchPomodoro() },
                            onFlashcardFlip = { ma.flipFlashcard() },
                            onFlashcardNext = { ma.nextFlashcard() },
                            onRefreshTicker = { ma.refreshLiveTicker() },
                            onHiitToggle = { ma.toggleHiit() },
                            onHiitReset = { ma.resetHiit() },
                            onGenerateRiddle = { ma.generateRiddleOrStory(it) }
                        )
                    }

                    AppRoute.BROWSER -> {
                        val url by viewModel.currentUrl.collectAsStateWithLifecycle()
                        val title by viewModel.currentPageTitle.collectAsStateWithLifecycle()
                        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                        val readerPages by viewModel.browserReaderPages.collectAsStateWithLifecycle()
                        val pageIdx by viewModel.browserReaderPageIndex.collectAsStateWithLifecycle()
                        val summary by viewModel.browserSummary.collectAsStateWithLifecycle()

                        GlassesBrowserScreen(
                            currentUrl = url,
                            currentTitle = title,
                            bookmarks = bookmarks,
                            readerPages = readerPages,
                            readerPageIndex = pageIdx,
                            browserSummary = summary,
                            hudSettings = hudSettings,
                            browserCommands = viewModel.browserCommands,
                            onLoadUrl = { viewModel.loadBrowserUrl(it) },
                            onPageLoaded = { u, t, txt -> viewModel.onWebPageLoaded(u, t, txt) },
                            onSummarizePage = { txt -> viewModel.summarizeCurrentPage(txt) },
                            onAddBookmark = { t, u -> viewModel.addBookmark(t, u) },
                            onToggleProjectToGlasses = { enabled ->
                                viewModel.saveHudSettings(hudSettings.copy(projectBrowserToGlasses = enabled))
                            }
                        )
                    }

                    AppRoute.AI -> {
                        val messages by viewModel.messages.collectAsStateWithLifecycle()
                        val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()

                        VoiceAiScreen(
                            messages = messages,
                            aiConfig = aiConfig,
                            aiUiState = aiUiState,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            audioLevel = audioLevel,
                            partialVoiceText = partialVoiceText,
                            voiceError = voiceError,
                            onToggleListening = { viewModel.toggleVoiceAiListening() },
                            onSendText = { viewModel.sendAiMessage(it) },
                            onSpeakMessage = { viewModel.voiceEngine.speak(it, aiConfig.speechLocaleTag) },
                            onStopSpeaking = { viewModel.voiceEngine.stopSpeaking() },
                            onClearChat = { viewModel.clearChatHistory() },
                            onOpenAiSettings = { viewModel.navigateTo(AppRoute.SETTINGS) }
                        )
                    }

                    AppRoute.HUD -> {
                        val pinnedNote by viewModel.pinnedHudNote.collectAsStateWithLifecycle()
                        GlassesHudScreen(
                            hudPayload = hudPayload,
                            hudSettings = hudSettings,
                            pinnedNote = pinnedNote,
                            g1Status = g1Status,
                            onUpdatePinnedNote = { viewModel.updatePinnedHudNote(it) },
                            onUpdateSettings = { viewModel.saveHudSettings(it) },
                            onClearG1 = { viewModel.bleHub.clearG1Display() }
                        )
                    }

                    AppRoute.TELEPROMPTER -> {
                        val scripts by viewModel.scripts.collectAsStateWithLifecycle()
                        val selectedIdx by viewModel.selectedScriptIndex.collectAsStateWithLifecycle()
                        val chunkIdx by viewModel.teleprompterChunkIndex.collectAsStateWithLifecycle()
                        val playing by viewModel.teleprompterPlaying.collectAsStateWithLifecycle()

                        TeleprompterScreen(
                            scripts = scripts,
                            selectedIndex = selectedIdx,
                            chunkIndex = chunkIdx,
                            isPlaying = playing,
                            hudPayload = hudPayload,
                            onSelectScript = { viewModel.selectScript(it) },
                            onTogglePlay = { viewModel.toggleTeleprompterPlay() },
                            onStep = { viewModel.stepTeleprompter(it) },
                            onSaveScript = { t, c, w -> viewModel.saveScript(t, c, w) }
                        )
                    }

                    AppRoute.CAPTIONS -> {
                        val active by viewModel.captionActive.collectAsStateWithLifecycle()
                        val history by viewModel.captionHistory.collectAsStateWithLifecycle()

                        LiveCaptionsScreen(
                            isActive = active,
                            partialText = partialVoiceText,
                            history = history,
                            onToggleCaptions = { viewModel.toggleLiveCaptions() }
                        )
                    }

                    AppRoute.TV_SUBTITLES -> {
                        val tvMode by viewModel.tvMode.collectAsStateWithLifecycle()
                        val serverState by viewModel.tvSubtitleHub.serverState.collectAsStateWithLifecycle()
                        val senderState by TvSenderBus.state.collectAsStateWithLifecycle()
                        val discovered by viewModel.tvSubtitleHub.discoveredPhones.collectAsStateWithLifecycle()
                        val savedIp by viewModel.tvTargetIp.collectAsStateWithLifecycle()
                        val tvAudioListening by viewModel.tvAudioListening.collectAsStateWithLifecycle()
                        val tvAudioLang by viewModel.tvAudioSourceLang.collectAsStateWithLifecycle()
                        val tvTranslate by viewModel.tvTranslateToNo.collectAsStateWithLifecycle()
                        val mainSub by viewModel.tvCurrentMainText.collectAsStateWithLifecycle()
                        val origSub by viewModel.tvCurrentOrigText.collectAsStateWithLifecycle()
                        val badge by viewModel.tvCurrentSourceBadge.collectAsStateWithLifecycle()
                        val tvHist by viewModel.tvHistory.collectAsStateWithLifecycle()
                        val srtName by viewModel.srtFileName.collectAsStateWithLifecycle()
                        val srtCues by viewModel.srtCues.collectAsStateWithLifecycle()
                        val srtPlay by viewModel.srtPlaying.collectAsStateWithLifecycle()
                        val srtPos by viewModel.srtPositionMs.collectAsStateWithLifecycle()
                        val srtIdx by viewModel.srtCurrentCueIdx.collectAsStateWithLifecycle()

                        TvSubtitlesScreen(
                            mode = tvMode,
                            serverState = serverState,
                            senderState = senderState,
                            discoveredPhones = discovered,
                            savedTargetIp = savedIp,
                            isRunningOnTv = viewModel.tvSubtitleHub.isRunningOnAndroidTv(),
                            isAccessibilityEnabled = viewModel.tvSubtitleHub.isAccessibilityServiceEnabled(),
                            isAudioListening = tvAudioListening,
                            audioSourceLang = tvAudioLang,
                            translateToNorwegian = tvTranslate,
                            partialVoice = partialVoiceText,
                            currentMainSubtitle = mainSub,
                            currentOriginalSubtitle = origSub,
                            currentSourceBadge = badge,
                            history = tvHist,
                            srtFileName = srtName,
                            srtCues = srtCues,
                            srtPlaying = srtPlay,
                            srtPositionMs = srtPos,
                            srtCurrentCueIdx = srtIdx,
                            onSelectMode = { viewModel.selectTvMode(it) },
                            onToggleWifiServer = { viewModel.toggleTvWifiServer() },
                            onToggleAudioListening = { viewModel.toggleTvAudioListening() },
                            onSelectAudioSourceLang = { viewModel.setTvAudioSourceLang(it) },
                            onToggleTranslateToNo = { viewModel.setTvTranslateToNo(it) },
                            onLoadSrtContent = { n, raw -> viewModel.loadSrtContent(n, raw) },
                            onToggleSrtPlay = { viewModel.toggleSrtPlayback() },
                            onNudgeSrtMs = { viewModel.nudgeSrtOffsetMs(it) },
                            onStepSrtCue = { viewModel.stepSrtCue(it) },
                            onSaveTargetIp = { viewModel.saveAndSetTvTargetIp(it) },
                            onToggleSenderActive = { viewModel.toggleTvSenderActive(it) },
                            onSendTestSubtitle = { viewModel.sendTestTvSubtitle(it) }
                        )
                    }

                    AppRoute.FLIC -> {
                        val recentLogs by FlicEventBus.recentLogs.collectAsStateWithLifecycle()
                        FlicHubScreen(
                            mapping = flicMapping,
                            lastEvent = lastFlicEvent,
                            recentLogs = recentLogs,
                            g1Status = g1Status,
                            onSaveMapping = { viewModel.saveFlicMapping(it) },
                            onTestGesture = { viewModel.triggerVirtualFlic(it) },
                            onOpenBleScanner = { viewModel.navigateTo(AppRoute.DEVICES) },
                            onCopiedNotice = { viewModel.showBanner(it) }
                        )
                    }

                    AppRoute.DEVICES -> {
                        val isScanning by viewModel.bleHub.isScanning.collectAsStateWithLifecycle()
                        val bleMsg by viewModel.bleHub.bleStatusMessage.collectAsStateWithLifecycle()
                        val devices by viewModel.bleHub.devices.collectAsStateWithLifecycle()
                        val displays by viewModel.presentationManager.externalDisplays.collectAsStateWithLifecycle()

                        DevicesScreen(
                            isScanning = isScanning,
                            bleStatusMessage = bleMsg,
                            g1Status = g1Status,
                            devices = devices,
                            externalDisplays = displays,
                            hasBlePermissions = viewModel.bleHub.hasBlePermissions(),
                            onStartScan = { viewModel.bleHub.startScan() },
                            onStopScan = { viewModel.bleHub.stopScan() },
                            onAutoConnectBonded = { viewModel.bleHub.autoConnectBondedDevices() },
                            onConnectDevice = { viewModel.connectBleDevice(it) },
                            onDisconnectAll = { viewModel.bleHub.disconnectAll() },
                            onRefreshDisplays = { viewModel.presentationManager.refreshDisplays() }
                        )
                    }

                    AppRoute.SETTINGS -> {
                        SettingsScreen(
                            aiConfig = aiConfig,
                            hudSettings = hudSettings,
                            onSaveAiConfig = { viewModel.saveAiConfig(it) },
                            onSaveHudSettings = { viewModel.saveHudSettings(it) }
                        )
                    }
                }
            }
        }

        // Non-blocking status toast banner
        AnimatedVisibility(
            visible = toastBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp, start = 20.dp, end = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, EmeraldHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = toastBanner.orEmpty(),
                    style = HudMonoStyle,
                    color = CyanHud,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
