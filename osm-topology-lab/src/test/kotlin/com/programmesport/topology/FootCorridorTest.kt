package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.RouteNetworkRank
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FootCorridorTest {
    @Test fun provenUnprovenRestrictedAndMereProximity() {
        val proven = """{"elements":[
            {"type":"way","id":1,"nodes":[10,11],"geometry":[{"lat":44.0,"lon":6.0},{"lat":44.001,"lon":6.0}],"tags":{"highway":"residential"}},
            {"type":"way","id":2,"nodes":[10,12,11],"geometry":[{"lat":44.0,"lon":6.0},{"lat":44.0005,"lon":6.001},{"lat":44.001,"lon":6.0}],"tags":{"highway":"path","foot":"yes"}}
        ]}"""
        val yes = FootCorridor.probe(proven, 10, 11, setOf(1))
        assertEquals(FootCorridor.Link.PROVEN_FOOT_LINK, yes.link)
        assertEquals(listOf(2L), yes.witnessWayIds)
        assertTrue(yes.witnessLengthM!! > 100)
        val unproven = proven.replace(""""foot":"yes"""", """"surface":"dirt"""")
        assertEquals(FootCorridor.Link.UNPROVEN_FOOT_LINK, FootCorridor.probe(unproven, 10, 11, setOf(1)).link)
        val restricted = proven.replace(""""foot":"yes"""", """"foot":"private"""")
        assertEquals(FootCorridor.Link.RESTRICTED_FOOT_LINK, FootCorridor.probe(restricted, 10, 11, setOf(1)).link)
        // Géométrie proche, aucun nœud partagé : ce n'est pas un raccord.
        val beside = """{"elements":[
            {"type":"way","id":1,"nodes":[10,11],"geometry":[{"lat":44.0,"lon":6.0},{"lat":44.001,"lon":6.0}],"tags":{"highway":"residential"}},
            {"type":"way","id":2,"nodes":[20,21],"geometry":[{"lat":44.0,"lon":6.00005},{"lat":44.001,"lon":6.00005}],"tags":{"highway":"path","foot":"yes"}}
        ]}"""
        val near = FootCorridor.probe(beside, 10, 11, setOf(1))
        assertEquals(FootCorridor.Link.NO_OTHER_LINK, near.link)
        assertTrue(near.witnessWayIds.isEmpty())
    }

    @Test fun ceillacVillageHasNoFootLinkBesidesTheRoad() {
        val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
        val osm = File(root, "osm-topology-lab/src/test/resources/osm/ceillac-2026-10-11.json").readText()
        // Extrémités du corridor Route de Sainte-Anne dans l'emprise OSM, voies résidentielles collées au tracé IGN.
        val north = 2225837214L
        val south = 7726457440L
        val roads = setOf(234955711L, 237240697L, 316793524L)
        val probe = FootCorridor.probe(osm, north, south, roads)
        println("CEILLAC corridor ${probe.link} témoin ${probe.witnessWayIds} ${probe.noteFr}")
        assertEquals(FootCorridor.Link.NO_OTHER_LINK, probe.link)
        assertTrue(probe.witnessWayIds.isEmpty())
    }

    @Test fun guillestreTrailPreferenceWasANoOpAndTheNewRequestDiffers() {
        val dir = File(javaClass.getResource("/routing")!!.toURI())
        val easyUrl = File(dir, "ign-guillestre-montdauphin-aller-retour.json.url").readText().trim()
        val oldTrailUrl = File(dir, "ign-guillestre-montdauphin-aller-retour-trail.json.url").readText().trim()
        val guil = GeoPoint(44.660355, 6.651146)
        val mtd = GeoPoint(44.6676, 6.6265)
        val freshEasy = RouteMath.routeUrl(listOf(guil, mtd, guil), RunMode.EASY, TravelMode.RUN)
        assertEquals("la course facile ne change pas d'URL : le rejeu Guillestre reste valide", easyUrl, freshEasy)
        val freshTrail = RouteMath.routeUrl(listOf(guil, mtd, guil), RunMode.TRAIL, TravelMode.WALK)
        assertFalse(freshTrail == oldTrailUrl)
        val decoded = java.net.URLDecoder.decode(freshTrail, "UTF-8")
        assertFalse(decoded.contains("chemin_rural"))
        assertTrue(decoded, decoded.contains("\"key\":\"importance\"") && decoded.contains("\"value\":6"))
        assertFalse(decoded.contains("\"key\":\"nature\""))
        val easy = parse(File(dir, "ign-guillestre-montdauphin-aller-retour.json").readText(), RunMode.EASY)
        val oldTrail = parse(File(dir, "ign-guillestre-montdauphin-aller-retour-trail.json").readText(), RunMode.TRAIL)
        assertTrue(RouteNetworkRank.sameGeometry(easy, oldTrail))
        val ranked = RouteNetworkRank.rank(
            listOf(RouteNetworkRank.Named("sans préférence", easy), RouteNetworkRank.Named("ancien chemin rural", oldTrail)),
            TravelMode.WALK, RunMode.TRAIL)
        assertEquals(RouteNetworkRank.Case.IDENTICAL, ranked.case)
        assertEquals(RouteNetworkRank.Relevance.SENTIER_LEADING, ranked.relevance)
        assertTrue(ranked.sentierLeads)
        assertTrue(ranked.linesFr.any { it.contains("n'a pas produit une autre géométrie") })
        assertTrue(ranked.linesFr.any { it.contains("pas un sentier continu") })
        val s = RouteNetworkRank.shares(easy)
        assertEquals(2932.2, s.carriageM, 1.0)
        assertEquals(3693.4, s.sentierM, 1.0)
        assertEquals(1542.4, s.cheminM, 1.0)
        assertEquals(3693.4 + 1542.4, s.footM, 1.0)
        assertEquals(266.2, s.gravelM, 1.0)
        println("GUILLESTRE identiques ${s.distanceM} m, voirie ${s.carriageM} m, sentier ou chemin ${s.footM} m, empierrée ${s.gravelM} m, part ${s.footShare}")
        assertFalse(ranked.substitutes)
    }

    private fun parse(text: String, mode: RunMode): com.programmesport.RunningRoute {
        val root = Json.parseToJsonElement(text).jsonObject
        val coords = root["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        fun point(i: Int) = GeoPoint(coords[i].jsonArray[1].jsonPrimitive.double, coords[i].jsonArray[0].jsonPrimitive.double)
        val request = RouteRequest(point(0), mode = mode, travel = TravelMode.WALK, shape = RouteShape.OUT_AND_BACK,
            waypoints = listOf(RouteWaypoint("mtd", "Mont-Dauphin", GeoPoint(44.6676, 6.6265))))
        return RouteMath.parseRoute(text, request, 0)
    }
}
