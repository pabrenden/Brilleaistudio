package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.DiscoveredDevice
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

private const val TAG = "BleDeviceHub"

data class G1ConnectionStatus(
    val leftConnected: Boolean = false,
    val rightConnected: Boolean = false,
    val leftName: String? = null,
    val rightName: String? = null,
    val leftBatteryPct: Int? = null,
    val rightBatteryPct: Int? = null,
    val g1BrightnessLevel: Int = 28,
    val silentMode: Boolean = false,
    val headUpEnabled: Boolean = true,
    val headUpAngleDeg: Int = 25,
    val lastAckHex: String? = null,
    val flicConnectedName: String? = null,
    val autoReconnectActive: Boolean = false,
    val reconnectCount: Int = 0,
    val g1MicActive: Boolean = false,
    val g1MicPackets: Long = 0L,
    val g1MicBytes: Long = 0L
) {
    val anyGlassesConnected: Boolean get() = leftConnected || rightConnected
}

class BleDeviceHub(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = _devices.asStateFlow()

    private val _g1Status = MutableStateFlow(G1ConnectionStatus())
    val g1Status: StateFlow<G1ConnectionStatus> = _g1Status.asStateFlow()

    private val _bleStatusMessage = MutableStateFlow("Klar for Bluetooth-skanning")
    val bleStatusMessage: StateFlow<String> = _bleStatusMessage.asStateFlow()

    private val _flicBleEvents = MutableSharedFlow<FlicGesture>(extraBufferCapacity = 16)
    val flicBleEvents: SharedFlow<FlicGesture> = _flicBleEvents.asSharedFlow()

    private val _g1TouchEvents = MutableSharedFlow<Pair<Boolean, Byte>>(extraBufferCapacity = 16)
    val g1TouchEvents: SharedFlow<Pair<Boolean, Byte>> = _g1TouchEvents.asSharedFlow()

    private val discoveredMap = LinkedHashMap<String, DiscoveredDevice>()
    private val btDeviceCache = HashMap<String, BluetoothDevice>()

    private var leftGatt: BluetoothGatt? = null
    private var rightGatt: BluetoothGatt? = null
    private var leftRxChar: BluetoothGattCharacteristic? = null
    private var rightRxChar: BluetoothGattCharacteristic? = null
    private var leftMtu: Int = 23
    private var rightMtu: Int = 23
    private var leftServicesRequested = false
    private var rightServicesRequested = false
    private var flicGatt: BluetoothGatt? = null

    private var leftTargetDevice: Pair<BluetoothDevice, String>? = null
    private var rightTargetDevice: Pair<BluetoothDevice, String>? = null
    private var flicTargetDevice: Pair<BluetoothDevice, String>? = null
    private var manualDisconnect = false

    private val g1WriteMutex = Mutex()
    private var heartbeatJob: Job? = null
    private var scanJob: Job? = null
    private var leftReconnectJob: Job? = null
    private var rightReconnectJob: Job? = null
    private var flicReconnectJob: Job? = null

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun loadBondedDevices() {
        if (!hasBlePermissions()) return
        val bonded = bluetoothAdapter?.bondedDevices.orEmpty()
        bonded.forEach { device ->
            val name = device.name ?: "Ukjent Bluetooth-enhet"
            btDeviceCache[device.address] = device
            discoveredMap[device.address] = DiscoveredDevice(
                address = device.address,
                name = name,
                rssi = -55,
                isFlicLikely = isFlicName(name),
                isGlassesLikely = isGlassesName(name),
                isConnected = isAddressConnected(device.address),
                isBonded = true
            )
        }
        publishDevices()
    }

    @SuppressLint("MissingPermission")
    fun autoConnectBondedDevices() {
        if (!hasBlePermissions() || !isBluetoothEnabled()) return
        loadBondedDevices()
        val bonded = discoveredMap.values.filter { it.isGlassesLikely || it.isFlicLikely }
        if (bonded.isEmpty()) return
        bonded.forEach { dev ->
            if (!dev.isConnected) {
                if (dev.isFlicLikely && flicGatt == null) {
                    connectDevice(dev)
                } else if (EvenG1Protocol.isLeftArm(dev.name) && leftGatt == null) {
                    connectDevice(dev)
                } else if (EvenG1Protocol.isRightArm(dev.name) && rightGatt == null) {
                    connectDevice(dev)
                } else if (dev.isGlassesLikely && leftGatt == null && !EvenG1Protocol.isRightArm(dev.name)) {
                    connectDevice(dev)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasBlePermissions()) {
            _bleStatusMessage.value = "Bluetooth-tillatelse kreves for å skanne"
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _bleStatusMessage.value = "Slå på Bluetooth på telefonen først"
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _bleStatusMessage.value = "BLE-skanner er ikke tilgjengelig på enheten"
            return
        }

        loadBondedDevices()
        stopScan()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        _isScanning.value = true
        _bleStatusMessage.value = "Søker etter Even G1-briller og Flic-knapper…"

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure { err ->
            _isScanning.value = false
            _bleStatusMessage.value = "Skanning feilet: ${err.localizedMessage}"
        }

        scanJob = scope.launch {
            delay(14_000L)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (_isScanning.value && hasBlePermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        _isScanning.value = false
        if (_devices.value.isNotEmpty()) {
            _bleStatusMessage.value = "Fant ${_devices.value.size} enhet(er)"
        }
    }

    @SuppressLint("MissingPermission")
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: return
            val hasNus = result.scanRecord?.serviceUuids?.any {
                it.uuid == EvenG1Protocol.NORDIC_UART_SERVICE_UUID
            } == true

            btDeviceCache[device.address] = device
            val existing = discoveredMap[device.address]
            discoveredMap[device.address] = DiscoveredDevice(
                address = device.address,
                name = name,
                rssi = result.rssi,
                isFlicLikely = isFlicName(name),
                isGlassesLikely = hasNus || isGlassesName(name),
                isConnected = isAddressConnected(device.address),
                isBonded = existing?.isBonded ?: false
            )
            publishDevices()
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
            _bleStatusMessage.value = "BLE-skann feilkode: $errorCode"
        }
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(deviceInfo: DiscoveredDevice) {
        if (!hasBlePermissions()) {
            _bleStatusMessage.value = "Mangler Bluetooth-tillatelse"
            return
        }
        val btDevice = btDeviceCache[deviceInfo.address]
            ?: bluetoothAdapter?.getRemoteDevice(deviceInfo.address)
            ?: return

        stopScan()
        manualDisconnect = false
        syncBackgroundService()

        if (deviceInfo.isFlicLikely) {
            flicTargetDevice = btDevice to deviceInfo.name
            flicReconnectJob?.cancel()
            _bleStatusMessage.value = "Kobler til Flic (${deviceInfo.name})…"
            flicGatt?.close()
            flicGatt = btDevice.connectGatt(context, true, createFlicGattCallback(deviceInfo.name), BluetoothDevice.TRANSPORT_LE)
            _g1Status.value = _g1Status.value.copy(autoReconnectActive = true)
            return
        }

        val isLeft = EvenG1Protocol.isLeftArm(deviceInfo.name)
        val isRight = EvenG1Protocol.isRightArm(deviceInfo.name)

        when {
            isLeft -> {
                leftTargetDevice = btDevice to deviceInfo.name
                leftReconnectJob?.cancel()
                _bleStatusMessage.value = "Kobler til G1 Venstre (${deviceInfo.name})…"
                leftGatt?.close()
                leftGatt = btDevice.connectGatt(context, false, createG1Callback(isLeft = true, deviceInfo.name), BluetoothDevice.TRANSPORT_LE)
            }
            isRight -> {
                rightTargetDevice = btDevice to deviceInfo.name
                rightReconnectJob?.cancel()
                _bleStatusMessage.value = "Kobler til G1 Høyre (${deviceInfo.name})…"
                rightGatt?.close()
                rightGatt = btDevice.connectGatt(context, false, createG1Callback(isLeft = false, deviceInfo.name), BluetoothDevice.TRANSPORT_LE)
            }
            else -> {
                leftTargetDevice = btDevice to deviceInfo.name
                leftReconnectJob?.cancel()
                _bleStatusMessage.value = "Kobler til brille/BLE (${deviceInfo.name})…"
                leftGatt?.close()
                leftGatt = btDevice.connectGatt(context, false, createG1Callback(isLeft = true, deviceInfo.name), BluetoothDevice.TRANSPORT_LE)
            }
        }
        _g1Status.value = _g1Status.value.copy(autoReconnectActive = true)
    }

    @SuppressLint("MissingPermission")
    fun disconnectAll() {
        manualDisconnect = true
        heartbeatJob?.cancel()
        heartbeatJob = null
        leftReconnectJob?.cancel()
        rightReconnectJob?.cancel()
        flicReconnectJob?.cancel()
        leftTargetDevice = null
        rightTargetDevice = null
        flicTargetDevice = null
        runCatching { leftGatt?.disconnect(); leftGatt?.close() }
        runCatching { rightGatt?.disconnect(); rightGatt?.close() }
        runCatching { flicGatt?.disconnect(); flicGatt?.close() }
        leftGatt = null
        rightGatt = null
        flicGatt = null
        leftRxChar = null
        rightRxChar = null
        _g1Status.value = G1ConnectionStatus()
        refreshConnectionFlags()
        GlassesConnectionService.stop(context)
        _bleStatusMessage.value = "Frakoblet alle BLE-enheter"
    }

    private var textSendJob: Job? = null
    private var bmpSendJob: Job? = null
    @Volatile
    private var latestPendingBmp: ByteArray? = null

    private fun currentMaxPayloadBytes(): Int {
        val st = _g1Status.value
        val activeMtus = buildList {
            if (st.leftConnected) add(leftMtu)
            if (st.rightConnected) add(rightMtu)
        }
        val minMtu = activeMtus.minOrNull() ?: 251
        // If MTU hasn't updated from 23 yet, try 190 only if MTU > 23, else safe 14-190
        return if (minMtu <= 23) 18 else (minMtu - 14).coerceIn(18, 190)
    }

    fun sendHudTextToG1(
        text: String,
        page: Int = 1,
        totalPages: Int = 1,
        screenStatus: Byte = EvenG1Protocol.SCREEN_STATUS_NEW_TEXT,
        exitMicFirst: Boolean = false
    ) {
        if (!_g1Status.value.anyGlassesConnected || text.isBlank()) return
        bmpSendJob?.cancel()
        latestPendingBmp = null
        textSendJob?.cancel()
        textSendJob = scope.launch {
            if (exitMicFirst) {
                writeToG1Suspend(EvenG1Protocol.buildMicControlPacket(false))
                delay(45L)
            }
            val maxChunk = currentMaxPayloadBytes()
            val packets = EvenG1Protocol.buildTextPackets(
                text = text,
                currentPage = page,
                totalPages = totalPages,
                screenStatus = screenStatus,
                maxChunkBytes = maxChunk
            )
            packets.forEachIndexed { idx, packet ->
                writeToG1Suspend(packet)
                if (idx < packets.lastIndex) delay(16L)
            }
        }
    }

    fun sendFastGameFrameToG1(gridText: String) {
        if (!_g1Status.value.anyGlassesConnected || gridText.isBlank()) return
        val pkt = EvenG1Protocol.buildRawTextFramePacket(gridText)
        bmpSendJob?.cancel()
        latestPendingBmp = null
        textSendJob?.cancel()
        textSendJob = scope.launch {
            writeToG1Suspend(pkt)
        }
    }

    fun sendHudBmpToG1(bmpBytes: ByteArray, exitEvenAiFirst: Boolean = false) {
        if (!_g1Status.value.anyGlassesConnected || bmpBytes.isEmpty()) return
        textSendJob?.cancel()
        latestPendingBmp = bmpBytes
        if (bmpSendJob?.isActive == true && !exitEvenAiFirst) return
        if (exitEvenAiFirst) {
            bmpSendJob?.cancel()
        }
        bmpSendJob = scope.launch {
            if (exitEvenAiFirst) {
                writeToG1Suspend(EvenG1Protocol.buildMicControlPacket(false))
                delay(40L)
                writeToG1Suspend(EvenG1Protocol.buildClearScreenPacket())
                delay(40L)
            }
            while (isActive) {
                val frame = latestPendingBmp ?: break
                latestPendingBmp = null
                val bundle = EvenG1Protocol.buildBmpTransferBundle(frame)
                bundle.dataPackets.forEach { pkt ->
                    writeToG1Suspend(pkt)
                    delay(10L)
                }
                delay(16L)
                writeToG1Suspend(bundle.endPacket)
                delay(16L)
                writeToG1Suspend(bundle.crcPacket)
                delay(22L)
            }
        }
    }

    fun clearG1Display() {
        if (!_g1Status.value.anyGlassesConnected) return
        textSendJob?.cancel()
        bmpSendJob?.cancel()
        latestPendingBmp = null
        scope.launch {
            writeToG1Suspend(EvenG1Protocol.buildClearScreenPacket())
        }
    }

    @SuppressLint("MissingPermission")
    fun setG1MicEnabled(enable: Boolean) {
        val pkt = EvenG1Protocol.buildMicControlPacket(enable)
        _g1Status.value = _g1Status.value.copy(g1MicActive = enable)
        if (!_g1Status.value.anyGlassesConnected) return
        scope.launch {
            // Even G1 routes mic via Right arm (fallback to Left if only Left is connected)
            val targetGatt = rightGatt ?: leftGatt
            val targetChar = rightRxChar ?: leftRxChar
            if (targetGatt != null && targetChar != null && hasBlePermissions()) {
                writeCharacteristicCompat(targetGatt, targetChar, pkt)
            }
        }
    }

    fun setG1Brightness(level0to42: Int, autoBrightness: Boolean = false) {
        val clamped = level0to42.coerceIn(0, 42)
        _g1Status.value = _g1Status.value.copy(g1BrightnessLevel = clamped)
        if (!_g1Status.value.anyGlassesConnected) return
        scope.launch {
            writeToG1Suspend(EvenG1Protocol.buildBrightnessPacket(clamped, autoBrightness))
        }
    }

    fun setG1SilentMode(silent: Boolean) {
        _g1Status.value = _g1Status.value.copy(silentMode = silent)
        if (!_g1Status.value.anyGlassesConnected) return
        scope.launch {
            writeToG1Suspend(EvenG1Protocol.buildSilentModePacket(silent))
        }
    }

    fun setG1HeadUp(enabled: Boolean, angleDeg: Int = _g1Status.value.headUpAngleDeg) {
        val clampedAngle = angleDeg.coerceIn(0, 60)
        _g1Status.value = _g1Status.value.copy(headUpEnabled = enabled, headUpAngleDeg = clampedAngle)
        if (!_g1Status.value.anyGlassesConnected) return
        scope.launch {
            writeToG1Suspend(EvenG1Protocol.buildHeadUpPacket(enabled, clampedAngle))
        }
    }

    fun queryG1Battery() {
        if (!_g1Status.value.anyGlassesConnected) return
        scope.launch {
            writeToG1Suspend(EvenG1Protocol.buildBatteryQueryPacket())
        }
    }

    private suspend fun writeToG1Suspend(packet: ByteArray) {
        g1WriteMutex.withLock {
            writeToG1(packet)
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeToG1(packet: ByteArray) {
        if (!hasBlePermissions()) return
        leftGatt?.let { gatt ->
            leftRxChar?.let { char -> writeCharacteristicCompat(gatt, char, packet) }
        }
        rightGatt?.let { gatt ->
            rightRxChar?.let { char -> writeCharacteristicCompat(gatt, char, packet) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeCharacteristicCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        val supportsNoResp =
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
        val writeType = if (supportsNoResp) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(characteristic, value, writeType)
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = value
            @Suppress("DEPRECATION")
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }
    }

    @SuppressLint("MissingPermission")
    private fun createG1Callback(isLeft: Boolean, deviceName: String) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d(TAG, "G1 connected (${if (isLeft) "L" else "R"}): $deviceName")
                if (isLeft) {
                    leftMtu = 23
                    leftServicesRequested = false
                } else {
                    rightMtu = 23
                    rightServicesRequested = false
                }
                gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                val mtuReqOk = gatt.requestMtu(251)
                if (!mtuReqOk) {
                    if (isLeft) leftServicesRequested = true else rightServicesRequested = true
                    gatt.discoverServices()
                } else {
                    scope.launch {
                        delay(900L)
                        val alreadyRequested = if (isLeft) leftServicesRequested else rightServicesRequested
                        if (!alreadyRequested && hasBlePermissions()) {
                            if (isLeft) leftServicesRequested = true else rightServicesRequested = true
                            gatt.discoverServices()
                        }
                    }
                }
                _g1Status.value = if (isLeft) {
                    _g1Status.value.copy(leftConnected = true, leftName = deviceName, autoReconnectActive = true)
                } else {
                    _g1Status.value.copy(rightConnected = true, rightName = deviceName, autoReconnectActive = true)
                }
                _bleStatusMessage.value = "Tilkoblet $deviceName (bakgrunnssikret)"
                ensureHeartbeatRunning()
                syncBackgroundService()
                refreshConnectionFlags()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (isLeft) {
                    leftRxChar = null
                    leftMtu = 23
                    leftServicesRequested = false
                    _g1Status.value = _g1Status.value.copy(leftConnected = false, leftName = null)
                } else {
                    rightRxChar = null
                    rightMtu = 23
                    rightServicesRequested = false
                    _g1Status.value = _g1Status.value.copy(rightConnected = false, rightName = null)
                }
                refreshConnectionFlags()
                if (!manualDisconnect) {
                    _bleStatusMessage.value = "Mistet $deviceName – kobler til på nytt automatisk…"
                    scheduleG1Reconnect(isLeft)
                } else {
                    _bleStatusMessage.value = "Frakoblet $deviceName"
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d(TAG, "G1 MTU changed (${if (isLeft) "L" else "R"}): $mtu status=$status")
            if (isLeft) leftMtu = mtu else rightMtu = mtu
            val alreadyRequested = if (isLeft) leftServicesRequested else rightServicesRequested
            if (!alreadyRequested && hasBlePermissions()) {
                if (isLeft) leftServicesRequested = true else rightServicesRequested = true
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            val nus = gatt.getService(EvenG1Protocol.NORDIC_UART_SERVICE_UUID) ?: return
            val rx = nus.getCharacteristic(EvenG1Protocol.NORDIC_UART_RX_UUID)
            val tx = nus.getCharacteristic(EvenG1Protocol.NORDIC_UART_TX_UUID)
            if (isLeft) leftRxChar = rx else rightRxChar = rx

            if (tx != null) {
                gatt.setCharacteristicNotification(tx, true)
                val cccd = tx.getDescriptor(EvenG1Protocol.CCCD_UUID)
                if (cccd != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    } else {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        gatt.writeDescriptor(cccd)
                    }
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleG1Notify(isLeft, value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            characteristic.value?.let { handleG1Notify(isLeft, it) }
        }
    }

    private fun handleG1Notify(isLeft: Boolean, value: ByteArray) {
        if (value.isEmpty()) return
        val cmd = value[0]
        when {
            cmd == EvenG1Protocol.ACK_SUCCESS -> {
                _g1Status.value = _g1Status.value.copy(lastAckHex = "0xC9 OK")
            }
            cmd == EvenG1Protocol.CMD_DEVICE_EVENT && value.size > 1 -> {
                val subByte = value[1]
                val sub = subByte.toInt() and 0xFF
                val side = if (isLeft) "L" else "R"
                _g1Status.value = _g1Status.value.copy(lastAckHex = "G1 $side Touch 0x${sub.toString(16)}")
                _g1TouchEvents.tryEmit(isLeft to subByte)
            }
            (cmd.toInt() and 0xFF) == 0x2C && value.size >= 2 -> {
                val pct = if (value.size >= 3 && (value[1].toInt() and 0xFF) == 0x66) {
                    value[2].toInt() and 0xFF
                } else {
                    value[1].toInt() and 0xFF
                }.coerceIn(0, 100)
                val st = _g1Status.value
                _g1Status.value = if (isLeft) {
                    st.copy(leftBatteryPct = pct, lastAckHex = "G1 L Batteri $pct%")
                } else {
                    st.copy(rightBatteryPct = pct, lastAckHex = "G1 R Batteri $pct%")
                }
            }
            (cmd.toInt() and 0xFF) == 0xF1 -> {
                // Even G1 LC3 audio stream frame
                val st = _g1Status.value
                _g1Status.value = st.copy(
                    g1MicActive = true,
                    g1MicPackets = st.g1MicPackets + 1,
                    g1MicBytes = st.g1MicBytes + value.size
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createFlicGattCallback(deviceName: String) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _g1Status.value = _g1Status.value.copy(flicConnectedName = deviceName, autoReconnectActive = true)
                _bleStatusMessage.value = "Flic BLE koblet til ($deviceName)"
                gatt.discoverServices()
                syncBackgroundService()
                refreshConnectionFlags()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _g1Status.value = _g1Status.value.copy(flicConnectedName = null)
                refreshConnectionFlags()
                if (!manualDisconnect) {
                    _bleStatusMessage.value = "Flic mistet ($deviceName) – gjenoppkobler…"
                    scheduleFlicReconnect()
                } else {
                    _bleStatusMessage.value = "Flic frakoblet ($deviceName)"
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            // Enable notifications on any notify-capable characteristic exposed by Flic / BLE button
            gatt.services.forEach { service ->
                service.characteristics.forEach { char ->
                    val props = char.properties
                    if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                        (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                    ) {
                        gatt.setCharacteristicNotification(char, true)
                        val cccd = char.getDescriptor(EvenG1Protocol.CCCD_UUID)
                        if (cccd != null) {
                            val enableVal = if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            } else {
                                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                gatt.writeDescriptor(cccd, enableVal)
                            } else {
                                @Suppress("DEPRECATION")
                                cccd.value = enableVal
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(cccd)
                            }
                        }
                    }
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            emitFlicNotification(characteristic.uuid, value)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            characteristic.value?.let { emitFlicNotification(characteristic.uuid, it) }
        }
    }

    private fun emitFlicNotification(uuid: UUID, bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val code = bytes[0].toInt() and 0xFF
        val gesture = when (code) {
            0x02 -> FlicGesture.DOUBLE_CLICK
            0x03, 0x04 -> FlicGesture.HOLD
            else -> FlicGesture.SINGLE_CLICK
        }
        Log.d(TAG, "BLE button notify $uuid -> $gesture")
        _flicBleEvents.tryEmit(gesture)
    }

    @SuppressLint("MissingPermission")
    private fun scheduleG1Reconnect(isLeft: Boolean) {
        if (manualDisconnect || !hasBlePermissions() || !isBluetoothEnabled()) return
        val target = (if (isLeft) leftTargetDevice else rightTargetDevice) ?: return
        val job = scope.launch {
            delay(1_800L)
            if (manualDisconnect || !hasBlePermissions()) return@launch
            val (device, name) = target
            _g1Status.value = _g1Status.value.copy(
                reconnectCount = _g1Status.value.reconnectCount + 1,
                autoReconnectActive = true
            )
            if (isLeft) {
                leftGatt?.close()
                leftGatt = device.connectGatt(context, true, createG1Callback(isLeft = true, name), BluetoothDevice.TRANSPORT_LE)
            } else {
                rightGatt?.close()
                rightGatt = device.connectGatt(context, true, createG1Callback(isLeft = false, name), BluetoothDevice.TRANSPORT_LE)
            }
        }
        if (isLeft) {
            leftReconnectJob?.cancel()
            leftReconnectJob = job
        } else {
            rightReconnectJob?.cancel()
            rightReconnectJob = job
        }
    }

    @SuppressLint("MissingPermission")
    private fun scheduleFlicReconnect() {
        if (manualDisconnect || !hasBlePermissions() || !isBluetoothEnabled()) return
        val target = flicTargetDevice ?: return
        flicReconnectJob?.cancel()
        flicReconnectJob = scope.launch {
            delay(2_000L)
            if (manualDisconnect || !hasBlePermissions()) return@launch
            val (device, name) = target
            _g1Status.value = _g1Status.value.copy(
                reconnectCount = _g1Status.value.reconnectCount + 1,
                autoReconnectActive = true
            )
            flicGatt?.close()
            flicGatt = device.connectGatt(context, true, createFlicGattCallback(name), BluetoothDevice.TRANSPORT_LE)
        }
    }

    private fun syncBackgroundService() {
        val st = _g1Status.value
        val activeNames = listOfNotNull(
            st.leftName,
            st.rightName,
            st.flicConnectedName
        )
        val summary = if (activeNames.isNotEmpty()) {
            "Tilkoblet: ${activeNames.joinToString(" • ")}"
        } else {
            "Holder Even G1 / Flic Bluetooth-kobling klar i bakgrunn"
        }
        GlassesConnectionService.startOrUpdate(context, summary)
    }

    private fun ensureHeartbeatRunning() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            delay(1_200L)
            while (isActive && _g1Status.value.anyGlassesConnected) {
                writeToG1Suspend(EvenG1Protocol.buildHeartbeatPacket())
                delay(200L)
                writeToG1Suspend(EvenG1Protocol.buildBatteryQueryPacket())
                delay(12_000L)
            }
        }
    }

    private fun isAddressConnected(address: String): Boolean {
        return leftGatt?.device?.address == address && _g1Status.value.leftConnected ||
            rightGatt?.device?.address == address && _g1Status.value.rightConnected ||
            flicGatt?.device?.address == address && _g1Status.value.flicConnectedName != null
    }

    private fun refreshConnectionFlags() {
        discoveredMap.entries.forEach { (addr, dev) ->
            discoveredMap[addr] = dev.copy(isConnected = isAddressConnected(addr))
        }
        publishDevices()
    }

    private fun publishDevices() {
        _devices.value = discoveredMap.values
            .sortedWith(
                compareByDescending<DiscoveredDevice> { it.isConnected }
                    .thenByDescending { it.isGlassesLikely || it.isFlicLikely }
                    .thenByDescending { it.rssi }
            )
    }

    private fun isFlicName(name: String): Boolean {
        val l = name.lowercase()
        return "flic" in l || "button" in l || "clicker" in l
    }

    private fun isGlassesName(name: String): Boolean {
        val l = name.lowercase()
        return EvenG1Protocol.isEvenG1Device(name) ||
            "xreal" in l || "rokid" in l || "ray-ban" in l || "viture" in l || "glass" in l || "brille" in l
    }

    fun release() {
        stopScan()
        disconnectAll()
    }
}
