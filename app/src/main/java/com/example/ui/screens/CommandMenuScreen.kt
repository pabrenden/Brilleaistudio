package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiConfig
import com.example.data.AiProviderType
import com.example.data.HudSettings
import com.example.hardware.G1ConnectionStatus
import com.example.hardware.HudProjectionPayload
import com.example.ui.AppRoute
import com.example.ui.components.GlassesHudPreviewCard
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

@Composable
fun CommandMenuScreen(
    destinations: List<AppRoute>,
    focusedIndex: Int,
    aiConfig: AiConfig,
    g1Status: G1ConnectionStatus,
    hudPayload: HudProjectionPayload,
    hudSettings: HudSettings,
    glassesMenuOpen: Boolean,
    onToggleGlassesMenu: () -> Unit,
    onSelectDestination: (AppRoute) -> Unit,
    onOpenHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(focusedIndex) {
        if (focusedIndex in destinations.indices) {
            gridState.animateScrollToItem(focusedIndex + 3)
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 158.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeroCommandBanner(
                aiConfig = aiConfig,
                g1Status = g1Status,
                onOpenAiSettings = { onSelectDestination(AppRoute.SETTINGS) }
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            GlassesHudPreviewCard(
                payload = hudPayload,
                settings = hudSettings,
                onOpenFullHud = onOpenHud
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "KOMMANDOMENY",
                    style = HudMonoStyle,
                    color = CyanHud
                )
                Surface(
                    onClick = onToggleGlassesMenu,
                    shape = RoundedCornerShape(50),
                    color = if (glassesMenuOpen) EmeraldHud else ObsidianElevated,
                    border = BorderStroke(1.dp, if (glassesMenuOpen) EmeraldHud else CyanHud.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("toggle_glasses_menu_pill")
                ) {
                    Text(
                        text = if (glassesMenuOpen) "LUKK BRILLE-MENY" else "BRILLE-MENY (HUD)",
                        style = HudMonoStyle,
                        color = if (glassesMenuOpen) ObsidianBg else CyanHud,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        itemsIndexed(destinations) { index, route ->
            val isFocused = index == focusedIndex
            val meta = routeVisualMeta(route, aiConfig)
            MenuCommandCard(
                route = route,
                icon = meta.icon,
                accent = meta.accent,
                badgeText = meta.badge,
                isFlicFocused = isFocused,
                onClick = { onSelectDestination(route) }
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeroCommandBanner(
    aiConfig: AiConfig,
    g1Status: G1ConnectionStatus,
    onOpenAiSettings: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(164.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.hud_hero_banner_1797092512048),
                contentDescription = "LensLink smartbriller grafikk",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.94f),
                                ObsidianBg.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CyanHud.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (g1Status.anyGlassesConnected) "EVEN G1 AKTIV" else "LENSLINK OS",
                            style = HudMonoStyle,
                            color = CyanHud,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        onClick = onOpenAiSettings,
                        shape = RoundedCornerShape(50),
                        color = ObsidianElevated.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f))
                    ) {
                        val aiLabel = when {
                            aiConfig.provider == AiProviderType.DEMO_LOCAL -> "DEMO AI"
                            aiConfig.apiKey.isBlank() && aiConfig.provider != AiProviderType.CUSTOM_OPENAI_COMPAT -> "LEGG INN AI"
                            else -> aiConfig.provider.displayName.substringBefore(" ").uppercase()
                        }
                        Text(
                            text = aiLabel,
                            style = HudMonoStyle,
                            color = EmeraldHud,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = "Briller, Nettleser & AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Styr alt håndfritt med én Flic-knapp",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuCommandCard(
    route: AppRoute,
    icon: ImageVector,
    accent: Color,
    badgeText: String,
    isFlicFocused: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isFlicFocused) accent else HudBorder,
        label = "cardBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFlicFocused) 2.dp else 1.dp,
        label = "cardBorderWidth"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (isFlicFocused) ObsidianElevated else ObsidianCard,
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .testTag("menu_card_${route.route}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isFlicFocused) 0.16f else 0.06f),
                            Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = route.title,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (isFlicFocused) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent
                        ) {
                            Text(
                                text = "FLIC VALG",
                                style = HudMonoStyle,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Text(
                            text = badgeText,
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                }

                Column {
                    Text(
                        text = route.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = route.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class RouteVisualMeta(
    val icon: ImageVector,
    val accent: Color,
    val badge: String
)

private fun routeVisualMeta(route: AppRoute, aiConfig: AiConfig): RouteVisualMeta {
    return when (route) {
        AppRoute.GLANCE -> RouteVisualMeta(Icons.Default.Dashboard, EmeraldHud, "GLANCE")
        AppRoute.TRANSIT -> RouteVisualMeta(Icons.Default.DirectionsBus, CyanHud, "ENTUR")
        AppRoute.NOTIFICATIONS -> RouteVisualMeta(Icons.Default.Notifications, AmberHud, "VARSLER")
        AppRoute.CALENDAR -> RouteVisualMeta(Icons.Default.CalendarMonth, EmeraldHud, "MØTER")
        AppRoute.READER -> RouteVisualMeta(Icons.Default.MenuBook, CyanHud, "EPUB/RSS")
        AppRoute.POWER_STOCKS -> RouteVisualMeta(Icons.Default.Bolt, AmberHud, "STRØM/KR")
        AppRoute.FITNESS_HUD -> RouteVisualMeta(Icons.Default.DirectionsRun, EmeraldHud, "LØPING")
        AppRoute.TUNER_METRONOME -> RouteVisualMeta(Icons.Default.MusicNote, CyanHud, "MUSIKK")
        AppRoute.NOISE_MONITOR -> RouteVisualMeta(Icons.Default.GraphicEq, CoralAlert, "dB ALARM")
        AppRoute.QR_TOTP -> RouteVisualMeta(Icons.Default.QrCodeScanner, EmeraldHud, "2FA / QR")
        AppRoute.AGENT_HUB -> RouteVisualMeta(Icons.Default.Terminal, CyanHud, "WEBHOOK")
        AppRoute.CAMERA_VISION -> RouteVisualMeta(Icons.Default.CameraAlt, CyanHud, "SYN / AI")
        AppRoute.ROAD_ALERTS -> RouteVisualMeta(Icons.Default.Traffic, AmberHud, "FOTOBOKS")
        AppRoute.NAVIGATION -> RouteVisualMeta(Icons.Default.Directions, EmeraldHud, "KART HUD")
        AppRoute.BIKE_CAR_HUD -> RouteVisualMeta(Icons.Default.Speed, EmeraldHud, "GPS FART")
        AppRoute.TRANSLATOR -> RouteVisualMeta(Icons.Default.Translate, CyanHud, "SPRÅK")
        AppRoute.STEP_GUIDE -> RouteVisualMeta(Icons.Default.Timer, AmberHud, "STEG")
        AppRoute.MEDIA_HOME -> RouteVisualMeta(Icons.Default.Home, CyanHud, "SMART")
        AppRoute.G1_MIC -> RouteVisualMeta(Icons.Default.GraphicEq, EmeraldHud, "0x0E MIC")
        AppRoute.AMBIENT_AI -> RouteVisualMeta(Icons.Default.Hearing, CyanHud, "G2 → G1")
        AppRoute.MEETING -> RouteVisualMeta(Icons.Default.RecordVoiceOver, AmberHud, "MØTE")
        AppRoute.MINI_APPS -> RouteVisualMeta(Icons.Default.Apps, EmeraldHud, "G1 / G2")
        AppRoute.BROWSER -> RouteVisualMeta(Icons.Default.Language, CyanHud, "WEB")
        AppRoute.AI -> RouteVisualMeta(
            Icons.Default.Mic,
            EmeraldHud,
            if (aiConfig.apiKey.isNotBlank()) "KLAR" else "CLAUDE"
        )
        AppRoute.HUD -> RouteVisualMeta(Icons.Default.Visibility, CyanHud, "OPTIKK")
        AppRoute.TELEPROMPTER -> RouteVisualMeta(Icons.Default.Subtitles, AmberHud, "MANUS")
        AppRoute.CAPTIONS -> RouteVisualMeta(Icons.Default.ClosedCaption, EmeraldHud, "LIVE")
        AppRoute.TV_SUBTITLES -> RouteVisualMeta(Icons.Default.LiveTv, CyanHud, "TV / SRT")
        AppRoute.FLIC -> RouteVisualMeta(Icons.Default.RadioButtonChecked, AmberHud, "1x/2x/H")
        AppRoute.DEVICES -> RouteVisualMeta(Icons.Default.BluetoothConnected, CyanHud, "G1 BLE")
        AppRoute.SETTINGS -> RouteVisualMeta(Icons.Default.Settings, CoralAlert, "API/HUD")
        AppRoute.MENU -> RouteVisualMeta(Icons.Default.Visibility, CyanHud, "MENY")
    }
}
