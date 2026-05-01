package com.eflyuav.aifarm.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.mqtt.MqttManager
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteControlScreen(navController: NavHostController, machineId: String) {
    val context = LocalContext.current
    var isEmergencyStop by remember { mutableStateOf(false) }
    var steeringMode by remember { mutableStateOf("普通") }
    
    // 实时状态数据
    var speed by remember { mutableFloatStateOf(0f) }
    var rpm by remember { mutableIntStateOf(0) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var roll by remember { mutableFloatStateOf(0f) }

    // MQTT Manager
    val mqttManager = remember { MqttManager(context) }
    LaunchedEffect(machineId) {
        mqttManager.connect("tcp://broker.emqx.io:1883", "android_rc_${machineId}")
        mqttManager.subscribe("machine/$machineId/status") { payload ->
            // 解析回传状态 (简单示例)
            // val data = Json.decodeFromString<MachineStatusUpdate>(payload)
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            mqttManager.disconnect()
        }
    }

    // Video Player
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri("rtsp://admin:123456@192.168.1.100:554/h264/ch1/main/av_stream")
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("远程遥控 - $machineId") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { /* TODO: 切换图传 */ }) {
                        Icon(Icons.Default.Videocam, contentDescription = "图传")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Video Background
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // UI Overlay
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 3.5.1 实时状态监控
                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatusItem(label = "转速", value = "$rpm RPM", color = Color.White)
                        StatusItem(label = "速度", value = "${String.format("%.1f", speed)} km/h", color = Color.White)
                        StatusItem(label = "姿态", value = "P:${pitch.toInt()}° R:${roll.toInt()}°", color = Color.White)
                        StatusItem(label = "信号", value = "RTK", color = Color.Green)
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // 3.6.3 核心控制能力 (四轴四转)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // 左摇杆：动力轴 (前进/后退)
                    Joystick(
                        label = "动力轴",
                        onMove = { x, y ->
                            if (!isEmergencyStop) {
                                mqttManager.publish("machine/$machineId/drive", "{\"v\":${-y},\"w\":$x}")
                            }
                        }
                    )

                    // 中间控制区
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = { 
                                isEmergencyStop = !isEmergencyStop
                                mqttManager.publish("machine/$machineId/cmd", "{\"type\":\"ESTOP\",\"val\":$isEmergencyStop}")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEmergencyStop) Color.Gray else Color.Red
                            ),
                            modifier = Modifier.size(70.dp),
                            shape = CircleShape
                        ) {
                            Text("急停", color = Color.White)
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // 转向模式切换
                        Row {
                            AssistButton(
                                text = "普通转", 
                                isSelected = steeringMode == "普通",
                                onClick = { 
                                    steeringMode = "普通"
                                    mqttManager.publish("machine/$machineId/mode", "NORMAL")
                                }
                            )
                            AssistButton(
                                text = "原地转", 
                                isSelected = steeringMode == "原地",
                                onClick = { 
                                    steeringMode = "原地"
                                    mqttManager.publish("machine/$machineId/mode", "PIVOT")
                                }
                            )
                        }
                    }

                    // 右摇杆：转向轴/作业轴
                    Joystick(
                        label = "转向轴",
                        onMove = { x, y ->
                            if (!isEmergencyStop) {
                                mqttManager.publish("machine/$machineId/steer", "{\"x\":$x,\"y\":$y}")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun Joystick(
    label: String,
    onMove: (x: Float, y: Float) -> Unit
) {
    var offset by remember { mutableStateOf(Offset.Zero) }
    val radius = 70.dp
    val thumbRadius = 25.dp

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(radius * 2)
                .background(Color.Black.copy(alpha = 0.3f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            offset = Offset.Zero
                            onMove(0f, 0f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val newOffset = offset + dragAmount
                            val distance = sqrt(newOffset.x.pow(2) + newOffset.y.pow(2))
                            val maxRadius = size.width / 2f
                            
                            offset = if (distance <= maxRadius) {
                                newOffset
                            } else {
                                Offset(
                                    x = (newOffset.x / distance) * maxRadius,
                                    y = (newOffset.y / distance) * maxRadius
                                )
                            }
                            // 归一化输出 -1.0 到 1.0
                            onMove(offset.x / maxRadius, offset.y / maxRadius)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // 背景网格/装饰
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = Color.White.copy(alpha = 0.2f), radius = size.minDimension / 2f)
            }
            
            // 摇杆头
            Box(
                modifier = Modifier
                    .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                    .size(thumbRadius * 2)
                    .background(Color.White, CircleShape)
                    .padding(4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().background(Color.DarkGray, CircleShape))
            }
        }
        Text(text = label, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun AssistButton(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.5f)
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.padding(2.dp).height(32.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun StatusItem(label: String, value: String, color: Color = Color.Unspecified) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.7f))
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
