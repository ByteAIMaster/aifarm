package com.eflyuav.aifarm.mavlink

import com.eflyuav.aifarm.model.ControlSource
import com.eflyuav.aifarm.model.DriveMode
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.ImplementAction
import com.eflyuav.aifarm.model.WorkMode

object FourWisMavlinkCommands {
    const val SET_DRIVE_MODE = 31001
    const val SET_VELOCITY = 31002
    const val SET_WHEEL = 31003
    const val EMERGENCY_STOP = 31004
    const val ACQUIRE_CONTROL = 31005
    const val RELEASE_CONTROL = 31006
    const val SET_SEED_RATE = 31016
    const val SET_CULTIVATION_DEPTH = 31017
    const val SET_IMPLEMENT = 31018
    const val MARK_POINT = 31019
    const val START_AUTO_WORK = 31032
    const val PAUSE_AUTO_WORK = 31033
    const val RESUME_AUTO_WORK = 31034
    const val STOP_AUTO_WORK = 31035
    const val SET_WORK_PARAM = 31036

    const val WORK_PARAM_SEED_RATE = 1
    const val WORK_PARAM_CULTIVATION_DEPTH = 2
    const val WORK_PARAM_SPEED_LIMIT = 3
    const val WORK_PARAM_IMPLEMENT_POSITION = 4
    const val WORK_PARAM_WORKING_WIDTH = 5
    const val WORK_PARAM_ROW_LENGTH = 6
    const val WORK_PARAM_PASS_COUNT = 7
    const val WORK_PARAM_IMPLEMENT_TIME = 8
    const val WORK_PARAM_ROW_HEADING = 9

    fun workModeCode(workMode: WorkMode): Int = when (workMode) {
        WorkMode.SOWING -> 1
        WorkMode.INTER_CULTIVATION -> 2
    }

    fun driveModeCode(mode: DriveMode): Int = mode.mavlinkCode
    fun controlSourceCode(source: ControlSource): Int = source.mavlinkCode
    fun implementActionCode(action: ImplementAction): Int = action.mavlinkCode
    fun headlandTurnCode(turn: HeadlandTurn): Int = turn.mavlinkCode
}
