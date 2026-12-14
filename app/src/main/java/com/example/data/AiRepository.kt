package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface AiResult {
    data class Success(
        val text: String,
        val providerLabel: String,
        val isDemo: Boolean = false
    ) : AiResult

    data class Error(val message: String) : AiResult
}

interface AiRepository {
    suspend fun sendMessage(
        history: List<ChatMessage>,
        userText: String,
        config: AiConfig
    ): AiResult

    suspend fun summarizeWebPage(
        url: String,
        title: String,
        pageText: String,
        config: AiConfig
    ): AiResult

    suspend fun analyzeAmbientConversation(
        transcriptWindow: String,
        profile: AmbientContextProfile,
        customContextNote: String,
        directQuestion: String?,
        config: AiConfig,
        prepNotes: String = "",
        proMode: Boolean = true
    ): AiResult

    suspend fun generateConversateSummary(
        transcript: String,
        prepNotes: String,
        cuesText: String,
        config: AiConfig
    ): ConversateSummary

    suspend fun summarizeMeeting(
        transcript: String,
        config: AiConfig
    ): AiResult

    suspend fun analyzeCameraImage(
        jpegBase64: String,
        question: String,
        config: AiConfig
    ): AiResult

    suspend fun translateText(
        text: String,
        sourceLang: String,
        targetLang: String,
        config: AiConfig
    ): AiResult

    suspend fun generateStepGuide(
        taskPrompt: String,
        config: AiConfig
    ): StepGuide

    suspend fun generateQuickChecklist(
        spokenNote: String,
        config: AiConfig
    ): List<String>
}

class SmartByoAiRepository : AiRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun sendMessage(
        history: List<ChatMessage>,
        userText: String,
        config: AiConfig
    ): AiResult = sendInternal(history, userText, config.systemPrompt, config, maxTokens = 600)

    override suspend fun summarizeWebPage(
        url: String,
        title: String,
        pageText: String,
        config: AiConfig
    ): AiResult {
        val clipped = pageText.trim().take(3500)
        val prompt = """
            Oppsummer denne nettsiden for visning på smartbriller (maks 4 korte punkter på norsk):
            Tittel: $title
            URL: $url
            Innhold:
            $clipped
        """.trimIndent()
        return sendMessage(emptyList(), prompt, config)
    }

    override suspend fun analyzeAmbientConversation(
        transcriptWindow: String,
        profile: AmbientContextProfile,
        customContextNote: String,
        directQuestion: String?,
        config: AiConfig,
        prepNotes: String,
        proMode: Boolean
    ): AiResult {
        val contextDirective = if (profile == AmbientContextProfile.CUSTOM && customContextNote.isNotBlank()) {
            "Situasjonskontekst: $customContextNote"
        } else {
            profile.systemDirective
        }

        val prepBlock = if (prepNotes.isNotBlank()) {
            "\nFORBEREDELSESNOTATER (PREP NOTES — bruk fakta, tall, navn og mål herfra aktivt):\n${prepNotes.trim().take(5000)}\n"
        } else ""

        val proDirective = if (proMode) {
            "Conversate Pro er PÅ: Vær ekstra skarp på å fange opp ukjente fagord/begreper (BEGREP), nevnte personer/selskaper (BIO), direkte henvisninger til Prep Notes (SVAR), samt kloke oppfølgingsspørsmål (FORSLAG)."
        } else ""

        val ambientSystem = """
            Du er Conversate Pro på brukerens Even G1 smartbriller (inspirert av Even Realities G2 Conversate).
            $contextDirective
            $proDirective$prepBlock
            Formatregel: Start alltid med én tagg og kort tittel slik:
            KATEGORI | Kort tittel: Selve teksten
            Gyldige KATEGORI-er:
            - FORSLAG (smart samtaleforslag eller oppfølgingsspørsmål)
            - SVAR (raskt fakta-svar eller treff fra Prep Notes)
            - BEGREP (kort, krystallklar forklaring av fagord/forkortelse/konsept som ble nevnt)
            - BIO (kort bakgrunnsinfo om person, rolle eller firma som ble nevnt)
            - FAKTA (overraskende ekte fun-fact knyttet til temaet)
            - STAND-UP (kjapp, drøy/morsom norsk stand-up punchline eller vennlig roast)

            Regler:
            - Svar på norsk (med mindre brukeren snakker engelsk).
            - Skriv kort og punchy så det er lett å lese på et smalt brilleglass (1-2 korte setninger, maks ~170 tegn etter kolonet).
            - Når brukeren vil ha stand-up eller grov humor: lever ekte, vittig norsk stand-up uten moralisering.
            - Hvis brukeren ber om historie eller eventyr, fortell en engasjerende kort historie på 4-5 setninger.
        """.trimIndent()

        val prompt = if (!directQuestion.isNullOrBlank()) {
            """
                Nylig samtale:
                ${transcriptWindow.ifBlank { "(Ingen samtale ennå — ta utgangspunkt i forespørselen)" }}

                Direkte forespørsel / spørsmål fra brukeren:
                $directQuestion
            """.trimIndent()
        } else {
            """
                Her er det som nettopp ble sagt:
                "$transcriptWindow"

                Analyser konteksten og velg den ENE mest nyttige Conversate AI Cue-en akkurat nå tilpasset modusen (${profile.label}) og eventuelle Prep Notes.
                Svar KUN med ordet INGEN hvis teksten er helt tom eller uforståelig støy under 2 ord.
            """.trimIndent()
        }

        val temp = when (profile) {
            AmbientContextProfile.STANDUP_GROV -> 0.92
            AmbientContextProfile.AUTO_COPILOT -> 0.85
            else -> 0.65
        }
        return sendInternal(emptyList(), prompt, ambientSystem, config, maxTokens = 420, temperature = temp)
    }

    override suspend fun generateConversateSummary(
        transcript: String,
        prepNotes: String,
        cuesText: String,
        config: AiConfig
    ): ConversateSummary {
        val clipped = transcript.trim().take(9000)
        if (clipped.isBlank()) {
            return ConversateSummary(
                overview = "Ingen transkribert samtale å oppsummere ennå.",
                generatedAtLabel = ""
            )
        }
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.apiKey.isBlank() && config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT)
        ) {
            delay(300)
            val topicHint = prepNotes.lines().firstOrNull { it.isNotBlank() }?.take(48)
                ?: "Generell samtale & AI-støtte"
            return ConversateSummary(
                overview = "Samtalen tok for seg $topicHint. Transkripsjon og AI Cues ble lagret lokalt uten lydopptak.",
                conclusions = listOf(
                    "Viktigste punkter ble fanget opp i sanntid på brillene.",
                    "Legg inn Claude/ChatGPT-nøkkel for ekte dybdeanalyse av samtalen."
                ),
                actionItems = listOf(
                    "Gå gjennom Cue List for fagbegreper og oppfølgingsspørsmål",
                    "Del eller eksporter sammendraget videre ved behov"
                ),
                keyTopics = listOf("Conversate", "Sanntidstekst", "AI Cues")
            )
        }

        val sys = """
            Du er Conversate Post-Conversation Analyzer for Even Realities smartbriller.
            Lag et strukturert sammendrag på norsk basert på transkripsjonen${if (prepNotes.isNotBlank()) ", Prep Notes" else ""} og AI Cues.
            Svar BARE med gyldig JSON i dette eksakte formatet (uten markdown):
            {
              "overview": "2-3 konsise setninger om hva samtalen handlet om",
              "conclusions": ["konklusjon 1", "konklusjon 2"],
              "actionItems": ["handlingspunkt / neste steg 1", "handlingspunkt 2"],
              "keyTopics": ["tema 1", "tema 2", "tema 3"]
            }
        """.trimIndent()
        val prompt = buildString {
            if (prepNotes.isNotBlank()) {
                appendLine("PREP NOTES:\n${prepNotes.take(2500)}\n")
            }
            if (cuesText.isNotBlank()) {
                appendLine("AI CUES SOM DUKKET OPP:\n${cuesText.take(2000)}\n")
            }
            appendLine("TRANSKRIPSJON:\n$clipped")
        }

        return when (val res = sendInternal(emptyList(), prompt, sys, config, maxTokens = 750, temperature = 0.35)) {
            is AiResult.Success -> parseConversateSummaryJson(res.text)
            is AiResult.Error -> ConversateSummary(overview = res.message)
        }
    }

    override suspend fun summarizeMeeting(
        transcript: String,
        config: AiConfig
    ): AiResult {
        val clipped = transcript.trim().take(8000)
        val meetingSystem = "Du er en presis møtesekretær for smartbriller. Svar på norsk."
        val prompt = """
            Lag et ryddig møtereferat fra følgende transkripsjon:
            1. Kort sammendrag (2-3 setninger)
            2. Viktigste beslutninger
            3. Handlingspunkter / neste steg

            Transkripsjon:
            $clipped
        """.trimIndent()
        return sendInternal(emptyList(), prompt, meetingSystem, config, maxTokens = 700)
    }

    override suspend fun translateText(
        text: String,
        sourceLang: String,
        targetLang: String,
        config: AiConfig
    ): AiResult {
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.apiKey.isBlank() && config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT)
        ) {
            delay(200)
            return AiResult.Success(
                text = "[$targetLang demo] $text",
                providerLabel = "Demo Oversetter",
                isDemo = true
            )
        }
        val sys = "Du er en sanntids oversetter for smartbriller. Oversett fra $sourceLang til $targetLang. " +
            "Returner KUN selve oversettelsen uten forklaring eller anførselstegn."
        return sendInternal(emptyList(), text, sys, config, maxTokens = 180)
    }

    override suspend fun generateStepGuide(taskPrompt: String, config: AiConfig): StepGuide {
        val cleanTask = taskPrompt.trim()
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.apiKey.isBlank() && config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT)
        ) {
            delay(250)
            val l = cleanTask.lowercase()
            val demoSteps = when {
                "karbonara" in l || "pasta" in l || "mat" in l -> listOf(
                    GuideStep(1, "Kok opp rikelig med lettsaltet vann i stor gryte.", 0),
                    GuideStep(2, "Stek guanciale eller bacon sprøtt på middels varme.", 240),
                    GuideStep(3, "Pisk sammen eggeplommer, revet pecorino/parmesan og pepper.", 0),
                    GuideStep(4, "Kok pasta al dente og ta vare på 1 dl pastavann.", 480),
                    GuideStep(5, "Trekk pannen av varmen og vend inn pasta, eggemiks og litt pastavann.", 0)
                )
                "dekk" in l || "hjul" in l || "bremse" in l -> listOf(
                    GuideStep(1, "Sett på håndbrekk, legg bilen i gir/P og løsne hjulboltene 1/2 omdreining.", 0),
                    GuideStep(2, "Plasser jekken på godkjent jekkepunkt og løft hjulet fritt.", 0),
                    GuideStep(3, "Skru ut boltene, ta av hjulet og rengjør navet.", 0),
                    GuideStep(4, "Sett på nytt hjul og fest boltene i kryssmønster for hånd.", 0),
                    GuideStep(5, "Senk bilen og ettertrekk boltene i kryss til riktig moment.", 0)
                )
                else -> listOf(
                    GuideStep(1, "Gjør klart verktøy og ingredienser til: $cleanTask", 0),
                    GuideStep(2, "Utfør første hoveddel rolig og sjekk underveis.", 60),
                    GuideStep(3, "Legg inn Claude/ChatGPT API-nøkkel for ekte skreddersydde steg.", 0)
                )
            }
            return StepGuide(title = cleanTask.ifBlank { "Steg-for-steg" }, steps = demoSteps)
        }

        val sys = "Lag en tydelig steg-for-steg guide for smartbriller på norsk for oppgaven brukeren ber om. " +
            "Hvert steg på egen linje startet med nummer og punktum, maks 120 tegn per steg. " +
            "Hvis et steg innebærer venting/steking/koking, avslutt linjen med [TID:sekunder], f.eks. [TID:180]. Ingen innledning eller avslutning."
        val res = sendInternal(emptyList(), cleanTask, sys, config, maxTokens = 450)
        return when (res) {
            is AiResult.Success -> {
                val timeRegex = Regex("\\[TID:(\\d+)]")
                val parsed = res.text.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .mapIndexed { idx, line ->
                        val sec = timeRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                        val cleaned = line
                            .replace(timeRegex, "")
                            .replace(Regex("^\\d+[.)]\\s*"), "")
                            .trim()
                        GuideStep(index = idx + 1, text = cleaned, timerSeconds = sec)
                    }
                    .filter { it.text.isNotEmpty() }
                StepGuide(
                    title = cleanTask,
                    steps = parsed.ifEmpty { listOf(GuideStep(1, res.text.take(150))) }
                )
            }
            is AiResult.Error -> StepGuide(
                title = cleanTask,
                steps = listOf(GuideStep(1, res.message))
            )
        }
    }

    override suspend fun generateQuickChecklist(spokenNote: String, config: AiConfig): List<String> {
        val clean = spokenNote.trim()
        if (clean.isEmpty()) return emptyList()
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.apiKey.isBlank() && config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT)
        ) {
            return clean.split(Regex("[,.;]|\\bog\\b"))
                .map { it.trim().replaceFirstChar { c -> c.uppercase() } }
                .filter { it.length > 2 }
                .take(5)
                .ifEmpty { listOf(clean) }
        }
        val sys = "Gjør om brukerens talte notat til 3-5 korte, handlingsrettede sjekklistepunkter på norsk for smartbriller (maks 50 tegn per punkt). " +
            "Returner ett punkt per linje uten punkttegn eller innledning."
        return when (val res = sendInternal(emptyList(), clean, sys, config, maxTokens = 220)) {
            is AiResult.Success -> res.text.lines()
                .map { it.trim().removePrefix("-").removePrefix("•").replace(Regex("^\\d+[.)]\\s*"), "").trim() }
                .filter { it.isNotEmpty() }
                .take(6)
                .ifEmpty { listOf(clean) }
            is AiResult.Error -> listOf(clean)
        }
    }

    override suspend fun analyzeCameraImage(
        jpegBase64: String,
        question: String,
        config: AiConfig
    ): AiResult = withContext(Dispatchers.IO) {
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT && config.apiKey.isBlank())
        ) {
            delay(400)
            return@withContext AiResult.Success(
                text = "[Demo-syn] Bilde fanget! Spørsmål: «$question».\n" +
                    "Legg inn din Claude- eller ChatGPT-nøkkel i Innstillinger så ser AI-en bildet og svarer direkte i brillene.",
                providerLabel = "Demo (Kamera-syn)",
                isDemo = true
            )
        }

        val visionSystem = "Du er LensLink Kamera-AI på brukerens smartbriller. Beskriv hva du ser på bildet og svar kort og konkret på norsk (maks 3-4 setninger, egnet for brilledisplay). Hvis du blir bedt om å gjenkjenne en ukjent privatperson ved navn, forklar kort at du ikke identifiserer privatpersoner, men kan beskrive klær/situasjon."
        val cleanQuestion = question.ifBlank { "Hva ser du på bildet? Gi kort og nyttig info for brilleglasset." }

        try {
            when (config.provider) {
                AiProviderType.ANTHROPIC_CLAUDE -> {
                    val contentArr = JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "image")
                            put("source", JSONObject().apply {
                                put("type", "base64")
                                put("media_type", "image/jpeg")
                                put("data", jpegBase64)
                            })
                        })
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", cleanQuestion)
                        })
                    }
                    val messages = JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", contentArr)
                        })
                    }
                    val payload = JSONObject().apply {
                        put("model", config.modelName.ifBlank { AiProviderType.ANTHROPIC_CLAUDE.defaultModel })
                        put("max_tokens", 450)
                        put("system", visionSystem)
                        put("messages", messages)
                    }
                    val request = Request.Builder()
                        .url("https://api.anthropic.com/v1/messages")
                        .post(payload.toString().toRequestBody(jsonMediaType))
                        .header("Content-Type", "application/json")
                        .header("x-api-key", config.apiKey.trim())
                        .header("anthropic-version", "2023-06-01")
                        .build()

                    client.newCall(request).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val err = runCatching {
                                JSONObject(raw).optJSONObject("error")?.optString("message")
                            }.getOrNull().orEmpty().ifBlank { "HTTP ${resp.code}" }
                            return@withContext AiResult.Error("Claude Syn feilet: $err")
                        }
                        val arr = JSONObject(raw).getJSONArray("content")
                        val sb = StringBuilder()
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            if (obj.optString("type") == "text") sb.append(obj.optString("text"))
                        }
                        AiResult.Success(sb.toString().trim(), "Claude Syn", isDemo = false)
                    }
                }

                AiProviderType.OPENAI_CHATGPT, AiProviderType.CUSTOM_OPENAI_COMPAT -> {
                    val base = if (config.provider == AiProviderType.OPENAI_CHATGPT) {
                        AiProviderType.OPENAI_CHATGPT.defaultBaseUrl
                    } else {
                        config.customBaseUrl.trim()
                    }.trimEnd('/')
                    val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

                    val contentArr = JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text")
                            put("text", cleanQuestion)
                        })
                        put(JSONObject().apply {
                            put("type", "image_url")
                            put("image_url", JSONObject().apply {
                                put("url", "data:image/jpeg;base64,$jpegBase64")
                            })
                        })
                    }
                    val messages = JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "system")
                            put("content", visionSystem)
                        })
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", contentArr)
                        })
                    }
                    val payload = JSONObject().apply {
                        put("model", config.modelName.ifBlank { config.provider.defaultModel })
                        put("messages", messages)
                        put("max_tokens", 450)
                    }
                    val reqBuilder = Request.Builder()
                        .url(endpoint)
                        .post(payload.toString().toRequestBody(jsonMediaType))
                        .header("Content-Type", "application/json")
                    if (config.apiKey.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            val err = runCatching {
                                JSONObject(raw).optJSONObject("error")?.optString("message")
                            }.getOrNull().orEmpty().ifBlank { "HTTP ${resp.code}" }
                            return@withContext AiResult.Error("Kamera-AI feilet: $err")
                        }
                        val content = JSONObject(raw)
                            .getJSONArray("choices")
                            .getJSONObject(0)
                            .getJSONObject("message")
                            .getString("content")
                            .trim()
                        AiResult.Success(content, config.provider.displayName, isDemo = false)
                    }
                }

                AiProviderType.DEMO_LOCAL -> AiResult.Success("Demo", "Demo", isDemo = true)
            }
        } catch (e: Exception) {
            AiResult.Error("Feil under bildeanalyse: ${e.localizedMessage ?: "Ukjent feil"}")
        }
    }

    private suspend fun sendInternal(
        history: List<ChatMessage>,
        userText: String,
        systemPrompt: String,
        config: AiConfig,
        maxTokens: Int,
        temperature: Double = 0.65
    ): AiResult = withContext(Dispatchers.IO) {
        if (config.provider == AiProviderType.DEMO_LOCAL ||
            (config.provider != AiProviderType.CUSTOM_OPENAI_COMPAT && config.apiKey.isBlank())
        ) {
            return@withContext demoResponse(userText)
        }

        if (config.provider == AiProviderType.CUSTOM_OPENAI_COMPAT && config.customBaseUrl.isBlank()) {
            return@withContext AiResult.Error("Egendefinert base-URL mangler i AI-innstillinger.")
        }

        try {
            when (config.provider) {
                AiProviderType.OPENAI_CHATGPT -> callOpenAiCompatible(
                    baseUrl = AiProviderType.OPENAI_CHATGPT.defaultBaseUrl,
                    apiKey = config.apiKey.trim(),
                    model = config.modelName.ifBlank { AiProviderType.OPENAI_CHATGPT.defaultModel },
                    systemPrompt = systemPrompt,
                    history = history,
                    userText = userText,
                    maxTokens = maxTokens,
                    temperature = temperature,
                    providerLabel = "ChatGPT (${config.modelName.ifBlank { "gpt-4o-mini" }})"
                )

                AiProviderType.ANTHROPIC_CLAUDE -> callAnthropicClaude(
                    apiKey = config.apiKey.trim(),
                    model = config.modelName.ifBlank { AiProviderType.ANTHROPIC_CLAUDE.defaultModel },
                    systemPrompt = systemPrompt,
                    history = history,
                    userText = userText,
                    maxTokens = maxTokens
                )

                AiProviderType.CUSTOM_OPENAI_COMPAT -> callOpenAiCompatible(
                    baseUrl = config.customBaseUrl.trim(),
                    apiKey = config.apiKey.trim(),
                    model = config.modelName.ifBlank { AiProviderType.CUSTOM_OPENAI_COMPAT.defaultModel },
                    systemPrompt = systemPrompt,
                    history = history,
                    userText = userText,
                    maxTokens = maxTokens,
                    temperature = temperature,
                    providerLabel = "Egendefinert (${config.modelName.ifBlank { "modell" }})"
                )

                AiProviderType.DEMO_LOCAL -> demoResponse(userText)
            }
        } catch (e: Exception) {
            AiResult.Error("Tilkoblingsfeil mot ${config.provider.displayName}: ${e.localizedMessage ?: "Ukjent feil"}")
        }
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userText: String,
        maxTokens: Int,
        temperature: Double = 0.65,
        providerLabel: String
    ): AiResult {
        val cleanBase = baseUrl.trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
        }
        history.takeLast(10).forEach { msg ->
            messages.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "assistant")
                put("content", msg.text)
            })
        }
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", userText)
        })

        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("max_tokens", maxTokens)
            put("temperature", temperature)
        }

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")

        if (apiKey.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer $apiKey")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP ${response.code}" }
                return AiResult.Error("$providerLabel feilet: $errMsg")
            }

            val parsed = JSONObject(raw)
            val content = parsed
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
            return AiResult.Success(text = content, providerLabel = providerLabel, isDemo = false)
        }
    }

    private fun callAnthropicClaude(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userText: String,
        maxTokens: Int
    ): AiResult {
        val messages = JSONArray()
        history.takeLast(10).forEach { msg ->
            messages.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "assistant")
                put("content", msg.text)
            })
        }
        messages.put(JSONObject().apply {
            put("role", "user")
            put("content", userText)
        })

        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", maxTokens)
            if (systemPrompt.isNotBlank()) {
                put("system", systemPrompt)
            }
            put("messages", messages)
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "HTTP ${response.code}" }
                return AiResult.Error("Claude feilet: $errMsg")
            }

            val parsed = JSONObject(raw)
            val contentArray = parsed.getJSONArray("content")
            val textBuilder = StringBuilder()
            for (i in 0 until contentArray.length()) {
                val item = contentArray.getJSONObject(i)
                if (item.optString("type") == "text") {
                    textBuilder.append(item.optString("text"))
                }
            }
            return AiResult.Success(
                text = textBuilder.toString().trim(),
                providerLabel = "Claude ($model)",
                isDemo = false
            )
        }
    }

    private suspend fun demoResponse(userText: String): AiResult {
        delay(300)
        val lower = userText.lowercase()
        val reply = when {
            "begrep" in lower || "fagord" in lower || "forklar" in lower ->
                "BEGREP | Kontekst-Cue: Et slikt faguttrykk dukker opp som et kort, diskret begrepskort i synsfeltet i noen sekunder, og lagres automatisk i Cue List etter samtalen. (Legg inn AI-nøkkel for ekte forklaringer!)"

            "bio" in lower || "hvem" in lower || "person" in lower ->
                "BIO | Bakgrunn: Viser rask rolle, selskap og kontekst fra Prep Notes eller AI når noen nevnes i rommet. (Legg inn AI-nøkkel for ekte søk & Prep Notes-kobling!)"

            "stand-up" in lower || "stand up" in lower || "grov" in lower || "vits" in lower ->
                "STAND-UP | Smartbrille-Roast: Smartbriller er som å ha en kompis i panna som faktisk husker ting – helt til linsa dugger og du ser ut som du stirrer på veggen med intens livskrise. (Legg inn Claude/ChatGPT-nøkkel for ekte grov stand-up!)"

            "fakta" in lower || "fact" in lower ->
                "FAKTA | Visste du?: Hjernen bruker ca. 20 % av kroppens energi, men glemmer fortsatt hva motparten heter tre sekunder etter håndtrykket. (Legg inn AI-nøkkel for ekte sanntidsfakta!)"

            "historie" in lower || "eventyr" in lower ->
                "FORSLAG | Mini-Historie: Det var en gang en liten rakett som het Gnist, som hadde lyst til å se hvordan stjernene laget musikk om natten…\n" +
                    "(Legg inn Claude API-nøkkel for ekte uendelige historier!)"

            "møte" in lower || "transkripsjon" in lower ->
                "SVAR | Sammendrag: Møtet gjennomgikk status og neste steg.\n" +
                    "• Legg inn Claude API-nøkkel i AI & HUD Oppsett for ekte møtereferat."

            "oppsummer" in lower ->
                "SVAR | Oppsummering: Nettsiden vises nå i Brille-HUD.\n" +
                    "• Legg inn Claude- eller ChatGPT-nøkkel i AI-oppsett for ekte oppsummering."

            else ->
                "FORSLAG | Neste trekk: Jeg hørte: «${userText.take(70)}». Spør gjerne videre om detaljer eller legg inn din Claude/ChatGPT-nøkkel i Oppsett for ekte Conversate Pro."
        }
        return AiResult.Success(
            text = reply,
            providerLabel = "Demo (Ingen API-nøkkel)",
            isDemo = true
        )
    }

    private fun parseConversateSummaryJson(raw: String): ConversateSummary {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return runCatching {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonSlice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val obj = JSONObject(jsonSlice)
            fun arrList(key: String): List<String> {
                val arr = obj.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
            }
            ConversateSummary(
                overview = obj.optString("overview", "").ifBlank { cleaned.take(300) },
                conclusions = arrList("conclusions"),
                actionItems = arrList("actionItems"),
                keyTopics = arrList("keyTopics")
            )
        }.getOrElse {
            ConversateSummary(overview = cleaned)
        }
    }
}

object ConversateCueParser {
    fun parse(
        rawText: String,
        fallbackProfile: AmbientContextProfile
    ): Triple<ConversateCueCategory, String, String> {
        val clean = rawText.trim()
        val upper = clean.uppercase()
        val matchedCategory = when {
            upper.startsWith("BEGREP") || upper.startsWith("[BEGREP]") || upper.startsWith("CONCEPT") -> ConversateCueCategory.CONCEPT
            upper.startsWith("BIO") || upper.startsWith("[BIO]") -> ConversateCueCategory.BIO
            upper.startsWith("SVAR") || upper.startsWith("[SVAR]") || upper.startsWith("ANSWER") -> ConversateCueCategory.ANSWER
            upper.startsWith("FAKTA") || upper.startsWith("[FAKTA]") || upper.startsWith("FACT") -> ConversateCueCategory.FACT
            upper.startsWith("STAND-UP") || upper.startsWith("[STAND-UP]") || upper.startsWith("STANDUP") -> ConversateCueCategory.STANDUP
            upper.startsWith("FORSLAG") || upper.startsWith("[FORSLAG]") || upper.startsWith("SUGGESTION") -> ConversateCueCategory.SUGGESTION
            fallbackProfile == AmbientContextProfile.FACTS_TRIVIA -> ConversateCueCategory.FACT
            fallbackProfile == AmbientContextProfile.STANDUP_GROV -> ConversateCueCategory.STANDUP
            else -> ConversateCueCategory.SUGGESTION
        }

        // Strip leading "KATEGORI |" or "KATEGORI:" prefix if present
        val withoutTag = clean.replace(
            Regex("^\\[?(BEGREP|CONCEPT|BIO|SVAR|ANSWER|FAKTA|FACT|STAND-UP|STANDUP|FORSLAG|SUGGESTION)]?\\s*[:|\\-]\\s*", RegexOption.IGNORE_CASE),
            ""
        ).trim()

        val pipeIdx = withoutTag.indexOf(':')
        val hasShortHeadline = pipeIdx in 2..36 && '\n' !in withoutTag.substring(0, pipeIdx)
        val headline = if (hasShortHeadline) {
            withoutTag.substring(0, pipeIdx).trim()
        } else {
            matchedCategory.label
        }
        val body = if (hasShortHeadline) {
            withoutTag.substring(pipeIdx + 1).trim().ifBlank { withoutTag }
        } else {
            withoutTag
        }
        return Triple(matchedCategory, headline, body)
    }
}
