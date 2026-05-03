package com.eflyuav.aifarm.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    object Home : Screen("home", "农场", Icons.Default.Home)
    object Resources : Screen("resources", "装备", Icons.Default.Build)
    object Fields : Screen("fields", "地块", Icons.Default.Layers)
    object Functions : Screen("functions", "功能", Icons.Default.List)
    object GenerateWorkLines : Screen("generate_work_lines", "生成作业线", Icons.Default.Map)
    object Tasks : Screen("tasks", "任务")
    object Settings : Screen("settings", "设置", Icons.Default.Settings)
    object CreateTask : Screen("create_task", "创建任务")
    object EquipmentDetail : Screen("equipment_detail/{machineId}", "装备详情") {
        fun createRoute(machineId: String) = "equipment_detail/$machineId"
    }
    object RemoteControl : Screen("remote_control/{machineId}", "远程遥控") {
        fun createRoute(machineId: String) = "remote_control/$machineId"
    }
    object GpsDebug : Screen("gps_debug/{machineId}", "导航调试") {
        fun createRoute(machineId: String) = "gps_debug/$machineId"
    }
    object Logs : Screen("logs", "日志")
}
