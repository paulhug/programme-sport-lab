package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteVariantSearch
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.offline.OfflinePreparation
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.privacy.ResumeSnapshotStore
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
 * Chaîne sur la réponse IGN Guillestre → Ceillac du 12/10/2026 (Licence Ouverte).
 * L'horloge du test n'est pas une heure de passage réelle. Aucun tracé de remplacement n'est dessiné.
 */
class OutdoorChainTest {
    private val day = LocalDate.of(2026, 10, 18)
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private val dir = File(root, "osm-topology-lab/src/test/resources/routing")

    @Test fun `reponse enregistree - perte, annulation, hors ligne, suivi, reprise, export`() {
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
        assertTrue(probes.probes.size in 1..2)
        val lost = OutdoorUse.variantNext(probes, emptyList(), 0, cancelled = true)
        assertEquals(RouteVariantSearch.Stop.CANCELLED, (lost as RouteVariantSearch.Next.Halt).stop)
        val none = OutdoorUse.variantRead(request, probes, emptyList(), 0, RouteVariantSearch.Stop.CANCELLED)
        assertEquals(RouteVariantSearch.Verdict.NONE, none.verdict)
        assertNull(none.display)

        val shown = OutdoorUse.variantRead(
            request,
            probes,
            listOf(
                RouteVariantSearch.Raw(probes.probes[0].kind, 200, recorded("ign-guillestre-ceillac-shortest-2026-10-12.json"), 100),
                RouteVariantSearch.Raw(probes.probes[1].kind, 200, recorded("ign-guillestre-ceillac-importance6-2026-10-12.json"), 100),
            ),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        ).display
        val route = checkNotNull(shown).route
        assertTrue(route.points.size > 100)
        assertNull(route.ascentM)
        val figures = OutdoorUse.plan(route)
        assertNull(figures.ascent.value)
        assertFalse(figures.duration.kind == com.programmesport.OutingFigures.Kind.JUSTIFIED_ESTIMATE)

        val offline = OutdoorUse.offline(route, today = day)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, offline.trace)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, offline.map)

        val index = RouteIndex(route)
        val early = route.points[route.points.size / 8]
        val late = route.points[(route.points.size * 7) / 8]
        val earlyAlong = checkNotNull(index.locate(early, 40.0)).distanceM
        val lateAlong = checkNotNull(index.locate(late, 40.0)).distanceM
        assertTrue(lateAlong > earlyAlong + 500.0)
        var book = OutdoorUse.roadbook(route, OutdoorKind.HIKE, "rb")
            .effort(TravelMode.WALK, 1.1)
            .declare(com.programmesport.outing.Roadbook.Point("pres", Roadbook.Role.STAGE, "Repère", early.lat, early.lon, "annotation"))
            .declare(com.programmesport.outing.Roadbook.Point("loin", Roadbook.Role.STAGE, "Plus loin", late.lat, late.lon, null))
        val off = GeoPoint(early.lat + 0.02, early.lon)
        book = book.declare(Roadbook.Point("hors", Roadbook.Role.CHECKPOINT, "Pas sur le tracé", off.lat, off.lon, null))
        val sheet = OutdoorUse.roadbookSheet(route, book, day)
        assertEquals(RoadbookSheet.Attach.NOT_ON_TRACE, sheet.points.first { it.id == "hors" }.attach)
        assertTrue(sheet.legs.filter { it.toId == "pres" || it.toId == "loin" }.all {
            it.moving.kind == com.programmesport.OutingFigures.Kind.NOT_CALCULABLE && it.moving.value == null
        })

        val opened = OutdoorFacade.openFollow(route, sheet)
        val follow = (opened as OutdoorFacade.Outcome.Ok).value
        assertTrue(OutdoorFacade.openFollow(route, sheet.copy(routeKey = "autre")) is OutdoorFacade.Outcome.Refused)
        assertNull(OutdoorUse.follow(route, sheet.copy(routeKey = "autre")))
        assertTrue(OutdoorFacade.openFollow(route, sheet, cancel = { true }) is OutdoorFacade.Outcome.Cancelled)
        follow.startAnnouncements()
        val session = OutdoorUse.Session("sortie", OutdoorKind.HIKE, route.distanceM, null)
        val t0 = Instant.parse("2026-10-18T08:00:00Z")
        session.start(t0)
        var time = t0.toEpochMilli()
        var previous = route.points.first()
        var walked = 0.0
        var sawCue = false
        for (point in route.points) {
            val step = RouteMath.distance(previous, point)
            walked += step
            time += (step / 1.1 * 1000.0).toLong().coerceAtLeast(1000L)
            val tick = follow.onFix(point.lat, point.lon, time, 8.0)
            assertTrue(tick.hearing.cues.size <= 1)
            if (tick.hearing.cues.isNotEmpty()) sawCue = true
            session.accept(point.lat, point.lon, Instant.ofEpochMilli(time), 8.0, point.elevation)
            previous = point
            if (walked > earlyAlong + 80.0) break
        }
        assertTrue(sawCue)
        val near = follow.onFix(early.lat, early.lon, time, 8.0)
        assertEquals(RoadbookFollow.State.REACHED, near.roadbook.stages.first { it.id == "pres" }.state)
        assertEquals(RoadbookFollow.State.AHEAD, near.roadbook.stages.first { it.id == "loin" }.state)
        val jumped = follow.onFix(late.lat, late.lon, time + 4_000L, 8.0)
        assertFalse(jumped.roadbook.stages.first { it.id == "loin" }.state == RoadbookFollow.State.REACHED)
        assertNull(jumped.roadbook.stages.first { it.id == "loin" }.observedAtMs)

        val done = session.stop(Instant.ofEpochMilli(time + 5_000L))
        assertEquals(route.distanceM, done.plannedM)
        assertTrue(route.distanceM > 1000.0)
        assertTrue(done.recordedM < route.distanceM)
        assertTrue(done.recordedM != near.roadbook.confirmedM)
        val xml = OutdoorUse.export(session.summary().samples)
        val read = OutdoorUse.intake(xml) as GpxIntake.FileOnly
        assertFalse(read.realizedActivity)
        assertTrue(read.track.points.size >= 2)
        assertFalse(xml.contains("roadbook") || xml.contains("Repère"))

        val kept = follow.snapshot()
        val folder = FilesCreate()
        val store = ResumeSnapshotStore(folder, clock = { Instant.parse("2026-10-18T12:00:00Z") })
        store.save(kept.guidance, kept.cues, kept.roadbook)
        val text = File(folder, "resume.json").readText()
        assertFalse(Regex("\"(lat|lon)\"").containsMatchIn(text))
        val restored = checkNotNull(OutdoorUse.follow(route, sheet, store.load(), store.loadCues(), store.loadRoadbook()))
        val quiet = restored.onFix(early.lat, early.lon, time + 8_000L, 8.0)
        assertEquals(RoadbookFollow.State.REACHED, quiet.roadbook.stages.first { it.id == "pres" }.state)
        assertFalse(quiet.roadbook.stages.first { it.id == "loin" }.state == RoadbookFollow.State.REACHED)
        assertNotNull(store.load())
    }

    private fun recorded(name: String) = File(dir, name).readText().trim()

    private fun FilesCreate(): File = java.nio.file.Files.createTempDirectory("chain").toFile()
}
