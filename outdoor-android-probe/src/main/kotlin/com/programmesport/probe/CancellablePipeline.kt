package com.programmesport.probe

import com.programmesport.RouteFreshness
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.GpxImport
import com.programmesport.track.GpxReceivedTimes

/**
 * Enveloppe candidate de `OutdoorPipeline` pour un appel Android hors thread principal : annulation
 * coopérative entre étapes et garde de fraîcheur AVANT publication (un résultat calculé pour une demande
 * remplacée n'est jamais rendu). Le cycle de vie réel (ViewModel, RouteController) reste à Work.
 */
object CancellablePipeline {
    sealed interface Result {
        data class Done(val reports: List<OutdoorPipeline.Report>) : Result
        data object Cancelled : Result
        /** La demande a changé pendant le calcul : rien n'est publié. */
        data class Stale(val computedFor: String, val current: String) : Result
    }

    fun run(input: OutdoorPipeline.Input, isCancelled: () -> Boolean, currentFingerprint: () -> String?): Result {
        if (isCancelled()) return Result.Cancelled
        val routes = GpxImport.parse(input.gpx, input.importedAt.toEpochMilli())
        if (isCancelled()) return Result.Cancelled
        val times = GpxReceivedTimes.read(input.gpx, routes, input.importedAt)
        val reports = routes.map { r ->
            if (isCancelled()) return Result.Cancelled
            OutdoorPipeline.report(input.travel?.let { r.copy(travel = it) } ?: r, times.flags, input)
        }
        if (isCancelled()) return Result.Cancelled
        val now = currentFingerprint()
        val computed = reports.firstOrNull()?.fingerprint
        if (now != null && computed != null && now != computed) return Result.Stale(computed, now)
        return Result.Done(reports)
    }

    fun fingerprintOf(request: RouteFreshness.Request) = RouteFreshness.fingerprint(request)
}
