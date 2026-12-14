package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.NavigationState
import com.example.data.RoadAlertItem
import com.example.data.RoadAlertType
import com.example.data.RoadRadarState
import com.example.data.TravelMode
import com.example.hardware.EvenG1Graphics
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SlateMuted
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private enum class MapViewMode(val label: String) {
    VECTOR_RADAR("Vektor-Kart"),
    OSM_WEB("Gatekart (OSM)")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NavigationScreen(
    navState: NavigationState,
    radarState: RoadRadarState,
    hasLocationPermission: Boolean,
    useG1BmpGraphics: Boolean,
    onToggleG1BmpGraphics: (Boolean) -> Unit,
    onStartSensors: () -> Unit,
    onSearchRoute: (String, TravelMode) -> Unit,
    onSelectTravelMode: (TravelMode) -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onToggleRadar: () -> Unit,
    onRefreshRadar: () -> Unit,
    onOpenFullRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember(navState.destinationQuery) { mutableStateOf(navState.destinationQuery) }
    var mapMode by remember { mutableStateOf(MapViewMode.VECTOR_RADAR) }
    var mapWebView by remember { mutableStateOf<WebView?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            onStartSensors()
            onRefreshRadar()
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            onStartSensors()
        }
    }

    val alertsJson = remember(radarState.alerts) { buildRoadAlertsJson(radarState.alerts) }

    LaunchedEffect(
        mapMode,
        navState.currentLat,
        navState.currentLon,
        navState.destLat,
        navState.destLon,
        navState.routeGeoJsonCoords,
        alertsJson
    ) {
        if (mapMode == MapViewMode.OSM_WEB) {
            mapWebView?.evaluateJavascript(
                "if(window.updateMap){ window.updateMap(${navState.currentLat}, ${navState.currentLon}, ${navState.destLat ?: "null"}, ${navState.destLon ?: "null"}, ${navState.routeGeoJsonCoords}, $alertsJson); }",
                null
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!hasLocationPermission) {
            Surface(
                onClick = {
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                color = AmberHud.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberHud),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = AmberHud)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Trykk for GPS-posisjon i brillene og på kartet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmberHud
                    )
                }
            }
        }

        // Destination Search + Mode
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Hvor vil du gå? (f.eks. Oslo S)", color = SlateMuted) },
            trailingIcon = {
                if (navState.isSearching) {
                    CircularProgressIndicator(
                        color = CyanHud,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    IconButton(onClick = { onSearchRoute(query, navState.travelMode) }) {
                        Icon(Icons.Default.Search, contentDescription = "Finn rute", tint = CyanHud)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchRoute(query, navState.travelMode) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanHud,
                unfocusedBorderColor = HudBorder,
                focusedContainerColor = ObsidianCard,
                unfocusedContainerColor = ObsidianCard
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nav_destination_input")
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(TravelMode.entries) { mode ->
                FilterChip(
                    selected = navState.travelMode == mode,
                    onClick = {
                        onSelectTravelMode(mode)
                        if (query.isNotBlank()) onSearchRoute(query, mode)
                    },
                    label = { Text(mode.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanHud.copy(alpha = 0.22f),
                        selectedLabelColor = CyanHud
                    )
                )
            }

            item {
                FilterChip(
                    selected = radarState.active,
                    onClick = onToggleRadar,
                    label = { Text(if (radarState.active) "Veg-Radar PÅ" else "Veg-Radar AV") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberHud.copy(alpha = 0.22f),
                        selectedLabelColor = AmberHud
                    )
                )
            }

            item {
                FilterChip(
                    selected = useG1BmpGraphics,
                    onClick = { onToggleG1BmpGraphics(!useG1BmpGraphics) },
                    label = { Text(if (useG1BmpGraphics) "G1 Pil-Grafikk" else "G1 Tekst") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldHud.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldHud
                    )
                )
            }

            item {
                OutlinedButton(
                    onClick = {
                        val destUri = if (navState.destLat != null && navState.destLon != null) {
                            Uri.parse("google.navigation:q=${navState.destLat},${navState.destLon}&mode=${navState.travelMode.googleMode}")
                        } else {
                            val encoded = Uri.encode(query.ifBlank { "Oslo" })
                            Uri.parse("geo:${navState.currentLat},${navState.currentLon}?q=$encoded")
                        }
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, destUri)) }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, tint = EmeraldHud, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Google Maps", style = HudMonoStyle, color = EmeraldHud)
                }
            }
        }

        navState.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CoralAlert.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, CoralAlert),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(err, color = CoralAlert, modifier = Modifier.padding(10.dp))
            }
        }

        // G1 Waveguide Graphic HUD Preview (576x136 BMP Arrow + Radar Display)
        val currentStep = navState.steps.getOrNull(navState.currentStepIndex)
        val nearestRoadAlert = radarState.activeWarning ?: radarState.alerts.firstOrNull()
        val g1Bitmap = remember(
            currentStep,
            navState.currentStepIndex,
            navState.steps.size,
            navState.headingDegrees.toInt() / 5,
            navState.speedKmh.toInt(),
            navState.destinationName,
            radarState.currentSpeedLimitKmh,
            nearestRoadAlert,
            radarState.isSlipperyRisk
        ) {
            EvenG1Graphics.renderNavigationBmp(
                arrowSymbol = currentStep?.arrowSymbol ?: "↑",
                instruction = currentStep?.instruction ?: "Søk etter mål for pil-grafikk i brillene",
                distanceMeters = currentStep?.distanceMeters ?: 0,
                stepIndex = navState.currentStepIndex,
                totalSteps = navState.steps.size.coerceAtLeast(1),
                headingDeg = navState.headingDegrees,
                destinationName = navState.destinationName.ifBlank { "Klar" },
                speedKmh = navState.speedKmh.toInt(),
                speedLimitKmh = radarState.currentSpeedLimitKmh,
                nearestAlertBadge = nearestRoadAlert?.type?.shortBadge,
                nearestAlertDistMeters = nearestRoadAlert?.distanceMeters,
                isSlipperyRisk = radarState.isSlipperyRisk
            ).asImageBitmap()
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF020408),
            border = BorderStroke(
                1.5.dp,
                when {
                    radarState.activeWarning != null -> AmberHud
                    navState.isNavigating -> EmeraldHud
                    else -> CyanHud.copy(alpha = 0.55f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Explore, contentDescription = null, tint = CyanHud, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "G1 BRILLE-HUD • ${navState.speedKmh.toInt()} km/t • ${navState.headingDegrees.toInt()}°",
                            style = HudMonoStyle,
                            color = CyanHud
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onStepBack, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Forrige steg", tint = CyanHud)
                        }
                        Text(
                            text = if (navState.steps.isNotEmpty()) "${navState.currentStepIndex + 1}/${navState.steps.size}" else "0/0",
                            style = HudMonoStyle,
                            color = EmeraldHud
                        )
                        IconButton(onClick = onStepForward, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Neste steg", tint = CyanHud)
                        }
                    }
                }

                Image(
                    bitmap = g1Bitmap,
                    contentDescription = "Grafisk G1 navigasjonspil og fotoboksvarsel for briller",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        // Compact Vegvesen-Radar + Speed Limit strip inside same view
        Surface(
            onClick = onOpenFullRadar,
            shape = RoundedCornerShape(14.dp),
            color = ObsidianCard,
            border = BorderStroke(
                1.dp,
                if (radarState.activeWarning != null) AmberHud.copy(alpha = 0.8f) else HudBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nav_integrated_radar_strip")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianElevated,
                    border = BorderStroke(1.5.dp, if (radarState.currentSpeedLimitKmh != null) AmberHud else SlateMuted)
                ) {
                    Text(
                        text = radarState.currentSpeedLimitKmh?.let { "$it" } ?: "--",
                        style = HudMonoStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (radarState.currentSpeedLimitKmh != null) AmberHud else SlateMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val alertHeadline = when {
                        nearestRoadAlert != null -> {
                            val d = if (nearestRoadAlert.distanceMeters < 1000) "${nearestRoadAlert.distanceMeters} m"
                            else String.format(Locale.US, "%.1f km", nearestRoadAlert.distanceMeters / 1000f)
                            "${nearestRoadAlert.type.shortBadge} om $d • ${nearestRoadAlert.title}"
                        }
                        radarState.error != null -> radarState.error
                        else -> radarState.statusMessage
                    }
                    Text(
                        text = alertHeadline,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (radarState.activeWarning != null) AmberHud else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val tempInfo = radarState.roadTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--°C"
                    val slipperyInfo = if (radarState.isSlipperyRisk) " • ❄ GLATT FØRE" else ""
                    Text(
                        text = "Temp $tempInfo$slipperyInfo • Trykk for alle varsler / DATEX",
                        style = HudMonoStyle,
                        color = if (radarState.isSlipperyRisk) CoralAlert else SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRefreshRadar,
                    modifier = Modifier.size(32.dp)
                ) {
                    if (radarState.isLoading) {
                        CircularProgressIndicator(color = CyanHud, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Oppdater Vegvesen-radar", tint = CyanHud, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Map View Selector + Interactive Map Canvas / OSM WebView
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MapViewMode.entries.forEach { mode ->
                FilterChip(
                    selected = mapMode == mode,
                    onClick = { mapMode = mode },
                    label = { Text(mode.label, style = HudMonoStyle) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanHud.copy(alpha = 0.22f),
                        selectedLabelColor = CyanHud
                    )
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = String.format("%.4f, %.4f", navState.currentLat, navState.currentLon),
                style = HudMonoStyle,
                color = SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF060B12))
        ) {
            if (mapMode == MapViewMode.VECTOR_RADAR) {
                NativeRouteRadarMap(
                    navState = navState,
                    roadAlerts = radarState.alerts,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.userAgentString = "LensLinkAndroidApp/1.0 (Android)"
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript(
                                        "if(window.updateMap){ window.updateMap(${navState.currentLat}, ${navState.currentLon}, ${navState.destLat ?: "null"}, ${navState.destLon ?: "null"}, ${navState.routeGeoJsonCoords}, $alertsJson); }",
                                        null
                                    )
                                }
                            }
                            loadDataWithBaseURL(
                                "https://lenslink.local",
                                buildLeafletHtml(navState.currentLat, navState.currentLon),
                                "text/html",
                                "utf-8",
                                null
                            )
                            mapWebView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun NativeRouteRadarMap(
    navState: NavigationState,
    roadAlerts: List<RoadAlertItem>,
    modifier: Modifier = Modifier
) {
    val routePoints = remember(navState.routeGeoJsonCoords) {
        parseGeoJsonLonLat(navState.routeGeoJsonCoords)
    }

    Box(modifier = modifier.background(Color(0xFF050A12))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Tactical grid
            val step = 56f
            var x = 0f
            while (x < w) {
                drawLine(Color(0xFF132238), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < h) {
                drawLine(Color(0xFF132238), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                y += step
            }

            // Collect bounding box of GPS + route + dest
            val allLat = mutableListOf(navState.currentLat)
            val allLon = mutableListOf(navState.currentLon)
            routePoints.forEach { (lon, lat) ->
                allLon.add(lon)
                allLat.add(lat)
            }
            if (navState.destLat != null && navState.destLon != null) {
                allLat.add(navState.destLat)
                allLon.add(navState.destLon)
            }

            val minLat = allLat.minOrNull() ?: navState.currentLat
            val maxLat = allLat.maxOrNull() ?: navState.currentLat
            val minLon = allLon.minOrNull() ?: navState.currentLon
            val maxLon = allLon.maxOrNull() ?: navState.currentLon

            val latSpan = (maxLat - minLat).coerceAtLeast(0.004)
            val lonSpan = (maxLon - minLon).coerceAtLeast(0.006)
            val pad = 42f

            fun toScreen(lat: Double, lon: Double): Offset {
                val nx = ((lon - minLon) / lonSpan).toFloat().coerceIn(0f, 1f)
                val ny = (1f - ((lat - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
                return Offset(pad + nx * (w - pad * 2f), pad + ny * (h - pad * 2f))
            }

            // Draw route polyline
            if (routePoints.size >= 2) {
                val path = Path()
                routePoints.forEachIndexed { i, (lon, lat) ->
                    val pt = toScreen(lat, lon)
                    if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = path,
                    color = CyanHud.copy(alpha = 0.28f),
                    style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = CyanHud,
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            } else {
                // Draw radar rings centered around user when idle
                val center = Offset(w / 2f, h / 2f)
                listOf(60f, 120f, 180f).forEach { r ->
                    drawCircle(CyanHud.copy(alpha = 0.16f), radius = r, center = center, style = Stroke(width = 1.5f))
                }
            }

            // Draw step waypoints
            navState.steps.forEachIndexed { idx, s ->
                val pt = toScreen(s.lat, s.lon)
                val isActive = idx == navState.currentStepIndex
                drawCircle(
                    color = if (isActive) AmberHud else CyanHud.copy(alpha = 0.7f),
                    radius = if (isActive) 11f else 5f,
                    center = pt
                )
            }

            // Destination beacon
            if (navState.destLat != null && navState.destLon != null) {
                val dPt = toScreen(navState.destLat, navState.destLon)
                drawCircle(EmeraldHud.copy(alpha = 0.25f), radius = 22f, center = dPt)
                drawCircle(EmeraldHud, radius = 10f, center = dPt)
            }

            // Draw nearby road alerts (Fotoboks, Vegarbeid, Fjellovergang, Glatt) inside map bounds
            roadAlerts.take(15).forEach { alert ->
                val nx = ((alert.lon - minLon) / lonSpan).toFloat()
                val ny = (1f - ((alert.lat - minLat) / latSpan).toFloat())
                if (nx in -0.05f..1.05f && ny in -0.05f..1.05f) {
                    val aPt = Offset(
                        pad + nx.coerceIn(0f, 1f) * (w - pad * 2f),
                        pad + ny.coerceIn(0f, 1f) * (h - pad * 2f)
                    )
                    val pinColor = when (alert.type) {
                        RoadAlertType.SPEED_CAMERA, RoadAlertType.SECTION_CONTROL -> AmberHud
                        RoadAlertType.SLIPPERY_ROAD -> CyanHud
                        else -> CoralAlert
                    }
                    drawCircle(pinColor.copy(alpha = 0.24f), radius = 15f, center = aPt)
                    drawCircle(pinColor, radius = 6.5f, center = aPt)
                    drawCircle(Color.White, radius = 2.2f, center = aPt)
                }
            }

            // Current GPS + Compass heading cone
            val uPt = if (routePoints.isEmpty()) Offset(w / 2f, h / 2f) else toScreen(navState.currentLat, navState.currentLon)
            val rad = Math.toRadians((navState.headingDegrees - 90f).toDouble())
            val coneLen = 46f
            val coneTipX = uPt.x + (cos(rad) * coneLen).toFloat()
            val coneTipY = uPt.y + (sin(rad) * coneLen).toFloat()
            drawLine(EmeraldHud.copy(alpha = 0.75f), uPt, Offset(coneTipX, coneTipY), strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(CyanHud.copy(alpha = 0.28f), radius = 20f, center = uPt)
            drawCircle(CyanHud, radius = 9f, center = uPt)
        }

        // Map HUD overlay badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianCard.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, CyanHud.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, tint = EmeraldHud, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (navState.isNavigating) {
                            "${navState.destinationName} • ${String.format("%.1f km", navState.totalDistanceMeters / 1000.0)}"
                        } else {
                            if (navState.hasGpsLock) "GPS Klar • ${roadAlerts.size} vegvarsler" else "Radar Klar • ${roadAlerts.size} vegvarsler"
                        },
                        style = HudMonoStyle,
                        color = CyanHud
                    )
                }
            }
        }
    }
}

private fun parseGeoJsonLonLat(rawJson: String): List<Pair<Double, Double>> {
    return runCatching {
        val arr = JSONArray(rawJson)
        val out = ArrayList<Pair<Double, Double>>(arr.length())
        for (i in 0 until arr.length()) {
            val pt = arr.optJSONArray(i) ?: continue
            if (pt.length() >= 2) {
                out.add(pt.getDouble(0) to pt.getDouble(1))
            }
        }
        out
    }.getOrDefault(emptyList())
}

private fun buildRoadAlertsJson(alerts: List<RoadAlertItem>): String {
    val arr = JSONArray()
    alerts.take(35).forEach { a ->
        val obj = JSONObject()
        obj.put("lat", a.lat)
        obj.put("lon", a.lon)
        obj.put("title", a.title)
        obj.put("badge", a.type.shortBadge)
        obj.put("color", when (a.type) {
            RoadAlertType.SPEED_CAMERA, RoadAlertType.SECTION_CONTROL -> "#FFB300"
            RoadAlertType.SLIPPERY_ROAD -> "#00E5FF"
            else -> "#FF5252"
        })
        arr.put(obj)
    }
    return arr.toString()
}

private fun buildLeafletHtml(lat: Double, lon: Double): String = """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.css" />
<script src="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #070B12; color: #00E5FF; font-family: monospace; }
  #fallback { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; text-align: center; padding: 16px; }
</style>
</head>
<body>
<div id="map"><div id="fallback">Laster gatekart… (Bytt til «Vektor-Kart» hvis du er uten nett)</div></div>
<script>
  if (typeof L !== 'undefined') {
    document.getElementById('fallback').style.display = 'none';
    var map = L.map('map', { zoomControl: false }).setView([$lat, $lon], 14);
    L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png', { maxZoom: 19 }).addTo(map);
    var userMarker = L.circleMarker([$lat, $lon], { radius: 8, color: '#00E5FF', fillColor: '#00E5FF', fillOpacity: 0.9 }).addTo(map);
    var destMarker = null;
    var routeLine = null;
    var alertLayer = L.layerGroup().addTo(map);
    window.updateMap = function(uLat, uLon, dLat, dLon, coords, alerts) {
      userMarker.setLatLng([uLat, uLon]);
      if (dLat !== null && dLon !== null) {
        if (!destMarker) {
          destMarker = L.circleMarker([dLat, dLon], { radius: 9, color: '#00E676', fillColor: '#00E676', fillOpacity: 0.9 }).addTo(map);
        } else {
          destMarker.setLatLng([dLat, dLon]);
        }
      }
      if (routeLine) { map.removeLayer(routeLine); routeLine = null; }
      if (coords && coords.length > 0) {
        var latLngs = coords.map(function(c){ return [c[1], c[0]]; });
        routeLine = L.polyline(latLngs, { color: '#00E5FF', weight: 5, opacity: 0.95 }).addTo(map);
        map.fitBounds(routeLine.getBounds(), { padding: [30, 30] });
      } else {
        map.setView([uLat, uLon], 14);
      }
      alertLayer.clearLayers();
      if (alerts && alerts.length) {
        alerts.forEach(function(a) {
          L.circleMarker([a.lat, a.lon], {
            radius: 7,
            color: a.color || '#FFB300',
            fillColor: a.color || '#FFB300',
            fillOpacity: 0.9
          }).bindPopup('<b>' + a.badge + '</b><br/>' + a.title).addTo(alertLayer);
        });
      }
    };
  }
</script>
</body>
</html>
""".trimIndent()
