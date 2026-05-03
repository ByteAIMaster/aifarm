package com.eflyuav.aifarm.ui.remote

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.FourWisSafety
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GpsDebugScreen(navController: NavHostController, machineId: String) {
    val mavlinkClient = remember { FourWisMavlinkClient() }
    val vehicleState by mavlinkClient.vehicleState.collectAsState()
    LaunchedEffect(machineId) {
        mavlinkClient.connect(MavlinkEndpoint.DEFAULT)
    }
    DisposableEffect(Unit) {
        onDispose { mavlinkClient.close() }
    }
    val rtkStatus = FourWisSafety.gpsFixLabel(vehicleState.gpsFixType)
    val satCount = vehicleState.satellitesVisible ?: 0
    val hAccuracy = vehicleState.horizontalAccuracyM ?: 0f
    val vAccuracy = vehicleState.verticalAccuracyM ?: 0f
    val autoWorkReady = FourWisSafety.canStartAutoWork(vehicleState)
    
    // 天线偏移补偿 (Lever Arm)
    var antennaOffsetX by remember { mutableStateOf("0.5") }
    var antennaOffsetY by remember { mutableStateOf("0.0") }
    var antennaOffsetZ by remember { mutableStateOf("1.2") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("高精度导航调试 - $machineId") },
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
            Text("定位状态 (3.3.1)", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("解算状态")
                        Text(rtkStatus, color = if (autoWorkReady) Color.Green else Color.Red, style = MaterialTheme.typography.bodyLarge)
                    }
                    Divider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("卫星数量")
                        Text("$satCount 颗")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("水平精度 (CEP)")
                        Text("${String.format("%.3f", hAccuracy)} m")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("垂直精度")
                        Text("${String.format("%.3f", vAccuracy)} m")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("自动作业门控")
                        Text(if (autoWorkReady) "Ready" else (FourWisSafety.autoWorkBlockReason(vehicleState) ?: "--"))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text("天线偏移补偿 (Lever Arm)", style = MaterialTheme.typography.titleMedium)
            Text("设置 GPS 天线相对于后轴中心的物理偏移", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = antennaOffsetX,
                onValueChange = { antennaOffsetX = it },
                label = { Text("X 轴偏移 (米)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = antennaOffsetY,
                onValueChange = { antennaOffsetY = it },
                label = { Text("Y 轴偏移 (米)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = antennaOffsetZ,
                onValueChange = { antennaOffsetZ = it },
                label = { Text("Z 轴偏移 (米)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { mavlinkClient.connect(MavlinkEndpoint.DEFAULT) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("刷新RTK状态")
            }
        }
    }
}
