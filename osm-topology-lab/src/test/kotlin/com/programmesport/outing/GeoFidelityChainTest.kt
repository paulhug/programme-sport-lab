package com.programmesport.outing

import com.programmesport.BicycleRoutes
import com.programmesport.GeoCause
import com.programmesport.GeoPoint
import com.programmesport.GeoSource
import com.programmesport.RouteDuration
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteVariantSearch
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import com.programmesport.outdoor.OutdoorFacade
import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Causes typées, sans second calculateur.
 * Guillestre → Ceillac et la boucle BRouter sont des réponses déjà dans le dépôt.
 * Les autres tracés sont synthétiques et nommés comme tels.
 * L'horloge du test n'est pas une heure de passage.
 */
class GeoFidelityChainTest {
    private val day = LocalDate.of(2026, 10, 18)
    private val depart = Instant.parse("2026-10-18T08:00:00Z").toEpochMilli()
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    @Test fun `guillestre - duree inconnue, carte absente, ordre qui n est pas une securite`() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        val request = RouteRequest(
            origin,
            mode = RunMode.TRAIL,
            travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "arrivée", dest)),
        )
        val probes = OutdoorUse.variantPlan(request, listOf(origin, dest))
        val read = OutdoorUse.variantRead(
            request,
            probes,
            listOf(
                RouteVariantSearch.Raw(probes.probes[0].kind, 200, File(root, "osm-topology-lab/src/test/resources/routing/ign-guillestre-ceillac-shortest-2026-10-12.json").readText(), 100),
                RouteVariantSearch.Raw(probes.probes[1].kind, 200, File(root, "osm-topology-lab/src/test/resources/routing/ign-guillestre-ceillac-importance6-2026-10-12.json").readText(), 100),
            ),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        val named = read.kept.map { RouteNetworkRank.Named(it.label, it.route) }
        val shown = checkNotNull(read.display).route
        val archive = PmTiles.open(File(javaClass.getResource("/tiles/monaco-z14.pmtiles")!!.toURI()))
        val offline = OutdoorUse.offline(shown, archives = listOf(archive), today = day)
        val before = shown.durationEstimateSeconds
        val reading = (OutdoorFacade.geoRoute(shown, request, offline) as OutdoorFacade.Outcome.Ok).value
        assertEquals(before, shown.durationEstimateSeconds)
        assertEquals(GeoFidelity.Display.UNKNOWN, reading.duration.display)
        assertNull(reading.duration.amount)
        assertFalse(reading.duration.canDisplay)
        assertFalse(reading.deadlineAllowed)
        assertTrue(GeoCause.ELEVATION_UNKNOWN in reading.duration.causes)
        assertFalse(GeoCause.PACE_OR_SPEED_ABSENT in reading.duration.causes)
        assertEquals(GeoFidelity.Display.UNKNOWN, reading.ascent.display)
        assertNull(reading.ascent.amount)
        assertFalse(reading.reliefUsable)
        assertFalse(reading.reliefInDuration)
        assertEquals(false, reading.offlineMapReady)
        assertTrue(GeoCause.OFFLINE_MAP_ABSENT in reading.offlineCauses)
        assertFalse(reading.guaranteedSafe)
        assertTrue(reading.duration.plainFr.contains("relief"))
        assertFalse(jargon(reading.duration.plainFr) || jargon(reading.ascent.plainFr))

        val hike = GeoFidelity.weighing(OutdoorUse.weigh(named, TravelMode.WALK, RunMode.TRAIL))
        assertEquals("importance 6", hike.shownFirst)
        assertFalse(hike.shorterIsFirst)
        assertNull(hike.recommended)
        assertFalse(hike.guaranteedSafe)
        assertFalse(hike.orderIsAChoice)
        assertEquals(false, hike.reliefComparable)
        assertTrue(GeoCause.RELIEF_NOT_COMPARABLE in hike.causes)
        val road = GeoFidelity.weighing(OutdoorUse.weigh(named, TravelMode.BIKE, RunMode.ROAD))
        assertTrue(road.shorterIsFirst)
        assertFalse(road.guaranteedSafe)
        assertFalse(road.shownFirst == hike.shownFirst)

        val book = OutdoorUse.roadbook(shown, OutdoorKind.HIKE)
            .depart(depart)
            .effort(TravelMode.WALK, 4.0 / 3.6)
            .declare(Roadbook.Point("milieu", Roadbook.Role.STAGE, "Point reçu", shown.points[shown.points.size / 2].lat, shown.points[shown.points.size / 2].lon))
        val sheet = OutdoorUse.roadbookSheet(shown, book, day)
        val stages = GeoFidelity.stages(sheet)
        val mid = stages.first { it.id == "milieu" }
        assertFalse(mid.justified)
        assertNull(mid.arriveUtcMillis)
        assertTrue(GeoCause.ELEVATION_UNKNOWN in mid.causes || GeoCause.ARRIVAL_NOT_RELIABLE in mid.causes)
        assertTrue(stages.none { !it.justified && it.arriveUtcMillis != null })
    }

    @Test fun `boucle brouter - duree de vitesse, pas une arrivee, carte absente`() {
        val request = RouteRequest(
            GeoPoint(48.8674, 2.3637),
            mode = RunMode.ROAD,
            distanceM = 200_000.0,
            travel = TravelMode.BIKE,
            speedKmh = 20.0,
        )
        val loop = BicycleRoutes.parse(
            File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            request,
            0,
        )
        val offline = OutdoorUse.offline(loop, today = day)
        val reading = GeoFidelity.route(loop, request, offline)
        assertTrue(loop.points.size > 1_000)
        assertNotNull(reading.duration.amount)
        assertTrue(reading.duration.amount!! > 0.0)
        assertEquals(GeoFidelity.Display.ESTIMATED, reading.duration.display)
        assertTrue(reading.duration.canDisplay)
        assertFalse(reading.duration.reliable)
        assertFalse(reading.deadlineAllowed)
        assertFalse(reading.reliefInDuration)
        assertTrue(GeoCause.RELIEF_EXCLUDED in reading.duration.causes)
        assertTrue(GeoCause.ARRIVAL_NOT_RELIABLE in reading.duration.causes)
        assertEquals(GeoSource.ENTERED_SPEED, reading.duration.source)
        assertEquals(loop.durationEstimateSeconds!!.toDouble(), reading.duration.amount!!, 0.0)
        assertEquals(false, reading.offlineMapReady)
        assertTrue(GeoCause.OFFLINE_MAP_ABSENT in reading.offlineCauses)
        assertFalse(reading.guaranteedSafe)
        assertFalse(jargon(reading.duration.plainFr))
        val one = GeoFidelity.weighing(OutdoorUse.weigh(listOf(RouteNetworkRank.Named("boucle reçue", loop)), TravelMode.BIKE, RunMode.ROAD))
        assertNull(one.reliefComparable)
        assertFalse(one.guaranteedSafe)
    }

    @Test fun `contre-epreuves synthetiques - pas de zero, trou non raccorde, horaire non justifie`() {
        val p = GeoPoint(44.66, 6.77)
        val flat = RunningRoute(
            "plat", "synthétique, pas un parcours réel", p, listOf(p, GeoPoint(44.661, 6.77)),
            200.0, null, null, ascentM = 0.0, mode = RunMode.EASY, computedAt = 0, travel = TravelMode.RUN,
        )
        val noPace = RouteDuration.apply(flat, RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN))
        assertNull(noPace.durationEstimateSeconds)
        assertTrue(noPace.notes.single().contains("aucune allure"))
        assertFalse(noPace.notes.single().contains("Repère"))
        val paceReading = GeoFidelity.route(flat, RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN))
        assertNull(paceReading.duration.amount)
        assertTrue(GeoCause.PACE_OR_SPEED_ABSENT in paceReading.duration.causes)
        assertFalse(paceReading.deadlineAllowed)

        val mountain = flat.copy(ascentM = 4_588.0, distanceM = 81_000.0, mode = RunMode.EASY)
        val steep = GeoFidelity.route(mountain, RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360))
        assertNull(steep.duration.amount)
        assertTrue(GeoCause.SLOPE_TOO_STEEP in steep.duration.causes)
        assertFalse(steep.duration.amount == 0.0)

        val bike = GeoFidelity.route(
            flat.copy(travel = TravelMode.BIKE, mode = RunMode.ROAD),
            RouteRequest(p, mode = RunMode.ROAD, travel = TravelMode.BIKE),
        )
        assertNull(bike.duration.amount)
        assertTrue(GeoCause.PACE_OR_SPEED_ABSENT in bike.duration.causes)

        val a = GeoPoint(44.66, 6.77, 1000.0)
        val b = GeoPoint(44.661, 6.77, null)
        val c = GeoPoint(44.662, 6.77, 1100.0)
        val partial = GeoFidelity.route(
            RunningRoute("partiel", "synthétique", a, listOf(a, b, c), 400.0, null, null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK),
            RouteRequest(a, mode = RunMode.TRAIL, travel = TravelMode.WALK),
        )
        assertNull(partial.ascent.amount)
        assertTrue(GeoCause.ELEVATION_INCOMPLETE in partial.ascent.causes)
        assertTrue(GeoCause.ELEVATION_INCOMPLETE in partial.duration.causes)
        assertFalse(partial.reliefUsable)

        val left = listOf(GeoPoint(44.66, 6.77), GeoPoint(44.6604, 6.77))
        val right = listOf(GeoPoint(44.70, 6.77), GeoPoint(44.7004, 6.77))
        assertFalse(GeoFidelity.continuous(left, right))
        assertTrue(GeoFidelity.continuous(left, listOf(left.last(), GeoPoint(left.last().lat + 1e-5, left.last().lon))))
        val hole = RunningRoute(
            "trou", "synthétique", left.first(), left + right, 8_000.0, null, null,
            mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK, segments = listOf(left, right),
        )
        val broken = GeoFidelity.route(hole)
        assertFalse(broken.segmentsContinuous)
        assertTrue(GeoCause.GAP_OR_DISCONTINUITY in broken.continuityCauses)
        assertEquals(hole.distanceM, broken.distance.amount)
        assertEquals(GeoFidelity.Display.MEASURED, broken.distance.display)

        val line = (0..40).map { i -> GeoPoint(44.66 + i * 0.0003, 6.77, 1000.0 + i * 2.0) }
        val timed = RunningRoute(
            "ligne", "synthétique", line.first(), line,
            line.zipWithNext().sumOf { com.programmesport.RouteMath.distance(it.first, it.second) },
            null, null, ascentM = null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK,
        )
        val walk = GeoFidelity.route(timed, RouteRequest(line.first(), mode = RunMode.TRAIL, travel = TravelMode.WALK))
        assertTrue(walk.reliefUsable)
        assertTrue(walk.deadlineAllowed)
        assertEquals(GeoFidelity.Display.ESTIMATED, walk.duration.display)
        assertTrue(walk.duration.amount!! > 0.0)
        assertEquals(GeoSource.WALK_RULE, walk.duration.source)
        assertTrue(walk.segmentsContinuous)

        val bikeRoute = timed.copy(travel = TravelMode.BIKE, mode = RunMode.ROAD)
        val sheet = OutdoorUse.roadbookSheet(
            bikeRoute,
            OutdoorUse.roadbook(bikeRoute, OutdoorKind.BIKE).depart(depart).effort(TravelMode.BIKE, 5.0)
                .declare(Roadbook.Point("etape", Roadbook.Role.STAGE, "Étape synthétique", line[20].lat, line[20].lon)),
            day,
        )
        val step = GeoFidelity.stages(sheet).first { it.id == "etape" }
        assertNotNull(sheet.points.first { it.id == "etape" }.arriveUtcMillis)
        assertFalse(step.justified)
        assertNull(step.arriveUtcMillis)
        assertTrue(GeoCause.ARRIVAL_NOT_RELIABLE in step.causes || GeoCause.RELIEF_EXCLUDED in step.causes)
    }

    private fun jargon(text: String) =
        listOf("hystérésis", "corde", "levé", "bannit").any { text.contains(it, ignoreCase = true) }
}
