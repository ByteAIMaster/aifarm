package com.eflyuav.aifarm.ui.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.model.LogSeverity
import com.eflyuav.aifarm.model.OperationLog
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(navController: NavHostController) {
    var selectedSeverity by remember { mutableStateOf<LogSeverity?>(null) }
    
    // Mock Data
    val allLogs = remember {
        listOf(
            OperationLog("1", "M-001", System.currentTimeMillis() - 100000, "设备启动成功", LogSeverity.INFO),
            OperationLog("2", "M-001", System.currentTimeMillis() - 300000, "RTK 信号弱，进入浮点解模式", LogSeverity.WARNING),
            OperationLog("3", "R-002", System.currentTimeMillis() - 500000, "避障传感器触发，紧急停止", LogSeverity.ERROR),
            OperationLog("4", "M-001", System.currentTimeMillis() - 800000, "开始播种作业任务", LogSeverity.INFO),
            OperationLog("5", "T-005", System.currentTimeMillis() - 1200000, "电池电压偏低 (<10%)", LogSeverity.WARNING),
            OperationLog("6", "M-001", System.currentTimeMillis() - 1500000, "通讯超时，正在重连 MQTT", LogSeverity.ERROR),
        )
    }

    val filteredLogs = if (selectedSeverity == null) allLogs else allLogs.filter { it.severity == selectedSeverity }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("系统日志与告警") },
                actions = {
                    IconButton(onClick = { /* TODO: 过滤 */ }) {
                        Icon(Icons.Default.FilterList, contentDescription = "过滤")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            // Severity Filter Tags
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedSeverity == null,
                    onClick = { selectedSeverity = null },
                    label = { Text("全部") }
                )
                FilterChip(
                    selected = selectedSeverity == LogSeverity.INFO,
                    onClick = { selectedSeverity = LogSeverity.INFO },
                    label = { Text("常规") }
                )
                FilterChip(
                    selected = selectedSeverity == LogSeverity.WARNING,
                    onClick = { selectedSeverity = LogSeverity.WARNING },
                    label = { Text("警告") }
                )
                FilterChip(
                    selected = selectedSeverity == LogSeverity.ERROR,
                    onClick = { selectedSeverity = LogSeverity.ERROR },
                    label = { Text("错误") }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredLogs) { log ->
                    LogItem(log)
                }
            }
        }
    }
}

@Composable
fun LogItem(log: OperationLog) {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    val dateString = sdf.format(Date(log.timestamp))

    val statusColor = when (log.severity) {
        LogSeverity.INFO -> Color(0xFF4CAF50)
        LogSeverity.WARNING -> Color(0xFFFF9800)
        LogSeverity.ERROR -> Color(0xFFF44336)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .offset(y = 4.dp)
                    .background(statusColor, CircleShape)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = log.machineId,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = dateString,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = log.content,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                if (log.severity == LogSeverity.ERROR) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Warning, 
                            contentDescription = null, 
                            tint = Color.Red, 
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "需要立即处理",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Red
                        )
                    }
                }
            }
        }
    }
}
