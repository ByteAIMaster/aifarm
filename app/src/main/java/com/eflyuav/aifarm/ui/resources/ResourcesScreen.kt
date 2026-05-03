package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.data.MachineRepository
import com.eflyuav.aifarm.data.TerminalEntity
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint
import com.eflyuav.aifarm.model.Machine
import com.eflyuav.aifarm.model.MachineStatus
import com.eflyuav.aifarm.ui.navigation.Screen
import com.eflyuav.aifarm.ui.scan.QrScannerDialog
import com.eflyuav.aifarm.viewmodel.TerminalViewModel
import com.google.gson.JsonParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(navController: NavHostController) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("农机", "终端", "农具")
    var showAddDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var snQuery by remember { mutableStateOf("") }
    val terminalViewModel: TerminalViewModel = viewModel()
    val terminals by terminalViewModel.terminals.collectAsState()
    val mavlinkClient = remember { FourWisMavlinkClient() }
    val connectionState by mavlinkClient.connectionState.collectAsStateWithLifecycle()
    val vehicleState by mavlinkClient.vehicleState.collectAsStateWithLifecycle()

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && !connectionState.connected) {
            mavlinkClient.connect(MavlinkEndpoint.DEFAULT)
        }
    }
    LaunchedEffect(
        selectedTab,
        connectionState.linkActive,
        vehicleState.batteryRemaining,
        vehicleState.gpsFixType,
        vehicleState.groundSpeedMps
    ) {
        if (selectedTab == 1 && terminals.isNotEmpty()) {
            val summary = "bat=${vehicleState.batteryRemaining ?: "--"}%, gps=${vehicleState.gpsFixType ?: "--"}, speed=${vehicleState.groundSpeedMps?.let { "%.2f".format(it) } ?: "--"}m/s"
            terminals.forEach { terminalViewModel.updateFromMavlink(it, connectionState.linkActive, summary) }
        }
    }
    DisposableEffect(Unit) {
        onDispose { mavlinkClient.close() }
    }

    val machines = MachineRepository.machines

    Scaffold(
        topBar = { TopAppBar(title = { Text("装备资源") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加")
            }
        }
    ) { paddingValues ->
        if (showAddDialog) {
            AddResourceDialog(
                selectedTab = selectedTab,
                snQuery = snQuery,
                onSnChange = { snQuery = it },
                onScan = {
                    showScanner = true
                },
                onDismiss = { showAddDialog = false },
                onConfirm = {
                    if (selectedTab == 1) {
                        val binding = parseTerminalBinding(snQuery)
                        terminalViewModel.addTerminal(
                            name = binding.name,
                            type = binding.type,
                            systemId = binding.systemId,
                            componentId = binding.componentId
                        )
                    }
                    showAddDialog = false
                    snQuery = ""
                }
            )
        }
        if (showScanner) {
            QrScannerDialog(
                onResult = { value ->
                    val binding = parseTerminalBinding(value)
                    terminalViewModel.addTerminal(binding.name, binding.type, binding.systemId, binding.componentId)
                    snQuery = value
                    showScanner = false
                    showAddDialog = false
                },
                onDismiss = { showScanner = false }
            )
        }

        Column(modifier = Modifier.padding(paddingValues)) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }

            when (selectedTab) {
                0 -> MachineList(machines, navController) { machine ->
                    navController.navigate(Screen.RemoteControl.createRoute(machine.id))
                }
                1 -> TerminalList(terminals, connectionState.linkActive, onDelete = terminalViewModel::deleteTerminal)
                2 -> ImplementList()
            }
        }
    }
}

@Composable
private fun AddResourceDialog(
    selectedTab: Int,
    snQuery: String,
    onSnChange: (String) -> Unit,
    onScan: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (selectedTab == 1) "绑定智能终端" else "绑定新装备") },
        text = {
            Column {
                Text(if (selectedTab == 1) "基于 MAVLink2 system/component 建立终端数据连接" else "支持扫码绑定或手动录入序列号")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = snQuery,
                    onValueChange = onSnChange,
                    label = { Text(if (selectedTab == 1) "终端名称 / SN" else "SN 序列号") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.QrCode, null)
                    Spacer(Modifier.width(8.dp))
                    Text("扫码绑定")
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("确定绑定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun MachineList(machines: List<Machine>, navController: NavHostController, onRemoteClick: (Machine) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(machines) { machine ->
            ListItem(
                headlineContent = { Text(machine.name) },
                supportingContent = { Text("型号: ${machine.model} | 状态: ${machine.status} | 信号 ${machine.signalStrength}") },
                leadingContent = { Icon(Icons.Default.Agriculture, contentDescription = null) },
                modifier = Modifier.clickable { navController.navigate(Screen.EquipmentDetail.createRoute(machine.id)) },
                trailingContent = {
                    if (machine.status == MachineStatus.ONLINE) {
                        TextButton(onClick = { onRemoteClick(machine) }) { Text("遥控") }
                    }
                }
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun TerminalList(terminals: List<TerminalEntity>, linkActive: Boolean, onDelete: (TerminalEntity) -> Unit) {
    if (terminals.isEmpty()) {
        CenterText("暂无终端，点击右下角绑定 MAVLink2 传感器/终端")
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(terminals) { terminal ->
            ListItem(
                headlineContent = { Text(terminal.name) },
                supportingContent = {
                    Text("${terminal.type} | sys=${terminal.mavlinkSystemId} comp=${terminal.mavlinkComponentId} | ${if (linkActive) terminal.status else "OFFLINE"} | ${terminal.lastValue.ifBlank { "等待 MAVLink2 遥测" }}")
                },
                leadingContent = { Icon(Icons.Default.Memory, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { onDelete(terminal) }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除终端")
                    }
                }
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun ImplementList() {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(listOf("液压升降农具", "四排播种机", "中耕除草机")) { implement ->
            ListItem(
                headlineContent = { Text(implement) },
                supportingContent = { Text("通过 MAVLink2 SET_IMPLEMENT/SET_SEED_RATE/SET_CULTIVATION_DEPTH 联动") },
                leadingContent = { Icon(Icons.Default.Agriculture, contentDescription = null) }
            )
            HorizontalDivider()
        }
    }
}

@Composable
fun CenterText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text)
    }
}

private data class TerminalBinding(
    val name: String,
    val type: String,
    val systemId: Int,
    val componentId: Int
)

private fun parseTerminalBinding(raw: String): TerminalBinding {
    val fallbackName = raw.ifBlank { "MAVLink2 终端" }
    if (raw.isBlank()) {
        return TerminalBinding(fallbackName, "农业传感器", 1, 1)
    }
    runCatching {
        val json = JsonParser.parseString(raw).asJsonObject
        return TerminalBinding(
            name = json["name"]?.asString ?: json["sn"]?.asString ?: fallbackName,
            type = json["type"]?.asString ?: "农业传感器",
            systemId = json["systemId"]?.asInt ?: json["sys"]?.asInt ?: 1,
            componentId = json["componentId"]?.asInt ?: json["comp"]?.asInt ?: 1
        )
    }
    val pairs = raw.split(';', ',', '&')
        .mapNotNull {
            val parts = it.split('=', ':').map(String::trim)
            if (parts.size >= 2) parts[0].lowercase() to parts[1] else null
        }
        .toMap()
    return TerminalBinding(
        name = pairs["name"] ?: pairs["sn"] ?: fallbackName,
        type = pairs["type"] ?: "农业传感器",
        systemId = pairs["systemid"]?.toIntOrNull() ?: pairs["sys"]?.toIntOrNull() ?: 1,
        componentId = pairs["componentid"]?.toIntOrNull() ?: pairs["comp"]?.toIntOrNull() ?: 1
    )
}
