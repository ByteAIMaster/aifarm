package com.eflyuav.aifarm.ui.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.model.WorkMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTaskScreen(navController: NavHostController) {
    var taskName by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(WorkMode.SOWING) }
    var selectedFieldId by remember { mutableStateOf("") }
    var sowingDepth by remember { mutableStateOf("5.0") }
    var spacing by remember { mutableStateOf("20.0") }
    var cultivationDepth by remember { mutableStateOf("10.0") }
    
    // Mock fields list for selection (3.1.4)
    val fields = listOf("北区玉米地", "南区小麦地", "试验田A")
    var expanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新建农事任务") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = taskName,
                onValueChange = { taskName = it },
                label = { Text("任务名称") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3.1.4 地块选择
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = selectedFieldId.ifEmpty { "请选择地块" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("关联地块") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    fields.forEach { fieldName ->
                        DropdownMenuItem(
                            text = { Text(fieldName) },
                            onClick = {
                                selectedFieldId = fieldName
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text("作业模式", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = selectedMode == WorkMode.SOWING,
                    onClick = { selectedMode = WorkMode.SOWING },
                    label = { Text("播种模式") },
                    modifier = Modifier.padding(end = 8.dp)
                )
                FilterChip(
                    selected = selectedMode == WorkMode.INTER_CULTIVATION,
                    onClick = { selectedMode = WorkMode.INTER_CULTIVATION },
                    label = { Text("中耕模式") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3.4.1 专属参数配置
            if (selectedMode == WorkMode.SOWING) {
                Text("播种配置", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = sowingDepth,
                    onValueChange = { sowingDepth = it },
                    label = { Text("播种深度 (cm)") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                OutlinedTextField(
                    value = spacing,
                    onValueChange = { spacing = it },
                    label = { Text("株距 (cm)") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            } else {
                Text("中耕配置", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = cultivationDepth,
                    onValueChange = { cultivationDepth = it },
                    label = { Text("中耕深度 (cm)") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { 
                    // TODO: 保存任务逻辑
                    navController.popBackStack() 
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("确认并下发任务")
            }
        }
    }
}
