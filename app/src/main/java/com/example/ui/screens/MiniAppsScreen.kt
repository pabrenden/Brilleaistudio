package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FlashcardItem
import com.example.data.G1MiniApp
import com.example.data.LiveTickerSnapshot
import com.example.hardware.ChessGameState
import com.example.hardware.EvenG1Graphics
import com.example.hardware.EvenG1MoreGraphics
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateMuted

@Composable
fun MiniAppsScreen(
    activeApp: G1MiniApp,
    runnerPlayerY: Float,
    runnerObstacleX: Float,
    runnerScore: Int,
    runnerGameOver: Boolean,
    runnerRunning: Boolean,
    pomodoroSecondsLeft: Int,
    pomodoroIsBreak: Boolean,
    pomodoroRunning: Boolean,
    flashcards: List<FlashcardItem>,
    flashcardIndex: Int,
    flashcardRevealed: Boolean,
    ticker: LiveTickerSnapshot,
    hiitSecondsLeft: Int,
    hiitIsRest: Boolean,
    hiitRound: Int,
    hiitRunning: Boolean,
    riddleText: String,
    riddleLoading: Boolean,
    chessState: ChessGameState,
    chessSelectedSquare: Pair<Int, Int>?,
    flappyBirdY: Float,
    flappyPipeX: Float,
    flappyGapY: Float,
    flappyScore: Int,
    flappyGameOver: Boolean,
    flappyRunning: Boolean,
    fastBleGameMode: Boolean,
    onToggleFastBleGameMode: () -> Unit,
    onSelectApp: (G1MiniApp) -> Unit,
    onRunnerJumpOrRestart: () -> Unit,
    onRunnerTogglePause: () -> Unit,
    onPomodoroToggle: () -> Unit,
    onPomodoroResetSwitch: () -> Unit,
    onFlashcardFlip: () -> Unit,
    onFlashcardNext: () -> Unit,
    onRefreshTicker: () -> Unit,
    onHiitToggle: () -> Unit,
    onHiitReset: () -> Unit,
    onGenerateRiddle: (String) -> Unit,
    onChessTapSquare: (Int, Int) -> Unit,
    onChessMoveText: (String) -> Unit,
    onChessSpeakMove: () -> Unit,
    onChessReset: () -> Unit,
    onFlappyFlapOrRestart: () -> Unit,
    onFlappyTogglePause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("G1 & G2-tilpassede Brille-Apper", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                Text(
                    "Velg en app nedenfor. Alt speiles til Even G1 og styres med Flic 1x / 2x.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Lynrask 0x4E spillmodus (anbefalt)", style = MaterialTheme.typography.bodyMedium, color = EmeraldHud)
                        Text(
                            if (fastBleGameMode) "1 BLE-pakke/frame (~20ms) for flytende FPS"
                            else "53 BLE-pakker/frame (tung BMP-grafikk)",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                    Switch(checked = fastBleGameMode, onCheckedChange = { onToggleFastBleGameMode() })
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(G1MiniApp.entries) { app ->
                val icon = when (app) {
                    G1MiniApp.FLIC_RUNNER -> Icons.Default.SportsEsports
                    G1MiniApp.POMODORO_FOCUS -> Icons.Default.Timer
                    G1MiniApp.LANGUAGE_FLASHCARDS -> Icons.Default.School
                    G1MiniApp.WEATHER_CRYPTO_TICKER -> Icons.Default.WbSunny
                    G1MiniApp.HIIT_INTERVAL -> Icons.Default.FitnessCenter
                    G1MiniApp.AI_RIDDLE_STORY -> Icons.Default.AutoAwesome
                    G1MiniApp.CHESS_AI -> Icons.Default.SportsEsports
                    G1MiniApp.FLAPPY_G1 -> Icons.Default.SportsEsports
                }
                FilterChip(
                    selected = activeApp == app,
                    onClick = { onSelectApp(app) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${app.title} [${app.originBadge}]") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldHud.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldHud
                    ),
                    modifier = Modifier.testTag("miniapp_chip_${app.name}")
                )
            }
        }

        when (activeApp) {
            G1MiniApp.FLIC_RUNNER -> FlicRunnerCard(
                playerY = runnerPlayerY,
                obstacleX = runnerObstacleX,
                score = runnerScore,
                gameOver = runnerGameOver,
                running = runnerRunning,
                onJumpOrRestart = onRunnerJumpOrRestart,
                onTogglePause = onRunnerTogglePause
            )

            G1MiniApp.POMODORO_FOCUS -> TimerMiniAppCard(
                title = "Pomodoro Fokus (G2 → G1)",
                phaseLabel = if (pomodoroIsBreak) "PAUSE-ØKT (5 min)" else "FOKUS-ØKT (25 min)",
                secondsLeft = pomodoroSecondsLeft,
                totalSeconds = if (pomodoroIsBreak) 300 else 1500,
                running = pomodoroRunning,
                hint = "Flic 1x: Start/Pause • 2x: Bytt Fokus/Pause",
                onToggle = onPomodoroToggle,
                onSecondary = onPomodoroResetSwitch
            )

            G1MiniApp.LANGUAGE_FLASHCARDS -> {
                val card = flashcards.getOrElse(flashcardIndex) {
                    FlashcardItem("Spansk", "Buenos días", "God morgen", "bwe-nos di-as")
                }
                FlashcardsCard(
                    card = card,
                    indexLabel = "${flashcardIndex + 1}/${flashcards.size.coerceAtLeast(1)}",
                    revealed = flashcardRevealed,
                    onFlip = onFlashcardFlip,
                    onNext = onFlashcardNext
                )
            }

            G1MiniApp.WEATHER_CRYPTO_TICKER -> WeatherCryptoCard(
                ticker = ticker,
                onRefresh = onRefreshTicker
            )

            G1MiniApp.HIIT_INTERVAL -> TimerMiniAppCard(
                title = "HIIT Intervall-Trener (Runde $hiitRound)",
                phaseLabel = if (hiitIsRest) "HVIL / PUST UT (10s)" else "FULL INNSATS! (20s)",
                secondsLeft = hiitSecondsLeft,
                totalSeconds = if (hiitIsRest) 10 else 20,
                running = hiitRunning,
                hint = "Flic 1x: Start/Pause • 2x: Nullstill runde",
                onToggle = onHiitToggle,
                onSecondary = onHiitReset
            )

            G1MiniApp.AI_RIDDLE_STORY -> RiddleStoryCard(
                riddleText = riddleText,
                isLoading = riddleLoading,
                onGenerate = onGenerateRiddle
            )

            G1MiniApp.CHESS_AI -> ChessBoardMiniAppCard(
                state = chessState,
                selectedSquare = chessSelectedSquare,
                onTapSquare = onChessTapSquare,
                onSubmitMove = onChessMoveText,
                onSpeakMove = onChessSpeakMove,
                onReset = onChessReset
            )

            G1MiniApp.FLAPPY_G1 -> FlappyG1Card(
                birdY = flappyBirdY,
                pipeX = flappyPipeX,
                gapY = flappyGapY,
                score = flappyScore,
                gameOver = flappyGameOver,
                running = flappyRunning,
                onFlapOrRestart = onFlappyFlapOrRestart,
                onTogglePause = onFlappyTogglePause
            )
        }
    }
}

@Composable
private fun FlicRunnerCard(
    playerY: Float,
    obstacleX: Float,
    score: Int,
    gameOver: Boolean,
    running: Boolean,
    onJumpOrRestart: () -> Unit,
    onTogglePause: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF02050A),
        border = BorderStroke(1.5.dp, if (gameOver) CoralAlert else EmeraldHud),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DirectionsRun, contentDescription = null, tint = EmeraldHud)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("FLIC RUNNER • POENG: $score", style = HudMonoStyle, color = EmeraldHud)
                }
                Text("Flic 1x = Hopp", style = HudMonoStyle, color = CyanHud)
            }

            val runnerBmp = remember(playerY, obstacleX, score, gameOver) {
                EvenG1Graphics.renderRunnerGameBmp(playerY, obstacleX, score, gameOver).asImageBitmap()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF020604))
                    .clickable { onJumpOrRestart() }
            ) {
                Image(
                    bitmap = runnerBmp,
                    contentDescription = "Even G1 Flic Runner spillgrafikk",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onJumpOrRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("runner_jump_button")
                ) {
                    Text(if (gameOver || !running) "Start / Nytt Spill" else "HOPP!")
                }
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Pause")
                }
            }
        }
    }
}

@Composable
private fun TimerMiniAppCard(
    title: String,
    phaseLabel: String,
    secondsLeft: Int,
    totalSeconds: Int,
    running: Boolean,
    hint: String,
    onToggle: () -> Unit,
    onSecondary: () -> Unit
) {
    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val formatted = String.format("%02d:%02d", mins, secs)
    val progress = 1f - (secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1).toFloat())
    val bmp = remember(title, formatted, phaseLabel, (progress * 100).toInt()) {
        EvenG1Graphics.renderTimerHudBmp(title, formatted, phaseLabel, progress).asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(
                bitmap = bmp,
                contentDescription = "G1 timer forhåndsvisning",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Text(hint, style = HudMonoStyle, color = SlateMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onToggle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) AmberHud else EmeraldHud,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (running) "Pause" else "Start")
                }
                OutlinedButton(
                    onClick = onSecondary,
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nullstill / Bytt")
                }
            }
        }
    }
}

@Composable
private fun FlashcardsCard(
    card: FlashcardItem,
    indexLabel: String,
    revealed: Boolean,
    onFlip: () -> Unit,
    onNext: () -> Unit
) {
    val bmp = remember(card, revealed, indexLabel) {
        EvenG1Graphics.renderFlashcardBmp(
            language = card.language,
            frontWord = card.foreignWord,
            backMeaning = card.norwegianMeaning,
            revealed = revealed,
            indexLabel = indexLabel
        ).asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                bitmap = bmp,
                contentDescription = "G1 språkkort forhåndsvisning",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Text("Uttale: ${card.pronunciationHint}", style = HudMonoStyle, color = AmberHud)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onFlip,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(if (revealed) "Skjul svar" else "Snu kort (Flic 1x)")
                }
                OutlinedButton(
                    onClick = onNext,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Neste glose (Flic 2x)")
                }
            }
        }
    }
}

@Composable
private fun WeatherCryptoCard(
    ticker: LiveTickerSnapshot,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sanntids Vær & Marked (G2 → G1)", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                if (ticker.updatedAt.isNotBlank()) {
                    Text(ticker.updatedAt, style = HudMonoStyle, color = SlateMuted)
                }
            }

            ticker.error?.let {
                Text(it, color = CoralAlert, style = MaterialTheme.typography.bodyMedium)
            }

            val weatherBmp = remember(ticker) {
                EvenG1Graphics.renderWeatherCryptoBmp(
                    locationLabel = ticker.locationLabel,
                    tempCelsius = ticker.tempCelsius,
                    windKmh = ticker.windKmh,
                    weatherDesc = ticker.weatherDesc,
                    btcNok = ticker.btcNok,
                    ethNok = ticker.ethNok,
                    updatedAt = ticker.updatedAt
                ).asImageBitmap()
            }
            Image(
                bitmap = weatherBmp,
                contentDescription = "Even G1 vær og krypto grafikk",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF04080F),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("VÆR • ${ticker.locationLabel}", style = HudMonoStyle, color = AmberHud)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(ticker.tempCelsius, style = MaterialTheme.typography.headlineMedium, color = EmeraldHud)
                        Text("${ticker.weatherDesc} • Vind ${ticker.windKmh}", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF04080F),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("KRYPTO (NOK)", style = HudMonoStyle, color = CyanHud)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("BTC: ${ticker.btcNok}", style = MaterialTheme.typography.titleMedium, color = EmeraldHud, fontWeight = FontWeight.Bold)
                        Text("ETH: ${ticker.ethNok}", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                    }
                }
            }

            Button(
                onClick = onRefresh,
                enabled = !ticker.isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (ticker.isLoading) {
                    CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Hent Live Data & Send til Briller (Flic 1x)")
            }
        }
    }
}

@Composable
private fun RiddleStoryCard(
    riddleText: String,
    isLoading: Boolean,
    onGenerate: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, AmberHud.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Claude Gåter, Trivia & Barnehistorier", style = MaterialTheme.typography.titleMedium, color = AmberHud)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF03060A),
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = riddleText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = EmeraldHud,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onGenerate("Lag en morsom gåte for barn og voksne, med svaret i parentes til slutt.") },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Ny Gåte")
                }
                Button(
                    onClick = { onGenerate("Fortell en kort, magisk eventyr-historie på maks 4 setninger for en liten gutt.") },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Ny Historie")
                }
            }
        }
    }
}

@Composable
private fun ChessBoardMiniAppCard(
    state: ChessGameState,
    selectedSquare: Pair<Int, Int>?,
    onTapSquare: (Int, Int) -> Unit,
    onSubmitMove: (String) -> Unit,
    onSpeakMove: () -> Unit,
    onReset: () -> Unit
) {
    var moveInput by remember { mutableStateOf("") }
    val chessBmp = remember(state.board, state.lastMoveText, state.statusText) {
        EvenG1MoreGraphics.renderChessBmp(state.board, state.lastMoveText, state.statusText).asImageBitmap()
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Brille-Sjakk mot AI (G2 → G1)", style = MaterialTheme.typography.titleMedium, color = CyanHud)
            Image(
                bitmap = chessBmp,
                contentDescription = "G1 sjakkbrett grafikk",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            // Interactive 8x8 phone board
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF04090E))
                    .padding(4.dp)
            ) {
                for (r in 0..7) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (c in 0..7) {
                            val ch = state.board.getOrNull(r)?.getOrNull(c) ?: '.'
                            val isSel = selectedSquare == (r to c)
                            val dark = (r + c) % 2 == 1
                            val bg = when {
                                isSel -> CyanHud.copy(alpha = 0.45f)
                                dark -> Color(0xFF0E1B24)
                                else -> Color(0xFF182936)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .background(bg)
                                    .clickable { onTapSquare(r, c) }
                            ) {
                                if (ch != '.') {
                                    Text(
                                        text = chessUnicode(ch),
                                        color = if (ch.isUpperCase()) EmeraldHud else AmberHud,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = moveInput,
                    onValueChange = { moveInput = it },
                    label = { Text("Trekk (f.eks. e2 e4)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onSubmitMove(moveInput)
                        moveInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Spill")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSpeakMove,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Snakk trekk (Flic 1x)")
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Nytt parti")
                }
            }
        }
    }
}

private fun chessUnicode(ch: Char): String = when (ch) {
    'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
    'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
    else -> ""
}

@Composable
private fun FlappyG1Card(
    birdY: Float,
    pipeX: Float,
    gapY: Float,
    score: Int,
    gameOver: Boolean,
    running: Boolean,
    onFlapOrRestart: () -> Unit,
    onTogglePause: () -> Unit
) {
    val bmp = remember(birdY, pipeX, gapY, score, gameOver) {
        EvenG1MoreGraphics.renderFlappyG1Bmp(birdY, pipeX, gapY, score, gameOver).asImageBitmap()
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF02050A),
        border = BorderStroke(1.5.dp, if (gameOver) CoralAlert else CyanHud),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("FLAPPY G1 • POENG: $score", style = HudMonoStyle, color = CyanHud)
                Text("Flic 1x = Flapp", style = HudMonoStyle, color = EmeraldHud)
            }
            Image(
                bitmap = bmp,
                contentDescription = "Flappy G1 brillegrafikk",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onFlapOrRestart() }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onFlapOrRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(if (gameOver || !running) "Start Flappy G1" else "FLAPP!")
                }
                OutlinedButton(onClick = onTogglePause, modifier = Modifier.height(50.dp)) {
                    Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Pause")
                }
            }
        }
    }
}

