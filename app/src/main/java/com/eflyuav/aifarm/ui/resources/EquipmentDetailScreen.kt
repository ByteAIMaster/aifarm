package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentDetailScreen(navController: NavHostController, machineId: String) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("信息", "作业", "统计", "日志")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("装备详情 - $machineId") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navController.navigate(Screen.RemoteControl.createRoute(machineId)) },
                icon = { Icon(Icons.Default.SettingsRemote, null) },
                text = { Text("进入遥控") }
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> InfoTabContent()
                    1 -> WorkTabContent()
                    2 -> StatsTabContent()
                    3 -> LogsTabContent()
                }
            }
        }
    }
}

@Composable
fun InfoTabContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // 3.5.1 实时看板
        Text("基础运行状态", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DashboardCard("电量/油量", "85%", Color.Green, Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            DashboardCard("实时转速", "1450 RPM", Color.Blue, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("姿态监控 (IMU)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    StatusIndicator("俯仰 (Pitch)", "+2.5°")
                    StatusIndicator("横滚 (Roll)", "-1.2°")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("传感器历史趋势", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        TrendChart(
            data = listOf(0.2f, 0.5f, 0.4f, 0.8f, 0.7f, 0.9f, 0.6f, 0.85f),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun WorkTabContent() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("当前作业任务", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("任务名称: 春季播种", style = MaterialTheme.typography.bodyLarge)
                Text("模式: 播种模式", style = MaterialTheme.typography.bodyMedium)
                Text("进度: 65%", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { 0.65f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text("作业面积: 12.5 亩 / 20 亩", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun StatsTabContent() {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("作业数据统计 (3.5.2)", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            DashboardCard("累计时长", "128h", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            DashboardCard("累计面积", "450 亩", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        }
    }
}

@Composable
fun LogsTabContent() {
    val logs = listOf(
        "2024-04-28 10:00:01 - 设备上线",
        "2024-04-28 10:05:23 - 开始任务: 春季播种",
        "2024-04-28 10:15:10 - 姿态异常告警 (已自动恢复)",
        "2024-04-28 10:30:00 - 暂停作业 (手动)",
        "2024-04-28 10:35:00 - 远程遥控开启",
        "2024-04-28 10:40:12 - 远程遥控关闭"
    )

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("全量日志溯源 (3.5.3)", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.foundation.lazy.LazyColumn {
            items(logs.size) { index ->
                Text(
                    text = logs[index],
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun DashboardCard(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        }
    }
}

@Composable
fun StatusIndicator(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun TrendChart(data: List<Float>, color: Color) {
    Card(modifier = Modifier.fillMaxWidth().height(200.dp)) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val width = size.width
            val height = size.height
            val spacing = width / (data.size - 1)
            
            val path = Path().apply {
                data.forEachIndexed { index, value ->
                    val x = index * spacing
                    val y = height - (value * height)
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 4.dp.toPx())
            )
        }
    }
}
