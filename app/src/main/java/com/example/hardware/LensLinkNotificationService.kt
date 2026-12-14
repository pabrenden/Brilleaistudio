package com.example.hardware

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.MirroredNotification
import com.example.data.NotificationFilterConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object NotificationRelayBus {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _filterConfig = MutableStateFlow(NotificationFilterConfig())
    val filterConfig: StateFlow<NotificationFilterConfig> = _filterConfig.asStateFlow()

    private val _notifications = MutableStateFlow<List<MirroredNotification>>(emptyList())
    val notifications: StateFlow<List<MirroredNotification>> = _notifications.asStateFlow()

    private val _latestIncoming = MutableSharedFlow<MirroredNotification>(extraBufferCapacity = 32)
    val latestIncoming: SharedFlow<MirroredNotification> = _latestIncoming.asSharedFlow()

    private val replyActions = ConcurrentHashMap<String, Notification.Action>()

    fun updateFilterConfig(cfg: NotificationFilterConfig) {
        _filterConfig.value = cfg
    }

    fun setServiceConnected(active: Boolean) {
        _connected.value = active
    }

    fun publish(item: MirroredNotification, replyAction: Notification.Action?) {
        if (replyAction != null) {
            replyActions[item.key] = replyAction
        }
        val current = _notifications.value.filterNot { it.key == item.key }
        _notifications.value = (listOf(item) + current).take(30)
        _latestIncoming.tryEmit(item)
    }

    fun attachAiReply(key: String, replyText: String) {
        _notifications.value = _notifications.value.map {
            if (it.key == key) it.copy(aiSuggestedReply = replyText) else it
        }
    }

    fun sendQuickReply(context: Context, key: String, replyText: String): Result<String> {
        val action = replyActions[key]
            ?: return Result.failure(IllegalStateException("Denne meldingen støtter ikke direktesvar"))
        val remoteInputs = action.remoteInputs
        if (remoteInputs.isNullOrEmpty()) {
            return Result.failure(IllegalStateException("Mangler RemoteInput-felt"))
        }
        return runCatching {
            val intent = Intent()
            val bundle = Bundle()
            remoteInputs.forEach { ri ->
                bundle.putCharSequence(ri.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
            action.actionIntent.send(context, 0, intent)
            "Svar sendt!"
        }
    }

    fun clearHistory() {
        _notifications.value = emptyList()
        replyActions.clear()
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return flat.contains(LensLinkNotificationService::class.java.name)
    }
}

class LensLinkNotificationService : NotificationListenerService() {

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationRelayBus.setServiceConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationRelayBus.setServiceConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val cfg = NotificationRelayBus.filterConfig.value
        if (!cfg.enabled) return
        if (!matchesCategoryFilter(pkg, notification.category, cfg)) return

        val extras = notification.extras ?: return
        val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: "").toString().trim()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: "").toString().trim()
        if (title.isBlank() && text.isBlank()) return

        val replyAction = notification.actions?.firstOrNull { act ->
            act.remoteInputs?.isNotEmpty() == true
        }

        val appLabel = resolveAppLabel(pkg)
        val item = MirroredNotification(
            key = sbn.key,
            packageName = pkg,
            appLabel = appLabel,
            senderTitle = title.ifBlank { appLabel },
            messageText = text.ifBlank { title },
            timeLabel = timeFmt.format(Date(sbn.postTime)),
            timestampMs = sbn.postTime,
            canDirectReply = replyAction != null
        )
        NotificationRelayBus.publish(item, replyAction)
    }

    private fun matchesCategoryFilter(
        pkg: String,
        category: String?,
        cfg: NotificationFilterConfig
    ): Boolean {
        val low = pkg.lowercase()
        return when {
            category == Notification.CATEGORY_CALL || "dialer" in low || "telecom" in low -> cfg.allowCalls
            "mms" in low || "messaging" in low || "sms" in low -> cfg.allowSms
            "whatsapp" in low || "orca" in low || "messenger" in low || "teams" in low ||
                "slack" in low || "discord" in low || "telegram" in low || "signal" in low ||
                "snapchat" in low || category == Notification.CATEGORY_MESSAGE -> cfg.allowMessaging
            "gm" in low || "mail" in low || "outlook" in low || category == Notification.CATEGORY_EMAIL -> cfg.allowEmail
            else -> cfg.allowOther
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val ai = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(ai).toString()
        }.getOrElse {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }
}
