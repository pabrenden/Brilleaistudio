package com.example.ui.screens

import android.Manifest
import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.AgentWebhookEvent
import com.example.data.CalendarEventItem
import com.example.data.LiveTickerSnapshot
import com.example.data.MirroredNotification
import com.example.data.NotificationFilterConfig
import com.example.data.PowerPriceSnapshot
import com.example.hardware.EvenG1MoreGraphics
import com.example.hardware.G1ConnectionStatus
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlanceDashboardScreen(
    phoneBatteryPct: Int,
    g1Status: G1ConnectionStatus,
    ticker: LiveTickerSnapshot,
    power: PowerPriceSnapshot,
    nextCalendarEvent: CalendarEventItem?,
    unreadNotifs: Int,
    latestAgentEvent: AgentWebhookEvent?,
    onRefreshGlance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clockStr = remember(ticker.updatedAt, power.updatedAt, unreadNotifs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val dateStr = remember(clockStr) {
        SimpleDateFormat("EEE dd. MMM", Locale("nb", "NO")).format(Date())
    }
    val weatherLine = "${ticker.tempCelsius} ${ticker.weatherDesc}".take(16)
    val powerLine = power.currentOreKwh?.let { "${it.toInt()} øre/kWh" } ?: "-- øre"
    val nextLine = nextCalendarEvent?.let {
        "${it.timeRangeLabel} ${it.title} (${if (it.minutesUntilStart <= 0) "NÅ" else "om ${it.minutesUntilStart}m"})"
    } ?: "Ingen avtaler neste 24t"

    val bmp = remember(clockStr, phoneBatteryPct, g1Status.leftBatteryPct, g1Status.rightBatteryPct, weatherLine, powerLine, nextLine, unreadNotifs) {
        EvenG1MoreGraphics.renderGlanceBmp(
            clockText = clockStr,
            dateText = dateStr,
            phoneBatPct = phoneBatteryPct,
            g1LeftBatPct = g1Status.leftBatteryPct,
            g1RightBatPct = g1Status.rightBatteryPct,
            weatherLine = weatherLine,
            powerLine = powerLine,
            nextEventLine = nextLine,
            unreadNotifs = unreadNotifs
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF020604),
            border = BorderStroke(1.2.dp, EmeraldHud.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("GLANCE DASHBORD (EVEN G1 576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(
                    bitmap = bmp,
                    contentDescription = "Glance dashbord brillegrafikk",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        Button(
            onClick = onRefreshGlance,
            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Oppdater alt & Send til Briller (Flic 1x)")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlanceMetricTile("BATTERI", "Mob $phoneBatteryPct% • G1 ${g1Status.leftBatteryPct ?: "--"}%/${g1Status.rightBatteryPct ?: "--"}%", CyanHud, Modifier.weight(1f))
            GlanceMetricTile("STRØM (${power.region.code})", powerLine, AmberHud, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlanceMetricTile("VÆR", weatherLine, EmeraldHud, Modifier.weight(1f))
            GlanceMetricTile("VARSLER", "$unreadNotifs uleste", CyanHud, Modifier.weight(1f))
        }

        GlanceMetricTile("NESTE AVTALE", nextLine, EmeraldHud, Modifier.fillMaxWidth())
        if (latestAgentEvent != null) {
            GlanceMetricTile("KODE-AGENT", "${latestAgentEvent.title}: ${latestAgentEvent.detail}", AmberHud, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun GlanceMetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, HudBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = HudMonoStyle, color = accent)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun NotificationsMirrorScreen(
    isServiceEnabled: Boolean,
    isServiceConnected: Boolean,
    filterConfig: NotificationFilterConfig,
    notifications: List<MirroredNotification>,
    onUpdateFilter: (NotificationFilterConfig) -> Unit,
    onGenerateAiReply: (MirroredNotification) -> Unit,
    onSendReply: (key: String, reply: String) -> Unit,
    onPushNotifToG1: (MirroredNotification) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, if (isServiceEnabled) EmeraldHud.copy(alpha = 0.5f) else AmberHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = if (isServiceEnabled) EmeraldHud else AmberHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isServiceEnabled) "Varslingstilgang aktiv (${if (isServiceConnected) "Tilkoblet" else "Klar"})"
                            else "Gi varslingstilgang for brillespeiling",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (!isServiceEnabled) {
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberHud, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Åpne Varslingstilgang i Innstillinger")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Send nye varsler automatisk til G1", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = filterConfig.autoPushToG1, onCheckedChange = { onUpdateFilter(filterConfig.copy(autoPushToG1 = it)) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FilterToggleMini("SMS", filterConfig.allowSms) { onUpdateFilter(filterConfig.copy(allowSms = it)) }
                        FilterToggleMini("Chat", filterConfig.allowMessaging) { onUpdateFilter(filterConfig.copy(allowMessaging = it)) }
                        FilterToggleMini("E-post", filterConfig.allowEmail) { onUpdateFilter(filterConfig.copy(allowEmail = it)) }
                        FilterToggleMini("Anrop", filterConfig.allowCalls) { onUpdateFilter(filterConfig.copy(allowCalls = it)) }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SISTE VARSLER (${notifications.size})", style = HudMonoStyle, color = CyanHud)
                if (notifications.isNotEmpty()) {
                    OutlinedButton(onClick = onClearHistory) { Text("Tøm") }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Ingen fangede varsler ennå. Når SMS, WhatsApp, Messenger eller anrop kommer inn, vises de her og på Even G1.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(notifications, key = { it.key }) { item ->
                var customReply by remember(item.key, item.aiSuggestedReply) {
                    mutableStateOf(item.aiSuggestedReply.orEmpty())
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.appLabel} • ${item.senderTitle}", style = HudMonoStyle, color = CyanHud)
                            Text(item.timeLabel, style = HudMonoStyle, color = SlateMuted)
                        }
                        Text(item.messageText, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onPushNotifToG1(item) }, modifier = Modifier.weight(1f)) {
                                Text("Vis i Briller")
                            }
                            Button(
                                onClick = { onGenerateAiReply(item) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI-svar")
                            }
                        }
                        if (item.canDirectReply) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = customReply,
                                    onValueChange = { customReply = it },
                                    label = { Text("Hurtigsvar") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { if (customReply.isNotBlank()) onSendReply(item.key, customReply) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg)
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = "Send svar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterToggleMini(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = HudMonoStyle, color = if (checked) EmeraldHud else SlateMuted)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
fun CalendarHudScreen(
    hasPermission: Boolean,
    events: List<CalendarEventItem>,
    onRefreshCalendar: () -> Unit,
    onPushEventToG1: (CalendarEventItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onRefreshCalendar()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = CyanHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kalender & Neste Avtale (24t)", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                    }
                    Button(
                        onClick = {
                            if (hasPermission) onRefreshCalendar() else launcher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasPermission) "Oppdater Kalender & Send Neste til G1" else "Gi Kalendertilgang")
                    }
                }
            }
        }

        if (events.isEmpty()) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (hasPermission) "Ingen kalenderavtaler funnet de neste 24 timene." else "Trykk «Gi Kalendertilgang» for å vise avtaler i brillene.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(events, key = { "${it.id}_${it.startMs}" }) { ev ->
                Surface(
                    onClick = { onPushEventToG1(ev) },
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ev.timeRangeLabel, style = HudMonoStyle, color = EmeraldHud)
                            Text(
                                if (ev.minutesUntilStart <= 0) "PÅGÅR NÅ" else "Om ${ev.minutesUntilStart} min",
                                style = HudMonoStyle,
                                color = AmberHud
                            )
                        }
                        Text(ev.title, style = MaterialTheme.typography.titleMedium)
                        if (ev.location.isNotBlank()) {
                            Text(ev.location, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgentWebhookScreen(
    serverState: TvSubtitleServerState,
    events: List<AgentWebhookEvent>,
    onToggleServer: () -> Unit,
    onSendTestWebhook: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val curlCmd = "curl -X POST http://${serverState.localIp}:${serverState.port}/agent " +
        "-H \"Content-Type: application/json\" " +
        "-d '{\"title\":\"Claude Code\",\"status\":\"FERDIG\",\"detail\":\"Bygg OK - trenger godkjenning\"}'"

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Terminal, contentDescription = null, tint = CyanHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Claude / Kode-Agent Webhook HUD", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                    }
                    Text(
                        "Status: ${serverState.lastSenderNote} • IP: ${serverState.localIp}:${serverState.port}",
                        style = HudMonoStyle,
                        color = if (serverState.isServerRunning) EmeraldHud else AmberHud
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleServer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (serverState.isServerRunning) AmberHud else EmeraldHud,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (serverState.isServerRunning) "Stopp Lytter" else "Start Webhook (8765)")
                        }
                        OutlinedButton(onClick = onSendTestWebhook) {
                            Text("Test")
                        }
                    }
                    Surface(
                        onClick = {
                            clipboard.setText(AnnotatedString(curlCmd))
                            onCopiedNotice("Kopierte curl-kommando!")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(curlCmd, style = HudMonoStyle, color = CyanHud, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ContentCopy, contentDescription = "Kopier curl", tint = EmeraldHud)
                        }
                    }
                }
            }
        }

        items(events, key = { it.id }) { ev ->
            Surface(shape = RoundedCornerShape(14.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ev.title} [${ev.status}]", style = HudMonoStyle, color = EmeraldHud)
                        Text(ev.timeLabel, style = HudMonoStyle, color = SlateMuted)
                    }
                    Text(ev.detail, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
