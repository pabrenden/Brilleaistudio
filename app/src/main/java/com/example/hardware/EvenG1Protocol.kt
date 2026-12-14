package com.example.hardware

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.CRC32

/**
 * Even Realities G1 BLE Nordic UART Protocol helpers (aligned with g1_flutter_blue_plus & EvenDemoApp specs).
 */
object EvenG1Protocol {
    val NORDIC_UART_SERVICE_UUID: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    val NORDIC_UART_RX_UUID: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    val NORDIC_UART_TX_UUID: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val CMD_BRIGHTNESS: Byte = 0x01
    const val CMD_SILENT_MODE: Byte = 0x03
    const val CMD_HEAD_UP: Byte = 0x0B
    const val CMD_MIC_CONTROL: Byte = 0x0E
    const val CMD_BMP_CHUNK: Byte = 0x15
    const val CMD_BMP_CRC: Byte = 0x16
    const val CMD_CLEAR_SCREEN: Byte = 0x18
    const val CMD_QUICK_NOTE: Byte = 0x1E
    const val CMD_BMP_END: Byte = 0x20
    const val CMD_HEARTBEAT: Byte = 0x25
    const val CMD_BATTERY: Byte = 0x2C
    const val CMD_SEND_TEXT: Byte = 0x4E
    const val CMD_DEVICE_EVENT: Byte = 0xF5.toByte()
    const val ACK_SUCCESS: Byte = 0xC9.toByte()

    const val SCREEN_STATUS_NEW_TEXT: Byte = 0x31
    const val SCREEN_STATUS_AI_DISPLAYING: Byte = 0x41
    const val SCREEN_STATUS_AI_DONE: Byte = 0x71

    private val BMP_STORAGE_ADDRESS = byteArrayOf(0x00, 0x1C, 0x00, 0x00)
    private var seqCounter = 0

    fun nextSeq(): Byte {
        seqCounter = (seqCounter + 1) and 0xFF
        return seqCounter.toByte()
    }

    fun buildHeartbeatPacket(): ByteArray {
        val seq = nextSeq()
        return byteArrayOf(CMD_HEARTBEAT, 0x06, 0x00, seq, 0x04, seq)
    }

    fun buildClearScreenPacket(): ByteArray = byteArrayOf(CMD_CLEAR_SCREEN)

    fun buildMicControlPacket(enable: Boolean): ByteArray =
        byteArrayOf(CMD_MIC_CONTROL, if (enable) 0x01 else 0x00)

    fun buildBrightnessPacket(level0to42: Int, autoBrightness: Boolean = false): ByteArray =
        byteArrayOf(
            CMD_BRIGHTNESS,
            level0to42.coerceIn(0, 42).toByte(),
            if (autoBrightness) 0x01 else 0x00
        )

    fun buildSilentModePacket(silent: Boolean): ByteArray =
        byteArrayOf(CMD_SILENT_MODE, if (silent) 0x0C else 0x0A)

    fun buildHeadUpPacket(enabled: Boolean, angleDeg: Int = 25): ByteArray =
        byteArrayOf(
            CMD_HEAD_UP,
            if (enabled) 0x01 else 0x00,
            angleDeg.coerceIn(0, 60).toByte()
        )

    fun buildBatteryQueryPacket(): ByteArray =
        byteArrayOf(CMD_BATTERY, 0x01)

    fun buildTextPackets(
        text: String,
        currentPage: Int = 1,
        totalPages: Int = 1,
        screenStatus: Byte = SCREEN_STATUS_NEW_TEXT,
        maxChunkBytes: Int = 190
    ): List<ByteArray> {
        val formatted = wrapForG1Display(text)
        val allBytes = formatted.toByteArray(StandardCharsets.UTF_8)
        val safeChunk = maxChunkBytes.coerceIn(14, 190)
        val chunks = if (allBytes.isEmpty()) {
            listOf(ByteArray(0))
        } else {
            allBytes.toList().chunked(safeChunk).map { it.toByteArray() }
        }

        val seq = nextSeq()
        val totalPackages = chunks.size.coerceAtMost(255)
        return chunks.mapIndexed { index, chunk ->
            val packet = ByteArray(9 + chunk.size)
            packet[0] = CMD_SEND_TEXT
            packet[1] = seq
            packet[2] = totalPackages.toByte()
            packet[3] = index.toByte()
            packet[4] = screenStatus
            packet[5] = 0x00
            packet[6] = 0x00
            packet[7] = currentPage.coerceIn(0, 255).toByte()
            packet[8] = totalPages.coerceIn(1, 255).toByte()
            System.arraycopy(chunk, 0, packet, 9, chunk.size)
            packet
        }
    }

    /**
     * Single-packet (<=190B) raw 0x4E text frame that preserves spaces/newlines for high-FPS G1 games.
     */
    fun buildRawTextFramePacket(rawGridText: String, screenStatus: Byte = 0x31): ByteArray {
        val bytes = rawGridText.toByteArray(StandardCharsets.UTF_8)
        val len = bytes.size.coerceAtMost(190)
        val seq = nextSeq()
        val packet = ByteArray(9 + len)
        packet[0] = CMD_SEND_TEXT
        packet[1] = seq
        packet[2] = 0x01
        packet[3] = 0x00
        packet[4] = screenStatus
        packet[5] = 0x00
        packet[6] = 0x00
        packet[7] = 0x01
        packet[8] = 0x01
        System.arraycopy(bytes, 0, packet, 9, len)
        return packet
    }

    /**
     * Builds the Even G1 0x15 BMP chunk stream + 0x20 end marker + 0x16 CRC32 packet.
     */
    data class BmpTransferBundle(
        val dataPackets: List<ByteArray>,
        val endPacket: ByteArray,
        val crcPacket: ByteArray
    )

    fun buildBmpTransferBundle(bmpBytes: ByteArray): BmpTransferBundle {
        val chunkSize = 194
        val chunks = bmpBytes.toList().chunked(chunkSize).map { it.toByteArray() }
        val packets = chunks.mapIndexed { idx, chunk ->
            if (idx == 0) {
                val p = ByteArray(2 + BMP_STORAGE_ADDRESS.size + chunk.size)
                p[0] = CMD_BMP_CHUNK
                p[1] = (idx and 0xFF).toByte()
                System.arraycopy(BMP_STORAGE_ADDRESS, 0, p, 2, BMP_STORAGE_ADDRESS.size)
                System.arraycopy(chunk, 0, p, 2 + BMP_STORAGE_ADDRESS.size, chunk.size)
                p
            } else {
                val p = ByteArray(2 + chunk.size)
                p[0] = CMD_BMP_CHUNK
                p[1] = (idx and 0xFF).toByte()
                System.arraycopy(chunk, 0, p, 2, chunk.size)
                p
            }
        }

        val endPacket = byteArrayOf(CMD_BMP_END, 0x0D, 0x0E)

        val crc = CRC32().apply {
            update(BMP_STORAGE_ADDRESS)
            update(bmpBytes)
        }.value
        val crcPacket = ByteBuffer.allocate(5).order(ByteOrder.BIG_ENDIAN).apply {
            put(CMD_BMP_CRC)
            putInt(crc.toInt())
        }.array()

        return BmpTransferBundle(packets, endPacket, crcPacket)
    }

    fun wrapForG1Display(raw: String, maxCols: Int = 40, maxLines: Int = 5): String {
        val words = raw.replace("\r", "").replace("\n", " \n ").split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            if (word == "\n") {
                lines.add(current.toString().trimEnd())
                current = StringBuilder()
                continue
            }
            if (word.isEmpty()) continue
            if (current.isEmpty()) {
                current.append(word.take(maxCols))
            } else if (current.length + 1 + word.length <= maxCols) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word.take(maxCols))
            }
            if (lines.size >= maxLines) break
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines.take(maxLines).joinToString("\n")
    }

    fun isEvenG1Device(name: String?): Boolean {
        val n = name?.lowercase().orEmpty()
        return "even g1" in n || n.startsWith("g1_") || ("g1" in n && ("_l_" in n || "_r_" in n))
    }

    fun isLeftArm(name: String?): Boolean {
        val n = name?.lowercase().orEmpty()
        return "_l_" in n || n.endsWith("_l") || " left" in n
    }

    fun isRightArm(name: String?): Boolean {
        val n = name?.lowercase().orEmpty()
        return "_r_" in n || n.endsWith("_r") || " right" in n
    }
}
