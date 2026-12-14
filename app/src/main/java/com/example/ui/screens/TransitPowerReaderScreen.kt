package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.PowerPriceRegion
import com.example.data.PowerPriceSnapshot
import com.example.data.ReaderFeedPreset
import com.example.data.ReaderState
import com.example.data.RssArticleItem
import com.example.data.StockQuoteItem
import com.example.data.TransitStopResult
import com.example.hardware.EvenG1MoreGraphics
import com.example.hardware.TransitAndMarketApi
import com.example.ui.theme.AmberHud
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateMuted
import java.util.Locale

@Composable
fun TransitEnturScreen(
    transit: TransitStopResult,
    onRefreshNearest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val bmp = remember(transit.stopName, transit.departures, transit.updatedAt) {
        EvenG1MoreGraphics.renderTransitBmp(transit.stopName, transit.departures, transit.updatedAt).asImageBitmap()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF020604),
                border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ENTUR SANNTID I BRILLENE", style = HudMonoStyle, color = EmeraldHud)
                    Image(
                        bitmap = bmp,
                        contentDescription = "Entur avganger brillegrafikk",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Søk holdeplass (tomt = GPS nærmeste)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onRefreshNearest(query) },
                            enabled = !transit.isLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                            modifier = Modifier.height(52.dp)
                        ) {
                            if (transit.isLoading) {
                                CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Default.Search, contentDescription = "Søk holdeplass")
                            }
                        }
                    }
                    Button(
                        onClick = { onRefreshNearest("") },
                        enabled = !transit.isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Finn nærmeste holdeplass via GPS (Flic 1x)")
                    }
                    transit.error?.let { Text(it, color = CoralAlert, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }

        items(transit.departures) { dep ->
            Surface(shape = RoundedCornerShape(14.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${dep.lineCode} • ${dep.destination}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${dep.transportMode.uppercase()} ${if (dep.platform.isNotBlank()) "• Pl. ${dep.platform}" else ""}",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                    Text(
                        text = if (dep.minutesUntil <= 0) "NÅ" else "${dep.minutesUntil} min (${dep.expectedTimeLabel})",
                        style = HudMonoStyle,
                        color = if (dep.isRealtime) EmeraldHud else AmberHud
                    )
                }
            }
        }
    }
}

@Composable
fun PowerStocksScreen(
    power: PowerPriceSnapshot,
    stocks: List<StockQuoteItem>,
    symbols: List<String>,
    stocksLoading: Boolean,
    stocksError: String?,
    onSelectRegion: (PowerPriceRegion) -> Unit,
    onRefreshAll: () -> Unit,
    onAddStockSymbol: (String) -> Unit,
    onRemoveStockSymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var newSym by remember { mutableStateOf("") }
    val stockLines = remember(stocks) {
        stocks.map { "${it.symbol}: ${it.priceFormatted} (${String.format(Locale.US, "%+.1f%%", it.changePercent)})" }
    }
    val bmp = remember(power, stockLines) {
        EvenG1MoreGraphics.renderPowerStocksBmp(
            regionCode = power.region.code,
            currentOre = power.currentOreKwh,
            nextOre = power.nextHourOreKwh,
            stockLines = stockLines
        ).asImageBitmap()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("STRØM & AKSJER (576×136)", style = HudMonoStyle, color = EmeraldHud)
                Image(bitmap = bmp, contentDescription = "Strømpriser og aksjer G1", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp)))
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, AmberHud.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = AmberHud)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Norske Strømpriser (${power.region.label})", style = MaterialTheme.typography.titleMedium, color = AmberHud)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PowerPriceRegion.entries) { r ->
                        FilterChip(
                            selected = power.region == r,
                            onClick = { onSelectRegion(r) },
                            label = { Text(r.code) }
                        )
                    }
                }
                Text(
                    text = power.currentOreKwh?.let {
                        String.format(
                            Locale.US,
                            "Nå: %.1f øre/kWh • Neste: %.1f øre • Min/Maks i dag: %.0f / %.0f øre",
                            it,
                            power.nextHourOreKwh ?: it,
                            power.minTodayOre ?: it,
                            power.maxTodayOre ?: it
                        )
                    } ?: "Trykk Oppdater for strømpriser",
                    style = HudMonoStyle,
                    color = EmeraldHud
                )
                power.error?.let { Text(it, color = CoralAlert) }
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = ObsidianCard, border = BorderStroke(1.dp, HudBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Aksje- & Valuta-ticker", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newSym,
                        onValueChange = { newSym = it },
                        label = { Text("Ticker (f.eks. EQNR.OL, TSLA)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { if (newSym.isNotBlank()) { onAddStockSymbol(newSym); newSym = "" } }) {
                        Text("Legg til")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(symbols) { sym ->
                        FilterChip(selected = true, onClick = { onRemoveStockSymbol(sym) }, label = { Text("$sym ✕") })
                    }
                }
                stocks.forEach { q ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${q.symbol} (${q.shortName})", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${q.priceFormatted} ${q.currency} (${String.format(Locale.US, "%+.2f%%", q.changePercent)})",
                            style = HudMonoStyle,
                            color = if (q.changePercent >= 0) EmeraldHud else CoralAlert
                        )
                    }
                }
                stocksError?.let { Text(it, color = CoralAlert, style = MaterialTheme.typography.bodySmall) }
            }
        }

        Button(
            onClick = onRefreshAll,
            enabled = !power.isLoading && !stocksLoading,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldHud, contentColor = ObsidianBg),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Oppdater Strøm & Aksjer (Flic 1x)")
        }
    }
}

@Composable
fun EpubRssReaderScreen(
    readerState: ReaderState,
    onLoadBookUri: (Uri, String) -> Unit,
    onLoadRssFeed: (ReaderFeedPreset) -> Unit,
    onOpenArticle: (RssArticleItem) -> Unit,
    onStepPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = queryFileName(context, uri) ?: "bok.epub"
            onLoadBookUri(uri, name)
        }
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
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = CyanHud)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("EPUB / Bok & RSS Nyhetsleser", style = MaterialTheme.typography.titleMedium, color = CyanHud)
                    }
                    OutlinedButton(
                        onClick = { docLauncher.launch(arrayOf("application/epub+zip", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Åpne .EPUB eller .TXT fra telefon")
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TransitAndMarketApi.defaultRssPresets) { feed ->
                            FilterChip(
                                selected = readerState.sourceTitle == feed.title,
                                onClick = { onLoadRssFeed(feed) },
                                leadingIcon = { Icon(Icons.Default.RssFeed, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(feed.title) }
                            )
                        }
                    }
                    readerState.error?.let { Text(it, color = CoralAlert) }
                }
            }
        }

        item {
            val curPage = readerState.pages.getOrElse(readerState.pageIndex) { "" }
            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF020604), border = BorderStroke(1.5.dp, EmeraldHud), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${readerState.sourceTitle} • Side ${readerState.pageIndex + 1}/${readerState.pages.size.coerceAtLeast(1)}",
                        style = HudMonoStyle,
                        color = CyanHud
                    )
                    Text(curPage, style = MaterialTheme.typography.titleLarge, color = EmeraldHud)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onStepPage(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Forrige side", tint = CyanHud)
                        }
                        Text("Flic 1x: Neste side • 2x: Forrige", style = HudMonoStyle, color = SlateMuted)
                        IconButton(onClick = { onStepPage(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Neste side", tint = CyanHud)
                        }
                    }
                }
            }
        }

        if (readerState.articles.isNotEmpty()) {
            item { Text("RSS ARTIKLER", style = HudMonoStyle, color = AmberHud) }
            items(readerState.articles) { art ->
                Surface(
                    onClick = { onOpenArticle(art) },
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(art.title, style = MaterialTheme.typography.titleMedium)
                        if (art.summary.isNotBlank()) {
                            Text(art.summary, style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

private fun queryFileName(context: android.content.Context, uri: Uri): String? {
    return context.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
    }
}
