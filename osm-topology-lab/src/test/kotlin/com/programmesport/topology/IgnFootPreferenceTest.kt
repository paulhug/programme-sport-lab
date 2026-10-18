package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.TravelMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Réponses IGN Géoplateforme `bdtopo-pgr`, profil piéton, Licence Ouverte 2.0, lues le 12/10/2026.
 * Le plus court sans contrainte est comparé à `prefer importance=6`. Aucune géométrie n'est fabriquée.
 */
class IgnFootPreferenceTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private val dir = File(root, "osm-topology-lab/src/test/resources/routing")

    private fun parse(name: String, origin: GeoPoint, dest: GeoPoint, mode: RunMode) =
        RouteMath.parseRoute(
            File(dir, name).readText(),
            RouteRequest(origin, mode = mode, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("b", "Arrivée", dest))),
            0,
        )

    @Test fun ceillacImportance6LeavesTheCarriagewayWithoutLeavingTheValley() {
        val origin = GeoPoint(44.670282, 6.774186)
        val dest = GeoPoint(44.61673, 6.813112)
        val shortName = "ign-ceillac-oneway-public.json"
        val prefName = "ign-ceillac-oneway-importance6-2026-10-12.json"
        val shortFile = File(root, "engine-core/src/test/resources/$shortName")
        val short = RouteMath.parseRoute(shortFile.readText(), RouteRequest(origin, mode = RunMode.EASY, travel = TravelMode.RUN, shape = RouteShape.POINT_TO_POINT, waypoints = listOf(RouteWaypoint("b", "Arrivée", dest))), 0)
        val pref = parse(prefName, origin, dest, RunMode.TRAIL)
        val url = RouteMath.routeUrl(listOf(origin, dest), RunMode.TRAIL, TravelMode.WALK)
        assertEquals(File(dir, "$prefName.url").readText().trim(), url)
        assertFalse(RouteNetworkRank.sameGeometry(short, pref))
        val a = RouteNetworkRank.shares(short)
        val b = RouteNetworkRank.shares(pref)
        assertEquals(7406.4, a.distanceM, 0.1)
        assertEquals(7607.5, b.distanceM, 0.1)
        assertEquals(2817.8, a.carriageM, 1.0)
        assertEquals(1146.6, b.carriageM, 1.0)
        assertTrue(b.footM > a.footM + 1500)
        assertTrue(b.sentierM > a.sentierM)
        assertTrue(b.sentierM > b.cheminM)
        assertTrue(b.sentierM > b.carriageM)
        assertEquals(0.0, b.restrictedM, 0.0)
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("plus court", short), RouteNetworkRank.Named("importance 6", pref)),
            TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("importance 6", ranked.order.first())
        assertTrue(ranked.sentierLeads)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, ranked.relevance)
        assertFalse(ranked.substitutes)
        println("CEILLAC court ${a.distanceM} m voirie ${a.carriageM} sentier+chemin ${a.footM} ; importance 6 ${b.distanceM} m voirie ${b.carriageM} sentier+chemin ${b.footM}")
    }

    @Test fun guillestreToCeillacGainsTrailForAShortDetour() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        val short = parse("ign-guillestre-ceillac-shortest-2026-10-12.json", origin, dest, RunMode.EASY)
        val pref = parse("ign-guillestre-ceillac-importance6-2026-10-12.json", origin, dest, RunMode.TRAIL)
        assertEquals(File(dir, "ign-guillestre-ceillac-shortest-2026-10-12.json.url").readText().trim(), RouteMath.routeUrl(listOf(origin, dest), RunMode.EASY, TravelMode.RUN))
        assertEquals(File(dir, "ign-guillestre-ceillac-importance6-2026-10-12.json.url").readText().trim(), RouteMath.routeUrl(listOf(origin, dest), RunMode.TRAIL, TravelMode.WALK))
        val a = RouteNetworkRank.shares(short)
        val b = RouteNetworkRank.shares(pref)
        assertEquals(12558.1, a.distanceM, 0.1)
        assertEquals(12976.8, b.distanceM, 0.1)
        assertEquals(185.4, a.sentierM, 1.0)
        assertEquals(281.6, a.cheminM, 1.0)
        assertTrue(a.carriageM > 11000)
        assertEquals(7027.0, b.sentierM, 1.0)
        assertEquals(1836.5, b.cheminM, 1.0)
        assertEquals(2844.3, b.carriageM, 1.0)
        assertTrue(b.footM > 8000)
        assertEquals(0.0, b.restrictedM, 0.0)
        val shortRead = RouteNetworkRank.read(short, TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, shortRead.relevance)
        assertFalse(shortRead.sentierLeads)
        assertTrue(shortRead.linesFr.any { it.contains("route carrossable") })
        val prefRead = RouteNetworkRank.read(pref, TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, prefRead.relevance)
        assertTrue(prefRead.sentierLeads)
        assertTrue(prefRead.linesFr.any { it.contains("pas un sentier continu") })
        assertTrue(prefRead.linesFr.any { it.contains("importance 6") })
        assertTrue(prefRead.linesFr.any { it.contains("Difficulté technique non vérifiée") })
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("plus court", short), RouteNetworkRank.Named("importance 6", pref)),
            TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("importance 6", ranked.order.first())
        assertTrue(ranked.sentierLeads)
        assertFalse(ranked.substitutes)
        println("GUILLESTRE-CEILLAC court ${a.distanceM} voirie ${a.carriageM} sentier+chemin ${a.footM} ; importance 6 ${b.distanceM} voirie ${b.carriageM} sentier+chemin ${b.footM}")
    }

    @Test fun guillestreLoopHasNoOtherGeometryUnderTheSupportedPreference() {
        val guil = GeoPoint(44.660355, 6.651146)
        val mtd = GeoPoint(44.6676, 6.6265)
        val trailUrl = RouteMath.routeUrl(listOf(guil, mtd, guil), RunMode.TRAIL, TravelMode.WALK)
        assertEquals(File(dir, "ign-guillestre-montdauphin-importance6-2026-10-12.url").readText().trim(), trailUrl)
        val recorded = File(dir, "ign-guillestre-montdauphin-aller-retour.json").readText()
        assertTrue(recorded.contains("8434.3"))
        // Le corps importance 6 du 12/10/2026 a le même condensé de coordonnées que ce fichier : 7997c3d4efc6.
        // Il n'est pas recopié. Interdire route_à_1_chaussée sur ce couple de points renvoie « No path found ».
        assertFalse(trailUrl.contains("route_a_1_chaussee"))
    }
}
