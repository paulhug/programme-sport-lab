package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.track.TrackAlignment
import java.time.Instant

/**
 * Cycle d'une sortie dont le parcours a déjà une géométrie.
 * Confirmer le départ ne démarre pas l'enregistrement. L'enregistrement ne crée pas de position.
 * La distance enregistrée et la progression sur le parcours restent deux mesures.
 */
class OutingCycle(val plan: CoursePlan, val recorder: ActivityRecorder) {
    enum class Phase { DRAFT, CONFIRMED, RECORDING, PAUSED, STOPPED }

    data class FollowUp(
        val recordedM: Double,
        val alongM: Double?,
        val coveredM: Double?,
        val plannedM: Double?,
        val offRoute: Boolean,
        val skipped: Boolean,
        val signalGap: Boolean,
        val ambiguous: Boolean,
        val backtrack: Boolean,
        /** Vrai seulement si l'extrémité est atteinte sans raccourci ni trou qui y saute. */
        val reachedEnd: Boolean,
    )

    var phase: Phase = Phase.DRAFT
        private set

    private val observed = ArrayList<GeoPoint>()
    private val times = ArrayList<Instant?>()

    fun confirmDeparture() {
        check(phase == Phase.DRAFT) { "Départ déjà confirmé" }
        check(!plan.pathAbsent && plan.distanceM != null) { "Parcours sans géométrie : départ non confirmé" }
        phase = Phase.CONFIRMED
    }

    fun start(at: Instant, journal: OutingStore? = null) {
        check(phase == Phase.CONFIRMED) { "Enregistrement refusé tant que le départ n'est pas confirmé" }
        recorder.start(at)
        journal?.appendMark(recorder.id, OutingMark(OutingMarkKind.START, at.toEpochMilli()))
        phase = Phase.RECORDING
    }

    fun accept(lat: Double, lon: Double, time: Instant, accuracyM: Double?, elevationM: Double?, journal: OutingStore? = null): GpsSample {
        check(phase == Phase.RECORDING || phase == Phase.PAUSED)
        val sample = recorder.accept(lat, lon, time, accuracyM, elevationM)
        journal?.appendJournal(recorder.id, sample)
        if (sample.use == SampleUse.ACCEPTED || sample.use == SampleUse.STILL || sample.use == SampleUse.GAP) {
            observed += GeoPoint(lat, lon, elevationM)
            times += time
        }
        return sample
    }

    fun pause(at: Instant, journal: OutingStore? = null) {
        recorder.pause(at)
        journal?.appendMark(recorder.id, OutingMark(OutingMarkKind.PAUSE, at.toEpochMilli()))
        phase = Phase.PAUSED
    }

    fun resume(at: Instant, journal: OutingStore? = null) {
        recorder.resume(at)
        journal?.appendMark(recorder.id, OutingMark(OutingMarkKind.RESUME, at.toEpochMilli()))
        phase = Phase.RECORDING
    }

    fun stop(at: Instant, journal: OutingStore? = null): RecordingSummary {
        val summary = recorder.stop(at)
        journal?.appendMark(recorder.id, OutingMark(OutingMarkKind.STOP, at.toEpochMilli()))
        phase = Phase.STOPPED
        return summary
    }

    fun save(store: OutingStore) {
        check(phase == Phase.STOPPED)
        store.savePlan(plan)
        store.saveRecording(recorder.summary())
    }

    /** Rejoue le journal brut. Ne comble pas un trou : [ActivityRecorder.restore] ignore la corde après un GAP ou une pause. */
    fun restoreJournal(store: OutingStore): Boolean {
        check(phase == Phase.DRAFT)
        val saved = store.readJournal(recorder.id)
        if (saved.isEmpty()) return false
        recorder.restore(saved, RecorderPhase.RECORDING)
        saved.forEach { sample ->
            if (sample.use == SampleUse.ACCEPTED || sample.use == SampleUse.STILL || sample.use == SampleUse.GAP) {
                observed += GeoPoint(sample.lat, sample.lon, sample.elevationM)
                times += Instant.ofEpochMilli(sample.timeMs)
            }
        }
        phase = Phase.RECORDING
        return true
    }

    fun followUp(): FollowUp {
        val recorded = recorder.summary().distanceM
        val route = PlanAlignment.view(plan)
            ?: return FollowUp(recorded, null, null, null, false, false, false, false, false, false)
        if (observed.isEmpty()) {
            return FollowUp(recorded, null, 0.0, plan.distanceM, false, false, false, false, false, false)
        }
        val aligned = TrackAlignment.align(route, observed, times = times)
        val last = aligned.alongM.lastOrNull { it != null }
        val planned = aligned.plannedLengthM
        val skippedToEnd = aligned.events.any { event ->
            event.kind == TrackAlignment.Kind.SKIPPED && (event.toM ?: 0.0) >= planned - 30.0
        }
        val gapToEnd = aligned.events.any { event ->
            event.kind == TrackAlignment.Kind.SIGNAL_GAP && (event.toM ?: 0.0) >= planned - 30.0
        }
        val atEnd = last != null && planned > 0.0 && last >= planned - 30.0
        return FollowUp(
            recordedM = recorded,
            alongM = last,
            coveredM = aligned.coveredFraction * planned,
            plannedM = planned,
            offRoute = aligned.alongM.lastOrNull() == null || aligned.events.any { it.kind == TrackAlignment.Kind.OFF_ROUTE },
            skipped = aligned.events.any { it.kind == TrackAlignment.Kind.SKIPPED },
            signalGap = aligned.events.any { it.kind == TrackAlignment.Kind.SIGNAL_GAP },
            ambiguous = aligned.events.any { it.kind == TrackAlignment.Kind.AMBIGUOUS_START },
            backtrack = aligned.events.any { it.kind == TrackAlignment.Kind.BACKTRACK },
            reachedEnd = atEnd && !skippedToEnd && !gapToEnd,
        )
    }

    fun exportGpx(): String {
        check(phase == Phase.STOPPED)
        return GpxExchange.write(recorder.summary().samples)
    }
}
