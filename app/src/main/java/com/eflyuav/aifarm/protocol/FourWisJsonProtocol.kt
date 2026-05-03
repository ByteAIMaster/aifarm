package com.eflyuav.aifarm.protocol

import com.eflyuav.aifarm.model.ControlSource
import com.eflyuav.aifarm.model.DriveMode
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.ImplementAction
import com.eflyuav.aifarm.model.WorkMode
import com.google.gson.Gson
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

data class FourWisCommandEnvelope(
    val ver: Int = 1,
    val msgId: String,
    val seq: Int,
    val ts: Long,
    val machineId: String,
    val operatorId: String,
    val type: String,
    val ttlMs: Int,
    val payload: Map<String, Any?>
)

object FourWisTopics {
    fun commandDown(machineId: String) = "aifarm/v1/machines/$machineId/cmd/down"
    fun telemetryUp(machineId: String) = "aifarm/v1/machines/$machineId/telemetry/up"
    fun statusUp(machineId: String) = "aifarm/v1/machines/$machineId/status/up"
    fun ackUp(machineId: String) = "aifarm/v1/machines/$machineId/ack/up"
    fun eventUp(machineId: String) = "aifarm/v1/machines/$machineId/event/up"
    fun heartbeatDown(machineId: String) = "aifarm/v1/machines/$machineId/heartbeat/down"
    fun heartbeatUp(machineId: String) = "aifarm/v1/machines/$machineId/heartbeat/up"

    fun legacyDrive(machineId: String) = "machine/$machineId/drive"
    fun legacySteer(machineId: String) = "machine/$machineId/steer"
    fun legacyMode(machineId: String) = "machine/$machineId/mode"
    fun legacyCommand(machineId: String) = "machine/$machineId/cmd"
    fun legacyStatus(machineId: String) = "machine/$machineId/status"
}

class FourWisCommandFactory(
    private val machineId: String,
    private val operatorId: String,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val idFactory: () -> String = { UUID.randomUUID().toString() }
) {
    private val sequence = AtomicInteger(0)
    private val gson = Gson()

    fun toJson(command: FourWisCommandEnvelope): String = gson.toJson(command)

    fun setVelocity(
        vx: Float,
        vy: Float,
        wz: Float,
        speedLimit: Float,
        driveMode: DriveMode,
        ttlMs: Int = 300
    ): FourWisCommandEnvelope = envelope(
        type = "SET_VELOCITY",
        ttlMs = ttlMs,
        payload = mapOf(
            "vx" to vx,
            "vy" to vy,
            "wz" to wz,
            "speedLimit" to speedLimit,
            "controlMode" to driveMode.name
        )
    )

    fun setMode(
        controlSource: ControlSource = ControlSource.APP_DIRECT,
        driveMode: DriveMode,
        workMode: WorkMode? = null,
        ttlMs: Int = 1000
    ): FourWisCommandEnvelope = envelope(
        type = "SET_MODE",
        ttlMs = ttlMs,
        payload = mapOf(
            "controlSource" to controlSource.name,
            "driveMode" to driveMode.name,
            "workMode" to (workMode?.name ?: "NONE")
        )
    )

    fun emergencyStop(active: Boolean, reason: String = "APP_BUTTON"): FourWisCommandEnvelope = envelope(
        type = "EMERGENCY_STOP",
        ttlMs = 1000,
        payload = mapOf(
            "active" to active,
            "reason" to reason
        )
    )

    fun setSeedRate(rate: Float): FourWisCommandEnvelope = envelope(
        type = "SET_SEED_RATE",
        ttlMs = 1000,
        payload = mapOf("rate" to rate)
    )

    fun setCultivationDepth(depthCm: Float): FourWisCommandEnvelope = envelope(
        type = "SET_CULTIVATION_DEPTH",
        ttlMs = 1000,
        payload = mapOf("depthCm" to depthCm)
    )

    fun setImplement(action: ImplementAction, targetPositionPct: Float, ttlMs: Int = 3000): FourWisCommandEnvelope =
        envelope(
            type = "SET_IMPLEMENT",
            ttlMs = ttlMs,
            payload = mapOf(
                "action" to action.name,
                "targetPositionPct" to targetPositionPct
            )
        )

    fun markPoint(taskId: String, durationMs: Int = 500, outputPct: Float = 1000f): FourWisCommandEnvelope =
        envelope(
            type = "MARK_POINT",
            ttlMs = durationMs.coerceAtLeast(100),
            payload = mapOf(
                "taskId" to taskId,
                "durationMs" to durationMs,
                "outputPct" to outputPct
            )
        )

    fun setWorkParam(paramCode: Int, value: Float, secondaryValue: Float = 0f, ttlMs: Int = 1000): FourWisCommandEnvelope =
        envelope(
            type = "SET_WORK_PARAM",
            ttlMs = ttlMs,
            payload = mapOf(
                "paramCode" to paramCode,
                "value" to value,
                "secondaryValue" to secondaryValue
            )
        )

    fun acquireControl(maxSpeedMps: Float, ttlMs: Int = 1000): FourWisCommandEnvelope = envelope(
        type = "ACQUIRE_CONTROL",
        ttlMs = ttlMs,
        payload = mapOf(
            "controlSource" to ControlSource.APP_DIRECT.name,
            "operatorId" to operatorId,
            "maxSpeedMps" to maxSpeedMps
        )
    )

    fun releaseControl(): FourWisCommandEnvelope = envelope(
        type = "RELEASE_CONTROL",
        ttlMs = 1000,
        payload = mapOf("controlSource" to ControlSource.APP_DIRECT.name)
    )

    fun startAutoWork(
        workMode: WorkMode,
        taskId: String,
        fieldId: String,
        pathId: String,
        rowSpacingM: Float,
        rowsPerPass: Int,
        workingWidthM: Float,
        targetSpeedMps: Float,
        depthCm: Float,
        rowLengthM: Float? = null,
        passCount: Int? = null,
        headlandTurn: HeadlandTurn = HeadlandTurn.PIVOT_180_THEN_SHIFT
    ): FourWisCommandEnvelope {
        val payload = mutableMapOf<String, Any?>(
            "workMode" to workMode.name,
            "taskId" to taskId,
            "fieldId" to fieldId,
            "pathId" to pathId,
            "rowSpacingM" to rowSpacingM,
            "rowsPerPass" to rowsPerPass,
            "workingWidthM" to workingWidthM,
            "targetSpeedMps" to targetSpeedMps,
            "depthCm" to depthCm,
            "headlandTurn" to headlandTurn.name
        )
        rowLengthM?.let { payload["rowLengthM"] = it }
        passCount?.let { payload["passCount"] = it }
        return envelope(
            type = "START_AUTO_WORK",
            ttlMs = 3000,
            payload = payload
        )
    }

    fun pauseAutoWork(reason: String = "APP_BUTTON"): FourWisCommandEnvelope =
        envelope("PAUSE_AUTO_WORK", 1000, mapOf("reason" to reason))

    fun resumeAutoWork(taskId: String): FourWisCommandEnvelope =
        envelope("RESUME_AUTO_WORK", 1000, mapOf("taskId" to taskId))

    fun stopAutoWork(reason: String = "APP_BUTTON"): FourWisCommandEnvelope =
        envelope("STOP_AUTO_WORK", 1000, mapOf("reason" to reason))

    private fun envelope(type: String, ttlMs: Int, payload: Map<String, Any?>): FourWisCommandEnvelope {
        return FourWisCommandEnvelope(
            msgId = idFactory(),
            seq = sequence.getAndUpdate { (it + 1) and 0xFF } and 0xFF,
            ts = clockMs(),
            machineId = machineId,
            operatorId = operatorId,
            type = type,
            ttlMs = ttlMs,
            payload = payload
        )
    }
}
