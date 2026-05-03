package com.eflyuav.aifarm.ui.planning

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.eflyuav.aifarm.mavlink.FourWisMavlinkClient
import com.eflyuav.aifarm.mavlink.FourWisSafety
import com.eflyuav.aifarm.mavlink.MavlinkEndpoint
import com.eflyuav.aifarm.model.HeadlandTurn
import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.SpeedGear
import com.eflyuav.aifarm.model.WorkMode
import com.eflyuav.aifarm.planning.BaselineType
import com.eflyuav.aifarm.planning.CoveragePlan
import com.eflyuav.aifarm.planning.PathPlanner
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateWorkLinesScreen(navController: NavHostController) {
    var baselineType by remember { mutableStateOf(BaselineType.AB_LINE) }
    var workMode by remember { mutableStateOf(WorkMode.SOWING) }
    var turnCoefficient by remember { mutableFloatStateOf(0.6f) }
    var cornerCount by remember { mutableFloatStateOf(4f) }
    var safetyBoundary by remember { mutableFloatStateOf(0.3f) }
    var autoTurn by remember { mutableStateOf(true) }
    var speedGear by remember { mutableStateOf(SpeedGear.MEDIUM) }
    var headlandTurn by remember { mutableStateOf(HeadlandTurn.PIVOT_180_THEN_SHIFT) }
    var implementType by remember { mutableStateOf("播种机") }
    var workDepth by remember { mutableStateOf("3.0") }
    var wheelBase by remember { mutableStateOf("1.50") }
    var trackWidth by remember { mutableStateOf("1.10") }
    var steeringMode by remember { mutableStateOf("四驱四转") }
    var previewing by remember { mutableStateOf(false) }
    var applyStatus by remember { mutableStateOf("待应用") }

    val defaults = PathPlanner.defaultsFor(workMode)
    var workingWidth by remember(workMode) { mutableFloatStateOf(defaults.workingWidthM) }
    val boundary = remember {
        listOf(
            LatLng(31.230000, 121.470000),
            LatLng(31.230010, 121.470150),
            LatLng(31.230105, 121.470135),
            LatLng(31.230090, 121.469990)
        )
    }
    val plan = PathPlanner.planCoverage(
        boundary = boundary,
        workMode = workMode,
        baselineType = baselineType,
        workingWidthM = workingWidth,
        safetyBoundaryM = safetyBoundary,
        turnCoefficient = turnCoefficient,
        cornerCount = cornerCount.toInt(),
        autoTurn = autoTurn
    )
    val client = remember { FourWisMavlinkClient() }
    val vehicleState by client.vehicleState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        client.connect(MavlinkEndpoint.DEFAULT)
    }
    DisposableEffect(Unit) {
        onDispose { client.close() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("生成作业线") },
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
                .fillMaxSize()
        ) {
            StatsBar(plan)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MapPreview(
                    boundary = boundary,
                    plan = plan,
                    previewing = previewing,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("基准线", style = MaterialTheme.typography.titleMedium)
                    WrapChips(BaselineType.values().map { it.label }, baselineType.label) { label ->
                        baselineType = BaselineType.values().first { it.label == label }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("作业模式", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = workMode == WorkMode.SOWING, onClick = { workMode = WorkMode.SOWING }, label = { Text("播种") })
                        FilterChip(selected = workMode == WorkMode.INTER_CULTIVATION, onClick = { workMode = WorkMode.INTER_CULTIVATION }, label = { Text("中耕") })
                        FilterChip(selected = false, onClick = { baselineType = BaselineType.A_PLUS }, label = { Text("对角耙地") })
                    }

                    SliderField("转弯系数", turnCoefficient, 0.1f..1.0f) { turnCoefficient = it }
                    SliderField("拐点数", cornerCount, 2f..10f) { cornerCount = it }
                    SliderField("安全边界(m)", safetyBoundary, 0f..2f) { safetyBoundary = it }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("规划自动掉头路径")
                        Switch(checked = autoTurn, onCheckedChange = { autoTurn = it })
                    }
                    Text("速度挡位", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeedGear.values().forEach { gear ->
                            FilterChip(
                                selected = speedGear == gear,
                                onClick = { speedGear = gear },
                                label = { Text("${gear.label} ${FourWisSafety.autoSpeedLimitForGear(gear)}m/s") }
                            )
                        }
                    }
                    Text("地头策略", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            HeadlandTurn.PIVOT_180_THEN_SHIFT,
                            HeadlandTurn.U_TURN,
                            HeadlandTurn.CRAB_SHIFT_ONLY
                        ).forEach { turn ->
                            FilterChip(
                                selected = headlandTurn == turn,
                                onClick = { headlandTurn = turn },
                                label = { Text(turn.displayName()) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("农具参数", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = implementType, onValueChange = { implementType = it }, label = { Text("农具类型") }, modifier = Modifier.fillMaxWidth())
                    SliderField("作业幅宽(m)", workingWidth, 0.5f..4.0f) { workingWidth = it }
                    OutlinedTextField(value = workDepth, onValueChange = { workDepth = it }, label = { Text("作业深度(cm)") }, modifier = Modifier.fillMaxWidth())

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("农机参数", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = wheelBase, onValueChange = { wheelBase = it }, label = { Text("轴距(m)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = trackWidth, onValueChange = { trackWidth = it }, label = { Text("轮距(m)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = steeringMode, onValueChange = { steeringMode = it }, label = { Text("转向方式") }, modifier = Modifier.fillMaxWidth())
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(onClick = { previewing = !previewing }, modifier = Modifier.weight(1f)) {
                    Text(if (previewing) "停止预览" else "预览路径")
                }
                Button(
                    onClick = {
                        FourWisSafety.autoWorkBlockReason(vehicleState)?.let { reason ->
                            applyStatus = reason
                            return@Button
                        }
                        val speed = FourWisSafety.clampAutoSpeedForGear(0.6f, speedGear)
                        val autoWorkPlan = PathPlanner.autoWorkPlanFromPaths(plan.workPaths.map { it.points })
                        FourWisSafety.autoWorkStartBlockReason(vehicleState, autoWorkPlan.startPoint)?.let { reason ->
                            applyStatus = reason
                            return@Button
                        }
                        client.configureAndStartAutoWork(
                            workMode = workMode,
                            taskNumericId = abs((baselineType.name + workMode.name).hashCode()) and 0xFFFF,
                            targetSpeedMps = speed,
                            rowSpacingM = plan.rowSpacingM,
                            rowsPerPass = plan.rowsPerPass,
                            workingWidthM = plan.workingWidthM,
                            rowLengthM = autoWorkPlan.rowLengthM,
                            passCount = autoWorkPlan.passCount,
                            implementDepthCm = workDepth.toFloatOrNull() ?: 3.0f,
                            headlandTurn = if (autoTurn) headlandTurn else HeadlandTurn.NONE,
                            rowHeadingDeg = autoWorkPlan.rowHeadingDeg
                        )
                        applyStatus = "已应用: ${baselineType.label} / ${plan.workPaths.size} 条作业线"
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("应用")
                }
                Text(applyStatus, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatsBar(plan: CoveragePlan) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        Text("周长 ${plan.stats.perimeterM.format(1)}m")
        Text("面积 ${(plan.stats.areaM2 / 666.7).format(2)}亩")
        Text("里程 ${plan.stats.mileageM.format(1)}m")
        Text("作业面积 ${(plan.stats.workedAreaM2 / 666.7).format(2)}亩")
        Text("覆盖率 ${(plan.stats.coverage * 100).format(2)}%")
    }
}

@Composable
private fun MapPreview(boundary: List<LatLng>, plan: CoveragePlan, previewing: Boolean, modifier: Modifier) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .background(Color(0xFF101820))
            .pointerInput(Unit) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    zoom = (zoom * zoomChange).coerceIn(0.6f, 5f)
                    pan += panChange
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val allPoints = boundary + plan.workPaths.flatMap { it.points } + plan.turnPaths.flatMap { it.points }
            if (allPoints.isEmpty()) return@Canvas
            val minLat = allPoints.minOf { it.latitude }
            val maxLat = allPoints.maxOf { it.latitude }
            val minLon = allPoints.minOf { it.longitude }
            val maxLon = allPoints.maxOf { it.longitude }
            val pad = 32f
            fun project(p: LatLng): Offset {
                val xNorm = ((p.longitude - minLon) / (maxLon - minLon).coerceAtLeast(0.0000001)).toFloat()
                val yNorm = ((p.latitude - minLat) / (maxLat - minLat).coerceAtLeast(0.0000001)).toFloat()
                val x = pad + xNorm * (size.width - pad * 2)
                val y = size.height - pad - yNorm * (size.height - pad * 2)
                val center = Offset(size.width / 2f, size.height / 2f)
                return center + (Offset(x, y) - center) * zoom + pan
            }

            val boundaryPath = Path()
            boundary.forEachIndexed { index, point ->
                val pos = project(point)
                if (index == 0) boundaryPath.moveTo(pos.x, pos.y) else boundaryPath.lineTo(pos.x, pos.y)
            }
            boundaryPath.close()
            drawPath(boundaryPath, color = Color(0xFF00D5E8), style = Stroke(width = 3f))

            plan.workPaths.forEach { workPath ->
                val color = if (workPath.isBaseline) Color(0xFFFFD54F) else Color(0xFF00D5E8)
                workPath.points.zipWithNext().forEach { (a, b) ->
                    drawLine(color, project(a), project(b), strokeWidth = if (workPath.isBaseline) 5f else 2f)
                }
            }
            plan.turnPaths.forEach { turnPath ->
                turnPath.points.zipWithNext().forEach { (a, b) ->
                    drawLine(Color(0xFF66FF99), project(a), project(b), strokeWidth = 2f)
                }
            }
            plan.workPaths.firstOrNull()?.points?.firstOrNull()?.let {
                drawCircle(Color(0xFFFF3B30), radius = 7f, center = project(it))
            }
            if (previewing) {
                val points = plan.workPaths.flatMap { it.points }
                if (points.isNotEmpty()) {
                    val index = ((System.currentTimeMillis() / 250) % points.size).toInt()
                    drawCircle(Color.White, radius = 6f, center = project(points[index]))
                }
            }
            drawRect(Color.White.copy(alpha = 0.08f), size = Size(size.width, size.height))
        }
    }
}

@Composable
private fun WrapChips(items: List<String>, selected: String, onSelected: (String) -> Unit) {
    Column {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    FilterChip(selected = item == selected, onClick = { onSelected(item) }, label = { Text(item) })
                }
            }
        }
    }
}

@Composable
private fun SliderField(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
    Text("$label ${value.format(2)}")
    Slider(value = value, onValueChange = onValueChange, valueRange = range)
}

private fun Double.format(digits: Int): String = "%.${digits}f".format(this)
private fun Float.format(digits: Int): String = "%.${digits}f".format(this)

private fun HeadlandTurn.displayName(): String = when (this) {
    HeadlandTurn.NONE -> "不自动接行"
    HeadlandTurn.PIVOT_180_THEN_SHIFT -> "原地180+横移"
    HeadlandTurn.U_TURN -> "连续U形/斜移"
    HeadlandTurn.CRAB_SHIFT_ONLY -> "仅横移"
}
