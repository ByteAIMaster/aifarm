package com.eflyuav.aifarm.protocol

import com.eflyuav.aifarm.model.DriveMode
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.WorkMode
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Test

class FourWisJsonProtocolTest {
    @Test
    fun setVelocityUsesUnifiedEnvelopeAndProtocolTopic() {
        val factory = FourWisCommandFactory(
            machineId = "machine-001",
            operatorId = "user-001",
            clockMs = { 1777710000000L },
            idFactory = { "msg-001" }
        )

        val command = factory.setVelocity(
            vx = 0.8f,
            vy = 0.1f,
            wz = 0.2f,
            speedLimit = 1.0f,
            driveMode = DriveMode.CRAB,
            ttlMs = 300
        )
        val json = JsonParser.parseString(factory.toJson(command)).asJsonObject
        val payload = json["payload"].asJsonObject

        assertEquals("aifarm/v1/machines/machine-001/cmd/down", FourWisTopics.commandDown("machine-001"))
        assertEquals(1, json["ver"].asInt)
        assertEquals("msg-001", json["msgId"].asString)
        assertEquals(0, json["seq"].asInt)
        assertEquals(1777710000000L, json["ts"].asLong)
        assertEquals("machine-001", json["machineId"].asString)
        assertEquals("user-001", json["operatorId"].asString)
        assertEquals("SET_VELOCITY", json["type"].asString)
        assertEquals(300, json["ttlMs"].asInt)
        assertEquals(0.8f, payload["vx"].asFloat, 0.0001f)
        assertEquals(0.1f, payload["vy"].asFloat, 0.0001f)
        assertEquals(0.2f, payload["wz"].asFloat, 0.0001f)
        assertEquals(1.0f, payload["speedLimit"].asFloat, 0.0001f)
        assertEquals("CRAB", payload["controlMode"].asString)
    }

    @Test
    fun sequenceWrapsAtOneByteBoundary() {
        val factory = FourWisCommandFactory(
            machineId = "machine-001",
            operatorId = "user-001",
            clockMs = { 1L },
            idFactory = { "fixed" }
        )

        repeat(256) {
            factory.emergencyStop(active = true)
        }

        assertEquals(0, factory.emergencyStop(active = false).seq)
    }

    @Test
    fun markPointAndWorkParamUseUnifiedEnvelope() {
        val factory = FourWisCommandFactory(
            machineId = "machine-001",
            operatorId = "user-001",
            clockMs = { 1777710000000L },
            idFactory = { "msg-002" }
        )

        val markJson = JsonParser.parseString(factory.toJson(factory.markPoint("task-01"))).asJsonObject
        val paramJson = JsonParser.parseString(factory.toJson(factory.setWorkParam(6, 12.3f))).asJsonObject

        assertEquals("MARK_POINT", markJson["type"].asString)
        assertEquals("task-01", markJson["payload"].asJsonObject["taskId"].asString)
        assertEquals("SET_WORK_PARAM", paramJson["type"].asString)
        assertEquals(6, paramJson["payload"].asJsonObject["paramCode"].asInt)
        assertEquals(12.3f, paramJson["payload"].asJsonObject["value"].asFloat, 0.0001f)
    }

    @Test
    fun startAutoWorkIncludesHeadlandPlanFields() {
        val factory = FourWisCommandFactory(
            machineId = "machine-001",
            operatorId = "user-001",
            clockMs = { 1777710000000L },
            idFactory = { "msg-003" }
        )

        val command = factory.startAutoWork(
            workMode = WorkMode.SOWING,
            taskId = "task-001",
            fieldId = "field-001",
            pathId = "path-001",
            rowSpacingM = 0.5f,
            rowsPerPass = 4,
            workingWidthM = 2.0f,
            targetSpeedMps = 0.8f,
            depthCm = 3.0f,
            rowLengthM = 20.0f,
            passCount = 6,
            headlandTurn = HeadlandTurn.U_TURN
        )
        val json = JsonParser.parseString(factory.toJson(command)).asJsonObject
        val payload = json["payload"].asJsonObject

        assertEquals("START_AUTO_WORK", json["type"].asString)
        assertEquals("SOWING", payload["workMode"].asString)
        assertEquals("task-001", payload["taskId"].asString)
        assertEquals("path-001", payload["pathId"].asString)
        assertEquals(0.5f, payload["rowSpacingM"].asFloat, 0.0001f)
        assertEquals(4, payload["rowsPerPass"].asInt)
        assertEquals(2.0f, payload["workingWidthM"].asFloat, 0.0001f)
        assertEquals(0.8f, payload["targetSpeedMps"].asFloat, 0.0001f)
        assertEquals(3.0f, payload["depthCm"].asFloat, 0.0001f)
        assertEquals(20.0f, payload["rowLengthM"].asFloat, 0.0001f)
        assertEquals(6, payload["passCount"].asInt)
        assertEquals("U_TURN", payload["headlandTurn"].asString)
    }
}
