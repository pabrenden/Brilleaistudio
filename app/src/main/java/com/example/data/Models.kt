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

data class AmbientConfig(
    val enabled: Boolean = false,
    val profile: AmbientContextProfile = AmbientContextProfile.GENERAL,
    val customContextNote: String = "",
    val speakSuggestions: Boolean = false,
    val suggestionCooldownSec: Int = 25
)

data class AmbientInsight(
    val id: String,
    val timeLabel: String,
    val text: String,
    val isDirectReply: Boolean,
    val providerLabel: String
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
    TV_SUBTITLES("TV-Undertekst")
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
    AI_RIDDLE_STORY("Claude Gåter", "Raske gåter & småhistorier for barn/voksne", "G1 + AI")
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



