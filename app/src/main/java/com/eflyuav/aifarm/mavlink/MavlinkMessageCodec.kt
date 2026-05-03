package com.eflyuav.aifarm.mavlink

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

object MavlinkMessageCodec {
    private const val MAVLINK2_MAGIC = 0xFD
    const val MSG_ID_HEARTBEAT = 0
    const val MSG_ID_SYS_STATUS = 1
    const val MSG_ID_SYSTEM_TIME = 2
    const val MSG_ID_GPS_RAW_INT = 24
    const val MSG_ID_ATTITUDE = 30
    const val MSG_ID_VFR_HUD = 74
    const val MSG_ID_COMMAND_LONG = 76
    const val MSG_ID_COMMAND_ACK = 77
    const val MSG_ID_STATUSTEXT = 253

    private const val CRC_EXTRA_HEARTBEAT = 50
    private const val CRC_EXTRA_COMMAND_LONG = 152

    fun heartbeat(seq: Int, systemId: Int, componentId: Int): ByteArray {
        val payload = ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0)
            put(6.toByte()) // MAV_TYPE_GCS
            put(8.toByte()) // MAV_AUTOPILOT_INVALID
            put(0.toByte())
            put(4.toByte()) // MAV_STATE_ACTIVE
            put(3.toByte())
        }.array()
        return packet(seq, systemId, componentId, MSG_ID_HEARTBEAT, payload, CRC_EXTRA_HEARTBEAT)
    }

    fun commandLong(
        seq: Int,
        systemId: Int,
        componentId: Int,
        targetSystem: Int,
        targetComponent: Int,
        command: Int,
        confirmation: Int = 0,
        param1: Float = 0f,
        param2: Float = 0f,
        param3: Float = 0f,
        param4: Float = 0f,
        param5: Float = 0f,
        param6: Float = 0f,
        param7: Float = 0f
    ): ByteArray {
        val payload = ByteBuffer.allocate(33).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(param1)
            putFloat(param2)
            putFloat(param3)
            putFloat(param4)
            putFloat(param5)
            putFloat(param6)
            putFloat(param7)
            putShort(command.toShort())
            put(targetSystem.toByte())
            put(targetComponent.toByte())
            put(confirmation.toByte())
        }.array()
        return packet(seq, systemId, componentId, MSG_ID_COMMAND_LONG, payload, CRC_EXTRA_COMMAND_LONG)
    }

    fun parsePackets(input: ByteArray, length: Int, pending: MutableList<Byte> = mutableListOf()): List<MavlinkPacket> {
        for (i in 0 until length) {
            pending.add(input[i])
        }

        val packets = mutableListOf<MavlinkPacket>()
        while (pending.size >= 12) {
            val magicIndex = pending.indexOfFirst { (it.toInt() and 0xFF) == MAVLINK2_MAGIC }
            if (magicIndex < 0) {
                pending.clear()
                break
            }
            if (magicIndex > 0) {
                repeat(magicIndex) { pending.removeAt(0) }
            }
            if (pending.size < 12) {
                break
            }

            val payloadLength = pending[1].toInt() and 0xFF
            val incompatFlags = pending[2].toInt() and 0xFF
            val signatureLength = if ((incompatFlags and 0x01) != 0) 13 else 0
            val packetLength = 10 + payloadLength + 2 + signatureLength
            if (pending.size < packetLength) {
                break
            }

            val raw = ByteArray(packetLength)
            for (i in 0 until packetLength) {
                raw[i] = pending.removeAt(0)
            }

            val header = raw.copyOfRange(1, 10)
            val payload = raw.copyOfRange(10, 10 + payloadLength)
            val receivedCrc = (raw[10 + payloadLength].toInt() and 0xFF) or
                ((raw[11 + payloadLength].toInt() and 0xFF) shl 8)
            val messageId = (raw[7].toInt() and 0xFF) or
                ((raw[8].toInt() and 0xFF) shl 8) or
                ((raw[9].toInt() and 0xFF) shl 16)
            val crcExtra = crcExtraFor(messageId)
            val crcOk = crcExtra == null || x25Crc(header, payload, crcExtra) == receivedCrc

            packets += MavlinkPacket(
                sequence = raw[4].toInt() and 0xFF,
                systemId = raw[5].toInt() and 0xFF,
                componentId = raw[6].toInt() and 0xFF,
                messageId = messageId,
                payload = payload,
                crcOk = crcOk
            )
        }
        return packets
    }

    fun decodeCommandAck(packet: MavlinkPacket): CommandAck? {
        if (packet.messageId != MSG_ID_COMMAND_ACK || packet.payload.size < 3 || !packet.crcOk) {
            return null
        }
        return CommandAck(
            command = packet.payload.u16(0),
            result = packet.payload.u8(2),
            progress = packet.payload.u8OrNull(3),
            resultParam2 = packet.payload.i32OrNull(4),
            targetSystem = packet.payload.u8OrNull(8),
            targetComponent = packet.payload.u8OrNull(9)
        )
    }

    fun decodeTelemetry(packet: MavlinkPacket): MavlinkTelemetry? {
        if (!packet.crcOk) {
            return null
        }
        return when (packet.messageId) {
            MSG_ID_HEARTBEAT -> MavlinkTelemetry(heartbeatSeen = true)
            MSG_ID_SYS_STATUS -> decodeSysStatus(packet.payload)
            MSG_ID_GPS_RAW_INT -> decodeGpsRawInt(packet.payload)
            MSG_ID_ATTITUDE -> decodeAttitude(packet.payload)
            MSG_ID_VFR_HUD -> decodeVfrHud(packet.payload)
            else -> null
        }
    }

    fun decodeStatusText(packet: MavlinkPacket): String? {
        if (packet.messageId != MSG_ID_STATUSTEXT || packet.payload.size < 2 || !packet.crcOk) {
            return null
        }
        val textBytes = packet.payload.copyOfRange(1, min(packet.payload.size, 51))
        return textBytes.takeWhile { it.toInt() != 0 }.toByteArray().decodeToString().trim().ifBlank { null }
    }

    fun decodeFourWisStatusText(text: String): FourWisProtocolStatus? {
        if (text.startsWith("FWSTAT,")) {
            val fields = text.split(',')
            if (fields.size < 10) {
                return null
            }
            return FourWisProtocolStatus(
                driveMode = fields[1].toIntOrNull(),
                workMode = fields[2].toIntOrNull(),
                controlSource = fields[3].toIntOrNull(),
                targetVx = fields[4].toFloatOrNull(),
                targetVy = fields[5].toFloatOrNull(),
                targetWz = fields[6].toFloatOrNull(),
                speedLimit = fields[7].toFloatOrNull(),
                faultBits = fields[8].toHexLongOrNull(),
                activeTaskId = fields[9].toHexLongOrNull(),
                autoState = fields.getOrNull(10)?.toIntOrNull(),
                autoCurrentPass = fields.getOrNull(11)?.toIntOrNull()
            )
        }

        if (!text.startsWith("FWSTAT ")) {
            return null
        }
        val fields = text.removePrefix("FWSTAT ")
            .split(' ')
            .mapNotNull { token ->
                val parts = token.split('=', limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }
            .toMap()

        return FourWisProtocolStatus(
            driveMode = fields["dm"]?.toIntOrNull(),
            workMode = fields["wm"]?.toIntOrNull(),
            controlSource = fields["cs"]?.toIntOrNull(),
            targetVx = fields["vx"]?.toFloatOrNull(),
            targetVy = fields["vy"]?.toFloatOrNull(),
            targetWz = fields["wz"]?.toFloatOrNull(),
            speedLimit = fields["sl"]?.toFloatOrNull(),
            faultBits = fields["fb"]?.toUnsignedLongOrNull(),
            activeTaskId = fields["task"]?.toUnsignedLongOrNull(),
            autoState = fields["as"]?.toIntOrNull(),
            autoCurrentPass = fields["pass"]?.toIntOrNull()
        )
    }

    private fun decodeSysStatus(payload: ByteArray): MavlinkTelemetry? {
        if (payload.size < 31) {
            return null
        }
        val voltageMv = payload.u16(14)
        val batteryRemaining = payload[30].toInt()
        return MavlinkTelemetry(
            batteryVoltage = if (voltageMv == 0xFFFF) null else voltageMv / 1000f,
            batteryRemaining = if (batteryRemaining < 0) null else batteryRemaining
        )
    }

    private fun decodeGpsRawInt(payload: ByteArray): MavlinkTelemetry? {
        if (payload.size < 30) {
            return null
        }
        val fixType = payload.u8(28)
        val satellites = payload.u8(29)
        val lat = payload.i32(8)
        val lon = payload.i32(12)
        val alt = payload.i32(16)
        val eph = payload.u16(20)
        val epv = payload.u16(22)
        return MavlinkTelemetry(
            gpsFixType = fixType,
            satellitesVisible = satellites,
            latitude = if (lat == Int.MAX_VALUE) null else lat / 1.0e7,
            longitude = if (lon == Int.MAX_VALUE) null else lon / 1.0e7,
            altitudeM = if (alt == Int.MAX_VALUE) null else alt / 1000.0,
            horizontalAccuracyM = if (eph == 0xFFFF) null else eph / 100.0f,
            verticalAccuracyM = if (epv == 0xFFFF) null else epv / 100.0f
        )
    }

    private fun decodeAttitude(payload: ByteArray): MavlinkTelemetry? {
        if (payload.size < 28) {
            return null
        }
        return MavlinkTelemetry(
            rollRad = payload.f32(4),
            pitchRad = payload.f32(8),
            yawRad = payload.f32(12)
        )
    }

    private fun decodeVfrHud(payload: ByteArray): MavlinkTelemetry? {
        if (payload.size < 20) {
            return null
        }
        return MavlinkTelemetry(
            groundSpeedMps = payload.f32(4),
            headingDeg = payload.i16(16).toFloat(),
            throttlePct = payload.u16(18)
        )
    }

    private fun packet(
        seq: Int,
        systemId: Int,
        componentId: Int,
        messageId: Int,
        payload: ByteArray,
        crcExtra: Int
    ): ByteArray {
        val header = byteArrayOf(
            payload.size.toByte(),
            0,
            0,
            seq.toByte(),
            systemId.toByte(),
            componentId.toByte(),
            (messageId and 0xFF).toByte(),
            ((messageId shr 8) and 0xFF).toByte(),
            ((messageId shr 16) and 0xFF).toByte()
        )
        val crc = x25Crc(header, payload, crcExtra)
        return ByteArray(1 + header.size + payload.size + 2).also { out ->
            out[0] = MAVLINK2_MAGIC.toByte()
            System.arraycopy(header, 0, out, 1, header.size)
            System.arraycopy(payload, 0, out, 1 + header.size, payload.size)
            out[out.size - 2] = (crc and 0xFF).toByte()
            out[out.size - 1] = ((crc shr 8) and 0xFF).toByte()
        }
    }

    private fun crcExtraFor(messageId: Int): Int? = when (messageId) {
        MSG_ID_HEARTBEAT -> 50
        MSG_ID_SYS_STATUS -> 124
        MSG_ID_SYSTEM_TIME -> 137
        MSG_ID_GPS_RAW_INT -> 24
        MSG_ID_ATTITUDE -> 39
        MSG_ID_VFR_HUD -> 20
        MSG_ID_COMMAND_LONG -> 152
        MSG_ID_COMMAND_ACK -> 143
        MSG_ID_STATUSTEXT -> 83
        else -> null
    }

    private fun x25Crc(header: ByteArray, payload: ByteArray, crcExtra: Int): Int {
        var crc = 0xFFFF
        header.forEach { crc = accumulate(it, crc) }
        payload.forEach { crc = accumulate(it, crc) }
        crc = accumulate(crcExtra.toByte(), crc)
        return crc and 0xFFFF
    }

    private fun accumulate(value: Byte, current: Int): Int {
        var tmp = (value.toInt() xor (current and 0xFF)) and 0xFF
        tmp = (tmp xor (tmp shl 4)) and 0xFF
        return ((current shr 8) xor (tmp shl 8) xor (tmp shl 3) xor (tmp shr 4)) and 0xFFFF
    }

    private fun ByteArray.u8(index: Int): Int = this[index].toInt() and 0xFF
    private fun ByteArray.u8OrNull(index: Int): Int? = if (size > index) u8(index) else null
    private fun ByteArray.u16(index: Int): Int = ByteBuffer.wrap(this, index, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
    private fun ByteArray.i16(index: Int): Short = ByteBuffer.wrap(this, index, 2).order(ByteOrder.LITTLE_ENDIAN).short
    private fun ByteArray.i32(index: Int): Int = ByteBuffer.wrap(this, index, 4).order(ByteOrder.LITTLE_ENDIAN).int
    private fun ByteArray.i32OrNull(index: Int): Int? = if (size >= index + 4) i32(index) else null
    private fun ByteArray.f32(index: Int): Float = ByteBuffer.wrap(this, index, 4).order(ByteOrder.LITTLE_ENDIAN).float
    private fun String.toHexLongOrNull(): Long? =
        lowercase().removePrefix("0x").toLongOrNull(16)
    private fun String.toUnsignedLongOrNull(): Long? =
        toLongOrNull() ?: lowercase().removePrefix("0x").toLongOrNull(16)
}

data class MavlinkPacket(
    val sequence: Int,
    val systemId: Int,
    val componentId: Int,
    val messageId: Int,
    val payload: ByteArray,
    val crcOk: Boolean
)

data class CommandAck(
    val command: Int,
    val result: Int,
    val progress: Int?,
    val resultParam2: Int?,
    val targetSystem: Int?,
    val targetComponent: Int?
) {
    val accepted: Boolean get() = result == 0
}

data class MavlinkTelemetry(
    val heartbeatSeen: Boolean = false,
    val batteryVoltage: Float? = null,
    val batteryRemaining: Int? = null,
    val groundSpeedMps: Float? = null,
    val headingDeg: Float? = null,
    val throttlePct: Int? = null,
    val rollRad: Float? = null,
    val pitchRad: Float? = null,
    val yawRad: Float? = null,
    val gpsFixType: Int? = null,
    val satellitesVisible: Int? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeM: Double? = null,
    val horizontalAccuracyM: Float? = null,
    val verticalAccuracyM: Float? = null
)

data class FourWisProtocolStatus(
    val driveMode: Int? = null,
    val workMode: Int? = null,
    val controlSource: Int? = null,
    val targetVx: Float? = null,
    val targetVy: Float? = null,
    val targetWz: Float? = null,
    val speedLimit: Float? = null,
    val faultBits: Long? = null,
    val activeTaskId: Long? = null,
    val autoState: Int? = null,
    val autoCurrentPass: Int? = null
)
