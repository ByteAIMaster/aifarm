package com.eflyuav.aifarm.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.amap.api.maps.AMap
import com.amap.api.maps.MapView
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.PolygonOptions
import com.amap.api.maps.model.PolylineOptions
import com.eflyuav.aifarm.ui.navigation.Screen
import com.amap.api.maps.utils.SpatialRelationUtil
import com.amap.api.maps.AMapUtils

enum class HomeMode { VIEW, DRAW_MANUAL, MEASURE, CREATE_LINE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavHostController) {
    val context = LocalContext.current
    val mapView = remember { MapView(context) }
    val aMap = remember { mutableStateOf<AMap?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var currentMode by remember { mutableStateOf(HomeMode.VIEW) }
    val drawnPoints = remember { mutableStateListOf<LatLng>() }
    var measuredValue by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    if (aMap.value == null) {
                        aMap.value = mapView.map
                        setupMap(aMap.value!!, { point ->
                            if (currentMode != HomeMode.VIEW) {
                                drawnPoints.add(point)
                                updateMapGraphics(aMap.value!!, drawnPoints, currentMode) { value ->
                                    measuredValue = value
                                }
                            }
                        })
                    }
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(when(currentMode) {
                        HomeMode.VIEW -> "智慧农机"
                        HomeMode.DRAW_MANUAL -> "绘制地块"
                        HomeMode.MEASURE -> "测量距离"
                        HomeMode.CREATE_LINE -> "采集基准线 (AB点)"
                    })
                },
                actions = {
                    if (currentMode == HomeMode.VIEW) {
                        IconButton(onClick = { /* TODO: 搜索 */ }) {
                            Icon(Icons.Default.Search, contentDescription = "搜索")
                        }
                    } else {
                        TextButton(onClick = {
                            currentMode = HomeMode.VIEW
                            drawnPoints.clear()
                            measuredValue = ""
                            aMap.value?.clear()
                        }) {
                            Text("取消", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            // AMap Integration
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize()
            )

            // Measurement Result Overlay
            if (measuredValue.isNotEmpty()) {
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        measuredValue,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Floating Tools
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { 
                        currentMode = if (currentMode == HomeMode.MEASURE) HomeMode.VIEW else HomeMode.MEASURE 
                        drawnPoints.clear()
                        aMap.value?.clear()
                        measuredValue = ""
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                    containerColor = if (currentMode == HomeMode.MEASURE) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(Icons.Default.Straighten, contentDescription = "测量")
                }
                SmallFloatingActionButton(
                    onClick = { /* TODO: 地图切换 */ }
                ) {
                    Icon(Icons.Default.Language, contentDescription = "图层")
                }
            }

            // Bottom Actions
            if (currentMode == HomeMode.VIEW) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Button(onClick = { 
                        currentMode = HomeMode.DRAW_MANUAL 
                        drawnPoints.clear()
                        aMap.value?.clear()
                    }) {
                        Icon(Icons.Default.AddLocation, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("绘制地块")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { navController.navigate(Screen.RemoteControl.createRoute("machine_001")) }) {
                        Icon(Icons.Default.SettingsRemote, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("进入遥控")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { 
                        currentMode = HomeMode.CREATE_LINE 
                        drawnPoints.clear()
                        aMap.value?.clear()
                    }) {
                        Icon(Icons.Default.Timeline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("采集基准线")
                    }
                }
            } else {
                // Drawing/Measuring Action Buttons
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { 
                            if (drawnPoints.isNotEmpty()) {
                                drawnPoints.removeAt(drawnPoints.size - 1)
                                updateMapGraphics(aMap.value!!, drawnPoints, currentMode) { measuredValue = it }
                            }
                        },
                        enabled = drawnPoints.isNotEmpty()
                    ) {
                        Text("撤销")
                    }
                    Button(
                        onClick = { 
                            // TODO: Save Field logic (3.1.4)
                            currentMode = HomeMode.VIEW 
                            drawnPoints.clear()
                            measuredValue = ""
                            aMap.value?.clear()
                        },
                        enabled = drawnPoints.size >= (when(currentMode) {
                            HomeMode.DRAW_MANUAL -> 3
                            HomeMode.CREATE_LINE -> 2
                            else -> 2
                        })
                    ) {
                        Text(when(currentMode) {
                            HomeMode.DRAW_MANUAL -> "保存地块"
                            HomeMode.CREATE_LINE -> "生成基准线"
                            else -> "完成"
                        })
                    }
                }
            }
        }
    }
}

private fun setupMap(aMap: AMap, onMapClick: (LatLng) -> Unit) {
    aMap.uiSettings.isRotateGesturesEnabled = false
    aMap.uiSettings.isTiltGesturesEnabled = false
    aMap.setOnMapClickListener { point ->
        onMapClick(point)
    }
}

private fun updateMapGraphics(
    aMap: AMap, 
    points: List<LatLng>, 
    mode: HomeMode,
    onResultUpdate: (String) -> Unit
) {
    aMap.clear()
    if (points.isEmpty()) return

    // Draw markers for all points
    points.forEach { point ->
        aMap.addMarker(MarkerOptions().position(point).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)))
    }

    when (mode) {
        HomeMode.DRAW_MANUAL -> {
            if (points.size >= 2) {
                val polygonOptions = PolygonOptions()
                    .addAll(points)
                    .fillColor(android.graphics.Color.argb(100, 0, 255, 0))
                    .strokeColor(android.graphics.Color.GREEN)
                    .strokeWidth(5f)
                aMap.addPolygon(polygonOptions)
                
                // Calculate area (Rough estimate for UI)
                // In a real app, use a proper geometry library
                val area = calculateArea(points)
                onResultUpdate("预估面积: ${String.format("%.2f", area)} 亩")
            }
        }
        HomeMode.MEASURE -> {
            if (points.size >= 2) {
                val polylineOptions = PolylineOptions()
                    .addAll(points)
                    .color(android.graphics.Color.RED)
                    .width(10f)
                aMap.addPolyline(polylineOptions)
                
                var totalDistance = 0f
                for (i in 0 until points.size - 1) {
                    totalDistance += AMapUtils.calculateLineDistance(points[i], points[i+1])
                }
                onResultUpdate("总距离: ${String.format("%.1f", totalDistance)} 米")
            }
        }
        HomeMode.CREATE_LINE -> {
            if (points.isNotEmpty()) {
                points.forEachIndexed { index, point ->
                    val label = if (index == 0) "A" else "B"
                    aMap.addMarker(MarkerOptions().position(point).title(label))
                }
            }
            if (points.size >= 2) {
                val lineOptions = PolylineOptions()
                    .add(points[0], points[1])
                    .color(android.graphics.Color.BLUE)
                    .setDottedLine(true)
                    .width(8f)
                aMap.addPolyline(lineOptions)
                onResultUpdate("已选取 AB 点，点击生成基准线")
            } else if (points.size == 1) {
                onResultUpdate("请选取 B 点")
            } else {
                onResultUpdate("请在地图上选取 A 点")
            }
        }
        HomeMode.VIEW -> {}
    }
}

private fun calculateArea(points: List<LatLng>): Double {
    // This is a placeholder. AMap provides area calculation utilities in some versions 
    // or you can implement the Shoelace formula or use AMapUtils if available.
    // For now returning a dummy value based on number of points.
    return points.size * 0.5
}
