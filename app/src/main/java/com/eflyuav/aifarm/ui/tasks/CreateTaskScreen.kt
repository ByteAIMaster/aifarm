package com.eflyuav.aifarm.ui.tasks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eflyuav.aifarm.data.FieldEntity
import com.eflyuav.aifarm.data.MachineRepository
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.FourWisSafety
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.SpeedGear
import com.eflyuav.aifarm.model.WorkMode
import com.eflyuav.aifarm.planning.PathPlanner
import com.eflyuav.aifarm.viewmodel.FieldViewModel
import com.eflyuav.aifarm.viewmodel.TaskViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTaskScreen(navController: NavHostController) {
    var taskName by remember { mutableStateOf("自动作业任务") }
    var selectedMode by remember { mutableStateOf(WorkMode.SOWING) }
    var selectedGear by remember { mutableStateOf(SpeedGear.MEDIUM) }
    var headlandTurn by remember { mutableStateOf(HeadlandTurn.PIVOT_180_THEN_SHIFT) }
    var targetSpeed by remember { mutableStateOf("0.6") }
    var seedRate by remember { mutableStateOf("12.5") }
    var sowingDepth by remember { mutableStateOf("3.0") }
    var cultivationDepth by remember { mutableStateOf("8.0") }
    var lastCommand by remember { mutableStateOf("未下发") }
    val taskViewModel: TaskViewModel = viewModel()
    val fieldViewModel: FieldViewModel = viewModel()
    val fields by fieldViewModel.fields.collectAsState()
    val machines = remember { MachineRepository.machines }
    var selectedMachineId by remember { mutableStateOf(machines.firstOrNull()?.id.orEmpty()) }
    var selectedFieldId by remember { mutableStateOf("") }
    var machineMenuExpanded by remember { mutableStateOf(false) }
    var fieldMenuExpanded by remember { mutableStateOf(false) }

    val client = remember { FourWisMavlinkClient() }
    val vehicleState by client.vehicleState.collectAsState()
    LaunchedEffect(selectedMachineId) {
        client.connect(
            host = MachineRepository.findMachine(selectedMachineId)?.ipAddress ?: MavlinkEndpoint.DEFAULT.host,
            port = MavlinkEndpoint.DEFAULT.port
        )
    }
    DisposableEffect(Unit) {
        onDispose { client.close() }
    }

    val selectedField = fields.firstOrNull { it.id.toString() == selectedFieldId } ?: fields.firstOrNull()
    val boundary = selectedField?.boundaryPoints().orEmpty().ifEmpty {
        listOf(
            LatLng(31.230000, 121.470000),
            LatLng(31.230000, 121.470120),
            LatLng(31.230090, 121.470120),
            LatLng(31.230090, 121.470000)
        )
    }
    val plannedPath = remember(selectedMode, selectedField?.id, boundary.size) {
        PathPlanner.planBoustophedon(boundary, selectedMode)
    }
    val defaults = PathPlanner.defaultsFor(selectedMode)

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

            Text("绑定农机", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { machineMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(machines.firstOrNull { it.id == selectedMachineId }?.let { "${it.name} (${it.id})" } ?: "请选择农机")
            }
            DropdownMenu(expanded = machineMenuExpanded, onDismissRequest = { machineMenuExpanded = false }) {
                machines.forEach { machine ->
                    DropdownMenuItem(
                        text = { Text("${machine.name} (${machine.id}) - ${machine.status}") },
                        onClick = {
                            selectedMachineId = machine.id
                            machineMenuExpanded = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text("绑定地块", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { fieldMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(selectedField?.let { "${it.name} (${it.area}亩)" } ?: "请先在地块管理中创建地块")
            }
            DropdownMenu(expanded = fieldMenuExpanded, onDismissRequest = { fieldMenuExpanded = false }) {
                fields.forEach { field ->
                    DropdownMenuItem(
                        text = { Text("${field.name} (${field.area}亩)") },
                        onClick = {
                            selectedFieldId = field.id.toString()
                            fieldMenuExpanded = false
                        }
                    )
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

            Text(
                "路径规划: ${plannedPath.waypoints.size / 2} 趟, 行距 ${defaults.rowSpacingM}m, 每趟 ${defaults.rowsPerPass} 行, 接行幅宽 ${defaults.workingWidthM}m",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = targetSpeed,
                onValueChange = { targetSpeed = it },
                label = { Text("目标速度 (m/s)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("速度挡位", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth()) {
                SpeedGear.values().forEach { gear ->
                    FilterChip(
                        selected = selectedGear == gear,
                        onClick = { selectedGear = gear },
                        label = { Text("${gear.label} ${FourWisSafety.autoSpeedLimitForGear(gear)}m/s") },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("地头策略", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    HeadlandTurn.PIVOT_180_THEN_SHIFT,
                    HeadlandTurn.U_TURN,
                    HeadlandTurn.CRAB_SHIFT_ONLY
                ).forEach { turn ->
                    FilterChip(
                        selected = headlandTurn == turn,
                        onClick = { headlandTurn = turn },
                        label = { Text(turn.displayName()) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }

            if (selectedMode == WorkMode.SOWING) {
                OutlinedTextField(
                    value = sowingDepth,
                    onValueChange = { sowingDepth = it },
                    label = { Text("播种深度 (cm)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = seedRate,
                    onValueChange = { seedRate = it },
                    label = { Text("播量/排种电机基准输出") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            } else {
                OutlinedTextField(
                    value = cultivationDepth,
                    onValueChange = { cultivationDepth = it },
                    label = { Text("中耕深度 (cm)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    FourWisSafety.autoWorkBlockReason(vehicleState)?.let { reason ->
                        lastCommand = reason
                        return@Button
                    }
                    val speed = FourWisSafety.clampAutoSpeedForGear(targetSpeed.toFloatOrNull() ?: 0.6f, selectedGear)
                    val depth = if (selectedMode == WorkMode.SOWING) {
                        sowingDepth.toFloatOrNull() ?: 3.0f
                    } else {
                        cultivationDepth.toFloatOrNull() ?: 8.0f
                    }
                    val taskNumericId = kotlin.math.abs(taskName.hashCode()) and 0xFFFF
                    val autoWorkPlan = PathPlanner.autoWorkPlanFromWaypoints(plannedPath.waypoints)
                    FourWisSafety.autoWorkStartBlockReason(vehicleState, autoWorkPlan.startPoint)?.let { reason ->
                        lastCommand = reason
                        return@Button
                    }
                    taskViewModel.createTask(
                        name = taskName,
                        workMode = selectedMode,
                        machineId = selectedMachineId.ifBlank { "001" },
                        fieldId = selectedField?.id?.toString() ?: "0",
                        plannedDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()),
                        targetSpeedMps = speed,
                        workingWidthM = defaults.workingWidthM,
                        depthCm = depth,
                        activeTaskId = taskNumericId.toLong()
                    )

                    client.configureAndStartAutoWork(
                        workMode = selectedMode,
                        taskNumericId = taskNumericId,
                        targetSpeedMps = speed,
                        rowSpacingM = defaults.rowSpacingM,
                        rowsPerPass = defaults.rowsPerPass,
                        workingWidthM = defaults.workingWidthM,
                        rowLengthM = autoWorkPlan.rowLengthM,
                        passCount = autoWorkPlan.passCount,
                        implementDepthCm = depth,
                        seedRate = if (selectedMode == WorkMode.SOWING) seedRate.toFloatOrNull() ?: 12.5f else null,
                        headlandTurn = headlandTurn,
                        rowHeadingDeg = autoWorkPlan.rowHeadingDeg
                    )
                    lastCommand = "已下发: $taskName / ${selectedGear.label}挡 ${speed}m/s / ${headlandTurn.displayName()}"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("确认并下发任务")
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(lastCommand, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun FieldEntity.boundaryPoints(): List<LatLng> {
    return runCatching {
        val type = object : com.google.gson.reflect.TypeToken<List<LatLng>>() {}.type
        com.google.gson.Gson().fromJson<List<LatLng>>(boundaryPointsJson, type)
    }.getOrDefault(emptyList())
}

private fun HeadlandTurn.displayName(): String = when (this) {
    HeadlandTurn.NONE -> "不自动接行"
    HeadlandTurn.PIVOT_180_THEN_SHIFT -> "原地180+横移"
    HeadlandTurn.U_TURN -> "连续U形/斜移"
    HeadlandTurn.CRAB_SHIFT_ONLY -> "仅横移"
}
