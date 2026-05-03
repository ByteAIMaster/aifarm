package com.eflyuav.aifarm.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.FourWisSafety
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint
import com.eflyuav.aifarm.model.DriveMode
import com.eflyuav.aifarm.model.SpeedGear
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteControlScreen(navController: NavHostController, machineId: String) {
    val context = LocalContext.current
    var isEmergencyStop by remember { mutableStateOf(false) }
    var driveMode by remember { mutableStateOf(DriveMode.NORMAL) }
    var speedGear by remember { mutableStateOf(SpeedGear.MEDIUM) }
    val speedLimit = FourWisSafety.remoteSpeedLimitForGear(speedGear)
    val maxYawRate = 1.0f
    val defaultEndpoint = MavlinkEndpoint.DEFAULT

    val mavlinkClient = remember { FourWisMavlinkClient() }
    val connectionState by mavlinkClient.connectionState.collectAsStateWithLifecycle()
    val vehicleState by mavlinkClient.vehicleState.collectAsStateWithLifecycle()

    LaunchedEffect(machineId) {
        mavlinkClient.connect(defaultEndpoint)
        mavlinkClient.acquireControl(maxSpeedMps = speedLimit)
        mavlinkClient.setDriveMode(driveMode, maxSpeedMps = speedLimit)
    }

    DisposableEffect(Unit) {
        onDispose {
            mavlinkClient.releaseControl()
            mavlinkClient.close()
        }
    }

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
                title = { Text("Remote Control - $machineId") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { }) {
                        Icon(Icons.Default.Videocam, contentDescription = "Video")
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
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TelemetryStrip(
                    linkActive = connectionState.linkActive,
                    speedKmh = (vehicleState.groundSpeedMps ?: 0f) * 3.6f,
                    throttlePct = vehicleState.throttlePct ?: 0,
                    pitchDeg = vehicleState.pitchDeg ?: 0f,
                    rollDeg = vehicleState.rollDeg ?: 0f
                )

                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = {
                            mavlinkClient.connect(defaultEndpoint)
                            mavlinkClient.acquireControl(maxSpeedMps = speedLimit)
                        },
                        label = { Text("一键连接 ${defaultEndpoint.address}") }
                    )
                    AssistChip(
                        onClick = { },
                        label = { Text("RX ${connectionState.rxPacketCount}") }
                    )
                    AssistChip(
                        onClick = { },
                        label = { Text(vehicleState.lastAckText ?: "ACK --") }
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Joystick(
                        label = "Drive",
                        onMove = { x, y ->
                            if (!isEmergencyStop) {
                                mavlinkClient.sendVelocity(
                                    vx = -y * speedLimit,
                                    vy = 0f,
                                    wz = x * maxYawRate,
                                    speedLimit = speedLimit,
                                    driveMode = driveMode
                                )
                            }
                        }
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(
                            onClick = {
                                isEmergencyStop = !isEmergencyStop
                                mavlinkClient.emergencyStop(active = isEmergencyStop)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEmergencyStop) Color.Gray else Color.Red
                            ),
                            modifier = Modifier.size(70.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(if (isEmergencyStop) "RESET" else "STOP", color = Color.White)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SpeedGear.values().forEach { gear ->
                                AssistButton(
                                    text = gear.label,
                                    isSelected = speedGear == gear,
                                    onClick = {
                                        speedGear = gear
                                        val gearLimit = FourWisSafety.remoteSpeedLimitForGear(gear)
                                        mavlinkClient.acquireControl(maxSpeedMps = gearLimit)
                                        mavlinkClient.setDriveMode(driveMode, maxSpeedMps = gearLimit)
                                    }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            AssistButton(
                                text = "Normal",
                                isSelected = driveMode == DriveMode.NORMAL,
                                onClick = {
                                    driveMode = DriveMode.NORMAL
                                    mavlinkClient.setDriveMode(DriveMode.NORMAL, maxSpeedMps = speedLimit)
                                }
                            )
                            AssistButton(
                                text = "Pivot",
                                isSelected = driveMode == DriveMode.PIVOT,
                                onClick = {
                                    driveMode = DriveMode.PIVOT
                                    mavlinkClient.setDriveMode(DriveMode.PIVOT, maxSpeedMps = speedLimit)
                                }
                            )
                            AssistButton(
                                text = "Crab",
                                isSelected = driveMode == DriveMode.CRAB,
                                onClick = {
                                    driveMode = DriveMode.CRAB
                                    mavlinkClient.setDriveMode(DriveMode.CRAB, maxSpeedMps = speedLimit)
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            AssistButton(
                                text = "Mark",
                                isSelected = false,
                                onClick = { mavlinkClient.markPoint() }
                            )
                        }
                    }

                    Joystick(
                        label = "Lateral",
                        onMove = { x, _ ->
                            if (!isEmergencyStop) {
                                mavlinkClient.sendVelocity(
                                    vx = 0f,
                                    vy = x * speedLimit,
                                    wz = 0f,
                                    speedLimit = speedLimit,
                                    driveMode = DriveMode.CRAB
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryStrip(
    linkActive: Boolean,
    speedKmh: Float,
    throttlePct: Int,
    pitchDeg: Float,
    rollDeg: Float
) {
    Surface(
        color = Color.Black.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatusItem(label = "Output", value = "$throttlePct%", color = Color.White)
            StatusItem(label = "Speed", value = "${String.format("%.1f", speedKmh)} km/h", color = Color.White)
            StatusItem(label = "Att", value = "P:${pitchDeg.toInt()} R:${rollDeg.toInt()}", color = Color.White)
            StatusItem(
                label = "Link",
                value = if (linkActive) "MAVLink2" else "Offline",
                color = if (linkActive) Color.Green else Color.Red
            )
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
                        onDragCancel = {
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
                            onMove(offset.x / maxRadius, offset.y / maxRadius)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = Color.White.copy(alpha = 0.2f), radius = size.minDimension / 2f)
            }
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
        modifier = Modifier
            .padding(2.dp)
            .height(32.dp)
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
