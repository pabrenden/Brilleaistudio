package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.HudFilterMode
import com.example.data.HudSettings
import com.example.data.TeleprompterScript
import com.example.hardware.EvenG1Graphics
import com.example.hardware.G1ConnectionStatus
import com.example.hardware.HudProjectionPayload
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
fun GlassesHudScreen(
    hudPayload: HudProjectionPayload,
    hudSettings: HudSettings,
    pinnedNote: String,
    g1Status: G1ConnectionStatus,
    onUpdatePinnedNote: (String) -> Unit,
    onUpdateSettings: (HudSettings) -> Unit,
    onClearG1: () -> Unit,
    onSetG1Brightness: (Int) -> Unit,
    onSetG1SilentMode: (Boolean) -> Unit,
    onSetG1HeadUp: (Boolean, Int) -> Unit,
    onRefreshG1Battery: () -> Unit,
    modifier: Modifier = Modifier
) {
    var noteInput by remember(pinnedNote) { mutableStateOf(pinnedNote) }
    val hudTint = when (hudSettings.filterMode) {
        HudFilterMode.STANDARD -> Color(0xFFEAF3FF)
        HudFilterMode.HUD_CYAN -> CyanHud
        HudFilterMode.HUD_EMERALD -> EmeraldHud
        HudFilterMode.HUD_AMBER -> AmberHud
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Large Simulated Optical Waveguide Lens View
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF020408),
            border = BorderStroke(1.5.dp, hudTint.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(hudTint.copy(alpha = 0.14f), Color(0xFF020408))
                        )
                    )
                    .padding(18.dp)
                    .graphicsLayer {
                        scaleX = if (hudSettings.mirrored) -1f else 1f
                        alpha = hudSettings.brightness.coerceIn(0.3f, 1f)
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (g1Status.anyGlassesConnected) "EVEN G1 L+R AKTIV" else "OPTISK BRILLE-SPEIL",
                            style = HudMonoStyle,
                            color = hudTint
                        )
                        Text(
                            text = hudPayload.clockText.ifBlank { "08:22" },
                            style = HudMonoStyle,
                            color = hudTint
                        )
                    }

                    Column {
                        Text(
                            text = hudPayload.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = (20 * hudSettings.textScale).coerceIn(14f, 28f).sp
                            ),
                            color = hudTint
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hudPayload.bodyText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (15 * hudSettings.textScale).coerceIn(12f, 24f).sp
                            ),
                            color = hudTint.copy(alpha = 0.92f),
                            maxLines = 5
                        )
                    }

                    Text(
                        text = hudPayload.statusBadge,
                        style = HudMonoStyle,
                        color = hudTint.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // Exact Even G1 576x136 Waveguide Preview (Black transparent lens + green graphics)
        val g1HudBmp = remember(hudPayload) {
            EvenG1Graphics.renderHudCardBmp(
                tag = hudPayload.mode.label,
                clockText = hudPayload.clockText,
                title = hudPayload.title,
                body = hudPayload.bodyText
            ).asImageBitmap()
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF020604),
            border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("EVEN G1 BØLGELEDER-FORHÅNDSVISNING (576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(
                    bitmap = g1HudBmp,
                    contentDescription = "Even G1 optisk grafikkforhåndsvisning",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        // Quick Pin Note to Glasses
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fest tekst / notat rett i brillene", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = { Text("Skriv tekst som vises i brillene…") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanHud,
                        unfocusedBorderColor = HudBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onUpdatePinnedNote(noteInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send til Briller")
                    }
                    OutlinedButton(onClick = onClearG1) {
                        Icon(Icons.Default.ClearAll, contentDescription = null, tint = SlateMuted)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tøm G1")
                    }
                }
            }
        }

        // Optical HUD Calibration
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Optisk kalibrering", style = MaterialTheme.typography.titleMedium)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(HudFilterMode.entries) { mode ->
                        FilterChip(
                            selected = hudSettings.filterMode == mode,
                            onClick = { onUpdateSettings(hudSettings.copy(filterMode = mode)) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanHud.copy(alpha = 0.22f),
                                selectedLabelColor = CyanHud
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Flip, contentDescription = null, tint = CyanHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Speilvend horisontalt (Prisme-HUD)")
                    }
                    Switch(
                        checked = hudSettings.mirrored,
                        onCheckedChange = { onUpdateSettings(hudSettings.copy(mirrored = it)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sort glass / grønn grafikk (G1)", style = MaterialTheme.typography.bodyMedium)
                        Text("Inverterer BMP-polaritet for Even G1", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = hudSettings.invertG1Bmp,
                        onCheckedChange = { onUpdateSettings(hudSettings.copy(invertG1Bmp = it)) }
                    )
                }

                Text("Tekststørrelse (${(hudSettings.textScale * 100).toInt()}%)", style = HudMonoStyle, color = SlateMuted)
                Slider(
                    value = hudSettings.textScale,
                    onValueChange = { onUpdateSettings(hudSettings.copy(textScale = it)) },
                    valueRange = 0.8f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = CyanHud, activeTrackColor = CyanHud)
                )

                Text("Telefon-HUD lysstyrke (${(hudSettings.brightness * 100).toInt()}%)", style = HudMonoStyle, color = SlateMuted)
                Slider(
                    value = hudSettings.brightness,
                    onValueChange = { onUpdateSettings(hudSettings.copy(brightness = it)) },
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = EmeraldHud, activeTrackColor = EmeraldHud)
                )
            }
        }

        // Feature #8: Real Even G1 Hardware Controls (0x01, 0x03, 0x0B, 0x2C)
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
                    Text("Even G1 Maskinvarekontroll (BLE)", style = MaterialTheme.typography.titleMedium, color = EmeraldHud)
                    OutlinedButton(onClick = onRefreshG1Battery) {
                        Text("Batteri 0x2C", style = HudMonoStyle)
                    }
                }

                val lBat = g1Status.leftBatteryPct?.let { "$it%" } ?: "--%"
                val rBat = g1Status.rightBatteryPct?.let { "$it%" } ?: "--%"
                Text(
                    "Batteri Venstre: $lBat  •  Høyre: $rBat  •  ${if (g1Status.anyGlassesConnected) "Tilkoblet" else "Demo/Frakoblet"}",
                    style = HudMonoStyle,
                    color = CyanHud
                )

                Text(
                    "G1 LED-lysstyrke (0x01): ${g1Status.g1BrightnessLevel}/42",
                    style = HudMonoStyle,
                    color = SlateMuted
                )
                Slider(
                    value = g1Status.g1BrightnessLevel.toFloat(),
                    onValueChange = { onSetG1Brightness(it.toInt()) },
                    valueRange = 0f..42f,
                    colors = SliderDefaults.colors(thumbColor = EmeraldHud, activeTrackColor = EmeraldHud)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Stillemodus / Ikke forstyrr (0x03)", style = MaterialTheme.typography.bodyMedium)
                        Text("Demper brillevarsler på Even G1", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = g1Status.silentMode,
                        onCheckedChange = onSetG1SilentMode
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Head-Up Tilt-aktivering (0x0B)", style = MaterialTheme.typography.bodyMedium)
                        Text("Vinkel: ${g1Status.headUpAngleDeg}° opp for dashbord", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = g1Status.headUpEnabled,
                        onCheckedChange = { onSetG1HeadUp(it, g1Status.headUpAngleDeg) }
                    )
                }
                Slider(
                    value = g1Status.headUpAngleDeg.toFloat(),
                    onValueChange = { onSetG1HeadUp(g1Status.headUpEnabled, it.toInt()) },
                    valueRange = 10f..45f,
                    colors = SliderDefaults.colors(thumbColor = CyanHud, activeTrackColor = CyanHud)
                )
            }
        }
    }
}

@Composable
fun TeleprompterScreen(
    scripts: List<TeleprompterScript>,
    selectedIndex: Int,
    chunkIndex: Int,
    isPlaying: Boolean,
    hudPayload: HudProjectionPayload,
    onSelectScript: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onStep: (Int) -> Unit,
    onSaveScript: (title: String, content: String, wpm: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Velg talekort / manus", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { showNewDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nytt manus")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(scripts) { idx, script ->
                FilterChip(
                    selected = idx == selectedIndex,
                    onClick = { onSelectScript(idx) },
                    label = { Text(script.title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberHud.copy(alpha = 0.22f),
                        selectedLabelColor = AmberHud
                    )
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF03060A),
            border = BorderStroke(1.5.dp, if (isPlaying) EmeraldHud else AmberHud.copy(alpha = 0.7f)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${hudPayload.title} • ${if (isPlaying) "SPILLER AV" else "PAUSET"}",
                    style = HudMonoStyle,
                    color = if (isPlaying) EmeraldHud else AmberHud
                )
                Text(
                    text = hudPayload.bodyText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = EmeraldHud
                )
                Text(
                    text = "Flic 1x: Neste avsnitt • 2x: Spill/Pause",
                    style = HudMonoStyle,
                    color = SlateMuted
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onStep(-1) },
                modifier = Modifier
                    .size(52.dp)
                    .background(ObsidianCard, RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Forrige", tint = CyanHud)
            }

            Button(
                onClick = onTogglePlay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) AmberHud else EmeraldHud,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("teleprompter_play_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isPlaying) "Pause Teleprompter" else "Start Teleprompter")
            }

            IconButton(
                onClick = { onStep(1) },
                modifier = Modifier
                    .size(52.dp)
                    .background(ObsidianCard, RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Neste", tint = CyanHud)
            }
        }
    }

    if (showNewDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var wpm by remember { mutableIntStateOf(110) }

        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Nytt Teleprompter-manus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Tittel") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Tekst til brillene") },
                        minLines = 4
                    )
                    Text("Hastighet: $wpm ord/min", style = HudMonoStyle)
                    Slider(
                        value = wpm.toFloat(),
                        onValueChange = { wpm = it.toInt() },
                        valueRange = 60f..200f
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveScript(title, body, wpm)
                    showNewDialog = false
                }) {
                    Text("Lagre", color = CyanHud)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) {
                    Text("Avbryt")
                }
            }
        )
    }
}

@Composable
fun LiveCaptionsScreen(
    isActive: Boolean,
    partialText: String,
    history: List<String>,
    onToggleCaptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleCaptions()
    }

    fun toggleWithPerm() {
        val ok = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (ok) onToggleCaptions() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF03060A),
            border = BorderStroke(1.5.dp, if (isActive) EmeraldHud else HudBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.ClosedCaption,
                        contentDescription = null,
                        tint = if (isActive) EmeraldHud else CyanHud
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isActive) "DIREKTETEKSTING AKTIV → BRILLER" else "DIREKTETEKSTING KLAR",
                        style = HudMonoStyle,
                        color = if (isActive) EmeraldHud else CyanHud
                    )
                }

                Text(
                    text = partialText.ifBlank {
                        history.lastOrNull() ?: "Trykk Start for å tekste samtaler rett i smartbrillene."
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = EmeraldHud,
                    maxLines = 3
                )
            }
        }

        Button(
            onClick = { toggleWithPerm() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isActive) AmberHud else EmeraldHud,
                contentColor = ObsidianBg
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("captions_toggle_button")
        ) {
            Icon(Icons.Default.Visibility, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isActive) "Stopp Live Teksting" else "Start Live Teksting i Briller")
        }

        Text("SISTE SETNINGER", style = HudMonoStyle, color = SlateMuted)

        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(history.reversed()) { line ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}
