package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.GeoPoint
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.outdoor.OutdoorFacade.Outcome
import com.programmesport.track.GpxSalvage
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Façade v2 sur runtime Android (Robolectric) : GPX tronqué récupéré, circuit à tours aligné, écarts expliqués. */
@RunWith(AndroidJUnit4::class)
class RobustTracksProbeTest {
    @Test fun recuperation_alignement_explication() {
        val trek = Env.run52(); val at = Instant.parse("2026-10-11T12:00:00Z")
        val gpx = RouteExport.export(trek, ExportOptions()).bytes; val cut = gpx.copyOf(gpx.size / 2)
        assertEquals(5, OutdoorFacade.CONTRACT_VERSION)
        val s = Env.measure("salvageGpx run52 tronqué") { (OutdoorFacade.salvageGpx(cut, at) as Outcome.Ok).value as GpxSalvage.Outcome.Salvaged }
        assertTrue(s.loss.truncatedAtLine != null)
        // Aller-retour run52 + run52 inversé : le retour est rattaché au retour.
        val ar = trek.copy(points = trek.points + trek.points.reversed(), segments = listOf(trek.points + trek.points.reversed()))
        val al = Env.measure("alignTrack aller-retour") { (OutdoorFacade.alignTrack(ar, ar.points) as Outcome.Ok).value }
        val half = al.plannedLengthM / 2
        assertTrue(al.alongM.drop(trek.points.size + 5).all { (it ?: 0.0) > half - 50 })
        val ex = (OutdoorFacade.explainDistance(trek, s.routes.flatMap { it.points }) as Outcome.Ok).value
        assertTrue(ex.observed2dM!! < ex.planned2dM)
        assertTrue(GeoPoint(0.0, 0.0).lat == 0.0)
    }
}
