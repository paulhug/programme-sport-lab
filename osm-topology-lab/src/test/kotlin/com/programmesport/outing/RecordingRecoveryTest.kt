package com.programmesport.outing

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La reprise ne complète ni une pause, ni un trou, ni une altitude absente. */
class RecordingRecoveryTest {
    @Test
    fun `deux points horodates - allure et denivele repris, vitesse instantanee inconnue`() {
        val rec = ActivityRecorder("a", OutdoorKind.HIKE)
        val start = Instant.parse("2026-10-17T08:00:00Z")
        rec.start(start)
        rec.accept(45.0, 6.0, start, 5.0, 100.0)
        rec.accept(45.0005, 6.0, start.plusSeconds(20), 5.0, 112.0)
        val stop = start.plusSeconds(22)
        val live = rec.stop(stop)
        val report = RecordingRecovery.from(live, listOf(
            OutingMark(OutingMarkKind.START, start.toEpochMilli()),
            OutingMark(OutingMarkKind.STOP, stop.toEpochMilli()),
        ))
        assertEquals(live.distanceM, report.distanceM, 0.001)
        assertEquals(live.movingMs, report.movingMs)
        assertEquals(live.elapsedMs, report.elapsedMs)
        assertEquals(live.averageSpeedMps!!, report.averageSpeedMps!!, 1e-9)
        assertEquals(live.ascentM!!, report.ascentM!!, 0.001)
        assertEquals(false, report.elevationPartial)
        assertNull(report.instantSpeedMps)
        assertTrue(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL in report.gaps)
        assertTrue(RecordingRecovery.Gap.ELAPSED_NOT_IN_JOURNAL !in report.gaps)
        assertTrue(RecordingRecovery.Gap.CLIMB_REPLAY_DISAGREES !in report.gaps)
    }

    @Test
    fun `sans depart ni arret ecrits - la duree reste inconnue, pas zero`() {
        val rec = ActivityRecorder("b", OutdoorKind.WALK)
        rec.start(Instant.EPOCH)
        rec.accept(45.0, 6.0, Instant.EPOCH, 5.0, null)
        rec.accept(45.0004, 6.0, Instant.ofEpochMilli(20_000), 5.0, null)
        val live = rec.stop(Instant.ofEpochMilli(21_000))
        val report = RecordingRecovery.from(live)
        assertNull(report.elapsedMs)
        assertTrue(RecordingRecovery.Gap.ELAPSED_NOT_IN_JOURNAL in report.gaps)
        assertNull(report.ascentM)
        assertEquals(true, report.elevationPartial)
        assertEquals(live.movingMs, report.movingMs)
    }

    @Test
    fun `pause sans echantillon - la distance du fichier reste, le denivele non rejoue`() {
        val rec = ActivityRecorder("c", OutdoorKind.HIKE)
        rec.start(Instant.EPOCH)
        rec.accept(45.0, 6.0, Instant.EPOCH, 5.0, 100.0)
        rec.accept(45.0004, 6.0, Instant.ofEpochMilli(20_000), 5.0, 108.0)
        rec.pause(Instant.ofEpochMilli(22_000))
        rec.resume(Instant.ofEpochMilli(90_000))
        rec.accept(45.0008, 6.0, Instant.ofEpochMilli(100_000), 5.0, 140.0)
        val live = rec.stop(Instant.ofEpochMilli(102_000))
        val report = RecordingRecovery.from(live, listOf(
            OutingMark(OutingMarkKind.START, 0),
            OutingMark(OutingMarkKind.PAUSE, 22_000),
            OutingMark(OutingMarkKind.RESUME, 90_000),
            OutingMark(OutingMarkKind.STOP, 102_000),
        ))
        assertEquals(live.distanceM, report.distanceM, 0.001)
        assertEquals(102_000L, report.elapsedMs)
        assertTrue(report.movingMs < 90_000)
        assertNull(report.ascentM)
        assertNull(report.descentM)
        assertNull(report.elevationPartial)
        assertTrue(RecordingRecovery.Gap.CLIMB_REPLAY_DISAGREES in report.gaps)
    }

    @Test
    fun `velo - pas d allure de course, et le fichier relu ne fabrique pas l horloge`() {
        val rec = ActivityRecorder("v", OutdoorKind.BIKE)
        rec.start(Instant.EPOCH)
        rec.accept(48.85, 2.35, Instant.EPOCH, 5.0, 40.0)
        rec.accept(48.852, 2.35, Instant.ofEpochMilli(10_000), 5.0, 41.0)
        val live = rec.stop(Instant.ofEpochMilli(12_000))
        val root = java.nio.file.Files.createTempDirectory("rec").toFile()
        val store = OutingStore(root)
        store.saveRecording(live)
        store.appendMark("v", OutingMark(OutingMarkKind.START, 0))
        store.appendMark("v", OutingMark(OutingMarkKind.STOP, 12_000))
        val file = store.loadRecording("v")!!
        assertEquals(0L, file.elapsedMs)
        assertNull(file.ascentM)
        val report = store.recover("v")!!
        assertEquals(12_000L, report.elapsedMs)
        assertNull(report.paceSecondsPerKm)
        assertEquals(live.distanceM, report.distanceM, 0.001)
        assertEquals(live.ascentM!!, report.ascentM!!, 0.001)
    }
}
