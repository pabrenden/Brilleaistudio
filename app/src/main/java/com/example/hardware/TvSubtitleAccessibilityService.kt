package com.example.hardware

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TvSubtitleAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private var lastSentText = ""
    private var lastSentTimeMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        TvSenderBus.setAccessibilityConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val bus = TvSenderBus.state.value
        if (!bus.senderActive || bus.targetBaseUrl.isBlank()) return

        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg == packageName || pkg == "com.android.systemui") return

        val root = rootInActiveWindow ?: return
        val candidates = mutableListOf<Pair<Int, String>>()
        collectSubtitleNodes(root, candidates, depth = 0)

        val chosen = candidates
            .sortedByDescending { it.first }
            .map { it.second }
            .distinct()
            .take(2)
            .joinToString(" ")
            .trim()

        if (chosen.length < 2) return
        val now = System.currentTimeMillis()
        if (chosen == lastSentText && now - lastSentTimeMs < 3500L) return
        if (now - lastSentTimeMs < 140L) return

        lastSentText = chosen
        lastSentTimeMs = now
        val targetUrl = "${bus.targetBaseUrl}/subtitle"
        val appSource = pkg.substringAfterLast('.').ifBlank { "TV" }.uppercase()

        scope.launch {
            try {
                val payload = JSONObject().apply {
                    put("text", chosen)
                    put("source", "TV ($appSource)")
                }.toString()
                val req = Request.Builder()
                    .url(targetUrl)
                    .post(payload.toRequestBody(jsonType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        TvSenderBus.recordSent(chosen, true, "Sendt fra $appSource")
                    } else {
                        TvSenderBus.recordSent(chosen, false, "HTTP ${resp.code}")
                    }
                }
            } catch (e: Exception) {
                TvSenderBus.recordSent(chosen, false, "Nettverksfeil: ${e.localizedMessage ?: "Wi-Fi"}")
            }
        }
    }

    private fun collectSubtitleNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<Pair<Int, String>>,
        depth: Int
    ) {
        if (node == null || depth > 14) return
        val txt = node.text?.toString()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (txt.length in 2..180 && !looksLikeTimeOrUiNoise(txt)) {
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val rect = Rect()
            node.getBoundsInScreen(rect)

            var score = 1
            if ("sub" in viewId || "caption" in viewId || "cc" in viewId || "lyrics" in viewId) {
                score += 100
            }
            if (rect.bottom > 450) {
                score += 15
            }
            if (" " in txt) {
                score += 10
            }
            out.add(score to txt)
        }

        val count = node.childCount
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            collectSubtitleNodes(child, out, depth + 1)
            @Suppress("DEPRECATION")
            child.recycle()
        }
    }

    private fun looksLikeTimeOrUiNoise(txt: String): Boolean {
        if (Regex("""^\d{1,2}:\d{2}(:\d{2})?$""").matches(txt)) return true
        if (Regex("""^\d{1,3}%$""").matches(txt)) return true
        return false
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        super.onDestroy()
        TvSenderBus.setAccessibilityConnected(false)
        scope.cancel()
    }
}
