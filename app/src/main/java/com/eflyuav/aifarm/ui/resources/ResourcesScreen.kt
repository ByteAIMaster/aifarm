package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.model.Machine
import com.eflyuav.aifarm.model.MachineStatus
import com.eflyuav.aifarm.model.EquipmentType
import com.eflyuav.aifarm.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(navController: NavHostController) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("农机", "终端", "农具")

    // Mock data
    val machines = listOf(
        Machine("001", "雷沃欧豹", "M1204-X", EquipmentType.MACHINE, MachineStatus.ONLINE, 0.8f, 4),
        Machine("002", "作业机器人A1", "Robot-V1", EquipmentType.ROBOT, MachineStatus.ONLINE, 0.9f, 5),
        Machine("003", "东方红", "LF2204", EquipmentType.MACHINE, MachineStatus.OFFLINE, 0.4f, 2)
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("装备资源") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { /* TODO: 添加逻辑 */ }) {
                Icon(Icons.Default.Add, contentDescription = "添加")
            }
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

            when (selectedTab) {
                0 -> MachineList(machines, navController) { machine ->
                    navController.navigate(Screen.RemoteControl.createRoute(machine.id))
                }
                1 -> CenterText("终端列表 (待实现)")
                2 -> CenterText("农具列表 (待实现)")
            }
        }
    }
}

@Composable
fun MachineList(machines: List<Machine>, navController: NavHostController, onRemoteClick: (Machine) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(machines) { machine ->
            ListItem(
                headlineContent = { Text(machine.name) },
                supportingContent = { Text("型号: ${machine.model} | 状态: ${machine.status}") },
                leadingContent = {
                    Icon(Icons.Default.Agriculture, contentDescription = null)
                },
                modifier = Modifier.clickable {
                    navController.navigate(Screen.EquipmentDetail.createRoute(machine.id))
                },
                trailingContent = {
                    if (machine.status == MachineStatus.ONLINE) {
                        TextButton(onClick = { onRemoteClick(machine) }) {
                            Text("遥控")
                        }
                    }
                }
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
