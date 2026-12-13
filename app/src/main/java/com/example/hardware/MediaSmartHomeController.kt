package com.example.hardware

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.SmartHomeConfig
import com.example.data.SmartHomeScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MediaStateSnapshot(
    val isMusicActive: Boolean = false,
    val volumePercent: Int = 50,
    val lastActionLabel: String = "Klar",
    val activeHomeStatus: String = "Ingen scene kjørt ennå"
)

class MediaSmartHomeController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val _state = MutableStateFlow(MediaStateSnapshot())
    val state: StateFlow<MediaStateSnapshot> = _state.asStateFlow()

    fun refreshAudioState() {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = ((cur.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
        _state.value = _state.value.copy(
            isMusicActive = am.isMusicActive,
            volumePercent = pct
        )
    }

    fun sendMediaKey(keyCode: Int, label: String) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = ((cur.toFloat() / max.toFloat()) * 100f).toInt().coerceIn(0, 100)
        // Optimistic flip if Play/Pause pressed
        val active = if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) !am.isMusicActive else am.isMusicActive
        _state.value = _state.value.copy(
            isMusicActive = active,
            volumePercent = pct,
            lastActionLabel = label
        )
    }

    fun adjustVolume(direction: Int) {
        val am = audioManager ?: return
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        refreshAudioState()
        _state.value = _state.value.copy(
            lastActionLabel = if (direction > 0) "Volum opp" else "Volum ned"
        )
    }

    suspend fun triggerSmartHomeScene(
        scene: SmartHomeScene,
        config: SmartHomeConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (scene.webhookUrl.isNotBlank()) {
                val req = Request.Builder()
                    .url(scene.webhookUrl.trim())
                    .post("{}".toRequestBody(jsonType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val msg = "Webhook feilet (HTTP ${resp.code})"
                        _state.value = _state.value.copy(activeHomeStatus = msg)
                        return@withContext Result.failure(IllegalStateException(msg))
                    }
                    val okMsg = "Kjørte «${scene.name}»"
                    _state.value = _state.value.copy(activeHomeStatus = okMsg)
                    return@withContext Result.success(okMsg)
                }
            }

            val base = config.haBaseUrl.trim().trimEnd('/')
            val token = config.haToken.trim()
            if (base.isEmpty() || token.isEmpty()) {
                val errMsg = "Legg inn Home Assistant URL + Token eller Webhook-URL først."
                _state.value = _state.value.copy(activeHomeStatus = errMsg)
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val url = "$base/api/services/${scene.domain}/${scene.service}"
            val body = JSONObject().apply {
                if (scene.entityId.isNotBlank()) {
                    put("entity_id", scene.entityId)
                }
            }
            val req = Request.Builder()
                .url(url)
                .post(body.toString().toRequestBody(jsonType))
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = "HA HTTP ${resp.code} for ${scene.entityId}"
                    _state.value = _state.value.copy(activeHomeStatus = err)
                    return@withContext Result.failure(IllegalStateException(err))
                }
                val ok = "Aktiverte «${scene.name}»"
                _state.value = _state.value.copy(activeHomeStatus = ok)
                Result.success(ok)
            }
        } catch (e: Exception) {
            val err = "Smart-hjem feil: ${e.localizedMessage ?: "Nettverk"}"
            _state.value = _state.value.copy(activeHomeStatus = err)
            Result.failure(e)
        }
    }
}
