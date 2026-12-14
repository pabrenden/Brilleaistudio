package com.example.data

enum class AiProviderType(
    val displayName: String,
    val defaultModel: String,
    val defaultBaseUrl: String
) {
    ANTHROPIC_CLAUDE(
        displayName = "Claude (Anthropic)",
        defaultModel = "claude-sonnet-4-20250514",
        defaultBaseUrl = "https://api.anthropic.com/v1"
    ),
    OPENAI_CHATGPT(
        displayName = "ChatGPT (OpenAI)",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1"
    ),
    CUSTOM_OPENAI_COMPAT(
        displayName = "Egendefinert (OpenAI-kompatibel)",
        defaultModel = "llama3.2",
        defaultBaseUrl = "https://api.groq.com/openai/v1"
    ),
    DEMO_LOCAL(
        displayName = "Demo-modus (Ingen nøkkel)",
        defaultModel = "demo-hud-v1",
        defaultBaseUrl = ""
    )
}

data class AiConfig(
    val provider: AiProviderType = AiProviderType.ANTHROPIC_CLAUDE,
    val apiKey: String = "",
    val modelName: String = AiProviderType.ANTHROPIC_CLAUDE.defaultModel,
    val customBaseUrl: String = AiProviderType.CUSTOM_OPENAI_COMPAT.defaultBaseUrl,
    val systemPrompt: String = "Du er LensLink, en rask og presis taleassistent for smartbriller. Svar kort, tydelig og på norsk med mindre brukeren snakker engelsk. Hold svar konsise slik at de er lette å lese på et brilledisplay.",
    val ttsEnabled: Boolean = true,
    val speechLocaleTag: String = "nb-NO"
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val providerLabel: String = "",
    val isDemo: Boolean = false
)

enum class AmbientContextProfile(val label: String, val hint: String, val systemDirective: String) {
    AUTO_COPILOT(
        label = "Auto: Tips, Fakta & Stand-up",
        hint = "Lytter alltid og mikser samtaleforslag, sprø fakta og grov/morsom stand-up",
        systemDirective = "Kontekst: Alltid-på AI-makker i øret/brillene. Veksle dynamisk mellom tre roller avhengig av det som nettopp ble sagt: " +
            "(1) [FORSLAG] Et smart samtaleforslag, stikk eller oppfølgingsspørsmål, " +
            "(2) [FAKTA] Et overraskende, ekte fakta/fun-fact om temaet, personen eller tingen som nevnes, " +
            "(3) [STAND-UP] En kjapp, drøy/grov og skikkelig morsom norsk stand-up kommentar eller roast basert på samtalen! " +
            "Start svaret med FORSLAG:, FAKTA: eller STAND-UP:."
    ),
    FACTS_TRIVIA(
        label = "Fakta-Kompis",
        hint = "Dropper overraskende, ekte fakta & fun-facts om det dere snakker om",
        systemDirective = "Kontekst: Levende leksikon og fakta-kompis. Hver gang et tema, sted, produkt, person eller fenomen nevnes i samtalen, " +
            "sleng ut 1-2 knallsterke, overraskende og ekte fakta om det (maks 2 korte setninger). Start med FAKTA:."
    ),
    STANDUP_GROV(
        label = "Stand-up & Grov Humor",
        hint = "Kjapp, ufiltrert norsk stand-up, drøye vitser, roasts og punchlines på alt du sier",
        systemDirective = "Kontekst: Ufiltrert, skamløst morsom norsk stand-up komiker med glimt i øyet og sans for grov/drøy voksenhumor (som på Latter etter midnatt). " +
            "Lag en sylskarp stand-up bit, drøy observasjon, frekk one-liner eller lekende roast direkte knyttet til det brukeren nettopp snakket om. " +
            "Ikke vær kjedelig eller belærende — gå rett på punchlinen! Maks 2-3 korte setninger. Start med STAND-UP:."
    ),
    GENERAL(
        label = "Hverdag & Alt",
        hint = "Generelle samtaler, spørsmål, fakta og hverdagshjelp",
        systemDirective = "Kontekst: Hverdag og generell samtale. Gi nyttige, presise innspill, fakta eller raske svar som passer i briller."
    ),
    FAMILY_KIDS(
        label = "Familie & Barn",
        hint = "Foreslår aktiviteter, enkle forklaringer og lager historier",
        systemDirective = "Kontekst: Brukeren er sammen med barnet/sønnen sin. Kom med lekne, nysgjerrige samtaleforslag, barnevennlige forklaringer på ting de snakker om, eller lag korte fantasifulle historier når de ber om det."
    ),
    MEETING_WORK(
        label = "Møte & Jobb",
        hint = "Foreslår oppfølgingsspørsmål, struktur og nøkkelpunkter",
        systemDirective = "Kontekst: Profesjonelt møte. Kom med skarpe oppfølgingsspørsmål, oppsummeringspunkter eller avklaringer."
    ),
    TRAVEL_EXPLORE(
        label = "Tur & Utforskning",
        hint = "Stedstips, historie, språk og praktiske råd",
        systemDirective = "Kontekst: På tur eller reise. Gi korte kultur-/stedstips, oversettelse eller praktiske råd."
    ),
    CUSTOM(
        label = "Egendefinert",
        hint = "Bruk din egen beskrivelse av situasjonen",
        systemDirective = "Følg brukerens egendefinerte situasjonsbeskrivelse."
    )
}

enum class ConversateCueCategory(val badge: String, val label: String) {
    SUGGESTION("FORSLAG", "Samtaleforslag"),
    ANSWER("SVAR", "Svar & Referanse"),
    CONCEPT("BEGREP", "Begrep / Fagord"),
    BIO("BIO", "Person / Bakgrunn"),
    FACT("FAKTA", "Fun-Fact"),
    STANDUP("STAND-UP", "Stand-up & Humor")
}

data class AmbientConfig(
    val enabled: Boolean = false,
    val profile: AmbientContextProfile = AmbientContextProfile.AUTO_COPILOT,
    val customContextNote: String = "",
    val speakSuggestions: Boolean = false,
    val suggestionCooldownSec: Int = 12,
    val prepNotes: String = "",
    val showLiveCaptionsOnGlasses: Boolean = true,
    val showAiCuesOnGlasses: Boolean = true,
    val hideGlassesDisplay: Boolean = false,
    val liveTranslationEnabled: Boolean = false,
    val targetLanguage: TranslatorLanguage = TranslatorLanguage.NORWEGIAN,
    val proModeEnabled: Boolean = true
)

data class AmbientInsight(
    val id: String,
    val timeLabel: String,
    val text: String,
    val isDirectReply: Boolean,
    val providerLabel: String,
    val category: ConversateCueCategory = ConversateCueCategory.SUGGESTION,
    val headline: String = ""
)

data class ConversateTranscriptEntry(
    val id: String,
    val timeLabel: String,
    val originalText: String,
    val translatedText: String? = null,
    val isStarred: Boolean = false
)

data class ConversateSummary(
    val overview: String = "",
    val conclusions: List<String> = emptyList(),
    val actionItems: List<String> = emptyList(),
    val keyTopics: List<String> = emptyList(),
    val generatedAtLabel: String = ""
)

data class ConversateSessionRecord(
    val id: String,
    val title: String,
    val dateTimeLabel: String,
    val durationLabel: String,
    val transcript: List<ConversateTranscriptEntry>,
    val cues: List<AmbientInsight>,
    val summary: ConversateSummary?
)

data class MeetingSegment(
    val id: String,
    val timeLabel: String,
    val text: String,
    val isStarred: Boolean = false
)

enum class TravelMode(val osrmProfile: String, val label: String, val googleMode: String) {
    WALKING("foot", "Til fots", "w"),
    CYCLING("bike", "Sykkel", "b"),
    DRIVING("driving", "Bil", "d")
}

data class NavStep(
    val instruction: String,
    val streetName: String,
    val distanceMeters: Int,
    val arrowSymbol: String,
    val lat: Double,
    val lon: Double
)

data class NavigationState(
    val destinationQuery: String = "",
    val destinationName: String = "",
    val travelMode: TravelMode = TravelMode.WALKING,
    val currentLat: Double = 59.9139, // Oslo center default until GPS lock
    val currentLon: Double = 10.7522,
    val hasGpsLock: Boolean = false,
    val destLat: Double? = null,
    val destLon: Double? = null,
    val steps: List<NavStep> = emptyList(),
    val currentStepIndex: Int = 0,
    val totalDistanceMeters: Int = 0,
    val totalDurationSeconds: Int = 0,
    val headingDegrees: Float = 0f,
    val routeGeoJsonCoords: String = "[]",
    val isSearching: Boolean = false,
    val isNavigating: Boolean = false,
    val errorMessage: String? = null,
    val speedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val tripDistanceMeters: Float = 0f,
    val altitudeMeters: Double = 0.0
)

enum class FlicGesture(val label: String) {
    SINGLE_CLICK("1x Trykk"),
    DOUBLE_CLICK("2x Dobbelt"),
    HOLD("Hold inne")
}

enum class FlicAction(val label: String, val description: String) {
    CYCLE_NEXT("Neste / Bla ned", "Flytter fokus i menyen, ruller nettside eller neste kartsteg"),
    SELECT_ACTIVATE("Velg / Aktiver", "Åpner valgt menykort eller starter/pauser funksjon"),
    OPEN_GLASSES_MENU("Brille-Meny i HUD", "Åpner eller lukker menyen direkte inne i brillene"),
    TALK_TO_AI("Snakk med AI", "Starter taleopptak og sender spørsmål til din valgte AI"),
    GO_BACK_MENU("Tilbake til Meny", "Går tilbake til Kommandosenteret fra enhver skjerm"),
    NEXT_BOOKMARK("Neste bokmerke", "Bytter til neste nettside i brillenettleseren"),
    TOGGLE_HUD_MIRROR("Speilvend Brille-HUD", "Veksler optisk speilvending for bølgeleder-briller"),
    READ_HUD_ALOUD("Les høyt i øre", "Leser aktiv tekst eller AI-svar høyt via telefon/briller")
}

data class FlicMapping(
    val singleClick: FlicAction = FlicAction.CYCLE_NEXT,
    val doubleClick: FlicAction = FlicAction.SELECT_ACTIVATE,
    val hold: FlicAction = FlicAction.OPEN_GLASSES_MENU,
    val volumeButtonsAsFlic: Boolean = false
)

data class FlicScreenHints(
    val singleLabel: String,
    val doubleLabel: String,
    val holdLabel: String = "Hurtigmeny"
)

enum class HudFilterMode(val label: String) {
    STANDARD("Fullfarge"),
    HUD_CYAN("AR Cyan"),
    HUD_EMERALD("AR Grønn"),
    HUD_AMBER("Natt-Amber")
}

data class HudSettings(
    val filterMode: HudFilterMode = HudFilterMode.HUD_CYAN,
    val mirrored: Boolean = false,
    val textScale: Float = 1.0f,
    val brightness: Float = 0.92f,
    val projectBrowserToGlasses: Boolean = true,
    val useG1BmpGraphics: Boolean = true,
    val invertG1Bmp: Boolean = true,
    val g1TouchNavigation: Boolean = true
)

data class BrowserBookmark(
    val id: String,
    val title: String,
    val url: String
)

data class TeleprompterScript(
    val id: String,
    val title: String,
    val content: String,
    val wordsPerMinute: Int = 110
)

data class DiscoveredDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isFlicLikely: Boolean,
    val isGlassesLikely: Boolean,
    val isConnected: Boolean = false,
    val isBonded: Boolean = false
)

data class ExternalDisplayInfo(
    val displayId: Int,
    val name: String,
    val width: Int,
    val height: Int
)

enum class HudContentMode(val label: String) {
    DASHBOARD("HUD Oversikt"),
    BIKE_CAR_HUD("Bil / Sykkel HUD"),
    TRANSLATOR("Live Oversetter"),
    STEP_GUIDE("Steg-Assistent"),
    MEDIA_HOME("Media & Hjem"),
    G1_MIC_NOTES("G1-Mikrofon & Sjekkliste"),
    BROWSER("Nettleser"),
    AI_RESPONSE("Tale-AI"),
    CAMERA_VISION("Kamera-Syn"),
    NAVIGATION("Kart & Veiviser"),
    MEETING("Møtereferat"),
    AMBIENT_COPILOT("Alltid-på AI"),
    MINI_APPS("Brille-Apper"),
    TELEPROMPTER("Teleprompter"),
    LIVE_CAPTIONS("Live Teksting"),
    TV_SUBTITLES("TV-Undertekst"),
    GLANCE("Glance-Dashbord"),
    TRANSIT("Sanntid Entur"),
    NOTIFICATIONS("Varslinger"),
    CALENDAR("Kalender"),
    READER("Bok & RSS"),
    POWER_STOCKS("Strøm & Aksjer"),
    FITNESS("Løpe-HUD"),
    TUNER("Stemmer & Metronom"),
    NOISE_MONITOR("Støyvarsler"),
    QR_TOTP("QR & 2FA"),
    AGENT_WEBHOOK("Kode-Agent"),
    ROAD_ALERTS("Vegvesen-Radar")
}

enum class CameraVisionMode(val label: String, val hint: String) {
    AI_VISION("AI Syn (Claude/GPT)", "Tar bilde og forklarer det i brillene"),
    LIVE_OCR("Les Tekst (OCR)", "Leser skilt og tekst lokalt uten internett"),
    FACE_DETECT("Ansikt & Kontakt", "Sanntids ansiktsdeteksjon + lokal profilmatch")
}

data class SavedFaceProfile(
    val id: String,
    val name: String,
    val note: String,
    val signature: List<Float>
)

data class DetectedFaceInfo(
    val trackingId: Int?,
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val smilingProb: Float?,
    val matchedName: String?,
    val matchedNote: String?,
    val confidencePct: Int,
    val signature: List<Float>?
)

enum class G1MiniApp(val title: String, val subtitle: String, val originBadge: String) {
    FLIC_RUNNER("Flic Runner", "1-knapps retrospill i brillene (G1 BMP)", "G1 SPILL"),
    POMODORO_FOCUS("Fokus-Timer", "25/5 min Pomodoro i brille-HUD", "G2 → G1"),
    LANGUAGE_FLASHCARDS("Språktrener", "Spansk, fransk & japansk glosekort", "G2 → G1"),
    WEATHER_CRYPTO_TICKER("Vær & Krypto", "Sanntids vær + BTC/ETH i NOK", "G2 → G1"),
    HIIT_INTERVAL("Intervall-Trener", "Tabata 20s jobb / 10s pause med lyd", "G2 → G1"),
    AI_RIDDLE_STORY("Claude Gåter", "Raske gåter & småhistorier for barn/voksne", "G1 + AI"),
    CHESS_AI("Brille-Sjakk", "Spill sjakk mot AI med tale eller trykk", "G2 → G1"),
    FLAPPY_G1("Flappy G1", "1-knapps Flic arkadespill i bølgeleder", "G1 SPILL")
}

data class FlashcardItem(
    val language: String,
    val foreignWord: String,
    val norwegianMeaning: String,
    val pronunciationHint: String
)

data class LiveTickerSnapshot(
    val locationLabel: String = "Din posisjon",
    val tempCelsius: String = "--°C",
    val windKmh: String = "-- km/t",
    val weatherDesc: String = "Trykk Oppdater",
    val btcNok: String = "-- kr",
    val ethNok: String = "-- kr",
    val updatedAt: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class TranslatorLanguage(val label: String, val speechLocale: String, val shortCode: String) {
    NORWEGIAN("Norsk", "nb-NO", "NO"),
    ENGLISH("Engelsk", "en-US", "EN"),
    SPANISH("Spansk", "es-ES", "ES"),
    FRENCH("Fransk", "fr-FR", "FR"),
    GERMAN("Tysk", "de-DE", "DE"),
    ITALIAN("Italiensk", "it-IT", "IT"),
    JAPANESE("Japansk", "ja-JP", "JA")
}

data class TranslationEntry(
    val id: String,
    val original: String,
    val translated: String,
    val sourceCode: String,
    val targetCode: String,
    val timeLabel: String
)

data class GuideStep(
    val index: Int,
    val text: String,
    val timerSeconds: Int = 0
)

data class StepGuide(
    val title: String = "Ingen aktiv guide",
    val steps: List<GuideStep> = emptyList()
)

data class SmartHomeScene(
    val id: String,
    val name: String,
    val domain: String,
    val service: String,
    val entityId: String,
    val webhookUrl: String = ""
)

data class SmartHomeConfig(
    val haBaseUrl: String = "",
    val haToken: String = "",
    val scenes: List<SmartHomeScene> = listOf(
        SmartHomeScene("stue_lys", "Lys Stue Veksle", "light", "toggle", "light.stue"),
        SmartHomeScene("natt", "Nattmodus Scene", "scene", "turn_on", "scene.god_natt"),
        SmartHomeScene("gang", "Entré Lys På", "light", "turn_on", "light.gang")
    )
)

data class G1ChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

enum class TvSubtitleMode(val label: String) {
    PHONE_RECEIVER("Telefon-Mottaker + TV-Lyd"),
    SRT_PLAYER("SRT / VTT Kino-Fil"),
    ANDROID_TV_SENDER("Android TV-Sender (På TV)")
}

data class SrtCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class TvSubtitleLine(
    val id: String,
    val text: String,
    val translatedText: String? = null,
    val sourceLabel: String,
    val timeLabel: String
)

// --- 1. Entur Sanntid ---
data class TransitDeparture(
    val lineCode: String,
    val destination: String,
    val transportMode: String,
    val minutesUntil: Int,
    val expectedTimeLabel: String,
    val isRealtime: Boolean,
    val platform: String = ""
)

data class TransitStopResult(
    val stopId: String = "",
    val stopName: String = "Ingen holdeplass valgt",
    val distanceMeters: Int = 0,
    val departures: List<TransitDeparture> = emptyList(),
    val updatedAt: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

// --- 2. Varslingsspeil & AI-svar ---
data class NotificationFilterConfig(
    val enabled: Boolean = true,
    val allowSms: Boolean = true,
    val allowMessaging: Boolean = true,
    val allowEmail: Boolean = true,
    val allowCalls: Boolean = true,
    val allowOther: Boolean = false,
    val autoPushToG1: Boolean = true
)

data class MirroredNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val senderTitle: String,
    val messageText: String,
    val timeLabel: String,
    val timestampMs: Long,
    val canDirectReply: Boolean = false,
    val aiSuggestedReply: String? = null
)

// --- 3. Kalender ---
data class CalendarEventItem(
    val id: Long,
    val title: String,
    val location: String,
    val startMs: Long,
    val endMs: Long,
    val timeRangeLabel: String,
    val minutesUntilStart: Int,
    val isAllDay: Boolean = false
)

// --- 4. Bok & RSS Nyhetsleser ---
data class ReaderFeedPreset(
    val id: String,
    val title: String,
    val url: String
)

data class RssArticleItem(
    val title: String,
    val summary: String,
    val pubDate: String
)

data class ReaderState(
    val sourceTitle: String = "Ingen bok eller feed lastet",
    val pages: List<String> = listOf("Åpne en .EPUB / .TXT-bok eller velg NRK/VG RSS."),
    val pageIndex: Int = 0,
    val articles: List<RssArticleItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

// --- 5. Strømpriser & Aksjer ---
enum class PowerPriceRegion(val code: String, val label: String) {
    NO1("NO1", "Østlandet / Oslo"),
    NO2("NO2", "Sørlandet"),
    NO3("NO3", "Midt-Norge"),
    NO4("NO4", "Nord-Norge"),
    NO5("NO5", "Vestlandet")
}

data class PowerPriceSnapshot(
    val region: PowerPriceRegion = PowerPriceRegion.NO1,
    val currentOreKwh: Double? = null,
    val nextHourOreKwh: Double? = null,
    val minTodayOre: Double? = null,
    val maxTodayOre: Double? = null,
    val updatedAt: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

data class StockQuoteItem(
    val symbol: String,
    val shortName: String,
    val priceFormatted: String,
    val changePercent: Double,
    val currency: String
)

// --- 9. Løpe- & Trenings-HUD ---
data class FitnessSessionState(
    val active: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val steps: Int = 0,
    val distanceMeters: Float = 0f,
    val paceMinPerKm: String = "--:--",
    val speedKmh: Float = 0f,
    val laps: List<String> = emptyList()
)

// --- 10 & 11. Stemmer, Metronom & Støyvarsler ---
data class TunerSnapshot(
    val listening: Boolean = false,
    val frequencyHz: Float = 0f,
    val noteName: String = "--",
    val centsOffset: Int = 0,
    val confidence: Float = 0f
)

data class MetronomeState(
    val running: Boolean = false,
    val bpm: Int = 100,
    val beatsPerBar: Int = 4,
    val currentBeat: Int = 0
)

data class NoiseMonitorSnapshot(
    val active: Boolean = false,
    val currentDb: Int = 0,
    val peakDb: Int = 0,
    val thresholdDb: Int = 68,
    val alertTriggered: Boolean = false,
    val lastAlertTime: String = ""
)

// --- 12. QR & 2FA TOTP ---
data class TotpAccount(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secretBase32: String,
    val digits: Int = 6,
    val periodSec: Int = 30
)

// --- 13. Kode-Agent Webhook ---
data class AgentWebhookEvent(
    val id: String,
    val title: String,
    val status: String,
    val detail: String,
    val timeLabel: String
)

// --- 14. Statens vegvesen Fotoboks-, Vegarbeid- & Fjellovergang-radar ---
enum class RoadAlertType(val label: String, val shortBadge: String) {
    SPEED_CAMERA("Fotoboks (ATK)", "FOTOBOKS"),
    SECTION_CONTROL("Streknings-ATK", "SNITT-ATK"),
    ROADWORK("Vegarbeid", "VEGARBEID"),
    MOUNTAIN_PASS("Fjellovergang", "FJELL"),
    SLIPPERY_ROAD("Glatt føre / Frost", "GLATT"),
    QUEUE_INCIDENT("Kø / Hendelse", "TRAFIKK")
}

data class RoadAlertItem(
    val id: String,
    val type: RoadAlertType,
    val title: String,
    val roadName: String = "",
    val speedLimitKmh: Int? = null,
    val distanceMeters: Int,
    val lat: Double,
    val lon: Double,
    val detail: String = "",
    val isClosed: Boolean = false
)

data class DatexConfig(
    val username: String = "",
    val password: String = ""
)

data class RoadRadarState(
    val active: Boolean = false,
    val isLoading: Boolean = false,
    val currentSpeedLimitKmh: Int? = null,
    val roadTempC: Double? = null,
    val isSlipperyRisk: Boolean = false,
    val alerts: List<RoadAlertItem> = emptyList(),
    val activeWarning: RoadAlertItem? = null,
    val datexConnected: Boolean = false,
    val lastUpdated: String = "",
    val statusMessage: String = "Klar for NVDB Fotoboks & Veg-radar",
    val error: String? = null
)




