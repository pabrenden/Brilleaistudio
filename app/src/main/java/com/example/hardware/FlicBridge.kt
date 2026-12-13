package com.example.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.data.FlicGesture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FlicLastEvent(
    val gesture: FlicGesture,
    val source: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class FlicBridge(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _gestures = MutableSharedFlow<FlicGesture>(extraBufferCapacity = 24)
    val gestures: SharedFlow<FlicGesture> = _gestures.asSharedFlow()

    private val _lastEvent = MutableStateFlow<FlicLastEvent?>(null)
    val lastEvent: StateFlow<FlicLastEvent?> = _lastEvent.asStateFlow()

    private var pendingClickJob: Job? = null
    private var clickCount = 0
    private var receiverRegistered = false
    private var busJob: Job? = null

    private val flicIntentReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val parsed = FlicEventBus.parseIntent(intent) ?: return
            FlicEventBus.dispatch(
                gesture = parsed.first,
                source = "Flic Broadcast",
                detail = parsed.second
            )
        }
    }

    fun registerBroadcastReceiver() {
        if (busJob == null) {
            busJob = scope.launch {
                FlicEventBus.incomingEvents.collect { log ->
                    _lastEvent.value = FlicLastEvent(gesture = log.gesture, source = log.source)
                    vibratePulse(log.gesture)
                    _gestures.tryEmit(log.gesture)
                }
            }
        }
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(FlicEventBus.ACTION_FLIC_SINGLE)
            addAction(FlicEventBus.ACTION_FLIC_DOUBLE)
            addAction(FlicEventBus.ACTION_FLIC_HOLD)
            addAction(FlicEventBus.ACTION_FLIC_EVENT)
            addAction("io.flic.FLIC2_EVENT")
            addAction("io.flic.app.ACTION_BUTTON_CLICK")
            addAction("com.shortcutlabs.flic.ACTION_BUTTON")
            addAction("com.shortcutlabs.flic2.ACTION_BUTTON")
        }
        ContextCompat.registerReceiver(
            context,
            flicIntentReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    fun unregisterBroadcastReceiver() {
        busJob?.cancel()
        busJob = null
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(flicIntentReceiver) }
        receiverRegistered = false
    }

    fun emitGesture(gesture: FlicGesture, source: String, detail: String = "") {
        FlicEventBus.dispatch(gesture = gesture, source = source, detail = detail)
    }

    fun handleIncomingActivityIntent(intent: Intent?) {
        val parsed = FlicEventBus.parseIntent(intent) ?: return
        FlicEventBus.dispatch(
            gesture = parsed.first,
            source = "Send Intent (Activity)",
            detail = parsed.second
        )
    }

    /**
     * Handles physical Flic buttons configured in HID Keyboard / Media Button mode
     * (and optionally Volume Up/Down when enabled in Flic settings).
     */
    fun handleKeyEvent(event: KeyEvent, allowVolumeKeys: Boolean): Boolean {
        val code = event.keyCode
        val isSupportedMediaOrHid = code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            code == KeyEvent.KEYCODE_HEADSETHOOK ||
            code == KeyEvent.KEYCODE_MEDIA_NEXT ||
            code == KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
            code == KeyEvent.KEYCODE_F12

        val isVolumeKey = allowVolumeKeys && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)

        if (!isSupportedMediaOrHid && !isVolumeKey) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.isLongPress || event.repeatCount > 6) {
                pendingClickJob?.cancel()
                clickCount = 0
                emitGesture(FlicGesture.HOLD, source = "Flic HID Hold", detail = KeyEvent.keyCodeToString(code))
            }
            return true
        }

        if (event.action == KeyEvent.ACTION_UP) {
            if ((event.flags and KeyEvent.FLAG_CANCELED_LONG_PRESS) != 0) {
                return true
            }
            if (code == KeyEvent.KEYCODE_MEDIA_NEXT) {
                emitGesture(FlicGesture.SINGLE_CLICK, source = "Flic Media Next", detail = "MEDIA_NEXT")
                return true
            }
            if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                emitGesture(FlicGesture.DOUBLE_CLICK, source = "Flic Media Prev", detail = "MEDIA_PREV")
                return true
            }

            clickCount++
            if (clickCount == 2) {
                pendingClickJob?.cancel()
                clickCount = 0
                emitGesture(FlicGesture.DOUBLE_CLICK, source = "Flic HID/Media", detail = KeyEvent.keyCodeToString(code))
            } else {
                pendingClickJob?.cancel()
                pendingClickJob = scope.launch {
                    delay(310L)
                    if (clickCount == 1) {
                        clickCount = 0
                        emitGesture(FlicGesture.SINGLE_CLICK, source = "Flic HID/Media", detail = KeyEvent.keyCodeToString(code))
                    }
                }
            }
            return true
        }
        return false
    }

    private fun vibratePulse(gesture: FlicGesture) {
        val duration = when (gesture) {
            FlicGesture.SINGLE_CLICK -> 28L
            FlicGesture.DOUBLE_CLICK -> 55L
            FlicGesture.HOLD -> 90L
        }
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(duration)
            }
        }
    }
}
