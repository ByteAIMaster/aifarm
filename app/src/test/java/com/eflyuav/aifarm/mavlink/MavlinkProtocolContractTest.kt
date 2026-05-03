package com.eflyuav.aifarm.mavlink

import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.SpeedGear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MavlinkProtocolContractTest {
    @Test
    fun setVelocityUsesProtocolV2ParameterOrder() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 7,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.SET_VELOCITY,
            param1 = 0.8f,
            param2 = 0.2f,
            param3 = 0.15f,
            param4 = 1.0f,
            param5 = 1f,
            param6 = 300f,
            param7 = 1f
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(MavlinkMessageCodec.MSG_ID_COMMAND_LONG, packet.messageId)
        assertEquals(FourWisMavlinkCommands.SET_VELOCITY, packet.payload.u16(28))
        assertEquals(0.8f, packet.payload.f32(0), 0.0001f)
        assertEquals(0.2f, packet.payload.f32(4), 0.0001f)
        assertEquals(0.15f, packet.payload.f32(8), 0.0001f)
        assertEquals(1.0f, packet.payload.f32(12), 0.0001f)
        assertEquals(1f, packet.payload.f32(16), 0.0001f)
        assertEquals(300f, packet.payload.f32(20), 0.0001f)
        assertEquals(1f, packet.payload.f32(24), 0.0001f)
    }

    @Test
    fun fourWisStatusTextIsParsed() {
        val status = MavlinkMessageCodec.decodeFourWisStatusText(
            "FWSTAT,1,2,1,0.5,0.1,0.2,0.8,100,3039,5,3"
        )

        assertNotNull(status)
        status!!
        assertEquals(1, status.driveMode)
        assertEquals(2, status.workMode)
        assertEquals(1, status.controlSource)
        assertEquals(0.50f, status.targetVx!!, 0.0001f)
        assertEquals(0.10f, status.targetVy!!, 0.0001f)
        assertEquals(0.20f, status.targetWz!!, 0.0001f)
        assertEquals(0.80f, status.speedLimit!!, 0.0001f)
        assertEquals(256L, status.faultBits)
        assertEquals(12345L, status.activeTaskId)
        assertEquals(5, status.autoState)
        assertEquals(3, status.autoCurrentPass)
    }

    @Test
    fun setWorkParamUsesMavlink2CommandLongContract() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 8,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.SET_WORK_PARAM,
            param1 = FourWisMavlinkCommands.WORK_PARAM_SEED_RATE.toFloat(),
            param2 = 12.5f,
            param3 = 0.8f,
            param4 = 1000f,
            param5 = 1f
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(MavlinkMessageCodec.MSG_ID_COMMAND_LONG, packet.messageId)
        assertEquals(FourWisMavlinkCommands.SET_WORK_PARAM, packet.payload.u16(28))
        assertEquals(1f, packet.payload.f32(0), 0.0001f)
        assertEquals(12.5f, packet.payload.f32(4), 0.0001f)
        assertEquals(0.8f, packet.payload.f32(8), 0.0001f)
        assertEquals(1000f, packet.payload.f32(12), 0.0001f)
        assertEquals(1f, packet.payload.f32(16), 0.0001f)
    }

    @Test
    fun workingWidthParamUsesDedicatedParamCode() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 9,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.SET_WORK_PARAM,
            param1 = FourWisMavlinkCommands.WORK_PARAM_WORKING_WIDTH.toFloat(),
            param2 = 1.5f,
            param3 = 3f,
            param4 = 1000f,
            param5 = 1f
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(FourWisMavlinkCommands.SET_WORK_PARAM, packet.payload.u16(28))
        assertEquals(5f, packet.payload.f32(0), 0.0001f)
        assertEquals(1.5f, packet.payload.f32(4), 0.0001f)
        assertEquals(3f, packet.payload.f32(8), 0.0001f)
    }

    @Test
    fun markPointUsesDedicatedMavlinkCommand() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 10,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.MARK_POINT,
            param1 = 42f,
            param2 = 500f,
            param3 = 1000f,
            param4 = 1f
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(FourWisMavlinkCommands.MARK_POINT, packet.payload.u16(28))
        assertEquals(42f, packet.payload.f32(0), 0.0001f)
        assertEquals(500f, packet.payload.f32(4), 0.0001f)
        assertEquals(1000f, packet.payload.f32(8), 0.0001f)
    }

    @Test
    fun startAutoWorkCarriesHeadlandTurnCodeInParam7() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 11,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.START_AUTO_WORK,
            param1 = FourWisMavlinkCommands.workModeCode(com.eflyuav.aifarm.model.WorkMode.SOWING).toFloat(),
            param2 = 42f,
            param3 = 0.6f,
            param4 = 0.5f,
            param5 = 4f,
            param6 = 2.0f,
            param7 = HeadlandTurn.U_TURN.mavlinkCode.toFloat()
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(FourWisMavlinkCommands.START_AUTO_WORK, packet.payload.u16(28))
        assertEquals(HeadlandTurn.U_TURN.mavlinkCode.toFloat(), packet.payload.f32(24), 0.0001f)
    }

    @Test
    fun autoWorkGateRequiresRtkFixedAndTwoCentimeters() {
        val ready = FourWisVehicleState(gpsFixType = 6, horizontalAccuracyM = 0.02f)
        val floatOnly = ready.copy(gpsFixType = 5)
        val looseAccuracy = ready.copy(horizontalAccuracyM = 0.021f)

        assertTrue(FourWisSafety.canStartAutoWork(ready))
        assertFalse(FourWisSafety.canStartAutoWork(floatOnly))
        assertFalse(FourWisSafety.canStartAutoWork(looseAccuracy))
    }

    @Test
    fun speedGearLimitsClampAutoAndRemoteSpeeds() {
        assertEquals(0.40f, FourWisSafety.clampAutoSpeedForGear(1.0f, SpeedGear.SLOW), 0.0001f)
        assertEquals(0.80f, FourWisSafety.clampAutoSpeedForGear(1.2f, SpeedGear.MEDIUM), 0.0001f)
        assertEquals(1.67f, FourWisSafety.clampAutoSpeedForGear(3.0f, SpeedGear.FAST), 0.0001f)
        assertEquals(0.80f, FourWisSafety.remoteSpeedLimitForGear(SpeedGear.FAST), 0.0001f)
    }

    @Test
    fun rowHeadingParamUsesDedicatedWorkParamCode() {
        val bytes = MavlinkMessageCodec.commandLong(
            seq = 12,
            systemId = 250,
            componentId = 190,
            targetSystem = 1,
            targetComponent = 1,
            command = FourWisMavlinkCommands.SET_WORK_PARAM,
            param1 = FourWisMavlinkCommands.WORK_PARAM_ROW_HEADING.toFloat(),
            param2 = 90.0f,
            param3 = 0.10f,
            param4 = 1000f,
            param5 = 1f
        )

        val packet = MavlinkMessageCodec.parsePackets(bytes, bytes.size).single()

        assertTrue(packet.crcOk)
        assertEquals(FourWisMavlinkCommands.SET_WORK_PARAM, packet.payload.u16(28))
        assertEquals(9f, packet.payload.f32(0), 0.0001f)
        assertEquals(90.0f, packet.payload.f32(4), 0.0001f)
        assertEquals(0.10f, packet.payload.f32(8), 0.0001f)
    }

    @Test
    fun startGateRequiresVehicleNearFirstWaypoint() {
        val state = FourWisVehicleState(
            gpsFixType = 6,
            horizontalAccuracyM = 0.02f,
            latitude = 31.230000,
            longitude = 121.470000
        )

        assertNull(FourWisSafety.autoWorkStartBlockReason(state, LatLng(31.230000, 121.470000)))
        assertTrue(
            FourWisSafety.autoWorkStartBlockReason(state, LatLng(31.230090, 121.470000))!!
                .contains("作业起点")
        )
    }

    private fun ByteArray.f32(index: Int): Float =
        ByteBuffer.wrap(this, index, 4).order(ByteOrder.LITTLE_ENDIAN).float

    private fun ByteArray.u16(index: Int): Int =
        ByteBuffer.wrap(this, index, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
}
