package com.eflyuav.aifarm.mavlink

import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.SpeedGear
import com.eflyuav.aifarm.planning.PathPlanner

object FourWisSafety {
    const val REQUIRED_HORIZONTAL_ACCURACY_M = 0.02f
    const val MAX_AUTO_WORK_SPEED_MPS = 1.67f
    const val MAX_REMOTE_SPEED_MPS = 0.8f
    const val AUTO_START_TOLERANCE_M = 1.0f

    fun clampAutoSpeed(speedMps: Float): Float =
        speedMps.coerceIn(0f, MAX_AUTO_WORK_SPEED_MPS)

    fun autoSpeedLimitForGear(gear: SpeedGear): Float =
        gear.autoLimitMps.coerceIn(0f, MAX_AUTO_WORK_SPEED_MPS)

    fun remoteSpeedLimitForGear(gear: SpeedGear): Float =
        gear.remoteLimitMps.coerceIn(0f, MAX_REMOTE_SPEED_MPS)

    fun clampAutoSpeedForGear(speedMps: Float, gear: SpeedGear): Float =
        speedMps.coerceIn(0f, autoSpeedLimitForGear(gear))

    fun canStartAutoWork(state: FourWisVehicleState): Boolean =
        !state.emergencyStopActive &&
            state.gpsFixType == 6 &&
            state.horizontalAccuracyM != null &&
            state.horizontalAccuracyM <= REQUIRED_HORIZONTAL_ACCURACY_M

    fun autoWorkBlockReason(state: FourWisVehicleState): String? {
        if (state.emergencyStopActive) {
            return "急停已触发，解除急停后才能开始自动作业"
        }
        if (state.gpsFixType != 6) {
            return "未下发：需要 RTK Fixed"
        }
        val hAcc = state.horizontalAccuracyM
        if (hAcc == null || hAcc > REQUIRED_HORIZONTAL_ACCURACY_M) {
            return "未下发：水平精度需 ≤ 0.02 m"
        }
        return null
    }

    fun autoWorkStartBlockReason(
        state: FourWisVehicleState,
        startPoint: LatLng?,
        toleranceM: Float = AUTO_START_TOLERANCE_M
    ): String? {
        startPoint ?: return null
        val latitude = state.latitude ?: return "未下发：缺少车辆当前位置，无法确认作业起点"
        val longitude = state.longitude ?: return "未下发：缺少车辆当前位置，无法确认作业起点"
        val distanceM = PathPlanner.distanceMeters(LatLng(latitude, longitude), startPoint)
        return if (distanceM > toleranceM) {
            "未下发：请先遥控到作业起点，当前距离 %.1f m".format(distanceM)
        } else {
            null
        }
    }

    fun gpsFixLabel(fixType: Int?): String = when (fixType) {
        6 -> "RTK Fixed"
        5 -> "RTK Float"
        4 -> "DGPS"
        3 -> "3D Fix"
        2 -> "2D Fix"
        1 -> "No Fix"
        else -> "--"
    }

    fun autoStateLabel(autoState: Int?): String = when (autoState) {
        0 -> "IDLE"
        1 -> "ROW_WORKING"
        2 -> "IMPLEMENT_RAISE"
        3 -> "HEADLAND_TURN"
        4 -> "LINE_SHIFT"
        5 -> "IMPLEMENT_LOWER"
        6 -> "COMPLETED"
        7 -> "PAUSED"
        8 -> "FAULT_HOLD"
        else -> "--"
    }
}
