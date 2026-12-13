package com.example.ui

import com.example.data.AiConfig
import com.example.data.AiRepository
import com.example.data.AiResult
import com.example.data.FlashcardItem
import com.example.data.G1MiniApp
import com.example.data.HudContentMode
import com.example.data.HudSettings
import com.example.data.LiveTickerSnapshot
import com.example.hardware.BleDeviceHub
import com.example.hardware.EvenG1Graphics
import com.example.hardware.NavigationManager
import com.example.hardware.VoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MiniAppsController(
    private val scope: CoroutineScope,
    private val bleHub: BleDeviceHub,
    private val voiceEngine: VoiceEngine,
    private val aiRepository: AiRepository,
    private val navigationManager: NavigationManager,
    private val getAiConfig: () -> AiConfig,
    private val getHudSettings: () -> HudSettings,
    private val onPushHud: (HudContentMode, String, String) -> Unit
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val _activeApp = MutableStateFlow(G1MiniApp.FLIC_RUNNER)
    val activeApp: StateFlow<G1MiniApp> = _activeApp.asStateFlow()

    // Runner Game
    private val _runnerPlayerY = MutableStateFlow(0f)
    val runnerPlayerY: StateFlow<Float> = _runnerPlayerY.asStateFlow()
    private val _runnerObstacleX = MutableStateFlow(0.95f)
    val runnerObstacleX: StateFlow<Float> = _runnerObstacleX.asStateFlow()
    private val _runnerScore = MutableStateFlow(0)
    val runnerScore: StateFlow<Int> = _runnerScore.asStateFlow()
    private val _runnerGameOver = MutableStateFlow(false)
    val runnerGameOver: StateFlow<Boolean> = _runnerGameOver.asStateFlow()
    private val _runnerRunning = MutableStateFlow(false)
    val runnerRunning: StateFlow<Boolean> = _runnerRunning.asStateFlow()
    private var runnerVelY = 0f
    private var runnerJob: Job? = null
    private var runnerFrameTick = 0

    // Pomodoro (G2 port)
    private val _pomodoroSecondsLeft = MutableStateFlow(25 * 60)
    val pomodoroSecondsLeft: StateFlow<Int> = _pomodoroSecondsLeft.asStateFlow()
    private val _pomodoroIsBreak = MutableStateFlow(false)
    val pomodoroIsBreak: StateFlow<Boolean> = _pomodoroIsBreak.asStateFlow()
    private val _pomodoroRunning = MutableStateFlow(false)
    val pomodoroRunning: StateFlow<Boolean> = _pomodoroRunning.asStateFlow()
    private var pomodoroJob: Job? = null

    // Language Flashcards (G2 port)
    val flashcards = listOf(
        FlashcardItem("Spansk", "Buenos días", "God morgen", "bwe-nos di-as"),
        FlashcardItem("Spansk", "¿Dónde está el baño?", "Hvor er toalettet?", "don-de es-ta el ban-jo"),
        FlashcardItem("Spansk", "La cuenta, por favor", "Regningen, takk", "la kwen-ta por fa-vor"),
        FlashcardItem("Fransk", "Merci beaucoup", "Tusen takk", "mer-si bo-ku"),
        FlashcardItem("Fransk", "Un café, s'il vous plaît", "En kaffe, takk", "øn ka-fe sil vu ple"),
        FlashcardItem("Japansk", "Arigatō gozaimasu", "Tusen takk", "a-ri-ga-tå go-zai-mas"),
        FlashcardItem("Japansk", "Sumimasen", "Unnskyld / Beklager", "su-mi-ma-sen"),
        FlashcardItem("Tysk", "Guten Tag!", "God dag!", "gu-ten tag")
    )
    private val _flashcardIndex = MutableStateFlow(0)
    val flashcardIndex: StateFlow<Int> = _flashcardIndex.asStateFlow()
    private val _flashcardRevealed = MutableStateFlow(false)
    val flashcardRevealed: StateFlow<Boolean> = _flashcardRevealed.asStateFlow()

    // Live Weather & Crypto Ticker (G2 port)
    private val _ticker = MutableStateFlow(LiveTickerSnapshot())
    val ticker: StateFlow<LiveTickerSnapshot> = _ticker.asStateFlow()

    // HIIT Interval Trainer (G2 port)
    private val _hiitSecondsLeft = MutableStateFlow(20)
    val hiitSecondsLeft: StateFlow<Int> = _hiitSecondsLeft.asStateFlow()
    private val _hiitIsRest = MutableStateFlow(false)
    val hiitIsRest: StateFlow<Boolean> = _hiitIsRest.asStateFlow()
    private val _hiitRound = MutableStateFlow(1)
    val hiitRound: StateFlow<Int> = _hiitRound.asStateFlow()
    private val _hiitRunning = MutableStateFlow(false)
    val hiitRunning: StateFlow<Boolean> = _hiitRunning.asStateFlow()
    private var hiitJob: Job? = null

    // AI Riddles & Stories
    private val _riddleText = MutableStateFlow("Trykk «Ny Gåte» eller «Kort Historie» for innhold rett i brillene.")
    val riddleText: StateFlow<String> = _riddleText.asStateFlow()
    private val _riddleLoading = MutableStateFlow(false)
    val riddleLoading: StateFlow<Boolean> = _riddleLoading.asStateFlow()

    fun selectApp(app: G1MiniApp) {
        _activeApp.value = app
        when (app) {
            G1MiniApp.FLIC_RUNNER -> pushRunnerHud(sendG1 = true)
            G1MiniApp.POMODORO_FOCUS -> pushTimerHud(
                title = "Pomodoro Fokus",
                phase = if (_pomodoroIsBreak.value) "PAUSE" else "FOKUS",
                secs = _pomodoroSecondsLeft.value,
                total = if (_pomodoroIsBreak.value) 300 else 1500
            )
            G1MiniApp.LANGUAGE_FLASHCARDS -> pushFlashcardHud()
            G1MiniApp.WEATHER_CRYPTO_TICKER -> {
                if (_ticker.value.updatedAt.isBlank()) refreshLiveTicker() else pushTickerHud()
            }
            G1MiniApp.HIIT_INTERVAL -> pushTimerHud(
                title = "HIIT Runde ${_hiitRound.value}",
                phase = if (_hiitIsRest.value) "HVIL" else "KJØR!",
                secs = _hiitSecondsLeft.value,
                total = if (_hiitIsRest.value) 10 else 20
            )
            G1MiniApp.AI_RIDDLE_STORY -> {
                onPushHud(HudContentMode.MINI_APPS, "Claude Gåte/Historie", _riddleText.value)
                bleHub.sendHudTextToG1(_riddleText.value)
            }
        }
    }

    fun handleFlicCycle(): Boolean {
        when (_activeApp.value) {
            G1MiniApp.FLIC_RUNNER -> runnerJumpOrRestart()
            G1MiniApp.POMODORO_FOCUS -> togglePomodoro()
            G1MiniApp.LANGUAGE_FLASHCARDS -> flipFlashcard()
            G1MiniApp.WEATHER_CRYPTO_TICKER -> refreshLiveTicker()
            G1MiniApp.HIIT_INTERVAL -> toggleHiit()
            G1MiniApp.AI_RIDDLE_STORY -> generateRiddleOrStory("Lag en kort og morsom gåte med svar i parentes.")
        }
        return true
    }

    fun handleFlicSelect(): Boolean {
        when (_activeApp.value) {
            G1MiniApp.FLIC_RUNNER -> toggleRunnerPause()
            G1MiniApp.POMODORO_FOCUS -> resetAndSwitchPomodoro()
            G1MiniApp.LANGUAGE_FLASHCARDS -> nextFlashcard()
            G1MiniApp.WEATHER_CRYPTO_TICKER -> {
                val nextIdx = (_activeApp.value.ordinal + 1) % G1MiniApp.entries.size
                selectApp(G1MiniApp.entries[nextIdx])
            }
            G1MiniApp.HIIT_INTERVAL -> resetHiit()
            G1MiniApp.AI_RIDDLE_STORY -> generateRiddleOrStory("Fortell en kort, koselig mini-historie på 4 setninger.")
        }
        return true
    }

    // --- Flic Runner ---
    fun runnerJumpOrRestart() {
        if (_runnerGameOver.value || !_runnerRunning.value) {
            _runnerGameOver.value = false
            _runnerScore.value = 0
            _runnerPlayerY.value = 0f
            _runnerObstacleX.value = 0.96f
            runnerVelY = 0f
            startRunnerLoop()
            return
        }
        if (_runnerPlayerY.value <= 0.06f) {
            runnerVelY = 0.17f
        }
    }

    fun toggleRunnerPause() {
        if (_runnerRunning.value) {
            runnerJob?.cancel()
            _runnerRunning.value = false
        } else if (!_runnerGameOver.value) {
            startRunnerLoop()
        }
    }

    private fun startRunnerLoop() {
        runnerJob?.cancel()
        _runnerRunning.value = true
        runnerJob = scope.launch {
            while (isActive && _runnerRunning.value && !_runnerGameOver.value) {
                var py = _runnerPlayerY.value + runnerVelY
                runnerVelY -= 0.022f
                if (py <= 0f) {
                    py = 0f
                    runnerVelY = 0f
                }
                _runnerPlayerY.value = py.coerceAtMost(1f)

                var ox = _runnerObstacleX.value - 0.045f
                if (ox < -0.04f) {
                    ox = 1.0f
                    _runnerScore.value += 1
                }
                _runnerObstacleX.value = ox

                // Collision check around player x ~ 0.12..0.17
                if (ox in 0.11f..0.17f && py < 0.28f) {
                    _runnerGameOver.value = true
                    _runnerRunning.value = false
                    pushRunnerHud(sendG1 = true)
                    break
                }

                runnerFrameTick++
                if (runnerFrameTick % 4 == 0) {
                    pushRunnerHud(sendG1 = true)
                }
                delay(75L)
            }
        }
    }

    private fun pushRunnerHud(sendG1: Boolean) {
        val score = _runnerScore.value
        val status = if (_runnerGameOver.value) "KRÆSJ! Poeng: $score" else "Poeng: $score • Flic 1x: Hopp"
        onPushHud(HudContentMode.MINI_APPS, "Flic Runner (G1 Spill)", status)
        if (!sendG1) return
        if (getHudSettings().useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderRunnerGameBmp(
                playerY = _runnerPlayerY.value,
                obstacleX = _runnerObstacleX.value,
                score = score,
                gameOver = _runnerGameOver.value
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, getHudSettings().invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("FLIC RUNNER • $status")
        }
    }

    // --- Pomodoro ---
    fun togglePomodoro() {
        if (_pomodoroRunning.value) {
            pomodoroJob?.cancel()
            _pomodoroRunning.value = false
            return
        }
        _pomodoroRunning.value = true
        pomodoroJob = scope.launch {
            while (isActive && _pomodoroRunning.value) {
                delay(1000L)
                val left = _pomodoroSecondsLeft.value - 1
                if (left <= 0) {
                    val nextBreak = !_pomodoroIsBreak.value
                    _pomodoroIsBreak.value = nextBreak
                    _pomodoroSecondsLeft.value = if (nextBreak) 5 * 60 else 25 * 60
                    voiceEngine.speak(if (nextBreak) "Fokus ferdig. Tid for 5 minutters pause!" else "Pause over. Ny fokusøkt!", getAiConfig().speechLocaleTag)
                } else {
                    _pomodoroSecondsLeft.value = left
                }
                if (left % 5 == 0 || left <= 3) {
                    pushTimerHud(
                        title = "Pomodoro Fokus",
                        phase = if (_pomodoroIsBreak.value) "PAUSE" else "FOKUS",
                        secs = _pomodoroSecondsLeft.value,
                        total = if (_pomodoroIsBreak.value) 300 else 1500
                    )
                }
            }
        }
    }

    fun resetAndSwitchPomodoro() {
        pomodoroJob?.cancel()
        _pomodoroRunning.value = false
        val nextBreak = !_pomodoroIsBreak.value
        _pomodoroIsBreak.value = nextBreak
        _pomodoroSecondsLeft.value = if (nextBreak) 5 * 60 else 25 * 60
        pushTimerHud(
            title = "Pomodoro Fokus",
            phase = if (nextBreak) "PAUSE" else "FOKUS",
            secs = _pomodoroSecondsLeft.value,
            total = if (nextBreak) 300 else 1500
        )
    }

    // --- Flashcards ---
    fun flipFlashcard() {
        _flashcardRevealed.value = !_flashcardRevealed.value
        pushFlashcardHud()
    }

    fun nextFlashcard() {
        _flashcardIndex.value = (_flashcardIndex.value + 1) % flashcards.size
        _flashcardRevealed.value = false
        pushFlashcardHud()
    }

    private fun pushFlashcardHud() {
        val card = flashcards[_flashcardIndex.value]
        val revealed = _flashcardRevealed.value
        val idxStr = "${_flashcardIndex.value + 1}/${flashcards.size}"
        val body = if (revealed) {
            "${card.foreignWord}\n= ${card.norwegianMeaning} (${card.pronunciationHint})"
        } else {
            "${card.foreignWord}\nTrykk Flic 1x for oversettelse"
        }
        onPushHud(HudContentMode.MINI_APPS, "Språktrener • ${card.language}", body)
        if (getHudSettings().useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderFlashcardBmp(card.language, card.foreignWord, card.norwegianMeaning, revealed, idxStr)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, getHudSettings().invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(body)
        }
    }

    // --- Live Weather & Crypto Ticker ---
    fun refreshLiveTicker() {
        scope.launch {
            _ticker.value = _ticker.value.copy(isLoading = true, error = null)
            val nav = navigationManager.state.value
            val lat = nav.currentLat
            val lon = nav.currentLon
            val updated = withContext(Dispatchers.IO) {
                runCatching {
                    val wReq = Request.Builder()
                        .url("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,wind_speed_10m,weather_code")
                        .build()
                    var temp = "--°C"
                    var wind = "-- km/t"
                    var wDesc = "Ukjent"
                    httpClient.newCall(wReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val cur = JSONObject(resp.body?.string().orEmpty()).optJSONObject("current")
                            if (cur != null) {
                                temp = String.format(Locale.US, "%.1f°C", cur.optDouble("temperature_2m", 0.0))
                                wind = "${cur.optDouble("wind_speed_10m", 0.0).toInt()} km/t"
                                wDesc = weatherCodeNorwegian(cur.optInt("weather_code", 0))
                            }
                        }
                    }

                    val cReq = Request.Builder()
                        .url("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=nok")
                        .build()
                    var btc = "-- kr"
                    var eth = "-- kr"
                    httpClient.newCall(cReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = JSONObject(resp.body?.string().orEmpty())
                            val btcVal = json.optJSONObject("bitcoin")?.optLong("nok", 0L) ?: 0L
                            val ethVal = json.optJSONObject("ethereum")?.optLong("nok", 0L) ?: 0L
                            if (btcVal > 0) btc = "%,d kr".format(btcVal).replace(',', ' ')
                            if (ethVal > 0) eth = "%,d kr".format(ethVal).replace(',', ' ')
                        }
                    }

                    LiveTickerSnapshot(
                        locationLabel = if (nav.hasGpsLock) "GPS" else "Oslo",
                        tempCelsius = temp,
                        windKmh = wind,
                        weatherDesc = wDesc,
                        btcNok = btc,
                        ethNok = eth,
                        updatedAt = timeFmt.format(Date()),
                        isLoading = false,
                        error = null
                    )
                }.getOrElse { err ->
                    _ticker.value.copy(isLoading = false, error = "Kunne ikke hente live-data: ${err.localizedMessage}")
                }
            }
            _ticker.value = updated
            pushTickerHud()
        }
    }

    private fun pushTickerHud() {
        val t = _ticker.value
        val txt = "${t.locationLabel}: ${t.tempCelsius} (${t.weatherDesc}, ${t.windKmh})\nBTC: ${t.btcNok}  •  ETH: ${t.ethNok}"
        onPushHud(HudContentMode.MINI_APPS, "Live Vær & Krypto", txt)
        if (getHudSettings().useG1BmpGraphics) {
            val bmp = EvenG1Graphics.renderWeatherCryptoBmp(
                locationLabel = t.locationLabel,
                tempCelsius = t.tempCelsius,
                windKmh = t.windKmh,
                weatherDesc = t.weatherDesc,
                btcNok = t.btcNok,
                ethNok = t.ethNok,
                updatedAt = t.updatedAt
            )
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, getHudSettings().invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1(txt)
        }
    }

    // --- HIIT Interval ---
    fun toggleHiit() {
        if (_hiitRunning.value) {
            hiitJob?.cancel()
            _hiitRunning.value = false
            return
        }
        _hiitRunning.value = true
        voiceEngine.speak(if (_hiitIsRest.value) "Pause" else "Kjør!", getAiConfig().speechLocaleTag)
        hiitJob = scope.launch {
            while (isActive && _hiitRunning.value) {
                delay(1000L)
                val left = _hiitSecondsLeft.value - 1
                if (left <= 0) {
                    val nextRest = !_hiitIsRest.value
                    _hiitIsRest.value = nextRest
                    if (!nextRest) _hiitRound.value += 1
                    _hiitSecondsLeft.value = if (nextRest) 10 else 20
                    voiceEngine.speak(
                        if (nextRest) "Hvil i 10 sekunder" else "Runde ${_hiitRound.value}. Kjør!",
                        getAiConfig().speechLocaleTag
                    )
                } else {
                    _hiitSecondsLeft.value = left
                }
                pushTimerHud(
                    title = "HIIT Runde ${_hiitRound.value}",
                    phase = if (_hiitIsRest.value) "HVIL" else "KJØR!",
                    secs = _hiitSecondsLeft.value,
                    total = if (_hiitIsRest.value) 10 else 20
                )
            }
        }
    }

    fun resetHiit() {
        hiitJob?.cancel()
        _hiitRunning.value = false
        _hiitIsRest.value = false
        _hiitRound.value = 1
        _hiitSecondsLeft.value = 20
        pushTimerHud("HIIT Runde 1", "KJØR!", 20, 20)
    }

    // --- AI Riddles / Stories ---
    fun generateRiddleOrStory(prompt: String) {
        scope.launch {
            _riddleLoading.value = true
            when (val res = aiRepository.sendMessage(emptyList(), prompt, getAiConfig())) {
                is AiResult.Success -> {
                    _riddleText.value = res.text
                    onPushHud(HudContentMode.MINI_APPS, "Claude Gåte / Historie", res.text)
                    bleHub.sendHudTextToG1(res.text)
                    if (getAiConfig().ttsEnabled) {
                        voiceEngine.speak(res.text, getAiConfig().speechLocaleTag)
                    }
                }
                is AiResult.Error -> {
                    _riddleText.value = res.message
                }
            }
            _riddleLoading.value = false
        }
    }

    private fun pushTimerHud(title: String, phase: String, secs: Int, total: Int) {
        val formatted = String.format("%02d:%02d", secs / 60, secs % 60)
        onPushHud(HudContentMode.MINI_APPS, title, "$phase • $formatted")
        if (getHudSettings().useG1BmpGraphics) {
            val progress = 1f - (secs.toFloat() / total.coerceAtLeast(1).toFloat())
            val bmp = EvenG1Graphics.renderTimerHudBmp(title, formatted, phase, progress)
            bleHub.sendHudBmpToG1(EvenG1Graphics.encodeTo1BitBmp(bmp, getHudSettings().invertG1Bmp))
        } else {
            bleHub.sendHudTextToG1("$title\n$phase: $formatted")
        }
    }

    private fun weatherCodeNorwegian(code: Int): String = when (code) {
        0 -> "Klarvær"
        1, 2 -> "Lettskyet"
        3 -> "Overskyet"
        45, 48 -> "Tåke"
        in 51..67 -> "Regn"
        in 71..77 -> "Snø"
        in 80..82 -> "Regnbyger"
        in 95..99 -> "Tordenvær"
        else -> "Skiftende"
    }

    fun release() {
        runnerJob?.cancel()
        pomodoroJob?.cancel()
        hiitJob?.cancel()
    }
}
