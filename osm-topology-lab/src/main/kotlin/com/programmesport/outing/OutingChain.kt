package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.ItineraryHold
import com.programmesport.OfflineCoverage
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * Raccord G47/G48. Ne calcule pas d'itinéraire, n'ouvre pas le GPS, ne télécharge rien.
 * Le contrôleur du produit reste seul à produire un tracé et à le proposer à [offer].
 */
class OutingChain(
    origin: GeoPoint,
    waypoints: List<RouteWaypoint>,
    shape: RouteShape,
    travel: TravelMode,
    sourceAvailable: Boolean = true,
) {
    val hold = ItineraryHold(origin, waypoints, shape, travel, sourceAvailable = sourceAvailable)

    fun offer(result: RunningRoute, token: Long): RunningRoute? = hold.offer(result, token)

    fun assess(
        geometry: RunningRoute?,
        archives: List<PmTiles> = emptyList(),
        today: LocalDate = LocalDate.parse("2026-10-17"),
    ): OfflinePreparation.Report = OfflinePreparation.assess(
        geometry, hold, openedArchives = archives, today = today,
    )
}

/**
 * Scénario complet sur des tracés déjà fournis. Aucun point n'est créé hors de ces tracés.
 */
object OutingChainScript {
    data class Result(
        val geometryKey: String,
        val editLeftNoCurrentTrace: Boolean,
        val staleTokenRejected: Boolean,
        val sameRouteRejectedWhileEdited: Boolean,
        val sameTraceAfterUndo: Boolean,
        val cancelKeepsTraceAndKillsToken: Boolean,
        val confirmedBeforeStart: Boolean,
        val gapKeptDistance: Boolean,
        val pauseKeptDistance: Boolean,
        val reachedEnd: Boolean,
        val signalGap: Boolean,
        val followRecordedM: Double,
        val planSegments: Int,
        val savedId: String,
        val reloadedId: String,
        val reloadedDistanceM: Double,
        val journalSamples: Int,
        val fileElapsedMs: Long,
        val liveElapsedMs: Long,
        val liveAscentM: Double?,
        val livePace: Double?,
        val recovery: RecordingRecovery.Report,
        val gpxFileOnly: Boolean,
        val gpxRealized: Boolean,
        val importedNotRecalculable: Boolean,
        val offline: OfflinePreparation.Report,
        val bikeOffline: OfflinePreparation.Report,
        val bikeMillis: Long,
        val loopCheckedM: Double,
        val loopCountedM: Double?,
    )

    fun run(
        root: File,
        routed: RunningRoute,
        bike: RunningRoute,
        archives: List<PmTiles>,
        today: LocalDate = LocalDate.parse("2026-10-17"),
    ): Result {
        require(routed.points.size >= 2 && routed.waypoints.isNotEmpty()) { "Tracé reçu incomplet" }
        val key = OfflineCoverage.geometryKey(routed)
        val chain = OutingChain(routed.origin, routed.waypoints, routed.shape, routed.travel)
        val launched = chain.hold.revision
        check(chain.offer(routed, launched) != null) { "Le contrôleur n'a pas publié le tracé reçu" }
        val last = routed.waypoints.last()
        val elsewhere = routed.points.firstOrNull { RouteMath.distance(it, last.point) > 50.0 }
            ?: error("Le tracé reçu n'a pas d'autre point")
        val change = chain.hold.replace(last.id, "point déjà reçu", elsewhere)
        val during = chain.assess(routed, archives, today)
        val editLeft = chain.hold.current() == null && !during.announceMapReady &&
            during.trace == OfflinePreparation.Trace.NOT_CURRENT
        val staleRejected = chain.offer(routed, launched) == null
        val sameRejected = chain.offer(routed, chain.hold.revision) == null && chain.hold.current() == null
        chain.hold.undo(change)
        val afterUndo = chain.hold.current()?.let { OfflineCoverage.geometryKey(it) == key } == true
        val inflight = chain.hold.revision
        chain.hold.cancel()
        val cancelKeeps = chain.offer(routed, inflight) == null &&
            chain.hold.current()?.let { OfflineCoverage.geometryKey(it) == key } == true

        val legs = routed.segments.ifEmpty { listOf(routed.points) }.filter { it.size >= 2 }
        check(legs.isNotEmpty())
        val plan = CoursePlan(
            routed.id, routed.name, OutdoorKind.HIKE,
            legs.mapIndexed { i, geometry -> Stage("leg-${i + 1}", StageRole.LINK, geometry) },
        )
        val planSegments = PlanAlignment.view(plan)?.segments?.size ?: 0
        val store = OutingStore(root)
        val cycle = OutingCycle(plan, ActivityRecorder(plan.id, plan.kind))
        cycle.confirmDeparture()
        val confirmedBeforeStart = cycle.phase == OutingCycle.Phase.CONFIRMED && cycle.recorder.phase == RecorderPhase.IDLE
        val leg = legs.first()
        check(leg.size >= 8) { "Tronçon reçu trop court" }
        var t = Instant.parse("2026-10-17T08:00:00Z")
        cycle.start(t, store)
        cycle.accept(leg[0].lat, leg[0].lon, t, 5.0, leg[0].elevation, store)
        var i = 1
        while (i < leg.size - 4 && cycle.recorder.summary().distanceM < 120.0) {
            t = t.plusSeconds(20)
            cycle.accept(leg[i].lat, leg[i].lon, t, 5.0, leg[i].elevation, store)
            i++
        }
        val beforeGap = cycle.recorder.summary().distanceM
        t = t.plusSeconds(45)
        val gap = cycle.accept(leg[i].lat, leg[i].lon, t, 5.0, leg[i].elevation, store)
        val gapKept = gap.use == SampleUse.GAP && kotlin.math.abs(cycle.recorder.summary().distanceM - beforeGap) < 0.001
        i++
        val beforePause = cycle.recorder.summary().distanceM
        t = t.plusSeconds(5)
        cycle.pause(t, store)
        val paused = cycle.accept(leg[i].lat, leg[i].lon, t, 5.0, leg[i].elevation, store)
        val pauseKept = paused.use == SampleUse.PAUSED && kotlin.math.abs(cycle.recorder.summary().distanceM - beforePause) < 0.001
        i++
        t = t.plusSeconds(10)
        cycle.resume(t, store)
        t = t.plusSeconds(20)
        cycle.accept(leg[i].lat, leg[i].lon, t, 5.0, leg[i].elevation, store)
        val follow = cycle.followUp()
        t = t.plusSeconds(2)
        val live = cycle.stop(t, store)
        cycle.save(store)
        val again = OutingStore(root)
        val loaded = checkNotNull(again.loadRecording(plan.id))
        val recovery = checkNotNull(again.recover(plan.id))
        val intake = GpxExchange.intake(cycle.exportGpx())
        val file = intake as? GpxIntake.FileOnly
        val imported = file?.track?.points?.takeIf { it.size >= 2 }?.let { pts ->
            RunningRoute(
                "gpx", "fichier", pts.first(), pts,
                pts.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }.coerceAtLeast(1.0),
                null, null, mode = RunMode.EASY, computedAt = 0, imported = true,
                closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED,
            )
        }
        val importedReport = imported?.let { OfflinePreparation.assess(it, today = today) }
        val offline = chain.assess(chain.hold.current(), archives, today)
        val startedBike = System.nanoTime()
        val bikeOffline = OfflinePreparation.assess(bike, openedArchives = archives, today = today)
        val bikeMillis = (System.nanoTime() - startedBike) / 1_000_000
        val loopGeom = leg.take(12).let { if (it.size >= 2) it else leg }
        val loop = CoursePlan("boucle", "boucle", OutdoorKind.HIKE, listOf(Stage("s", StageRole.LOOP, loopGeom, repeats = 4)))
        val once = checkNotNull(OfflinePreparation.storedOnce(loop))
        val loopReport = OfflinePreparation.assess(once, openedArchives = archives, repeats = 4, today = today)
        return Result(
            key,
            editLeft,
            staleRejected,
            sameRejected,
            afterUndo,
            cancelKeeps,
            confirmedBeforeStart,
            gapKept,
            pauseKept,
            follow.reachedEnd,
            follow.signalGap,
            follow.recordedM,
            planSegments,
            plan.id,
            loaded.id,
            loaded.distanceM,
            again.readJournal(plan.id).size,
            loaded.elapsedMs,
            live.elapsedMs,
            live.ascentM,
            live.paceSecondsPerKm,
            recovery,
            file != null,
            file?.realizedActivity == true,
            importedReport?.recalc == OfflinePreparation.Recalc.IMPORTED_NOT_RECALCULABLE,
            offline,
            bikeOffline,
            bikeMillis,
            loopReport.checkedLengthM,
            loop.distanceM,
        )
    }
}
