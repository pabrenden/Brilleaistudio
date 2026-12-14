package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FlicGesture
import com.example.data.FlicMapping
import com.example.data.FlicScreenHints
import com.example.data.HudFilterMode
import com.example.data.HudSettings
import com.example.hardware.FlicLastEvent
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted

@Composable
fun LensLinkTopBar(
    title: String,
    subtitle: String,
    showBack: Boolean,
    onBack: () -> Unit,
    g1Status: G1ConnectionStatus,
    isExternalDisplayActive: Boolean,
    onDevicesClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(ObsidianCard)
                    .border(1.dp, HudBorder, CircleShape)
                    .testTag("top_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Tilbake til meny",
                    tint = CyanHud
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        val connected = g1Status.anyGlassesConnected || isExternalDisplayActive
        Surface(
            onClick = onDevicesClick,
            shape = RoundedCornerShape(50),
            color = if (connected) EmeraldHud.copy(alpha = 0.16f) else ObsidianCard,
            border = BorderStroke(
                1.dp,
                if (connected) EmeraldHud.copy(alpha = 0.7f) else HudBorder
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("glasses_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPulseDot(active = connected)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        g1Status.leftConnected && g1Status.rightConnected -> "G1 L+R"
                        g1Status.anyGlassesConnected -> "G1 BLE"
                        isExternalDisplayActive -> "HUD Skjerm"
                        else -> "Koble briller"
                    },
                    style = HudMonoStyle,
                    color = if (connected) EmeraldHud else CyanHud
                )
            }
        }
    }
}

@Composable
fun StatusPulseDot(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (active) EmeraldHud.copy(alpha = alpha) else AmberHud)
    )
}

@Composable
fun GlassesHudPreviewCard(
    payload: HudProjectionPayload,
    settings: HudSettings,
    onOpenFullHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hudTint = when (settings.filterMode) {
        HudFilterMode.STANDARD -> Color(0xFFEAF3FF)
        HudFilterMode.HUD_CYAN -> CyanHud
        HudFilterMode.HUD_EMERALD -> EmeraldHud
        HudFilterMode.HUD_AMBER -> AmberHud
    }

    Surface(
        onClick = onOpenFullHud,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF03060A),
        border = BorderStroke(1.2.dp, hudTint.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("glasses_hud_preview_card")
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.radialGradient(
                        colors = listOf(hudTint.copy(alpha = 0.11f), Color(0xFF03060A))
                    )
                )
                .padding(14.dp)
                .graphicsLayer {
                    scaleX = if (settings.mirrored) -1f else 1f
                    alpha = settings.brightness.coerceIn(0.35f, 1f)
                }
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Brille-HUD forhåndsvisning",
                            tint = hudTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "BRILLE-VISNING • ${payload.mode.label.uppercase()}",
                            style = HudMonoStyle,
                            color = hudTint
                        )
                    }
                    Text(
                        text = payload.clockText.ifBlank { "LIVE" },
                        style = HudMonoStyle,
                        color = hudTint.copy(alpha = 0.85f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = payload.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = (15 * settings.textScale).coerceIn(13f, 22f).sp
                    ),
                    color = hudTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = payload.bodyText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (13 * settings.textScale).coerceIn(11f, 20f).sp
                    ),
                    color = hudTint.copy(alpha = 0.92f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FlicControlDock(
    mapping: FlicMapping,
    screenHints: FlicScreenHints = FlicScreenHints(
        singleLabel = mapping.singleClick.label,
        doubleLabel = mapping.doubleClick.label,
        holdLabel = mapping.hold.label
    ),
    lastEvent: FlicLastEvent?,
    isListeningVoice: Boolean,
    onTriggerGesture: (FlicGesture) -> Unit,
    onQuickVoiceAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, HudBorder),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.RadioButtonChecked,
                        contentDescription = "Flic status",
                        tint = CyanHud,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (lastEvent != null) {
                            "FLIC: ${lastEvent.gesture.label} (${lastEvent.source})"
                        } else {
                            "FLIC KLAR • Trykk fysisk knapp eller test her"
                        },
                        style = HudMonoStyle,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedVisibility(visible = isListeningVoice) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Lytter",
                            tint = EmeraldHud,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("LYTTER", style = HudMonoStyle, color = EmeraldHud)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlicActionPill(
                    title = "1x Trykk",
                    subtitle = screenHints.singleLabel,
                    accent = CyanHud,
                    onClick = { onTriggerGesture(FlicGesture.SINGLE_CLICK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("flic_single_trigger")
                )
                FlicActionPill(
                    title = "2x Dobbelt",
                    subtitle = screenHints.doubleLabel,
                    accent = EmeraldHud,
                    onClick = { onTriggerGesture(FlicGesture.DOUBLE_CLICK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("flic_double_trigger")
                )
                FlicActionPill(
                    title = "Hold inne",
                    subtitle = screenHints.holdLabel,
                    accent = AmberHud,
                    onClick = { onTriggerGesture(FlicGesture.HOLD) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("flic_hold_trigger")
                )
                Surface(
                    onClick = onQuickVoiceAi,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isListeningVoice) EmeraldHud else ObsidianElevated,
                    border = BorderStroke(1.dp, if (isListeningVoice) EmeraldHud else CyanHud.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .height(52.dp)
                        .width(54.dp)
                        .testTag("flic_dock_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Snakk med AI",
                            tint = if (isListeningVoice) ObsidianBg else CyanHud
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlicActionPill(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
