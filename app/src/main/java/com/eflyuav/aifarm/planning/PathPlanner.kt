package com.eflyuav.aifarm.planning

import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.PathWaypoint
import com.eflyuav.aifarm.model.PlannedPath
import com.eflyuav.aifarm.model.WorkMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object PathPlanner {
    private const val EARTH_RADIUS_M = 6378137.0

    fun defaultsFor(workMode: WorkMode): WorkDefaults = when (workMode) {
        WorkMode.SOWING -> WorkDefaults(rowSpacingM = 0.5f, rowsPerPass = 4, workingWidthM = 2.0f)
        WorkMode.INTER_CULTIVATION -> WorkDefaults(rowSpacingM = 0.5f, rowsPerPass = 3, workingWidthM = 1.5f)
    }

    fun planBoustophedon(
        boundary: List<LatLng>,
        workMode: WorkMode,
        headingDeg: Double = 0.0
    ): PlannedPath {
        val defaults = defaultsFor(workMode)
        if (boundary.size < 2) {
            return PlannedPath(workMode, defaults.rowSpacingM, defaults.rowsPerPass, defaults.workingWidthM, emptyList())
        }

        val origin = boundary.first()
        val local = boundary.map { toLocalMeters(origin, it) }
        val minX = local.minOf { it.x }
        val maxX = local.maxOf { it.x }
        val minY = local.minOf { it.y }
        val maxY = local.maxOf { it.y }
        val passSpacing = max(defaults.workingWidthM.toDouble(), defaults.rowSpacingM.toDouble())
        val passCount = max(1, (((maxY - minY) / passSpacing).toInt() + 1))

        val waypoints = mutableListOf<PathWaypoint>()
        for (passIndex in 0 until passCount) {
            val y = minY + passIndex * passSpacing
            val start = LocalPoint(minX, y).rotate(headingDeg)
            val end = LocalPoint(maxX, y).rotate(headingDeg)
            val forward = passIndex % 2 == 0
            val first = if (forward) start else end
            val second = if (forward) end else start
            val rowIndex = passIndex * defaults.rowsPerPass

            waypoints += toWaypoint(origin, first, rowIndex, passIndex, "LOWER")
            waypoints += toWaypoint(origin, second, rowIndex, passIndex, "RAISE")
        }

        return PlannedPath(
            workMode = workMode,
            rowSpacingM = defaults.rowSpacingM,
            rowsPerPass = defaults.rowsPerPass,
            workingWidthM = defaults.workingWidthM,
            waypoints = waypoints
        )
    }

    fun planCoverage(
        boundary: List<LatLng>,
        workMode: WorkMode,
        baselineType: BaselineType,
        workingWidthM: Float = defaultsFor(workMode).workingWidthM,
        safetyBoundaryM: Float = 0.3f,
        turnCoefficient: Float = 0.6f,
        cornerCount: Int = 4,
        autoTurn: Boolean = true,
        headingDeg: Double = when (baselineType) {
            BaselineType.A_PLUS -> 25.0
            BaselineType.COMPOSITE_CURVE -> 12.0
            else -> 0.0
        }
    ): CoveragePlan {
        val defaults = defaultsFor(workMode)
        if (boundary.size < 2) {
            return CoveragePlan(workMode, baselineType, defaults.rowSpacingM, defaults.rowsPerPass, workingWidthM, emptyList(), emptyList(), CoverageStats())
        }

        val origin = boundary.first()
        val localBoundary = boundary.map { toLocalMeters(origin, it) }
        val areaM2 = polygonArea(localBoundary)
        val perimeterM = polygonPerimeter(localBoundary)
        val box = Bounds.from(localBoundary).inset(safetyBoundaryM.toDouble())
        val spacing = max(workingWidthM.toDouble(), defaults.rowSpacingM.toDouble())
        val paths = when (baselineType) {
            BaselineType.CONCENTRIC_CIRCLE -> planConcentric(origin, box, spacing)
            BaselineType.COMPOSITE_CURVE -> planComposite(origin, box, spacing, headingDeg, cornerCount)
            else -> planParallel(origin, box, spacing, headingDeg, baselineType == BaselineType.A_PLUS)
        }
        val turns = if (autoTurn) buildTurns(paths, turnCoefficient) else emptyList()
        val lineLength = paths.sumOf { pathLengthMeters(origin, it.points) }
        val turnLength = turns.sumOf { pathLengthMeters(origin, it.points) }
        val coveredArea = min(areaM2, lineLength * workingWidthM)
        val coverage = if (areaM2 > 0.0) (coveredArea / areaM2).coerceIn(0.0, 1.0) else 0.0

        return CoveragePlan(
            workMode = workMode,
            baselineType = baselineType,
            rowSpacingM = defaults.rowSpacingM,
            rowsPerPass = defaults.rowsPerPass,
            workingWidthM = workingWidthM,
            workPaths = paths,
            turnPaths = turns,
            stats = CoverageStats(
                perimeterM = perimeterM,
                areaM2 = areaM2,
                mileageM = lineLength + turnLength,
                workedAreaM2 = coveredArea,
                coverage = coverage
            )
        )
    }

    fun autoWorkPlanFromWaypoints(waypoints: List<PathWaypoint>): AutoWorkPlan {
        val rows = waypoints
            .chunked(2)
            .map { row -> row.map { LatLng(it.latitude, it.longitude) } }
            .filter { it.size >= 2 }
        return autoWorkPlanFromPaths(rows)
    }

    fun autoWorkPlanFromPaths(paths: List<List<LatLng>>): AutoWorkPlan {
        val executablePaths = paths.filter { it.size >= 2 }
        if (executablePaths.isEmpty()) {
            return AutoWorkPlan(rowLengthM = 10.0f, passCount = 1)
        }
        val averageLength = executablePaths
            .map { lengthMeters(it) }
            .average()
            .coerceAtLeast(1.0)
        return AutoWorkPlan(
            rowLengthM = averageLength.toFloat(),
            passCount = executablePaths.size,
            startPoint = executablePaths.first().first(),
            firstRowEndPoint = executablePaths.first().last(),
            rowHeadingDeg = bearingDegrees(executablePaths.first().first(), executablePaths.first().last()).toFloat()
        )
    }

    fun distanceMeters(from: LatLng, to: LatLng): Double =
        lengthMeters(listOf(from, to))

    fun bearingDegrees(from: LatLng, to: LatLng): Double {
        val local = toLocalMeters(from, to)
        val degrees = Math.toDegrees(atan2(local.x, local.y))
        return (degrees + 360.0) % 360.0
    }

    fun lengthMeters(points: List<LatLng>): Double {
        val origin = points.firstOrNull() ?: return 0.0
        return pathLengthMeters(origin, points)
    }

    private fun planParallel(
        origin: LatLng,
        box: Bounds,
        spacing: Double,
        headingDeg: Double,
        extend: Boolean
    ): List<PreviewPath> {
        val paths = mutableListOf<PreviewPath>()
        val lengthPad = if (extend) spacing * 2.0 else 0.0
        val passCount = max(1, ((box.height / spacing).toInt() + 1))
        for (index in 0 until passCount) {
            val y = box.minY + index * spacing
            val start = LocalPoint(box.minX - lengthPad, y).rotate(headingDeg)
            val end = LocalPoint(box.maxX + lengthPad, y).rotate(headingDeg)
            val points = if (index % 2 == 0) listOf(start, end) else listOf(end, start)
            paths += PreviewPath(points.map { toLatLng(origin, it) }, isBaseline = index == 0)
        }
        return paths
    }

    private fun planConcentric(origin: LatLng, box: Bounds, spacing: Double): List<PreviewPath> {
        val center = LocalPoint((box.minX + box.maxX) / 2.0, (box.minY + box.maxY) / 2.0)
        val maxRadius = min(box.width, box.height) / 2.0
        val paths = mutableListOf<PreviewPath>()
        var radius = maxRadius
        var index = 0
        while (radius > spacing * 0.75) {
            val points = (0..48).map { step ->
                val angle = step / 48.0 * 2.0 * PI
                toLatLng(origin, LocalPoint(center.x + cos(angle) * radius, center.y + sin(angle) * radius))
            }
            paths += PreviewPath(points, isBaseline = index == 0)
            radius -= spacing
            index++
        }
        return paths
    }

    private fun planComposite(
        origin: LatLng,
        box: Bounds,
        spacing: Double,
        headingDeg: Double,
        cornerCount: Int
    ): List<PreviewPath> {
        val paths = mutableListOf<PreviewPath>()
        val passCount = max(1, ((box.height / spacing).toInt() + 1))
        val segments = max(4, cornerCount * 2)
        for (index in 0 until passCount) {
            val y = box.minY + index * spacing
            val points = (0..segments).map { step ->
                val t = step / segments.toDouble()
                val x = box.minX + box.width * t
                val wave = sin(t * PI * 2.0) * spacing * 0.35
                LocalPoint(x, y + wave).rotate(headingDeg)
            }
            val ordered = if (index % 2 == 0) points else points.reversed()
            paths += PreviewPath(ordered.map { toLatLng(origin, it) }, isBaseline = index == 0)
        }
        return paths
    }

    private fun buildTurns(paths: List<PreviewPath>, turnCoefficient: Float): List<PreviewPath> {
        if (paths.size < 2) {
            return emptyList()
        }
        val smoothSteps = max(2, (turnCoefficient * 8).toInt())
        return paths.zipWithNext().mapNotNull { (current, next) ->
            val a = current.points.lastOrNull() ?: return@mapNotNull null
            val b = next.points.firstOrNull() ?: return@mapNotNull null
            val points = (0..smoothSteps).map { step ->
                val t = step / smoothSteps.toDouble()
                LatLng(
                    latitude = a.latitude + (b.latitude - a.latitude) * t,
                    longitude = a.longitude + (b.longitude - a.longitude) * t
                )
            }
            PreviewPath(points, isTurn = true)
        }
    }

    private fun toWaypoint(
        origin: LatLng,
        point: LocalPoint,
        rowIndex: Int,
        passIndex: Int,
        action: String
    ): PathWaypoint {
        val lat = origin.latitude + Math.toDegrees(point.y / EARTH_RADIUS_M)
        val lon = origin.longitude + Math.toDegrees(point.x / (EARTH_RADIUS_M * cos(Math.toRadians(origin.latitude))))
        return PathWaypoint(lat, lon, rowIndex, passIndex, action)
    }

    private fun toLatLng(origin: LatLng, point: LocalPoint): LatLng {
        val lat = origin.latitude + Math.toDegrees(point.y / EARTH_RADIUS_M)
        val lon = origin.longitude + Math.toDegrees(point.x / (EARTH_RADIUS_M * cos(Math.toRadians(origin.latitude))))
        return LatLng(lat, lon)
    }

    private fun toLocalMeters(origin: LatLng, point: LatLng): LocalPoint {
        val x = Math.toRadians(point.longitude - origin.longitude) * EARTH_RADIUS_M * cos(Math.toRadians(origin.latitude))
        val y = Math.toRadians(point.latitude - origin.latitude) * EARTH_RADIUS_M
        return LocalPoint(x, y)
    }

    private fun pathLengthMeters(origin: LatLng, points: List<LatLng>): Double {
        if (points.size < 2) {
            return 0.0
        }
        return points.zipWithNext().sumOf { (a, b) ->
            val la = toLocalMeters(origin, a)
            val lb = toLocalMeters(origin, b)
            hypot(lb.x - la.x, lb.y - la.y)
        }
    }

    private fun polygonArea(points: List<LocalPoint>): Double {
        if (points.size < 3) {
            return 0.0
        }
        val sum = points.indices.sumOf { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            a.x * b.y - b.x * a.y
        }
        return abs(sum) / 2.0
    }

    private fun polygonPerimeter(points: List<LocalPoint>): Double {
        if (points.size < 2) {
            return 0.0
        }
        return points.indices.sumOf { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            hypot(b.x - a.x, b.y - a.y)
        }
    }
}

enum class BaselineType(val label: String) {
    AB_LINE("AB线"),
    A_PLUS("A+线"),
    CONCENTRIC_CIRCLE("同心圆"),
    COMPOSITE_CURVE("组合曲线"),
    MULTI_POINT("多点规划")
}

data class PreviewPath(
    val points: List<LatLng>,
    val isBaseline: Boolean = false,
    val isTurn: Boolean = false
)

data class CoverageStats(
    val perimeterM: Double = 0.0,
    val areaM2: Double = 0.0,
    val mileageM: Double = 0.0,
    val workedAreaM2: Double = 0.0,
    val coverage: Double = 0.0
)

data class CoveragePlan(
    val workMode: WorkMode,
    val baselineType: BaselineType,
    val rowSpacingM: Float,
    val rowsPerPass: Int,
    val workingWidthM: Float,
    val workPaths: List<PreviewPath>,
    val turnPaths: List<PreviewPath>,
    val stats: CoverageStats
)

data class WorkDefaults(
    val rowSpacingM: Float,
    val rowsPerPass: Int,
    val workingWidthM: Float
)

data class AutoWorkPlan(
    val rowLengthM: Float,
    val passCount: Int,
    val startPoint: LatLng? = null,
    val firstRowEndPoint: LatLng? = null,
    val rowHeadingDeg: Float? = null
)

private data class LocalPoint(val x: Double, val y: Double) {
    fun rotate(deg: Double): LocalPoint {
        if (deg == 0.0) {
            return this
        }
        val rad = Math.toRadians(deg)
        val c = kotlin.math.cos(rad)
        val s = kotlin.math.sin(rad)
        return LocalPoint(x * c - y * s, x * s + y * c)
    }
}

private data class Bounds(
    val minX: Double,
    val maxX: Double,
    val minY: Double,
    val maxY: Double
) {
    val width: Double get() = max(0.0, maxX - minX)
    val height: Double get() = max(0.0, maxY - minY)

    fun inset(distance: Double): Bounds {
        if (width <= distance * 2.0 || height <= distance * 2.0) {
            return this
        }
        return Bounds(minX + distance, maxX - distance, minY + distance, maxY - distance)
    }

    companion object {
        fun from(points: List<LocalPoint>): Bounds = Bounds(
            minX = points.minOf { it.x },
            maxX = points.maxOf { it.x },
            minY = points.minOf { it.y },
            maxY = points.maxOf { it.y }
        )
    }
}
