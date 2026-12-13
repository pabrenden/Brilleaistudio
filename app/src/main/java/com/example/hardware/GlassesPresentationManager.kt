package com.example.hardware

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.ExternalDisplayInfo
import com.example.data.HudContentMode
import com.example.data.HudFilterMode
import com.example.data.HudSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HudProjectionPayload(
    val mode: HudContentMode = HudContentMode.DASHBOARD,
    val title: String = "LensLink HUD",
    val bodyText: String = "Klar for tale-AI, nettleser og Flic-styring.",
    val browserUrl: String = "https://www.nrk.no",
    val clockText: String = "",
    val statusBadge: String = "FLIC KLAR"
)

class GlassesPresentationManager(private val context: Context) {

    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _externalDisplays = MutableStateFlow<List<ExternalDisplayInfo>>(emptyList())
    val externalDisplays: StateFlow<List<ExternalDisplayInfo>> = _externalDisplays.asStateFlow()

    private val _isProjecting = MutableStateFlow(false)
    val isProjecting: StateFlow<Boolean> = _isProjecting.asStateFlow()

    private var activePresentation: GlassesHudPresentation? = null
    private var latestPayload = HudProjectionPayload()
    private var latestSettings = HudSettings()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayRemoved(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshDisplays()
        }
    }

    fun startMonitoring() {
        displayManager.registerDisplayListener(displayListener, mainHandler)
        refreshDisplays()
    }

    fun stopMonitoring() {
        displayManager.unregisterDisplayListener(displayListener)
        dismissPresentation()
    }

    fun refreshDisplays() {
        val displays = displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        _externalDisplays.value = displays.map { d ->
            val mode = d.mode
            ExternalDisplayInfo(
                displayId = d.displayId,
                name = d.name ?: "Ekstern brilleskjerm",
                width = mode.physicalWidth,
                height = mode.physicalHeight
            )
        }
        val firstDisplay = displays.firstOrNull()
        if (firstDisplay != null) {
            if (activePresentation?.display?.displayId != firstDisplay.displayId) {
                showOnDisplay(firstDisplay)
            }
        } else {
            dismissPresentation()
        }
    }

    fun updateProjection(payload: HudProjectionPayload, settings: HudSettings) {
        latestPayload = payload
        latestSettings = settings
        activePresentation?.updateContent(payload, settings)
    }

    private fun showOnDisplay(display: Display) {
        dismissPresentation()
        runCatching {
            val presentation = GlassesHudPresentation(context, display)
            presentation.show()
            presentation.updateContent(latestPayload, latestSettings)
            activePresentation = presentation
            _isProjecting.value = true
        }.onFailure {
            _isProjecting.value = false
        }
    }

    private fun dismissPresentation() {
        runCatching { activePresentation?.dismiss() }
        activePresentation = null
        _isProjecting.value = false
    }
}

class GlassesHudPresentation(
    outerContext: Context,
    display: Display
) : Presentation(outerContext, display) {

    private lateinit var rootContainer: FrameLayout
    private lateinit var textHudLayout: LinearLayout
    private lateinit var headerView: TextView
    private lateinit var titleView: TextView
    private lateinit var bodyView: TextView
    private lateinit var webView: WebView
    private var lastLoadedUrl: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rootContainer = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        webView = WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = WebViewClient()
            visibility = View.GONE
        }

        textHudLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(48, 36, 48, 36)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        headerView = TextView(context).apply {
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.parseColor("#00E5FF"))
        }

        titleView = TextView(context).apply {
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(0, 14, 0, 12)
            setTextColor(Color.parseColor("#00E676"))
        }

        bodyView = TextView(context).apply {
            typeface = Typeface.SANS_SERIF
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setLineSpacing(6f, 1.2f)
            setTextColor(Color.parseColor("#EAF3FF"))
        }

        textHudLayout.addView(headerView)
        textHudLayout.addView(titleView)
        textHudLayout.addView(bodyView)

        rootContainer.addView(webView)
        rootContainer.addView(textHudLayout)
        setContentView(rootContainer)
    }

    fun updateContent(payload: HudProjectionPayload, settings: HudSettings) {
        if (!::rootContainer.isInitialized) return

        val accentColor = when (settings.filterMode) {
            HudFilterMode.STANDARD -> Color.parseColor("#EAF3FF")
            HudFilterMode.HUD_CYAN -> Color.parseColor("#00E5FF")
            HudFilterMode.HUD_EMERALD -> Color.parseColor("#00E676")
            HudFilterMode.HUD_AMBER -> Color.parseColor("#FFB300")
        }

        rootContainer.scaleX = if (settings.mirrored) -1f else 1f
        rootContainer.alpha = settings.brightness.coerceIn(0.25f, 1f)

        val showWeb = payload.mode == HudContentMode.BROWSER && settings.projectBrowserToGlasses
        webView.visibility = if (showWeb) View.VISIBLE else View.GONE
        textHudLayout.visibility = if (showWeb) View.GONE else View.VISIBLE

        if (showWeb) {
            if (payload.browserUrl.isNotBlank() && payload.browserUrl != lastLoadedUrl) {
                lastLoadedUrl = payload.browserUrl
                webView.loadUrl(payload.browserUrl)
            }
        } else {
            headerView.setTextColor(accentColor)
            titleView.setTextColor(accentColor)
            bodyView.setTextColor(
                if (settings.filterMode == HudFilterMode.STANDARD) Color.WHITE else accentColor
            )
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f * settings.textScale)
            bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f * settings.textScale)

            headerView.text = "LENSLINK HUD  •  ${payload.statusBadge}  •  ${payload.clockText}"
            titleView.text = payload.title
            bodyView.text = payload.bodyText
        }
    }
}
