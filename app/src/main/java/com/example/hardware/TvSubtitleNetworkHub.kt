package com.example.hardware

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class TvSubtitleServerState(
    val isServerRunning: Boolean = false,
    val localIp: String = "",
    val port: Int = 8765,
    val receivedCount: Int = 0,
    val lastSenderNote: String = "Ikke startet"
)

data class TvSenderBusState(
    val senderActive: Boolean = false,
    val targetBaseUrl: String = "",
    val accessibilityConnected: Boolean = false,
    val sentCount: Int = 0,
    val lastSentText: String = "",
    val lastStatus: String = "Klar for Android TV"
)

data class IncomingAgentWebhook(
    val title: String,
    val status: String,
    val detail: String
)

object TvSenderBus {
    private val _state = MutableStateFlow(TvSenderBusState())
    val state: StateFlow<TvSenderBusState> = _state.asStateFlow()

    fun setSenderActive(active: Boolean) {
        _state.value = _state.value.copy(
            senderActive = active,
            lastStatus = if (active) "Sender TV-undertekst til telefon…" else "TV-sending pauset"
        )
    }

    fun setTargetIpOrUrl(ipOrUrl: String) {
        val clean = ipOrUrl.trim()
        val url = when {
            clean.isEmpty() -> ""
            clean.startsWith("http://") || clean.startsWith("https://") -> clean.trimEnd('/')
            ":" in clean -> "http://$clean"
            else -> "http://$clean:8765"
        }
        _state.value = _state.value.copy(targetBaseUrl = url)
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _state.value = _state.value.copy(accessibilityConnected = connected)
    }

    fun recordSent(text: String, ok: Boolean, message: String) {
        val cur = _state.value
        _state.value = cur.copy(
            sentCount = if (ok) cur.sentCount + 1 else cur.sentCount,
            lastSentText = if (ok) text else cur.lastSentText,
            lastStatus = message
        )
    }
}

class TvSubtitleNetworkHub(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val _serverState = MutableStateFlow(TvSubtitleServerState(localIp = findLocalWifiIp()))
    val serverState: StateFlow<TvSubtitleServerState> = _serverState.asStateFlow()

    private val _incomingSubtitles = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 32)
    val incomingSubtitles: SharedFlow<Pair<String, String>> = _incomingSubtitles.asSharedFlow()

    private val _incomingAgentEvents = MutableSharedFlow<IncomingAgentWebhook>(extraBufferCapacity = 32)
    val incomingAgentEvents: SharedFlow<IncomingAgentWebhook> = _incomingAgentEvents.asSharedFlow()

    private val _discoveredPhones = MutableStateFlow<List<String>>(emptyList())
    val discoveredPhones: StateFlow<List<String>> = _discoveredPhones.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun isRunningOnAndroidTv(): Boolean {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabled = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()
        return enabled.contains(TvSubtitleAccessibilityService::class.java.simpleName)
    }

    fun refreshLocalIp(): String {
        val ip = findLocalWifiIp()
        _serverState.value = _serverState.value.copy(localIp = ip)
        return ip
    }

    fun startServer(port: Int = 8765) {
        if (serverJob?.isActive == true) return
        val ip = refreshLocalIp()
        serverJob = scope.launch {
            try {
                val sock = ServerSocket(port)
                serverSocket = sock
                _serverState.value = _serverState.value.copy(
                    isServerRunning = true,
                    localIp = ip,
                    port = port,
                    lastSenderNote = "Lytter på $ip:$port"
                )
                registerNsdService(port)

                while (isActive && !sock.isClosed) {
                    val client = runCatching { sock.accept() }.getOrNull() ?: break
                    launch { handleHttpClient(client) }
                }
            } catch (e: Exception) {
                _serverState.value = _serverState.value.copy(
                    isServerRunning = false,
                    lastSenderNote = "Server-feil: ${e.localizedMessage ?: "Port opptatt"}"
                )
            }
        }
    }

    fun stopServer() {
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        unregisterNsdService()
        _serverState.value = _serverState.value.copy(
            isServerRunning = false,
            lastSenderNote = "Stoppet"
        )
    }

    private fun handleHttpClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 4000
            val input = BufferedInputStream(s.getInputStream())
            val out = s.getOutputStream()

            val headerBytes = ArrayList<Byte>(512)
            var prev3 = 0
            var prev2 = 0
            var prev1 = 0
            while (headerBytes.size < 8192) {
                val b = input.read()
                if (b == -1) break
                headerBytes.add(b.toByte())
                if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                    break
                }
                prev3 = prev2
                prev2 = prev1
                prev1 = b
            }

            val headerText = String(headerBytes.toByteArray(), StandardCharsets.UTF_8)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val contentLength = lines.firstOrNull {
                it.startsWith("Content-Length:", ignoreCase = true)
            }?.substringAfter(":")?.trim()?.toIntOrNull()?.coerceIn(0, 32_768) ?: 0

            val bodyBytes = ByteArray(contentLength)
            var readTotal = 0
            while (readTotal < contentLength) {
                val n = input.read(bodyBytes, readTotal, contentLength - readTotal)
                if (n <= 0) break
                readTotal += n
            }
            val bodyStr = String(bodyBytes, 0, readTotal, StandardCharsets.UTF_8)

            when {
                requestLine.startsWith("GET /ping", ignoreCase = true) -> {
                    writeHttpResponse(out, 200, """{"app":"LensLink","status":"ready"}""")
                }
                requestLine.startsWith("POST /subtitle", ignoreCase = true) -> {
                    val (text, source) = parseSubtitlePayload(bodyStr)
                    if (text.isNotBlank()) {
                        _incomingSubtitles.tryEmit(text to source)
                        val cur = _serverState.value
                        _serverState.value = cur.copy(
                            receivedCount = cur.receivedCount + 1,
                            lastSenderNote = "$source: ${text.take(40)}"
                        )
                    }
                    writeHttpResponse(out, 200, """{"ok":true}""")
                }
                requestLine.startsWith("POST /agent", ignoreCase = true) ||
                    requestLine.startsWith("POST /notify", ignoreCase = true) -> {
                    val evt = parseAgentPayload(bodyStr)
                    _incomingAgentEvents.tryEmit(evt)
                    val cur = _serverState.value
                    _serverState.value = cur.copy(
                        receivedCount = cur.receivedCount + 1,
                        lastSenderNote = "Agent: ${evt.title.take(28)}"
                    )
                    writeHttpResponse(out, 200, """{"ok":true,"received":"agent"}""")
                }
                else -> {
                    writeHttpResponse(out, 200, """{"app":"LensLink Hub (TV & Agent)"}""")
                }
            }
        }
    }

    private fun parseAgentPayload(raw: String): IncomingAgentWebhook {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return IncomingAgentWebhook("Agent", "OK", "Tom webhook")
        return runCatching {
            val obj = JSONObject(trimmed)
            val title = obj.optString("title", obj.optString("agent", "Claude Code")).ifBlank { "Claude Code" }
            val status = obj.optString("status", obj.optString("event", "INFO")).ifBlank { "INFO" }
            val detail = obj.optString(
                "detail",
                obj.optString("message", obj.optString("text", ""))
            ).ifBlank { status }
            IncomingAgentWebhook(title = title, status = status, detail = detail)
        }.getOrElse {
            IncomingAgentWebhook(title = "Webhook", status = "MELDING", detail = trimmed)
        }
    }

    private fun parseSubtitlePayload(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "" to "TV"
        return runCatching {
            val obj = JSONObject(trimmed)
            val txt = obj.optString("text", "").trim()
            val src = obj.optString("source", "Android TV").ifBlank { "Android TV" }
            txt to src
        }.getOrElse {
            trimmed to "TV"
        }
    }

    private fun writeHttpResponse(out: OutputStream, code: Int, jsonBody: String) {
        val payload = jsonBody.toByteArray(StandardCharsets.UTF_8)
        val headers = "HTTP/1.1 $code OK\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${payload.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(StandardCharsets.US_ASCII))
        out.write(payload)
        out.flush()
    }

    private fun registerNsdService(port: Int) {
        unregisterNsdService()
        val mgr = nsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "LensLinkBriller"
            serviceType = "_lenslink._tcp."
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun unregisterNsdService() {
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { nsdManager?.unregisterService(listener) }
    }

    fun startDiscoveringPhones() {
        stopDiscoveringPhones()
        val mgr = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("_lenslink._tcp")) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        mgr.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                val host = serviceInfo.host?.hostAddress ?: return
                                val endpoint = "$host:${serviceInfo.port}"
                                val cur = _discoveredPhones.value
                                if (endpoint !in cur) {
                                    _discoveredPhones.value = cur + endpoint
                                }
                                if (TvSenderBus.state.value.targetBaseUrl.isBlank()) {
                                    TvSenderBus.setTargetIpOrUrl(endpoint)
                                }
                            }
                        })
                    }
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching { mgr.discoverServices("_lenslink._tcp.", NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    fun stopDiscoveringPhones() {
        val listener = discoveryListener ?: return
        discoveryListener = null
        runCatching { nsdManager?.stopServiceDiscovery(listener) }
    }

    suspend fun sendSubtitleToPhone(
        targetIpOrUrl: String,
        text: String,
        source: String = "Android TV"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTarget = targetIpOrUrl.trim()
        if (cleanTarget.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Skriv inn telefonens IP først"))
        }
        val base = when {
            cleanTarget.startsWith("http://") || cleanTarget.startsWith("https://") -> cleanTarget.trimEnd('/')
            ":" in cleanTarget -> "http://$cleanTarget"
            else -> "http://$cleanTarget:8765"
        }
        try {
            val payload = JSONObject().apply {
                put("text", text)
                put("source", source)
            }.toString()
            val req = Request.Builder()
                .url("$base/subtitle")
                .post(payload.toRequestBody(jsonType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = "HTTP ${resp.code} fra telefon"
                    TvSenderBus.recordSent(text, false, err)
                    return@withContext Result.failure(IllegalStateException(err))
                }
                TvSenderBus.recordSent(text, true, "Sendt til $base")
                Result.success(Unit)
            }
        } catch (e: Exception) {
            val err = "Wi-Fi sendefeil: ${e.localizedMessage ?: "Utilgjengelig"}"
            TvSenderBus.recordSent(text, false, err)
            Result.failure(e)
        }
    }

    private fun findLocalWifiIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "192.168.1.x"
            val candidates = mutableListOf<String>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress.orEmpty()
                        if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                            candidates.add(host)
                        }
                    }
                }
            }
            candidates.firstOrNull { it.startsWith("192.168.") } ?: candidates.firstOrNull() ?: "192.168.1.x"
        }.getOrDefault("192.168.1.x")
    }

    fun release() {
        stopDiscoveringPhones()
        stopServer()
    }
}
