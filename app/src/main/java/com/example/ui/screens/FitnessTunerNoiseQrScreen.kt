package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.FitnessSessionState
import com.example.data.MetronomeState
import com.example.data.NoiseMonitorSnapshot
import com.example.data.TotpAccount
import com.example.data.TunerSnapshot
import com.example.hardware.EvenG1MoreGraphics
import com.example.hardware.TotpGenerator
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateMuted
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun FitnessHudScreen(
    fitness: FitnessSessionState,
    hasActivityPermission: Boolean,
    onToggleSession: () -> Unit,
    onRecordLap: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onToggleSession()
    }
    val bmp = remember(fitness.elapsedSeconds, fitness.steps, fitness.distanceMeters.toInt(), fitness.paceMinPerKm) {
        EvenG1MoreGraphics.renderFitnessBmp(
            elapsedSec = fitness.elapsedSeconds,
            steps = fitness.steps,
            distanceMeters = fitness.distanceMeters,
            pace = fitness.paceMinPerKm,
            speedKmh = fitness.speedKmh
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.2.dp, EmeraldHud), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("LØPING & TRENING (576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(bitmap = bmp, contentDescription = "Løpe-HUD grafikk", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasActivityPermission) {
                        launcher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        onToggleSession()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (fitness.active) AmberHud else EmeraldHud,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.Default.DirectionsRun, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (fitness.active) "Pause Økt (2x)" else "Start Økt")
            }
            OutlinedButton(onClick = onRecordLap, modifier = Modifier.height(50.dp)) { Text("Runde (1x)") }
            OutlinedButton(onClick = onReset, modifier = Modifier.height(50.dp)) { Text("Nullstill") }
        }

        if (fitness.laps.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("RUNDETIDER", style = HudMonoStyle, color = CyanHud)
                    fitness.laps.forEach { lap -> Text(lap, style = HudMonoStyle, color = EmeraldHud) }
                }
            }
        }
    }
}

@Composable
fun TunerMetronomeScreen(
    tuner: TunerSnapshot,
    metronome: MetronomeState,
    hasMicPermission: Boolean,
    onToggleTuner: () -> Unit,
    onToggleMetronome: (Boolean) -> Unit,
    onSetBpm: (Int) -> Unit,
    onSetBeatsPerBar: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var playClick by remember { mutableStateOf(true) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onToggleTuner()
    }
    val bmp = remember(tuner, metronome) {
        EvenG1MoreGraphics.renderTunerMetronomeBmp(
            noteName = tuner.noteName,
            freqHz = tuner.frequencyHz,
            cents = tuner.centsOffset,
            bpm = metronome.bpm,
            beat = metronome.currentBeat,
            beatsPerBar = metronome.beatsPerBar
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.2.dp, CyanHud.copy(alpha = 0.6f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("GITARSTEMMER & METRONOM (576×136)", style = HudMonoStyle, color = CyanHud)
                Image(bitmap = bmp, contentDescription = "Stemmer og metronom brillegrafikk", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)))
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = EmeraldHud)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gitar / Instrument-stemmer", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    if (tuner.frequencyHz > 0f) String.format(Locale.US, "Tone: %s  •  %.1f Hz  (%+d cent)", tuner.noteName, tuner.frequencyHz, tuner.centsOffset)
                    else "Trykk Start og spill en streng (E A D G B E)",
                    style = HudMonoStyle,
                    color = EmeraldHud
                )
                Button(
                    onClick = {
                        if (hasMicPermission) onToggleTuner() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (tuner.listening) AmberHud else EmeraldHud, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (tuner.listening) "Stopp Stemmer" else "Start Stemmer (Mikrofon)")
                }
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Visuell Metronom: ${metronome.bpm} BPM", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                Slider(value = metronome.bpm.toFloat(), onValueChange = { onSetBpm(it.toInt()) }, valueRange = 40f..220f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4, 6).forEach { beats ->
                        FilterChip(selected = metronome.beatsPerBar == beats, onClick = { onSetBeatsPerBar(beats) }, label = { Text("$beats/4") })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Lydklikk på telefon", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = playClick, onCheckedChange = { playClick = it })
                }
                Button(
                    onClick = { onToggleMetronome(playClick) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (metronome.running) AmberHud else CyanHud, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (metronome.running) "Stopp Metronom (Flic 1x)" else "Start Metronom (Flic 1x)")
                }
            }
        }
    }
}

@Composable
fun NoiseMonitorScreen(
    noise: NoiseMonitorSnapshot,
    hasMicPermission: Boolean,
    onToggleMonitor: () -> Unit,
    onSetThreshold: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onToggleMonitor()
    }
    val bmp = remember(noise) {
        EvenG1MoreGraphics.renderNoiseMonitorBmp(noise.currentDb, noise.thresholdDb, noise.peakDb, noise.alertTriggered).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.5.dp, if (noise.alertTriggered) CoralAlert else EmeraldHud), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("STØY- & BABYMONITOR (576×136)", style = HudMonoStyle, color = if (noise.alertTriggered) CoralAlert else EmeraldHud)
                Image(bitmap = bmp, contentDescription = "Støymåler brillegrafikk", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)))
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AmberHud)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Varslingsgrense: ${noise.thresholdDb} dB", style = MaterialTheme.typography.titleMedium)
                }
                Slider(value = noise.thresholdDb.toFloat(), onValueChange = { onSetThreshold(it.toInt()) }, valueRange = 45f..95f)
                if (noise.lastAlertTime.isNotBlank()) {
                    Text("Siste varsel kl. ${noise.lastAlertTime} (Topp ${noise.peakDb} dB)", style = HudMonoStyle, color = AmberHud)
                }
                Button(
                    onClick = {
                        if (hasMicPermission) onToggleMonitor() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (noise.active) AmberHud else EmeraldHud, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (noise.active) "Stopp Overvåkning (Flic 1x)" else "Start Støy- / Babymonitor")
                }
            }
        }
    }
}

@Composable
fun QrTotpScreen(
    accounts: List<TotpAccount>,
    selectedAccountIndex: Int,
    lastScannedQr: String,
    onSelectAccount: (Int) -> Unit,
    onQrScanned: (String) -> Unit,
    onAddManualTotp: (issuer: String, secret: String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cameraEnabled by remember { mutableStateOf(false) }
    var manualIssuer by remember { mutableStateOf("") }
    var manualSecret by remember { mutableStateOf("") }
    var tickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            tickMs = System.currentTimeMillis()
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraEnabled = true
    }

    val activeAccount = accounts.getOrNull(selectedAccountIndex)
    val (code, secsLeft) = remember(activeAccount, tickMs / 1000L) {
        if (activeAccount != null) TotpGenerator.generateCode(activeAccount, tickMs) else "------" to 30
    }
    val totpBmp = remember(activeAccount, code, secsLeft) {
        EvenG1MoreGraphics.renderTotpBmp(
            issuer = activeAccount?.issuer ?: "2FA KLAR",
            accountName = activeAccount?.accountName ?: "Skann QR eller legg til nøkkel",
            code = code,
            secondsLeft = secsLeft,
            periodSec = activeAccount?.periodSec ?: 30
        ).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.2.dp, EmeraldHud), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("2FA / TOTP I BRILLENE (576×136)", style = HudMonoStyle, color = EmeraldHud)
                    Image(bitmap = totpBmp, contentDescription = "2FA kode i briller", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)))
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (cameraEnabled) {
                                cameraEnabled = false
                            } else {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (ok) cameraEnabled = true else camPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (cameraEnabled) "Lukk QR-Kamera" else "Skann QR / 2FA-kode med Kamera")
                    }

                    if (cameraEnabled) {
                        QrBarcodeCameraPreview(
                            onBarcodeFound = { raw ->
                                cameraEnabled = false
                                onQrScanned(raw)
                            },
                            modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp))
                        )
                    }

                    if (lastScannedQr.isNotBlank()) {
                        Text("Sist skannet: $lastScannedQr", style = HudMonoStyle, color = EmeraldHud)
                    }
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Legg til 2FA-nøkkel manuelt", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = manualIssuer, onValueChange = { manualIssuer = it }, label = { Text("Tjeneste (f.eks. GitHub)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = manualSecret, onValueChange = { manualSecret = it }, label = { Text("Base32 Secret (f.eks. JBSWY3DPEHPK3PXP)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            if (manualSecret.isNotBlank()) {
                                onAddManualTotp(manualIssuer.ifBlank { "2FA" }, manualSecret)
                                manualIssuer = ""
                                manualSecret = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lagre 2FA-konto")
                    }
                }
            }
        }

        items(accounts, key = { it.id }) { acc ->
            val idx = accounts.indexOf(acc)
            val (accCode, accSecs) = TotpGenerator.generateCode(acc, tickMs)
            Surface(
                onClick = { onSelectAccount(idx) },
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, if (idx == selectedAccountIndex) EmeraldHud else HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${acc.issuer} (${acc.accountName})", style = MaterialTheme.typography.titleMedium)
                        Text("$accCode  •  ${accSecs}s", style = HudMonoStyle, color = EmeraldHud)
                    }
                    IconButton(onClick = { onDeleteAccount(acc.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Slett 2FA", tint = SlateMuted)
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun QrBarcodeCameraPreview(
    onBarcodeFound: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var handled by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            scanner.close()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                val pv = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { proxy ->
                        val mediaImg = proxy.image
                        if (mediaImg != null && !handled) {
                            val img = InputImage.fromMediaImage(mediaImg, proxy.imageInfo.rotationDegrees)
                            scanner.process(img)
                                .addOnSuccessListener { barcodes ->
                                    val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (!first.isNullOrBlank() && !handled) {
                                        handled = true
                                        onBarcodeFound(first)
                                    }
                                }
                                .addOnCompleteListener { proxy.close() }
                        } else {
                            proxy.close()
                        }
                    }
                    runCatching {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    }
                }, ContextCompat.getMainExecutor(ctx))
                pv
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
