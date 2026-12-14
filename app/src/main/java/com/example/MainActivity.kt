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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hardware.EpubAndCalendarHelper
import com.example.hardware.FlicEventBus
import com.example.hardware.NotificationRelayBus
import com.example.hardware.TvSenderBus
import com.example.ui.AppRoute
import com.example.ui.GlassesQuickMenuItem
import com.example.ui.LensLinkViewModel
import com.example.ui.components.FlicControlDock
import com.example.ui.components.LensLinkTopBar
import com.example.ui.screens.AgentWebhookScreen
import com.example.ui.screens.CalendarHudScreen
import com.example.ui.screens.CameraVisionScreen
import com.example.ui.screens.CommandMenuScreen
import com.example.ui.screens.ConversateScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.EpubRssReaderScreen
import com.example.ui.screens.FitnessHudScreen
import com.example.ui.screens.FlicHubScreen
import com.example.ui.screens.G1MicChecklistScreen
import com.example.ui.screens.GlanceDashboardScreen
import com.example.ui.screens.GlassesBrowserScreen
import com.example.ui.screens.GlassesHudScreen
import com.example.ui.screens.LiveCaptionsScreen
import com.example.ui.screens.LiveTranslatorScreen
import com.example.ui.screens.MediaSmartHomeScreen
import com.example.ui.screens.MeetingTranscriberScreen
import com.example.ui.screens.MiniAppsScreen
import com.example.ui.screens.NavigationScreen
import com.example.ui.screens.NoiseMonitorScreen
import com.example.ui.screens.NotificationsMirrorScreen
import com.example.ui.screens.PowerStocksScreen
import com.example.ui.screens.QrTotpScreen
import com.example.ui.screens.RoadAlertsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeedDashboardScreen
import com.example.ui.screens.StepGuideScreen
import com.example.ui.screens.TeleprompterScreen
import com.example.ui.screens.TransitEnturScreen
import com.example.ui.screens.TunerMetronomeScreen
import com.example.ui.screens.TvSubtitlesScreen
import com.example.ui.screens.VoiceAiScreen
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.LensLinkTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted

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
    val glassesMenuIndex by viewModel.glassesMenuIndex.collectAsStateWithLifecycle()
    val activeQuickCategory by viewModel.activeQuickCategory.collectAsStateWithLifecycle()

    val flicHints = viewModel.getFlicHintsForCurrentState(
        route = currentRoute,
        menuOpen = glassesMenuOpen,
        quickCategory = activeQuickCategory,
        mapping = flicMapping
    )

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
                    screenHints = flicHints,
                    lastEvent = lastFlicEvent,
                    isListeningVoice = isListening,
                    onTriggerGesture = { gesture -> viewModel.triggerVirtualFlic(gesture) },
                    onQuickVoiceAi = {
                        if (glassesMenuOpen) {
                            viewModel.closeGlassesMenuCompletely()
                        }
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

                    AppRoute.GLANCE -> {
                        val phoneBat by viewModel.phoneBatteryPct.collectAsStateWithLifecycle()
                        val ticker by viewModel.miniApps.ticker.collectAsStateWithLifecycle()
                        val power by viewModel.powerSnapshot.collectAsStateWithLifecycle()
                        val calEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()
                        val notifs by NotificationRelayBus.notifications.collectAsStateWithLifecycle()
                        val agEvents by viewModel.agentEvents.collectAsStateWithLifecycle()

                        GlanceDashboardScreen(
                            phoneBatteryPct = phoneBat,
                            g1Status = g1Status,
                            ticker = ticker,
                            power = power,
                            nextCalendarEvent = calEvents.firstOrNull(),
                            unreadNotifs = notifs.size,
                            latestAgentEvent = agEvents.firstOrNull(),
                            onRefreshGlance = { viewModel.refreshGlanceDashboard() }
                        )
                    }

                    AppRoute.TRANSIT -> {
                        val transit by viewModel.transitState.collectAsStateWithLifecycle()
                        TransitEnturScreen(
                            transit = transit,
                            onRefreshNearest = { viewModel.refreshEnturTransit(it) }
                        )
                    }

                    AppRoute.NOTIFICATIONS -> {
                        val ctx = LocalContext.current
                        val filterCfg by viewModel.notificationFilter.collectAsStateWithLifecycle()
                        val notifs by NotificationRelayBus.notifications.collectAsStateWithLifecycle()
                        val svcConn by NotificationRelayBus.connected.collectAsStateWithLifecycle()

                        NotificationsMirrorScreen(
                            isServiceEnabled = NotificationRelayBus.isNotificationAccessEnabled(ctx),
                            isServiceConnected = svcConn,
                            filterConfig = filterCfg,
                            notifications = notifs,
                            onUpdateFilter = { viewModel.updateNotificationFilter(it) },
                            onGenerateAiReply = { viewModel.generateNotificationAiReply(it) },
                            onSendReply = { k, r -> viewModel.sendNotificationReply(k, r) },
                            onPushNotifToG1 = { viewModel.pushNotificationToG1(it) },
                            onClearHistory = { viewModel.clearNotificationHistory() }
                        )
                    }

                    AppRoute.CALENDAR -> {
                        val ctx = LocalContext.current
                        val events by viewModel.calendarEvents.collectAsStateWithLifecycle()
                        CalendarHudScreen(
                            hasPermission = EpubAndCalendarHelper.hasCalendarPermission(ctx),
                            events = events,
                            onRefreshCalendar = { viewModel.refreshCalendarEvents(pushToG1 = true) },
                            onPushEventToG1 = { viewModel.pushCalendarEventToG1(it) }
                        )
                    }

                    AppRoute.READER -> {
                        val reader by viewModel.readerState.collectAsStateWithLifecycle()
                        EpubRssReaderScreen(
                            readerState = reader,
                            onLoadBookUri = { uri, name -> viewModel.loadReaderBook(uri, name) },
                            onLoadRssFeed = { viewModel.loadRssFeed(it) },
                            onOpenArticle = { viewModel.openRssArticle(it) },
                            onStepPage = { viewModel.stepReaderPage(it) }
                        )
                    }

                    AppRoute.POWER_STOCKS -> {
                        val power by viewModel.powerSnapshot.collectAsStateWithLifecycle()
                        val quotes by viewModel.stockQuotes.collectAsStateWithLifecycle()
                        val syms by viewModel.stockSymbols.collectAsStateWithLifecycle()
                        val sLoading by viewModel.stocksLoading.collectAsStateWithLifecycle()
                        val sError by viewModel.stocksError.collectAsStateWithLifecycle()

                        PowerStocksScreen(
                            power = power,
                            stocks = quotes,
                            symbols = syms,
                            stocksLoading = sLoading,
                            stocksError = sError,
                            onSelectRegion = { viewModel.selectPowerRegion(it) },
                            onRefreshAll = { viewModel.refreshPowerAndStocks() },
                            onAddStockSymbol = { viewModel.addStockSymbol(it) },
                            onRemoveStockSymbol = { viewModel.removeStockSymbol(it) }
                        )
                    }

                    AppRoute.FITNESS_HUD -> {
                        val fitness by viewModel.audioFitnessEngine.fitness.collectAsStateWithLifecycle()
                        FitnessHudScreen(
                            fitness = fitness,
                            hasActivityPermission = viewModel.audioFitnessEngine.hasActivityPermission(),
                            onToggleSession = { viewModel.toggleFitnessSession() },
                            onRecordLap = { viewModel.recordFitnessLap() },
                            onReset = { viewModel.resetFitnessSession() }
                        )
                    }

                    AppRoute.TUNER_METRONOME -> {
                        val tuner by viewModel.audioFitnessEngine.tuner.collectAsStateWithLifecycle()
                        val met by viewModel.audioFitnessEngine.metronome.collectAsStateWithLifecycle()
                        TunerMetronomeScreen(
                            tuner = tuner,
                            metronome = met,
                            hasMicPermission = viewModel.audioFitnessEngine.hasMicPermission(),
                            onToggleTuner = { viewModel.toggleGuitarTuner() },
                            onToggleMetronome = { viewModel.toggleMetronome(it) },
                            onSetBpm = { viewModel.setMetronomeBpm(it) },
                            onSetBeatsPerBar = { viewModel.setMetronomeBeatsPerBar(it) }
                        )
                    }

                    AppRoute.NOISE_MONITOR -> {
                        val noise by viewModel.audioFitnessEngine.noise.collectAsStateWithLifecycle()
                        NoiseMonitorScreen(
                            noise = noise,
                            hasMicPermission = viewModel.audioFitnessEngine.hasMicPermission(),
                            onToggleMonitor = { viewModel.toggleNoiseMonitor() },
                            onSetThreshold = { viewModel.setNoiseThreshold(it) }
                        )
                    }

                    AppRoute.QR_TOTP -> {
                        val accounts by viewModel.totpAccounts.collectAsStateWithLifecycle()
                        val selIdx by viewModel.selectedTotpIndex.collectAsStateWithLifecycle()
                        val lastQr by viewModel.lastScannedQr.collectAsStateWithLifecycle()
                        QrTotpScreen(
                            accounts = accounts,
                            selectedAccountIndex = selIdx,
                            lastScannedQr = lastQr,
                            onSelectAccount = { viewModel.selectTotpAccount(it) },
                            onQrScanned = { viewModel.handleQrScanned(it) },
                            onAddManualTotp = { i, s -> viewModel.addManualTotp(i, s) },
                            onDeleteAccount = { viewModel.deleteTotpAccount(it) }
                        )
                    }

                    AppRoute.AGENT_HUB -> {
                        val serverState by viewModel.tvSubtitleHub.serverState.collectAsStateWithLifecycle()
                        val agEvents by viewModel.agentEvents.collectAsStateWithLifecycle()
                        AgentWebhookScreen(
                            serverState = serverState,
                            events = agEvents,
                            onToggleServer = { viewModel.toggleTvWifiServer() },
                            onSendTestWebhook = { viewModel.sendTestAgentWebhook() },
                            onCopiedNotice = { viewModel.showBanner(it) }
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

                    AppRoute.ROAD_ALERTS -> {
                        val radar by viewModel.roadRadarState.collectAsStateWithLifecycle()
                        val dxCfg by viewModel.datexConfig.collectAsStateWithLifecycle()
                        val navState by viewModel.navigationManager.state.collectAsStateWithLifecycle()
                        RoadAlertsScreen(
                            radarState = radar,
                            datexConfig = dxCfg,
                            speedKmh = navState.speedKmh.toInt(),
                            hasLocationPermission = viewModel.navigationManager.hasLocationPermission(),
                            onStartSensors = { viewModel.navigationManager.startSensorsAndGps() },
                            onToggleRadar = { viewModel.toggleRoadRadar() },
                            onRefreshNow = { viewModel.refreshRoadAlerts(pushWarningToG1 = true) },
                            onPushAlertToG1 = { viewModel.pushRoadAlertToG1(it) },
                            onSaveDatexConfig = { u, p -> viewModel.saveDatexConfig(u, p) }
                        )
                    }

                    AppRoute.NAVIGATION -> {
                        val navState by viewModel.navigationManager.state.collectAsStateWithLifecycle()
                        val radar by viewModel.roadRadarState.collectAsStateWithLifecycle()
                        NavigationScreen(
                            navState = navState,
                            radarState = radar,
                            hasLocationPermission = viewModel.navigationManager.hasLocationPermission(),
                            useG1BmpGraphics = hudSettings.useG1BmpGraphics,
                            onToggleG1BmpGraphics = { enabled ->
                                viewModel.saveHudSettings(hudSettings.copy(useG1BmpGraphics = enabled))
                            },
                            onStartSensors = { viewModel.navigationManager.startSensorsAndGps() },
                            onSearchRoute = { q, mode -> viewModel.searchRoute(q, mode) },
                            onSelectTravelMode = { viewModel.navigationManager.setTravelMode(it) },
                            onStepBack = { viewModel.stepNavigation(-1) },
                            onStepForward = { viewModel.stepNavigation(1) },
                            onToggleRadar = { viewModel.toggleRoadRadar() },
                            onRefreshRadar = { viewModel.refreshRoadAlerts(pushWarningToG1 = false) },
                            onOpenFullRadar = { viewModel.navigateTo(AppRoute.ROAD_ALERTS) }
                        )
                    }

                    AppRoute.BIKE_CAR_HUD -> {
                        val navState by viewModel.navigationManager.state.collectAsStateWithLifecycle()
                        val ticker by viewModel.miniApps.ticker.collectAsStateWithLifecycle()
                        val radar by viewModel.roadRadarState.collectAsStateWithLifecycle()
                        SpeedDashboardScreen(
                            navState = navState,
                            radarState = radar,
                            hasLocationPermission = viewModel.navigationManager.hasLocationPermission(),
                            outsideTemp = ticker.tempCelsius,
                            onStartSensors = { viewModel.navigationManager.startSensorsAndGps() },
                            onResetTrip = { viewModel.resetTripStats() },
                            onPushDashToGlasses = { viewModel.syncSpeedDashboardToGlasses() },
                            onToggleRadar = { viewModel.toggleRoadRadar() },
                            onRefreshRadar = { viewModel.refreshRoadAlerts(pushWarningToG1 = false) },
                            onOpenFullRadar = { viewModel.navigateTo(AppRoute.ROAD_ALERTS) }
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
                        val insights by viewModel.ambientInsights.collectAsStateWithLifecycle()
                        val activeCue by viewModel.activeConversateCue.collectAsStateWithLifecycle()
                        val entries by viewModel.conversateEntries.collectAsStateWithLifecycle()
                        val summary by viewModel.conversateSummary.collectAsStateWithLifecycle()
                        val thinking by viewModel.ambientThinking.collectAsStateWithLifecycle()
                        val summarizing by viewModel.conversateSummarizing.collectAsStateWithLifecycle()
                        val elapsedSec by viewModel.conversateElapsedSec.collectAsStateWithLifecycle()
                        val savedSessions by viewModel.conversateSessions.collectAsStateWithLifecycle()

                        ConversateScreen(
                            ambientConfig = ambientCfg,
                            aiConfig = aiConfig,
                            isListening = isListening,
                            partialText = partialVoiceText,
                            elapsedSeconds = elapsedSec,
                            transcriptEntries = entries,
                            insights = insights,
                            activeCue = activeCue,
                            summary = summary,
                            isThinking = thinking,
                            isSummarizing = summarizing,
                            savedSessions = savedSessions,
                            onToggleEnabled = { viewModel.toggleAmbientEnabled() },
                            onUpdateConfig = { viewModel.updateAmbientConfig(it) },
                            onRequestSuggestionNow = { viewModel.requestAmbientSuggestionNow() },
                            onAskDirectQuestion = { viewModel.askAmbientDirectQuestion(it) },
                            onToggleStarEntry = { viewModel.toggleConversateEntryStar(it) },
                            onGenerateSummaryNow = { viewModel.generateConversateSummaryNow(saveSession = true) },
                            onNewSession = { viewModel.startNewConversateSession() },
                            onLoadSession = { viewModel.loadSavedConversateSession(it) },
                            onDeleteSession = { viewModel.deleteSavedConversateSession(it) },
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
                        val chessState by ma.chessState.collectAsStateWithLifecycle()
                        val chessSel by ma.chessSelectedSquare.collectAsStateWithLifecycle()
                        val flappyY by ma.flappyBirdY.collectAsStateWithLifecycle()
                        val flappyPipeX by ma.flappyPipeX.collectAsStateWithLifecycle()
                        val flappyGapY by ma.flappyGapY.collectAsStateWithLifecycle()
                        val flappyScore by ma.flappyScore.collectAsStateWithLifecycle()
                        val flappyOver by ma.flappyGameOver.collectAsStateWithLifecycle()
                        val flappyRun by ma.flappyRunning.collectAsStateWithLifecycle()
                        val fastBle by ma.fastBleGameMode.collectAsStateWithLifecycle()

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
                            chessState = chessState,
                            chessSelectedSquare = chessSel,
                            flappyBirdY = flappyY,
                            flappyPipeX = flappyPipeX,
                            flappyGapY = flappyGapY,
                            flappyScore = flappyScore,
                            flappyGameOver = flappyOver,
                            flappyRunning = flappyRun,
                            fastBleGameMode = fastBle,
                            onToggleFastBleGameMode = { ma.toggleFastBleGameMode() },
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
                            onGenerateRiddle = { ma.generateRiddleOrStory(it) },
                            onChessTapSquare = { r, c -> ma.tapChessSquare(r, c) },
                            onChessMoveText = { ma.submitChessMoveText(it) },
                            onChessSpeakMove = { ma.speakChessMove() },
                            onChessReset = { ma.resetChessGame() },
                            onFlappyFlapOrRestart = { ma.flappyFlapOrRestart() },
                            onFlappyTogglePause = { ma.toggleFlappyPause() }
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
                            onClearG1 = { viewModel.bleHub.clearG1Display() },
                            onSetG1Brightness = { viewModel.bleHub.setG1Brightness(it) },
                            onSetG1SilentMode = { viewModel.bleHub.setG1SilentMode(it) },
                            onSetG1HeadUp = { enabled, angle -> viewModel.bleHub.setG1HeadUp(enabled, angle) },
                            onRefreshG1Battery = { viewModel.bleHub.queryG1Battery() }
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

                // Organized 2-level Flic Quick Menu Overlay (synced with Even G1 display)
                AnimatedVisibility(
                    visible = glassesMenuOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    FlicQuickMenuOverlay(
                        title = viewModel.currentQuickMenuTitle(),
                        items = viewModel.currentQuickMenuItems(),
                        selectedIndex = glassesMenuIndex,
                        hasActiveCategory = activeQuickCategory != null,
                        onSelectIndex = { viewModel.selectQuickMenuIndex(it) },
                        onDismissOrBack = { viewModel.toggleGlassesMenu() },
                        onCloseAll = { viewModel.closeGlassesMenuCompletely() }
                    )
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

@Composable
private fun FlicQuickMenuOverlay(
    title: String,
    items: List<GlassesQuickMenuItem>,
    selectedIndex: Int,
    hasActiveCategory: Boolean,
    onSelectIndex: (Int) -> Unit,
    onDismissOrBack: () -> Unit,
    onCloseAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismissOrBack)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.5.dp, CyanHud.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("flic_quick_menu_overlay")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.RadioButtonChecked,
                            contentDescription = "Flic Hurtigmeny",
                            tint = CyanHud,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanHud,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasActiveCategory) {
                                    "1x: Neste • 2x: Åpne • Hold: Tilbake til kategorier"
                                } else {
                                    "1x: Neste • 2x: Åpne • Hold: Lukk meny"
                                },
                                style = HudMonoStyle,
                                color = SlateMuted
                            )
                        }
                    }
                    IconButton(
                        onClick = onCloseAll,
                        modifier = Modifier.testTag("flic_quick_menu_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Lukk hurtigmeny",
                            tint = SlateMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    itemsIndexed(items) { idx, item ->
                        val isSelected = idx == selectedIndex
                        val isCategory = item.categoryId != null && item.categoryId != "ROOT"
                        val accent = when {
                            item.categoryId == "ROOT" -> AmberHud
                            isCategory -> CyanHud
                            else -> EmeraldHud
                        }
                        Surface(
                            onClick = { onSelectIndex(idx) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accent.copy(alpha = 0.22f) else ObsidianCard,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else HudBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_menu_item_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    if (isCategory) {
                                        Icon(
                                            imageVector = Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = if (isSelected) "▶ ${item.title}" else item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCategory || isSelected) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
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
