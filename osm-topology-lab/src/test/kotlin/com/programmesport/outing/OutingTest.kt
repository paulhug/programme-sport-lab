package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutingTest {
    @Test
    fun repeatedLoopIsNotStoredAsASinglePass() {
        val loop = square(0.0, 0.0, 0.01)
        val once = CoursePlan("p", "boucle", OutdoorKind.RUN, listOf(Stage("a", StageRole.LOOP, loop, 1)))
        val thrice = once.copy(stages = listOf(Stage("a", StageRole.LOOP, loop, 3)))
        assertEquals(4, thrice.stages.single().geometry.size)
        assertEquals(once.distanceM!! * 3, thrice.distanceM!!, 0.01)
        assertTrue(thrice.distanceM!! > once.distanceM!! + 100)
    }

    @Test
    fun severalLoopsAndALinkKeepTheirOrder() {
        val link = line(48.0, 2.0, 5, 90.0, 200.0)
        val first = square(48.01, 2.0, 0.005)
        val second = square(48.02, 2.02, 0.004)
        val plan = CoursePlan(
            "p", "mixte", OutdoorKind.TRAIL,
            listOf(
                Stage("lien", StageRole.LINK, link, 1),
                Stage("b1", StageRole.LOOP, first, 2),
                Stage("b2", StageRole.LOOP, second, 1),
            ),
        )
        assertEquals(listOf("lien", "b1", "b2"), plan.stages.map { it.id })
        val expected = CoursePlan.measure(plan.stages[0]).countedM!! +
            CoursePlan.measure(plan.stages[1]).countedM!! +
            CoursePlan.measure(plan.stages[2]).countedM!!
        assertEquals(expected, plan.distanceM!!, 0.01)
        val removed = plan.removePoint("lien", 2)
        assertEquals(listOf("lien", "b1", "b2"), removed.stages.map { it.id })
        assertTrue(removed.distanceM!! < plan.distanceM!!)
    }

    @Test
    fun outAndBackDoublesAProvidedPathAndDoesNotInventElevation() {
        val path = listOf(GeoPoint(45.0, 6.0, 1000.0), GeoPoint(45.01, 6.0, 1100.0), GeoPoint(45.02, 6.0, null))
        val plan = CoursePlan("p", "ar", OutdoorKind.HIKE, listOf(Stage("a", StageRole.OUT_AND_BACK, path, 1)))
        val oneWay = CoursePlan.metres(path[0], path[1]) + CoursePlan.metres(path[1], path[2])
        assertEquals(oneWay * 2, plan.distanceM!!, 0.05)
        assertEquals(100.0, plan.ascentM!!, 0.01)
        assertTrue(plan.elevationPartial)
        val none = CoursePlan("q", "sec", OutdoorKind.WALK, listOf(Stage("a", StageRole.LINK, listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.0)), 1)))
        assertNull(none.ascentM)
    }

    @Test
    fun twoPlacesWithoutAPathHaveNoDistance() {
        val plan = CoursePlan("p", "vide", OutdoorKind.BIKE, listOf(Stage("a", StageRole.LINK, listOf(GeoPoint(48.8, 2.3)), 1)))
        assertTrue(plan.pathAbsent)
        assertNull(plan.distanceM)
    }

    @Test
    fun longRideIsNotRejected() {
        val points = line(43.0, 1.0, 251, 90.0, 1000.0)
        val plan = CoursePlan("p", "longue", OutdoorKind.BIKE, listOf(Stage("a", StageRole.LINK, points, 1)))
        assertTrue(plan.distanceM!! > 249_000)
        assertTrue(plan.distanceM!! < 252_000)
    }

    @Test
    fun antimeridianStaysShort() {
        val d = CoursePlan.metres(GeoPoint(0.0, 179.9), GeoPoint(0.0, -179.9))
        assertTrue(d < 30_000)
    }

    @Test
    fun planRoundTripAndExplicitDelete() {
        val root = temp()
        val store = OutingStore(root)
        val plan = CoursePlan("sortie", "rando", OutdoorKind.HIKE, listOf(Stage("a", StageRole.LOOP, square(46.0, 7.0, 0.01), 2)))
        store.savePlan(plan)
        val other = OutingStore(root)
        assertEquals(2, other.loadPlan("sortie")!!.stages.single().repeats)
        assertTrue(other.deletePlan("sortie"))
        assertNull(other.loadPlan("sortie"))
    }

    @Test
    fun recordingRejectsJumpsGapsAndKeepsRawPoints() {
        val rec = ActivityRecorder("a", OutdoorKind.RUN)
        rec.start(Instant.parse("2026-06-01T08:00:00Z"))
        rec.accept(45.0, 6.0, Instant.parse("2026-06-01T08:00:00Z"), 5.0, 200.0)
        rec.accept(45.00008, 6.0, Instant.parse("2026-06-01T08:00:02Z"), 5.0, 201.0)
        val before = rec.summary().distanceM
        val jump = rec.accept(45.02, 6.0, Instant.parse("2026-06-01T08:00:03Z"), 5.0, 201.0)
        assertEquals(SampleUse.JUMP, jump.use)
        assertEquals(before, rec.summary().distanceM, 0.01)
        val gap = rec.accept(45.00016, 6.0, Instant.parse("2026-06-01T08:01:00Z"), 5.0, 202.0)
        assertEquals(SampleUse.GAP, gap.use)
        assertEquals(before, rec.summary().distanceM, 0.01)
        assertEquals(4, rec.summary().samples.size)
        val speed = rec.summary().instantSpeedMps
        assertTrue(speed != null && speed < 12.0)
    }

    @Test
    fun pauseAndTimeZoneDoNotInflateMovingTime() {
        val rec = ActivityRecorder("a", OutdoorKind.WALK)
        rec.start(Instant.parse("2026-06-01T10:00:00+02:00"))
        rec.accept(45.0, 6.0, Instant.parse("2026-06-01T08:00:00Z"), 5.0, null)
        rec.accept(45.0005, 6.0, Instant.parse("2026-06-01T08:00:20Z"), 5.0, null)
        rec.pause(Instant.parse("2026-06-01T08:00:11Z"))
        rec.accept(45.0001, 6.0, Instant.parse("2026-06-01T09:00:00Z"), 5.0, null)
        rec.resume(Instant.parse("2026-06-01T09:00:00Z"))
        rec.accept(45.0002, 6.0, Instant.parse("2026-06-01T09:00:10Z"), 5.0, null)
        val done = rec.stop(Instant.parse("2026-06-01T09:00:12Z"))
        assertTrue(done.movingMs < 30_000)
        assertTrue(done.elapsedMs > 3_000_000)
        assertTrue(done.paceSecondsPerKm!! > 0)
        assertNull(done.ascentM)
    }

    @Test
    fun bikeHasNoRunningPaceAndDuplicatesAreIgnored() {
        val rec = ActivityRecorder("v", OutdoorKind.BIKE)
        rec.start(Instant.EPOCH)
        rec.accept(45.0, 6.0, Instant.EPOCH, 5.0, 10.0)
        val dup = rec.accept(45.0, 6.0, Instant.ofEpochMilli(500), 5.0, 10.0)
        assertEquals(SampleUse.DUPLICATE, dup.use)
        rec.accept(45.0002, 6.0, Instant.ofEpochMilli(2_000), 5.0, 12.0)
        val done = rec.stop(Instant.ofEpochMilli(3_000))
        assertNull(done.paceSecondsPerKm)
        assertEquals(2.0, done.ascentM!!, 0.01)
        assertFalse(done.elevationPartial)
    }

    @Test
    fun lowAccuracyOutOfOrderAndCrashRecovery() {
        val root = temp()
        val store = OutingStore(root)
        val rec = ActivityRecorder("act", OutdoorKind.TRAIL)
        rec.start(Instant.EPOCH)
        val a = rec.accept(45.0, 6.0, Instant.EPOCH, 8.0, 100.0)
        val b = rec.accept(45.0001, 6.0, Instant.ofEpochMilli(2_000), 8.0, 101.0)
        val bad = rec.accept(45.0002, 6.0, Instant.ofEpochMilli(4_000), 80.0, 102.0)
        val late = rec.accept(45.0003, 6.0, Instant.ofEpochMilli(1_000), 8.0, 103.0)
        assertEquals(SampleUse.LOW_ACCURACY, bad.use)
        assertEquals(SampleUse.OUT_OF_ORDER, late.use)
        listOf(a, b, bad, late).forEach { store.appendJournal("act", it) }
        val revived = ActivityRecorder("act", OutdoorKind.TRAIL)
        revived.restore(store.readJournal("act"))
        revived.accept(45.0002, 6.0, Instant.ofEpochMilli(4_000), 8.0, 104.0)
        assertTrue(revived.summary().distanceM > rec.summary().distanceM)
        store.saveRecording(revived.stop(Instant.ofEpochMilli(5_000)))
        assertEquals(revived.summary().samples.size, OutingStore(root).loadRecording("act")!!.samples.size)
        assertTrue(store.deleteRecording("act"))
        assertNull(OutingStore(root).loadRecording("act"))
        assertTrue(OutingStore(root).readJournal("act").isEmpty())
    }

    @Test
    fun followKeepsThePlanDistinctFromTheTrace() {
        val points = line(44.0, 5.0, 6, 90.0, 100.0)
        val plan = CoursePlan("p", "suivi", OutdoorKind.RUN, listOf(Stage("a", StageRole.LINK, points, 1)))
        val follow = CourseFollow(plan)
        val start = follow.update(points.first().lat, points.first().lon)
        assertTrue(start.remainingM!! > plan.distanceM!! - 30)
        val mid = points[3]
        val on = follow.update(mid.lat, mid.lon)
        assertFalse(on.offRoute)
        assertTrue(on.remainingM!! < start.remainingM!!)
        repeat(3) { follow.update(mid.lat + 0.01, mid.lon) }
        assertTrue(follow.offRoute)
        assertEquals(points, plan.stages.single().geometry)
    }

    @Test
    fun gpxRoundTripDoesNotInventElevationAndRejectsGarbage() {
        val samples = listOf(
            GpsSample(45.0, 6.0, 0, 5.0, null, SampleUse.ACCEPTED),
            GpsSample(45.001, 6.0, 2_000, 5.0, 12.0, SampleUse.ACCEPTED),
        )
        val xml = GpxExchange.write(samples)
        val read = GpxExchange.read(xml) as GpxRead.Ok
        assertNull(read.track.points[0].elevation)
        assertEquals(12.0, read.track.points[1].elevation!!, 0.001)
        assertEquals(Instant.ofEpochMilli(2_000), read.track.times[1])
        assertTrue(GpxExchange.read("<gpx></gpx>") is GpxRead.Invalid)
        assertTrue(GpxExchange.read("<!DOCTYPE gpx [<!ENTITY xxe SYSTEM 'file:///etc/passwd'>]><gpx></gpx>") is GpxRead.Invalid)
        assertTrue(FamilyLink.alreadyImported(setOf(read.track.fingerprint), read.track.fingerprint))
        assertFalse(FamilyLink.alreadyImported(emptySet(), read.track.fingerprint))
    }

    @Test
    fun familyLinkDoesNotConfuseBikeWithRun() {
        val day = LocalDate.parse("2026-06-01")
        val planned = PlannedOuting("cal-1", OutdoorKind.RUN, day)
        val ride = RecordedOuting("gps-1", OutdoorKind.BIKE, day, "abc")
        assertTrue(FamilyLink.link(planned, ride) is SessionLink.KindMismatch)
        assertEquals(StatFamily.CYCLE, FamilyLink.statFamily(OutdoorKind.MTB))
        assertEquals(StatFamily.FOOT, FamilyLink.statFamily(OutdoorKind.TRAIL))
        val same = RecordedOuting("gps-2", OutdoorKind.RUN, day, null)
        assertEquals("cal-1", (FamilyLink.link(planned, same) as SessionLink.SameSession).sessionId)
    }

    @Test
    fun manyPointsStayLinear() {
        val rec = ActivityRecorder("long", OutdoorKind.LONG_DISTANCE)
        rec.start(Instant.EPOCH)
        val points = line(46.0, -1.0, 3000, 90.0, 20.0)
        var t = 0L
        val started = System.nanoTime()
        points.forEach { point ->
            rec.accept(point.lat, point.lon, Instant.ofEpochMilli(t), 5.0, null)
            t += 2_000
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(elapsedMs < 2_000)
        assertTrue(rec.summary().distanceM > 50_000)
        assertNull(rec.summary().paceSecondsPerKm)
    }

    private fun temp() = File("build/outing-test-${System.nanoTime()}").also { it.mkdirs() }

    private fun square(lat: Double, lon: Double, step: Double) = listOf(
        GeoPoint(lat, lon),
        GeoPoint(lat + step, lon),
        GeoPoint(lat + step, lon + step),
        GeoPoint(lat, lon),
    )

    private fun line(lat: Double, lon: Double, count: Int, bearing: Double, stepM: Double): List<GeoPoint> {
        val points = ArrayList<GeoPoint>()
        var cursor = GeoPoint(lat, lon)
        repeat(count) {
            points += cursor
            cursor = RouteMath.destination(cursor, stepM, bearing)
        }
        return points
    }
}
