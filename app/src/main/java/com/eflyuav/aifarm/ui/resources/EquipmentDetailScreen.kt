package com.eflyuav.aifarm.ui.resources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.FourWisSafety
import com.eflyuav.aifarm.mavlink.FourWisVehicleState
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint
import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.ui.map.AmapPicker
import com.eflyuav.aifarm.ui.navigation.Screen
import com.eflyuav.aifarm.viewmodel.TrackViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentDetailScreen(navController: NavHostController, machineId: String) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("实时", "作业", "轨迹", "日志")
    val mavlinkClient = remember { FourWisMavlinkClient() }
    val connectionState by mavlinkClient.connectionState.collectAsStateWithLifecycle()
    val vehicleState by mavlinkClient.vehicleState.collectAsStateWithLifecycle()
    val trackViewModel: TrackViewModel = viewModel()
    val savedTrack by trackViewModel.track.collectAsStateWithLifecycle()

    LaunchedEffect(machineId, vehicleState.latitude, vehicleState.longitude) {
        if (!connectionState.connected) {
            mavlinkClient.connect(MavlinkEndpoint.DEFAULT)
        }
        val lat = vehicleState.latitude
        val lon = vehicleState.longitude
        if (lat != null && lon != null) {
            trackViewModel.savePoint(
                machineId = machineId,
                point = LatLng(lat, lon),
                speedMps = vehicleState.groundSpeedMps ?: 0f,
                headingDeg = vehicleState.headingDeg ?: 0f,
                taskId = vehicleState.activeTaskId ?: 0
            )
        }
    }
    LaunchedEffect(machineId) {
        trackViewModel.loadTrack(machineId)
    }
    DisposableEffect(Unit) {
        onDispose { mavlinkClient.close() }
    }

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
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }
            when (selectedTab) {
                0 -> RealtimeTab(vehicleState, connectionState.linkActive)
                1 -> WorkTab(vehicleState)
                2 -> TrackTab(
                    vehicleState,
                    savedTrack.map { LatLng(it.latitude, it.longitude) },
                    onClear = { trackViewModel.clearTrack(machineId) }
                )
                3 -> LogTab(vehicleState, connectionState.rxPacketCount, connectionState.crcErrorCount)
            }
        }
    }
}

@Composable
private fun RealtimeTab(state: FourWisVehicleState, linkActive: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("MAVLink2 实时监控", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardCard("链路", if (linkActive) "在线" else "离线", if (linkActive) Color.Green else Color.Red, Modifier.weight(1f))
            DashboardCard("电量", "${state.batteryRemaining ?: 0}%", Color.Green, Modifier.weight(1f))
            DashboardCard("速度", "${((state.groundSpeedMps ?: 0f) * 3.6f).format(1)} km/h", Color.Blue, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("位置: ${state.latitude?.format(7) ?: "--"}, ${state.longitude?.format(7) ?: "--"}")
                Text("航向: ${state.headingDeg?.format(1) ?: "--"} deg")
                Text("GPS: fix=${state.gpsFixType ?: "--"} sat=${state.satellitesVisible ?: "--"} hAcc=${state.horizontalAccuracyM?.format(2) ?: "--"}m")
                Text("姿态: pitch=${state.pitchDeg?.format(1) ?: "--"} roll=${state.rollDeg?.format(1) ?: "--"} yaw=${state.yawDeg?.format(1) ?: "--"}")
            }
        }
    }
}

@Composable
private fun WorkTab(state: FourWisVehicleState) {
    val progress = when {
        state.activeTaskId != null && state.groundSpeedMps != null && state.groundSpeedMps > 0.05f -> 0.65f
        state.activeTaskId != null -> 0.2f
        else -> 0f
    }
    Column(modifier = Modifier.padding(16.dp)) {
        Text("当前作业任务", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("任务 ID: ${state.activeTaskId ?: "--"}")
                Text("作业模式: ${state.workModeCode?.let { if (it == 1) "播种" else if (it == 2) "中耕" else "无" } ?: "--"}")
                Text("自动阶段: ${FourWisSafety.autoStateLabel(state.autoState)} / 第 ${(state.autoCurrentPass ?: 0) + 1} 趟")
                Text("目标速度: ${state.targetVx.format(2)} m/s")
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text("进度估算: ${(progress * 100).toInt()}%")
            }
        }
    }
}

@Composable
private fun TrackTab(state: FourWisVehicleState, track: List<LatLng>, onClear: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("作业轨迹 (${track.size} 点)", style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.TextButton(onClick = onClear) { Text("清空") }
        }
        Spacer(Modifier.height(8.dp))
        AmapPicker(track = track, points = emptyList(), modifier = Modifier.fillMaxWidth().height(360.dp))
        Spacer(Modifier.height(8.dp))
        Text("当前位置: ${state.latitude?.format(7) ?: "--"}, ${state.longitude?.format(7) ?: "--"}")
    }
}

@Composable
private fun LogTab(state: FourWisVehicleState, rx: Long, crcErrors: Long) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("MAVLink2 日志", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        listOf(
            "RX packets: $rx",
            "CRC errors: $crcErrors",
            "Last ACK: ${state.lastAckText ?: "--"}",
            "Last status: ${state.lastStatusText ?: "--"}",
            "Fault bits: ${state.faultBits ?: 0}"
        ).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            HorizontalDivider()
        }
    }
}

@Composable
private fun DashboardCard(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleLarge, color = color)
        }
    }
}

private fun Float?.format(digits: Int): String = if (this == null) "--" else "%.${digits}f".format(this)
private fun Double.format(digits: Int): String = "%.${digits}f".format(this)
