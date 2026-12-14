package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.NavigationState
import com.example.data.RoadRadarState
import com.example.data.TranslationEntry
import com.example.data.TranslatorLanguage
import com.example.hardware.EvenG1Graphics
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateMuted
import java.util.Locale

@Composable
fun SpeedDashboardScreen(
    navState: NavigationState,
    radarState: RoadRadarState,
    hasLocationPermission: Boolean,
    outsideTemp: String,
    onStartSensors: () -> Unit,
    onResetTrip: () -> Unit,
    onPushDashToGlasses: () -> Unit,
    onToggleRadar: () -> Unit,
    onRefreshRadar: () -> Unit,
    onOpenFullRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.any { it }) {
            onStartSensors()
            onRefreshRadar()
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) onStartSensors()
    }

    val nextStep = navState.steps.getOrNull(navState.currentStepIndex)
    val nextHint = nextStep?.let { "${it.arrowSymbol} ${it.instruction} (${it.distanceMeters} m)" }
        ?: if (navState.hasGpsLock) "GPS aktiv • Klar til kjøring" else "Venter på GPS-signal…"
    val nearestAlert = radarState.activeWarning ?: radarState.alerts.firstOrNull()

    val g1Bmp = remember(
        navState.speedKmh.toInt(),
        navState.maxSpeedKmh.toInt(),
        (navState.tripDistanceMeters / 10f).toInt(),
        navState.headingDegrees.toInt() / 5,
        outsideTemp,
        nextHint,
        radarState.currentSpeedLimitKmh,
        nearestAlert,
        radarState.isSlipperyRisk
    ) {
        EvenG1Graphics.renderSpeedDashBmp(
            speedKmh = navState.speedKmh.toInt(),
            maxSpeedKmh = navState.maxSpeedKmh.toInt(),
            tripKm = navState.tripDistanceMeters / 1000f,
            headingDeg = navState.headingDegrees,
            tempCelsius = outsideTemp,
            nextTurnHint = nextHint,
            speedLimitKmh = radarState.currentSpeedLimitKmh,
            nearestAlertBadge = nearestAlert?.type?.shortBadge,
            nearestAlertDistMeters = nearestAlert?.distanceMeters,
            isSlipperyRisk = radarState.isSlipperyRisk
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasLocationPermission) {
            Surface(
                onClick = {
                    locLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                color = AmberHud.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = AmberHud)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Gi GPS-tillatelse for ekte fart, tripp & kompass i brillene", color = AmberHud)
                }
            }
        }

        // G1 576x136 Preview
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF020604),
            border = BorderStroke(1.5.dp, EmeraldHud.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("EVEN G1 BIL / SYKKEL HUD (576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(
                    bitmap = g1Bmp,
                    contentDescription = "Even G1 speedometer grafikk",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        // Live Telemetry Cards
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                label = "FART NÅ",
                value = "${navState.speedKmh.toInt()} km/t",
                accent = EmeraldHud,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "MAKS FART",
                value = "${navState.maxSpeedKmh.toInt()} km/t",
                accent = CyanHud,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                label = "TRIPP-TELLER",
                value = String.format("%.2f km", navState.tripDistanceMeters / 1000f),
                accent = AmberHud,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "HØYDE / VÆR",
                value = "${navState.altitudeMeters.toInt()} moh • $outsideTemp",
                accent = CyanHud,
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            onClick = onOpenFullRadar,
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, if (radarState.activeWarning != null) AmberHud else HudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("VEGVESEN-RADAR & FARTSGRENSE", style = HudMonoStyle, color = AmberHud)
                    FilterChip(
                        selected = radarState.active,
                        onClick = onToggleRadar,
                        label = { Text(if (radarState.active) "PÅ" else "AV") }
                    )
                }
                val limitTxt = radarState.currentSpeedLimitKmh?.let { "$it km/t" } ?: "--"
                val alertTxt = nearestAlert?.let {
                    val d = if (it.distanceMeters < 1000) "${it.distanceMeters} m" else String.format(Locale.US, "%.1f km", it.distanceMeters / 1000f)
                    "${it.title} ($d)"
                } ?: radarState.statusMessage
                Text("Fartsgrense: $limitTxt • $alertTxt", style = MaterialTheme.typography.titleSmall)
                if (radarState.isSlipperyRisk) {
                    Text("⚠ Fare for glatt føre (${radarState.roadTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: ""})", color = CoralAlert)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("NESTE VEIPUNKT", style = HudMonoStyle, color = CyanHud)
                Text(nextHint, style = MaterialTheme.typography.titleMedium)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onPushDashToGlasses,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("speed_push_g1_button")
            ) {
                Icon(Icons.Default.Speed, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Oppdater i Briller")
            }
            OutlinedButton(
                onClick = onResetTrip,
                modifier = Modifier.height(50.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Nullstill")
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = HudMonoStyle, color = SlateMuted)
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun LiveTranslatorScreen(
    sourceLang: TranslatorLanguage,
    targetLang: TranslatorLanguage,
    isListening: Boolean,
    isTranslating: Boolean,
    speakTranslation: Boolean,
    partialHeard: String,
    entries: List<TranslationEntry>,
    onSelectSource: (TranslatorLanguage) -> Unit,
    onSelectTarget: (TranslatorLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleSpeak: (Boolean) -> Unit,
    onTranslateManual: (String) -> Unit,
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
        if (granted) onToggleListening()
    }

    var manualInput by remember { mutableStateOf("") }
    val latest = entries.lastOrNull()
    val g1Bmp = remember(sourceLang, targetLang, latest, partialHeard) {
        EvenG1Graphics.renderTranslatorBmp(
            sourceCode = sourceLang.shortCode,
            targetCode = targetLang.shortCode,
            original = latest?.original ?: partialHeard,
            translated = latest?.translated ?: if (partialHeard.isNotBlank()) "Oversetter…" else "Snakk for direkte oversettelse"
        ).asImageBitmap()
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
                border = BorderStroke(1.5.dp, CyanHud.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EVEN G1 SANNTIDS-OVERSETTER", style = HudMonoStyle, color = CyanHud)
                    Image(
                        bitmap = g1Bmp,
                        contentDescription = "Even G1 oversetter grafikk",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fra: ${sourceLang.label}", style = MaterialTheme.typography.titleSmall, color = CyanHud)
                        IconButton(onClick = onSwapLanguages) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Bytt språk", tint = EmeraldHud)
                        }
                        Text("Til: ${targetLang.label}", style = MaterialTheme.typography.titleSmall, color = EmeraldHud)
                    }

                    Text("HØR PÅ SPRÅK", style = HudMonoStyle, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TranslatorLanguage.entries) { lang ->
                            FilterChip(
                                selected = lang == sourceLang,
                                onClick = { onSelectSource(lang) },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Text("OVERSETT TIL BRILLER", style = HudMonoStyle, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TranslatorLanguage.entries) { lang ->
                            FilterChip(
                                selected = lang == targetLang,
                                onClick = { onSelectTarget(lang) },
                                label = { Text(lang.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldHud.copy(alpha = 0.2f),
                                    selectedLabelColor = EmeraldHud
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Les oversettelse høyt (TTS)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = speakTranslation, onCheckedChange = onToggleSpeak)
                    }

                    Button(
                        onClick = {
                            if (hasMicPerm) onToggleListening()
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) AmberHud else EmeraldHud,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("translator_toggle_button")
                    ) {
                        Icon(if (isListening) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isListening) "Stopp Live Oversetter" else "Start Live Tale-Oversetter (Flic 2x)")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = manualInput,
                onValueChange = { manualInput = it },
                placeholder = { Text("Eller skriv setning for å oversette…", color = SlateMuted) },
                trailingIcon = {
                    if (isTranslating) {
                        CircularProgressIndicator(color = CyanHud, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        IconButton(onClick = {
                            if (manualInput.isNotBlank()) {
                                onTranslateManual(manualInput)
                                manualInput = ""
                            }
                        }) {
                            Icon(Icons.Default.Translate, contentDescription = "Oversett", tint = CyanHud)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanHud, unfocusedBorderColor = HudBorder),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(entries.reversed(), key = { it.id }) { e ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${e.timeLabel}  •  ${e.sourceCode} → ${e.targetCode}", style = HudMonoStyle, color = SlateMuted)
                    Text(e.translated, style = MaterialTheme.typography.titleMedium, color = EmeraldHud)
                    Text(e.original, style = MaterialTheme.typography.bodySmall, color = CyanHud)
                }
            }
        }
    }
}
