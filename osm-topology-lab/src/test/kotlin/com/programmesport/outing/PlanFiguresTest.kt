package com.programmesport.outing

import com.programmesport.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanFiguresTest {
    @Test fun partialAscentIsNotTheRouteTotal() {
        val path = listOf(GeoPoint(45.0, 6.0, 1000.0), GeoPoint(45.01, 6.0, 1100.0), GeoPoint(45.02, 6.0, null))
        val plan = CoursePlan("p", "ar", OutdoorKind.HIKE, listOf(Stage("a", StageRole.OUT_AND_BACK, path, 1)))
        val ascent = PlanFigures.ascent(plan)
        assertEquals(PlanFigures.Kind.UNCERTAIN, ascent.kind)
        assertEquals(100.0, ascent.value!!, 0.01)
        assertEquals(PlanFigures.Kind.MEASURED, PlanFigures.distance(plan).kind)
    }

    @Test fun absentPathAndAbsentElevationStayUncalculated() {
        val empty = CoursePlan("p", "vide", OutdoorKind.WALK, listOf(Stage("a", StageRole.LINK, listOf(GeoPoint(48.0, 2.0)), 1)))
        assertEquals(PlanFigures.Kind.NOT_CALCULABLE, PlanFigures.distance(empty).kind)
        assertNull(PlanFigures.distance(empty).value)
        val flat = CoursePlan("q", "sec", OutdoorKind.WALK, listOf(Stage("a", StageRole.LINK,
            listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.0)), 1)))
        assertEquals(PlanFigures.Kind.NOT_CALCULABLE, PlanFigures.ascent(flat).kind)
    }

    @Test fun completeElevationsAreAnEstimateNotAGrade() {
        val path = listOf(GeoPoint(45.0, 6.0, 1000.0), GeoPoint(45.01, 6.0, 1100.0))
        val plan = CoursePlan("p", "ok", OutdoorKind.HIKE, listOf(Stage("a", StageRole.LINK, path, 1)))
        val ascent = PlanFigures.ascent(plan)
        assertEquals(PlanFigures.Kind.JUSTIFIED_ESTIMATE, ascent.kind)
        assertEquals(100.0, ascent.value!!, 0.01)
    }
}
