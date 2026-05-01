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

// 作业模式
enum class WorkMode { SOWING, INTER_CULTIVATION } // 播种, 中耕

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
