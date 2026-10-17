package com.programmesport.corpus

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.OutingFigures
import com.programmesport.RouteDuration
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Autres réponses déjà enregistrées. Aucun point ajouté, aucun appel réseau.
 * La durée du service et un D+ filtré ne deviennent pas une mesure.
 */
class RecordedOtherDataTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private fun file(p: String) = File(root, p)
    private val json = Json { ignoreUnknownKeys = true }

    private fun line(name: String, route: RunningRoute) {
        val f = OutingFigures.assess(route)
        println(
            "OTHER $name ${"%.0f".format(route.distanceM)} m D+ ${route.ascentM?.let { "%.0f".format(it) } ?: "—"} " +
                "durée ${route.durationEstimateSeconds ?: "—"} s | " +
                "dist ${f.distance.kind} ascent ${f.ascent.kind} duration ${f.duration.kind}"
        )
        assertNotEquals(OutingFigures.Kind.MEASURED, f.duration.kind)
        assertNotEquals(OutingFigures.Kind.MEASURED, f.ascent.kind)
    }

    @Test fun parisUrbanLoopDoesNotReuseTheServiceClock() {
        val text = file("engine-core/src/test/resources/ign-public-loop.json").readText()
        val service = json.parseToJsonElement(text).jsonObject["duration"]!!.jsonPrimitive.double
        assertEquals(2330.6, service, 0.0)
        val origin = GeoPoint(48.8674, 2.3637)
        val easy = RouteMath.parseRoute(text, RouteRequest(origin, distanceM = 2500.0, paceSecondsPerKm = 360), 0)
        assertTrue(easy.points.all { it.elevation == null })
        assertEquals(932, easy.durationEstimateSeconds)
        assertTrue(kotlin.math.abs(easy.durationEstimateSeconds!! - service) > 1000)
        val easyFig = OutingFigures.assess(easy)
        line("paris-course-facile", easy)
        assertEquals(OutingFigures.Kind.MEASURED, easyFig.distance.kind)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, easyFig.ascent.kind)
        assertNull(easyFig.ascent.value)
        assertEquals(OutingFigures.Kind.UNCERTAIN, easyFig.duration.kind)

        val walk = RouteMath.parseRoute(text, RouteRequest(origin, distanceM = 2500.0, travel = TravelMode.WALK), 0)
        line("paris-marche", walk)
        assertNull(walk.durationEstimateSeconds)
        assertNull(walk.ascentM)
        val walkFig = OutingFigures.assess(walk)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, walkFig.ascent.kind)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, walkFig.duration.kind)
    }

    @Test fun bikeLongLoopKeepsAPaceMarkerAndDoesNotMeasureTheFilteredAscent() {
        val text = file("engine-core/src/test/resources/brouter-public-long-loop.json").readText()
        val props = json.parseToJsonElement(text).jsonObject["features"]!!.jsonArray.single().jsonObject["properties"]!!.jsonObject
        val filtered = props["filtered ascend"]!!.jsonPrimitive.content.toDouble()
        val serviceSeconds = props["total-time"]!!.jsonPrimitive.content.toDouble()
        assertEquals(944.0, filtered, 0.0)
        assertEquals(39377.0, serviceSeconds, 0.0)
        val route = BicycleRoutes.parse(
            text,
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200_000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        line("velo-210", route)
        assertEquals(37864, route.durationEstimateSeconds)
        assertTrue(kotlin.math.abs(route.durationEstimateSeconds!! - serviceSeconds) > 1000)
        val fig = OutingFigures.assess(route)
        assertEquals(OutingFigures.Kind.UNCERTAIN, fig.duration.kind)
        assertEquals(OutingFigures.Kind.MEASURED, fig.distance.kind)
        val gap = OutingFigures.reliefGapM(route)
        assertTrue(gap != null && gap > OutingFigures.LOOSE_M && gap <= OutingFigures.BROKEN_M)
        assertEquals(OutingFigures.Kind.UNCERTAIN, fig.ascent.kind)
        assertEquals(route.ascentM, fig.ascent.value)
        assertTrue(kotlin.math.abs(route.ascentM!! - filtered) > 1.0)
    }

    @Test fun run52LegsWithoutAltimetryAreNotGivenARelief() {
        val rge = json.parseToJsonElement(file("map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText())
            .jsonObject["legs"]!!.jsonObject
        assertEquals(setOf("1", "2"), rge.keys)
        listOf(0, 3, 4).forEach { i ->
            val text = file("connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()
            val obj = json.parseToJsonElement(text).jsonObject
            val coords = obj["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            assertTrue(coords.all { it.jsonArray.size == 2 })
            val service = obj["duration"]!!.jsonPrimitive.double
            fun pt(c: kotlinx.serialization.json.JsonElement) =
                GeoPoint(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double)
            val start = pt(coords.first())
            val end = pt(coords.last())
            val request = RouteRequest(
                start, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("b", "Arrivée", end)),
            )
            val walk = RouteMath.parseRoute(text, request, 0)
            line("run52-leg-$i-marche", walk)
            assertTrue(walk.points.all { it.elevation == null })
            assertNull(walk.ascentM)
            assertNull(walk.durationEstimateSeconds)
            val fig = OutingFigures.assess(walk)
            assertEquals(OutingFigures.Kind.MEASURED, fig.distance.kind)
            assertEquals(OutingFigures.Kind.NOT_CALCULABLE, fig.ascent.kind)
            assertEquals(OutingFigures.Kind.NOT_CALCULABLE, fig.duration.kind)
            assertTrue(kotlin.math.abs((walk.durationEstimateSeconds ?: 0) - service) > 1000)

            val trail = RouteMath.parseRoute(
                text,
                request.copy(travel = TravelMode.RUN, mode = RunMode.TRAIL, paceSecondsPerKm = 360),
                0,
            )
            line("run52-leg-$i-trail", trail)
            assertNull(trail.durationEstimateSeconds)
            assertEquals(OutingFigures.Kind.NOT_CALCULABLE, OutingFigures.assess(trail).duration.kind)

            val easy = RouteMath.parseRoute(
                text,
                request.copy(travel = TravelMode.RUN, mode = RunMode.EASY, paceSecondsPerKm = 360),
                0,
            )
            line("run52-leg-$i-facile", easy)
            val easyFig = OutingFigures.assess(easy)
            assertEquals(OutingFigures.Kind.UNCERTAIN, easyFig.duration.kind)
            assertTrue(kotlin.math.abs(easy.durationEstimateSeconds!! - service) > 1000)
            assertNull(easy.ascentM)
        }
    }

    @Test fun worldSrtmWaysKeepRecordedHolesAndDoNotInventAMountainPace() {
        data class Way(val name: String, val file: String)
        val ways = listOf(
            Way("takao", "elevation/srtm30m-world-2026-10-11.json"),
            Way("tablemountain", "elevation/srtm30m-world-2026-10-11.json"),
            Way("tromso", "elevation/srtm30m-world-2026-10-11.json"),
            Way("yosemite", "elevation/srtm30m-world-2-2026-10-11.json"),
            Way("tongariro", "elevation/srtm30m-world-2-2026-10-11.json"),
            Way("hongkong", "elevation/srtm30m-world-2-2026-10-11.json"),
            Way("kathmandu", "elevation/srtm30m-world-2-2026-10-11.json"),
        )
        ways.forEach { w ->
            val pack = json.parseToJsonElement(file("osm-topology-lab/src/test/resources/${w.file}").readText())
                .jsonObject["ways"]!!.jsonObject[w.name]!!.jsonObject
            val id = pack["way"]!!.jsonPrimitive.long
            val elev = pack["elevations"]!!.jsonArray.map { if (it is JsonNull) null else it.jsonPrimitive.double }
            val osm = json.parseToJsonElement(file("osm-topology-lab/src/test/resources/osm/world/${w.name}-2026-10-11.json").readText())
            val geometry = osm.jsonObject["elements"]!!.jsonArray.map { it.jsonObject }
                .single { it["type"]!!.jsonPrimitive.content == "way" && it["id"]!!.jsonPrimitive.long == id }
                .jsonObject["geometry"]!!.jsonArray.map { p ->
                    GeoPoint(p.jsonObject["lat"]!!.jsonPrimitive.double, p.jsonObject["lon"]!!.jsonPrimitive.double)
                }
            assertEquals(geometry.size, elev.size)
            val pts = geometry.zip(elev) { p, h -> p.copy(elevation = h) }
            assertEquals(elev.count { it == null }, pts.count { it.elevation == null })
            val dist = pts.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
            val bare = RunningRoute(
                "w", w.name, pts.first(), pts, dist, null, null, ascentM = RouteMath.ascent(pts),
                mode = RunMode.TRAIL, computedAt = 0, segments = listOf(pts), travel = TravelMode.WALK,
                closed = false, imported = true,
            )
            val walk = RouteDuration.apply(bare, RouteRequest(pts.first(), travel = TravelMode.WALK, mode = RunMode.TRAIL))
            line("srtm-${w.name}-marche", walk)
            val fig = OutingFigures.assess(walk)
            if (elev.any { it == null }) {
                assertEquals(w.name, OutingFigures.Kind.NOT_CALCULABLE, fig.ascent.kind)
                assertNull(fig.ascent.value)
                assertNull(walk.durationEstimateSeconds)
                assertEquals(OutingFigures.Kind.NOT_CALCULABLE, fig.duration.kind)
            } else {
                val gap = OutingFigures.reliefGapM(walk)!!
                assertTrue(w.name, gap <= OutingFigures.LOOSE_M)
                assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, fig.ascent.kind)
                assertEquals(OutingFigures.Kind.JUSTIFIED_ESTIMATE, fig.duration.kind)
                val gain = walk.ascentM!!
                val flat = dist / 1000 * 360
                val easy = RouteDuration.apply(
                    bare.copy(travel = TravelMode.RUN, mode = RunMode.EASY),
                    RouteRequest(pts.first(), travel = TravelMode.RUN, mode = RunMode.EASY, paceSecondsPerKm = 360),
                )
                line("srtm-${w.name}-facile", easy)
                if (gain > 0 && gain * OutingFigures.CLIMB_SECONDS_PER_METRE >= flat * OutingFigures.CLIMB_SHARE_OF_FLAT)
                    assertNull(w.name, easy.durationEstimateSeconds)
                val trail = RouteDuration.apply(
                    bare.copy(travel = TravelMode.RUN, mode = RunMode.TRAIL),
                    RouteRequest(pts.first(), travel = TravelMode.RUN, mode = RunMode.TRAIL, paceSecondsPerKm = 360),
                )
                line("srtm-${w.name}-trail", trail)
                if (gain == 0.0) {
                    assertEquals(OutingFigures.Kind.UNCERTAIN, OutingFigures.assess(trail).duration.kind)
                } else {
                    assertNull(w.name, trail.durationEstimateSeconds)
                }
            }
        }
    }
}
