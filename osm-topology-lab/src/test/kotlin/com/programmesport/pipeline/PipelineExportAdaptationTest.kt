package com.programmesport.pipeline

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.relief.ElevationQuality.Source
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Itinéraire calculé de 25 000 points (au-delà de la limite de relecture) : export allégé proposé et mesuré, jamais substitué. */
class PipelineExportAdaptationTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private fun route(n: Int): RunningRoute {
        val pts = List(n) { i -> GeoPoint(44.0 + i * 0.000015, 5.0 + i * 0.00005, 500 + 150 * Math.sin(i / 700.0)) }
        return RunningRoute("r", "Vélo dense", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, travel = TravelMode.BIKE)
    }

    @Test fun `25 000 points - releture brute refusee, version allegee proposee et relisible`() {
        val r = route(25_000)
        val rep = OutdoorPipeline.report(r, emptySet(), OutdoorPipeline.Input(ByteArray(0), at, Source.DEM_SRTM))
        assertTrue(!rep.exportRoundTripStable)
        val a = assertNotNull(rep.exportAdaptation).let { rep.exportAdaptation!! }
        println("PIPE allègement ${a.pointsBefore} → ${a.pointsAfter}, écart ${a.maxDeviationM} m, relisible ${a.rereadable}, D+ ${a.ascentBeforeM} → ${a.ascentAfterM}")
        assertEquals("D+ préservé à 3 % près (écart vertical inclus)", a.ascentBeforeM!!, a.ascentAfterM!!, a.ascentBeforeM!! * 0.03)
        assertTrue(a.rereadable && a.pointsAfter <= 20_000 && a.maxDeviationM < 5)
        assertTrue(rep.noticesFr.any { it.startsWith("Export proposé en version allégée") })
        assertEquals("rapport sur le tracé ORIGINAL", 25_000, r.points.size)
        assertTrue(runCatching { GpxImport.parse(com.programmesport.export.RouteExport.export(r).bytes, 0) }.isFailure)
    }

    @Test fun `tracé sous la limite - aucune adaptation`() {
        assertNull(OutdoorPipeline.report(route(2_000), emptySet(), OutdoorPipeline.Input(ByteArray(0), at, Source.DEM_SRTM)).exportAdaptation)
    }
}
