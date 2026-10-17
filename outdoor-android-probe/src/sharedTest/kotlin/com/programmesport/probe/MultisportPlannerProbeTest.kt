package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.GeoPoint
import com.programmesport.multisport.ContractRouter
import com.programmesport.multisport.ElevationAdapter
import com.programmesport.multisport.GeometryOrigin
import com.programmesport.multisport.MapLibreData
import com.programmesport.multisport.Multisport
import com.programmesport.multisport.MultisportGpx
import com.programmesport.multisport.MultisportPlanner
import com.programmesport.multisport.ReplayTransport
import com.programmesport.multisport.SegmentRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Planificateur multisport sur le runtime Android (Robolectric) : mêmes réponses réelles rejouées qu'en JVM. */
@RunWith(AndroidJUnit4::class)
class MultisportPlannerProbeTest {
    private val names = listOf("brouter-lac-sainte-anne-guillestre", "ign-guillestre-montdauphin-aller-retour", "ign-guillestre-montdauphin-aller-retour-trail", "ign-alti-guillestre-montdauphin")
    private val rec = names.associate { n -> Env.asset("routing/$n.json.url").trim() to Env.asset("routing/$n.json") }
    private val lake = GeoPoint(44.61673, 6.813112); private val guil = GeoPoint(44.660355, 6.651146); private val mtd = GeoPoint(44.6676, 6.6265)

    @Test fun planification_relief_edition_export_sur_runtime_android() {
        var it = Multisport.template(Multisport.Format.SWIM_BIKE_RUN, "tri")
        it = Multisport.replaceGeometry(it, "s1", listOf(listOf(lake, GeoPoint(44.6172, 6.8136), GeoPoint(44.61685, 6.81295))), GeometryOrigin.MANUAL, "manuel")
        val req = mapOf("s2" to SegmentRequest(lake, guil), "s3" to SegmentRequest(guil, guil, listOf(mtd)))
        val replay = ReplayTransport(rec)
        val p = Env.measure("MultisportPlanner (3 réponses réelles rejouées)") { MultisportPlanner.plan(it, req, ContractRouter(replay), elevation = ElevationAdapter(replay)) }
        assertEquals(listOf(MultisportPlanner.State.KEPT_MANUAL, MultisportPlanner.State.ROUTED, MultisportPlanner.State.ROUTED), p.results.map { r -> r.state })
        assertTrue(p.report.segments[2].ascentM != null)
        val p2 = MultisportPlanner.plan(p.itinerary, req, ContractRouter(replay), p, ElevationAdapter(replay))
        assertEquals(0, p2.serviceCalls)
        val moved = Multisport.moveTransition(p2.itinerary, "t2", GeoPoint(44.661, 6.65))
        assertFalse(MultisportPlanner.publishable(p2, moved, req))
        val back = MultisportGpx.read(MultisportGpx.write(p2.itinerary).bytes, 0)
        assertEquals(3, back.itinerary.segments.size)
        assertTrue(MapLibreData.itinerary(p2.report, p2.itinerary).toString().contains("\"role\":\"segment\""))
    }
}
