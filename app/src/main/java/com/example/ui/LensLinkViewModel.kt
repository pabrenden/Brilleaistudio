package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.BatteryManager
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentWebhookEvent
import com.example.data.AiConfig
import com.example.data.AiRepository
import com.example.data.AiResult
import com.example.data.AmbientConfig
import com.example.data.AmbientContextProfile
import com.example.data.AmbientInsight
import com.example.data.AppPreferences
import com.example.data.BrowserBookmark
import com.example.data.CalendarEventItem
import com.example.data.CameraVisionMode
import com.example.data.ChatMessage
import com.example.data.ConversateCueCategory
import com.example.data.ConversateCueParser
import com.example.data.ConversateSessionRecord
import com.example.data.ConversateSummary
import com.example.data.ConversateTranscriptEntry
import com.example.data.DatexConfig
import com.example.data.DetectedFaceInfo
import com.example.data.DiscoveredDevice
import com.example.data.FitnessSessionState
import com.example.data.FlicAction
import com.example.data.FlicGesture
import com.example.data.FlicMapping
import com.example.data.FlicScreenHints
import com.example.data.G1ChecklistItem
import com.example.data.HudContentMode
import com.example.data.HudSettings
import com.example.data.MeetingSegment
import com.example.data.MetronomeState
import com.example.data.MirroredNotification
import com.example.data.NoiseMonitorSnapshot
import com.example.data.NotificationFilterConfig
import com.example.data.PowerPriceRegion
import com.example.data.PowerPriceSnapshot
import com.example.data.ReaderFeedPreset
import com.example.data.ReaderState
import com.example.data.RoadAlertItem
import com.example.data.RoadAlertType
import com.example.data.RoadRadarState
import com.example.data.RssArticleItem
import com.example.data.SavedFaceProfile
import com.example.data.SmartByoAiRepository
import com.example.data.SmartHomeConfig
import com.example.data.SmartHomeScene
import com.example.data.SrtCue
import com.example.data.StepGuide
import com.example.data.StockQuoteItem
import com.example.data.TeleprompterScript
import com.example.data.TotpAccount
import com.example.data.TransitStopResult
import com.example.data.TranslationEntry
import com.example.data.TranslatorLanguage
import com.example.data.TravelMode
import com.example.data.TunerSnapshot
import com.example.data.TvSubtitleLine
import com.example.data.TvSubtitleMode
import com.example.hardware.AudioAndFitnessEngine
import com.example.hardware.BleDeviceHub
import com.example.hardware.EpubAndCalendarHelper
import com.example.hardware.EvenG1Graphics
import com.example.hardware.EvenG1MoreGraphics
import com.example.hardware.EvenG1Protocol
import com.example.hardware.FlicBridge
import com.example.hardware.GlassesPresentationManager
import com.example.hardware.HudProjectionPayload
import com.example.hardware.MediaSmartHomeController
import com.example.hardware.NavigationManager
import com.example.hardware.NotificationRelayBus
import com.example.hardware.RoadAlertsEngine
import com.example.hardware.SrtParser
import com.example.hardware.TotpGenerator
import com.example.hardware.TransitAndMarketApi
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
    GLANCE("glance", "Glance Dashbord", "Klokke, vær, strøm, batteri & neste avtale"),
    TRANSIT("transit", "Buss, Tog & Trikk", "Entur sanntidsavganger rett i brillene"),
    NOTIFICATIONS("notifications", "Varsler & AI-Svar", "SMS, chat & anrop speilet + hurtigsvar"),
    CALENDAR("calendar", "Kalender-HUD", "Neste møte & nedtelling på brilleglasset"),
    READER("reader", "Bok & RSS-Leser", "Les EPUB-bøker og NRK/VG med Flic"),
    POWER_STOCKS("powerstocks", "Strøm & Aksjer", "Norske strømpriser (NO1–NO5) og børs"),
    FITNESS_HUD("fitness", "Løpe- & Trenings-HUD", "Skritt, distanse, fart, tid & runder"),
    TUNER_METRONOME("tuner", "Stemmer & Metronom", "Gitarstemmer + visuell beat-indikator"),
    NOISE_MONITOR("noisemonitor", "Støy- & Babymonitor", "Desibelmåler som blinker i brillene"),
    QR_TOTP("qrtotp", "QR & 2FA-Koder", "Skann QR og vis 6-sifret engangskode"),
    AGENT_HUB("agenthub", "Claude / Agent-HUD", "Motta status-webhooks fra PC/kode-agent"),
    CAMERA_VISION("camera", "Kamera-Syn & AI", "Se omgivelser, les tekst & ansikt i briller"),
    ROAD_ALERTS("roadalerts", "Vegvesen-Radar", "Fotoboks (NVDB), vegarbeid, glatt føre & fjell"),
    NAVIGATION("navigation", "Brille-Kart & Veiviser", "Grafiske piler i brillene + Vektorkart"),
    BIKE_CAR_HUD("speedhud", "Bil / Sykkel HUD", "Live GPS-fart, tripp, kompass & vær i briller"),
    TRANSLATOR("translator", "Live Oversetter", "Sanntids tale-oversettelse i brilleglasset"),
    STEP_GUIDE("stepguide", "Steg-Assistent", "Håndfri oppskrift & mekke-guide med timer"),
    MEDIA_HOME("mediahome", "Media & Smart-Hjem", "Spotify/volum og Home Assistant fra brillene"),
    G1_MIC("g1mic", "G1-Mikrofon & Liste", "G1 LC3-mikrofon (0x0E) & AI-sjekkliste"),
    AMBIENT_AI("ambient", "Conversate AI (G2→G1)", "Live tekst, AI Cues, Prep Notes & Sammendrag"),
    MEETING("meeting", "Møtetranskribering", "Live referat, bokmerker og AI-sammendrag"),
    MINI_APPS("miniapps", "Brille-Apper (G1/G2)", "Sjakk, Flappy, spill, timer, vær & krypto"),
    BROWSER("browser", "Brille-Nettleser", "Vis nettsider rett i brillene"),
    AI("ai", "Tale-AI", "Snakk med Claude, ChatGPT eller egen AI"),
    HUD("hud", "Brille-HUD", "Sanntidsspeil, lysstyrke, Silent & Head-Up"),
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

data class GlassesQuickMenuItem(
    val title: String,
    val targetRoute: AppRoute? = null,
    val categoryId: String? = null,
    val actionTag: String? = null
)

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
    val audioFitnessEngine = AudioAndFitnessEngine(application, viewModelScope)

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
    val notificationFilter: StateFlow<NotificationFilterConfig> = prefs.notificationFilterFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationFilterConfig()
    )
    val powerRegion: StateFlow<PowerPriceRegion> = prefs.powerRegionFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), PowerPriceRegion.NO1
    )
    val stockSymbols: StateFlow<List<String>> = prefs.stockSymbolsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("EQNR.OL", "DNB.OL", "AAPL", "USDNOK=X")
    )
    val totpAccounts: StateFlow<List<TotpAccount>> = prefs.totpAccountsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val datexConfig: StateFlow<DatexConfig> = prefs.datexConfigFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), DatexConfig()
    )
    val conversateSessions: StateFlow<List<ConversateSessionRecord>> = prefs.conversateSessionsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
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

    // Proactive Ambient AI Co-Pilot / Even G2 Conversate Pro
    private val _ambientTranscriptBuffer = MutableStateFlow<List<String>>(emptyList())
    val ambientTranscriptBuffer: StateFlow<List<String>> = _ambientTranscriptBuffer.asStateFlow()

    private val _ambientInsights = MutableStateFlow<List<AmbientInsight>>(emptyList())
    val ambientInsights: StateFlow<List<AmbientInsight>> = _ambientInsights.asStateFlow()

    private val _ambientThinking = MutableStateFlow(false)
    val ambientThinking: StateFlow<Boolean> = _ambientThinking.asStateFlow()

    private val _conversateEntries = MutableStateFlow<List<ConversateTranscriptEntry>>(emptyList())
    val conversateEntries: StateFlow<List<ConversateTranscriptEntry>> = _conversateEntries.asStateFlow()

    private val _conversateSummary = MutableStateFlow<ConversateSummary?>(null)
    val conversateSummary: StateFlow<ConversateSummary?> = _conversateSummary.asStateFlow()

    private val _conversateSummarizing = MutableStateFlow(false)
    val conversateSummarizing: StateFlow<Boolean> = _conversateSummarizing.asStateFlow()

    private val _conversateElapsedSec = MutableStateFlow(0)
    val conversateElapsedSec: StateFlow<Int> = _conversateElapsedSec.asStateFlow()

    private val _activeConversateCue = MutableStateFlow<AmbientInsight?>(null)
    val activeConversateCue: StateFlow<AmbientInsight?> = _activeConversateCue.asStateFlow()

    private var conversateTimerJob: Job? = null
    private var conversateCueFadeJob: Job? = null
    private var lastConversatePartialPushMs = 0L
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

    private val _activeQuickCategory = MutableStateFlow<String?>(null)
    val activeQuickCategory: StateFlow<String?> = _activeQuickCategory.asStateFlow()

    private var lastG1AiTouchMs = 0L
    private var lastVoiceWasFromG1 = false
    private var resumeAmbientAfterVoiceAi = false
    private var aiPageAutoJob: Job? = null
    private var aiGlassesPages: List<String> = emptyList()
    private var aiGlassesPageIdx: Int = 0
    private var aiGlassesTag: String = "TALE-AI"
    private var aiGlassesTitle: String = "Svar"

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

    // --- Extended 13 Features State ---
    private val _phoneBatteryPct = MutableStateFlow(readPhoneBatteryPct())
    val phoneBatteryPct: StateFlow<Int> = _phoneBatteryPct.asStateFlow()

    private val _transitState = MutableStateFlow(TransitStopResult())
    val transitState: StateFlow<TransitStopResult> = _transitState.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEventItem>> = _calendarEvents.asStateFlow()

    private val _readerState = MutableStateFlow(ReaderState())
    val readerState: StateFlow<ReaderState> = _readerState.asStateFlow()

    private val _powerSnapshot = MutableStateFlow(PowerPriceSnapshot())
    val powerSnapshot: StateFlow<PowerPriceSnapshot> = _powerSnapshot.asStateFlow()

    private val _stockQuotes = MutableStateFlow<List<StockQuoteItem>>(emptyList())
    val stockQuotes: StateFlow<List<StockQuoteItem>> = _stockQuotes.asStateFlow()

    private val _stocksLoading = MutableStateFlow(false)
    val stocksLoading: StateFlow<Boolean> = _stocksLoading.asStateFlow()

    private val _stocksError = MutableStateFlow<String?>(null)
    val stocksError: StateFlow<String?> = _stocksError.asStateFlow()

    private val _selectedTotpIndex = MutableStateFlow(0)
    val selectedTotpIndex: StateFlow<Int> = _selectedTotpIndex.asStateFlow()

    private val _lastScannedQr = MutableStateFlow("")
    val lastScannedQr: StateFlow<String> = _lastScannedQr.asStateFlow()

    private val _agentEvents = MutableStateFlow<List<AgentWebhookEvent>>(emptyList())
    val agentEvents: StateFlow<List<AgentWebhookEvent>> = _agentEvents.asStateFlow()

    // --- 14. Vegvesen-Radar (Fotoboks / DATEX / Glatt føre) ---
    private val _roadRadarState = MutableStateFlow(RoadRadarState())
    val roadRadarState: StateFlow<RoadRadarState> = _roadRadarState.asStateFlow()
    private var lastRoadFetchLat: Double? = null
    private var lastRoadFetchLon: Double? = null
    private var lastRoadFetchMs: Long = 0L
    private var userPausedRoadRadar: Boolean = false
    private val alertedRoadIdsMs = HashMap<String, Long>()

    private val rootQuickMenuItems = listOf(
        GlassesQuickMenuItem("⌂ Tilbake til Hovedmeny", targetRoute = AppRoute.MENU),
        GlassesQuickMenuItem("🎙 Snakk med Tale-AI", actionTag = "VOICE_AI"),
        GlassesQuickMenuItem("🎭 Conversate AI (G2→G1)", targetRoute = AppRoute.AMBIENT_AI),
        GlassesQuickMenuItem("🚗 Kjøring, Kart & Veg-Radar ›", categoryId = "DRIVE"),
        GlassesQuickMenuItem("🧠 AI, Oversetter & Tekst ›", categoryId = "AI_MEDIA"),
        GlassesQuickMenuItem("📋 Hverdag, Varsler & Hjem ›", categoryId = "DAILY"),
        GlassesQuickMenuItem("🏃 Trening, Verktøy & Spill ›", categoryId = "TOOLS"),
        GlassesQuickMenuItem("⚙ Briller, Flic & Oppsett ›", categoryId = "SYSTEM")
    )

    private val quickCategoryItems: Map<String, Pair<String, List<GlassesQuickMenuItem>>> = mapOf(
        "DRIVE" to ("Kjøring, Kart & Radar" to listOf(
            GlassesQuickMenuItem("← Tilbake til kategorier", categoryId = "ROOT"),
            GlassesQuickMenuItem("Brille-Kart & Veiviser", targetRoute = AppRoute.NAVIGATION),
            GlassesQuickMenuItem("Bil / Sykkel HUD", targetRoute = AppRoute.BIKE_CAR_HUD),
            GlassesQuickMenuItem("Vegvesen-Radar (Fotoboks)", targetRoute = AppRoute.ROAD_ALERTS),
            GlassesQuickMenuItem("Buss, Tog & Trikk (Entur)", targetRoute = AppRoute.TRANSIT)
        )),
        "AI_MEDIA" to ("AI, Oversetter & Tekst" to listOf(
            GlassesQuickMenuItem("← Tilbake til kategorier", categoryId = "ROOT"),
            GlassesQuickMenuItem("Tale-AI (Claude / ChatGPT)", targetRoute = AppRoute.AI),
            GlassesQuickMenuItem("Conversate AI (G2→G1)", targetRoute = AppRoute.AMBIENT_AI),
            GlassesQuickMenuItem("Kamera-Syn & AI", targetRoute = AppRoute.CAMERA_VISION),
            GlassesQuickMenuItem("Live Oversetter", targetRoute = AppRoute.TRANSLATOR),
            GlassesQuickMenuItem("Møtetranskribering", targetRoute = AppRoute.MEETING),
            GlassesQuickMenuItem("Live Teksting", targetRoute = AppRoute.CAPTIONS),
            GlassesQuickMenuItem("TV-Undertekst", targetRoute = AppRoute.TV_SUBTITLES)
        )),
        "DAILY" to ("Hverdag, Varsler & Hjem" to listOf(
            GlassesQuickMenuItem("← Tilbake til kategorier", categoryId = "ROOT"),
            GlassesQuickMenuItem("Glance Dashbord", targetRoute = AppRoute.GLANCE),
            GlassesQuickMenuItem("Varsler & AI-Svar", targetRoute = AppRoute.NOTIFICATIONS),
            GlassesQuickMenuItem("Kalender-HUD", targetRoute = AppRoute.CALENDAR),
            GlassesQuickMenuItem("Bok & RSS-Leser", targetRoute = AppRoute.READER),
            GlassesQuickMenuItem("Strømpriser & Aksjer", targetRoute = AppRoute.POWER_STOCKS),
            GlassesQuickMenuItem("Media & Smart-Hjem", targetRoute = AppRoute.MEDIA_HOME),
            GlassesQuickMenuItem("G1-Mikrofon & Sjekkliste", targetRoute = AppRoute.G1_MIC),
            GlassesQuickMenuItem("Steg-Assistent", targetRoute = AppRoute.STEP_GUIDE)
        )),
        "TOOLS" to ("Trening, Verktøy & Spill" to listOf(
            GlassesQuickMenuItem("← Tilbake til kategorier", categoryId = "ROOT"),
            GlassesQuickMenuItem("Løpe- & Trenings-HUD", targetRoute = AppRoute.FITNESS_HUD),
            GlassesQuickMenuItem("Stemmer & Metronom", targetRoute = AppRoute.TUNER_METRONOME),
            GlassesQuickMenuItem("Støy- & Babymonitor", targetRoute = AppRoute.NOISE_MONITOR),
            GlassesQuickMenuItem("QR & 2FA-Koder", targetRoute = AppRoute.QR_TOTP),
            GlassesQuickMenuItem("Kode-Agent HUD", targetRoute = AppRoute.AGENT_HUB),
            GlassesQuickMenuItem("Teleprompter", targetRoute = AppRoute.TELEPROMPTER),
            GlassesQuickMenuItem("Brille-Apper & Spill", targetRoute = AppRoute.MINI_APPS),
            GlassesQuickMenuItem("Brille-Nettleser", targetRoute = AppRoute.BROWSER)
        )),
        "SYSTEM" to ("Briller, Flic & Oppsett" to listOf(
            GlassesQuickMenuItem("← Tilbake til kategorier", categoryId = "ROOT"),
            GlassesQuickMenuItem("Brille-HUD & Lysstyrke", targetRoute = AppRoute.HUD),
            GlassesQuickMenuItem("Briller & Bluetooth", targetRoute = AppRoute.DEVICES),
            GlassesQuickMenuItem("Flic-Kontroller", targetRoute = AppRoute.FLIC),
            GlassesQuickMenuItem("AI & HUD Oppsett", targetRoute = AppRoute.SETTINGS)
        ))
    )

    fun currentQuickMenuItems(): List<GlassesQuickMenuItem> {
        val cat = _activeQuickCategory.value
        return if (cat == null) rootQuickMenuItems else quickCategoryItems[cat]?.second ?: rootQuickMenuItems
    }

    fun currentQuickMenuTitle(): String {
        val cat = _activeQuickCategory.value
        return if (cat == null) "FLIC HURTIGMENY" else quickCategoryItems[cat]?.first ?: "FLIC HURTIGMENY"
    }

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
        AppRoute.GLANCE,
        AppRoute.TRANSIT,
        AppRoute.NOTIFICATIONS,
        AppRoute.CALENDAR,
        AppRoute.READER,
        AppRoute.POWER_STOCKS,
        AppRoute.FITNESS_HUD,
        AppRoute.TUNER_METRONOME,
        AppRoute.NOISE_MONITOR,
        AppRoute.QR_TOTP,
        AppRoute.AGENT_HUB,
        AppRoute.TV_SUBTITLES,
        AppRoute.CAMERA_VISION,
        AppRoute.ROAD_ALERTS,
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
                    0x17 -> {
                        val now = System.currentTimeMillis()
                        if (now - lastG1AiTouchMs > 900L) {
                            lastG1AiTouchMs = now
                            startVoiceAiFromGlassesTemple()
                        }
                    }
                    // 0x18 is sent by G1 firmware on left-temple release; let active SpeechRecognizer finish cleanly
                    0x18 -> Unit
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
            navigationManager.state
                .map { Triple(it.currentLat, it.currentLon, it.speedKmh.toInt()) }
                .distinctUntilChanged()
                .collect { (lat, lon, _) ->
                    if (_roadRadarState.value.active && lat != 0.0 && lon != 0.0) {
                        onRoadRadarLocationUpdated(lat, lon)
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
            prefs.notificationFilterFlow.collect { cfg ->
                NotificationRelayBus.updateFilterConfig(cfg)
            }
        }

        viewModelScope.launch {
            NotificationRelayBus.latestIncoming.collect { item ->
                val cfg = notificationFilter.value
                if (cfg.autoPushToG1 && !bleHub.g1Status.value.silentMode) {
                    pushNotificationToG1(item)
                }
            }
        }

        viewModelScope.launch {
            tvSubtitleHub.incomingAgentEvents.collect { evt ->
                val item = AgentWebhookEvent(
                    id = "ag_${System.currentTimeMillis()}",
                    title = evt.title,
                    status = evt.status,
                    detail = evt.detail,
                    timeLabel = secFormat.format(Date())
                )
                _agentEvents.value = (listOf(item) + _agentEvents.value).take(25)
                pushHudPayload(HudContentMode.AGENT_WEBHOOK, "${item.title} [${item.status}]", item.detail)
                if (!bleHub.g1Status.value.silentMode) {
                    sendG1CardOrText(item.status.uppercase(), item.title, item.detail)
                }
                showBanner("Agent: ${item.title} (${item.status})")
            }
        }

        if (EpubAndCalendarHelper.hasCalendarPermission(getApplication())) {
            refreshCalendarEvents(pushToG1 = false)
        }

        viewModelScope.launch {
            while (isActive) {
                refreshHudStatusClock()
                _phoneBatteryPct.value = readPhoneBatteryPct()
                delay(15_000L)
            }
        }
    }

    fun navigateTo(route: AppRoute) {
        _glassesMenuOpen.value = false
        _currentRoute.value = route
        when (route) {
            AppRoute.GLANCE -> refreshGlanceDashboard()
            AppRoute.TRANSIT -> {
                if (_transitState.value.departures.isEmpty()) refreshEnturTransit("")
                else syncTransitToHud()
            }
            AppRoute.NOTIFICATIONS -> {
                val latest = NotificationRelayBus.notifications.value.firstOrNull()
                if (latest != null) pushNotificationToG1(latest)
                else pushHudPayload(HudContentMode.NOTIFICATIONS, "Varslingsspeil", "Venter på varsler…")
            }
            AppRoute.CALENDAR -> {
                if (EpubAndCalendarHelper.hasCalendarPermission(getApplication())) {
                    refreshCalendarEvents(pushToG1 = true)
                } else {
                    pushHudPayload(HudContentMode.CALENDAR, "Kalender-HUD", "Gi kalendertilgang for neste avtale")
                }
            }
            AppRoute.READER -> syncReaderToHud()
            AppRoute.POWER_STOCKS -> {
                if (_powerSnapshot.value.currentOreKwh == null) refreshPowerAndStocks()
                else syncPowerStocksToHud()
            }
            AppRoute.FITNESS_HUD -> syncFitnessToHud(audioFitnessEngine.fitness.value)
            AppRoute.TUNER_METRONOME -> syncTunerMetronomeToHud()
            AppRoute.NOISE_MONITOR -> syncNoiseMonitorToHud(audioFitnessEngine.noise.value, false)
            AppRoute.QR_TOTP -> syncTotpToHud()
            AppRoute.AGENT_HUB -> {
                if (!tvSubtitleHub.serverState.value.isServerRunning) {
                    tvSubtitleHub.startServer()
                }
                val latest = _agentEvents.value.firstOrNull()
                if (latest != null) {
                    pushHudPayload(HudContentMode.AGENT_WEBHOOK, "${latest.title} [${latest.status}]", latest.detail)
                    sendG1CardOrText(latest.status, latest.title, latest.detail)
                } else {
                    pushHudPayload(HudContentMode.AGENT_WEBHOOK, "Kode-Agent Webhook", "Klar på port 8765")
                }
            }
            AppRoute.CAMERA_VISION -> pushHudPayload(
                HudContentMode.CAMERA_VISION,
                "Kamera-Syn • ${_cameraMode.value.label}",
                _cameraResultText.value
            )
            AppRoute.ROAD_ALERTS -> {
                navigationManager.startSensorsAndGps()
                if (_roadRadarState.value.alerts.isEmpty()) refreshRoadAlerts(pushWarningToG1 = true)
                else syncRoadRadarToHud()
            }
            AppRoute.NAVIGATION -> {
                navigationManager.startSensorsAndGps()
                maybeAutoStartRoadRadar()
                syncNavigationToGlasses()
            }
            AppRoute.BIKE_CAR_HUD -> {
                navigationManager.startSensorsAndGps()
                maybeAutoStartRoadRadar()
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
                    ?: "Conversate Pro klar (${_ambientConfig.value.profile.label})."
                pushHudPayload(HudContentMode.AMBIENT_COPILOT, "Conversate • ${_ambientConfig.value.profile.label}", latest)
                if (_ambientConfig.value.enabled) renderConversateGlassesHud()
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
        if (next) {
            _activeQuickCategory.value = null
            _glassesMenuIndex.value = 0
            _glassesMenuOpen.value = true
            renderGlassesMenu()
            showBanner("Hurtigmeny åpnet (1x: Bla • 2x: Velg • Hold: Lukk)")
        } else {
            if (_activeQuickCategory.value != null) {
                _activeQuickCategory.value = null
                _glassesMenuIndex.value = 0
                renderGlassesMenu()
                showBanner("Tilbake til kategorier")
            } else {
                _glassesMenuOpen.value = false
                navigateTo(_currentRoute.value)
                showBanner("Hurtigmeny lukket")
            }
        }
    }

    fun closeGlassesMenuCompletely() {
        _glassesMenuOpen.value = false
        _activeQuickCategory.value = null
        _glassesMenuIndex.value = 0
    }

    fun moveGlassesMenu(delta: Int) {
        val items = currentQuickMenuItems()
        if (items.isEmpty()) return
        val nextIdx = (_glassesMenuIndex.value + delta + items.size) % items.size
        _glassesMenuIndex.value = nextIdx
        renderGlassesMenu()
    }

    fun selectGlassesMenuItem() {
        val items = currentQuickMenuItems()
        val chosen = items.getOrNull(_glassesMenuIndex.value) ?: return
        when {
            chosen.categoryId == "ROOT" -> {
                _activeQuickCategory.value = null
                _glassesMenuIndex.value = 0
                renderGlassesMenu()
            }
            chosen.categoryId != null -> {
                _activeQuickCategory.value = chosen.categoryId
                _glassesMenuIndex.value = 1.coerceAtMost(currentQuickMenuItems().lastIndex)
                renderGlassesMenu()
            }
            chosen.actionTag == "VOICE_AI" -> {
                closeGlassesMenuCompletely()
                navigateTo(AppRoute.AI)
                toggleVoiceAiListening()
            }
            chosen.targetRoute != null -> {
                closeGlassesMenuCompletely()
                navigateTo(chosen.targetRoute)
                showBanner("Åpnet ${chosen.title}")
            }
        }
    }

    fun selectQuickMenuIndex(index: Int) {
        val items = currentQuickMenuItems()
        if (index !in items.indices) return
        _glassesMenuIndex.value = index
        selectGlassesMenuItem()
    }

    private fun renderGlassesMenu() {
        val items = currentQuickMenuItems()
        val idx = _glassesMenuIndex.value.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val labels = items.map { it.title }
        val hudLines = labels.mapIndexed { i, title ->
            if (i == idx) "▶ $title" else "  $title"
        }.joinToString("\n")
        pushHudPayload(
            HudContentMode.DASHBOARD,
            "${currentQuickMenuTitle()} (1x Bla • 2x Velg)",
            hudLines
        )

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderGlassesMenuBmp(labels, idx)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            val windowStart = (idx - 1).coerceIn(0, (labels.size - 3).coerceAtLeast(0))
            val slice = labels.drop(windowStart).take(3).mapIndexed { off, name ->
                val actual = windowStart + off
                if (actual == idx) "▶ $name" else "  $name"
            }.joinToString("\n")
            bleHub.sendHudTextToG1("${currentQuickMenuTitle()}:\n$slice")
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

    fun getFlicHintsForCurrentState(
        route: AppRoute = _currentRoute.value,
        menuOpen: Boolean = _glassesMenuOpen.value,
        quickCategory: String? = _activeQuickCategory.value,
        mapping: FlicMapping = flicMapping.value
    ): FlicScreenHints {
        if (menuOpen) {
            return FlicScreenHints(
                singleLabel = "Neste valg",
                doubleLabel = "Åpne valgt",
                holdLabel = if (quickCategory != null) "Tilbake" else "Lukk meny"
            )
        }
        if (mapping.singleClick != FlicAction.CYCLE_NEXT ||
            mapping.doubleClick != FlicAction.SELECT_ACTIVATE ||
            mapping.hold != FlicAction.OPEN_GLASSES_MENU
        ) {
            return FlicScreenHints(
                singleLabel = mapping.singleClick.label,
                doubleLabel = mapping.doubleClick.label,
                holdLabel = mapping.hold.label
            )
        }
        return when (route) {
            AppRoute.MENU -> FlicScreenHints("Neste kort", "Åpne valgt", "Hurtigmeny")
            AppRoute.GLANCE -> FlicScreenHints("Oppdater Glance", "Les alt høyt", "Hurtigmeny")
            AppRoute.AI -> FlicScreenHints(
                if (aiGlassesPages.size > 1) "Neste side / Snakk" else "Snakk med AI",
                "Les svar høyt",
                "Hurtigmeny"
            )
            AppRoute.AMBIENT_AI -> FlicScreenHints(
                "AI Cue / Begrep nå",
                if (_ambientConfig.value.enabled) "Avslutt & Oppsummer" else "Start Conversate",
                "Hurtigmeny"
            )
            AppRoute.NAVIGATION -> FlicScreenHints("Neste steg", "Les høyt", "Hurtigmeny")
            AppRoute.BIKE_CAR_HUD -> FlicScreenHints("Synk HUD", "Nullstill tripp", "Hurtigmeny")
            AppRoute.ROAD_ALERTS -> FlicScreenHints("Oppdater radar", "Radar På/Av", "Hurtigmeny")
            AppRoute.CAMERA_VISION -> FlicScreenHints("Ta bilde / Syn", "Bytt modus", "Hurtigmeny")
            AppRoute.TRANSIT -> FlicScreenHints("Oppdater Entur", "Les avgang", "Hurtigmeny")
            AppRoute.NOTIFICATIONS -> FlicScreenHints("AI hurtigsvar", "Send svar", "Hurtigmeny")
            AppRoute.CALENDAR -> FlicScreenHints("Oppdater møter", "Les møte", "Hurtigmeny")
            AppRoute.READER -> FlicScreenHints("Neste side", "Forrige side", "Hurtigmeny")
            AppRoute.POWER_STOCKS -> FlicScreenHints("Oppdater priser", "Bytt region", "Hurtigmeny")
            AppRoute.FITNESS_HUD -> FlicScreenHints("Ny runde (Lap)", "Start/Pause", "Hurtigmeny")
            AppRoute.TUNER_METRONOME -> FlicScreenHints("Metronom På/Av", "Stemmer På/Av", "Hurtigmeny")
            AppRoute.NOISE_MONITOR -> FlicScreenHints("Øk dB-grense", "Start/Stopp", "Hurtigmeny")
            AppRoute.QR_TOTP -> FlicScreenHints("Neste 2FA", "Synk til G1", "Hurtigmeny")
            AppRoute.AGENT_HUB -> FlicScreenHints("Send test", "Server På/Av", "Hurtigmeny")
            AppRoute.TRANSLATOR -> FlicScreenHints("Les høyt", "Start/Pause lytte", "Hurtigmeny")
            AppRoute.STEP_GUIDE -> FlicScreenHints("Neste steg", "Timer / Les", "Hurtigmeny")
            AppRoute.MEDIA_HOME -> FlicScreenHints("Neste scene", "Kjør scene/Play", "Hurtigmeny")
            AppRoute.G1_MIC -> FlicScreenHints("Kryss av punkt", "Dikter punkt", "Hurtigmeny")
            AppRoute.MEETING -> FlicScreenHints("Stjernemerk ★", "Opptak På/Av", "Hurtigmeny")
            AppRoute.MINI_APPS -> FlicScreenHints("Hopp / Handling", "Pause / Neste", "Hurtigmeny")
            AppRoute.BROWSER -> FlicScreenHints("Neste side", "Oppsummer AI", "Hurtigmeny")
            AppRoute.TELEPROMPTER -> FlicScreenHints("Neste blokk", "Play/Pause", "Hurtigmeny")
            AppRoute.CAPTIONS -> FlicScreenHints("Les siste høyt", "Teksting På/Av", "Hurtigmeny")
            AppRoute.TV_SUBTITLES -> FlicScreenHints("Start/Pause TV", "Synk / Server", "Hurtigmeny")
            AppRoute.HUD -> FlicScreenHints("Speilvend HUD", "Les HUD høyt", "Hurtigmeny")
            AppRoute.DEVICES -> FlicScreenHints("Skann BLE", "Auto-koble", "Hurtigmeny")
            AppRoute.FLIC -> FlicScreenHints("Test neste", "Tilbake til meny", "Hurtigmeny")
            AppRoute.SETTINGS -> FlicScreenHints("Bytt BMP/Tekst", "Inverter glass", "Hurtigmeny")
        }
    }

    fun runFlicAction(action: FlicAction) {
        when (action) {
            FlicAction.CYCLE_NEXT -> handleCycleNext()
            FlicAction.SELECT_ACTIVATE -> handleSelectActivate()
            FlicAction.OPEN_GLASSES_MENU -> toggleGlassesMenu()
            FlicAction.TALK_TO_AI -> {
                closeGlassesMenuCompletely()
                if (_currentRoute.value != AppRoute.AI && _currentRoute.value != AppRoute.AMBIENT_AI) {
                    navigateTo(AppRoute.AI)
                }
                toggleVoiceAiListening()
            }
            FlicAction.GO_BACK_MENU -> {
                closeGlassesMenuCompletely()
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
            AppRoute.AMBIENT_AI -> requestAmbientSuggestionNow(forceEvenIfEmpty = true)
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
                if (aiGlassesPages.size > 1 && aiGlassesPageIdx + 1 < aiGlassesPages.size) {
                    stepAiGlassesPage(1)
                } else {
                    toggleVoiceAiListening()
                }
            }
            AppRoute.GLANCE -> refreshGlanceDashboard()
            AppRoute.TRANSIT -> refreshEnturTransit("")
            AppRoute.NOTIFICATIONS -> {
                val latest = NotificationRelayBus.notifications.value.firstOrNull()
                if (latest != null) generateNotificationAiReply(latest)
            }
            AppRoute.CALENDAR -> refreshCalendarEvents(pushToG1 = true)
            AppRoute.READER -> stepReaderPage(1)
            AppRoute.POWER_STOCKS -> refreshPowerAndStocks()
            AppRoute.FITNESS_HUD -> recordFitnessLap()
            AppRoute.TUNER_METRONOME -> toggleMetronome(playClick = true)
            AppRoute.NOISE_MONITOR -> {
                val cur = audioFitnessEngine.noise.value.thresholdDb
                val next = if (cur >= 85) 55 else cur + 5
                setNoiseThreshold(next)
                showBanner("Støygrense satt til $next dB")
            }
            AppRoute.QR_TOTP -> {
                val list = totpAccounts.value
                if (list.isNotEmpty()) selectTotpAccount((_selectedTotpIndex.value + 1) % list.size)
            }
            AppRoute.AGENT_HUB -> sendTestAgentWebhook()
            AppRoute.ROAD_ALERTS -> refreshRoadAlerts(pushWarningToG1 = true)
            AppRoute.TV_SUBTITLES -> {
                when (_tvMode.value) {
                    TvSubtitleMode.SRT_PLAYER -> toggleSrtPlayback()
                    TvSubtitleMode.ANDROID_TV_SENDER -> sendTestTvSubtitle(tvTargetIp.value)
                    TvSubtitleMode.PHONE_RECEIVER -> toggleTvAudioListening()
                }
            }
            AppRoute.CAPTIONS -> {
                val last = _captionHistory.value.lastOrNull()
                if (!last.isNullOrBlank()) voiceEngine.speak(last, aiConfig.value.speechLocaleTag)
                else toggleLiveCaptions()
            }
            AppRoute.HUD -> runFlicAction(FlicAction.TOGGLE_HUD_MIRROR)
            AppRoute.DEVICES -> {
                if (bleHub.isScanning.value) bleHub.stopScan() else bleHub.startScan()
                showBanner(if (bleHub.isScanning.value) "BLE-skann aktivert" else "Stoppet skann")
            }
            AppRoute.FLIC -> showBanner("Hold Flic inne for å åpne Hurtigmenyen fra hvor som helst!")
            AppRoute.SETTINGS -> {
                val nextBmp = !hudSettings.value.useG1BmpGraphics
                saveHudSettings(hudSettings.value.copy(useG1BmpGraphics = nextBmp))
                showBanner(if (nextBmp) "G1 Grafikk-HUD (BMP) aktivert" else "G1 Ren Tekst-modus aktivert")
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
            AppRoute.GLANCE -> {
                val msg = _hudProjection.value.bodyText
                voiceEngine.speak(msg, aiConfig.value.speechLocaleTag)
            }
            AppRoute.TRANSIT -> {
                val first = _transitState.value.departures.firstOrNull()
                if (first != null) {
                    voiceEngine.speak(
                        "Neste er ${first.lineCode} mot ${first.destination} om ${first.minutesUntil} minutter",
                        aiConfig.value.speechLocaleTag
                    )
                }
            }
            AppRoute.NOTIFICATIONS -> {
                val latest = NotificationRelayBus.notifications.value.firstOrNull()
                val reply = latest?.aiSuggestedReply
                if (latest != null && !reply.isNullOrBlank()) {
                    sendNotificationReply(latest.key, reply)
                }
            }
            AppRoute.CALENDAR -> {
                val next = _calendarEvents.value.firstOrNull()
                if (next != null) {
                    voiceEngine.speak("Neste avtale: ${next.title} ${next.timeRangeLabel}", aiConfig.value.speechLocaleTag)
                }
            }
            AppRoute.READER -> stepReaderPage(-1)
            AppRoute.POWER_STOCKS -> {
                val idx = (powerRegion.value.ordinal + 1) % PowerPriceRegion.entries.size
                selectPowerRegion(PowerPriceRegion.entries[idx])
            }
            AppRoute.FITNESS_HUD -> toggleFitnessSession()
            AppRoute.TUNER_METRONOME -> toggleGuitarTuner()
            AppRoute.NOISE_MONITOR -> toggleNoiseMonitor()
            AppRoute.QR_TOTP -> syncTotpToHud()
            AppRoute.AGENT_HUB -> {
                if (!tvSubtitleHub.serverState.value.isServerRunning) tvSubtitleHub.startServer()
                else tvSubtitleHub.stopServer()
            }
            AppRoute.ROAD_ALERTS -> toggleRoadRadar()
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
            AppRoute.AI -> {
                val lastAi = _messages.value.lastOrNull { !it.isUser }?.text.orEmpty()
                if (lastAi.isNotBlank()) {
                    voiceEngine.speak(lastAi, aiConfig.value.speechLocaleTag)
                } else {
                    toggleVoiceAiListening()
                }
            }
            AppRoute.TELEPROMPTER -> toggleTeleprompterPlay()
            AppRoute.CAPTIONS -> toggleLiveCaptions()
            AppRoute.TV_SUBTITLES -> {
                when (_tvMode.value) {
                    TvSubtitleMode.SRT_PLAYER -> nudgeSrtOffsetMs(500L)
                    TvSubtitleMode.ANDROID_TV_SENDER -> toggleTvSenderActive(!TvSenderBus.state.value.senderActive)
                    TvSubtitleMode.PHONE_RECEIVER -> toggleTvWifiServer()
                }
            }
            AppRoute.HUD -> runFlicAction(FlicAction.READ_HUD_ALOUD)
            AppRoute.DEVICES -> {
                bleHub.autoConnectBondedDevices()
                showBanner("Auto-kobler kjente G1 / Flic-enheter…")
            }
            AppRoute.FLIC -> navigateTo(AppRoute.MENU)
            AppRoute.SETTINGS -> {
                val nextInv = !hudSettings.value.invertG1Bmp
                saveHudSettings(hudSettings.value.copy(invertG1Bmp = nextInv))
                showBanner(if (nextInv) "Invertert glass (grønn tekst)" else "Standard polaritet")
            }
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
        val st = navigationManager.state.value
        val step = st.steps.getOrNull(st.currentStepIndex)
        val radar = _roadRadarState.value
        val nearestAlert = radar.activeWarning ?: radar.alerts.firstOrNull()
        val radarTag = nearestAlert?.let {
            val d = if (it.distanceMeters < 1000) "${it.distanceMeters}m" else String.format(Locale.US, "%.1fkm", it.distanceMeters / 1000f)
            " • ${it.type.shortBadge} $d"
        }.orEmpty()
        val limitTag = radar.currentSpeedLimitKmh?.let { " • Grense $it" }.orEmpty()
        pushHudPayload(HudContentMode.NAVIGATION, "$title$limitTag", "$body$radarTag")

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderNavigationBmp(
                arrowSymbol = step?.arrowSymbol ?: "↑",
                instruction = step?.instruction ?: "Søk mål for rute",
                distanceMeters = step?.distanceMeters ?: 0,
                stepIndex = st.currentStepIndex,
                totalSteps = st.steps.size.coerceAtLeast(1),
                headingDeg = st.headingDegrees,
                destinationName = st.destinationName.ifBlank { "Klar" },
                speedKmh = st.speedKmh.toInt(),
                speedLimitKmh = radar.currentSpeedLimitKmh,
                nearestAlertBadge = nearestAlert?.type?.shortBadge,
                nearestAlertDistMeters = nearestAlert?.distanceMeters,
                isSlipperyRisk = radar.isSlipperyRisk
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$title$limitTag\n$body$radarTag")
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

    // --- Always-Listening Ambient AI Co-Pilot / Even G2 Conversate Pro ---
    fun toggleAmbientEnabled() {
        val next = !_ambientConfig.value.enabled
        _ambientConfig.value = _ambientConfig.value.copy(enabled = next)
        if (next) {
            stopOtherMicModes(exceptAmbient = true)
            startConversateTimer()
            startAmbientListenLoop()
            val banner = "Conversate Pro aktiv (${_ambientConfig.value.profile.label})"
            showBanner(banner)
            renderConversateGlassesHud(
                overrideCaption = "Conversate aktiv — snakk naturlig…"
            )
        } else {
            resumeAmbientAfterVoiceAi = false
            conversateTimerJob?.cancel()
            voiceEngine.stopListening()
            if (_conversateEntries.value.isNotEmpty() && _conversateSummary.value == null) {
                generateConversateSummaryNow(saveSession = true)
                showBanner("Conversate avsluttet — lager AI-sammendrag…")
            } else {
                showBanner("Conversate pauset")
            }
        }
    }

    private fun startConversateTimer() {
        conversateTimerJob?.cancel()
        conversateTimerJob = viewModelScope.launch {
            while (isActive && _ambientConfig.value.enabled) {
                delay(1000L)
                _conversateElapsedSec.value += 1
            }
        }
    }

    fun updateAmbientConfig(config: AmbientConfig) {
        val keepEnabled = _ambientConfig.value.enabled
        val updated = config.copy(enabled = keepEnabled)
        _ambientConfig.value = updated
        viewModelScope.launch {
            prefs.saveAmbientConfig(updated)
        }
        if (keepEnabled) {
            if (updated.hideGlassesDisplay) {
                bleHub.clearG1Display()
            } else {
                renderConversateGlassesHud()
            }
        }
    }

    fun toggleConversateEntryStar(entryId: String) {
        _conversateEntries.value = _conversateEntries.value.map {
            if (it.id == entryId) it.copy(isStarred = !it.isStarred) else it
        }
    }

    fun startNewConversateSession() {
        _ambientTranscriptBuffer.value = emptyList()
        _ambientInsights.value = emptyList()
        _conversateEntries.value = emptyList()
        _conversateSummary.value = null
        _activeConversateCue.value = null
        _conversateElapsedSec.value = 0
        lastAnalyzedBufferSize = 0
        showBanner("Ny Conversate-sesjon klar")
        if (_ambientConfig.value.enabled) {
            renderConversateGlassesHud(overrideCaption = "Ny sesjon startet…")
        }
    }

    fun loadSavedConversateSession(session: ConversateSessionRecord) {
        if (_ambientConfig.value.enabled) {
            _ambientConfig.value = _ambientConfig.value.copy(enabled = false)
            conversateTimerJob?.cancel()
            voiceEngine.stopListening()
        }
        _conversateEntries.value = session.transcript
        _ambientTranscriptBuffer.value = session.transcript.map { it.originalText }.takeLast(14)
        _ambientInsights.value = session.cues
        _conversateSummary.value = session.summary
        _activeConversateCue.value = session.cues.lastOrNull()
        showBanner("Åpnet sesjon: ${session.title}")
    }

    fun deleteSavedConversateSession(sessionId: String) {
        viewModelScope.launch {
            val remaining = conversateSessions.value.filterNot { it.id == sessionId }
            prefs.saveConversateSessions(remaining)
            showBanner("Slettet lagret sesjon")
        }
    }

    fun generateConversateSummaryNow(saveSession: Boolean = true) {
        val entries = _conversateEntries.value
        val cues = _ambientInsights.value
        if (entries.isEmpty() && cues.isEmpty()) {
            showBanner("Ingen samtale å oppsummere ennå")
            return
        }
        val transcriptStr = entries.joinToString("\n") { e ->
            val mark = if (e.isStarred) "[VIKTIG] " else ""
            "[${e.timeLabel}] $mark${e.originalText}"
        }
        val cuesStr = cues.joinToString("\n") { c ->
            "[${c.category.badge}] ${c.headline}: ${c.text}"
        }
        val cfg = _ambientConfig.value

        viewModelScope.launch {
            _conversateSummarizing.value = true
            val summary = aiRepository.generateConversateSummary(
                transcript = transcriptStr,
                prepNotes = cfg.prepNotes,
                cuesText = cuesStr,
                config = aiConfig.value
            ).copy(generatedAtLabel = timeFormat.format(Date()))
            _conversateSummary.value = summary
            _conversateSummarizing.value = false

            if (saveSession) {
                val firstTopic = summary.keyTopics.firstOrNull()
                    ?: entries.firstOrNull()?.originalText?.take(34)
                    ?: "Conversate-samtale"
                val sec = _conversateElapsedSec.value
                val durLabel = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                val record = ConversateSessionRecord(
                    id = "conv_${System.currentTimeMillis()}",
                    title = firstTopic,
                    dateTimeLabel = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date()),
                    durationLabel = durLabel,
                    transcript = entries,
                    cues = cues,
                    summary = summary
                )
                val updatedList = (listOf(record) + conversateSessions.value).take(15)
                prefs.saveConversateSessions(updatedList)
            }

            if (!cfg.hideGlassesDisplay) {
                sendG1AiResponse(
                    tag = "CONVERSATE REC",
                    title = "AI-Sammendrag klart",
                    fullText = summary.overview,
                    fromEvenAiGesture = false,
                    autoCyclePages = true
                )
            }
            showBanner("Conversate AI-sammendrag & Cue List lagret")
        }
    }

    private fun startAmbientListenLoop() {
        if (!_ambientConfig.value.enabled) return
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            continuousCaptionMode = true,
            onPartial = { partial ->
                val cfg = _ambientConfig.value
                if (_currentRoute.value == AppRoute.AMBIENT_AI) {
                    pushHudPayload(
                        HudContentMode.AMBIENT_COPILOT,
                        "Conversate (${cfg.profile.label})",
                        partial
                    )
                }
                val now = System.currentTimeMillis()
                if (cfg.showLiveCaptionsOnGlasses &&
                    !cfg.hideGlassesDisplay &&
                    _activeConversateCue.value == null &&
                    now - lastConversatePartialPushMs >= 550L
                ) {
                    lastConversatePartialPushMs = now
                    renderConversateGlassesHud(overrideCaption = partial)
                }
            },
            onSilenceRestart = { startAmbientListenLoop() },
            onFinalResult = { heard ->
                val updated = (_ambientTranscriptBuffer.value + heard).takeLast(14)
                _ambientTranscriptBuffer.value = updated

                val entryId = "ce_${System.currentTimeMillis()}"
                val entry = ConversateTranscriptEntry(
                    id = entryId,
                    timeLabel = secFormat.format(Date()),
                    originalText = heard
                )
                _conversateEntries.value = (_conversateEntries.value + entry).takeLast(150)

                val cfg = _ambientConfig.value
                if (cfg.liveTranslationEnabled) {
                    viewModelScope.launch {
                        when (val tr = aiRepository.translateText(
                            text = heard,
                            sourceLang = "Automatisk",
                            targetLang = cfg.targetLanguage.label,
                            config = aiConfig.value
                        )) {
                            is AiResult.Success -> {
                                val translated = tr.text.trim()
                                _conversateEntries.value = _conversateEntries.value.map {
                                    if (it.id == entryId) it.copy(translatedText = translated) else it
                                }
                                if (cfg.enabled && !cfg.hideGlassesDisplay && cfg.showLiveCaptionsOnGlasses) {
                                    renderConversateGlassesHud(
                                        overrideCaption = heard,
                                        overrideTranslation = translated
                                    )
                                }
                            }
                            is AiResult.Error -> Unit
                        }
                    }
                } else if (cfg.showLiveCaptionsOnGlasses && !cfg.hideGlassesDisplay && _activeConversateCue.value == null) {
                    renderConversateGlassesHud(overrideCaption = heard)
                }

                val isDirect = looksLikeDirectQuestion(heard)
                val now = System.currentTimeMillis()
                val cooldownElapsed = now - lastAmbientSuggestionTimeMs >=
                    (cfg.suggestionCooldownSec * 1000L)

                if (isDirect) {
                    lastAmbientSuggestionTimeMs = now
                    lastAnalyzedBufferSize = updated.size
                    askAmbientDirectQuestion(heard)
                } else if (cooldownElapsed && updated.size > lastAnalyzedBufferSize) {
                    requestAmbientSuggestionNow(forceEvenIfEmpty = false)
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

    private fun renderConversateGlassesHud(
        overrideCaption: String? = null,
        overrideTranslation: String? = null
    ) {
        val cfg = _ambientConfig.value
        if (cfg.hideGlassesDisplay) return

        val cue = if (cfg.showAiCuesOnGlasses) _activeConversateCue.value else null
        val lastEntry = _conversateEntries.value.lastOrNull()
        val liveCap = if (cfg.showLiveCaptionsOnGlasses) {
            overrideCaption ?: lastEntry?.originalText.orEmpty()
        } else ""
        val transCap = if (cfg.showLiveCaptionsOnGlasses && cfg.liveTranslationEnabled) {
            overrideTranslation ?: lastEntry?.translatedText
        } else null

        val sec = _conversateElapsedSec.value
        val dur = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderConversateBmp(
                cueBadge = cue?.category?.badge ?: if (cfg.liveTranslationEnabled) "OVERS." else "LIVE",
                cueHeadline = cue?.headline.orEmpty(),
                cueBody = cue?.text.orEmpty(),
                liveCaption = liveCap,
                translatedCaption = transCap,
                durationLabel = dur,
                isListening = cfg.enabled,
                proMode = cfg.proModeEnabled
            )
            bleHub.sendHudBmpToG1(
                EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp),
                exitEvenAiFirst = lastVoiceWasFromG1
            )
        } else {
            val textOut = buildString {
                if (cue != null) {
                    appendLine("[${cue.category.badge}] ${cue.headline}: ${cue.text}")
                }
                if (transCap != null) {
                    append("→ $transCap")
                } else if (liveCap.isNotBlank()) {
                    append(liveCap)
                }
            }.trim().ifBlank { "Conversate Pro klar" }
            bleHub.sendHudTextToG1(textOut, exitMicFirst = lastVoiceWasFromG1)
        }
    }

    private fun triggerCueOverlayOnGlasses(insight: AmbientInsight) {
        _activeConversateCue.value = insight
        conversateCueFadeJob?.cancel()
        if (_ambientConfig.value.showAiCuesOnGlasses && !_ambientConfig.value.hideGlassesDisplay) {
            renderConversateGlassesHud()
            // Like Even G2, fade the AI Cue card back to live captions after ~9s if still listening
            conversateCueFadeJob = viewModelScope.launch {
                delay(9000L)
                if (_activeConversateCue.value?.id == insight.id) {
                    _activeConversateCue.value = null
                    if (_ambientConfig.value.enabled && _ambientConfig.value.showLiveCaptionsOnGlasses) {
                        renderConversateGlassesHud()
                    }
                }
            }
        }
    }

    fun requestAmbientSuggestionNow(forceEvenIfEmpty: Boolean = true) {
        val buffer = _ambientTranscriptBuffer.value
        if (buffer.isEmpty() && !forceEvenIfEmpty) {
            showBanner("Snakk litt først så Conversate hører konteksten")
            return
        }
        lastAmbientSuggestionTimeMs = System.currentTimeMillis()
        lastAnalyzedBufferSize = buffer.size
        val windowText = if (buffer.isNotEmpty()) {
            buffer.takeLast(8).joinToString("\n")
        } else {
            "Samtalen har akkurat startet (bruk eventuelle Prep Notes eller gi et friskt Conversate AI Cue)."
        }
        val cfg = _ambientConfig.value

        viewModelScope.launch {
            _ambientThinking.value = true
            val directPrompt = if (buffer.isEmpty()) {
                when (cfg.profile) {
                    AmbientContextProfile.STANDUP_GROV ->
                        "Kjør en kort, sykt morsom og litt grov norsk stand-up åpning på 2 setninger!"
                    AmbientContextProfile.FACTS_TRIVIA ->
                        "Gi meg ett overraskende, sprøtt ekte fakta på 2 korte setninger!"
                    else ->
                        if (cfg.prepNotes.isNotBlank()) "Gi et skarpt samtaleforslag eller nøkkelpunkt basert på Prep Notes!"
                        else "Kom med én frisk blanding av fakta, begrep eller samtaleforslag på 2 korte setninger!"
                }
            } else null

            when (val res = aiRepository.analyzeAmbientConversation(
                transcriptWindow = windowText,
                profile = cfg.profile,
                customContextNote = cfg.customContextNote,
                directQuestion = directPrompt,
                config = aiConfig.value,
                prepNotes = cfg.prepNotes,
                proMode = cfg.proModeEnabled
            )) {
                is AiResult.Success -> {
                    val clean = res.text.trim()
                    if (!clean.equals("INGEN", ignoreCase = true) && clean.isNotBlank()) {
                        val (cat, headline, body) = ConversateCueParser.parse(clean, cfg.profile)
                        val insight = AmbientInsight(
                            id = "ins_${System.currentTimeMillis()}",
                            timeLabel = timeFormat.format(Date()),
                            text = body,
                            isDirectReply = false,
                            providerLabel = res.providerLabel,
                            category = cat,
                            headline = headline
                        )
                        _ambientInsights.value = (_ambientInsights.value + insight).takeLast(40)
                        pushHudPayload(HudContentMode.AMBIENT_COPILOT, "${cat.badge} • $headline", body)
                        triggerCueOverlayOnGlasses(insight)
                        if (cfg.speakSuggestions) {
                            voiceEngine.speak(body, aiConfig.value.speechLocaleTag)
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
        val windowText = _ambientTranscriptBuffer.value.takeLast(8).joinToString("\n")
        val cfg = _ambientConfig.value

        viewModelScope.launch {
            _ambientThinking.value = true
            when (val res = aiRepository.analyzeAmbientConversation(
                transcriptWindow = windowText,
                profile = cfg.profile,
                customContextNote = cfg.customContextNote,
                directQuestion = cleanQ,
                config = aiConfig.value,
                prepNotes = cfg.prepNotes,
                proMode = cfg.proModeEnabled
            )) {
                is AiResult.Success -> {
                    val (cat, headline, body) = ConversateCueParser.parse(res.text, cfg.profile)
                    val insight = AmbientInsight(
                        id = "ans_${System.currentTimeMillis()}",
                        timeLabel = timeFormat.format(Date()),
                        text = body,
                        isDirectReply = true,
                        providerLabel = res.providerLabel,
                        category = cat,
                        headline = headline
                    )
                    _ambientInsights.value = (_ambientInsights.value + insight).takeLast(40)
                    pushHudPayload(HudContentMode.AMBIENT_COPILOT, "${cat.badge} • $headline", body)
                    triggerCueOverlayOnGlasses(insight)
                    lastVoiceWasFromG1 = false
                    if (aiConfig.value.ttsEnabled || cfg.speakSuggestions) {
                        voiceEngine.speak(body, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> showBanner(res.message)
            }
            _ambientThinking.value = false
            maybeResumeAmbientAfterDirectVoice()
        }
    }

    private fun looksLikeDirectQuestion(text: String): Boolean {
        val l = text.lowercase()
        return "?" in l ||
            "claude" in l ||
            "hei ai" in l ||
            "hey ai" in l ||
            "stand up" in l ||
            "stand-up" in l ||
            "standup" in l ||
            "grov" in l ||
            "vits" in l ||
            "roast" in l ||
            "fakta" in l ||
            "fact" in l ||
            "forslag" in l ||
            "fortell" in l ||
            "lag en historie" in l ||
            l.startsWith("hva ") ||
            l.startsWith("hvem ") ||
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
        audioFitnessEngine.stopAudioCapture()
    }

    private fun maybeResumeAmbientAfterDirectVoice() {
        if (resumeAmbientAfterVoiceAi && _ambientConfig.value.enabled) {
            resumeAmbientAfterVoiceAi = false
            viewModelScope.launch {
                delay(450L)
                if (_ambientConfig.value.enabled && !voiceEngine.isListening.value) {
                    startAmbientListenLoop()
                }
            }
        }
    }

    private fun startVoiceAiFromGlassesTemple() {
        lastVoiceWasFromG1 = true
        if (_ambientConfig.value.enabled) {
            resumeAmbientAfterVoiceAi = true
            voiceEngine.stopListening()
        } else {
            stopOtherMicModes()
        }
        if (_currentRoute.value != AppRoute.AI && _currentRoute.value != AppRoute.AMBIENT_AI) {
            navigateTo(AppRoute.AI)
        }
        pushHudPayload(HudContentMode.AI_RESPONSE, "Brillestang lytter…", "Snakk spørsmålet ditt nå")
        bleHub.sendHudTextToG1(
            text = "LYTTER… Snakk spørsmålet nå",
            page = 1,
            totalPages = 1,
            screenStatus = EvenG1Protocol.SCREEN_STATUS_AI_DISPLAYING,
            exitMicFirst = true
        )
        showBanner("Venstre brillestang aktiv — still spørsmålet ditt nå")
        voiceEngine.startListening(
            localeTag = aiConfig.value.speechLocaleTag,
            onPartial = { partial ->
                pushHudPayload(HudContentMode.AI_RESPONSE, "Lytter (G1)…", partial)
                bleHub.sendHudTextToG1(
                    text = partial,
                    page = 1,
                    totalPages = 1,
                    screenStatus = EvenG1Protocol.SCREEN_STATUS_AI_DISPLAYING,
                    exitMicFirst = false
                )
            },
            onFinalResult = { finalText ->
                if (handleConversateWakeCommand(finalText)) return@startListening
                if (_currentRoute.value == AppRoute.AMBIENT_AI) {
                    askAmbientDirectQuestion(finalText)
                } else {
                    sendAiMessage(finalText)
                }
            }
        )
    }

    private fun handleConversateWakeCommand(spoken: String): Boolean {
        val l = spoken.lowercase()
        val wantsConversate = ("conversate" in l || "konverser" in l) &&
            ("start" in l || "åpne" in l || "open" in l || "hey even" in l || "hei even" in l)
        if (!wantsConversate) return false
        lastVoiceWasFromG1 = false
        resumeAmbientAfterVoiceAi = false
        navigateTo(AppRoute.AMBIENT_AI)
        if (!_ambientConfig.value.enabled) {
            toggleAmbientEnabled()
        }
        return true
    }

    // --- Voice & AI ---
    fun toggleVoiceAiListening() {
        if (voiceEngine.isListening.value && !resumeAmbientAfterVoiceAi) {
            voiceEngine.stopListening()
            lastVoiceWasFromG1 = false
        } else {
            lastVoiceWasFromG1 = false
            if (_ambientConfig.value.enabled) {
                resumeAmbientAfterVoiceAi = true
                voiceEngine.stopListening()
            } else {
                stopOtherMicModes()
            }
            bleHub.sendHudTextToG1(
                text = "LYTTER… Snakk nå",
                page = 1,
                totalPages = 1,
                screenStatus = EvenG1Protocol.SCREEN_STATUS_AI_DISPLAYING
            )
            voiceEngine.startListening(
                localeTag = aiConfig.value.speechLocaleTag,
                onPartial = { partial ->
                    pushHudPayload(HudContentMode.AI_RESPONSE, "Lytter…", partial)
                },
                onFinalResult = { finalText ->
                    if (handleConversateWakeCommand(finalText)) return@startListening
                    sendAiMessage(finalText)
                }
            )
        }
    }

    fun sendAiMessage(userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty()) {
            maybeResumeAmbientAfterDirectVoice()
            return
        }

        val triggeredFromG1 = lastVoiceWasFromG1
        lastVoiceWasFromG1 = false

        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        val updatedHistory = _messages.value + userMsg
        _messages.value = updatedHistory
        _aiUiState.value = AiUiState.Thinking
        pushHudPayload(HudContentMode.AI_RESPONSE, "Tenker…", clean)
        bleHub.sendHudTextToG1(
            text = "Tenker på: ${clean.take(70)}…",
            page = 1,
            totalPages = 1,
            screenStatus = EvenG1Protocol.SCREEN_STATUS_AI_DISPLAYING,
            exitMicFirst = triggeredFromG1
        )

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
                    sendG1AiResponse(
                        tag = "TALE-AI",
                        title = result.providerLabel,
                        fullText = result.text,
                        fromEvenAiGesture = triggeredFromG1,
                        autoCyclePages = true
                    )
                    if (aiConfig.value.ttsEnabled) {
                        voiceEngine.speak(result.text, aiConfig.value.speechLocaleTag)
                    }
                }
                is AiResult.Error -> {
                    _aiUiState.value = AiUiState.Error(result.message)
                    pushHudPayload(HudContentMode.AI_RESPONSE, "AI-feil", result.message)
                    sendG1AiResponse(
                        tag = "AI-FEIL",
                        title = "Tilkoblingsfeil",
                        fullText = result.message,
                        fromEvenAiGesture = triggeredFromG1,
                        autoCyclePages = false
                    )
                }
            }
            maybeResumeAmbientAfterDirectVoice()
        }
    }

    private fun sendG1AiResponse(
        tag: String,
        title: String,
        fullText: String,
        fromEvenAiGesture: Boolean,
        autoCyclePages: Boolean
    ) {
        aiPageAutoJob?.cancel()
        val pages = paginateTextForGlasses(fullText, charsPerPage = 135)
        aiGlassesPages = pages
        aiGlassesPageIdx = 0
        aiGlassesTag = tag
        aiGlassesTitle = title

        pushAiPageToGlasses(pageIdx = 0, exitEvenAiFirst = fromEvenAiGesture)

        if (autoCyclePages && pages.size > 1) {
            aiPageAutoJob = viewModelScope.launch {
                for (nextPage in 1 until pages.size) {
                    delay(5_500L)
                    aiGlassesPageIdx = nextPage
                    pushAiPageToGlasses(pageIdx = nextPage, exitEvenAiFirst = false)
                }
            }
        }
    }

    private fun stepAiGlassesPage(delta: Int) {
        if (aiGlassesPages.isEmpty()) return
        aiPageAutoJob?.cancel()
        aiGlassesPageIdx = (aiGlassesPageIdx + delta + aiGlassesPages.size) % aiGlassesPages.size
        pushAiPageToGlasses(pageIdx = aiGlassesPageIdx, exitEvenAiFirst = false)
    }

    private fun pushAiPageToGlasses(pageIdx: Int, exitEvenAiFirst: Boolean) {
        val pages = aiGlassesPages
        if (pages.isEmpty()) return
        val safeIdx = pageIdx.coerceIn(0, pages.lastIndex)
        val pageText = pages[safeIdx]
        val total = pages.size
        val pageTag = if (total > 1) "$aiGlassesTag (${safeIdx + 1}/$total)" else aiGlassesTag

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderHudCardBmp(
                tag = pageTag,
                clockText = timeFormat.format(Date()),
                title = aiGlassesTitle,
                body = pageText
            )
            bleHub.sendHudBmpToG1(
                bmpBytes = EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp),
                exitEvenAiFirst = exitEvenAiFirst
            )
        } else {
            bleHub.sendHudTextToG1(
                text = pageText,
                page = safeIdx + 1,
                totalPages = total,
                screenStatus = if (exitEvenAiFirst) EvenG1Protocol.SCREEN_STATUS_AI_DONE else EvenG1Protocol.SCREEN_STATUS_NEW_TEXT,
                exitMicFirst = exitEvenAiFirst
            )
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
        val radar = _roadRadarState.value
        val nearestAlert = radar.activeWarning ?: radar.alerts.firstOrNull()
        val nextStep = st.steps.getOrNull(st.currentStepIndex)
        val nextHint = nextStep?.let { "${it.arrowSymbol} ${it.instruction} (${it.distanceMeters} m)" }
            ?: if (st.hasGpsLock) "GPS aktiv • Klar til kjøring" else "Venter på GPS-signal…"
        val radarTxt = nearestAlert?.let {
            val d = if (it.distanceMeters < 1000) "${it.distanceMeters}m" else String.format(Locale.US, "%.1fkm", it.distanceMeters / 1000f)
            " • ${it.type.shortBadge} $d"
        }.orEmpty()
        val body = "${st.speedKmh.toInt()} km/t • Tur ${String.format("%.2f", st.tripDistanceMeters / 1000f)} km • $nextHint$radarTxt"
        pushHudPayload(HudContentMode.BIKE_CAR_HUD, "Bil / Sykkel HUD", body)

        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderSpeedDashBmp(
                speedKmh = st.speedKmh.toInt(),
                maxSpeedKmh = st.maxSpeedKmh.toInt(),
                tripKm = st.tripDistanceMeters / 1000f,
                headingDeg = st.headingDegrees,
                tempCelsius = temp,
                nextTurnHint = nextHint,
                speedLimitKmh = radar.currentSpeedLimitKmh,
                nearestAlertBadge = nearestAlert?.type?.shortBadge,
                nearestAlertDistMeters = nearestAlert?.distanceMeters,
                isSlipperyRisk = radar.isSlipperyRisk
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

    // --- 7. Glance Dashboard ---
    private fun readPhoneBatteryPct(): Int {
        val bm = getApplication<Application>().getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        return cap.coerceIn(0, 100)
    }

    fun refreshGlanceDashboard() {
        _phoneBatteryPct.value = readPhoneBatteryPct()
        bleHub.queryG1Battery()
        if (EpubAndCalendarHelper.hasCalendarPermission(getApplication())) {
            _calendarEvents.value = EpubAndCalendarHelper.queryUpcomingCalendarEvents(getApplication())
        }
        miniApps.refreshLiveTicker()
        viewModelScope.launch {
            val power = TransitAndMarketApi.fetchNorwegianPowerPrices(powerRegion.value)
            _powerSnapshot.value = power
            syncGlanceToHud()
        }
    }

    private fun syncGlanceToHud() {
        val clockStr = timeFormat.format(Date())
        val dateStr = SimpleDateFormat("EEE dd. MMM", Locale("nb", "NO")).format(Date())
        val g1 = bleHub.g1Status.value
        val ticker = miniApps.ticker.value
        val power = _powerSnapshot.value
        val nextEv = _calendarEvents.value.firstOrNull()
        val unread = NotificationRelayBus.notifications.value.size
        val weatherLine = "${ticker.tempCelsius} ${ticker.weatherDesc}".take(16)
        val powerLine = power.currentOreKwh?.let { "${it.toInt()} øre/kWh" } ?: "-- øre"
        val nextLine = nextEv?.let {
            "${it.timeRangeLabel} ${it.title} (${if (it.minutesUntilStart <= 0) "NÅ" else "om ${it.minutesUntilStart}m"})"
        } ?: "Ingen avtaler neste 24t"

        pushHudPayload(HudContentMode.GLANCE, "Glance ($clockStr)", "$weatherLine • $powerLine\n$nextLine")
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderGlanceBmp(
                clockText = clockStr,
                dateText = dateStr,
                phoneBatPct = _phoneBatteryPct.value,
                g1LeftBatPct = g1.leftBatteryPct,
                g1RightBatPct = g1.rightBatteryPct,
                weatherLine = weatherLine,
                powerLine = powerLine,
                nextEventLine = nextLine,
                unreadNotifs = unread
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$clockStr • $weatherLine\n$powerLine | $nextLine")
        }
    }

    // --- 1. Entur Sanntid ---
    fun refreshEnturTransit(query: String) {
        viewModelScope.launch {
            _transitState.value = _transitState.value.copy(isLoading = true, error = null)
            navigationManager.startSensorsAndGps()
            val nav = navigationManager.state.value
            val lat = nav.currentLat.takeIf { it != 0.0 } ?: 59.911491
            val lon = nav.currentLon.takeIf { it != 0.0 } ?: 10.757933
            val res = TransitAndMarketApi.fetchNearestEnturDepartures(lat, lon, query)
            _transitState.value = res
            syncTransitToHud()
        }
    }

    private fun syncTransitToHud() {
        val t = _transitState.value
        val summary = t.departures.take(3).joinToString("\n") {
            "${it.lineCode} ${it.destination} (${if (it.minutesUntil <= 0) "NÅ" else "${it.minutesUntil}m"})"
        }.ifBlank { t.error ?: "Ingen avganger funnet" }
        pushHudPayload(HudContentMode.TRANSIT, "Entur • ${t.stopName}", summary)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderTransitBmp(t.stopName, t.departures, t.updatedAt)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("${t.stopName}\n$summary")
        }
    }

    // --- 2. Varslingsspeil & AI-svar ---
    fun updateNotificationFilter(cfg: NotificationFilterConfig) {
        NotificationRelayBus.updateFilterConfig(cfg)
        viewModelScope.launch { prefs.saveNotificationFilter(cfg) }
    }

    fun pushNotificationToG1(item: MirroredNotification) {
        pushHudPayload(HudContentMode.NOTIFICATIONS, "${item.appLabel} • ${item.senderTitle}", item.messageText)
        sendG1CardOrText(item.appLabel.uppercase(), item.senderTitle, item.messageText)
    }

    fun generateNotificationAiReply(item: MirroredNotification) {
        viewModelScope.launch {
            val prompt = "Skriv ett kort, høflig norsk hurtigsvar (maks 12 ord) til denne meldingen fra ${item.senderTitle} (${item.appLabel}): \"${item.messageText}\". Returner kun selve svaret."
            when (val res = aiRepository.sendMessage(emptyList(), prompt, aiConfig.value)) {
                is AiResult.Success -> {
                    val reply = res.text.trim().removeSurrounding("\"")
                    NotificationRelayBus.attachAiReply(item.key, reply)
                    pushHudPayload(HudContentMode.NOTIFICATIONS, "AI-forslag til ${item.senderTitle}", reply)
                    sendG1CardOrText("AI-SVAR", item.senderTitle, "$reply\n(Flic 2x = Send)")
                }
                is AiResult.Error -> showBanner(res.message)
            }
        }
    }

    fun sendNotificationReply(key: String, reply: String) {
        val res = NotificationRelayBus.sendQuickReply(getApplication(), key, reply)
        res.onSuccess { showBanner(it) }
            .onFailure { showBanner(it.message ?: "Kunne ikke sende hurtigsvar") }
    }

    fun clearNotificationHistory() {
        NotificationRelayBus.clearHistory()
    }

    // --- 3. Kalender ---
    fun refreshCalendarEvents(pushToG1: Boolean = true) {
        val list = EpubAndCalendarHelper.queryUpcomingCalendarEvents(getApplication())
        _calendarEvents.value = list
        if (pushToG1) {
            val next = list.firstOrNull()
            if (next != null) pushCalendarEventToG1(next)
            else {
                pushHudPayload(HudContentMode.CALENDAR, "Kalender-HUD", "Ingen kommende avtaler neste 24t")
                sendG1CardOrText("KALENDER", "Neste 24 timer", "Ingen avtaler funnet")
            }
        }
    }

    fun pushCalendarEventToG1(ev: CalendarEventItem) {
        val countdown = if (ev.minutesUntilStart <= 0) "PÅGÅR NÅ" else "Om ${ev.minutesUntilStart} min"
        val body = "${ev.timeRangeLabel} ($countdown)${if (ev.location.isNotBlank()) " • ${ev.location}" else ""}"
        pushHudPayload(HudContentMode.CALENDAR, ev.title, body)
        sendG1CardOrText("KALENDER $countdown", ev.title, body)
    }

    // --- 4. EPUB / Bok & RSS Nyhetsleser ---
    fun loadReaderBook(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _readerState.value = _readerState.value.copy(isLoading = true, error = null)
            val (title, pages) = EpubAndCalendarHelper.readBookFromUri(getApplication(), uri, displayName)
            _readerState.value = ReaderState(
                sourceTitle = title,
                pages = pages,
                pageIndex = 0,
                articles = emptyList(),
                isLoading = false
            )
            syncReaderToHud()
            showBanner("Åpnet $title (${pages.size} sider)")
        }
    }

    fun loadRssFeed(preset: ReaderFeedPreset) {
        viewModelScope.launch {
            _readerState.value = _readerState.value.copy(isLoading = true, error = null, sourceTitle = preset.title)
            val res = TransitAndMarketApi.fetchRssArticles(preset.url)
            res.onSuccess { articles ->
                val pages = if (articles.isNotEmpty()) {
                    EpubAndCalendarHelper.paginateForGlasses("${articles.first().title}. ${articles.first().summary}")
                } else listOf("Ingen artikler funnet i ${preset.title}")
                _readerState.value = ReaderState(
                    sourceTitle = preset.title,
                    pages = pages,
                    pageIndex = 0,
                    articles = articles,
                    isLoading = false
                )
                syncReaderToHud()
            }.onFailure {
                _readerState.value = _readerState.value.copy(isLoading = false, error = it.localizedMessage ?: "RSS-feil")
            }
        }
    }

    fun openRssArticle(article: RssArticleItem) {
        val pages = EpubAndCalendarHelper.paginateForGlasses("${article.title}. ${article.summary}")
        _readerState.value = _readerState.value.copy(
            sourceTitle = article.title.take(28),
            pages = pages,
            pageIndex = 0
        )
        syncReaderToHud()
    }

    fun stepReaderPage(delta: Int) {
        val st = _readerState.value
        if (st.pages.isEmpty()) return
        val nextIdx = (st.pageIndex + delta).coerceIn(0, st.pages.lastIndex)
        _readerState.value = st.copy(pageIndex = nextIdx)
        syncReaderToHud()
    }

    private fun syncReaderToHud() {
        val st = _readerState.value
        val text = st.pages.getOrElse(st.pageIndex) { "" }
        val total = st.pages.size.coerceAtLeast(1)
        pushHudPayload(HudContentMode.READER, "${st.sourceTitle} (${st.pageIndex + 1}/$total)", text)
        bleHub.sendHudTextToG1(text, page = st.pageIndex + 1, totalPages = total)
    }

    // --- 5. Norske Strømpriser & Aksjer ---
    fun selectPowerRegion(region: PowerPriceRegion) {
        viewModelScope.launch {
            prefs.savePowerRegion(region)
            refreshPowerAndStocks(region)
        }
    }

    fun addStockSymbol(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isBlank()) return
        val updated = (stockSymbols.value + clean).distinct().take(8)
        viewModelScope.launch {
            prefs.saveStockSymbols(updated)
            refreshPowerAndStocks()
        }
    }

    fun removeStockSymbol(symbol: String) {
        val updated = stockSymbols.value.filterNot { it.equals(symbol, ignoreCase = true) }
        viewModelScope.launch {
            prefs.saveStockSymbols(updated)
            refreshPowerAndStocks()
        }
    }

    fun refreshPowerAndStocks(regionOverride: PowerPriceRegion = powerRegion.value) {
        viewModelScope.launch {
            _powerSnapshot.value = _powerSnapshot.value.copy(region = regionOverride, isLoading = true, error = null)
            _stocksLoading.value = true
            _stocksError.value = null
            val power = TransitAndMarketApi.fetchNorwegianPowerPrices(regionOverride)
            _powerSnapshot.value = power
            val syms = stockSymbols.value
            if (syms.isNotEmpty()) {
                val quotes = TransitAndMarketApi.fetchStockQuotes(syms)
                quotes.onSuccess { _stockQuotes.value = it }
                    .onFailure { _stocksError.value = it.localizedMessage ?: "Børs-feil" }
            }
            _stocksLoading.value = false
            syncPowerStocksToHud()
        }
    }

    private fun syncPowerStocksToHud() {
        val p = _powerSnapshot.value
        val stockLines = _stockQuotes.value.map {
            "${it.symbol}: ${it.priceFormatted} (${String.format(Locale.US, "%+.1f%%", it.changePercent)})"
        }
        val oreStr = p.currentOreKwh?.let { String.format(Locale.US, "%.1f øre/kWh", it) } ?: "-- øre"
        pushHudPayload(HudContentMode.POWER_STOCKS, "Strøm (${p.region.code}): $oreStr", stockLines.joinToString("\n"))
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderPowerStocksBmp(p.region.code, p.currentOreKwh, p.nextHourOreKwh, stockLines)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("Strøm ${p.region.code}: $oreStr\n${stockLines.take(2).joinToString(" • ")}")
        }
    }

    // --- 9. Løpe- & Trenings-HUD ---
    fun toggleFitnessSession() {
        navigationManager.startSensorsAndGps()
        audioFitnessEngine.toggleFitnessSession(
            getGpsDistanceAndSpeed = {
                val nav = navigationManager.state.value
                nav.tripDistanceMeters to nav.speedKmh
            },
            onTick = { st -> syncFitnessToHud(st) }
        )
        syncFitnessToHud(audioFitnessEngine.fitness.value)
    }

    fun recordFitnessLap() {
        audioFitnessEngine.recordFitnessLap { syncFitnessToHud(it) }
        showBanner("Ny runde registrert!")
    }

    fun resetFitnessSession() {
        audioFitnessEngine.resetFitnessSession { syncFitnessToHud(it) }
    }

    private fun syncFitnessToHud(st: FitnessSessionState) {
        val t = String.format(Locale.US, "%02d:%02d", st.elapsedSeconds / 60, st.elapsedSeconds % 60)
        val km = String.format(Locale.US, "%.2f km", st.distanceMeters / 1000f)
        pushHudPayload(HudContentMode.FITNESS, "Trening ($t)", "$km • ${st.steps} skritt • ${st.paceMinPerKm}/km")
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderFitnessBmp(st.elapsedSeconds, st.steps, st.distanceMeters, st.paceMinPerKm, st.speedKmh)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$t • $km\n${st.steps} skritt • ${st.paceMinPerKm}/km")
        }
    }

    // --- 10. Gitarstemmer & Visuell Metronom ---
    fun toggleGuitarTuner() {
        if (!audioFitnessEngine.tuner.value.listening) {
            voiceEngine.stopListening()
            stopOtherMicModes()
        }
        audioFitnessEngine.toggleTuner { syncTunerMetronomeToHud() }
    }

    fun toggleMetronome(playClick: Boolean) {
        audioFitnessEngine.toggleMetronome(playClick) { syncTunerMetronomeToHud() }
    }

    fun setMetronomeBpm(bpm: Int) {
        audioFitnessEngine.setMetronomeBpm(bpm)
        syncTunerMetronomeToHud()
    }

    fun setMetronomeBeatsPerBar(beats: Int) {
        audioFitnessEngine.setMetronomeBeatsPerBar(beats)
        syncTunerMetronomeToHud()
    }

    private fun syncTunerMetronomeToHud() {
        val t = audioFitnessEngine.tuner.value
        val m = audioFitnessEngine.metronome.value
        val body = "${t.noteName} (${String.format(Locale.US, "%.1f", t.frequencyHz)} Hz, ${t.centsOffset}c) • ${m.bpm} BPM"
        pushHudPayload(HudContentMode.TUNER, "Stemmer & Metronom", body)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderTunerMetronomeBmp(t.noteName, t.frequencyHz, t.centsOffset, m.bpm, m.currentBeat, m.beatsPerBar)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(body)
        }
    }

    // --- 11. Støy- & Babymonitor ---
    fun toggleNoiseMonitor() {
        if (!audioFitnessEngine.noise.value.active) {
            voiceEngine.stopListening()
            stopOtherMicModes()
        }
        audioFitnessEngine.toggleNoiseMonitor { snap, alerted ->
            syncNoiseMonitorToHud(snap, alerted)
        }
    }

    fun setNoiseThreshold(db: Int) {
        audioFitnessEngine.setNoiseThreshold(db)
        syncNoiseMonitorToHud(audioFitnessEngine.noise.value, false)
    }

    private fun syncNoiseMonitorToHud(snap: NoiseMonitorSnapshot, alerted: Boolean) {
        val hdr = if (alerted || snap.alertTriggered) "⚠ STØYVARSEL ${snap.currentDb} dB" else "Støymåler: ${snap.currentDb} dB"
        pushHudPayload(HudContentMode.NOISE_MONITOR, hdr, "Grense: ${snap.thresholdDb} dB • Topp: ${snap.peakDb} dB")
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderNoiseMonitorBmp(snap.currentDb, snap.thresholdDb, snap.peakDb, snap.alertTriggered)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else if (alerted) {
            bleHub.sendHudTextToG1("⚠ STØYVARSEL: ${snap.currentDb} dB (grense ${snap.thresholdDb} dB)")
        }
    }

    // --- 12. QR & 2FA TOTP ---
    fun handleQrScanned(raw: String) {
        _lastScannedQr.value = raw
        val parsed = TotpGenerator.parseOtpAuthUri(raw)
        if (parsed != null) {
            viewModelScope.launch {
                val updated = listOf(parsed) + totpAccounts.value
                prefs.saveTotpAccounts(updated)
                _selectedTotpIndex.value = 0
                delay(80)
                syncTotpToHud(updated.firstOrNull())
                showBanner("La til 2FA: ${parsed.issuer} (${parsed.accountName})")
            }
        } else {
            pushHudPayload(HudContentMode.QR_TOTP, "QR Skannet", raw)
            sendG1CardOrText("QR-KODE", "Skannet tekst", raw)
            showBanner("Skannet QR sendt til brillene")
        }
    }

    fun addManualTotp(issuer: String, secret: String) {
        val acc = TotpAccount(
            id = "totp_${System.currentTimeMillis()}",
            issuer = issuer.trim().ifBlank { "2FA" },
            accountName = "Manuell",
            secretBase32 = secret.trim().uppercase()
        )
        viewModelScope.launch {
            val updated = listOf(acc) + totpAccounts.value
            prefs.saveTotpAccounts(updated)
            _selectedTotpIndex.value = 0
            delay(80)
            syncTotpToHud(acc)
            showBanner("Lagret 2FA for ${acc.issuer}")
        }
    }

    fun deleteTotpAccount(id: String) {
        viewModelScope.launch {
            val updated = totpAccounts.value.filterNot { it.id == id }
            prefs.saveTotpAccounts(updated)
            _selectedTotpIndex.value = 0
            syncTotpToHud(updated.firstOrNull())
        }
    }

    fun selectTotpAccount(idx: Int) {
        _selectedTotpIndex.value = idx.coerceAtLeast(0)
        syncTotpToHud()
    }

    private fun syncTotpToHud(overrideAcc: TotpAccount? = null) {
        val acc = overrideAcc ?: totpAccounts.value.getOrNull(_selectedTotpIndex.value)
        if (acc == null) {
            pushHudPayload(HudContentMode.QR_TOTP, "2FA / TOTP", "Skann QR eller legg til Base32-nøkkel")
            return
        }
        val (code, secsLeft) = TotpGenerator.generateCode(acc)
        pushHudPayload(HudContentMode.QR_TOTP, "2FA • ${acc.issuer}", "$code (${secsLeft}s igjen)")
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderTotpBmp(acc.issuer, acc.accountName, code, secsLeft, acc.periodSec)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("${acc.issuer}\n$code (${secsLeft}s)")
        }
    }

    // --- 13. Kode-Agent Webhook ---
    fun sendTestAgentWebhook() {
        val item = AgentWebhookEvent(
            id = "ag_${System.currentTimeMillis()}",
            title = "Claude Code",
            status = "FERDIG",
            detail = "Test-webhook: Bygg & tester bestått!",
            timeLabel = secFormat.format(Date())
        )
        _agentEvents.value = (listOf(item) + _agentEvents.value).take(25)
        pushHudPayload(HudContentMode.AGENT_WEBHOOK, "${item.title} [${item.status}]", item.detail)
        sendG1CardOrText(item.status, item.title, item.detail)
        showBanner("Test-webhook sendt til brillene")
    }

    fun saveHudSettings(settings: HudSettings) {
        viewModelScope.launch {
            prefs.saveHudSettings(settings)
            if (settings.invertG1Bmp != hudSettings.value.invertG1Bmp) {
                when (_currentRoute.value) {
                    AppRoute.GLANCE -> syncGlanceToHud()
                    AppRoute.TRANSIT -> syncTransitToHud()
                    AppRoute.POWER_STOCKS -> syncPowerStocksToHud()
                    AppRoute.FITNESS_HUD -> syncFitnessToHud(audioFitnessEngine.fitness.value)
                    AppRoute.TUNER_METRONOME -> syncTunerMetronomeToHud()
                    AppRoute.NOISE_MONITOR -> syncNoiseMonitorToHud(audioFitnessEngine.noise.value, false)
                    AppRoute.QR_TOTP -> syncTotpToHud()
                    AppRoute.NAVIGATION -> syncNavigationToGlasses()
                    AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
                    AppRoute.TRANSLATOR -> syncTranslatorToHud()
                    AppRoute.STEP_GUIDE -> syncStepGuideToHud()
                    AppRoute.MEDIA_HOME -> syncMediaHomeToHud()
                    AppRoute.G1_MIC -> syncChecklistToHud()
                    AppRoute.ROAD_ALERTS -> syncRoadRadarToHud()
                    AppRoute.TV_SUBTITLES -> syncTvSubtitleToHud()
                    else -> Unit
                }
            }
        }
    }

    // --- 14. Statens vegvesen Fotoboks-, Vegarbeid- & Fjellovergang-radar ---
    private fun maybeAutoStartRoadRadar() {
        if (userPausedRoadRadar) return
        val st = _roadRadarState.value
        if (!st.active) {
            _roadRadarState.value = st.copy(
                active = true,
                statusMessage = "Veg-radar aktiv i kart/HUD"
            )
        }
        val stale = System.currentTimeMillis() - lastRoadFetchMs > 90_000L
        if ((st.alerts.isEmpty() || stale) && !st.isLoading) {
            refreshRoadAlerts(pushWarningToG1 = false)
        }
    }

    fun toggleRoadRadar() {
        val next = !_roadRadarState.value.active
        userPausedRoadRadar = !next
        _roadRadarState.value = _roadRadarState.value.copy(
            active = next,
            statusMessage = if (next) "Veg-radar aktivert — overvåker langs ruten" else "Veg-radar pauset"
        )
        if (next) {
            navigationManager.startSensorsAndGps()
            refreshRoadAlerts(pushWarningToG1 = true)
            showBanner("Vegvesen-radar startet")
        } else {
            when (_currentRoute.value) {
                AppRoute.NAVIGATION -> syncNavigationToGlasses()
                AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
                else -> syncRoadRadarToHud()
            }
            showBanner("Vegvesen-radar pauset")
        }
    }

    fun refreshRoadAlerts(pushWarningToG1: Boolean = true) {
        viewModelScope.launch {
            navigationManager.startSensorsAndGps()
            _roadRadarState.value = _roadRadarState.value.copy(isLoading = true, error = null)
            val nav = navigationManager.state.value
            val lat = nav.currentLat.takeIf { it != 0.0 } ?: 59.913868
            val lon = nav.currentLon.takeIf { it != 0.0 } ?: 10.752245
            lastRoadFetchLat = lat
            lastRoadFetchLon = lon
            lastRoadFetchMs = System.currentTimeMillis()
            val updated = RoadAlertsEngine.fetchRoadAlertsAround(
                lat = lat,
                lon = lon,
                datexConfig = datexConfig.value,
                wasActive = _roadRadarState.value.active
            )
            _roadRadarState.value = updated
            when (_currentRoute.value) {
                AppRoute.NAVIGATION -> syncNavigationToGlasses()
                AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
                AppRoute.ROAD_ALERTS -> syncRoadRadarToHud()
                else -> if (pushWarningToG1) syncRoadRadarToHud()
            }
        }
    }

    fun pushRoadAlertToG1(alert: RoadAlertItem) {
        syncRoadRadarToHud(overrideAlert = alert)
        showBanner("Sendte ${alert.type.shortBadge} til brillene")
    }

    fun saveDatexConfig(username: String, password: String) {
        viewModelScope.launch {
            prefs.saveDatexConfig(DatexConfig(username.trim(), password.trim()))
            showBanner("DATEX II konto lagret — henter vegarbeid & fjelloverganger")
            refreshRoadAlerts(pushWarningToG1 = true)
        }
    }

    private fun onRoadRadarLocationUpdated(lat: Double, lon: Double) {
        val st = _roadRadarState.value
        val now = System.currentTimeMillis()
        val fLat = lastRoadFetchLat
        val fLon = lastRoadFetchLon
        val movedFar = fLat == null || fLon == null ||
            RoadAlertsEngine.haversineMeters(lat, lon, fLat, fLon) > 2500
        if (movedFar && now - lastRoadFetchMs > 45_000L && !st.isLoading) {
            refreshRoadAlerts(pushWarningToG1 = false)
            return
        }

        if (st.alerts.isEmpty()) return
        val recomputed = st.alerts.map { item ->
            val d = if (item.type == RoadAlertType.SLIPPERY_ROAD && item.id == "frost_now") 0
            else RoadAlertsEngine.haversineMeters(lat, lon, item.lat, item.lon)
            item.copy(distanceMeters = d)
        }.sortedBy { it.distanceMeters }

        val nearestWarn = recomputed.firstOrNull {
            it.distanceMeters <= 1200 || it.type == RoadAlertType.SLIPPERY_ROAD || it.isClosed
        }
        _roadRadarState.value = st.copy(alerts = recomputed, activeWarning = nearestWarn)

        if (nearestWarn != null && nearestWarn.distanceMeters <= 600) {
            val prevAlertMs = alertedRoadIdsMs[nearestWarn.id] ?: 0L
            if (now - prevAlertMs > 45_000L) {
                alertedRoadIdsMs[nearestWarn.id] = now
                when (_currentRoute.value) {
                    AppRoute.NAVIGATION -> syncNavigationToGlasses()
                    AppRoute.BIKE_CAR_HUD -> syncSpeedDashboardToGlasses()
                    else -> syncRoadRadarToHud(overrideAlert = nearestWarn)
                }
                if (!bleHub.g1Status.value.silentMode && aiConfig.value.ttsEnabled) {
                    val speakDist = if (nearestWarn.distanceMeters > 0) " om ${nearestWarn.distanceMeters} meter" else ""
                    voiceEngine.speak("Varsel: ${nearestWarn.title}$speakDist", aiConfig.value.speechLocaleTag)
                }
            }
        } else {
            when (_currentRoute.value) {
                AppRoute.ROAD_ALERTS -> syncRoadRadarToHud()
                AppRoute.NAVIGATION -> syncNavigationToGlasses()
                else -> Unit
            }
        }
    }

    private fun syncRoadRadarToHud(overrideAlert: RoadAlertItem? = null) {
        val st = _roadRadarState.value
        val nav = navigationManager.state.value
        val top = overrideAlert ?: st.activeWarning ?: st.alerts.firstOrNull()
        val distStr = top?.let {
            if (it.distanceMeters < 1000) "${it.distanceMeters}m"
            else String.format(Locale.US, "%.1fkm", it.distanceMeters / 1000f)
        } ?: ""
        val body = if (top != null) {
            "${top.type.shortBadge}: ${top.title} ($distStr)${st.currentSpeedLimitKmh?.let { " • Grense $it" } ?: ""}"
        } else {
            st.statusMessage
        }
        pushHudPayload(HudContentMode.ROAD_ALERTS, "Vegvesen-Radar", body)
        if (hudSettings.value.useG1BmpGraphics) {
            val bmp = EvenG1MoreGraphics.renderRoadAlertBmp(
                speedKmh = nav.speedKmh.toInt(),
                speedLimitKmh = st.currentSpeedLimitKmh,
                alertBadge = top?.type?.shortBadge ?: "RADAR",
                alertTitle = top?.title ?: "Klar • Ingen hindring",
                distanceMeters = top?.distanceMeters,
                roadTempC = st.roadTempC,
                isWarning = overrideAlert != null || st.activeWarning != null
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, hudSettings.value.invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(body)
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
        audioFitnessEngine.release()
        miniApps.release()
        flicBridge.unregisterBroadcastReceiver()
        presentationManager.stopMonitoring()
        navigationManager.stopSensorsAndGps()
        bleHub.release()
        voiceEngine.release()
    }
}
