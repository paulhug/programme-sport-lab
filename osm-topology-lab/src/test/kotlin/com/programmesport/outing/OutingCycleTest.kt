package com.programmesport.outing

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import java.io.File
import java.time.Instant
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sortie réelle sur des géométries déjà reçues. Aucune position n'est inventée. */
class OutingCycleTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile() }

    @Test
    fun sharedFinishDoesNotCompleteTheNextLap() {
        val loop = square(44.0, 6.0, 200.0, 1)
        val plan = CoursePlan("p", "deux", OutdoorKind.RUN, listOf(Stage("a", StageRole.LOOP, loop, 2)))
        val lap = plan.measures.single().baseM!!
        val follow = CourseFollow(plan)
        loop.dropLast(1).forEach { follow.update(it.lat, it.lon) }
        val approach = RouteMath.destination(loop.last(), 15.0, 90.0)
        val first = follow.update(approach.lat, approach.lon)
        val second = follow.update(approach.lat, approach.lon)
        assertFalse(first.finished)
        assertFalse(second.finished)
        assertTrue("second ${second.alongM} lap $lap", second.alongM < lap + 40.0)
        var last = second
        loop.drop(1).forEach { last = follow.update(it.lat, it.lon) }
        assertTrue(last.finished)
        assertEquals(plan.distanceM!!, last.alongM, 25.0)
        assertEquals(loop, plan.stages.single().geometry)
    }

    @Test
    fun outAndBackUsesTheProvidedPathInReverse() {
        val line = line(44.1, 6.1, 8, 90.0, 40.0)
        val plan = CoursePlan("p", "ar", OutdoorKind.HIKE, listOf(Stage("a", StageRole.OUT_AND_BACK, line, 1)))
        val follow = CourseFollow(plan)
        var last = follow.update(line.first().lat, line.first().lon)
        line.drop(1).forEach { last = follow.update(it.lat, it.lon) }
        assertFalse(last.finished)
        assertTrue(last.alongM < plan.distanceM!! / 2 + 30)
        line.dropLast(1).asReversed().forEach { last = follow.update(it.lat, it.lon) }
        assertTrue(last.finished)
        assertEquals(plan.distanceM!!, last.alongM, 30.0)
        assertEquals(line.size, plan.stages.single().geometry.size)
    }

    @Test
    fun recordPauseGapSaveAndImportAreNotACompletedActivity() {
        val north = line(45.0, 6.2, 6, 0.0, 40.0)
        val east = line(north.last().lat, north.last().lon, 8, 90.0, 40.0).drop(1)
        val geometry = north + east
        val plan = CoursePlan("p", "sortie", OutdoorKind.RUN, listOf(Stage("a", StageRole.LINK, geometry, 1)))
        val store = OutingStore(temp())
        val cycle = OutingCycle(plan, ActivityRecorder("act", OutdoorKind.RUN))
        try {
            cycle.start(Instant.EPOCH)
            org.junit.Assert.fail("démarrage sans confirmation")
        } catch (_: IllegalStateException) {
        }
        assertEquals(RecorderPhase.IDLE, cycle.recorder.phase)
        cycle.confirmDeparture()
        cycle.start(Instant.EPOCH)
        var t = 0L
        north.take(3).forEach { point ->
            val sample = cycle.accept(point.lat, point.lon, Instant.ofEpochMilli(t), 8.0, null, store)
            assertTrue(sample.use == SampleUse.ACCEPTED || sample.use == SampleUse.STILL)
            t += 4_000
        }
        val walked = cycle.recorder.summary().distanceM
        assertTrue(walked > 40)
        assertNull(cycle.recorder.summary().ascentM)
        cycle.pause(Instant.ofEpochMilli(t))
        val paused = cycle.accept(north.last().lat + 0.05, north.last().lon, Instant.ofEpochMilli(t + 4_000), 8.0, 100.0, store)
        assertEquals(SampleUse.PAUSED, paused.use)
        assertEquals(walked, cycle.recorder.summary().distanceM, 0.01)
        cycle.resume(Instant.ofEpochMilli(t + 8_000))
        val after = cycle.accept(north[2].lat, north[2].lon + 0.0002, Instant.ofEpochMilli(t + 12_000), 8.0, null, store)
        assertTrue(after.use == SampleUse.ACCEPTED || after.use == SampleUse.STILL)
        assertEquals(walked, cycle.recorder.summary().distanceM, 0.01)
        val gap = cycle.accept(geometry.last().lat, geometry.last().lon, Instant.ofEpochMilli(t + 120_000), 8.0, null, store)
        assertEquals(SampleUse.GAP, gap.use)
        assertEquals(walked, cycle.recorder.summary().distanceM, 0.01)
        val up = cycle.followUp()
        assertTrue(up.signalGap)
        assertFalse(up.reachedEnd)
        assertTrue(up.recordedM < plan.distanceM!! - 20)
        cycle.stop(Instant.ofEpochMilli(t + 121_000))
        cycle.save(store)
        assertEquals(plan.stages.single().geometry, store.loadPlan("p")!!.stages.single().geometry)
        val xml = cycle.exportGpx()
        val intake = GpxExchange.intake(xml)
        assertTrue(intake is GpxIntake.FileOnly)
        val file = intake as GpxIntake.FileOnly
        assertFalse(file.realizedActivity)
        assertTrue(file.track.points.any { it.elevation == null })
        assertFalse(xml.contains("<ele>100"))
        assertTrue(GpxExchange.read(xml) is GpxRead.Ok)
        assertTrue(FamilyLink.alreadyImported(setOf(file.track.fingerprint), file.track.fingerprint))
        val revived = OutingCycle(plan, ActivityRecorder("act", OutdoorKind.RUN))
        assertTrue(revived.restoreJournal(store))
        assertEquals(walked, revived.recorder.summary().distanceM, 0.01)
        assertNull(revived.recorder.summary().ascentM)
    }

    @Test
    fun twoLapsCrossingAndBacktrackStayDistinctFromRecordedMetres() {
        val loop = square(44.65, 6.78, 30.0, 6)
        val lap = CoursePlan.measure(Stage("a", StageRole.LOOP, loop, 1)).baseM!!
        val plan = CoursePlan("p", "tours", OutdoorKind.TRAIL, listOf(Stage("a", StageRole.LOOP, loop, 2)))
        val cycle = OutingCycle(plan, ActivityRecorder("t", OutdoorKind.TRAIL))
        cycle.confirmDeparture()
        cycle.start(Instant.EPOCH)
        val startOnly = cycle.accept(loop.first().lat, loop.first().lon, Instant.EPOCH, 5.0, null)
        assertEquals(SampleUse.ACCEPTED, startOnly.use)
        val ambiguous = cycle.followUp()
        assertTrue(ambiguous.ambiguous)
        assertFalse(ambiguous.reachedEnd)
        assertEquals(0.0, ambiguous.recordedM, 0.01)

        var t = 3_000L
        loop.drop(1).forEach { point ->
            cycle.accept(point.lat, point.lon, Instant.ofEpochMilli(t), 5.0, null)
            t += 3_000
        }
        val afterOne = cycle.followUp()
        assertFalse(afterOne.reachedEnd)
        assertTrue("along ${afterOne.alongM} lap $lap", afterOne.alongM != null && afterOne.alongM!! < lap + 40)
        assertTrue(afterOne.recordedM < lap + 80)

        val quarter = loop[loop.size / 4]
        val cross = OutingCycle(plan, ActivityRecorder("c", OutdoorKind.TRAIL))
        cross.confirmDeparture()
        cross.start(Instant.EPOCH)
        var ct = 0L
        loop.take(loop.size / 4).forEach { point ->
            cross.accept(point.lat, point.lon, Instant.ofEpochMilli(ct), 5.0, null)
            ct += 3_000
        }
        cross.accept(loop.first().lat, loop.first().lon, Instant.ofEpochMilli(ct + 25_000), 5.0, null)
        val crossed = cross.followUp()
        assertFalse(crossed.reachedEnd)
        assertTrue(crossed.skipped || crossed.backtrack || (crossed.alongM ?: 0.0) < lap)
        assertTrue(crossed.recordedM < lap)

        loop.drop(1).forEach { point ->
            cycle.accept(point.lat, point.lon, Instant.ofEpochMilli(t), 5.0, null)
            t += 3_000
        }
        val done = cycle.followUp()
        assertTrue(done.reachedEnd)
        assertTrue(done.recordedM > lap * 1.5)
        assertTrue(done.recordedM < lap * 2.3)
        assertTrue((done.coveredM ?: 0.0) > lap * 1.5)
    }

    @Test
    fun recordedBikeAndHikeDoNotGainAChordOrADuration() {
        val bikeRoute = BicycleRoutes.parse(
            File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200_000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        val bikePlan = CoursePlan("bike", "vélo", OutdoorKind.BIKE, listOf(Stage("a", StageRole.LINK, bikeRoute.points, 1)))
        val view = PlanAlignment.view(bikePlan)!!
        val index = RouteIndex(view)
        val rnd = Random(1)
        val observed = generateSequence(0.0) { it + 25.0 }.takeWhile { it <= index.lengthM }.map { distance ->
            val point = index.pointAt(distance)!!.point
            GeoPoint(
                point.lat + (rnd.nextDouble() * 2 - 1) * 8.0 / 111_195.0,
                point.lon + (rnd.nextDouble() * 2 - 1) * 8.0 / 80_000.0,
            )
        }.toList()
        val cycle = OutingCycle(bikePlan, ActivityRecorder("bike", OutdoorKind.BIKE))
        cycle.confirmDeparture()
        cycle.start(Instant.EPOCH)
        val started = System.nanoTime()
        var time = 0L
        observed.forEach { point ->
            cycle.accept(point.lat, point.lon, Instant.ofEpochMilli(time), 8.0, null)
            time += 4_000
        }
        val up = cycle.followUp()
        val ms = (System.nanoTime() - started) / 1_000_000
        println("G47 vélo ${observed.size} points, ${bikeRoute.distanceM.toInt()} m, ${ms} ms, couvert ${up.coveredM}")
        assertTrue(ms < 5_000)
        assertTrue((up.coveredM ?: 0.0) > bikeRoute.distanceM * 0.95)
        assertTrue(up.recordedM > 180_000)
        assertNull(cycle.recorder.summary().ascentM)
        assertNull(cycle.recorder.summary().paceSecondsPerKm)
        assertFalse(up.skipped)
        cycle.stop(Instant.ofEpochMilli(time))
        val intake = GpxExchange.intake(cycle.exportGpx()) as GpxIntake.FileOnly
        assertFalse(intake.realizedActivity)
        assertEquals(intake.track.points.size, observed.size)
        assertTrue(intake.track.points.all { it.elevation == null })

        val json = Json { ignoreUnknownKeys = true }
        fun leg(i: Int): List<GeoPoint> {
            val text = File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()
            return json.parseToJsonElement(text).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray.map { row ->
                GeoPoint(row.jsonArray[1].jsonPrimitive.content.toDouble(), row.jsonArray[0].jsonPrimitive.content.toDouble())
            }
        }
        val hike = CoursePlan(
            "hike", "run52", OutdoorKind.HIKE,
            listOf(Stage("l1", StageRole.LINK, leg(1), 1), Stage("l2", StageRole.LINK, leg(2), 1)),
        )
        val pieces = PlanAlignment.view(hike)!!.segments
        assertEquals(2, pieces.size)
        assertTrue(CoursePlan.metres(pieces[0].last(), pieces[1].first()) > 1.0)
        val known = hike.distanceM!!
        val straight = CoursePlan.metres(pieces[0].first(), pieces[1].last())
        assertTrue(known > straight + 1_000)
        val hikeCycle = OutingCycle(hike, ActivityRecorder("hike", OutdoorKind.HIKE))
        hikeCycle.confirmDeparture()
        hikeCycle.start(Instant.EPOCH)
        val hikeStarted = System.nanoTime()
        var ht = 0L
        thin(leg(1) + leg(2), 25.0).forEach { point ->
            hikeCycle.accept(point.lat, point.lon, Instant.ofEpochMilli(ht), 8.0, null)
            ht += 20_000
        }
        val hikeMs = (System.nanoTime() - hikeStarted) / 1_000_000
        val hikeUp = hikeCycle.followUp()
        println("G47 randonnée ${leg(1).size + leg(2).size} points, ${known.toInt()} m, ${hikeMs} ms")
        assertTrue(hikeMs < 3_000)
        assertTrue(hikeUp.recordedM > known * 0.9)
        assertTrue(kotlin.math.abs(hikeUp.recordedM - known) < known * 0.05)
        assertNull(hikeCycle.recorder.summary().ascentM)
        assertFalse(hikeUp.reachedEnd && hikeUp.skipped)
    }

    private fun temp() = File("build/outing-cycle-${System.nanoTime()}").also { it.mkdirs() }

    private fun line(lat: Double, lon: Double, count: Int, bearing: Double, stepM: Double): List<GeoPoint> {
        val points = ArrayList<GeoPoint>()
        var cursor = GeoPoint(lat, lon)
        repeat(count) {
            points += cursor
            cursor = RouteMath.destination(cursor, stepM, bearing)
        }
        return points
    }

    private fun square(lat: Double, lon: Double, stepM: Double, perSide: Int): List<GeoPoint> {
        val out = ArrayList<GeoPoint>()
        var point = GeoPoint(lat, lon)
        out += point
        for (bearing in listOf(0.0, 90.0, 180.0, 270.0)) {
            repeat(perSide) {
                point = RouteMath.destination(point, stepM, bearing)
                out += point
            }
        }
        out[out.lastIndex] = out.first()
        return out
    }

    private fun thin(points: List<GeoPoint>, stepM: Double): List<GeoPoint> {
        val out = ArrayList<GeoPoint>()
        var previous = points.first()
        out += previous
        var accrued = 0.0
        for (point in points.drop(1)) {
            accrued += CoursePlan.metres(previous, point)
            previous = point
            if (accrued >= stepM) {
                out += point
                accrued = 0.0
            }
        }
        if (out.last() != points.last()) out += points.last()
        return out
    }
}
