package com.example.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.FlicGesture
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlicSignalLog(
    val time: String,
    val gesture: FlicGesture,
    val source: String,
    val detail: String
)

object FlicEventBus {
    const val ACTION_FLIC_SINGLE = "com.aistudio.lenslink.FLIC_SINGLE"
    const val ACTION_FLIC_DOUBLE = "com.aistudio.lenslink.FLIC_DOUBLE"
    const val ACTION_FLIC_HOLD = "com.aistudio.lenslink.FLIC_HOLD"
    const val ACTION_FLIC_EVENT = "com.aistudio.lenslink.FLIC_EVENT"

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _incomingEvents = MutableSharedFlow<FlicSignalLog>(extraBufferCapacity = 32)
    val incomingEvents: SharedFlow<FlicSignalLog> = _incomingEvents.asSharedFlow()

    private val _recentLogs = MutableStateFlow<List<FlicSignalLog>>(emptyList())
    val recentLogs: StateFlow<List<FlicSignalLog>> = _recentLogs.asStateFlow()

    fun dispatch(gesture: FlicGesture, source: String, detail: String = "") {
        val log = FlicSignalLog(
            time = timeFmt.format(Date()),
            gesture = gesture,
            source = source,
            detail = detail
        )
        _recentLogs.value = (listOf(log) + _recentLogs.value).take(12)
        _incomingEvents.tryEmit(log)
    }

    fun parseIntent(intent: Intent?): Pair<FlicGesture, String>? {
        if (intent == null) return null
        val action = intent.action.orEmpty()
        val isFlicAction = action == ACTION_FLIC_SINGLE ||
            action == ACTION_FLIC_DOUBLE ||
            action == ACTION_FLIC_HOLD ||
            action == ACTION_FLIC_EVENT ||
            "flic" in action.lowercase()

        if (!isFlicAction) return null

        val extraClick = intent.getStringExtra("click")
            ?: intent.getStringExtra("clickType")
            ?: intent.getStringExtra("button_click_type")
            ?: intent.getStringExtra("event")
            ?: intent.getStringExtra("type")
            ?: ""

        val combined = "$action $extraClick".lowercase()
        val gesture = when {
            action == ACTION_FLIC_DOUBLE || "double" in combined || "dobbelt" in combined || "2" in extraClick ->
                FlicGesture.DOUBLE_CLICK
            action == ACTION_FLIC_HOLD || "hold" in combined || "long" in combined ->
                FlicGesture.HOLD
            else -> FlicGesture.SINGLE_CLICK
        }
        val detail = if (extraClick.isNotBlank()) "$action ($extraClick)" else action
        return gesture to detail
    }
}

class FlicStaticReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val parsed = FlicEventBus.parseIntent(intent) ?: return
        FlicEventBus.dispatch(
            gesture = parsed.first,
            source = "Send Intent (Broadcast)",
            detail = parsed.second
        )
    }
}
