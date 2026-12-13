package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.SrtCue
import com.example.data.TranslatorLanguage
import com.example.data.TvSubtitleLine
import com.example.data.TvSubtitleMode
import com.example.hardware.EvenG1Graphics
import com.example.hardware.TvSenderBusState
import com.example.hardware.TvSubtitleServerState
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SlateMuted
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun TvSubtitlesScreen(
    mode: TvSubtitleMode,
    serverState: TvSubtitleServerState,
    senderState: TvSenderBusState,
    discoveredPhones: List<String>,
    savedTargetIp: String,
    isRunningOnTv: Boolean,
    isAccessibilityEnabled: Boolean,
    isAudioListening: Boolean,
    audioSourceLang: TranslatorLanguage,
    translateToNorwegian: Boolean,
    partialVoice: String,
    currentMainSubtitle: String,
    currentOriginalSubtitle: String?,
    currentSourceBadge: String,
    history: List<TvSubtitleLine>,
    srtFileName: String,
    srtCues: List<SrtCue>,
    srtPlaying: Boolean,
    srtPositionMs: Long,
    srtCurrentCueIdx: Int,
    onSelectMode: (TvSubtitleMode) -> Unit,
    onToggleWifiServer: () -> Unit,
    onToggleAudioListening: () -> Unit,
    onSelectAudioSourceLang: (TranslatorLanguage) -> Unit,
    onToggleTranslateToNo: (Boolean) -> Unit,
    onLoadSrtContent: (String, String) -> Unit,
    onToggleSrtPlay: () -> Unit,
    onNudgeSrtMs: (Long) -> Unit,
    onStepSrtCue: (Int) -> Unit,
    onSaveTargetIp: (String) -> Unit,
    onToggleSenderActive: (Boolean) -> Unit,
    onSendTestSubtitle: (String) -> Unit,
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
        if (granted) onToggleAudioListening()
    }

    val srtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "undertekst.srt"
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val content = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                    onLoadSrtContent(name, content)
                }
            }
        }
    }

    val displaySubtitle = if (partialVoice.isNotBlank() && isAudioListening) partialVoice else currentMainSubtitle
    val syncLabel = if (mode == TvSubtitleMode.SRT_PLAYER && srtCues.isNotEmpty()) {
        val totalSec = (srtPositionMs / 1000L).coerceAtLeast(0L)
        String.format("%02d:%02d", totalSec / 60L, totalSec % 60L)
    } else ""

    val g1Bmp = remember(currentSourceBadge, displaySubtitle, currentOriginalSubtitle, syncLabel) {
        EvenG1Graphics.renderTvSubtitleBmp(
            sourceBadge = currentSourceBadge,
            subtitleText = displaySubtitle,
            originalText = currentOriginalSubtitle,
            timeOrSync = syncLabel
        ).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Live G1 Cinema Subtitle Preview
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF020604),
                border = BorderStroke(1.5.dp, EmeraldHud.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EVEN G1 KINO-UNDERTEKST (576×136)", style = HudMonoStyle, color = EmeraldHud)
                    Image(
                        bitmap = g1Bmp,
                        contentDescription = "Even G1 TV undertekst grafikk",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        // Mode Switcher
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TvSubtitleMode.entries) { m ->
                    FilterChip(
                        selected = m == mode,
                        onClick = { onSelectMode(m) },
                        label = { Text(m.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanHud.copy(alpha = 0.2f),
                            selectedLabelColor = CyanHud
                        )
                    )
                }
            }
        }

        when (mode) {
            TvSubtitleMode.PHONE_RECEIVER -> {
                // 1. Wi-Fi Receiver for Android TV APK
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, if (serverState.isServerRunning) EmeraldHud else HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Wifi, contentDescription = null, tint = CyanHud)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Wi-Fi Mottaker fra Android TV", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Telefon IP: ${serverState.localIp}:${serverState.port} • Mottatt: ${serverState.receivedCount}",
                                style = HudMonoStyle,
                                color = if (serverState.isServerRunning) EmeraldHud else SlateMuted
                            )
                            Text(
                                text = serverState.lastSenderNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                            Button(
                                onClick = onToggleWifiServer,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (serverState.isServerRunning) AmberHud else CyanHud,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tv_wifi_server_toggle")
                            ) {
                                Text(
                                    if (serverState.isServerRunning) "Stopp TV Wi-Fi Mottaker"
                                    else "Start TV Wi-Fi Mottaker (Port 8765)"
                                )
                            }
                        }
                    }
                }

                // 2. Universal TV Audio -> Subtitles + Translation
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ClosedCaption, contentDescription = null, tint = EmeraldHud)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("TV-Lyd → Live Undertekst (Alle TV-apper)", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Fungerer også på Netflix, Disney+, Viaplay, vanlig TV og PS5 ved å lytte til TV-lyden og tekste rett i brillene.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )

                            Text("TV-SPRÅK", style = HudMonoStyle, color = SlateMuted)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(TranslatorLanguage.entries) { lang ->
                                    FilterChip(
                                        selected = lang == audioSourceLang,
                                        onClick = { onSelectAudioSourceLang(lang) },
                                        label = { Text(lang.label) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Oversett til norsk i brillene (AI)", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = translateToNorwegian, onCheckedChange = onToggleTranslateToNo)
                            }

                            Button(
                                onClick = {
                                    if (hasMicPerm) onToggleAudioListening()
                                    else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAudioListening) AmberHud else EmeraldHud,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("tv_audio_caption_toggle")
                            ) {
                                Icon(if (isAudioListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isAudioListening) "Stopp TV-lyd teksting" else "Start TV-lyd → Brille-tekst (Flic 1x)")
                            }
                        }
                    }
                }
            }

            TvSubtitleMode.SRT_PLAYER -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("SRT / VTT KINO-UNDERTEKST", style = HudMonoStyle, color = CyanHud)
                            Text(
                                text = if (srtFileName.isBlank()) "Ingen undertekstfil valgt ennå. Last inn en .srt eller .vtt fil for 100 % synkronisert filmtekst."
                                else "$srtFileName (${srtCues.size} linjer • Steg ${srtCurrentCueIdx + 1})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (srtFileName.isBlank()) SlateMuted else EmeraldHud
                            )
                            Button(
                                onClick = { srtPicker.launch(arrayOf("*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Velg .SRT / .VTT-fil")
                            }

                            if (srtCues.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onStepSrtCue(-1) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Forrige")
                                    }
                                    Button(
                                        onClick = onToggleSrtPlay,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (srtPlaying) AmberHud else EmeraldHud,
                                            contentColor = ObsidianBg
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(if (srtPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (srtPlaying) "Pause ($syncLabel)" else "Spill ($syncLabel)")
                                    }
                                    OutlinedButton(
                                        onClick = { onStepSrtCue(1) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Neste")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onNudgeSrtMs(-500L) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                    ) { Text("-0.5s sync") }
                                    OutlinedButton(
                                        onClick = { onNudgeSrtMs(500L) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                    ) { Text("+0.5s sync (Flic 2x)") }
                                }
                            }
                        }
                    }
                }
            }

            TvSubtitleMode.ANDROID_TV_SENDER -> {
                item {
                    var ipInput by remember(savedTargetIp, senderState.targetBaseUrl) {
                        mutableStateOf(
                            savedTargetIp.ifBlank {
                                senderState.targetBaseUrl.removePrefix("http://").substringBefore(':')
                            }
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LiveTv, contentDescription = null, tint = EmeraldHud)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isRunningOnTv) "Android TV Oppdaget!" else "Android TV-Sender (Installer samme APK på TV)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldHud
                                )
                            }
                            Text(
                                text = "1) Installer samme LensLink-APK på din Android TV.\n" +
                                    "2) Velg telefonens IP nedenfor (auto-oppdages over Wi-Fi).\n" +
                                    "3) Slå på «LensLink TV-Undertekst» under TV-ens Tilgjengelighet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )

                            if (discoveredPhones.isNotEmpty()) {
                                Text("FUNNET TELEFON PÅ WI-FI:", style = HudMonoStyle, color = CyanHud)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(discoveredPhones) { endpoint ->
                                        FilterChip(
                                            selected = ipInput == endpoint.substringBefore(':'),
                                            onClick = {
                                                ipInput = endpoint
                                                onSaveTargetIp(endpoint)
                                            },
                                            label = { Text(endpoint) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = ipInput,
                                onValueChange = { ipInput = it },
                                label = { Text("Telefonens Wi-Fi IP (f.eks. 192.168.1.42)") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanHud, unfocusedBorderColor = HudBorder),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onSaveTargetIp(ipInput) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) { Text("Koble til Telefon") }

                                OutlinedButton(
                                    onClick = { onSendTestSubtitle(ipInput) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) { Text("Send Test-Tekst") }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianCard,
                                border = BorderStroke(1.dp, if (isAccessibilityEnabled) EmeraldHud else AmberHud),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (isAccessibilityEnabled) "TV Tilgjengelighetstjeneste: AKTIV ✓"
                                        else "TV Tilgjengelighetstjeneste: AV (kreves for å lese YouTube/Plex/Kodi)",
                                        style = HudMonoStyle,
                                        color = if (isAccessibilityEnabled) EmeraldHud else AmberHud
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Åpne Android TV Tilgjengelighet")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Send TV-undertekst til briller nå", style = MaterialTheme.typography.titleSmall)
                                Switch(
                                    checked = senderState.senderActive,
                                    onCheckedChange = onToggleSenderActive
                                )
                            }

                            Text(
                                text = "Status: ${senderState.lastStatus} • Sendt: ${senderState.sentCount}",
                                style = HudMonoStyle,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }

        // Compatibility Note
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tips: YouTube, Plex, Kodi, Jellyfin og VLC kan sende tekst direkte fra Android TV-appen over Wi-Fi. " +
                        "Netflix, Disney+ og Viaplay skjuler skjermtekst med DRM — bruk «TV-Lyd → Brille-tekst» eller «SRT-fil» for å få tekst fra disse i brillene.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (history.isNotEmpty()) {
            item {
                Text("SISTE TV-UNDERTEKSTER", style = HudMonoStyle, color = CyanHud)
            }
            items(history.reversed().take(15), key = { it.id }) { line ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${line.timeLabel} • ${line.sourceLabel}", style = HudMonoStyle, color = SlateMuted)
                        Text(
                            text = line.translatedText ?: line.text,
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldHud
                        )
                        if (line.translatedText != null && line.translatedText != line.text) {
                            Text(line.text, style = MaterialTheme.typography.bodySmall, color = CyanHud)
                        }
                    }
                }
            }
        }
    }
}
