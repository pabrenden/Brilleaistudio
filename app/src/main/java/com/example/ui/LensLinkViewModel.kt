package com.example.ui

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiConfig
import com.example.data.AiRepository
import com.example.data.AiResult
import com.example.data.AmbientConfig
import com.example.data.AmbientInsight
import com.example.data.AppPreferences
import com.example.data.BrowserBookmark
import com.example.data.CameraVisionMode
import com.example.data.ChatMessage
import com.example.data.DetectedFaceInfo
import com.example.data.DiscoveredDevice
import com.example.data.FlicAction
import com.example.data.FlicGesture
import com.example.data.FlicMapping
import com.example.data.G1ChecklistItem
import com.example.data.HudContentMode
import com.example.data.HudSettings
import com.example.data.MeetingSegment
import com.example.data.SavedFaceProfile
import com.example.data.SmartByoAiRepository
import com.example.data.SmartHomeConfig
import com.example.data.SmartHomeScene
import com.example.data.SrtCue
import com.example.data.StepGuide
import com.example.data.TeleprompterScript
import com.example.data.TranslationEntry
import com.example.data.TranslatorLanguage
import com.example.data.TravelMode
import com.example.data.TvSubtitleLine
import com.example.data.TvSubtitleMode
import com.example.hardware.BleDeviceHub
import com.example.hardware.EvenG1Graphics
import com.example.hardware.FlicBridge
import com.example.hardware.GlassesPresentationManager
import com.example.hardware.HudProjectionPayload
import com.example.hardware.MediaSmartHomeController
import com.example.hardware.NavigationManager
import com.example.hardware.SrtParser
import com.example.hardware.TvSenderBus
import com.example.hardware.TvSubtitleNetworkHub
import com.example.hardware.VoiceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppRoute(val route: String, val title: String, val subtitle: String) {
    MENU("menu", "Kommandosenter", "Flic-styrt hovedmeny"),
    CAMERA_VISION("camera", "Kamera-Syn & AI", "Se omgivelser, les tekst & ansikt i briller"),
    NAVIGATION("navigation", "Brille-Kart & Veiviser", "Grafiske piler i brillene + Vektorkart"),
    BIKE_CAR_HUD("speedhud", "Bil / Sykkel HUD", "Live GPS-fart, tripp, kompass & vær i briller"),
    TRANSLATOR("translator", "Live Oversetter", "Sanntids tale-oversettelse i brilleglasset"),
    STEP_GUIDE("stepguide", "Steg-Assistent", "Håndfri oppskrift & mekke-guide med timer"),
    MEDIA_HOME("mediahome", "Media & Smart-Hjem", "Spotify/volum og Home Assistant fra brillene"),
    G1_MIC("g1mic", "G1-Mikrofon & Liste", "G1 LC3-mikrofon (0x0E) & AI-sjekkliste"),
    AMBIENT_AI("ambient", "Alltid-på AI Co-Pilot", "Lytter, gir forslag og svarer med Claude"),
    MEETING("meeting", "Møtetranskribering", "Live referat, bokmerker og AI-sammendrag"),
    MINI_APPS("miniapps", "Brille-Apper (G1/G2)", "Spill, timer, språkkort, vær & krypto"),
    BROWSER("browser", "Brille-Nettleser", "Vis nettsider rett i brillene"),
    AI("ai", "Tale-AI", "Snakk med Claude, ChatGPT eller egen AI"),
    HUD("hud", "Brille-HUD", "Sanntidsspeil og bølgeleder-visning"),
    TELEPROMPTER("teleprompter", "Teleprompter", "Håndfri teksting styrt av Flic"),
    CAPTIONS("captions", "Live Teksting", "Sanntids tale-til-tekst i brillene"),
    TV_SUBTITLES("tvsubtitles", "TV-Undertekst", "Android TV, TV-lyd og SRT rett i brillene"),
    FLIC("flic", "Flic-Kontroller", "Send Intent-oppsett og programmer 1x/2x/Hold"),
    DEVICES("devices", "Briller & BLE", "Even G1, bakgrunnssikret BLE og skjerm"),
    SETTINGS("settings", "AI & HUD Oppsett", "Legg inn Claude/ChatGPT-nøkkel og G1-grafikk")
}

sealed interface BrowserCommand {
    data class LoadUrl(val url: String) : BrowserCommand
    data object ScrollDown : BrowserCommand
    data object ScrollUp : BrowserCommand
    data object GoBack : BrowserCommand
    data object Reload : BrowserCommand
    data object ExtractTextForSummary : BrowserCommand
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Thinking : AiUiState
    data class Error(val message: String) : AiUiState
}

class LensLinkViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = AppPreferences(application)
    private val aiRepository: AiRepository = SmartByoAiRepository()
    val voiceEngine = VoiceEngine(application)
    val bleHub = BleDeviceHub(application)
    val flicBridge = FlicBridge(application)
    val presentationManager = GlassesPresentationManager(application)
    val navigationManager = NavigationManager(application)
    val mediaController = MediaSmartHomeController(application)
    val tvSubtitleHub = TvSubtitleNetworkHub(application)

    val aiConfig: StateFlow<AiConfig> = prefs.aiConfigFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AiConfig()
    )
    private val _ambientConfig = MutableStateFlow(AmbientConfig())
    val ambientConfig: StateFlow<AmbientConfig> = _ambientConfig.asStateFlow()

    val flicMapping: StateFlow<FlicMapping> = prefs.flicMappingFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), FlicMapping()
    )
    val hudSettings: StateFlow<HudSettings> = prefs.hudSettingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), HudSettings()
    )
    val bookmarks: StateFlow<List<BrowserBookmark>> = prefs.bookmarksFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences.defaultBookmarks()
    )
    val scripts: StateFlow<List<TeleprompterScript>> = prefs.scriptsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences.defaultScripts()
    )
    val smartHomeConfig: StateFlow<SmartHomeConfig> = prefs.smartHomeConfigFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), SmartHomeConfig()
    )
    val g1Checklist: StateFlow<List<G1ChecklistItem>> = prefs.g1ChecklistFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val tvTargetIp: StateFlow<String> = prefs.tvTargetIpFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    private val _currentRoute = MutableStateFlow(AppRoute.MENU)
    val currentRoute: StateFlow<AppRoute> = _currentRoute.asStateFlow()

    private val _focusedMenuIndex = MutableStateFlow(0)
    val focusedMenuIndex: StateFlow<Int> = _focusedMenuIndex.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isUser = false,
                text = "Velkommen til LensLink! Trykk på mikrofonen eller hold Flic-knappen for å snakke med Claude eller ChatGPT.",
                providerLabel = "LensLink System",
                isDemo = false
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    // Browser
    private val _currentUrl = MutableStateFlow("https://www.nrk.no")
    val currentUrl: StateFlow<String> = _currentUrl.asStateFlow()

    private val _currentPageTitle = MutableStateFlow("NRK Nyheter")
    val currentPageTitle: StateFlow<String> = _currentPageTitle.asStateFlow()

    private val _browserReaderPages = MutableStateFlow<List<String>>(
        listOf("Åpne en nettside for å speile tekst til Even G1 og Brille-HUD.")
    )
    val browserReaderPages: StateFlow<List<String>> = _browserReaderPages.asStateFlow()

    private val _browserReaderPageIndex = MutableStateFlow(0)
    val browserReaderPageIndex: StateFlow<Int> = _browserReaderPageIndex.asStateFlow()

    private val _browserSummary = MutableStateFlow<String?>(null)
    val browserSummary: StateFlow<String?> = _browserSummary.asStateFlow()

    private val _browserCommands = MutableSharedFlow<BrowserCommand>(extraBufferCapacity = 8)
    val browserCommands: SharedFlow<BrowserCommand> = _browserCommands.asSharedFlow()

    // Teleprompter
    private val _selectedScriptIndex = MutableStateFlow(0)
    val selectedScriptIndex: StateFlow<Int> = _selectedScriptIndex.asStateFlow()

    private val _teleprompterPlaying = MutableStateFlow(false)
    val teleprompterPlaying: StateFlow<Boolean> = _teleprompterPlaying.asStateFlow()

    private val _teleprompterChunkIndex = MutableStateFlow(0)
    val teleprompterChunkIndex: StateFlow<Int> = _teleprompterChunkIndex.asStateFlow()

    // Live Captions
    private val _captionHistory = MutableStateFlow<List<String>>(emptyList())
    val captionHistory: StateFlow<List<String>> = _captionHistory.asStateFlow()

    private val _captionActive = MutableStateFlow(false)
    val captionActive: StateFlow<Boolean> = _captionActive.asStateFlow()

    // Meeting Transcriber
    private val _meetingRecording = MutableStateFlow(false)
    val meetingRecording: StateFlow<Boolean> = _meetingRecording.asStateFlow()

    private val _meetingSegments = MutableStateFlow<List<MeetingSegment>>(emptyList())
    val meetingSegments: StateFlow<List<MeetingSegment>> = _meetingSegments.asStateFlow()

    private val _meetingSummary = MutableStateFlow<String?>(null)
    val meetingSummary: StateFlow<String?> = _meetingSummary.asStateFlow()

    private val _meetingSummarizing = MutableStateFlow(false)
    val meetingSummarizing: StateFlow<Boolean> = _meetingSummarizing.asStateFlow()

    // Proactive Ambient AI Co-Pilot
    private val _ambientTranscriptBuffer = MutableStateFlow<List<String>>(emptyList())
    val ambientTranscriptBuffer: StateFlow<List<String>> = _ambientTranscriptBuffer.asStateFlow()

    private val _ambientInsights = MutableStateFlow<List<AmbientInsight>>(emptyList())
    val ambientInsights: StateFlow<List<AmbientInsight>> = _ambientInsights.asStateFlow()

    private val _ambientThinking = MutableStateFlow(false)
    val ambientThinking: StateFlow<Boolean> = _ambientThinking.asStateFlow()

    private var lastAmbientSuggestionTimeMs = 0L
    private var lastAnalyzedBufferSize = 0

    // Pinned HUD Note
    private val _pinnedHudNote = MutableStateFlow("Alt klart • Flic 1x: Neste • 2x: Velg • Hold: Tale-AI")
    val pinnedHudNote: StateFlow<String> = _pinnedHudNote.asStateFlow()

    private val _hudProjection = MutableStateFlow(HudProjectionPayload())
    val hudProjection: StateFlow<HudProjectionPayload> = _hudProjection.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private val _glassesMenuOpen = MutableStateFlow(false)
    val glassesMenuOpen: StateFlow<Boolean> = _glassesMenuOpen.asStateFlow()

    private val _glassesMenuIndex = MutableStateFlow(0)
    val glassesMenuIndex: StateFlow<Int> = _glassesMenuIndex.asStateFlow()

    // Camera Vision
    val savedFaceProfiles: StateFlow<List<SavedFaceProfile>> = prefs.faceProfilesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    private val _cameraMode = MutableStateFlow(CameraVisionMode.AI_VISION)
    val cameraMode: StateFlow<CameraVisionMode> = _cameraMode.asStateFlow()

    private val _cameraResultText = MutableStateFlow("Klar for Kamera-Syn. Trykk «Se & Svar i Briller» eller bruk Flic 1x.")
    val cameraResultText: StateFlow<String> = _cameraResultText.asStateFlow()

    private val _cameraAnalyzing = MutableStateFlow(false)
    val cameraAnalyzing: StateFlow<Boolean> = _cameraAnalyzing.asStateFlow()

    private val _cameraOcrText = MutableStateFlow("")
    val cameraOcrText: StateFlow<String> = _cameraOcrText.asStateFlow()

    private val _cameraFaces = MutableStateFlow<List<DetectedFaceInfo>>(emptyList())
    val cameraFaces: StateFlow<List<DetectedFaceInfo>> = _cameraFaces.asStateFlow()

    private val _cameraCaptureSignal = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val cameraCaptureSignal: SharedFlow<String> = _cameraCaptureSignal.asSharedFlow()

    private var lastPushedFaceName: String? = null
    private var lastPushedFaceMs = 0L

    // Live Translator
    private val _translatorSourceLang = MutableStateFlow(TranslatorLanguage.ENGLISH)
    val translatorSourceLang: StateFlow<TranslatorLanguage> = _translatorSourceLang.asStateFlow()

    private val _translatorTargetLang = MutableStateFlow(TranslatorLanguage.NORWEGIAN)
    val translatorTargetLang: StateFlow<TranslatorLanguage> = _translatorTargetLang.asStateFlow()

    private val _translatorListening = MutableStateFlow(false)
    val translatorListening: StateFlow<Boolean> = _translatorListening.asStateFlow()

    private val _translatorTranslating = MutableStateFlow(false)
    val translatorTranslating: StateFlow<Boolean> = _translatorTranslating.asStateFlow()

    private val _translatorSpeak = MutableStateFlow(false)
    val translatorSpeak: StateFlow<Boolean> = _translatorSpeak.asStateFlow()

    private val _translationEntries = MutableStateFlow<List<TranslationEntry>>(emptyList())
    val translationEntries: StateFlow<List<TranslationEntry>> = _translationEntries.asStateFlow()

    // Step-by-Step Guide
    private val _stepGuide = MutableStateFlow(StepGuide())
    val stepGuide: StateFlow<StepGuide> = _stepGuide.asStateFlow()

    private val _stepGuideIndex = MutableStateFlow(0)
    val stepGuideIndex: StateFlow<Int> = _stepGuideIndex.asStateFlow()

    private val _stepTimerSecondsLeft = MutableStateFlow(0)
    val stepTimerSecondsLeft: StateFlow<Int> = _stepTimerSecondsLeft.asStateFlow()

    private val _stepGuideLoading = MutableStateFlow(false)
    val stepGuideLoading: StateFlow<Boolean> = _stepGuideLoading.asStateFlow()

    private var stepTimerJob: Job? = null

    // Media & Smart Home
    private val _selectedSceneIndex = MutableStateFlow(0)
    val selectedSceneIndex: StateFlow<Int> = _selectedSceneIndex.asStateFlow()

    // G1 Mic & Checklist
    private val _checklistGenerating = MutableStateFlow(false)
    val checklistGenerating: StateFlow<Boolean> = _checklistGenerating.asStateFlow()

    // TV Subtitles
    private val _tvMode = MutableStateFlow(
        if (tvSubtitleHub.isRunningOnAndroidTv()) TvSubtitleMode.ANDROID_TV_SENDER
        else TvSubtitleMode.PHONE_RECEIVER
    )
    val tvMode: StateFlow<TvSubtitleMode> = _tvMode.asStateFlow()

    private val _tvAudioListening = MutableStateFlow(false)
    val tvAudioListening: StateFlow<Boolean> = _tvAudioListening.asStateFlow()

    private val _tvAudioSourceLang = MutableStateFlow(TranslatorLanguage.ENGLISH)
    val tvAudioSourceLang: StateFlow<TranslatorLanguage> = _tvAudioSourceLang.asStateFlow()

    private val _tvTranslateToNo = MutableStateFlow(true)
    val tvTranslateToNo: StateFlow<Boolean> = _tvTranslateToNo.asStateFlow()

    private val _tvCurrentMainText = MutableStateFlow("Venter på TV-undertekst…")
    val tvCurrentMainText: StateFlow<String> = _tvCurrentMainText.asStateFlow()

    private val _tvCurrentOrigText = MutableStateFlow<String?>(null)
    val tvCurrentOrigText: StateFlow<String?> = _tvCurrentOrigText.asStateFlow()

    private val _tvCurrentSourceBadge = MutableStateFlow("KLAR")
    val tvCurrentSourceBadge: StateFlow<String> = _tvCurrentSourceBadge.asStateFlow()

    private val _tvHistory = MutableStateFlow<List<TvSubtitleLine>>(emptyList())
    val tvHistory: StateFlow<List<TvSubtitleLine>> = _tvHistory.asStateFlow()

    private val _srtFileName = MutableStateFlow("")
    val srtFileName: StateFlow<String> = _srtFileName.asStateFlow()

    private val _srtCues = MutableStateFlow<List<SrtCue>>(emptyList())
    val srtCues: StateFlow<List<SrtCue>> = _srtCues.asStateFlow()

    private val _srtPlaying = MutableStateFlow(false)
    val srtPlaying: StateFlow<Boolean> = _srtPlaying.asStateFlow()

    private val _srtPositionMs = MutableStateFlow(0L)
    val srtPositionMs: StateFlow<Long> = _srtPositionMs.asStateFlow()

    private val _srtCurrentCueIdx = MutableStateFlow(0)
    val srtCurrentCueIdx: StateFlow<Int> = _srtCurrentCueIdx.asStateFlow()

    private var srtJob: Job? = null

    val glassesMenuItems = listOf(
        AppRoute.TV_SUBTITLES to "TV-Undertekst",
        AppRoute.CAMERA_VISION to "Kamera-Syn & AI",
        AppRoute.NAVIGATION to "Veiviser & Piler",
        AppRoute.BIKE_CAR_HUD to "Bil / Sykkel HUD",
        AppRoute.TRANSLATOR to "Live Oversetter",
        AppRoute.STEP_GUIDE to "Steg-Assistent",
        AppRoute.MEDIA_HOME to "Media & Smart-Hjem",
        AppRoute.G1_MIC to "G1-Mic & Liste",
        AppRoute.AI to "Tale-AI (Claude)",
        AppRoute.AMBIENT_AI to "Alltid-på Co-Pilot",
        AppRoute.MEETING to "Møtereferat",
        AppRoute.MINI_APPS to "Brille-Apper (G1/G2)",
        AppRoute.BROWSER to "Brille-Nettleser",
        AppRoute.TELEPROMPTER to "Teleprompter",
        AppRoute.CAPTIONS to "Live Teksting"
    )

    val miniApps = MiniAppsController(
        scope = viewModelScope,
        bleHub = bleHub,
        voiceEngine = voiceEngine,
        aiRepository = aiRepository,
        navigationManager = navigationManager,
        getAiConfig = { aiConfig.value },
        getHudSettings = { hudSettings.value },
        onPushHud = ::pushHudPayload
    )

    private var teleprompterJob: Job? = null
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val secFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    val menuDestinations = listOf(
        AppRoute.TV_SUBTITLES,
        AppRoute.CAMERA_VISION,
        AppRoute.NAVIGATION,
        AppRoute.BIKE_CAR_HUD,
        AppRoute.TRANSLATOR,
        AppRoute.STEP_GUIDE,
        AppRoute.MEDIA_HOME,
        AppRoute.G1_MIC,
        AppRoute.AMBIENT_AI,
        AppRoute.MEETING,
        AppRoute.MINI_APPS,
        AppRoute.BROWSER,
        AppRoute.AI,
        AppRoute.HUD,
        AppRoute.TELEPROMPTER,
        AppRoute.CAPTIONS,
        AppRoute.FLIC,
        AppRoute.DEVICES,
        AppRoute.SETTINGS
    )

    init {
        flicBridge.registerBroadcastReceiver()
        presentationManager.startMonitoring()
        if (bleHub.hasBlePermissions() && bleHub.isBluetoothEnabled()) {
            bleHub.autoConnectBondedDevices()
        }

        viewModelScope.launch {
            prefs.ambientConfigFlow.collect { saved ->
                _ambientConfig.value = saved.copy(enabled = _ambientConfig.value.enabled)
            }
        }

        viewModelScope.launch {
            bleHub.flicBleEvents.collect { gesture ->
                flicBridge.emitGesture(gesture, source = "Flic BLE GATT")
            }
        }

        viewModelScope.launch {
            bleHub.g1TouchEvents.collect { (isLeft, subByte) ->
                if (!hudSettings.value.g1TouchNavigation) return@collect
                val code = subByte.toInt() and 0xFF
                when (code) {
                    0x00 -> toggleGlassesMenu()
                    0x01 -> {
                        if (_glassesMenuOpen.value) {
                            if (isLeft) moveGlassesMenu(1) else selectGlassesMenuItem()
                        } else {
                            handleCycleNext()
                        }
                    }
                    0x17 -> toggleVoiceAiListening()
                }
            }
        }

        viewModelScope.launch {
            flicBridge.gestures.collect { gesture ->
                executeFlicGesture(gesture)
            }
        }

        viewModelScope.launch {
            navigationManager.state
                .map { it.currentStepIndex to it.isNavigating }
                .distinctUntilChanged()
                .collect { (_, navigating) ->
                    if (navigating && _currentRoute.value == AppRoute.NAVIGATION) {
                        syncNavigationToGlasses()
                    }
                }
        }

        viewModelScope.launch {
            navigationManager.state
                .map {
                    Triple(
                        it.speedKmh.toInt(),
                        (it.tripDistanceMeters / 25f).toInt(),
                        it.headingDegrees.toInt() / 12
                    )
                }
                .distinctUntilChanged()
                .collect {
                    if (_currentRoute.value == AppRoute.BIKE_CAR_HUD) {
                        syncSpeedDashboardToGlasses()
                    }
                }
        }

        viewModelScope.launch {
            combine(_hudProjection, hudSettings) { payload, settings -> payload to settings }
                .collect { (payload, settings) ->
                    presentationManager.updateProjection(payload, settings)
                }
        }

        viewModelScope.launch {
            prefs.tvTargetIpFlow.collect { ip ->
                if (ip.isNotBlank()) TvSenderBus.setTargetIpOrUrl(ip)
            }
        }

        viewModelScope.launch {
            tvSubtitleHub.incomingSubtitles.collect { (text, source) ->
                onIncomingWifiSubtitle(text, source)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                refreshHudStatusClock()
                delay(15_000L)
            }
        }
    }

    fun navigateTo(route: AppRoute) {
        _glassesMenuOpen.value = false
        _currentRoute.value = route
        when (route) {
            AppRoute.CAMERA_VISION -> pushHudPayload(
                HudContentMode.CAMERA_VISION,
                "Kamera-Syn • ${_cameraMode.value.label}",
                _cameraResultText.value
            )
            AppRoute.NAVIGATION -> syncNavigationToGlasses()
            AppRoute.BIKE_CAR_HUD -> {
                navigationManager.startSensorsAndGps()
                syncSpeedDashboardToGlasses()
            }
            AppRoute.TRANSLATOR -> syncTranslatorToHud()
            AppRoute.STEP_GUIDE -> syncStepGuideToHud()
            AppRoute.MEDIA_HOME -> {
                mediaController.refreshAudioState()
                syncMediaHomeToHud()
            }
            AppRoute.G1_MIC -> syncChecklistToHud()
            AppRoute.AMBIENT_AI -> {
                val latest = _ambientInsights.value.lastOrNull()?.text
                    ?: "Alltid-på Co-Pilot klar (${_ambientConfig.value.profile.label})."
                pushHudPayload(HudContentMode.AMBIENT_COPILOT, "Co-Pilot • ${_ambientConfig.value.profile.label}", latest)
            }
            AppRoute.MEETING -> {
                val latest = _meetingSegments.value.lastOrNull()?.text
                    ?: "Møtetranskribering klar."
                pushHudPayload(HudContentMode.MEETING, "Møtetranskribering", latest)
            }
            AppRoute.MINI_APPS -> miniApps.selectApp(miniApps.activeApp.value)
            AppRoute.BROWSER -> pushHudPayload(
                mode = HudContentMode.BROWSER,
                title = _currentPageTitle.value,
                body = _browserReaderPages.value.getOrElse(_browserReaderPageIndex.value) { "" }
            )
            AppRoute.AI -> {
                val lastAi = _messages.value.lastOrNull { !it.isUser }?.text.orEmpty()
                pushHudPayload(HudContentMode.AI_RESPONSE, "Tale-AI (${aiConfig.value.provider.displayName})", lastAi)
            }
            AppRoute.TELEPROMPTER -> syncTeleprompterToHud()
            AppRoute.CAPTIONS -> pushHudPayload(
                HudContentMode.LIVE_CAPTIONS,
                "Live Teksting",
                _captionHistory.value.lastOrNull() ?: "Trykk start eller Flic 2x for direkteteksting…"
            )
            AppRoute.TV_SUBTITLES -> {
                if (_tvMode.value == TvSubtitleMode.ANDROID_TV_SENDER) {
                    tvSubtitleHub.startDiscoveringPhones()
                }
                syncTvSubtitleToHud()
            }
            AppRoute.MENU, AppRoute.HUD -> pushHudPayload(
                HudContentMode.DASHBOARD,
                "LensLink HUD",
                _pinnedHudNote.value
            )
            else -> Unit
        }
    }

    fun toggleGlassesMenu() {
        val next = !_glassesMenuOpen.value
        _glassesMenuOpen.value = next
        if (next) {
            renderGlassesMenu()
            showBanner("Brille-Meny åpnet i HUD")
        } else {
            navigateTo(_currentRoute.value)
            showBanner("Brille-Meny lukket")
        }
    }

    fun moveGlassesMenu(delta: Int) {
        val nextIdx = (_glassesMenuIndex.value + delta + glassesMenuItems.size) % glassesMenuItems.size
        _glassesMenuIndex.value = nextIdx
        renderGlassesMenu()
    }

    fun selectGlassesMenuItem() {
        val (targetRoute, label) = glassesMenuItems.getOrElse(_glassesMenuIndex.value) {
            AppRoute.NAVIGATION to "Veiviser"
        }
        _glassesMenuOpen.value = false
        navigateTo(targetRoute)
        showBanner("Åpnet $label fra brillene")
    }

    private fun renderGlassesMenu() {
        val idx = _glassesMenuIndex.value
        val labels = glassesMenuItems.map { it.second }
        val hudLines = labels.mapIndexed { i, title ->
            if (i == idx) "▶ $title" else "  $title"
        }.joinToString("\n")
        pushHudPayload(HudContentMode.DASHBOARD, "BRILLE-MENY (1x Flytt • 2x Åpne)", hudLines)

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderGlassesMenuBmp(labels, idx)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            val windowStart = (idx - 1).coerceIn(0, (labels.size - 3).coerceAtLeast(0))
            val slice = labels.drop(windowStart).take(3).mapIndexed { off, name ->
                val actual = windowStart + off
                if (actual == idx) "▶ $name" else "  $name"
            }.joinToString("\n")
            bleHub.sendHudTextToG1("MENY:\n$slice")
        }
    }

    fun navigateBackToMenu(): Boolean {
        return if (_currentRoute.value != AppRoute.MENU) {
            _currentRoute.value = AppRoute.MENU
            true
        } else {
            false
        }
    }

    fun dispatchHardwareKeyEvent(event: KeyEvent): Boolean {
        return flicBridge.handleKeyEvent(event, flicMapping.value.volumeButtonsAsFlic)
    }

    fun triggerVirtualFlic(gesture: FlicGesture) {
        flicBridge.emitGesture(gesture, source = "Skjerm-Flic")
    }

    private fun executeFlicGesture(gesture: FlicGesture) {
        val mapping = flicMapping.value
        val action = when (gesture) {
            FlicGesture.SINGLE_CLICK -> mapping.singleClick
            FlicGesture.DOUBLE_CLICK -> mapping.doubleClick
            FlicGesture.HOLD -> mapping.hold
        }
        runFlicAction(action)
    }

    fun runFlicAction(action: FlicAction) {
        when (action) {
            FlicAction.CYCLE_NEXT -> handleCycleNext()
            FlicAction.SELECT_ACTIVATE -> handleSelectActivate()
            FlicAction.OPEN_GLASSES_MENU -> toggleGlassesMenu()
            FlicAction.TALK_TO_AI -> {
                _glassesMenuOpen.value = false
                if (_currentRoute.value != AppRoute.AI && _currentRoute.value != AppRoute.AMBIENT_AI) {
                    navigateTo(AppRoute.AI)
                }
                toggleVoiceAiListening()
            }
            FlicAction.GO_BACK_MENU -> {
                _glassesMenuOpen.value = false
                navigateTo(AppRoute.MENU)
            }
            FlicAction.NEXT_BOOKMARK -> cycleBookmarkAndOpen()
            FlicAction.TOGGLE_HUD_MIRROR -> {
                val current = hudSettings.value
                viewModelScope.launch {
                    prefs.saveHudSettings(current.copy(mirrored = !current.mirrored))
                    showBanner(if (!current.mirrored) "Brille-HUD speilvendt" else "Normal brillevisning")
                }
            }
            FlicAction.READ_HUD_ALOUD -> {
                val text = _hudProjection.value.bodyText
                voiceEngine.speak(text, aiConfig.value.speechLocaleTag)
            }
        }
    }

    private fun handleCycleNext() {
        if (_glassesMenuOpen.value) {
            moveGlassesMenu(1)
            return
        }
        when (_currentRoute.value) {
            AppRoute.MENU -> {
                _focusedMenuIndex.value = (_focusedMenuIndex.value + 1) % menuDestinations.size
            }
            AppRoute.CAMERA_VISION -> {
                when (_cameraMode.value) {
                    CameraVisionMode.AI_VISION -> _cameraCaptureSignal.tryEmit("Hva ser du? Gi kort brille-info.")
                    CameraVisionMode.LIVE_OCR -> pushCameraOcrToGlasses()
                    CameraVisionMode.FACE_DETECT -> {
                        val face = _cameraFaces.value.firstOrNull()
                        val msg = face?.matchedName?.let { "$it — ${face.matchedNote.orEmpty()}" }
                            ?: "Fant ${_cameraFaces.value.size} ansikt lokalt"
                        pushHudPayload(HudContentMode.CAMERA_VISION, "Ansikts-HUD", msg)
                        bleHub.sendHudTextToG1(msg)
                    }
                }
            }
            AppRoute.NAVIGATION -> stepNavigation(1)
            AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
            AppRoute.TRANSLATOR -> {
                val last = _translationEntries.value.lastOrNull()
                if (last != null) {
                    voiceEngine.speak(last.translated, _translatorTargetLang.value.speechLocale)
                } else {
                    showBanner("Ingen oversettelse å lese opp ennå")
                }
            }
            AppRoute.STEP_GUIDE -> moveStepGuide(1)
            AppRoute.MEDIA_HOME -> {
                val scenes = smartHomeConfig.value.scenes
                if (scenes.isNotEmpty()) {
                    selectSmartHomeScene((_selectedSceneIndex.value + 1) % scenes.size)
                }
            }
            AppRoute.G1_MIC -> {
                val firstOpen = g1Checklist.value.firstOrNull { !it.done }
                if (firstOpen != null) {
                    toggleChecklistItem(firstOpen.id)
                } else {
                    syncChecklistToHud()
                }
            }
            AppRoute.MINI_APPS -> miniApps.handleFlicCycle()
            AppRoute.MEETING -> {
                val last = _meetingSegments.value.lastOrNull()
                if (last != null) {
                    toggleMeetingStar(last.id)
                    showBanner("Stjernemerket siste møtepunkt ★")
                }
            }
            AppRoute.AMBIENT_AI -> requestAmbientSuggestionNow()
            AppRoute.BROWSER -> {
                _browserCommands.tryEmit(BrowserCommand.ScrollDown)
                val pages = _browserReaderPages.value
                if (pages.isNotEmpty()) {
                    val nextPage = (_browserReaderPageIndex.value + 1) % pages.size
                    _browserReaderPageIndex.value = nextPage
                    val text = pages[nextPage]
                    pushHudPayload(
                        mode = HudContentMode.BROWSER,
                        title = "${_currentPageTitle.value} (${nextPage + 1}/${pages.size})",
                        body = text
                    )
                    bleHub.sendHudTextToG1(text, page = nextPage + 1, totalPages = pages.size)
                }
            }
            AppRoute.TELEPROMPTER -> stepTeleprompter(1)
            AppRoute.AI -> {
                val lastAi = _messages.value.lastOrNull { !it.isUser }?.text.orEmpty()
                if (lastAi.isNotBlank()) {
                    voiceEngine.speak(lastAi, aiConfig.value.speechLocaleTag)
                }
            }
            AppRoute.TV_SUBTITLES -> {
                when (_tvMode.value) {
                    TvSubtitleMode.SRT_PLAYER -> toggleSrtPlayback()
                    TvSubtitleMode.ANDROID_TV_SENDER -> sendTestTvSubtitle(tvTargetIp.value)
                    TvSubtitleMode.PHONE_RECEIVER -> toggleTvAudioListening()
                }
            }
            else -> {
                _focusedMenuIndex.value = (_focusedMenuIndex.value + 1) % menuDestinations.size
                navigateTo(AppRoute.MENU)
            }
        }
    }

    private fun handleSelectActivate() {
        if (_glassesMenuOpen.value) {
            selectGlassesMenuItem()
            return
        }
        when (_currentRoute.value) {
            AppRoute.MENU -> {
                val target = menuDestinations.getOrElse(_focusedMenuIndex.value) { AppRoute.BROWSER }
                navigateTo(target)
            }
            AppRoute.CAMERA_VISION -> {
                val modes = CameraVisionMode.entries
                val next = modes[(_cameraMode.value.ordinal + 1) % modes.size]
                selectCameraMode(next)
            }
            AppRoute.NAVIGATION -> {
                val (t, b) = navigationManager.formatGlassesHudStep()
                voiceEngine.speak("$t. $b", aiConfig.value.speechLocaleTag)
            }
            AppRoute.BIKE_CAR_HUD -> resetTripStats()
            AppRoute.TRANSLATOR -> toggleTranslatorListening()
            AppRoute.STEP_GUIDE -> startStepTimerOrRead()
            AppRoute.MEDIA_HOME -> {
                val scene = smartHomeConfig.value.scenes.getOrNull(_selectedSceneIndex.value)
                if (scene != null) {
                    triggerSmartHomeScene(scene)
                } else {
                    sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play/Pause")
                }
            }
            AppRoute.G1_MIC -> dictateChecklistFromVoice()
            AppRoute.MINI_APPS -> miniApps.handleFlicSelect()
            AppRoute.MEETING -> toggleMeetingRecording()
            AppRoute.AMBIENT_AI -> toggleAmbientEnabled()
            AppRoute.BROWSER -> _browserCommands.tryEmit(BrowserCommand.ExtractTextForSummary)
            AppRoute.AI -> toggleVoiceAiListening()
            AppRoute.TELEPROMPTER -> toggleTeleprompterPlay()
            AppRoute.CAPTIONS -> toggleLiveCaptions()
            AppRoute.TV_SUBTITLES -> {
                when (_tvMode.value) {
                    TvSubtitleMode.SRT_PLAYER -> nudgeSrtOffsetMs(500L)
                    TvSubtitleMode.ANDROID_TV_SENDER -> toggleTvSenderActive(!TvSenderBus.state.value.senderActive)
                    TvSubtitleMode.PHONE_RECEIVER -> toggleTvWifiServer()
                }
            }
            else -> navigateTo(AppRoute.MENU)
        }
    }

    // --- Navigation / Maps ---
    fun searchRoute(query: String, mode: TravelMode) {
        viewModelScope.launch {
            navigationManager.startSensorsAndGps()
            val updated = navigationManager.searchAndRoute(query, mode)
            if (updated.errorMessage == null) {
                syncNavigationToGlasses()
            }
        }
    }

    fun stepNavigation(delta: Int) {
        if (delta >= 0) navigationManager.stepForward() else navigationManager.stepBackward()
        syncNavigationToGlasses()
    }

    fun syncNavigationToGlasses() {
        val (title, body) = navigationManager.formatGlassesHudStep()
        pushHudPayload(HudContentMode.NAVIGATION, title, body)
        val st = navigationManager.state.value
        val step = st.steps.getOrNull(st.currentStepIndex)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderNavigationBmp(
                arrowSymbol = step?.arrowSymbol ?: "↑",
                instruction = step?.instruction ?: "Søk mål for rute",
                distanceMeters = step?.distanceMeters ?: 0,
                stepIndex = st.currentStepIndex,
                totalSteps = st.steps.size.coerceAtLeast(1),
                headingDeg = st.headingDegrees,
                destinationName = st.destinationName.ifBlank { "Klar" }
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$title\n$body")
        }
    }

    // --- Camera Vision & Local Face/OCR ---
    fun selectCameraMode(mode: CameraVisionMode) {
        _cameraMode.value = mode
        pushHudPayload(HudContentMode.CAMERA_VISION, "Kamera-Syn • ${mode.label}", mode.hint)
        showBanner("Kamera-modus: ${mode.label}")
    }

    fun analyzeCameraFrame(jpegBase64: String, question: String) {
        val cleanQ = question.trim().ifBlank { "Hva ser du? Gi kort brille-info." }
        viewModelScope.launch {
            _cameraAnalyzing.value = true
            pushHudPayload(HudContentMode.CAMERA_VISION, "Analyserer bilde…", cleanQ)
            when (val res = aiRepository.analyzeCameraImage(jpegBase64, cleanQ, aiConfig.value)) {
                is AiResult.Success -> {
                    _cameraResultText.value = res.text
                    pushHudPayload(HudContentMode.CAMERA_VISION, "Kamera (${res.providerLabel})", res.text)
                    sendG1CardOrText("KAMERA-SYN", res.providerLabel, res.text)
                    if (aiConfig.value.ttsEnabled) {
                        voiceEngine.speak(res.text, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> {
                    _cameraResultText.value = res.message
                    pushHudPayload(HudContentMode.CAMERA_VISION, "Kamera AI-feil", res.message)
                }
            }
            _cameraAnalyzing.value = false
        }
    }

    fun askCameraWithVoice() {
        if (voiceEngine.isListening.value) {
            voiceEngine.stopListening()
            return
        }
        stopOtherMicModes()
        showBanner("Still et spørsmål om det kameraet ser…")
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            onPartial = { partial ->
                pushHudPayload(HudContentMode.CAMERA_VISION, "Kamera + Tale…", partial)
            },
            onFinalResult = { spokenQuestion ->
                _cameraCaptureSignal.tryEmit(spokenQuestion)
            }
        )
    }

    fun onCameraFacesDetected(faces: List<DetectedFaceInfo>) {
        _cameraFaces.value = faces
        val matched = faces.firstOrNull { it.matchedName != null }
        if (matched != null) {
            val now = System.currentTimeMillis()
            if (matched.matchedName != lastPushedFaceName || now - lastPushedFaceMs > 6000L) {
                lastPushedFaceName = matched.matchedName
                lastPushedFaceMs = now
                val noteLine = matched.matchedNote?.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: ""
                val msg = "${matched.matchedName} (${matched.confidencePct}%)$noteLine"
                _cameraResultText.value = "Gjenkjent lokalt: $msg"
                pushHudPayload(HudContentMode.CAMERA_VISION, "Kontakt gjenkjent", msg)
                sendG1CardOrText("KONTAKT LOKALT", matched.matchedName ?: "", matched.matchedNote ?: "Gjenkjent (${matched.confidencePct}%)")
            }
        }
    }

    fun onCameraOcrUpdated(text: String) {
        _cameraOcrText.value = text
    }

    fun pushCameraOcrToGlasses() {
        val txt = _cameraOcrText.value.trim()
        if (txt.isEmpty()) {
            showBanner("Ingen tekst funnet i kameraet ennå")
            return
        }
        _cameraResultText.value = txt
        pushHudPayload(HudContentMode.CAMERA_VISION, "Lest tekst (OCR)", txt)
        bleHub.sendHudTextToG1(txt)
        showBanner("Sendte tekst til brillene")
    }

    fun saveFaceProfile(name: String, note: String, signature: List<Float>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || signature.isEmpty()) return
        val profile = SavedFaceProfile(
            id = "fp_${System.currentTimeMillis()}",
            name = cleanName,
            note = note.trim(),
            signature = signature
        )
        viewModelScope.launch {
            val updated = savedFaceProfiles.value + profile
            prefs.saveFaceProfiles(updated)
            showBanner("Lagret lokal ansiktsprofil: $cleanName")
        }
    }

    fun deleteFaceProfile(id: String) {
        viewModelScope.launch {
            val updated = savedFaceProfiles.value.filterNot { it.id == id }
            prefs.saveFaceProfiles(updated)
            showBanner("Slettet ansiktsprofil")
        }
    }

    // --- Meeting Transcriber ---
    fun toggleMeetingRecording() {
        if (_meetingRecording.value) {
            _meetingRecording.value = false
            voiceEngine.stopListening()
        } else {
            stopOtherMicModes(exceptMeeting = true)
            _meetingRecording.value = true
            startMeetingCaptureLoop()
        }
    }

    private fun startMeetingCaptureLoop() {
        if (!_meetingRecording.value) return
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            continuousCaptionMode = true,
            onPartial = { partial ->
                pushHudPayload(HudContentMode.MEETING, "Møte (Live)", partial)
            },
            onSilenceRestart = { startMeetingCaptureLoop() },
            onFinalResult = { text ->
                val seg = MeetingSegment(
                    id = "m_${System.currentTimeMillis()}",
                    timeLabel = secFormat.format(Date()),
                    text = text
                )
                _meetingSegments.value = _meetingSegments.value + seg
                pushHudPayload(HudContentMode.MEETING, "Møte (${seg.timeLabel})", text)
                bleHub.sendHudTextToG1(text)
                if (_meetingRecording.value) {
                    viewModelScope.launch {
                        delay(200)
                        startMeetingCaptureLoop()
                    }
                }
            }
        )
    }

    fun toggleMeetingStar(segmentId: String) {
        _meetingSegments.value = _meetingSegments.value.map {
            if (it.id == segmentId) it.copy(isStarred = !it.isStarred) else it
        }
    }

    fun summarizeMeeting() {
        val segs = _meetingSegments.value
        if (segs.isEmpty()) return
        val fullTranscript = segs.joinToString("\n") {
            val mark = if (it.isStarred) "[VIKTIG] " else ""
            "[${it.timeLabel}] $mark${it.text}"
        }
        viewModelScope.launch {
            _meetingSummarizing.value = true
            when (val res = aiRepository.summarizeMeeting(fullTranscript, aiConfig.value)) {
                is AiResult.Success -> {
                    _meetingSummary.value = res.text
                    pushHudPayload(HudContentMode.MEETING, "Møtereferat (${res.providerLabel})", res.text)
                    bleHub.sendHudTextToG1(res.text)
                }
                is AiResult.Error -> {
                    _meetingSummary.value = res.message
                }
            }
            _meetingSummarizing.value = false
        }
    }

    fun clearMeeting() {
        _meetingRecording.value = false
        voiceEngine.stopListening()
        _meetingSegments.value = emptyList()
        _meetingSummary.value = null
    }

    // --- Always-Listening Ambient AI Co-Pilot ---
    fun toggleAmbientEnabled() {
        val next = !_ambientConfig.value.enabled
        _ambientConfig.value = _ambientConfig.value.copy(enabled = next)
        if (next) {
            stopOtherMicModes(exceptAmbient = true)
            startAmbientListenLoop()
            showBanner("Alltid-på AI Co-Pilot aktivert")
        } else {
            voiceEngine.stopListening()
            showBanner("Alltid-på AI Co-Pilot pauset")
        }
    }

    fun updateAmbientConfig(config: AmbientConfig) {
        val keepEnabled = _ambientConfig.value.enabled
        _ambientConfig.value = config.copy(enabled = keepEnabled)
        viewModelScope.launch {
            prefs.saveAmbientConfig(config)
        }
    }

    private fun startAmbientListenLoop() {
        if (!_ambientConfig.value.enabled) return
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            continuousCaptionMode = true,
            onPartial = { partial ->
                if (_currentRoute.value == AppRoute.AMBIENT_AI) {
                    pushHudPayload(
                        HudContentMode.AMBIENT_COPILOT,
                        "Co-Pilot Lytter (${_ambientConfig.value.profile.label})",
                        partial
                    )
                }
            },
            onSilenceRestart = { startAmbientListenLoop() },
            onFinalResult = { heard ->
                val updated = (_ambientTranscriptBuffer.value + heard).takeLast(14)
                _ambientTranscriptBuffer.value = updated

                val isDirect = looksLikeDirectQuestion(heard)
                val now = System.currentTimeMillis()
                val cooldownElapsed = now - lastAmbientSuggestionTimeMs >=
                    (_ambientConfig.value.suggestionCooldownSec * 1000L)

                if (isDirect) {
                    askAmbientDirectQuestion(heard)
                } else if (cooldownElapsed && updated.size > lastAnalyzedBufferSize) {
                    requestAmbientSuggestionNow()
                }

                if (_ambientConfig.value.enabled) {
                    viewModelScope.launch {
                        delay(260)
                        startAmbientListenLoop()
                    }
                }
            }
        )
    }

    fun requestAmbientSuggestionNow() {
        val buffer = _ambientTranscriptBuffer.value
        if (buffer.isEmpty()) {
            showBanner("Snakk litt først så AI hører konteksten")
            return
        }
        lastAmbientSuggestionTimeMs = System.currentTimeMillis()
        lastAnalyzedBufferSize = buffer.size
        val windowText = buffer.takeLast(6).joinToString("\n")
        val cfg = _ambientConfig.value

        viewModelScope.launch {
            _ambientThinking.value = true
            when (val res = aiRepository.analyzeAmbientConversation(
                transcriptWindow = windowText,
                profile = cfg.profile,
                customContextNote = cfg.customContextNote,
                directQuestion = null,
                config = aiConfig.value
            )) {
                is AiResult.Success -> {
                    val clean = res.text.trim()
                    if (!clean.equals("INGEN", ignoreCase = true) && clean.isNotBlank()) {
                        val insight = AmbientInsight(
                            id = "ins_${System.currentTimeMillis()}",
                            timeLabel = timeFormat.format(Date()),
                            text = clean,
                            isDirectReply = false,
                            providerLabel = res.providerLabel
                        )
                        _ambientInsights.value = (_ambientInsights.value + insight).takeLast(20)
                        pushHudPayload(HudContentMode.AMBIENT_COPILOT, "Forslag (${cfg.profile.label})", clean)
                        bleHub.sendHudTextToG1(clean)
                        if (cfg.speakSuggestions) {
                            voiceEngine.speak(clean, aiConfig.value.speechLocaleTag)
                        }
                    }
                }
                is AiResult.Error -> showBanner(res.message)
            }
            _ambientThinking.value = false
        }
    }

    fun askAmbientDirectQuestion(question: String) {
        val cleanQ = question.trim()
        if (cleanQ.isEmpty()) return
        val windowText = _ambientTranscriptBuffer.value.takeLast(6).joinToString("\n")
        val cfg = _ambientConfig.value

        viewModelScope.launch {
            _ambientThinking.value = true
            when (val res = aiRepository.analyzeAmbientConversation(
                transcriptWindow = windowText,
                profile = cfg.profile,
                customContextNote = cfg.customContextNote,
                directQuestion = cleanQ,
                config = aiConfig.value
            )) {
                is AiResult.Success -> {
                    val insight = AmbientInsight(
                        id = "ans_${System.currentTimeMillis()}",
                        timeLabel = timeFormat.format(Date()),
                        text = res.text,
                        isDirectReply = true,
                        providerLabel = res.providerLabel
                    )
                    _ambientInsights.value = (_ambientInsights.value + insight).takeLast(20)
                    pushHudPayload(HudContentMode.AMBIENT_COPILOT, res.providerLabel, res.text)
                    bleHub.sendHudTextToG1(res.text)
                    if (aiConfig.value.ttsEnabled || cfg.speakSuggestions) {
                        voiceEngine.speak(res.text, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> showBanner(res.message)
            }
            _ambientThinking.value = false
        }
    }

    private fun looksLikeDirectQuestion(text: String): Boolean {
        val l = text.lowercase()
        return "?" in l ||
            "claude" in l ||
            "hei ai" in l ||
            "hey ai" in l ||
            "fortell en historie" in l ||
            "lag en historie" in l ||
            l.startsWith("hva ") ||
            l.startsWith("hvordan ") ||
            l.startsWith("hvorfor ") ||
            l.startsWith("kan du ")
    }

    private fun stopOtherMicModes(
        exceptAmbient: Boolean = false,
        exceptMeeting: Boolean = false,
        exceptCaptions: Boolean = false,
        exceptTranslator: Boolean = false,
        exceptTvAudio: Boolean = false
    ) {
        if (!exceptAmbient && _ambientConfig.value.enabled) {
            _ambientConfig.value = _ambientConfig.value.copy(enabled = false)
        }
        if (!exceptMeeting && _meetingRecording.value) {
            _meetingRecording.value = false
        }
        if (!exceptCaptions && _captionActive.value) {
            _captionActive.value = false
        }
        if (!exceptTranslator && _translatorListening.value) {
            _translatorListening.value = false
        }
        if (!exceptTvAudio && _tvAudioListening.value) {
            _tvAudioListening.value = false
        }
    }

    // --- Voice & AI ---
    fun toggleVoiceAiListening() {
        if (voiceEngine.isListening.value) {
            voiceEngine.stopListening()
        } else {
            stopOtherMicModes()
            voiceEngine.startListening(
                localeTag = aiConfig.value.speechLocaleTag,
                onPartial = { partial ->
                    pushHudPayload(HudContentMode.AI_RESPONSE, "Lytter…", partial)
                },
                onFinalResult = { finalText ->
                    sendAiMessage(finalText)
                }
            )
        }
    }

    fun sendAiMessage(userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty()) return

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        val updatedHistory = _messages.value + userMsg
        _messages.value = updatedHistory
        _aiUiState.value = AiUiState.Thinking
        pushHudPayload(HudContentMode.AI_RESPONSE, "Tenker…", clean)

        viewModelScope.launch {
            when (val result = aiRepository.sendMessage(updatedHistory, clean, aiConfig.value)) {
                is AiResult.Success -> {
                    val botMsg = ChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        text = result.text,
                        providerLabel = result.providerLabel,
                        isDemo = result.isDemo
                    )
                    _messages.value = _messages.value + botMsg
                    _aiUiState.value = AiUiState.Idle
                    pushHudPayload(HudContentMode.AI_RESPONSE, result.providerLabel, result.text)
                    bleHub.sendHudTextToG1(result.text)
                    if (aiConfig.value.ttsEnabled) {
                        voiceEngine.speak(result.text, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> {
                    _aiUiState.value = AiUiState.Error(result.message)
                    pushHudPayload(HudContentMode.AI_RESPONSE, "AI-feil", result.message)
                }
            }
        }
    }

    fun clearChatHistory() {
        _messages.value = listOf(
            ChatMessage(
                id = "reset_${System.currentTimeMillis()}",
                isUser = false,
                text = "Ny samtale startet. Spør om hva som helst!",
                providerLabel = aiConfig.value.provider.displayName
            )
        )
    }

    // --- Browser ---
    fun loadBrowserUrl(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val resolved = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            "." in trimmed && " " !in trimmed -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        _currentUrl.value = resolved
        _browserCommands.tryEmit(BrowserCommand.LoadUrl(resolved))
        pushHudPayload(HudContentMode.BROWSER, _currentPageTitle.value, "Laster $resolved")
    }

    fun onWebPageLoaded(url: String, title: String, extractedText: String) {
        _currentUrl.value = url
        _currentPageTitle.value = title.ifBlank { url }
        val chunks = paginateTextForGlasses(extractedText.ifBlank { "Viser $title ($url)" })
        _browserReaderPages.value = chunks
        _browserReaderPageIndex.value = 0

        val firstChunk = chunks.firstOrNull().orEmpty()
        pushHudPayload(HudContentMode.BROWSER, _currentPageTitle.value, firstChunk)
        if (hudSettings.value.projectBrowserToGlasses) {
            bleHub.sendHudTextToG1(firstChunk, page = 1, totalPages = chunks.size)
        }
    }

    fun summarizeCurrentPage(extractedText: String) {
        viewModelScope.launch {
            _browserSummary.value = "Oppsummerer for brillene…"
            when (val res = aiRepository.summarizeWebPage(
                url = _currentUrl.value,
                title = _currentPageTitle.value,
                pageText = extractedText,
                config = aiConfig.value
            )) {
                is AiResult.Success -> {
                    _browserSummary.value = res.text
                    pushHudPayload(HudContentMode.BROWSER, "Oppsummering: ${_currentPageTitle.value}", res.text)
                    bleHub.sendHudTextToG1(res.text)
                    if (aiConfig.value.ttsEnabled) {
                        voiceEngine.speak(res.text, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> {
                    _browserSummary.value = res.message
                }
            }
        }
    }

    fun addBookmark(title: String, url: String) {
        val cleanUrl = if (url.startsWith("http")) url else "https://$url"
        val updated = bookmarks.value + BrowserBookmark(
            id = "bm_${System.currentTimeMillis()}",
            title = title.ifBlank { cleanUrl },
            url = cleanUrl
        )
        viewModelScope.launch {
            prefs.saveBookmarks(updated)
            showBanner("Bokmerke lagret")
        }
    }

    private fun cycleBookmarkAndOpen() {
        val list = bookmarks.value
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.url == _currentUrl.value }
        val next = list[(currentIdx + 1) % list.size]
        navigateTo(AppRoute.BROWSER)
        loadBrowserUrl(next.url)
    }

    // --- Teleprompter ---
    fun selectScript(index: Int) {
        val list = scripts.value
        if (list.isEmpty()) return
        _selectedScriptIndex.value = index.coerceIn(0, list.lastIndex)
        _teleprompterChunkIndex.value = 0
        syncTeleprompterToHud()
    }

    fun toggleTeleprompterPlay() {
        if (_teleprompterPlaying.value) {
            teleprompterJob?.cancel()
            _teleprompterPlaying.value = false
        } else {
            _teleprompterPlaying.value = true
            teleprompterJob = viewModelScope.launch {
                while (isActive && _teleprompterPlaying.value) {
                    val script = currentScript()
                    val chunks = paginateTextForGlasses(script.content, charsPerPage = 135)
                    val intervalMs = (60_000L / script.wordsPerMinute.coerceIn(40, 250)) * 18L
                    syncTeleprompterToHud()
                    delay(intervalMs.coerceIn(2200L, 12000L))
                    if (_teleprompterChunkIndex.value + 1 < chunks.size) {
                        _teleprompterChunkIndex.value += 1
                    } else {
                        _teleprompterPlaying.value = false
                    }
                }
            }
        }
    }

    fun stepTeleprompter(delta: Int) {
        val chunks = paginateTextForGlasses(currentScript().content, charsPerPage = 135)
        if (chunks.isEmpty()) return
        val next = (_teleprompterChunkIndex.value + delta).coerceIn(0, chunks.lastIndex)
        _teleprompterChunkIndex.value = next
        syncTeleprompterToHud()
    }

    fun saveScript(title: String, content: String, wpm: Int) {
        if (title.isBlank() || content.isBlank()) return
        val newScript = TeleprompterScript(
            id = "sc_${System.currentTimeMillis()}",
            title = title.trim(),
            content = content.trim(),
            wordsPerMinute = wpm.coerceIn(50, 240)
        )
        viewModelScope.launch {
            val updated = scripts.value + newScript
            prefs.saveScripts(updated)
            _selectedScriptIndex.value = updated.lastIndex
            _teleprompterChunkIndex.value = 0
            syncTeleprompterToHud()
            showBanner("Manuskript lagret")
        }
    }

    private fun currentScript(): TeleprompterScript {
        val list = scripts.value
        return list.getOrElse(_selectedScriptIndex.value) {
            AppPreferences.defaultScripts().first()
        }
    }

    private fun syncTeleprompterToHud() {
        val script = currentScript()
        val chunks = paginateTextForGlasses(script.content, charsPerPage = 135)
        val idx = _teleprompterChunkIndex.value.coerceIn(0, (chunks.size - 1).coerceAtLeast(0))
        val text = chunks.getOrElse(idx) { script.content }
        pushHudPayload(
            mode = HudContentMode.TELEPROMPTER,
            title = "${script.title} (${idx + 1}/${chunks.size.coerceAtLeast(1)})",
            body = text
        )
        bleHub.sendHudTextToG1(text, page = idx + 1, totalPages = chunks.size.coerceAtLeast(1))
    }

    // --- Live Captions ---
    fun toggleLiveCaptions() {
        if (_captionActive.value) {
            _captionActive.value = false
            voiceEngine.stopListening()
        } else {
            stopOtherMicModes(exceptCaptions = true)
            _captionActive.value = true
            startCaptionCycle()
        }
    }

    private fun startCaptionCycle() {
        if (!_captionActive.value) return
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            continuousCaptionMode = true,
            onPartial = { partial ->
                pushHudPayload(HudContentMode.LIVE_CAPTIONS, "Live Teksting", partial)
                bleHub.sendHudTextToG1(partial)
            },
            onSilenceRestart = { startCaptionCycle() },
            onFinalResult = { final ->
                _captionHistory.value = (_captionHistory.value + final).takeLast(12)
                pushHudPayload(HudContentMode.LIVE_CAPTIONS, "Live Teksting", final)
                bleHub.sendHudTextToG1(final)
                if (_captionActive.value) {
                    viewModelScope.launch {
                        delay(250)
                        startCaptionCycle()
                    }
                }
            }
        )
    }

    // --- Pinboard & Settings ---
    fun updatePinnedHudNote(note: String) {
        _pinnedHudNote.value = note
        pushHudPayload(HudContentMode.DASHBOARD, "Brille-Notat", note)
        sendG1CardOrText("HUD NOTAT", "Festet melding", note)
    }

    private fun sendG1CardOrText(tag: String, title: String, body: String) {
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderHudCardBmp(
                tag = tag,
                clockText = timeFormat.format(Date()),
                title = title,
                body = body
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(body)
        }
    }

    fun saveAiConfig(config: AiConfig) {
        viewModelScope.launch {
            prefs.saveAiConfig(config)
            showBanner("AI-oppsett lagret (${config.provider.displayName})")
        }
    }

    fun saveFlicMapping(mapping: FlicMapping) {
        viewModelScope.launch {
            prefs.saveFlicMapping(mapping)
            showBanner("Flic-handlinger oppdatert")
        }
    }

    // --- 1. Smart Bil / Sykkel HUD ---
    fun syncSpeedDashboardToGlasses() {
        val st = navigationManager.state.value
        val temp = miniApps.ticker.value.tempCelsius
        val nextStep = st.steps.getOrNull(st.currentStepIndex)
        val nextHint = nextStep?.let { "${it.arrowSymbol} ${it.instruction} (${it.distanceMeters} m)" }
            ?: if (st.hasGpsLock) "GPS aktiv • Klar til kjøring" else "Venter på GPS-signal…"
        val body = "${st.speedKmh.toInt()} km/t • Tur ${String.format("%.2f", st.tripDistanceMeters / 1000f)} km • $nextHint"
        pushHudPayload(HudContentMode.BIKE_CAR_HUD, "Bil / Sykkel HUD", body)

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderSpeedDashBmp(
                speedKmh = st.speedKmh.toInt(),
                maxSpeedKmh = st.maxSpeedKmh.toInt(),
                tripKm = st.tripDistanceMeters / 1000f,
                headingDeg = st.headingDegrees,
                tempCelsius = temp,
                nextTurnHint = nextHint
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(body)
        }
    }

    fun resetTripStats() {
        navigationManager.resetTripStats()
        syncSpeedDashboardToGlasses()
        showBanner("Tripp-teller og maksfart nullstilt")
    }

    // --- 2. Sanntids Oversetter ---
    fun selectTranslatorSource(lang: TranslatorLanguage) {
        _translatorSourceLang.value = lang
        syncTranslatorToHud()
        if (_translatorListening.value) {
            voiceEngine.stopListening()
            startTranslatorListenLoop()
        }
    }

    fun selectTranslatorTarget(lang: TranslatorLanguage) {
        _translatorTargetLang.value = lang
        syncTranslatorToHud()
    }

    fun swapTranslatorLanguages() {
        val oldSrc = _translatorSourceLang.value
        _translatorSourceLang.value = _translatorTargetLang.value
        _translatorTargetLang.value = oldSrc
        syncTranslatorToHud()
        if (_translatorListening.value) {
            voiceEngine.stopListening()
            startTranslatorListenLoop()
        }
    }

    fun setTranslatorSpeak(speak: Boolean) {
        _translatorSpeak.value = speak
    }

    fun toggleTranslatorListening() {
        if (_translatorListening.value) {
            _translatorListening.value = false
            voiceEngine.stopListening()
            showBanner("Live oversetter pauset")
        } else {
            stopOtherMicModes(exceptTranslator = true)
            _translatorListening.value = true
            startTranslatorListenLoop()
            showBanner("Live oversetter lytter (${_translatorSourceLang.value.label})")
        }
    }

    private fun startTranslatorListenLoop() {
        if (!_translatorListening.value) return
        val src = _translatorSourceLang.value
        voiceEngine.startListening(
            localeTag = src.speechLocale,
            continuousCaptionMode = true,
            onPartial = { partial ->
                pushHudPayload(
                    HudContentMode.TRANSLATOR,
                    "Hører (${src.shortCode} → ${_translatorTargetLang.value.shortCode})",
                    partial
                )
            },
            onSilenceRestart = { startTranslatorListenLoop() },
            onFinalResult = { spoken ->
                translatePhrase(spoken)
                if (_translatorListening.value) {
                    viewModelScope.launch {
                        delay(220)
                        startTranslatorListenLoop()
                    }
                }
            }
        )
    }

    fun translatePhrase(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val src = _translatorSourceLang.value
        val tgt = _translatorTargetLang.value
        viewModelScope.launch {
            _translatorTranslating.value = true
            when (val res = aiRepository.translateText(clean, src.label, tgt.label, aiConfig.value)) {
                is AiResult.Success -> {
                    val entry = TranslationEntry(
                        id = "tr_${System.currentTimeMillis()}",
                        original = clean,
                        translated = res.text,
                        sourceCode = src.shortCode,
                        targetCode = tgt.shortCode,
                        timeLabel = secFormat.format(Date())
                    )
                    _translationEntries.value = (_translationEntries.value + entry).takeLast(30)
                    syncTranslatorToHud()
                    if (_translatorSpeak.value) {
                        voiceEngine.speak(res.text, tgt.speechLocale)
                    }
                }
                is AiResult.Error -> showBanner(res.message)
            }
            _translatorTranslating.value = false
        }
    }

    private fun syncTranslatorToHud() {
        val src = _translatorSourceLang.value
        val tgt = _translatorTargetLang.value
        val latest = _translationEntries.value.lastOrNull()
        val orig = latest?.original.orEmpty()
        val trans = latest?.translated ?: "Snakk på ${src.label} for oversettelse til ${tgt.label}"
        pushHudPayload(HudContentMode.TRANSLATOR, "Oversetter (${src.shortCode} → ${tgt.shortCode})", trans)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderTranslatorBmp(src.shortCode, tgt.shortCode, orig, trans)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(trans)
        }
    }

    // --- 3. Steg-for-steg Kokke-/Mekke-Assistent ---
    fun generateStepGuide(task: String) {
        val clean = task.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _stepGuideLoading.value = true
            stepTimerJob?.cancel()
            _stepTimerSecondsLeft.value = 0
            val guide = aiRepository.generateStepGuide(clean, aiConfig.value)
            _stepGuide.value = guide
            _stepGuideIndex.value = 0
            _stepGuideLoading.value = false
            syncStepGuideToHud()
            showBanner("Steg-guide klar (${guide.steps.size} steg)")
        }
    }

    fun moveStepGuide(delta: Int) {
        val steps = _stepGuide.value.steps
        if (steps.isEmpty()) return
        stepTimerJob?.cancel()
        _stepTimerSecondsLeft.value = 0
        val next = (_stepGuideIndex.value + delta).coerceIn(0, steps.lastIndex)
        _stepGuideIndex.value = next
        syncStepGuideToHud()
    }

    fun startStepTimerOrRead() {
        val step = _stepGuide.value.steps.getOrNull(_stepGuideIndex.value) ?: return
        if (step.timerSeconds > 0) {
            if (stepTimerJob?.isActive == true) {
                stepTimerJob?.cancel()
                showBanner("Steg-timer pauset")
            } else {
                if (_stepTimerSecondsLeft.value <= 0) {
                    _stepTimerSecondsLeft.value = step.timerSeconds
                }
                stepTimerJob = viewModelScope.launch {
                    while (isActive && _stepTimerSecondsLeft.value > 0) {
                        delay(1000L)
                        _stepTimerSecondsLeft.value -= 1
                        if (_stepTimerSecondsLeft.value % 5 == 0 || _stepTimerSecondsLeft.value <= 5) {
                            syncStepGuideToHud()
                        }
                    }
                    if (_stepTimerSecondsLeft.value == 0) {
                        voiceEngine.speak("Tiden er ute for steg ${step.index}!", aiConfig.value.speechLocaleTag)
                        showBanner("Steg ${step.index} ferdig!")
                    }
                }
                syncStepGuideToHud()
            }
        } else {
            voiceEngine.speak("Steg ${step.index}. ${step.text}", aiConfig.value.speechLocaleTag)
        }
    }

    private fun syncStepGuideToHud() {
        val g = _stepGuide.value
        val step = g.steps.getOrNull(_stepGuideIndex.value)
        val txt = step?.text ?: "Velg eller skriv inn en oppgave på telefonen"
        pushHudPayload(
            HudContentMode.STEP_GUIDE,
            "${g.title} (${_stepGuideIndex.value + 1}/${g.steps.size.coerceAtLeast(1)})",
            txt
        )
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderStepGuideBmp(
                guideTitle = g.title,
                stepIndex = _stepGuideIndex.value,
                totalSteps = g.steps.size.coerceAtLeast(1),
                stepText = txt,
                timerSecondsLeft = _stepTimerSecondsLeft.value
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("Steg ${_stepGuideIndex.value + 1}: $txt")
        }
    }

    // --- 4. Media & Smart-Hjem ---
    fun sendMediaKey(keyCode: Int, label: String) {
        mediaController.sendMediaKey(keyCode, label)
        syncMediaHomeToHud()
        showBanner(label)
    }

    fun adjustMediaVolume(direction: Int) {
        mediaController.adjustVolume(direction)
        syncMediaHomeToHud()
    }

    fun selectSmartHomeScene(index: Int) {
        val scenes = smartHomeConfig.value.scenes
        if (scenes.isEmpty()) return
        _selectedSceneIndex.value = index.coerceIn(0, scenes.lastIndex)
        syncMediaHomeToHud()
    }

    fun triggerSmartHomeScene(scene: SmartHomeScene) {
        viewModelScope.launch {
            val res = mediaController.triggerSmartHomeScene(scene, smartHomeConfig.value)
            syncMediaHomeToHud()
            res.onSuccess { showBanner(it) }
                .onFailure { showBanner(it.message ?: "Smart-hjem feil") }
        }
    }

    fun saveSmartHomeConfig(config: SmartHomeConfig) {
        viewModelScope.launch {
            prefs.saveSmartHomeConfig(config)
            syncMediaHomeToHud()
            showBanner("Smart-Hjem oppsett lagret")
        }
    }

    private fun syncMediaHomeToHud() {
        val m = mediaController.state.value
        val scene = smartHomeConfig.value.scenes.getOrNull(_selectedSceneIndex.value)
        val sceneName = scene?.name ?: "Ingen scene"
        val body = "${if (m.isMusicActive) "Spiller" else "Pauset"} (${m.volumePercent}%) • $sceneName • ${m.activeHomeStatus}"
        pushHudPayload(HudContentMode.MEDIA_HOME, "Media & Smart-Hjem", body)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderMediaHomeBmp(
                isPlaying = m.isMusicActive,
                volumePct = m.volumePercent,
                sceneName = sceneName,
                statusText = m.activeHomeStatus
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$sceneName\n${m.activeHomeStatus}")
        }
    }

    // --- 5. Even G1 Mikrofon (0x0E / LC3) & Sjekkliste ---
    fun toggleG1BleMic(enable: Boolean) {
        bleHub.setG1MicEnabled(enable)
        showBanner(if (enable) "Aktiverer G1 maskinvare-mikrofon (0x0E)…" else "Stoppet G1-mikrofon")
    }

    fun dictateChecklistFromVoice() {
        if (voiceEngine.isListening.value) {
            voiceEngine.stopListening()
            return
        }
        stopOtherMicModes()
        showBanner("Si punktene til huskelisten din…")
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            onPartial = { partial ->
                pushHudPayload(HudContentMode.G1_MIC_NOTES, "Lytter til huskeliste…", partial)
            },
            onFinalResult = { spoken ->
                createChecklistFromNote(spoken)
            }
        )
    }

    fun createChecklistFromNote(note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _checklistGenerating.value = true
            val items = aiRepository.generateQuickChecklist(clean, aiConfig.value)
            val newEntries = items.mapIndexed { idx, txt ->
                G1ChecklistItem(id = "chk_${System.currentTimeMillis()}_$idx", text = txt, done = false)
            }
            prefs.saveG1Checklist(newEntries + g1Checklist.value)
            _checklistGenerating.value = false
            delay(80)
            syncChecklistToHud()
            showBanner("La til ${newEntries.size} sjekkpunkter i brillene")
        }
    }

    fun toggleChecklistItem(id: String) {
        viewModelScope.launch {
            val updated = g1Checklist.value.map { if (it.id == id) it.copy(done = !it.done) else it }
            prefs.saveG1Checklist(updated)
            syncChecklistToHud(updated)
        }
    }

    fun deleteChecklistItem(id: String) {
        viewModelScope.launch {
            val updated = g1Checklist.value.filterNot { it.id == id }
            prefs.saveG1Checklist(updated)
            syncChecklistToHud(updated)
        }
    }

    fun clearCompletedChecklist() {
        viewModelScope.launch {
            val updated = g1Checklist.value.filterNot { it.done }
            prefs.saveG1Checklist(updated)
            syncChecklistToHud(updated)
        }
    }

    private fun syncChecklistToHud(items: List<G1ChecklistItem> = g1Checklist.value) {
        val summary = items.take(3).joinToString(" • ") {
            (if (it.done) "[✓] " else "[ ] ") + it.text
        }.ifBlank { "Si eller skriv inn huskeliste for brillene" }
        pushHudPayload(HudContentMode.G1_MIC_NOTES, "G1 Sjekkliste (${items.count { !it.done }} igjen)", summary)
        sendG1CardOrText("G1 SJEKKLISTE", "Mine oppgaver", summary)
    }

    // --- 6. TV-Undertekst (Android TV Wi-Fi, TV-Lyd & SRT) ---
    fun selectTvMode(mode: TvSubtitleMode) {
        _tvMode.value = mode
        if (mode == TvSubtitleMode.ANDROID_TV_SENDER) {
            tvSubtitleHub.startDiscoveringPhones()
        } else {
            tvSubtitleHub.stopDiscoveringPhones()
        }
    }

    fun toggleTvWifiServer() {
        if (tvSubtitleHub.serverState.value.isServerRunning) {
            tvSubtitleHub.stopServer()
            showBanner("TV Wi-Fi mottaker stoppet")
        } else {
            tvSubtitleHub.startServer()
            showBanner("TV Wi-Fi mottaker startet på port 8765")
        }
    }

    fun setTvAudioSourceLang(lang: TranslatorLanguage) {
        _tvAudioSourceLang.value = lang
        if (_tvAudioListening.value) {
            voiceEngine.stopListening()
            startTvAudioLoop()
        }
    }

    fun setTvTranslateToNo(enabled: Boolean) {
        _tvTranslateToNo.value = enabled
    }

    fun toggleTvAudioListening() {
        if (_tvAudioListening.value) {
            _tvAudioListening.value = false
            voiceEngine.stopListening()
            showBanner("TV-lyd teksting pauset")
        } else {
            stopOtherMicModes(exceptTvAudio = true)
            _tvAudioListening.value = true
            startTvAudioLoop()
            showBanner("Lytter til TV-lyd (${_tvAudioSourceLang.value.label})…")
        }
    }

    private fun startTvAudioLoop() {
        if (!_tvAudioListening.value) return
        val src = _tvAudioSourceLang.value
        voiceEngine.startListening(
            localeTag = src.speechLocale,
            continuousCaptionMode = true,
            onPartial = { partial ->
                _tvCurrentSourceBadge.value = "TV-LYD"
                _tvCurrentMainText.value = partial
                _tvCurrentOrigText.value = null
                syncTvSubtitleToHud()
            },
            onSilenceRestart = { startTvAudioLoop() },
            onFinalResult = { spoken ->
                processTvAudioPhrase(spoken)
                if (_tvAudioListening.value) {
                    viewModelScope.launch {
                        delay(200L)
                        startTvAudioLoop()
                    }
                }
            }
        )
    }

    private fun processTvAudioPhrase(spoken: String) {
        val clean = spoken.trim()
        if (clean.isEmpty()) return
        val src = _tvAudioSourceLang.value
        val shouldTranslate = _tvTranslateToNo.value && src != TranslatorLanguage.NORWEGIAN
        if (!shouldTranslate) {
            pushTvSubtitleLine(text = clean, translated = null, source = "TV-LYD (${src.shortCode})")
            return
        }
        viewModelScope.launch {
            val res = aiRepository.translateText(clean, src.label, "Norsk", aiConfig.value)
            val trans = (res as? AiResult.Success)?.text
            pushTvSubtitleLine(text = clean, translated = trans, source = "TV-LYD ${src.shortCode}→NO")
        }
    }

    private fun onIncomingWifiSubtitle(text: String, source: String) {
        val src = _tvAudioSourceLang.value
        val shouldTranslate = _tvTranslateToNo.value && src != TranslatorLanguage.NORWEGIAN
        if (!shouldTranslate) {
            pushTvSubtitleLine(text = text, translated = null, source = source)
        } else {
            pushTvSubtitleLine(text = text, translated = null, source = source)
            viewModelScope.launch {
                val res = aiRepository.translateText(text, src.label, "Norsk", aiConfig.value)
                val trans = (res as? AiResult.Success)?.text
                if (!trans.isNullOrBlank()) {
                    _tvCurrentMainText.value = trans
                    _tvCurrentOrigText.value = text
                    _tvCurrentSourceBadge.value = "$source→NO"
                    syncTvSubtitleToHud()
                }
            }
        }
    }

    private fun pushTvSubtitleLine(text: String, translated: String?, source: String) {
        val main = translated?.takeIf { it.isNotBlank() } ?: text
        val orig = if (translated != null && translated != text) text else null
        _tvCurrentSourceBadge.value = source
        _tvCurrentMainText.value = main
        _tvCurrentOrigText.value = orig
        _tvHistory.value = (_tvHistory.value + TvSubtitleLine(
            id = "tv_${System.currentTimeMillis()}",
            text = text,
            translatedText = translated,
            sourceLabel = source,
            timeLabel = secFormat.format(Date())
        )).takeLast(40)
        syncTvSubtitleToHud()
    }

    fun loadSrtContent(fileName: String, rawContent: String) {
        val cues = SrtParser.parse(rawContent)
        srtJob?.cancel()
        _srtPlaying.value = false
        _srtFileName.value = fileName
        _srtCues.value = cues
        _srtPositionMs.value = 0L
        _srtCurrentCueIdx.value = 0
        if (cues.isEmpty()) {
            showBanner("Fant ingen gyldige undertekster i $fileName")
        } else {
            val first = cues.first()
            _tvCurrentSourceBadge.value = "SRT"
            _tvCurrentMainText.value = first.text
            _tvCurrentOrigText.value = null
            syncTvSubtitleToHud()
            showBanner("Lastet ${cues.size} undertekstlinjer fra $fileName")
        }
    }

    fun toggleSrtPlayback() {
        val cues = _srtCues.value
        if (cues.isEmpty()) {
            showBanner("Velg en .SRT / .VTT-fil først")
            return
        }
        if (_srtPlaying.value) {
            srtJob?.cancel()
            _srtPlaying.value = false
        } else {
            _srtPlaying.value = true
            srtJob = viewModelScope.launch {
                var lastShownText = ""
                while (isActive && _srtPlaying.value) {
                    delay(120L)
                    val pos = _srtPositionMs.value + 120L
                    _srtPositionMs.value = pos
                    val activeIdx = cues.indexOfFirst { pos in it.startMs..it.endMs }
                    if (activeIdx >= 0) {
                        _srtCurrentCueIdx.value = activeIdx
                        val cueText = cues[activeIdx].text
                        if (cueText != lastShownText) {
                            lastShownText = cueText
                            _tvCurrentSourceBadge.value = "SRT"
                            _tvCurrentMainText.value = cueText
                            _tvCurrentOrigText.value = null
                            syncTvSubtitleToHud()
                        }
                    } else if (lastShownText.isNotEmpty() && pos > (cues.lastOrNull()?.endMs ?: 0L)) {
                        _srtPlaying.value = false
                    }
                }
            }
        }
    }

    fun nudgeSrtOffsetMs(deltaMs: Long) {
        _srtPositionMs.value = (_srtPositionMs.value + deltaMs).coerceAtLeast(0L)
        val pos = _srtPositionMs.value
        val activeIdx = _srtCues.value.indexOfFirst { pos in it.startMs..it.endMs }
        if (activeIdx >= 0) {
            _srtCurrentCueIdx.value = activeIdx
            _tvCurrentSourceBadge.value = "SRT"
            _tvCurrentMainText.value = _srtCues.value[activeIdx].text
            _tvCurrentOrigText.value = null
            syncTvSubtitleToHud()
        }
        showBanner("SRT sync ${if (deltaMs >= 0) "+" else ""}${deltaMs / 1000.0}s")
    }

    fun stepSrtCue(delta: Int) {
        val cues = _srtCues.value
        if (cues.isEmpty()) return
        val nextIdx = (_srtCurrentCueIdx.value + delta).coerceIn(0, cues.lastIndex)
        _srtCurrentCueIdx.value = nextIdx
        val cue = cues[nextIdx]
        _srtPositionMs.value = cue.startMs
        _tvCurrentSourceBadge.value = "SRT"
        _tvCurrentMainText.value = cue.text
        _tvCurrentOrigText.value = null
        syncTvSubtitleToHud()
    }

    fun saveAndSetTvTargetIp(ip: String) {
        TvSenderBus.setTargetIpOrUrl(ip)
        viewModelScope.launch {
            prefs.saveTvTargetIp(ip)
            showBanner("Telefon-IP lagret: $ip")
        }
    }

    fun toggleTvSenderActive(active: Boolean) {
        TvSenderBus.setSenderActive(active)
        showBanner(if (active) "TV-undertekst sending aktivert" else "TV-undertekst sending pauset")
    }

    fun sendTestTvSubtitle(targetIp: String) {
        val resolved = targetIp.ifBlank { tvTargetIp.value }
        TvSenderBus.setTargetIpOrUrl(resolved)
        viewModelScope.launch {
            val res = tvSubtitleHub.sendSubtitleToPhone(
                targetIpOrUrl = resolved,
                text = "Test fra Android TV: Nå kommer TV-underteksten rett i brillene!",
                source = "TV TEST"
            )
            res.onSuccess { showBanner("Test-undertekst sendt til $resolved!") }
                .onFailure { showBanner(it.message ?: "Kunne ikke nå telefon på $resolved") }
        }
    }

    private fun syncTvSubtitleToHud() {
        val badge = _tvCurrentSourceBadge.value
        val main = _tvCurrentMainText.value
        val orig = _tvCurrentOrigText.value
        val syncTime = if (_tvMode.value == TvSubtitleMode.SRT_PLAYER && _srtCues.value.isNotEmpty()) {
            val sec = (_srtPositionMs.value / 1000L).coerceAtLeast(0L)
            String.format("%02d:%02d", sec / 60L, sec % 60L)
        } else ""

        pushHudPayload(HudContentMode.TV_SUBTITLES, "TV-Undertekst ($badge)", main)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderTvSubtitleBmp(
                sourceBadge = badge,
                subtitleText = main,
                originalText = orig,
                timeOrSync = syncTime
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(main)
        }
    }

    fun saveHudSettings(settings: HudSettings) {
        viewModelScope.launch {
            prefs.saveHudSettings(settings)
            if (settings.invertG1Bmp != hudSettings.value.invertG1Bmp) {
                when (_currentRoute.value) {
                    AppRoute.NAVIGATION -> syncNavigationToGlasses()
                    AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
                    AppRoute.TRANSLATOR -> syncTranslatorToHud()
                    AppRoute.STEP_GUIDE -> syncStepGuideToHud()
                    AppRoute.MEDIA_HOME -> syncMediaHomeToHud()
                    AppRoute.G1_MIC -> syncChecklistToHud()
                    AppRoute.TV_SUBTITLES -> syncTvSubtitleToHud()
                    else -> Unit
                }
            }
        }
    }

    fun connectBleDevice(device: DiscoveredDevice) {
        bleHub.connectDevice(device)
    }

    fun showBanner(msg: String) {
        _toastBanner.value = msg
        viewModelScope.launch {
            delay(2800L)
            if (_toastBanner.value == msg) _toastBanner.value = null
        }
    }

    private fun pushHudPayload(mode: HudContentMode, title: String, body: String) {
        val status = buildString {
            append(if (bleHub.g1Status.value.anyGlassesConnected) "G1 TILKOBLET" else "HUD SPEIL")
            if (bleHub.g1Status.value.flicConnectedName != null) append(" • FLIC BLE")
            if (_ambientConfig.value.enabled) append(" • CO-PILOT PÅ")
        }
        _hudProjection.value = HudProjectionPayload(
            mode = mode,
            title = title,
            bodyText = body,
            browserUrl = _currentUrl.value,
            clockText = timeFormat.format(Date()),
            statusBadge = status
        )
    }

    private fun refreshHudStatusClock() {
        _hudProjection.value = _hudProjection.value.copy(clockText = timeFormat.format(Date()))
    }

    private fun paginateTextForGlasses(text: String, charsPerPage: Int = 160): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return listOf("")
        val words = clean.split(" ")
        val pages = mutableListOf<String>()
        var current = StringBuilder()
        for (w in words) {
            if (current.length + w.length + 1 > charsPerPage && current.isNotEmpty()) {
                pages.add(current.toString().trim())
                current = StringBuilder(w)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(w)
            }
        }
        if (current.isNotEmpty()) pages.add(current.toString().trim())
        return pages
    }

    override fun onCleared() {
        super.onCleared()
        teleprompterJob?.cancel()
        stepTimerJob?.cancel()
        srtJob?.cancel()
        tvSubtitleHub.release()
        miniApps.release()
        flicBridge.unregisterBroadcastReceiver()
        presentationManager.stopMonitoring()
        navigationManager.stopSensorsAndGps()
        bleHub.release()
        voiceEngine.release()
    }
}
