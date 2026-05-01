package com.eflyuav.aifarm.ui.functions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FunctionsScreen(navController: NavHostController) {
    val functionItems = listOf(
        FunctionItem("农事任务", Icons.Default.Assignment, Screen.Tasks.route),
        FunctionItem("基准线管理", Icons.Default.Timeline, Screen.Home.route), // 暂时回到首页触发采集
        FunctionItem("系统设置", Icons.Default.Settings, Screen.Settings.route),
        FunctionItem("系统日志", Icons.Default.History, Screen.Logs.route),
        FunctionItem("气象信息", Icons.Default.Cloud, Screen.Home.route),
        FunctionItem("帮助中心", Icons.Default.Help, Screen.Home.route)
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("功能中心") })
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(functionItems) { item ->
                FunctionCard(item) {
                    navController.navigate(item.route)
                }
            }
        }
    }
}

data class FunctionItem(val title: String, val icon: ImageVector, val route: String)

@Composable
fun FunctionCard(item: FunctionItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(item.icon, contentDescription = item.title, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(item.title, style = MaterialTheme.typography.labelMedium)
        }
    }
}
