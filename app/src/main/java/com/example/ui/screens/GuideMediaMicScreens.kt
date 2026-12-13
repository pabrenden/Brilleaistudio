package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.G1ChecklistItem
import com.example.data.SmartHomeConfig
import com.example.data.SmartHomeScene
import com.example.data.StepGuide
import com.example.hardware.EvenG1Graphics
import com.example.hardware.G1ConnectionStatus
import com.example.hardware.MediaStateSnapshot
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SlateMuted

@Composable
fun StepGuideScreen(
    guide: StepGuide,
    currentStepIndex: Int,
    timerSecondsLeft: Int,
    isLoading: Boolean,
    onGenerateGuide: (String) -> Unit,
    onStepDelta: (Int) -> Unit,
    onStartStepTimerOrRead: () -> Unit,
    modifier: Modifier = Modifier
) {
    var taskInput by remember { mutableStateOf("") }
    val presets = listOf(
        "Lage ekte pasta karbonara",
        "Bytte dekk på bil",
        "Skifte bremseklosser på sykkel",
        "Lufte radiator hjemme"
    )
    val currentStep = guide.steps.getOrNull(currentStepIndex)
    val g1Bmp = remember(guide, currentStepIndex, timerSecondsLeft) {
        EvenG1Graphics.renderStepGuideBmp(
            guideTitle = guide.title,
            stepIndex = currentStepIndex,
            totalSteps = guide.steps.size.coerceAtLeast(1),
            stepText = currentStep?.text ?: "Velg eller skriv en oppgave nedenfor",
            timerSecondsLeft = timerSecondsLeft
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF020604),
            border = BorderStroke(1.5.dp, EmeraldHud.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("EVEN G1 STEG-FOR-STEG HUD (576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(
                    bitmap = g1Bmp,
                    contentDescription = "Even G1 steg-guide grafikk",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        OutlinedTextField(
            value = taskInput,
            onValueChange = { taskInput = it },
            placeholder = { Text("Hva skal du lage eller reparere?", color = SlateMuted) },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanHud, unfocusedBorderColor = HudBorder),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (taskInput.isNotBlank()) onGenerateGuide(taskInput)
            },
            enabled = !isLoading && taskInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("stepguide_generate_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lager steg-guide…")
            } else {
                Text("Lag Steg-Guide med AI")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { p ->
                FilterChip(
                    selected = guide.title == p,
                    onClick = {
                        taskInput = p
                        onGenerateGuide(p)
                    },
                    label = { Text(p) }
                )
            }
        }

        if (guide.steps.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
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
                        Text(
                            "STEG ${currentStepIndex + 1} AV ${guide.steps.size}",
                            style = HudMonoStyle,
                            color = CyanHud
                        )
                        if (timerSecondsLeft > 0) {
                            Text(
                                String.format("%02d:%02d", timerSecondsLeft / 60, timerSecondsLeft % 60),
                                style = HudMonoStyle,
                                color = AmberHud,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(currentStep?.text.orEmpty(), style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onStepDelta(-1) }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Forrige")
                        }
                        Button(
                            onClick = onStartStepTimerOrRead,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if ((currentStep?.timerSeconds ?: 0) > 0) "Start Timer (${currentStep?.timerSeconds}s)"
                                else "Les steg høyt"
                            )
                        }
                        OutlinedButton(onClick = { onStepDelta(1) }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Neste")
                        }
                    }
                }
            }

            guide.steps.forEachIndexed { idx, s ->
                val active = idx == currentStepIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) ObsidianElevated else ObsidianCard,
                    border = BorderStroke(1.dp, if (active) EmeraldHud else HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${s.index}. ${s.text}" + if (s.timerSeconds > 0) " (${s.timerSeconds}s)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (active) EmeraldHud else SlateMuted,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MediaSmartHomeScreen(
    mediaState: MediaStateSnapshot,
    smartHomeConfig: SmartHomeConfig,
    selectedSceneIndex: Int,
    onMediaKey: (Int, String) -> Unit,
    onAdjustVolume: (Int) -> Unit,
    onSelectScene: (Int) -> Unit,
    onTriggerScene: (SmartHomeScene) -> Unit,
    onSaveSmartHomeConfig: (SmartHomeConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var haUrl by remember(smartHomeConfig.haBaseUrl) { mutableStateOf(smartHomeConfig.haBaseUrl) }
    var haToken by remember(smartHomeConfig.haToken) { mutableStateOf(smartHomeConfig.haToken) }
    var showAddScene by remember { mutableStateOf(false) }

    val selectedScene = smartHomeConfig.scenes.getOrNull(selectedSceneIndex)
    val g1Bmp = remember(mediaState, selectedScene) {
        EvenG1Graphics.renderMediaHomeBmp(
            isPlaying = mediaState.isMusicActive,
            volumePct = mediaState.volumePercent,
            sceneName = selectedScene?.name ?: "Ingen scene",
            statusText = mediaState.activeHomeStatus
        ).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF020604),
                border = BorderStroke(1.5.dp, CyanHud.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EVEN G1 MEDIA & SMART-HJEM HUD", style = HudMonoStyle, color = CyanHud)
                    Image(
                        bitmap = g1Bmp,
                        contentDescription = "Even G1 media og smart-hjem grafikk",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        // Real Android Media Controls (Spotify, Tidal, YouTube Music, etc.)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Media / Spotify-kontroll", style = MaterialTheme.typography.titleMedium)
                        Text("Volum ${mediaState.volumePercent}%", style = HudMonoStyle, color = EmeraldHud)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onAdjustVolume(-1) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Volum ned")
                        }
                        OutlinedButton(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Forrige spor") },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Forrige")
                        }
                        Button(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play/Pause") },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("media_play_pause_button")
                        ) {
                            Icon(
                                if (mediaState.isMusicActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause"
                            )
                        }
                        OutlinedButton(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Neste spor") },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Neste")
                        }
                        OutlinedButton(
                            onClick = { onAdjustVolume(1) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volum opp")
                        }
                    }
                }
            }
        }

        // Smart Home Scenes
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SMART-HJEM SCENER", style = HudMonoStyle, color = CyanHud)
                OutlinedButton(onClick = { showAddScene = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ny scene")
                }
            }
        }

        itemsIndexed(smartHomeConfig.scenes) { idx, scene ->
            val selected = idx == selectedSceneIndex
            Surface(
                onClick = {
                    onSelectScene(idx)
                    onTriggerScene(scene)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) ObsidianElevated else ObsidianCard,
                border = BorderStroke(1.dp, if (selected) EmeraldHud else HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = if (selected) EmeraldHud else CyanHud)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(scene.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (scene.webhookUrl.isNotBlank()) scene.webhookUrl
                            else "${scene.domain}.${scene.service} → ${scene.entityId}",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                    Text("KJØR", style = HudMonoStyle, color = EmeraldHud)
                }
            }
        }

        // Home Assistant Config Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Home Assistant-tilkobling", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = haUrl,
                        onValueChange = { haUrl = it },
                        label = { Text("HA URL (f.eks. http://homeassistant.local:8123)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = haToken,
                        onValueChange = { haToken = it },
                        label = { Text("Long-Lived Access Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveSmartHomeConfig(smartHomeConfig.copy(haBaseUrl = haUrl.trim(), haToken = haToken.trim()))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lagre Smart-Hjem oppsett")
                    }
                }
            }
        }
    }

    if (showAddScene) {
        var name by remember { mutableStateOf("") }
        var entityId by remember { mutableStateOf("light.stue") }
        var webhook by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddScene = false },
            title = { Text("Legg til Smart-Hjem handling") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Navn (f.eks. Kjøkkenlys)") }, singleLine = true)
                    OutlinedTextField(value = entityId, onValueChange = { entityId = it }, label = { Text("HA Entity ID (eller la stå tom ved webhook)") }, singleLine = true)
                    OutlinedTextField(value = webhook, onValueChange = { webhook = it }, label = { Text("Valgfri Webhook URL") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        val domain = entityId.substringBefore('.', "light").ifBlank { "light" }
                        val service = if (domain == "scene" || domain == "script") "turn_on" else "toggle"
                        val newScene = SmartHomeScene(
                            id = "sc_${System.currentTimeMillis()}",
                            name = name.trim(),
                            domain = domain,
                            service = service,
                            entityId = entityId.trim(),
                            webhookUrl = webhook.trim()
                        )
                        onSaveSmartHomeConfig(smartHomeConfig.copy(scenes = smartHomeConfig.scenes + newScene))
                        showAddScene = false
                    }
                }) { Text("Legg til", color = EmeraldHud) }
            },
            dismissButton = { TextButton(onClick = { showAddScene = false }) { Text("Avbryt") } }
        )
    }
}

@Composable
fun G1MicChecklistScreen(
    g1Status: G1ConnectionStatus,
    isListeningVoice: Boolean,
    isGeneratingChecklist: Boolean,
    partialVoice: String,
    checklist: List<G1ChecklistItem>,
    onToggleG1BleMic: (Boolean) -> Unit,
    onVoiceNoteToChecklist: () -> Unit,
    onManualNoteToChecklist: (String) -> Unit,
    onToggleItemDone: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasMicPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPerm = granted
        if (granted) onVoiceNoteToChecklist()
    }
    var noteText by remember { mutableStateOf("") }

    val summaryBody = checklist.take(3).joinToString(" • ") {
        (if (it.done) "[✓] " else "[ ] ") + it.text
    }.ifBlank { "Si eller skriv inn huskeliste for brillene" }
    val g1Bmp = remember(checklist) {
        EvenG1Graphics.renderHudCardBmp("G1 SJEKKLISTE", "", "Mine oppgaver", summaryBody).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF020604),
                border = BorderStroke(1.5.dp, EmeraldHud.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EVEN G1 SJEKKLISTE-HUD", style = HudMonoStyle, color = EmeraldHud)
                    Image(
                        bitmap = g1Bmp,
                        contentDescription = "Even G1 sjekkliste grafikk",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        // Real G1 BLE 0x0E Hardware Microphone Stream Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CyanHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Even G1 Maskinvare-Mikrofon (0x0E / LC3)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Status: ${if (g1Status.g1MicActive) "STRØMMER" else "AV"} • Pakker (0xF1): ${g1Status.g1MicPackets} (${g1Status.g1MicBytes} B)",
                        style = HudMonoStyle,
                        color = if (g1Status.g1MicActive) EmeraldHud else SlateMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onToggleG1BleMic(!g1Status.g1MicActive) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(if (g1Status.g1MicActive) "Stopp G1-Mic (0x0E)" else "Aktiver G1-Mic (0x0E)")
                        }
                        Button(
                            onClick = {
                                if (hasMicPerm) onVoiceNoteToChecklist()
                                else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListeningVoice) AmberHud else EmeraldHud,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("g1_mic_dictate_button")
                        ) {
                            Icon(if (isListeningVoice) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isListeningVoice) "Stopp" else "Snakk → Sjekkliste")
                        }
                    }
                    if (partialVoice.isNotBlank()) {
                        Text(partialVoice, style = MaterialTheme.typography.bodyMedium, color = CyanHud)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = { Text("Skriv talenotat og lag AI-sjekkliste…", color = SlateMuted) },
                trailingIcon = {
                    if (isGeneratingChecklist) {
                        CircularProgressIndicator(color = CyanHud, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        IconButton(onClick = {
                            if (noteText.isNotBlank()) {
                                onManualNoteToChecklist(noteText)
                                noteText = ""
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Lag sjekkliste", tint = EmeraldHud)
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (checklist.any { it.done }) {
            item {
                OutlinedButton(onClick = onClearCompleted, modifier = Modifier.fillMaxWidth()) {
                    Text("Fjern fullførte punkter")
                }
            }
        }

        items(checklist, key = { it.id }) { item ->
            Surface(
                onClick = { onToggleItemDone(item.id) },
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, if (item.done) EmeraldHud.copy(alpha = 0.5f) else HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (item.done) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (item.done) EmeraldHud else CyanHud
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (item.done) SlateMuted else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDeleteItem(item.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Slett", tint = SlateMuted)
                    }
                }
            }
        }
    }
}
