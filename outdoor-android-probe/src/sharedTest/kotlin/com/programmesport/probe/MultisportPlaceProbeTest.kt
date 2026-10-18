package com.programmesport.probe

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.GeoPoint
import com.programmesport.multisport.Discipline
import com.programmesport.multisport.GeometryOrigin
import com.programmesport.multisport.Multisport
import com.programmesport.multisport.MultisportGpx
import com.programmesport.place.PlaceSearch
import com.programmesport.place.PlacementFlow
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Multisport et recherche de lieux sur le banc Android (Robolectric ; instrumentation compilée → Work). */
@RunWith(AndroidJUnit4::class)
class MultisportPlaceProbeTest {
    @Test fun multisport_GPX_par_fichiers_Android() {
        val run = Env.run52().segments
        var it = Multisport.custom(listOf(Discipline.RUN, Discipline.SWIM_OPEN_WATER, Discipline.WALK), name = "Course · nage · marche — Ceillac")
        it = Multisport.replaceGeometry(it, "s1", run, GeometryOrigin.ROUTED, "IGN")
        val lake = run.last().last()
        it = Multisport.replaceGeometry(it, "s2", listOf(listOf(lake, GeoPoint(lake.lat + 0.001, lake.lon), GeoPoint(lake.lat + 0.001, lake.lon + 0.001))), GeometryOrigin.MANUAL, "tracé à la main")
        it = Multisport.moveTransition(it, "t1", lake)
        val w = Env.measure("multisport analyse + export GPX") { MultisportGpx.write(it) }
        val f = File(Env.targetContext.cacheDir, "multisport.gpx").apply { writeBytes(w.bytes) }
        val o = AndroidGpxFiles.read(Env.targetContext.contentResolver, Uri.fromFile(f), 0) as AndroidGpxFiles.Outcome.Imported
        val back = MultisportGpx.read(o.bytes, 0)
        assertEquals(listOf("s3"), w.omittedSegments)
        assertEquals(listOf(Discipline.RUN, Discipline.SWIM_OPEN_WATER, Discipline.WALK), back.itinerary.segments.map { s -> s.discipline })
        assertTrue(back.itinerary.segments[2].geometry.isEmpty())
        val r = Multisport.analyse(back.itinerary)
        assertTrue(r.findings.any { x -> x.kind == Multisport.Kind.NO_WATER_SAFETY_GUARANTEE })
        assertNotNull(back.itinerary.transitions[0].location)
        assertNull(back.itinerary.transitions[1].location)
    }

    @Test fun recherche_de_lieux_et_placement() {
        val g = Env.measure("PlaceSearch Paris (réponse IGN réelle)") { PlaceSearch.group("Paris", PlaceSearch.fromIgnSearch(Env.asset("geocoding/search-paris.json"))) }
        assertEquals(PlaceSearch.Category.COMMUNE, g.first().representative.category)
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Paris", g)).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(g.first().id)).state
        assertNotNull(PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).refusalFr)
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Place(GeoPoint(48.8530, 2.3499))).state
        assertEquals(PlacementFlow.Basis.USER_PLACED, PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).state.confirmed!!.basis)
    }
}
