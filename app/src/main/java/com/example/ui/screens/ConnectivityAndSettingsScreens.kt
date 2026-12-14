package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiConfig
import com.example.data.AiProviderType
import com.example.data.DiscoveredDevice
import com.example.data.ExternalDisplayInfo
import com.example.data.FlicAction
import com.example.data.FlicGesture
import com.example.data.FlicMapping
import com.example.data.HudSettings
import com.example.hardware.FlicEventBus
import com.example.hardware.FlicLastEvent
import com.example.hardware.FlicSignalLog
import com.example.hardware.G1ConnectionStatus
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
fun FlicHubScreen(
    mapping: FlicMapping,
    lastEvent: FlicLastEvent?,
    recentLogs: List<FlicSignalLog>,
    g1Status: G1ConnectionStatus,
    onSaveMapping: (FlicMapping) -> Unit,
    onTestGesture: (FlicGesture) -> Unit,
    onOpenBleScanner: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.flic_hub_visual_1797092512419),
                    contentDescription = "Flic-knapp illustrasjon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (g1Status.flicConnectedName != null) {
                            "Flic tilkoblet: ${g1Status.flicConnectedName}"
                        } else {
                            "Flic Universell Bro"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanHud
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Kobles direkte via Flic-appen (Send Intent), BLE GATT eller G1 brille-touch.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = lastEvent?.let { "Siste signal: ${it.gesture.label} (${it.source})" }
                            ?: "Venter på Flic-trykk…",
                        style = HudMonoStyle,
                        color = EmeraldHud
                    )
                }
            }
        }

        // Universal 1-Button Flic Quick-Guide Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.2.dp, CyanHud.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("1-KNAPPS KONTROLL OVER HELE APPEN", style = HudMonoStyle, color = CyanHud)
                Text(
                    "Med standardoppsett (Neste / Aktiver / Hurtigmeny) styrer én Flic-knapp hele telefonen og brillene:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text("• 1x Trykk: Bla til neste valg / side / steg / tips", style = HudMonoStyle, color = CyanHud)
                Text("• 2x Dobbelt: Åpne valgt / Start-Stopp / Les høyt", style = HudMonoStyle, color = EmeraldHud)
                Text("• Hold inne: Åpner organisert 2-nivå Hurtigmeny (5 kategorier + Tilbake til Meny)", style = HudMonoStyle, color = AmberHud)
                Text(
                    "Se alltid Flic-linjen nederst på skjermen for hva 1x, 2x og Hold gjør i funksjonen du er inne i.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
            }
        }

        // Flic App "Send Intent" Copyable Setup Guide
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.2.dp, EmeraldHud.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Oppskrift i Flic-appen (Send Intent)", style = MaterialTheme.typography.titleMedium, color = EmeraldHud)
                Text(
                    "I Flic-appen: Velg knappen → Click / Double / Hold → Add Action → «Send Intent». Sett Type = Broadcast og Pakkenavn (eller la være blank):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )

                CopyableIntentRow(
                    label = "Pakkenavn (Target)",
                    value = "com.aistudio.lenslink.vkmqrx",
                    onCopy = {
                        clipboard.setText(AnnotatedString(it))
                        onCopiedNotice("Kopierte pakkenavn!")
                    }
                )
                CopyableIntentRow(
                    label = "1x Trykk (Action)",
                    value = FlicEventBus.ACTION_FLIC_SINGLE,
                    onCopy = {
                        clipboard.setText(AnnotatedString(it))
                        onCopiedNotice("Kopierte 1x Action!")
                    }
                )
                CopyableIntentRow(
                    label = "2x Dobbelt (Action)",
                    value = FlicEventBus.ACTION_FLIC_DOUBLE,
                    onCopy = {
                        clipboard.setText(AnnotatedString(it))
                        onCopiedNotice("Kopierte 2x Action!")
                    }
                )
                CopyableIntentRow(
                    label = "Hold inne (Action)",
                    value = FlicEventBus.ACTION_FLIC_HOLD,
                    onCopy = {
                        clipboard.setText(AnnotatedString(it))
                        onCopiedNotice("Kopierte Hold Action!")
                    }
                )
            }
        }

        Button(
            onClick = onOpenBleScanner,
            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.BluetoothSearching, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Søk etter fysisk Flic-knapp via Bluetooth")
        }

        FlicActionSelectorCard(
            title = "1x Enkelttrykk",
            selectedAction = mapping.singleClick,
            onSelect = { onSaveMapping(mapping.copy(singleClick = it)) },
            onTest = { onTestGesture(FlicGesture.SINGLE_CLICK) }
        )

        FlicActionSelectorCard(
            title = "2x Dobbeltklikk",
            selectedAction = mapping.doubleClick,
            onSelect = { onSaveMapping(mapping.copy(doubleClick = it)) },
            onTest = { onTestGesture(FlicGesture.DOUBLE_CLICK) }
        )

        FlicActionSelectorCard(
            title = "Hold inne (Langt trykk)",
            selectedAction = mapping.hold,
            onSelect = { onSaveMapping(mapping.copy(hold = it)) },
            onTest = { onTestGesture(FlicGesture.HOLD) }
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bruk telefonens volumknapper som Flic", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Nyttig hvis Flic er satt til Media/Volum eller til rask enhåndstesting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
                Switch(
                    checked = mapping.volumeButtonsAsFlic,
                    onCheckedChange = { onSaveMapping(mapping.copy(volumeButtonsAsFlic = it)) }
                )
            }
        }

        if (recentLogs.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SANNTID FLIC SIGNALLOGG", style = HudMonoStyle, color = CyanHud)
                    recentLogs.take(6).forEach { log ->
                        Text(
                            text = "[${log.time}] ${log.gesture.label} • ${log.source} ${if (log.detail.isNotBlank()) "(${log.detail})" else ""}",
                            style = HudMonoStyle,
                            color = EmeraldHud
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableIntentRow(
    label: String,
    value: String,
    onCopy: (String) -> Unit
) {
    Surface(
        onClick = { onCopy(value) },
        shape = RoundedCornerShape(12.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, HudBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                Text(value, style = HudMonoStyle, color = CyanHud)
            }
            Icon(Icons.Default.ContentCopy, contentDescription = "Kopier $label", tint = EmeraldHud, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FlicActionSelectorCard(
    title: String,
    selectedAction: FlicAction,
    onSelect: (FlicAction) -> Unit,
    onTest: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, HudBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CyanHud)
                OutlinedButton(onClick = onTest) {
                    Text("Test", style = HudMonoStyle)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(selectedAction.description, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FlicAction.entries) { action ->
                    FilterChip(
                        selected = selectedAction == action,
                        onClick = { onSelect(action) },
                        label = { Text(action.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldHud.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldHud
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun DevicesScreen(
    isScanning: Boolean,
    bleStatusMessage: String,
    g1Status: G1ConnectionStatus,
    devices: List<DiscoveredDevice>,
    externalDisplays: List<ExternalDisplayInfo>,
    hasBlePermissions: Boolean,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onAutoConnectBonded: () -> Unit,
    onConnectDevice: (DiscoveredDevice) -> Unit,
    onDisconnectAll: () -> Unit,
    onRefreshDisplays: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val neededPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val bleGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_SCAN] == true &&
                results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (bleGranted) {
            onStartScan()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.glasses_link_visual_1797092512300),
                        contentDescription = "Tilkobling mellom briller og telefon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Even Realities G1 & Ekstern Brilleskjerm",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanHud
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bleStatusMessage,
                        style = HudMonoStyle,
                        color = EmeraldHud
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArmBadge(
                            label = "G1 Venstre (L)",
                            connected = g1Status.leftConnected,
                            name = g1Status.leftName,
                            modifier = Modifier.weight(1f)
                        )
                        ArmBadge(
                            label = "G1 Høyre (R)",
                            connected = g1Status.rightConnected,
                            name = g1Status.rightName,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (g1Status.autoReconnectActive || g1Status.lastAckHex != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Bakgrunnssikring: ${if (g1Status.autoReconnectActive) "PÅ" else "AV"} (Gjenoppkoblinger: ${g1Status.reconnectCount}) • ${g1Status.lastAckHex.orEmpty()}",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (isScanning) {
                                onStopScan()
                            } else if (hasBlePermissions) {
                                onStartScan()
                            } else {
                                blePermissionLauncher.launch(neededPermissions)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ble_scan_button")
                    ) {
                        Icon(
                            if (isScanning) Icons.Default.BluetoothSearching else Icons.Default.Bluetooth,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isScanning) "Stopp skann" else "Skann G1 / Flic BLE")
                    }

                    if (g1Status.anyGlassesConnected || g1Status.flicConnectedName != null) {
                        OutlinedButton(
                            onClick = onDisconnectAll,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Koble fra")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onAutoConnectBonded,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Auto-koble")
                        }
                    }
                }

                // Battery optimization / background stability card
                Surface(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.BatterySaver, contentDescription = null, tint = EmeraldHud)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hold Bluetooth aktiv i bakgrunn / tastelås", style = MaterialTheme.typography.titleSmall, color = EmeraldHud)
                            Text(
                                "Tjenesten kjører aktivt i bakgrunnen. Trykk her for å sette LensLink til «Ubegrenset» batteribruk hvis telefonen sover.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }

        // External DisplayPort / Miracast Displays
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tv, contentDescription = null, tint = AmberHud)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kablede / Trådløse HUD-skjermer", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = onRefreshDisplays) {
                            Text("Oppdater", style = HudMonoStyle)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (externalDisplays.isEmpty()) {
                        Text(
                            "Ingen USB-C/DisplayPort- eller Miracast-briller oppdaget akkurat nå. Even G1 kobles til via BLE nedenfor.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    } else {
                        externalDisplays.forEach { d ->
                            Text(
                                "Aktiv HUD-skjerm: ${d.name} (${d.width}x${d.height})",
                                style = HudMonoStyle,
                                color = EmeraldHud
                            )
                        }
                    }
                }
            }
        }

        if (devices.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Trykk «Skann G1 / Flic BLE» for å finne Even Realities G1 (Venstre & Høyre arm) og Flic-knapper i nærheten.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(devices, key = { it.address }) { dev ->
                Surface(
                    onClick = { onConnectDevice(dev) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (dev.isConnected) ObsidianElevated else ObsidianCard,
                    border = BorderStroke(
                        1.dp,
                        when {
                            dev.isConnected -> EmeraldHud
                            dev.isGlassesLikely -> CyanHud.copy(alpha = 0.6f)
                            dev.isFlicLikely -> AmberHud.copy(alpha = 0.6f)
                            else -> HudBorder
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                dev.isConnected -> Icons.Default.BluetoothConnected
                                dev.isFlicLikely -> Icons.Default.RadioButtonChecked
                                else -> Icons.Default.Bluetooth
                            },
                            contentDescription = null,
                            tint = when {
                                dev.isConnected -> EmeraldHud
                                dev.isFlicLikely -> AmberHud
                                else -> CyanHud
                            }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = buildString {
                                    append(dev.address)
                                    append(" • ${dev.rssi} dBm")
                                    if (dev.isGlassesLikely) append(" • BRILLER")
                                    if (dev.isFlicLikely) append(" • FLIC")
                                },
                                style = HudMonoStyle,
                                color = SlateMuted
                            )
                        }
                        if (dev.isConnected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Tilkoblet", tint = EmeraldHud)
                        } else {
                            Text("KOBLE TIL", style = HudMonoStyle, color = CyanHud)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArmBadge(
    label: String,
    connected: Boolean,
    name: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (connected) EmeraldHud.copy(alpha = 0.15f) else ObsidianElevated,
        border = BorderStroke(1.dp, if (connected) EmeraldHud else HudBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = HudMonoStyle, color = if (connected) EmeraldHud else SlateMuted)
            Text(
                text = name ?: (if (connected) "Tilkoblet" else "Ikke koblet"),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SettingsScreen(
    aiConfig: AiConfig,
    hudSettings: HudSettings,
    onSaveAiConfig: (AiConfig) -> Unit,
    onSaveHudSettings: (HudSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var provider by remember(aiConfig) { mutableStateOf(aiConfig.provider) }
    var apiKey by remember(aiConfig) { mutableStateOf(aiConfig.apiKey) }
    var modelName by remember(aiConfig) { mutableStateOf(aiConfig.modelName) }
    var customBaseUrl by remember(aiConfig) { mutableStateOf(aiConfig.customBaseUrl) }
    var systemPrompt by remember(aiConfig) { mutableStateOf(aiConfig.systemPrompt) }
    var ttsEnabled by remember(aiConfig) { mutableStateOf(aiConfig.ttsEnabled) }
    var speechLocale by remember(aiConfig) { mutableStateOf(aiConfig.speechLocaleTag) }
    var showApiKey by remember { mutableStateOf(false) }

    val modelPresets = remember(provider) {
        when (provider) {
            AiProviderType.OPENAI_CHATGPT -> listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini")
            AiProviderType.ANTHROPIC_CLAUDE -> listOf(
                "claude-sonnet-4-20250514",
                "claude-3-5-haiku-latest",
                "claude-3-7-sonnet-latest"
            )
            AiProviderType.CUSTOM_OPENAI_COMPAT -> listOf("llama-3.3-70b-versatile", "llama3.2", "mistral-small-latest")
            AiProviderType.DEMO_LOCAL -> listOf("demo-hud-v1")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = CyanHud)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Legg inn din egen AI (ChatGPT / Claude)", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Velg leverandør og legg inn din personlige API-nøkkel lokalt på telefonen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiProviderType.entries) { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = {
                                provider = p
                                modelName = p.defaultModel
                                if (p == AiProviderType.CUSTOM_OPENAI_COMPAT && customBaseUrl.isBlank()) {
                                    customBaseUrl = p.defaultBaseUrl
                                }
                            },
                            label = { Text(p.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanHud.copy(alpha = 0.22f),
                                selectedLabelColor = CyanHud
                            )
                        )
                    }
                }

                if (provider != AiProviderType.DEMO_LOCAL) {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = {
                            Text(
                                when (provider) {
                                    AiProviderType.OPENAI_CHATGPT -> "OpenAI API-nøkkel (sk-…)"
                                    AiProviderType.ANTHROPIC_CLAUDE -> "Anthropic API-nøkkel (sk-ant-…)"
                                    else -> "API-nøkkel (valgfri for lokal Ollama)"
                                }
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Vis eller skjul API-nøkkel"
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanHud,
                            unfocusedBorderColor = HudBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_api_key_input")
                    )

                    if (provider == AiProviderType.CUSTOM_OPENAI_COMPAT) {
                        OutlinedTextField(
                            value = customBaseUrl,
                            onValueChange = { customBaseUrl = it },
                            label = { Text("Base-URL (f.eks. Groq, OpenRouter eller lokal Ollama)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanHud,
                                unfocusedBorderColor = HudBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Hurtigvalg modell", style = HudMonoStyle, color = SlateMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(modelPresets) { preset ->
                            FilterChip(
                                selected = modelName == preset,
                                onClick = { modelName = preset },
                                label = { Text(preset, style = HudMonoStyle) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Modell-ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("AI-instruksjon for smartbriller") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Les AI-svar høyt (TTS)", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = ttsEnabled, onCheckedChange = { ttsEnabled = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = speechLocale == "nb-NO",
                        onClick = { speechLocale = "nb-NO" },
                        label = { Text("Norsk tale (nb-NO)") }
                    )
                    FilterChip(
                        selected = speechLocale == "en-US",
                        onClick = { speechLocale = "en-US" },
                        label = { Text("English (en-US)") }
                    )
                }

                Button(
                    onClick = {
                        onSaveAiConfig(
                            aiConfig.copy(
                                provider = provider,
                                apiKey = apiKey.trim(),
                                modelName = modelName.trim().ifBlank { provider.defaultModel },
                                customBaseUrl = customBaseUrl.trim(),
                                systemPrompt = systemPrompt.trim(),
                                ttsEnabled = ttsEnabled,
                                speechLocaleTag = speechLocale
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_save_ai_button")
                ) {
                    Text("Lagre AI-innstillinger")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Even G1 Grafikk & Brille-Styring", style = MaterialTheme.typography.titleMedium, color = EmeraldHud)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Grafiske BMP-piler, meny & spill (576×136)", style = MaterialTheme.typography.bodyLarge)
                        Text("Sender 1-bit BMP-grafikk (0x15) i stedet for ren tekst", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = hudSettings.useG1BmpGraphics,
                        onCheckedChange = { onSaveHudSettings(hudSettings.copy(useG1BmpGraphics = it)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sort glass / grønn tekst (Inverter G1-BMP)", style = MaterialTheme.typography.bodyLarge)
                        Text("Slå på så bakgrunnen er gjennomsiktig og kun tekst/ikoner lyser grønt", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = hudSettings.invertG1Bmp,
                        onCheckedChange = { onSaveHudSettings(hudSettings.copy(invertG1Bmp = it)) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Styr Brille-Meny via G1 TouchBar", style = MaterialTheme.typography.bodyLarge)
                        Text("Dobbeltrykk åpner Brille-Meny; V-trykk flytter; H-trykk åpner app", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(
                        checked = hudSettings.g1TouchNavigation,
                        onCheckedChange = { onSaveHudSettings(hudSettings.copy(g1TouchNavigation = it)) }
                    )
                }
            }
        }
    }
}
