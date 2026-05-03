package com.eflyuav.aifarm.planning

import com.eflyuav.aifarm.model.LatLng
import com.eflyuav.aifarm.model.WorkMode
import com.eflyuav.aifarm.planning.BaselineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PathPlannerTest {
    private val boundary = listOf(
        LatLng(31.230000, 121.470000),
        LatLng(31.230000, 121.470120),
        LatLng(31.230090, 121.470120),
        LatLng(31.230090, 121.470000)
    )

    @Test
    fun sowingUsesFourRowsAndTwoMeterWorkingWidth() {
        val path = PathPlanner.planBoustophedon(boundary, WorkMode.SOWING)

        assertEquals(0.5f, path.rowSpacingM)
        assertEquals(4, path.rowsPerPass)
        assertEquals(2.0f, path.workingWidthM)
        assertTrue(path.waypoints.size >= 2)
        assertEquals("LOWER", path.waypoints.first().action)
        assertEquals("RAISE", path.waypoints[1].action)
    }

    @Test
    fun interCultivationUsesThreeRowsAndOnePointFiveMeterWorkingWidth() {
        val path = PathPlanner.planBoustophedon(boundary, WorkMode.INTER_CULTIVATION)

        assertEquals(0.5f, path.rowSpacingM)
        assertEquals(3, path.rowsPerPass)
        assertEquals(1.5f, path.workingWidthM)
        assertTrue(path.waypoints.size >= 2)
    }

    @Test
    fun everyBaselineTypeProducesExecutableCoveragePlan() {
        BaselineType.values().forEach { baselineType ->
            val plan = PathPlanner.planCoverage(
                boundary = boundary,
                workMode = WorkMode.SOWING,
                baselineType = baselineType,
                autoTurn = true
            )

            assertEquals(baselineType, plan.baselineType)
            assertTrue("expected work paths for $baselineType", plan.workPaths.isNotEmpty())
            assertTrue("expected positive mileage for $baselineType", plan.stats.mileageM > 0.0)
            assertTrue("expected valid coverage for $baselineType", plan.stats.coverage in 0.0..1.0)
        }
    }

    @Test
    fun autoTurnSwitchControlsHeadlandConnectors() {
        val withTurns = PathPlanner.planCoverage(boundary, WorkMode.SOWING, BaselineType.AB_LINE, autoTurn = true)
        val withoutTurns = PathPlanner.planCoverage(boundary, WorkMode.SOWING, BaselineType.AB_LINE, autoTurn = false)

        assertTrue(withTurns.turnPaths.isNotEmpty())
        assertTrue(withoutTurns.turnPaths.isEmpty())
    }

    @Test
    fun autoWorkPlanExportsRowLengthAndPassCount() {
        val path = PathPlanner.planBoustophedon(boundary, WorkMode.SOWING)
        val plan = PathPlanner.autoWorkPlanFromWaypoints(path.waypoints)

        assertEquals(path.waypoints.size / 2, plan.passCount)
        assertTrue(plan.rowLengthM > 1.0f)
        assertEquals(path.waypoints.first().latitude, plan.startPoint!!.latitude, 0.0000001)
        assertEquals(path.waypoints.first().longitude, plan.startPoint!!.longitude, 0.0000001)
        assertEquals(90.0f, plan.rowHeadingDeg!!, 1.0f)
    }
}
