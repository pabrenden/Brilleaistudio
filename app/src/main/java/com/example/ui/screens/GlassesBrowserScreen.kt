package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BrowserBookmark
import com.example.data.HudSettings
import com.example.ui.BrowserCommand
import com.example.ui.theme.CyanHud
import com.example.ui.theme.EmeraldHud
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudMonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted
import kotlinx.coroutines.flow.SharedFlow

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GlassesBrowserScreen(
    currentUrl: String,
    currentTitle: String,
    bookmarks: List<BrowserBookmark>,
    readerPages: List<String>,
    readerPageIndex: Int,
    browserSummary: String?,
    hudSettings: HudSettings,
    browserCommands: SharedFlow<BrowserCommand>,
    onLoadUrl: (String) -> Unit,
    onPageLoaded: (url: String, title: String, extractedText: String) -> Unit,
    onSummarizePage: (extractedText: String) -> Unit,
    onAddBookmark: (title: String, url: String) -> Unit,
    onToggleProjectToGlasses: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    var progress by remember { mutableIntStateOf(100) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showG1ReaderBar by remember { mutableStateOf(true) }

    fun extractReadableText(view: WebView?, forSummary: Boolean) {
        view?.evaluateJavascript(
            "(function(){ return (document.body && document.body.innerText) ? document.body.innerText.replace(/\\s+/g,' ').trim().slice(0, 4500) : ''; })()"
        ) { raw ->
            val unquoted = raw?.trim('"')
                ?.replace("\\n", "\n")
                ?.replace("\\\"", "\"")
                .orEmpty()
            if (forSummary) {
                onSummarizePage(unquoted)
            } else {
                onPageLoaded(view.url ?: currentUrl, view.title ?: currentTitle, unquoted)
            }
        }
    }

    LaunchedEffect(browserCommands) {
        browserCommands.collect { cmd ->
            val view = webViewRef ?: return@collect
            when (cmd) {
                is BrowserCommand.LoadUrl -> view.loadUrl(cmd.url)
                BrowserCommand.ScrollDown -> view.pageDown(false)
                BrowserCommand.ScrollUp -> view.pageUp(false)
                BrowserCommand.GoBack -> if (view.canGoBack()) view.goBack()
                BrowserCommand.Reload -> view.reload()
                BrowserCommand.ExtractTextForSummary -> extractReadableText(view, forSummary = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        // Address & Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = { webViewRef?.let { if (it.canGoBack()) it.goBack() } },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("browser_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Forrige side",
                    tint = CyanHud
                )
            }

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                singleLine = true,
                placeholder = { Text("Søk eller skriv URL…", color = SlateMuted) },
                trailingIcon = {
                    IconButton(onClick = { onLoadUrl(urlInput) }) {
                        Icon(Icons.Default.Search, contentDescription = "Gå til URL", tint = CyanHud)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onLoadUrl(urlInput) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanHud,
                    unfocusedBorderColor = HudBorder,
                    focusedContainerColor = ObsidianCard,
                    unfocusedContainerColor = ObsidianCard
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("browser_url_input")
            )

            IconButton(
                onClick = { webViewRef?.reload() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Oppdater side", tint = CyanHud)
            }

            IconButton(
                onClick = { onAddBookmark(currentTitle, currentUrl) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Lagre bokmerke", tint = EmeraldHud)
            }
        }

        // Bookmarks & Glasses Sync Controls
        LazyRow(
            contentPadding = PaddingValues(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = hudSettings.projectBrowserToGlasses,
                    onClick = { onToggleProjectToGlasses(!hudSettings.projectBrowserToGlasses) },
                    label = {
                        Text(
                            if (hudSettings.projectBrowserToGlasses) "Speiles til Briller" else "Brille-speil av",
                            style = HudMonoStyle
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldHud.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldHud,
                        selectedLeadingIconColor = EmeraldHud
                    )
                )
            }

            items(bookmarks) { bm ->
                FilterChip(
                    selected = currentUrl.startsWith(bm.url),
                    onClick = {
                        urlInput = bm.url
                        onLoadUrl(bm.url)
                    },
                    label = { Text(bm.title, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanHud.copy(alpha = 0.2f),
                        selectedLabelColor = CyanHud
                    )
                )
            }
        }

        // Action row: AI summary & G1 text preview toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { extractReadableText(webViewRef, forSummary = true) },
                colors = ButtonDefaults.buttonColors(containerColor = CyanHud, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("browser_summarize_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("AI Oppsummer til Briller", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Surface(
                onClick = { showG1ReaderBar = !showG1ReaderBar },
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, if (showG1ReaderBar) EmeraldHud else HudBorder),
                modifier = Modifier.height(40.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = if (showG1ReaderBar) "G1 Tekst PÅ" else "G1 Tekst AV",
                        style = HudMonoStyle,
                        color = if (showG1ReaderBar) EmeraldHud else SlateMuted
                    )
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = CyanHud,
                trackColor = ObsidianCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        if (showG1ReaderBar) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, EmeraldHud.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "EVEN G1 LESER • SIDE ${readerPageIndex + 1}/${readerPages.size.coerceAtLeast(1)}",
                            style = HudMonoStyle,
                            color = EmeraldHud
                        )
                        Text(
                            text = "Flic 1x: Neste side",
                            style = HudMonoStyle,
                            color = SlateMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = browserSummary ?: readerPages.getOrElse(readerPageIndex) { "" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldHud.copy(alpha = 0.92f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Embedded WebView
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                url?.let { urlInput = it }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                extractReadableText(view, forSummary = false)
                            }
                        }
                        loadUrl(currentUrl)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
