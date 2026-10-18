package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteVariantSearch
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.TravelMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Réponses IGN Géoplateforme déjà enregistrées le 12/10/2026, Licence Ouverte 2.0.
 * Aucun corps n'est synthétique dans cette classe. Le fichier importance 6 de Guillestre → Mont-Dauphin
 * n'a pas été recopié : le corps du 12/10/2026 est celui de l'aller-retour sans contrainte.
 */
class RecordedVariantSearchTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private val dir = File(root, "osm-topology-lab/src/test/resources/routing")

    @Test fun guillestreCeillacRanksTheRecordedImportanceGeometryWithoutDrawingOne() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        val request = pointToPoint(origin, dest)
        val plan = OutdoorUse.variantPlan(request, listOf(origin, dest))
        assertEquals(recorded("ign-guillestre-ceillac-shortest-2026-10-12.json.url"), plan.probes[0].url)
        assertEquals(recorded("ign-guillestre-ceillac-importance6-2026-10-12.json.url"), plan.probes[1].url)
        val outcome = OutdoorUse.variantRead(
            request,
            plan,
            listOf(
                reply(plan, 0, recorded("ign-guillestre-ceillac-shortest-2026-10-12.json")),
                reply(plan, 1, recorded("ign-guillestre-ceillac-importance6-2026-10-12.json")),
            ),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        assertEquals(RouteVariantSearch.Verdict.RANKED, outcome.verdict)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, outcome.rank!!.case)
        assertEquals(listOf("importance 6", "demande ordinaire"), outcome.order)
        val shown = checkNotNull(outcome.display)
        assertTrue(outcome.mountainTrailTitleAllowed)
        assertTrue(shown.reading.sentierLeads)
        assertEquals(7027.0, shown.reading.shares.sentierM, 1.0)
        assertEquals(2844.3, shown.reading.shares.carriageM, 1.0)
        assertTrue(shown.route.points.size > 100)
        assertFalse(shown.route.points == listOf(origin, dest))
        assertNull(shown.route.ascentM)
        assertTrue(shown.route.notes.any { it.contains("ne porte pas d'altitude") })
        assertTrue(shown.route.notes.any { it.contains("dénivelé reste inconnu") || it.contains("Durée indicative non calculée") })
        val ordinary = outcome.kept.first { it.probe == RouteVariantSearch.Kind.ORDINARY }
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, ordinary.reading.relevance)
        assertFalse(ordinary.reading.sentierLeads)
        assertFalse(ordinary.route.notes.any { it.contains("Préférence demandée") })
        assertTrue(outcome.linesFr.any { it.contains("pas un sentier continu") })
        assertFalse(outcome.substitutes)
        assertFalse(RouteNetworkRank.sameGeometry(ordinary.route, shown.route))
    }

    @Test fun ceillacOneWayAndTheGuillestreLoopUseTheRecordedBodiesOnly() {
        val origin = GeoPoint(44.670282, 6.774186)
        val dest = GeoPoint(44.61673, 6.813112)
        val request = pointToPoint(origin, dest, RunMode.TRAIL)
        val plan = OutdoorUse.variantPlan(request, listOf(origin, dest))
        val short = File(root, "engine-core/src/test/resources/ign-ceillac-oneway-public.json").readText()
        val preferred = recorded("ign-ceillac-oneway-importance6-2026-10-12.json")
        val outcome = OutdoorUse.variantRead(
            request,
            plan,
            listOf(reply(plan, 0, short), reply(plan, 1, preferred)),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, outcome.rank!!.case)
        val shown = checkNotNull(outcome.display)
        assertTrue(outcome.mountainTrailTitleAllowed)
        assertEquals(1146.6, shown.reading.shares.carriageM, 1.0)
        assertTrue(shown.reading.shares.sentierM > shown.reading.shares.cheminM)

        val guil = GeoPoint(44.660355, 6.651146)
        val mtd = GeoPoint(44.6676, 6.6265)
        val loopRequest = RouteRequest(
            guil,
            mode = RunMode.TRAIL,
            travel = TravelMode.WALK,
            shape = RouteShape.OUT_AND_BACK,
            waypoints = listOf(RouteWaypoint("mtd", "Mont-Dauphin", mtd)),
        )
        val loopPlan = OutdoorUse.variantPlan(loopRequest, listOf(guil, mtd, guil))
        assertEquals(recorded("ign-guillestre-montdauphin-importance6-2026-10-12.url"), loopPlan.probes[1].url)
        val loopBody = recorded("ign-guillestre-montdauphin-aller-retour.json")
        assertTrue(loopBody.contains("8434.3"))
        val identical = OutdoorUse.variantRead(
            loopRequest,
            loopPlan,
            listOf(reply(loopPlan, 0, loopBody), reply(loopPlan, 1, loopBody)),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        assertEquals(RouteVariantSearch.Verdict.IDENTICAL, identical.verdict)
        assertEquals(RouteNetworkRank.Case.IDENTICAL, identical.rank!!.case)
        assertEquals(1, identical.order.size)
        assertEquals(2, identical.kept.size)
        assertTrue(identical.mountainTrailTitleAllowed)
        val loopShown = checkNotNull(identical.display)
        assertEquals(3693.4, loopShown.reading.shares.sentierM, 1.0)
        assertEquals(2932.2, loopShown.reading.shares.carriageM, 1.0)
        assertTrue(identical.linesFr.any { it.contains("pas un sentier continu") })
        assertTrue(identical.linesFr.any { it.contains("même tracé") || it.contains("n'a pas créé") || it.contains("n'a pas produit") })

        val onlyRoad = OutdoorUse.variantRead(
            request,
            plan,
            listOf(reply(plan, 0, short), RouteVariantSearch.Raw(plan.probes[1].kind, 404, "No path found", 80)),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        assertEquals(RouteVariantSearch.Verdict.SINGLE, onlyRoad.verdict)
        val roadShown = checkNotNull(onlyRoad.display)
        assertFalse(onlyRoad.mountainTrailTitleAllowed)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, roadShown.reading.relevance)
    }

    private fun pointToPoint(origin: GeoPoint, dest: GeoPoint, mode: RunMode = RunMode.TRAIL) = RouteRequest(
        origin,
        mode = mode,
        travel = TravelMode.WALK,
        shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("b", "arrivée", dest)),
    )

    private fun recorded(name: String) = File(dir, name).readText().trim()

    private fun reply(plan: RouteVariantSearch.Plan, index: Int, body: String) =
        RouteVariantSearch.Raw(plan.probes[index].kind, 200, body, 100)
}
