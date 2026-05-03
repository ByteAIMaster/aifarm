package com.eflyuav.aifarm.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.eflyuav.aifarm.ui.home.HomeScreen
import com.eflyuav.aifarm.ui.resources.ResourcesScreen
import com.eflyuav.aifarm.ui.resources.FieldsScreen
import com.eflyuav.aifarm.ui.tasks.TasksScreen
import com.eflyuav.aifarm.ui.settings.SettingsScreen
import com.eflyuav.aifarm.ui.remote.RemoteControlScreen
import com.eflyuav.aifarm.ui.tasks.CreateTaskScreen
import com.eflyuav.aifarm.ui.resources.EquipmentDetailScreen
import com.eflyuav.aifarm.ui.remote.GpsDebugScreen
import com.eflyuav.aifarm.ui.logs.LogsScreen
import com.eflyuav.aifarm.ui.functions.FunctionsScreen
import com.eflyuav.aifarm.ui.planning.GenerateWorkLinesScreen

@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) { HomeScreen(navController) }
        composable(Screen.Resources.route) { ResourcesScreen(navController) }
        composable(Screen.Fields.route) { FieldsScreen(navController) }
        composable(Screen.Functions.route) { FunctionsScreen(navController) }
        composable(Screen.GenerateWorkLines.route) { GenerateWorkLinesScreen(navController) }
        composable(Screen.Tasks.route) { TasksScreen(navController) }
        composable(Screen.Settings.route) { SettingsScreen(navController) }
        composable(Screen.CreateTask.route) { CreateTaskScreen(navController) }
        composable(Screen.Logs.route) { LogsScreen(navController) }
        composable(Screen.EquipmentDetail.route) { backStackEntry ->
            val machineId = backStackEntry.arguments?.getString("machineId") ?: ""
            EquipmentDetailScreen(navController, machineId)
        }
        composable(Screen.RemoteControl.route) { backStackEntry ->
            val machineId = backStackEntry.arguments?.getString("machineId") ?: ""
            RemoteControlScreen(navController, machineId)
        }
        composable(Screen.GpsDebug.route) { backStackEntry ->
            val machineId = backStackEntry.arguments?.getString("machineId") ?: ""
            GpsDebugScreen(navController, machineId)
        }
    }
}
