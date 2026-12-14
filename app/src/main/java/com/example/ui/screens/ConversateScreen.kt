package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AiConfig
import com.example.data.AiProviderType
import com.example.data.AmbientConfig
import com.example.data.AmbientContextProfile
import com.example.data.AmbientInsight
import com.example.data.ConversateCueCategory
import com.example.data.ConversateSessionRecord
import com.example.data.ConversateSummary
import com.example.data.ConversateTranscriptEntry
import com.example.data.TranslatorLanguage
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SlateMuted
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversateScreen(
    ambientConfig: AmbientConfig,
    aiConfig: AiConfig,
    isListening: Boolean,
    partialText: String,
    elapsedSeconds: Int,
    transcriptEntries: List<ConversateTranscriptEntry>,
    insights: List<AmbientInsight>,
    activeCue: AmbientInsight?,
    summary: ConversateSummary?,
    isThinking: Boolean,
    isSummarizing: Boolean,
    savedSessions: List<ConversateSessionRecord>,
    onToggleEnabled: () -> Unit,
    onUpdateConfig: (AmbientConfig) -> Unit,
    onRequestSuggestionNow: () -> Unit,
    onAskDirectQuestion: (String) -> Unit,
    onToggleStarEntry: (String) -> Unit,
    onGenerateSummaryNow: () -> Unit,
    onNewSession: () -> Unit,
    onLoadSession: (ConversateSessionRecord) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var recapSubTab by remember { mutableIntStateOf(0) }
    var directInput by remember { mutableStateOf("") }
    var transcriptQuery by remember { mutableStateOf("") }
    var selectedCueFilter by remember { mutableStateOf<ConversateCueCategory?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleEnabled()
    }

    val prepFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (content.isNotBlank()) {
                val merged = (ambientConfig.prepNotes + "\n" + content).trim().take(5000)
                onUpdateConfig(ambientConfig.copy(prepNotes = merged))
            }
        }
    }

    fun toggleWithPerm() {
        val ok = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (ok) onToggleEnabled() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun shareFullRecap() {
        val body = buildString {
            appendLine("=== CONVERSATE SAMMENDRAG ===")
            if (summary != null) {
                appendLine(summary.overview)
                if (summary.conclusions.isNotEmpty()) {
                    appendLine("\nKonklusjoner:")
                    summary.conclusions.forEach { appendLine("• $it") }
                }
                if (summary.actionItems.isNotEmpty()) {
                    appendLine("\nHandlingspunkter:")
                    summary.actionItems.forEach { appendLine("☐ $it") }
                }
            }
            if (insights.isNotEmpty()) {
                appendLine("\n=== AI CUE LIST (${insights.size}) ===")
                insights.forEach { c ->
                    appendLine("[${c.timeLabel}] [${c.category.badge}] ${c.headline}: ${c.text}")
                }
            }
            if (transcriptEntries.isNotEmpty()) {
                appendLine("\n=== TRANSKRIPSJON ===")
                transcriptEntries.forEach { e ->
                    val mark = if (e.isStarred) "★ " else ""
                    appendLine("[${e.timeLabel}] $mark${e.originalText}")
                    if (!e.translatedText.isNullOrBlank()) appendLine("   → ${e.translatedText}")
                }
            }
        }.trim()
        if (body.isNotBlank()) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Conversate AI Recap (LensLink)")
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(intent, "Del Conversate-samtale"))
        }
    }

    val durLabel = String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)

    Column(modifier = modifier.fillMaxSize()) {
        // Master Conversate Header Card (G2-style status + controls)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (ambientConfig.enabled) EmeraldHud.copy(alpha = 0.14f) else ObsidianCard,
            border = BorderStroke(1.3.dp, if (ambientConfig.enabled) EmeraldHud else CyanHud.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Hearing,
                            contentDescription = "Conversate status",
                            tint = if (ambientConfig.enabled) EmeraldHud else CyanHud
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (ambientConfig.enabled) "Conversate Live • $durLabel" else "Conversate AI (G2 → G1)",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (ambientConfig.enabled) EmeraldHud else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${aiConfig.provider.displayName} • ${if (ambientConfig.proModeEnabled) "Pro Mode" else "Standard"} • Ingen lyd lagres",
                                style = HudMonoStyle,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onNewSession,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("conversate_new_session")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Ny sesjon", tint = CyanHud)
                        }
                        IconButton(
                            onClick = { shareFullRecap() },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("conversate_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Del recap", tint = EmeraldHud)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { toggleWithPerm() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ambientConfig.enabled) AmberHud else EmeraldHud,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ambient_master_switch")
                    ) {
                        Text(
                            text = if (ambientConfig.enabled) "Avslutt & Oppsummer" else "Start Conversate",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (aiConfig.apiKey.isBlank() && aiConfig.provider == AiProviderType.ANTHROPIC_CLAUDE) {
                        OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(14.dp)) {
                            Text("API-nøkkel", color = CyanHud)
                        }
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = CyanHud,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Live (${transcriptEntries.size})") },
                modifier = Modifier.testTag("conversate_tab_live")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Prep Notes") },
                modifier = Modifier.testTag("conversate_tab_prep")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Recap (${insights.size})") },
                modifier = Modifier.testTag("conversate_tab_recap")
            )
        }

        when (selectedTab) {
            0 -> ConversateLiveTab(
                ambientConfig = ambientConfig,
                isListening = isListening,
                partialText = partialText,
                activeCue = activeCue,
                insights = insights,
                transcriptEntries = transcriptEntries,
                isThinking = isThinking,
                directInput = directInput,
                onDirectInputChange = { directInput = it },
                onUpdateConfig = onUpdateConfig,
                onRequestSuggestionNow = onRequestSuggestionNow,
                onAskDirectQuestion = {
                    onAskDirectQuestion(it)
                    directInput = ""
                },
                onToggleStarEntry = onToggleStarEntry
            )

            1 -> ConversatePrepNotesTab(
                ambientConfig = ambientConfig,
                onUpdateConfig = onUpdateConfig,
                onPickFile = { prepFileLauncher.launch(arrayOf("text/plain", "text/markdown", "*/*")) }
            )

            else -> ConversateRecapTab(
                recapSubTab = recapSubTab,
                onSelectSubTab = { recapSubTab = it },
                summary = summary,
                isSummarizing = isSummarizing,
                insights = insights,
                selectedCueFilter = selectedCueFilter,
                onSelectCueFilter = { selectedCueFilter = it },
                transcriptEntries = transcriptEntries,
                transcriptQuery = transcriptQuery,
                onTranscriptQueryChange = { transcriptQuery = it },
                savedSessions = savedSessions,
                onGenerateSummaryNow = onGenerateSummaryNow,
                onToggleStarEntry = onToggleStarEntry,
                onLoadSession = onLoadSession,
                onDeleteSession = onDeleteSession
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConversateLiveTab(
    ambientConfig: AmbientConfig,
    isListening: Boolean,
    partialText: String,
    activeCue: AmbientInsight?,
    insights: List<AmbientInsight>,
    transcriptEntries: List<ConversateTranscriptEntry>,
    isThinking: Boolean,
    directInput: String,
    onDirectInputChange: (String) -> Unit,
    onUpdateConfig: (AmbientConfig) -> Unit,
    onRequestSuggestionNow: () -> Unit,
    onAskDirectQuestion: (String) -> Unit,
    onToggleStarEntry: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Active or latest AI Cue spotlight card
        val displayCue = activeCue ?: insights.lastOrNull()
        if (displayCue != null) {
            item {
                val cueColor = cueCategoryColor(displayCue.category)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cueColor.copy(alpha = 0.13f),
                    border = BorderStroke(1.4.dp, cueColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BRILLE-CUE • ${displayCue.category.badge}",
                                style = HudMonoStyle,
                                color = cueColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(displayCue.timeLabel, style = HudMonoStyle, color = SlateMuted)
                        }
                        if (displayCue.headline.isNotBlank()) {
                            Text(displayCue.headline, style = MaterialTheme.typography.titleMedium, color = cueColor)
                        }
                        Text(displayCue.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        // G2-style In-Session Glasses HUD Controls
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("BRILLE-VISNING (SOM G2 HURTIGMENY)", style = HudMonoStyle, color = CyanHud)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = !ambientConfig.hideGlassesDisplay,
                            onClick = { onUpdateConfig(ambientConfig.copy(hideGlassesDisplay = !ambientConfig.hideGlassesDisplay)) },
                            label = { Text(if (ambientConfig.hideGlassesDisplay) "Skjerm skjult" else "Skjerm På") },
                            leadingIcon = {
                                Icon(
                                    if (ambientConfig.hideGlassesDisplay) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("conversate_display_toggle")
                        )
                        FilterChip(
                            selected = ambientConfig.showAiCuesOnGlasses,
                            onClick = { onUpdateConfig(ambientConfig.copy(showAiCuesOnGlasses = !ambientConfig.showAiCuesOnGlasses)) },
                            label = { Text("AI Cues") }
                        )
                        FilterChip(
                            selected = ambientConfig.showLiveCaptionsOnGlasses,
                            onClick = { onUpdateConfig(ambientConfig.copy(showLiveCaptionsOnGlasses = !ambientConfig.showLiveCaptionsOnGlasses)) },
                            label = { Text("Live Tekst") }
                        )
                        FilterChip(
                            selected = ambientConfig.liveTranslationEnabled,
                            onClick = { onUpdateConfig(ambientConfig.copy(liveTranslationEnabled = !ambientConfig.liveTranslationEnabled)) },
                            label = { Text("Oversett → ${ambientConfig.targetLanguage.shortCode}") },
                            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("conversate_translate_toggle")
                        )
                        FilterChip(
                            selected = ambientConfig.proModeEnabled,
                            onClick = { onUpdateConfig(ambientConfig.copy(proModeEnabled = !ambientConfig.proModeEnabled)) },
                            label = { Text("Pro Mode") }
                        )
                    }

                    if (ambientConfig.liveTranslationEnabled) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TranslatorLanguage.entries) { lang ->
                                FilterChip(
                                    selected = ambientConfig.targetLanguage == lang,
                                    onClick = { onUpdateConfig(ambientConfig.copy(targetLanguage = lang)) },
                                    label = { Text(lang.label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Profile + Cooldown selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("MODUS & PROAKTIV FREKVENS", style = HudMonoStyle, color = CyanHud)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AmbientContextProfile.entries) { prof ->
                        FilterChip(
                            selected = ambientConfig.profile == prof,
                            onClick = { onUpdateConfig(ambientConfig.copy(profile = prof)) },
                            label = { Text(prof.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanHud.copy(alpha = 0.22f),
                                selectedLabelColor = CyanHud
                            )
                        )
                    }
                }
                if (ambientConfig.profile == AmbientContextProfile.CUSTOM) {
                    OutlinedTextField(
                        value = ambientConfig.customContextNote,
                        onValueChange = { onUpdateConfig(ambientConfig.copy(customContextNote = it)) },
                        label = { Text("Beskriv situasjonen") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(6, 12, 20, 35).forEach { sec ->
                        FilterChip(
                            selected = ambientConfig.suggestionCooldownSec == sec,
                            onClick = { onUpdateConfig(ambientConfig.copy(suggestionCooldownSec = sec)) },
                            label = { Text("${sec}s") },
                            modifier = Modifier.testTag("ambient_cooldown_${sec}s")
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text("Tale", style = HudMonoStyle, color = SlateMuted)
                    Switch(
                        checked = ambientConfig.speakSuggestions,
                        onCheckedChange = { onUpdateConfig(ambientConfig.copy(speakSuggestions = it)) }
                    )
                }
            }
        }

        // Quick-fire Conversate Cues & Direct Ask
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Button(
                            onClick = onRequestSuggestionNow,
                            enabled = !isThinking,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ambient_suggest_now_button")
                        ) {
                            Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Cue nå")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onAskDirectQuestion("Forklar kort det nyeste fagbegrepet, konseptet eller forkortelsen som nettopp ble nevnt (BEGREP).")
                            },
                            enabled = !isThinking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("conversate_explain_concept_button")
                        ) {
                            Text("Begrep")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onAskDirectQuestion("Gi kort bakgrunn/bio eller kontekst fra Prep Notes om personen, selskapet eller saken som nevnes (BIO).")
                            },
                            enabled = !isThinking,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Bio / Info")
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                onAskDirectQuestion("Gi meg 1-2 overraskende, ekte fakta om det vi snakker om nå (FAKTA).")
                            },
                            enabled = !isThinking,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ambient_drop_fakta_button")
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Drop Fakta")
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                onAskDirectQuestion("Kjør en kjapp, skikkelig morsom og litt grov norsk stand-up vits eller roast om det vi snakket om nå (STAND-UP).")
                            },
                            enabled = !isThinking,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberHud, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ambient_standup_grov_button")
                        ) {
                            Icon(Icons.Default.SentimentVerySatisfied, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Grov Stand-up")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = directInput,
                        onValueChange = onDirectInputChange,
                        placeholder = { Text("Spør Conversate om begrep, bio, fakta eller svar…", color = SlateMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (directInput.isNotBlank()) onAskDirectQuestion(directInput)
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanHud,
                            unfocusedBorderColor = HudBorder,
                            focusedContainerColor = ObsidianCard,
                            unfocusedContainerColor = ObsidianCard
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (directInput.isNotBlank()) onAskDirectQuestion(directInput) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send spørsmål", tint = CyanHud)
                    }
                }
            }
        }

        if (isThinking) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = CyanHud, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Conversate analyserer kontekst & Prep Notes…", style = HudMonoStyle, color = CyanHud)
                }
            }
        }

        if (ambientConfig.enabled || partialText.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF03060A),
                    border = BorderStroke(1.dp, EmeraldHud),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            partialText.isNotBlank() -> "LIVE: «$partialText»"
                            isListening -> "Lytter i sanntid – sender tekst & AI Cues til Even G1…"
                            else -> "Starter mikrofon…"
                        },
                        style = HudMonoStyle,
                        color = EmeraldHud,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (transcriptEntries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Trykk «Start Conversate» (eller si «Hey Even, start Conversate») for sanntidsteksting, live oversettelse og AI Cues i brillene. Legg gjerne inn møteagenda eller bakgrunn under Prep Notes først.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(transcriptEntries.reversed().take(25), key = { it.id }) { entry ->
                TranscriptEntryCard(entry = entry, onToggleStar = { onToggleStarEntry(entry.id) })
            }
        }
    }
}

@Composable
private fun ConversatePrepNotesTab(
    ambientConfig: AmbientConfig,
    onUpdateConfig: (AmbientConfig) -> Unit,
    onPickFile: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = CyanHud)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Prep Notes (G2-kontekst)", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                        }
                        Text("${ambientConfig.prepNotes.length} / 5000", style = HudMonoStyle, color = SlateMuted)
                    }
                    Text(
                        "Lim inn agenda, priser, tekniske detaljer eller navn på deltakere. Conversate bruker dette aktivt til å vise SVAR, BIO og BEGREP i brillene.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPickFile,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("conversate_upload_prep_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Last inn .txt / .md")
                        }
                        OutlinedButton(
                            onClick = { onUpdateConfig(ambientConfig.copy(prepNotes = "")) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Tøm")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onUpdateConfig(ambientConfig.copy(
                                        prepNotes = "Mål: Lande avtale / demo.\nNøkkeltall: Levering 2 uker, 30 dagers prøve.\nDeltakere: Beslutningstaker + teknisk leder.\nFokus: Avdekk største tidstyv først."
                                    ))
                                },
                                label = { Text("Mal: Salg / Pitch") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onUpdateConfig(ambientConfig.copy(
                                        prepNotes = "Teknisk gjennomgang: API-latens, BLE GATT MTU, sikkerhet/OAuth, kostnader og neste sprint-mål."
                                    ))
                                },
                                label = { Text("Mal: Teknisk møte") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onUpdateConfig(ambientConfig.copy(
                                        prepNotes = "Sosial kveld / mingling: Forklar vanskelige ord raskt, gi sprø fakta om temaer vi kommer inn på og sleng inn grov norsk stand-up humor."
                                    ))
                                },
                                label = { Text("Mal: Sosial & Stand-up") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = ambientConfig.prepNotes,
                        onValueChange = { onUpdateConfig(ambientConfig.copy(prepNotes = it.take(5000))) },
                        placeholder = { Text("Skriv eller lim inn notater, fakta, navn eller mål for samtalen…", color = SlateMuted) },
                        minLines = 7,
                        maxLines = 14,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanHud,
                            unfocusedBorderColor = HudBorder,
                            focusedContainerColor = ObsidianBg,
                            unfocusedContainerColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conversate_prep_notes_input")
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversateRecapTab(
    recapSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    summary: ConversateSummary?,
    isSummarizing: Boolean,
    insights: List<AmbientInsight>,
    selectedCueFilter: ConversateCueCategory?,
    onSelectCueFilter: (ConversateCueCategory?) -> Unit,
    transcriptEntries: List<ConversateTranscriptEntry>,
    transcriptQuery: String,
    onTranscriptQueryChange: (String) -> Unit,
    savedSessions: List<ConversateSessionRecord>,
    onGenerateSummaryNow: () -> Unit,
    onToggleStarEntry: (String) -> Unit,
    onLoadSession: (ConversateSessionRecord) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = onGenerateSummaryNow,
                enabled = !isSummarizing && (transcriptEntries.isNotEmpty() || insights.isNotEmpty()),
                colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("conversate_summarize_button")
            ) {
                if (isSummarizing) {
                    CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lag AI-Sammendrag & Lagre Sesjon")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = recapSubTab == 0,
                    onClick = { onSelectSubTab(0) },
                    label = { Text("Sammendrag") }
                )
                FilterChip(
                    selected = recapSubTab == 1,
                    onClick = { onSelectSubTab(1) },
                    label = { Text("Cue List (${insights.size})") }
                )
                FilterChip(
                    selected = recapSubTab == 2,
                    onClick = { onSelectSubTab(2) },
                    label = { Text("Transkripsjon (${transcriptEntries.size})") }
                )
            }
        }

        when (recapSubTab) {
            0 -> {
                if (summary == null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianCard,
                            border = BorderStroke(1.dp, HudBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Når du avslutter en Conversate-økt (eller trykker «Lag AI-Sammendrag»), lages automatisk oversikt, konklusjoner og handlingspunkter her.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AI-SAMMENDRAG ${summary.generatedAtLabel}", style = HudMonoStyle, color = EmeraldHud)
                                Text(summary.overview, style = MaterialTheme.typography.bodyLarge)
                                if (summary.keyTopics.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(summary.keyTopics) { topic ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = CyanHud.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f))
                                            ) {
                                                Text(topic, style = HudMonoStyle, color = CyanHud, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                            }
                                        }
                                    }
                                }
                                if (summary.conclusions.isNotEmpty()) {
                                    Text("KONKLUSJONER", style = HudMonoStyle, color = CyanHud)
                                    summary.conclusions.forEach { c ->
                                        Text("• $c", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (summary.actionItems.isNotEmpty()) {
                                    Text("HANDLINGSPUNKTER / NESTE STEG", style = HudMonoStyle, color = AmberHud)
                                    summary.actionItems.forEach { a ->
                                        Text("☐ $a", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCueFilter == null,
                                onClick = { onSelectCueFilter(null) },
                                label = { Text("Alle") }
                            )
                        }
                        items(ConversateCueCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCueFilter == cat,
                                onClick = { onSelectCueFilter(if (selectedCueFilter == cat) null else cat) },
                                label = { Text(cat.badge) }
                            )
                        }
                    }
                }
                val filteredCues = insights.filter { selectedCueFilter == null || it.category == selectedCueFilter }.reversed()
                items(filteredCues, key = { it.id }) { item ->
                    val col = cueCategoryColor(item.category)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, col.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.category.badge} • ${item.headline}", style = HudMonoStyle, color = col)
                                Text(item.timeLabel, style = HudMonoStyle, color = SlateMuted)
                            }
                            Text(item.text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            else -> {
                item {
                    OutlinedTextField(
                        value = transcriptQuery,
                        onValueChange = onTranscriptQueryChange,
                        placeholder = { Text("Søk i transkripsjon…", color = SlateMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CyanHud) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                val filtered = transcriptEntries.filter {
                    transcriptQuery.isBlank() ||
                        it.originalText.contains(transcriptQuery, ignoreCase = true) ||
                        it.translatedText?.contains(transcriptQuery, ignoreCase = true) == true
                }.reversed()
                items(filtered, key = { it.id }) { entry ->
                    TranscriptEntryCard(entry = entry, onToggleStar = { onToggleStarEntry(entry.id) })
                }
            }
        }

        if (savedSessions.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("LAGREDE SAMTALER (${savedSessions.size})", style = HudMonoStyle, color = CyanHud)
            }
            items(savedSessions, key = { it.id }) { session ->
                Surface(
                    onClick = { onLoadSession(session) },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.title, style = MaterialTheme.typography.titleSmall, color = CyanHud, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${session.dateTimeLabel} • ${session.durationLabel} • ${session.cues.size} cues",
                                style = HudMonoStyle,
                                color = SlateMuted
                            )
                        }
                        IconButton(onClick = { onDeleteSession(session.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Slett sesjon", tint = SlateMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TranscriptEntryCard(
    entry: ConversateTranscriptEntry,
    onToggleStar: () -> Unit
) {
    Surface(
        onClick = onToggleStar,
        shape = RoundedCornerShape(14.dp),
        color = if (entry.isStarred) AmberHud.copy(alpha = 0.14f) else ObsidianCard,
        border = BorderStroke(1.dp, if (entry.isStarred) AmberHud else HudBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.timeLabel, style = HudMonoStyle, color = if (entry.isStarred) AmberHud else CyanHud)
                Spacer(modifier = Modifier.height(2.dp))
                Text(entry.originalText, style = MaterialTheme.typography.bodyLarge)
                if (!entry.translatedText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("→ ${entry.translatedText}", style = MaterialTheme.typography.bodyMedium, color = EmeraldHud)
                }
            }
            Icon(
                imageVector = if (entry.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = "Marker viktig",
                tint = if (entry.isStarred) AmberHud else SlateMuted
            )
        }
    }
}

private fun cueCategoryColor(cat: ConversateCueCategory): Color = when (cat) {
    ConversateCueCategory.CONCEPT -> CyanHud
    ConversateCueCategory.BIO -> EmeraldHud
    ConversateCueCategory.ANSWER -> EmeraldHud
    ConversateCueCategory.SUGGESTION -> CyanHud
    ConversateCueCategory.FACT -> AmberHud
    ConversateCueCategory.STANDUP -> CoralAlert
}
