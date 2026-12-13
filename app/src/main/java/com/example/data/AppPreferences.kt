package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lenslink_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_CUSTOM_URL = stringPreferencesKey("ai_custom_url")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_TTS_ENABLED = booleanPreferencesKey("ai_tts_enabled")
        val AI_SPEECH_LOCALE = stringPreferencesKey("ai_speech_locale")

        val FLIC_SINGLE = stringPreferencesKey("flic_single")
        val FLIC_DOUBLE = stringPreferencesKey("flic_double")
        val FLIC_HOLD = stringPreferencesKey("flic_hold")
        val FLIC_VOLUME_OVERRIDE = booleanPreferencesKey("flic_volume_override")

        val HUD_FILTER = stringPreferencesKey("hud_filter")
        val HUD_MIRRORED = booleanPreferencesKey("hud_mirrored")
        val HUD_TEXT_SCALE = floatPreferencesKey("hud_text_scale")
        val HUD_BRIGHTNESS = floatPreferencesKey("hud_brightness")
        val HUD_PROJECT_BROWSER = booleanPreferencesKey("hud_project_browser")
        val HUD_USE_G1_BMP = booleanPreferencesKey("hud_use_g1_bmp")
        val HUD_INVERT_G1_BMP = booleanPreferencesKey("hud_invert_g1_bmp")
        val HUD_G1_TOUCH_NAV = booleanPreferencesKey("hud_g1_touch_nav")

        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val SCRIPTS_JSON = stringPreferencesKey("scripts_json")

        val AMBIENT_PROFILE = stringPreferencesKey("ambient_profile")
        val AMBIENT_CUSTOM_NOTE = stringPreferencesKey("ambient_custom_note")
        val AMBIENT_SPEAK = booleanPreferencesKey("ambient_speak")
        val FACE_PROFILES_JSON = stringPreferencesKey("face_profiles_json")
        val HA_BASE_URL = stringPreferencesKey("ha_base_url")
        val HA_TOKEN = stringPreferencesKey("ha_token")
        val SMART_SCENES_JSON = stringPreferencesKey("smart_scenes_json")
        val G1_CHECKLIST_JSON = stringPreferencesKey("g1_checklist_json")
        val TV_TARGET_IP = stringPreferencesKey("tv_target_ip")
    }

    val aiConfigFlow: Flow<AiConfig> = context.dataStore.data.map { prefs ->
        val providerName = prefs[Keys.AI_PROVIDER] ?: AiProviderType.ANTHROPIC_CLAUDE.name
        val provider = runCatching { AiProviderType.valueOf(providerName) }
            .getOrDefault(AiProviderType.ANTHROPIC_CLAUDE)
        AiConfig(
            provider = provider,
            apiKey = prefs[Keys.AI_API_KEY].orEmpty(),
            modelName = prefs[Keys.AI_MODEL] ?: provider.defaultModel,
            customBaseUrl = prefs[Keys.AI_CUSTOM_URL] ?: AiProviderType.CUSTOM_OPENAI_COMPAT.defaultBaseUrl,
            systemPrompt = prefs[Keys.AI_SYSTEM_PROMPT] ?: AiConfig().systemPrompt,
            ttsEnabled = prefs[Keys.AI_TTS_ENABLED] ?: true,
            speechLocaleTag = prefs[Keys.AI_SPEECH_LOCALE] ?: "nb-NO"
        )
    }

    val ambientConfigFlow: Flow<AmbientConfig> = context.dataStore.data.map { prefs ->
        AmbientConfig(
            enabled = false, // Always start off on launch for mic privacy, user toggles on
            profile = enumOrDefault(prefs[Keys.AMBIENT_PROFILE], AmbientContextProfile.GENERAL),
            customContextNote = prefs[Keys.AMBIENT_CUSTOM_NOTE].orEmpty(),
            speakSuggestions = prefs[Keys.AMBIENT_SPEAK] ?: false
        )
    }

    val flicMappingFlow: Flow<FlicMapping> = context.dataStore.data.map { prefs ->
        FlicMapping(
            singleClick = enumOrDefault(prefs[Keys.FLIC_SINGLE], FlicAction.CYCLE_NEXT),
            doubleClick = enumOrDefault(prefs[Keys.FLIC_DOUBLE], FlicAction.SELECT_ACTIVATE),
            hold = enumOrDefault(prefs[Keys.FLIC_HOLD], FlicAction.OPEN_GLASSES_MENU),
            volumeButtonsAsFlic = prefs[Keys.FLIC_VOLUME_OVERRIDE] ?: false
        )
    }

    val hudSettingsFlow: Flow<HudSettings> = context.dataStore.data.map { prefs ->
        HudSettings(
            filterMode = enumOrDefault(prefs[Keys.HUD_FILTER], HudFilterMode.HUD_CYAN),
            mirrored = prefs[Keys.HUD_MIRRORED] ?: false,
            textScale = prefs[Keys.HUD_TEXT_SCALE] ?: 1.0f,
            brightness = prefs[Keys.HUD_BRIGHTNESS] ?: 0.92f,
            projectBrowserToGlasses = prefs[Keys.HUD_PROJECT_BROWSER] ?: true,
            useG1BmpGraphics = prefs[Keys.HUD_USE_G1_BMP] ?: true,
            invertG1Bmp = prefs[Keys.HUD_INVERT_G1_BMP] ?: true,
            g1TouchNavigation = prefs[Keys.HUD_G1_TOUCH_NAV] ?: true
        )
    }

    val bookmarksFlow: Flow<List<BrowserBookmark>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.BOOKMARKS_JSON]
        if (raw.isNullOrBlank()) defaultBookmarks() else parseBookmarks(raw)
    }

    val scriptsFlow: Flow<List<TeleprompterScript>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SCRIPTS_JSON]
        if (raw.isNullOrBlank()) defaultScripts() else parseScripts(raw)
    }

    val faceProfilesFlow: Flow<List<SavedFaceProfile>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.FACE_PROFILES_JSON]
        if (raw.isNullOrBlank()) emptyList() else parseFaceProfiles(raw)
    }

    val smartHomeConfigFlow: Flow<SmartHomeConfig> = context.dataStore.data.map { prefs ->
        val rawScenes = prefs[Keys.SMART_SCENES_JSON]
        SmartHomeConfig(
            haBaseUrl = prefs[Keys.HA_BASE_URL].orEmpty(),
            haToken = prefs[Keys.HA_TOKEN].orEmpty(),
            scenes = if (rawScenes.isNullOrBlank()) SmartHomeConfig().scenes else parseScenes(rawScenes)
        )
    }

    val g1ChecklistFlow: Flow<List<G1ChecklistItem>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.G1_CHECKLIST_JSON]
        if (raw.isNullOrBlank()) emptyList() else parseChecklist(raw)
    }

    val tvTargetIpFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.TV_TARGET_IP].orEmpty()
    }

    suspend fun saveAmbientConfig(config: AmbientConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMBIENT_PROFILE] = config.profile.name
            prefs[Keys.AMBIENT_CUSTOM_NOTE] = config.customContextNote
            prefs[Keys.AMBIENT_SPEAK] = config.speakSuggestions
        }
    }

    suspend fun saveAiConfig(config: AiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = config.provider.name
            prefs[Keys.AI_API_KEY] = config.apiKey
            prefs[Keys.AI_MODEL] = config.modelName
            prefs[Keys.AI_CUSTOM_URL] = config.customBaseUrl
            prefs[Keys.AI_SYSTEM_PROMPT] = config.systemPrompt
            prefs[Keys.AI_TTS_ENABLED] = config.ttsEnabled
            prefs[Keys.AI_SPEECH_LOCALE] = config.speechLocaleTag
        }
    }

    suspend fun saveFlicMapping(mapping: FlicMapping) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLIC_SINGLE] = mapping.singleClick.name
            prefs[Keys.FLIC_DOUBLE] = mapping.doubleClick.name
            prefs[Keys.FLIC_HOLD] = mapping.hold.name
            prefs[Keys.FLIC_VOLUME_OVERRIDE] = mapping.volumeButtonsAsFlic
        }
    }

    suspend fun saveHudSettings(settings: HudSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HUD_FILTER] = settings.filterMode.name
            prefs[Keys.HUD_MIRRORED] = settings.mirrored
            prefs[Keys.HUD_TEXT_SCALE] = settings.textScale
            prefs[Keys.HUD_BRIGHTNESS] = settings.brightness
            prefs[Keys.HUD_PROJECT_BROWSER] = settings.projectBrowserToGlasses
            prefs[Keys.HUD_USE_G1_BMP] = settings.useG1BmpGraphics
            prefs[Keys.HUD_INVERT_G1_BMP] = settings.invertG1Bmp
            prefs[Keys.HUD_G1_TOUCH_NAV] = settings.g1TouchNavigation
        }
    }

    suspend fun saveBookmarks(bookmarks: List<BrowserBookmark>) {
        val arr = JSONArray()
        bookmarks.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("title", b.title)
                put("url", b.url)
            })
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.BOOKMARKS_JSON] = arr.toString()
        }
    }

    suspend fun saveScripts(scripts: List<TeleprompterScript>) {
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("content", s.content)
                put("wpm", s.wordsPerMinute)
            })
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.SCRIPTS_JSON] = arr.toString()
        }
    }

    suspend fun saveFaceProfiles(profiles: List<SavedFaceProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            val sigArr = JSONArray()
            p.signature.forEach { sigArr.put(it.toDouble()) }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("note", p.note)
                put("sig", sigArr)
            })
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.FACE_PROFILES_JSON] = arr.toString()
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private fun parseBookmarks(raw: String): List<BrowserBookmark> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                BrowserBookmark(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    url = obj.getString("url")
                )
            }
        }.getOrElse { defaultBookmarks() }
    }

    private fun parseScripts(raw: String): List<TeleprompterScript> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                TeleprompterScript(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    wordsPerMinute = obj.optInt("wpm", 110)
                )
            }
        }.getOrElse { defaultScripts() }
    }

    private fun parseFaceProfiles(raw: String): List<SavedFaceProfile> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val sigArr = obj.optJSONArray("sig") ?: JSONArray()
                val sig = (0 until sigArr.length()).map { j -> sigArr.getDouble(j).toFloat() }
                SavedFaceProfile(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    note = obj.optString("note", ""),
                    signature = sig
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveSmartHomeConfig(config: SmartHomeConfig) {
        val arr = JSONArray()
        config.scenes.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("domain", s.domain)
                put("service", s.service)
                put("entityId", s.entityId)
                put("webhookUrl", s.webhookUrl)
            })
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.HA_BASE_URL] = config.haBaseUrl
            prefs[Keys.HA_TOKEN] = config.haToken
            prefs[Keys.SMART_SCENES_JSON] = arr.toString()
        }
    }

    suspend fun saveG1Checklist(items: List<G1ChecklistItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("done", item.done)
            })
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.G1_CHECKLIST_JSON] = arr.toString()
        }
    }

    suspend fun saveTvTargetIp(ip: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TV_TARGET_IP] = ip.trim()
        }
    }

    private fun parseScenes(raw: String): List<SmartHomeScene> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SmartHomeScene(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    domain = obj.optString("domain", "light"),
                    service = obj.optString("service", "toggle"),
                    entityId = obj.optString("entityId", ""),
                    webhookUrl = obj.optString("webhookUrl", "")
                )
            }
        }.getOrElse { SmartHomeConfig().scenes }
    }

    private fun parseChecklist(raw: String): List<G1ChecklistItem> {
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                G1ChecklistItem(
                    id = obj.getString("id"),
                    text = obj.getString("text"),
                    done = obj.optBoolean("done", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun defaultBookmarks() = listOf(
            BrowserBookmark("nrk", "NRK Nyheter", "https://www.nrk.no"),
            BrowserBookmark("yr", "Yr Værvarsel", "https://www.yr.no"),
            BrowserBookmark("wiki", "Wikipedia", "https://no.wikipedia.org"),
            BrowserBookmark("ddg", "DuckDuckGo", "https://duckduckgo.com"),
            BrowserBookmark("github", "Even G1 SDK", "https://github.com/emingenc/g1_flutter_blue_plus")
        )

        fun defaultScripts() = listOf(
            TeleprompterScript(
                id = "pitch",
                title = "Brille-presentasjon",
                content = "Hei alle sammen! I dag tester jeg LensLink på smartbrillene mine. " +
                    "Alt styres direkte med én Flic-knapp i lomma: ett trykk blar videre, " +
                    "dobbeltklikk aktiverer, og langt trykk starter tale-AI eller går tilbake til menyen. " +
                    "Både nettleser, teleprompter og live teksting vises rett i synsfeltet.",
                wordsPerMinute = 115
            ),
            TeleprompterScript(
                id = "checklist",
                title = "Møte-huskeliste",
                content = "1. Status på maskinvare og Even G1 Bluetooth-tilkobling.\n" +
                    "2. Demonstrer nettleser-speiling og AI-oppsummering i brillene.\n" +
                    "3. Test Flic-knapp med 1x, 2x og Hold i sanntid.",
                wordsPerMinute = 100
            )
        )
    }
}
