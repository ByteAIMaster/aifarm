package com.eflyuav.aifarm.ui.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.model.FarmTask
import com.eflyuav.aifarm.model.TaskStatus
import com.eflyuav.aifarm.model.WorkMode

import com.eflyuav.aifarm.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(navController: NavHostController) {
    // Mock data
    val tasks = listOf(
        FarmTask("T001", "春季播种任务", WorkMode.SOWING, "001", "F001", TaskStatus.ONGOING, "2024-04-28", sowingDepth = 5f, sowingSpacing = 20f),
        FarmTask("T002", "夏季中耕任务", WorkMode.INTER_CULTIVATION, "002", "F002", TaskStatus.PENDING, "2024-04-29", cultivationDepth = 10f)
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("任务管理") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { navController.navigate(Screen.CreateTask.route) }) {
                Icon(Icons.Default.Add, contentDescription = "新增任务")
            }
        }
    ) { paddingValues ->
        if (tasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Text("暂无任务")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(tasks) { task ->
                    TaskItem(task)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun TaskItem(task: FarmTask) {
    ListItem(
        headlineContent = { Text(task.name) },
        supportingContent = {
            Text("日期: ${task.plannedDate} | 状态: ${task.status}")
        },
        leadingContent = {
            Icon(Icons.Default.Assignment, contentDescription = null)
        },
        trailingContent = {
            val progress = when(task.status) {
                TaskStatus.COMPLETED -> 1f
                TaskStatus.ONGOING -> 0.65f
                TaskStatus.PAUSED -> 0.35f
                TaskStatus.PENDING -> 0f
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${(progress * 100).toInt()}%")
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.width(60.dp)
                )
            }
        }
    )
}
