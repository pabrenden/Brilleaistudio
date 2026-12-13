package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AiConfig
import com.example.data.CameraVisionMode
import com.example.data.DetectedFaceInfo
import com.example.data.SavedFaceProfile
import com.example.hardware.CameraVisionEngine
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateMuted
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.Executors

@Composable
fun CameraVisionScreen(
    mode: CameraVisionMode,
    aiConfig: AiConfig,
    resultText: String,
    isAnalyzing: Boolean,
    ocrText: String,
    detectedFaces: List<DetectedFaceInfo>,
    savedProfiles: List<SavedFaceProfile>,
    captureSignal: SharedFlow<String>,
    onSelectMode: (CameraVisionMode) -> Unit,
    onAnalyzeImage: (jpegBase64: String, question: String) -> Unit,
    onVoiceAskCamera: () -> Unit,
    onFacesDetected: (List<DetectedFaceInfo>) -> Unit,
    onOcrUpdated: (String) -> Unit,
    onPushOcrToGlasses: () -> Unit,
    onSaveFaceProfile: (name: String, note: String, signature: List<Float>) -> Unit,
    onDeleteFaceProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by remember { mutableStateOf(false) }
    var customQuestion by remember { mutableStateOf("") }
    var showEnrollDialog by remember { mutableStateOf(false) }
    var enrollCandidate by remember { mutableStateOf<List<Float>?>(null) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
    }

    val controller = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(
                CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS
            )
        }
    }

    var lastAnalyzeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(useFrontCamera) {
        controller.cameraSelector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    LaunchedEffect(hasCameraPerm, mode, useFrontCamera, savedProfiles) {
        if (!hasCameraPerm) return@LaunchedEffect
        controller.bindToLifecycle(lifecycleOwner)
        controller.clearImageAnalysisAnalyzer()
        if (mode != CameraVisionMode.AI_VISION) {
            controller.setImageAnalysisAnalyzer(analysisExecutor) { proxy ->
                val now = System.currentTimeMillis()
                if (now - lastAnalyzeMs < 240L) {
                    proxy.close()
                    return@setImageAnalysisAnalyzer
                }
                lastAnalyzeMs = now
                CameraVisionEngine.analyzeFrame(
                    imageProxy = proxy,
                    mode = mode,
                    isFrontCamera = useFrontCamera,
                    savedProfiles = savedProfiles,
                    onFaces = { faces -> mainHandler.post { onFacesDetected(faces) } },
                    onOcrText = { txt -> mainHandler.post { onOcrUpdated(txt) } }
                )
            }
        }
    }

    LaunchedEffect(captureSignal) {
        captureSignal.collect { question ->
            if (!hasCameraPerm) return@collect
            CameraVisionEngine.captureBase64Frame(controller, analysisExecutor) { b64 ->
                if (b64 != null) {
                    mainHandler.post { onAnalyzeImage(b64, question) }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            analysisExecutor.shutdown()
        }
    }

    val quickPrompts = listOf(
        "Hva ser du? Gi kort brille-info.",
        "Oversett all synlig tekst til norsk.",
        "Hva slags produkt/del er dette og hvordan brukes den?",
        "Forklar enkelt for et barn hva dette er."
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mode chips
        LazyRow(
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CameraVisionMode.entries) { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { onSelectMode(m) },
                    label = { Text(m.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldHud.copy(alpha = 0.22f),
                        selectedLabelColor = EmeraldHud
                    ),
                    modifier = Modifier.testTag("camera_mode_${m.name}")
                )
            }
        }

        if (!hasCameraPerm) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, AmberHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = AmberHud, modifier = Modifier.size(36.dp))
                    Text("Kameratillatelse kreves for Kamera-Syn", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Telefonkameraet sender korte svar og tekst/ansiktsinfo direkte til brilleglasset.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                    Button(
                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                        modifier = Modifier.testTag("camera_grant_permission_button")
                    ) {
                        Text("Gi kameratillatelse")
                    }
                }
            }
            return
        }

        // Camera Viewfinder + Live Face Bounding Boxes
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        this.controller = controller
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (mode == CameraVisionMode.FACE_DETECT && detectedFaces.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    detectedFaces.forEach { face ->
                        val l = face.leftNorm * size.width
                        val t = face.topNorm * size.height
                        val r = face.rightNorm * size.width
                        val b = face.bottomNorm * size.height
                        val color = if (face.matchedName != null) EmeraldHud else CyanHud
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(l, t),
                            size = Size((r - l).coerceAtLeast(12f), (b - t).coerceAtLeast(12f)),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 4f)
                        )
                    }
                }
            }

            // Flip camera button
            IconButton(
                onClick = { useFrontCamera = !useFrontCamera },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(ObsidianBg.copy(alpha = 0.72f), RoundedCornerShape(50))
            ) {
                Icon(Icons.Default.Cameraswitch, contentDescription = "Bytt kamera", tint = CyanHud)
            }

            // Live HUD overlay badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                val badge = when (mode) {
                    CameraVisionMode.AI_VISION -> "Flic 1x: Ta bilde & spør ${aiConfig.provider.displayName}"
                    CameraVisionMode.LIVE_OCR -> if (ocrText.isBlank()) "Pek på skilt eller tekst…" else "Tekst funnet lokalt"
                    CameraVisionMode.FACE_DETECT -> {
                        val first = detectedFaces.firstOrNull()
                        when {
                            first?.matchedName != null -> "Match: ${first.matchedName} (${first.confidencePct}%)"
                            detectedFaces.isNotEmpty() -> "${detectedFaces.size} ansikt oppdaget"
                            else -> "Søker etter ansikt lokalt…"
                        }
                    }
                }
                Text(badge, style = HudMonoStyle, color = EmeraldHud, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }

        // Mode-specific controls
        when (mode) {
            CameraVisionMode.AI_VISION -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val q = customQuestion.ifBlank { "Beskriv hva du ser og gi nyttig info for brilleglasset." }
                            CameraVisionEngine.captureBase64Frame(controller, analysisExecutor) { b64 ->
                                if (b64 != null) mainHandler.post { onAnalyzeImage(b64, q) }
                            }
                        },
                        enabled = !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("camera_snap_ai_button")
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyserer…")
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Se & Svar i Briller")
                        }
                    }

                    OutlinedButton(
                        onClick = onVoiceAskCamera,
                        enabled = !isAnalyzing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Spør med stemmen", tint = CyanHud)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPrompts) { prompt ->
                        FilterChip(
                            selected = customQuestion == prompt,
                            onClick = {
                                customQuestion = prompt
                                CameraVisionEngine.captureBase64Frame(controller, analysisExecutor) { b64 ->
                                    if (b64 != null) mainHandler.post { onAnalyzeImage(b64, prompt) }
                                }
                            },
                            label = { Text(prompt) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { customQuestion = it },
                    placeholder = { Text("Spør valgfritt spørsmål om det kameraet ser…", color = SlateMuted) },
                    trailingIcon = {
                        IconButton(onClick = {
                            val q = customQuestion.ifBlank { "Hva ser du?" }
                            CameraVisionEngine.captureBase64Frame(controller, analysisExecutor) { b64 ->
                                if (b64 != null) mainHandler.post { onAnalyzeImage(b64, q) }
                            }
                        }) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = CyanHud)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CyanHud, unfocusedBorderColor = HudBorder),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CameraVisionMode.LIVE_OCR -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF03060A),
                    border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LEST TEKST (ML KIT LOKALT)", style = HudMonoStyle, color = CyanHud)
                        Text(
                            text = ocrText.ifBlank { "Ingen tekst synlig ennå." },
                            style = MaterialTheme.typography.bodyLarge,
                            color = EmeraldHud
                        )
                        Button(
                            onClick = onPushOcrToGlasses,
                            enabled = ocrText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send tekst til G1 Briller")
                        }
                    }
                }
            }

            CameraVisionMode.FACE_DETECT -> {
                val primaryFace = detectedFaces.firstOrNull()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Face, contentDescription = null, tint = CyanHud)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ansiktsdeteksjon & Lokal Kontakt-gjenkjenning", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (primaryFace != null) {
                                val smilePct = ((primaryFace.smilingProb ?: 0f) * 100).toInt()
                                val matchLine = primaryFace.matchedName?.let {
                                    "Mulig match: $it (${primaryFace.confidencePct}%) — ${primaryFace.matchedNote.orEmpty()}"
                                } ?: "Ukjent ansikt • Smil: $smilePct%"
                                matchLine
                            } else {
                                "Pek kamera mot et ansikt. NB: Sky-AI (Claude/ChatGPT) blokkerer identifisering av privatpersoner; lokal geometri-matching lagrer kun tall lokalt med samtykke."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (primaryFace?.matchedName != null) EmeraldHud else SlateMuted
                        )

                        Button(
                            onClick = {
                                val sig = primaryFace?.signature
                                if (sig != null) {
                                    enrollCandidate = sig
                                    showEnrollDialog = true
                                }
                            },
                            enabled = primaryFace?.signature != null,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lagre dette ansiktet lokalt (Navn + Notat)")
                        }

                        if (savedProfiles.isNotEmpty()) {
                            Text("LAGREDE LOKALE ANSIPROFILER (${savedProfiles.size})", style = HudMonoStyle, color = CyanHud)
                            savedProfiles.forEach { prof ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${prof.name} (${prof.note})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteFaceProfile(prof.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Slett ${prof.name}", tint = SlateMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Result card mirrored to Glasses HUD
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF03060A),
            border = BorderStroke(1.2.dp, EmeraldHud.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("VISES I BRILLENE (G1 / HUD)", style = HudMonoStyle, color = EmeraldHud)
                Text(resultText, style = MaterialTheme.typography.bodyLarge, color = CyanHud)
            }
        }
    }

    if (showEnrollDialog && enrollCandidate != null) {
        var name by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEnrollDialog = false },
            title = { Text("Lagre lokal ansiktsprofil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Navn (f.eks. Ola Nordmann)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Notat til brillene (f.eks. Kollega)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sig = enrollCandidate
                        if (name.isNotBlank() && sig != null) {
                            onSaveFaceProfile(name.trim(), note.trim(), sig)
                            showEnrollDialog = false
                        }
                    }
                ) {
                    Text("Lagre lokalt", color = EmeraldHud)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnrollDialog = false }) {
                    Text("Avbryt")
                }
            }
        )
    }
}
