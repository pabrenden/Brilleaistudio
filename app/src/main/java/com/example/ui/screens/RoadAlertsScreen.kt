package com.example.ui.screens

import android.Manifest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.DatexConfig
import com.example.data.RoadAlertItem
import com.example.data.RoadAlertType
import com.example.data.RoadRadarState
import com.example.hardware.EvenG1MoreGraphics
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

@Composable
fun RoadAlertsScreen(
    radarState: RoadRadarState,
    datexConfig: DatexConfig,
    speedKmh: Int,
    hasLocationPermission: Boolean,
    onStartSensors: () -> Unit,
    onToggleRadar: () -> Unit,
    onRefreshNow: () -> Unit,
    onPushAlertToG1: (RoadAlertItem) -> Unit,
    onSaveDatexConfig: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDatexSetup by remember { mutableStateOf(false) }
    var datexUser by remember(datexConfig.username) { mutableStateOf(datexConfig.username) }
    var datexPass by remember(datexConfig.password) { mutableStateOf(datexConfig.password) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            onStartSensors()
            onRefreshNow()
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            onStartSensors()
        }
    }

    val topAlert = radarState.activeWarning ?: radarState.alerts.firstOrNull()
    val previewBmp = remember(
        speedKmh,
        radarState.currentSpeedLimitKmh,
        topAlert,
        radarState.roadTempC
    ) {
        EvenG1MoreGraphics.renderRoadAlertBmp(
            speedKmh = speedKmh,
            speedLimitKmh = radarState.currentSpeedLimitKmh,
            alertBadge = topAlert?.type?.shortBadge ?: "RADAR KLAR",
            alertTitle = topAlert?.title ?: "Ingen hindringer nært deg",
            distanceMeters = topAlert?.distanceMeters,
            roadTempC = radarState.roadTempC,
            isWarning = radarState.activeWarning != null
        ).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        if (!hasLocationPermission) {
            item {
                Surface(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = CoralAlert.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CoralAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("road_alerts_location_perm")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = CoralAlert)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Gi GPS-tilgang for Fotoboks-radar",
                                style = MaterialTheme.typography.titleSmall,
                                color = CoralAlert
                            )
                            Text(
                                "Trykk her for å aktivere posisjon langs ruten",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }

        // G1 576x136 AR HUD preview
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF020604),
                border = BorderStroke(
                    1.dp,
                    if (radarState.activeWarning != null) AmberHud else EmeraldHud.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (radarState.active) "VEGVESEN-RADAR AKTIV" else "EVEN G1 VEIVARSEL-HUD",
                            style = HudMonoStyle,
                            color = if (radarState.activeWarning != null) AmberHud else EmeraldHud
                        )
                        if (radarState.lastUpdated.isNotBlank()) {
                            Text(
                                text = radarState.lastUpdated,
                                style = HudMonoStyle,
                                color = SlateMuted
                            )
                        }
                    }
                    Image(
                        bitmap = previewBmp,
                        contentDescription = "Vegvesen radar HUD for Even G1",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = radarState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    radarState.error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                    }
                }
            }
        }

        // Controls + Telemetry
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!hasLocationPermission) {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                } else {
                                    onToggleRadar()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (radarState.active) CoralAlert else EmeraldHud,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("toggle_road_radar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (radarState.active) "Stopp Radar" else "Start Veg-Radar")
                        }

                        OutlinedButton(
                            onClick = onRefreshNow,
                            enabled = !radarState.isLoading,
                            border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("refresh_road_radar_button")
                        ) {
                            if (radarState.isLoading) {
                                CircularProgressIndicator(
                                    color = CyanHud,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Oppdater", tint = CyanHud)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Oppdater", color = CyanHud)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryBadge(
                            label = "FARTSGRENSE",
                            value = radarState.currentSpeedLimitKmh?.let { "$it km/t" } ?: "--",
                            accent = CyanHud,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBadge(
                            label = "VEGTEMP",
                            value = radarState.roadTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
                            accent = if (radarState.isSlipperyRisk) AmberHud else EmeraldHud,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBadge(
                            label = "FØRE",
                            value = if (radarState.isSlipperyRisk) "GLATT!" else "NORMALT",
                            accent = if (radarState.isSlipperyRisk) CoralAlert else EmeraldHud,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourcePill("NVDB Fotoboks ✓", EmeraldHud)
                        SourcePill(
                            if (radarState.datexConnected) "DATEX II Veg/Fjell ✓" else "DATEX II: Ikke satt",
                            if (radarState.datexConnected) CyanHud else SlateMuted
                        )
                    }
                }
            }
        }

        // Optional free Statens vegvesen DATEX II login card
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "DATEX II (Vegarbeid, Kø & Fjellovergang)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                "Fotoboks & glatt føre virker uten innlogging. Legg inn gratis DATEX-bruker for sanntids stengte fjelloverganger.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        OutlinedButton(onClick = { showDatexSetup = !showDatexSetup }) {
                            Icon(
                                imageVector = if (showDatexSetup) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Vis eller skjul DATEX-oppsett"
                            )
                        }
                    }

                    if (showDatexSetup) {
                        OutlinedTextField(
                            value = datexUser,
                            onValueChange = { datexUser = it },
                            label = { Text("DATEX II Brukernavn (vegvesen.no/dataportal)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("datex_username_input")
                        )
                        OutlinedTextField(
                            value = datexPass,
                            onValueChange = { datexPass = it },
                            label = { Text("DATEX II Passord") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("datex_password_input")
                        )
                        Button(
                            onClick = {
                                onSaveDatexConfig(datexUser, datexPass)
                                showDatexSetup = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_datex_button")
                        ) {
                            Text("Lagre & Koble til DATEX II")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "NÆRLIGGENDE VARSLER (${radarState.alerts.size})",
                style = HudMonoStyle,
                color = CyanHud
            )
        }

        if (radarState.alerts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (radarState.isLoading) "Søker etter fotobokser og vegvarsler i NVDB…" else "Trykk «Oppdater» eller «Start Veg-Radar» for å hente fotobokser og vegvarsler rundt deg.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(radarState.alerts, key = { it.id }) { item ->
                RoadAlertCard(
                    item = item,
                    onPushToG1 = { onPushAlertToG1(item) }
                )
            }
        }
    }
}

@Composable
private fun TelemetryBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = HudMonoStyle, color = SlateMuted)
            Text(value, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SourcePill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = HudMonoStyle,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun RoadAlertCard(
    item: RoadAlertItem,
    onPushToG1: () -> Unit
) {
    val (icon, accent) = alertVisual(item)
    val distText = if (item.distanceMeters < 1000) {
        "${item.distanceMeters} m"
    } else {
        String.format(Locale.US, "%.1f km", item.distanceMeters / 1000f)
    }

    Surface(
        onClick = onPushToG1,
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(
            width = if (item.distanceMeters <= 800 || item.isClosed) 1.5.dp else 1.dp,
            color = if (item.distanceMeters <= 800 || item.isClosed) accent else HudBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("road_alert_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = item.type.label,
                    tint = accent,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.type.shortBadge,
                        style = HudMonoStyle,
                        color = accent
                    )
                    if (item.roadName.isNotBlank()) {
                        Text(
                            text = "• ${item.roadName}",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (item.detail.isNotBlank()) {
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = distText,
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Vis i Even G1 briller",
                    tint = CyanHud,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun alertVisual(item: RoadAlertItem): Pair<ImageVector, Color> {
    return when (item.type) {
        RoadAlertType.SPEED_CAMERA -> Icons.Default.CameraAlt to AmberHud
        RoadAlertType.SECTION_CONTROL -> Icons.Default.Speed to AmberHud
        RoadAlertType.ROADWORK -> Icons.Default.Construction to CoralAlert
        RoadAlertType.MOUNTAIN_PASS -> Icons.Default.Landscape to if (item.isClosed) CoralAlert else CyanHud
        RoadAlertType.SLIPPERY_ROAD -> Icons.Default.AcUnit to CyanHud
        RoadAlertType.QUEUE_INCIDENT -> Icons.Default.Traffic to CoralAlert
    }
}
