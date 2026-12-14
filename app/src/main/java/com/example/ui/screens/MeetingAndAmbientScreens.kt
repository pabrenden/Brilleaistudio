package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AiConfig
import com.example.data.AiProviderType
import com.example.data.AmbientConfig
import com.example.data.AmbientContextProfile
import com.example.data.AmbientInsight
import com.example.data.MeetingSegment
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
fun MeetingTranscriberScreen(
    isRecording: Boolean,
    partialText: String,
    segments: List<MeetingSegment>,
    meetingSummary: String?,
    isSummarizing: Boolean,
    onToggleRecording: () -> Unit,
    onToggleStar: (String) -> Unit,
    onSummarizeMeeting: () -> Unit,
    onClearMeeting: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleRecording()
    }

    fun handleRecordClick() {
        val ok = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (ok) onToggleRecording() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { handleRecordClick() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) AmberHud else EmeraldHud,
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("meeting_record_button")
            ) {
                Icon(if (isRecording) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isRecording) "Pause opptak" else "Start møtetranskribering")
            }

            IconButton(onClick = {
                val fullText = buildString {
                    segments.forEach { s ->
                        val mark = if (s.isStarred) "★ " else ""
                        appendLine("[${s.timeLabel}] $mark${s.text}")
                    }
                    if (!meetingSummary.isNullOrBlank()) {
                        appendLine("\n--- AI REFERAT ---\n$meetingSummary")
                    }
                }
                if (fullText.isNotBlank()) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Møtereferat fra LensLink")
                        putExtra(Intent.EXTRA_TEXT, fullText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Del møtereferat"))
                }
            }) {
                Icon(Icons.Default.Share, contentDescription = "Del referat", tint = CyanHud)
            }

            IconButton(onClick = onClearMeeting) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Tøm møte", tint = SlateMuted)
            }
        }

        // Summarize CTA
        Button(
            onClick = onSummarizeMeeting,
            enabled = segments.isNotEmpty() && !isSummarizing,
            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meeting_summarize_button")
        ) {
            if (isSummarizing) {
                CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Lag møtereferat & handlingspunkter (Claude/AI)")
        }

        if (isRecording || partialText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF03060A),
                border = BorderStroke(1.dp, EmeraldHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (partialText.isNotBlank()) "LIVE: $partialText" else "Lytter til møtet… (Flic 1x: ★ Viktig • 2x: Pause)",
                    style = HudMonoStyle,
                    color = EmeraldHud,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!meetingSummary.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("AI MØTEREFERAT (VIST I BRILLENE)", style = HudMonoStyle, color = CyanHud)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(meetingSummary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (segments.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Trykk «Start møtetranskribering» for å ta opp samtalen fortløpende med tidsstempel. Du kan stjernemerke viktige punkter underveis med Flic-knappen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(segments.reversed(), key = { it.id }) { seg ->
                    Surface(
                        onClick = { onToggleStar(seg.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (seg.isStarred) AmberHud.copy(alpha = 0.14f) else ObsidianCard,
                        border = BorderStroke(1.dp, if (seg.isStarred) AmberHud else HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(seg.timeLabel, style = HudMonoStyle, color = if (seg.isStarred) AmberHud else CyanHud)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(seg.text, style = MaterialTheme.typography.bodyLarge)
                            }
                            Icon(
                                imageVector = if (seg.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "Marker viktig",
                                tint = if (seg.isStarred) AmberHud else SlateMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AmbientAiScreen(
    ambientConfig: AmbientConfig,
    aiConfig: AiConfig,
    isListening: Boolean,
    partialText: String,
    transcriptBuffer: List<String>,
    insights: List<AmbientInsight>,
    isThinking: Boolean,
    onToggleEnabled: () -> Unit,
    onUpdateConfig: (AmbientConfig) -> Unit,
    onRequestSuggestionNow: () -> Unit,
    onAskDirectQuestion: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var directInput by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleEnabled()
    }

    fun toggleWithPerm() {
        val ok = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (ok) onToggleEnabled() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Master Always-Listening Toggle Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (ambientConfig.enabled) EmeraldHud.copy(alpha = 0.14f) else ObsidianCard,
                border = BorderStroke(1.5.dp, if (ambientConfig.enabled) EmeraldHud else HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Hearing,
                                contentDescription = null,
                                tint = if (ambientConfig.enabled) EmeraldHud else CyanHud
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (ambientConfig.enabled) "Alltid-på AI lytter (Aktiv)" else "Alltid-på AI Co-Pilot (Av)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (ambientConfig.enabled) EmeraldHud else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Motor: ${aiConfig.provider.displayName} • ${if (aiConfig.apiKey.isBlank() && aiConfig.provider != AiProviderType.CUSTOM_OPENAI_COMPAT) "Mangler API-nøkkel" else "Klar"}",
                                    style = HudMonoStyle,
                                    color = SlateMuted
                                )
                            }
                        }
                        Switch(
                            checked = ambientConfig.enabled,
                            onCheckedChange = { toggleWithPerm() },
                            modifier = Modifier.testTag("ambient_master_switch")
                        )
                    }

                    if (ambientConfig.enabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (partialText.isNotBlank()) "Hører nå: «$partialText»" else if (isListening) "Lytter alltid – dropper tips, fakta & grov stand-up til brillene…" else "Starter mikrofon…",
                            style = HudMonoStyle,
                            color = EmeraldHud
                        )
                    }

                    if (aiConfig.apiKey.isBlank() && aiConfig.provider == AiProviderType.ANTHROPIC_CLAUDE) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Legg inn Claude API-nøkkel", color = CyanHud)
                        }
                    }
                }
            }
        }

        // Context Profile Selector (General, Family & Kids, Meeting, Travel, Custom)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SITUASJON / MODUS (TILPASSER FORSLAG)", style = HudMonoStyle, color = CyanHud)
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
                Text(ambientConfig.profile.hint, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)

                if (ambientConfig.profile == AmbientContextProfile.CUSTOM) {
                    OutlinedTextField(
                        value = ambientConfig.customContextNote,
                        onValueChange = { onUpdateConfig(ambientConfig.copy(customContextNote = it)) },
                        label = { Text("Beskriv situasjonen (f.eks. «Lager middag» eller «Bilverksted»)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("PROAKTIV FREKVENS (HVOR OFTE AI DROPPER INNSPILL)", style = HudMonoStyle, color = CyanHud)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(6, 12, 20, 35)) { sec ->
                        FilterChip(
                            selected = ambientConfig.suggestionCooldownSec == sec,
                            onClick = { onUpdateConfig(ambientConfig.copy(suggestionCooldownSec = sec)) },
                            label = { Text("${sec}s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldHud.copy(alpha = 0.22f),
                                selectedLabelColor = EmeraldHud
                            ),
                            modifier = Modifier.testTag("ambient_cooldown_${sec}s")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Les forslag høyt (av = kun stille på briller)", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = ambientConfig.speakSuggestions,
                        onCheckedChange = { onUpdateConfig(ambientConfig.copy(speakSuggestions = it)) }
                    )
                }
            }
        }

        // Quick Action Prompts & Direct Ask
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
                            Text("Tips/Fakta/Vits nå")
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                onAskDirectQuestion("Gi meg 1-2 overraskende, ekte og morsomme fakta om det vi nettopp snakket om (eller om et spennende hverdagstema hvis samtalen er tom).")
                            },
                            enabled = !isThinking,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ambient_drop_fakta_button")
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Drop Fakta")
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                onAskDirectQuestion("Kjør en kjapp, skikkelig morsom og litt grov norsk stand-up vits eller vennlig roast om det vi nettopp snakket om!")
                            },
                            enabled = !isThinking,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberHud, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ambient_standup_grov_button")
                        ) {
                            Icon(Icons.Default.SentimentVerySatisfied, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grov Stand-up")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onAskDirectQuestion("Lag en kort, morsom og fantasifull historie basert på det vi nettopp snakket om (eller om en nysgjerrig romrakett og en dinosaur hvis samtalen er tom).")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Historie")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onAskDirectQuestion("Forklar temaet vi snakker om nå på en enkel, spennende måte som også barn forstår.")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Forklar enkelt")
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
                        onValueChange = { directInput = it },
                        placeholder = { Text("Spør om fakta, grov stand-up, historie eller tips…", color = SlateMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (directInput.isNotBlank()) {
                                onAskDirectQuestion(directInput)
                                directInput = ""
                            }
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
                        onClick = {
                            if (directInput.isNotBlank()) {
                                onAskDirectQuestion(directInput)
                                directInput = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = CyanHud)
                    }
                }
            }
        }

        if (isThinking) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = CyanHud, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Claude tenker og sender til brillene…", style = HudMonoStyle, color = CyanHud)
                }
            }
        }

        if (transcriptBuffer.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("SISTE HØRTE SAMTALE", style = HudMonoStyle, color = SlateMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = transcriptBuffer.takeLast(3).joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        items(insights.reversed(), key = { it.id }) { item ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (item.isDirectReply) ObsidianElevated else ObsidianCard,
                border = BorderStroke(1.dp, if (item.isDirectReply) CyanHud else EmeraldHud.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (item.isDirectReply) "SVAR FRA ${item.providerLabel.uppercase()}" else "PROAKTIVT FORSLAG • ${item.providerLabel.uppercase()}",
                            style = HudMonoStyle,
                            color = if (item.isDirectReply) CyanHud else EmeraldHud
                        )
                        Text(item.timeLabel, style = HudMonoStyle, color = SlateMuted)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(item.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
