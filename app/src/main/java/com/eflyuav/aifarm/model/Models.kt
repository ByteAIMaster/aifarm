package com.eflyuav.aifarm.model

enum class EquipmentType { MACHINE, ROBOT, TERMINAL, IMPLEMENT }

data class Machine(
    val id: String,
    val name: String,
    val model: String,
    val type: EquipmentType = EquipmentType.MACHINE,
    val status: MachineStatus = MachineStatus.OFFLINE,
    val fuelLevel: Float = 0f, // 或电量
    val signalStrength: Int = 0,
    val ipAddress: String? = null
)

enum class MachineStatus {
    ONLINE, OFFLINE, WORKING, REMOTE_CONTROL, ERROR
}

data class Field(
    val id: String,
    val name: String,
    val area: Double, // 亩
    val boundaryPoints: List<LatLng> = emptyList()
)

data class LatLng(val latitude: Double, val longitude: Double)

data class PathWaypoint(
    val latitude: Double,
    val longitude: Double,
    val rowIndex: Int,
    val passIndex: Int,
    val action: String
)

data class PlannedPath(
    val workMode: WorkMode,
    val rowSpacingM: Float,
    val rowsPerPass: Int,
    val workingWidthM: Float,
    val waypoints: List<PathWaypoint>
)

// 作业模式
enum class WorkMode { SOWING, INTER_CULTIVATION } // 播种, 中耕

enum class ControlSource(val mavlinkCode: Int) {
    NONE(0),
    APP_DIRECT(1),
    APP_REMOTE(2),
    SBUS_RC(3),
    MISSION_PLANNER(4),
    AUTOPILOT(5)
}

enum class DriveMode(val mavlinkCode: Int) {
    HOLD(0),
    NORMAL(1),
    PIVOT(2),
    CRAB(3),
    AUTO_PATH(4),
    HEADLAND_TURN(5)
}

enum class SpeedGear(
    val label: String,
    val autoLimitMps: Float,
    val remoteLimitMps: Float
) {
    SLOW("慢", 0.40f, 0.25f),
    MEDIUM("中", 0.80f, 0.50f),
    FAST("快", 1.67f, 0.80f)
}

enum class ImplementAction(val mavlinkCode: Int) {
    STOP(0),
    RAISE(1),
    LOWER(2),
    HOLD_POSITION(3)
}

enum class HeadlandTurn(val mavlinkCode: Int) {
    NONE(0),
    PIVOT_180_THEN_SHIFT(1),
    U_TURN(2),
    CRAB_SHIFT_ONLY(3)
}

// 3.5.3 日志与告警模型
enum class LogSeverity {
    INFO, WARNING, ERROR
}

data class OperationLog(
    val id: String,
    val machineId: String,
    val timestamp: Long,
    val content: String,
    val severity: LogSeverity
)

data class FarmTask(
    val id: String,
    val name: String,
    val mode: WorkMode,
    val machineId: String,
    val fieldId: String,
    val status: TaskStatus = TaskStatus.PENDING,
    val plannedDate: String,
    // 播种模式专属参数
    val sowingDepth: Float? = null,
    val sowingSpacing: Float? = null,
    // 中耕模式专属参数
    val cultivationDepth: Float? = null,
    val weedingWidth: Float? = null
)

enum class TaskStatus {
    PENDING, ONGOING, COMPLETED, PAUSED
}
