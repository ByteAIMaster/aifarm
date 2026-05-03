package com.eflyuav.aifarm.ui.tasks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.data.FieldEntity
import com.eflyuav.aifarm.data.MachineRepository
import com.eflyuav.aifarm.data.TaskEntity
import com.eflyuav.aifarm.model.TaskStatus
import com.eflyuav.aifarm.model.WorkMode
import com.eflyuav.aifarm.ui.navigation.Screen
import com.eflyuav.aifarm.viewmodel.FieldViewModel
import com.eflyuav.aifarm.viewmodel.TaskViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(navController: NavHostController) {
    val viewModel: TaskViewModel = viewModel()
    val fieldViewModel: FieldViewModel = viewModel()
    val tasks by viewModel.tasks.collectAsState()
    val fields by fieldViewModel.fields.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("任务管理") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { navController.navigate(Screen.CreateTask.route) }) {
                Icon(Icons.Default.Add, contentDescription = "新增任务")
            }
        }
    ) { paddingValues ->
        if (tasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("暂无任务，点击右下角创建")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(tasks) { task ->
                    TaskItem(
                        task = task,
                        field = fields.firstOrNull { it.id.toString() == task.fieldId },
                        onDelete = { viewModel.deleteTask(task) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TaskItem(task: TaskEntity, field: FieldEntity?, onDelete: () -> Unit) {
    val machineName = MachineRepository.findMachine(task.machineId)?.name ?: task.machineId
    val fieldName = field?.name ?: task.fieldId
    ListItem(
        headlineContent = { Text(task.name) },
        supportingContent = {
            Text("${task.workMode.displayName()} | 农机 $machineName | 地块 $fieldName | 日期 ${task.plannedDate} | 状态 ${task.status.displayName()}")
        },
        leadingContent = { Icon(Icons.Default.Assignment, contentDescription = null) },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text("${(task.progress * 100).toInt()}%")
                LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.width(76.dp))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "删除任务")
                }
            }
        }
    )
}

private fun WorkMode.displayName(): String = when (this) {
    WorkMode.SOWING -> "播种"
    WorkMode.INTER_CULTIVATION -> "中耕"
}

private fun TaskStatus.displayName(): String = when (this) {
    TaskStatus.PENDING -> "待执行"
    TaskStatus.ONGOING -> "执行中"
    TaskStatus.COMPLETED -> "已完成"
    TaskStatus.PAUSED -> "暂停"
}
