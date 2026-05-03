package com.eflyuav.aifarm.mavlink

import com.eflyuav.aifarm.model.ControlSource
import com.eflyuav.aifarm.model.DriveMode
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.ImplementAction
import com.eflyuav.aifarm.model.WorkMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI

class FourWisMavlinkClient(
    private val localSystemId: Int = 250,
    private val localComponentId: Int = 190,
    private val targetSystemId: Int = 1,
    private val targetComponentId: Int = 1
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sequence = AtomicInteger(0)
    private val parserBuffer = mutableListOf<Byte>()
    private val pendingCommands = ConcurrentHashMap<Int, Long>()

    private var socket: DatagramSocket? = null
    private var targetAddress: InetAddress? = null
    private var targetPort: Int = 14550
    private var heartbeatJob: Job? = null
    private var receiveJob: Job? = null
    private var watchdogJob: Job? = null

    private val _connectionState = MutableStateFlow(MavlinkConnectionState())
    val connectionState: StateFlow<MavlinkConnectionState> = _connectionState.asStateFlow()

    private val _vehicleState = MutableStateFlow(FourWisVehicleState())
    val vehicleState: StateFlow<FourWisVehicleState> = _vehicleState.asStateFlow()

    private val _lastAck = MutableStateFlow<CommandAck?>(null)
    val lastAck: StateFlow<CommandAck?> = _lastAck.asStateFlow()

    fun connect(
        host: String = MavlinkEndpoint.DEFAULT.host,
        port: Int = MavlinkEndpoint.DEFAULT.port,
        localPort: Int = 0
    ) {
        close()
        targetAddress = InetAddress.getByName(host)
        targetPort = port
        socket = DatagramSocket(localPort).apply {
            soTimeout = 1000
        }
        _connectionState.value = MavlinkConnectionState(
            connected = true,
            host = host,
            port = port,
            localPort = socket?.localPort ?: localPort
        )
        startHeartbeat()
        startReceiver()
        startWatchdog()
    }

    fun connect(endpoint: MavlinkEndpoint = MavlinkEndpoint.DEFAULT, localPort: Int = 0) {
        connect(endpoint.host, endpoint.port, localPort)
    }

    fun close() {
        if (socket != null && targetAddress != null) {
            runCatching {
                sendCommandNow(
                    FourWisMavlinkCommands.RELEASE_CONTROL,
                    param1 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
                    param2 = 0f
                )
            }
        }
        heartbeatJob?.cancel()
        receiveJob?.cancel()
        watchdogJob?.cancel()
        heartbeatJob = null
        receiveJob = null
        watchdogJob = null
        socket?.close()
        socket = null
        parserBuffer.clear()
        pendingCommands.clear()
        _connectionState.value = _connectionState.value.copy(connected = false, linkActive = false)
    }

    fun acquireControl(maxSpeedMps: Float = 0.8f, ttlMs: Int = 1000) {
        sendCommand(
            FourWisMavlinkCommands.ACQUIRE_CONTROL,
            param1 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
            param2 = maxSpeedMps,
            param3 = ttlMs.toFloat()
        )
    }

    fun releaseControl(reasonCode: Int = 0) {
        sendCommand(
            FourWisMavlinkCommands.RELEASE_CONTROL,
            param1 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
            param2 = reasonCode.toFloat()
        )
    }

    fun setDriveMode(mode: DriveMode, maxSpeedMps: Float = 0.8f) {
        sendCommand(
            FourWisMavlinkCommands.SET_DRIVE_MODE,
            param1 = mode.mavlinkCode.toFloat(),
            param2 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
            param3 = maxSpeedMps
        )
        _vehicleState.value = _vehicleState.value.copy(driveMode = mode)
    }

    fun sendVelocity(
        vx: Float,
        vy: Float,
        wz: Float,
        speedLimit: Float,
        driveMode: DriveMode,
        ttlMs: Int = 300
    ) {
        sendCommand(
            FourWisMavlinkCommands.SET_VELOCITY,
            param1 = vx,
            param2 = vy,
            param3 = wz,
            param4 = speedLimit,
            param5 = driveMode.mavlinkCode.toFloat(),
            param6 = ttlMs.toFloat(),
            param7 = ControlSource.APP_DIRECT.mavlinkCode.toFloat()
        )
        _vehicleState.value = _vehicleState.value.copy(
            targetVx = vx,
            targetVy = vy,
            targetWz = wz,
            speedLimit = speedLimit,
            driveMode = driveMode
        )
    }

    fun setWheel(
        wheelIndex: Int,
        wheelSpeedRadps: Float,
        steerAngleRad: Float,
        driveMode: DriveMode = DriveMode.NORMAL,
        ttlMs: Int = 300
    ) {
        sendCommand(
            FourWisMavlinkCommands.SET_WHEEL,
            param1 = wheelIndex.toFloat(),
            param2 = wheelSpeedRadps,
            param3 = steerAngleRad,
            param4 = ttlMs.toFloat(),
            param5 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
            param6 = driveMode.mavlinkCode.toFloat()
        )
        _vehicleState.value = _vehicleState.value.copy(
            lastStatusText = "SET_WHEEL[$wheelIndex] ${"%.2f".format(wheelSpeedRadps)}rad/s ${"%.2f".format(steerAngleRad)}rad"
        )
    }

    fun emergencyStop(active: Boolean, reasonCode: Int = 1) {
        repeat(3) { index ->
            scope.launch {
                delay(index * 50L)
                sendCommandNow(
                    FourWisMavlinkCommands.EMERGENCY_STOP,
                    param1 = if (active) 1f else 0f,
                    param2 = reasonCode.toFloat(),
                    param3 = ControlSource.APP_DIRECT.mavlinkCode.toFloat()
                )
            }
        }
        _vehicleState.value = _vehicleState.value.copy(emergencyStopActive = active)
    }

    fun setSeedRate(rate: Float, seedMotorCount: Int = 4, syncWithSpeed: Boolean = true, targetSpeedMps: Float = 0.8f) {
        sendCommand(
            FourWisMavlinkCommands.SET_SEED_RATE,
            param1 = rate,
            param2 = seedMotorCount.toFloat(),
            param3 = if (syncWithSpeed) 1f else 0f,
            param4 = targetSpeedMps
        )
    }

    fun setCultivationDepth(depthCm: Float, workingWidthM: Float = 1.5f, rowsPerPass: Int = 3) {
        sendCommand(
            FourWisMavlinkCommands.SET_CULTIVATION_DEPTH,
            param1 = depthCm,
            param2 = workingWidthM,
            param3 = rowsPerPass.toFloat()
        )
    }

    fun setImplement(action: ImplementAction, targetPositionPct: Float, targetDepthCm: Float = 0f, timeoutMs: Int = 3000) {
        sendCommand(
            FourWisMavlinkCommands.SET_IMPLEMENT,
            param1 = action.mavlinkCode.toFloat(),
            param2 = targetPositionPct,
            param3 = targetDepthCm,
            param4 = timeoutMs.toFloat()
        )
    }

    fun markPoint(durationMs: Int = 500, outputPct: Float = 1000f) {
        sendCommand(
            FourWisMavlinkCommands.MARK_POINT,
            param1 = activeTaskIdForCommand().toFloat(),
            param2 = durationMs.toFloat(),
            param3 = outputPct.coerceIn(0f, 1000f),
            param4 = ControlSource.APP_DIRECT.mavlinkCode.toFloat()
        )
    }

    fun startAutoWork(
        workMode: WorkMode,
        taskNumericId: Int,
        targetSpeedMps: Float,
        rowSpacingM: Float,
        rowsPerPass: Int,
        workingWidthM: Float,
        headlandTurn: HeadlandTurn = HeadlandTurn.PIVOT_180_THEN_SHIFT
    ) {
        sendCommand(
            FourWisMavlinkCommands.START_AUTO_WORK,
            param1 = FourWisMavlinkCommands.workModeCode(workMode).toFloat(),
            param2 = taskNumericId.toFloat(),
            param3 = targetSpeedMps,
            param4 = rowSpacingM,
            param5 = rowsPerPass.toFloat(),
            param6 = workingWidthM,
            param7 = headlandTurn.mavlinkCode.toFloat()
        )
    }

    fun configureAndStartAutoWork(
        workMode: WorkMode,
        taskNumericId: Int,
        targetSpeedMps: Float,
        rowSpacingM: Float,
        rowsPerPass: Int,
        workingWidthM: Float,
        rowLengthM: Float,
        passCount: Int,
        implementDepthCm: Float,
        seedRate: Float? = null,
        implementTransitionMs: Int = 2500,
        headlandTurn: HeadlandTurn = HeadlandTurn.PIVOT_180_THEN_SHIFT,
        rowHeadingDeg: Float? = null,
        rowEndToleranceM: Float = 0.10f
    ) {
        val speed = FourWisSafety.clampAutoSpeed(targetSpeedMps)
        val commands = mutableListOf(
            CommandRequest(
                FourWisMavlinkCommands.ACQUIRE_CONTROL,
                param1 = ControlSource.APP_DIRECT.mavlinkCode.toFloat(),
                param2 = speed,
                param3 = 1000f
            ),
            workParamRequest(FourWisMavlinkCommands.WORK_PARAM_SPEED_LIMIT, speed),
            workParamRequest(FourWisMavlinkCommands.WORK_PARAM_WORKING_WIDTH, workingWidthM, rowsPerPass.toFloat()),
            workParamRequest(FourWisMavlinkCommands.WORK_PARAM_ROW_LENGTH, rowLengthM.coerceAtLeast(0f)),
            workParamRequest(FourWisMavlinkCommands.WORK_PARAM_PASS_COUNT, passCount.coerceAtLeast(1).toFloat()),
            workParamRequest(FourWisMavlinkCommands.WORK_PARAM_IMPLEMENT_TIME, implementTransitionMs.toFloat()),
            CommandRequest(
                FourWisMavlinkCommands.SET_IMPLEMENT,
                param1 = ImplementAction.LOWER.mavlinkCode.toFloat(),
                param2 = 80f,
                param3 = implementDepthCm,
                param4 = implementTransitionMs.toFloat()
            )
        )
        rowHeadingDeg?.let { heading ->
            commands += workParamRequest(
                FourWisMavlinkCommands.WORK_PARAM_ROW_HEADING,
                heading,
                rowEndToleranceM.coerceIn(0.02f, 1.0f)
            )
        }
        if (workMode == WorkMode.SOWING) {
            commands += CommandRequest(
                FourWisMavlinkCommands.SET_SEED_RATE,
                param1 = seedRate ?: 12.5f,
                param2 = 4f,
                param3 = 1f,
                param4 = speed
            )
        } else {
            commands += CommandRequest(
                FourWisMavlinkCommands.SET_CULTIVATION_DEPTH,
                param1 = implementDepthCm,
                param2 = workingWidthM,
                param3 = rowsPerPass.toFloat()
            )
        }
        commands += CommandRequest(
            FourWisMavlinkCommands.START_AUTO_WORK,
            param1 = FourWisMavlinkCommands.workModeCode(workMode).toFloat(),
            param2 = taskNumericId.toFloat(),
            param3 = speed,
            param4 = rowSpacingM,
            param5 = rowsPerPass.toFloat(),
            param6 = workingWidthM,
            param7 = headlandTurn.mavlinkCode.toFloat()
        )
        sendCommandSequence(commands)
    }

    fun pauseAutoWork(reasonCode: Int = 0) {
        sendCommand(FourWisMavlinkCommands.PAUSE_AUTO_WORK, param1 = reasonCode.toFloat())
    }

    fun resumeAutoWork(taskNumericId: Int) {
        sendCommand(FourWisMavlinkCommands.RESUME_AUTO_WORK, param1 = taskNumericId.toFloat())
    }

    fun stopAutoWork(reasonCode: Int = 0) {
        sendCommand(FourWisMavlinkCommands.STOP_AUTO_WORK, param1 = reasonCode.toFloat())
    }

    fun setWorkParam(
        paramCode: Int,
        value: Float,
        secondaryValue: Float = 0f,
        ttlMs: Int = 1000
    ) {
        sendCommand(
            FourWisMavlinkCommands.SET_WORK_PARAM,
            param1 = paramCode.toFloat(),
            param2 = value,
            param3 = secondaryValue,
            param4 = ttlMs.toFloat(),
            param5 = ControlSource.APP_DIRECT.mavlinkCode.toFloat()
        )
    }

    fun setWorkSeedRate(rate: Float, targetSpeedMps: Float = 0f) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_SEED_RATE, rate, targetSpeedMps)
    }

    fun setWorkCultivationDepth(depthCm: Float, workingWidthM: Float = 0f) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_CULTIVATION_DEPTH, depthCm, workingWidthM)
    }

    fun setWorkSpeedLimit(speedLimitMps: Float) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_SPEED_LIMIT, speedLimitMps)
    }

    fun setWorkImplementPosition(positionPct: Float) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_IMPLEMENT_POSITION, positionPct)
    }

    fun setWorkWidth(workingWidthM: Float, rowsPerPass: Int) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_WORKING_WIDTH, workingWidthM, rowsPerPass.toFloat())
    }

    fun setWorkRowPlan(rowLengthM: Float, passCount: Int) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_ROW_LENGTH, rowLengthM.coerceAtLeast(0f))
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_PASS_COUNT, passCount.coerceAtLeast(1).toFloat())
    }

    fun setWorkImplementTransitionTime(durationMs: Int) {
        setWorkParam(FourWisMavlinkCommands.WORK_PARAM_IMPLEMENT_TIME, durationMs.toFloat())
    }

    fun setWorkRowHeading(headingDeg: Float, rowEndToleranceM: Float = 0.10f) {
        setWorkParam(
            FourWisMavlinkCommands.WORK_PARAM_ROW_HEADING,
            headingDeg,
            rowEndToleranceM.coerceIn(0.02f, 1.0f)
        )
    }

    private fun startHeartbeat() {
        heartbeatJob = scope.launch {
            while (isActive) {
                sendPacket(MavlinkMessageCodec.heartbeat(nextSeq(), localSystemId, localComponentId))
                delay(1000)
            }
        }
    }

    private fun startReceiver() {
        receiveJob = scope.launch {
            val buffer = ByteArray(2048)
            while (isActive) {
                val currentSocket = socket ?: break
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    currentSocket.receive(packet)
                    val decoded = synchronized(parserBuffer) {
                        MavlinkMessageCodec.parsePackets(packet.data, packet.length, parserBuffer)
                    }
                    decoded.forEach(::handlePacket)
                } catch (_: SocketTimeoutException) {
                    // The watchdog owns stale-link detection.
                } catch (_: Exception) {
                    _connectionState.value = _connectionState.value.copy(linkActive = false)
                }
            }
        }
    }

    private fun startWatchdog() {
        watchdogJob = scope.launch {
            while (isActive) {
                val lastPacketMs = _connectionState.value.lastPacketTimeMs
                val active = lastPacketMs > 0 && System.currentTimeMillis() - lastPacketMs <= 3000
                _connectionState.value = _connectionState.value.copy(linkActive = active)
                expirePendingCommandAcks()
                delay(500)
            }
        }
    }

    private fun expirePendingCommandAcks(timeoutMs: Long = 2000L) {
        val now = System.currentTimeMillis()
        val expired = pendingCommands.entries
            .filter { now - it.value > timeoutMs }
            .map { it.key }

        expired.forEach { command ->
            if (pendingCommands.remove(command) != null) {
                _vehicleState.value = _vehicleState.value.copy(lastAckText = "CMD $command TIMEOUT")
            }
        }
    }

    private fun handlePacket(packet: MavlinkPacket) {
        val now = System.currentTimeMillis()
        _connectionState.value = _connectionState.value.copy(
            linkActive = true,
            lastPacketTimeMs = now,
            remoteSystemId = packet.systemId,
            remoteComponentId = packet.componentId,
            rxPacketCount = _connectionState.value.rxPacketCount + 1,
            crcErrorCount = _connectionState.value.crcErrorCount + if (packet.crcOk) 0 else 1
        )

        MavlinkMessageCodec.decodeCommandAck(packet)?.let { ack ->
            pendingCommands.remove(ack.command)
            _lastAck.value = ack
            _vehicleState.value = _vehicleState.value.copy(lastAckText = ack.toDisplayText())
            return
        }

        MavlinkMessageCodec.decodeStatusText(packet)?.let { text ->
            MavlinkMessageCodec.decodeFourWisStatusText(text)?.let { status ->
                mergeFourWisStatus(status)
            }
            _vehicleState.value = _vehicleState.value.copy(lastStatusText = text)
        }

        MavlinkMessageCodec.decodeTelemetry(packet)?.let { telemetry ->
            mergeTelemetry(telemetry)
        }
    }

    private fun mergeTelemetry(telemetry: MavlinkTelemetry) {
        val current = _vehicleState.value
        _vehicleState.value = current.copy(
            heartbeatSeen = current.heartbeatSeen || telemetry.heartbeatSeen,
            batteryVoltage = telemetry.batteryVoltage ?: current.batteryVoltage,
            batteryRemaining = telemetry.batteryRemaining ?: current.batteryRemaining,
            groundSpeedMps = telemetry.groundSpeedMps ?: current.groundSpeedMps,
            headingDeg = telemetry.headingDeg ?: current.headingDeg,
            throttlePct = telemetry.throttlePct ?: current.throttlePct,
            rollDeg = telemetry.rollRad?.toDegrees() ?: current.rollDeg,
            pitchDeg = telemetry.pitchRad?.toDegrees() ?: current.pitchDeg,
            yawDeg = telemetry.yawRad?.toDegrees() ?: current.yawDeg,
            gpsFixType = telemetry.gpsFixType ?: current.gpsFixType,
            satellitesVisible = telemetry.satellitesVisible ?: current.satellitesVisible,
            latitude = telemetry.latitude ?: current.latitude,
            longitude = telemetry.longitude ?: current.longitude,
            altitudeM = telemetry.altitudeM ?: current.altitudeM,
            horizontalAccuracyM = telemetry.horizontalAccuracyM ?: current.horizontalAccuracyM,
            verticalAccuracyM = telemetry.verticalAccuracyM ?: current.verticalAccuracyM
        )
    }

    private fun mergeFourWisStatus(status: FourWisProtocolStatus) {
        val current = _vehicleState.value
        _vehicleState.value = current.copy(
            driveMode = status.driveMode?.toDriveMode() ?: current.driveMode,
            targetVx = status.targetVx ?: current.targetVx,
            targetVy = status.targetVy ?: current.targetVy,
            targetWz = status.targetWz ?: current.targetWz,
            speedLimit = status.speedLimit ?: current.speedLimit,
            controlSourceCode = status.controlSource ?: current.controlSourceCode,
            workModeCode = status.workMode ?: current.workModeCode,
            faultBits = status.faultBits ?: current.faultBits,
            activeTaskId = status.activeTaskId ?: current.activeTaskId,
            autoState = status.autoState ?: current.autoState,
            autoCurrentPass = status.autoCurrentPass ?: current.autoCurrentPass,
            emergencyStopActive = status.faultBits?.let { (it and (1L shl 2)) != 0L } ?: current.emergencyStopActive
        )
    }

    private fun sendCommand(
        command: Int,
        param1: Float = 0f,
        param2: Float = 0f,
        param3: Float = 0f,
        param4: Float = 0f,
        param5: Float = 0f,
        param6: Float = 0f,
        param7: Float = 0f
    ) {
        scope.launch {
            sendCommandNow(command, param1, param2, param3, param4, param5, param6, param7)
        }
    }

    private fun sendCommandNow(
        command: Int,
        param1: Float = 0f,
        param2: Float = 0f,
        param3: Float = 0f,
        param4: Float = 0f,
        param5: Float = 0f,
        param6: Float = 0f,
        param7: Float = 0f
    ) {
        sendPacket(
            MavlinkMessageCodec.commandLong(
                seq = nextSeq(),
                systemId = localSystemId,
                componentId = localComponentId,
                targetSystem = targetSystemId,
                targetComponent = targetComponentId,
                command = command,
                param1 = param1,
                param2 = param2,
                param3 = param3,
                param4 = param4,
                param5 = param5,
                param6 = param6,
                param7 = param7
            )
        )
        pendingCommands[command] = System.currentTimeMillis()
        _connectionState.value = _connectionState.value.copy(txPacketCount = _connectionState.value.txPacketCount + 1)
    }

    private fun sendCommandSequence(commands: List<CommandRequest>) {
        scope.launch {
            commands.forEach { command ->
                sendCommandNow(
                    command = command.command,
                    param1 = command.param1,
                    param2 = command.param2,
                    param3 = command.param3,
                    param4 = command.param4,
                    param5 = command.param5,
                    param6 = command.param6,
                    param7 = command.param7
                )
                delay(20L)
            }
        }
    }

    private fun workParamRequest(paramCode: Int, value: Float, secondaryValue: Float = 0f): CommandRequest =
        CommandRequest(
            FourWisMavlinkCommands.SET_WORK_PARAM,
            param1 = paramCode.toFloat(),
            param2 = value,
            param3 = secondaryValue,
            param4 = 1000f,
            param5 = ControlSource.APP_DIRECT.mavlinkCode.toFloat()
        )

    private fun sendPacket(bytes: ByteArray) {
        val address = targetAddress ?: return
        val currentSocket = socket ?: return
        val packet = DatagramPacket(bytes, bytes.size, address, targetPort)
        currentSocket.send(packet)
    }

    private fun nextSeq(): Int = sequence.getAndUpdate { (it + 1) and 0xFF } and 0xFF
    private fun activeTaskIdForCommand(): Long = _vehicleState.value.activeTaskId ?: 0L
    private fun Float.toDegrees(): Float = (this * 180f / PI.toFloat())
    private fun Int.toDriveMode(): DriveMode? = DriveMode.values().firstOrNull { it.mavlinkCode == this }
}

private data class CommandRequest(
    val command: Int,
    val param1: Float = 0f,
    val param2: Float = 0f,
    val param3: Float = 0f,
    val param4: Float = 0f,
    val param5: Float = 0f,
    val param6: Float = 0f,
    val param7: Float = 0f
)

data class MavlinkConnectionState(
    val connected: Boolean = false,
    val linkActive: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val localPort: Int = 0,
    val remoteSystemId: Int? = null,
    val remoteComponentId: Int? = null,
    val lastPacketTimeMs: Long = 0,
    val rxPacketCount: Long = 0,
    val txPacketCount: Long = 0,
    val crcErrorCount: Long = 0
)

data class FourWisVehicleState(
    val heartbeatSeen: Boolean = false,
    val driveMode: DriveMode = DriveMode.HOLD,
    val emergencyStopActive: Boolean = false,
    val targetVx: Float = 0f,
    val targetVy: Float = 0f,
    val targetWz: Float = 0f,
    val speedLimit: Float = 0f,
    val batteryVoltage: Float? = null,
    val batteryRemaining: Int? = null,
    val groundSpeedMps: Float? = null,
    val headingDeg: Float? = null,
    val throttlePct: Int? = null,
    val rollDeg: Float? = null,
    val pitchDeg: Float? = null,
    val yawDeg: Float? = null,
    val gpsFixType: Int? = null,
    val satellitesVisible: Int? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeM: Double? = null,
    val horizontalAccuracyM: Float? = null,
    val verticalAccuracyM: Float? = null,
    val controlSourceCode: Int? = null,
    val workModeCode: Int? = null,
    val faultBits: Long? = null,
    val activeTaskId: Long? = null,
    val autoState: Int? = null,
    val autoCurrentPass: Int? = null,
    val lastAckText: String? = null,
    val lastStatusText: String? = null
)

private fun CommandAck.toDisplayText(): String {
    val resultText = when (result) {
        0 -> "ACCEPTED"
        1 -> "TEMPORARILY_REJECTED"
        2 -> "DENIED"
        3 -> "UNSUPPORTED"
        4 -> "FAILED"
        5 -> "IN_PROGRESS"
        6 -> "CANCELLED"
        else -> "RESULT_$result"
    }
    return "CMD $command $resultText"
}
