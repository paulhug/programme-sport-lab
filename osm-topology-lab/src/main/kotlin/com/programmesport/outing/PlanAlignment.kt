package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.RouteShape
import com.programmesport.TravelMode

/**
 * Vue d'alignement d'un [CoursePlan]. Chaque tour, chaque retour et chaque tronçon est la géométrie
 * déjà reçue. Deux tronçons distants de plus d'un mètre restent séparés : aucune corde n'est ajoutée.
 * Le plan stocké n'est pas modifié.
 */
object PlanAlignment {
    fun view(plan: CoursePlan): RunningRoute? {
        if (plan.pathAbsent || plan.stages.isEmpty()) return null
        val pieces = ArrayList<List<GeoPoint>>()
        for (stage in plan.stages) {
            if (stage.geometry.size < 2) return null
            when (stage.role) {
                StageRole.OUT_AND_BACK -> repeat(stage.repeats) {
                    append(pieces, stage.geometry)
                    append(pieces, stage.geometry.asReversed())
                }
                StageRole.LINK, StageRole.LOOP -> repeat(stage.repeats) { append(pieces, stage.geometry) }
            }
        }
        if (pieces.isEmpty()) return null
        val origin = pieces.first().first()
        return RunningRoute(
            id = plan.id,
            name = plan.name,
            origin = origin,
            points = pieces.first(),
            distanceM = plan.distanceM ?: 0.0,
            requestedDistanceM = null,
            durationEstimateSeconds = null,
            mode = RunMode.EASY,
            computedAt = 0,
            segments = pieces,
            imported = true,
            closed = false,
            travel = TravelMode.RUN,
            shape = RouteShape.ORDERED,
            source = "geometrie-recue",
        )
    }

    private fun append(pieces: MutableList<List<GeoPoint>>, geometry: List<GeoPoint>) {
        val previous = pieces.lastOrNull()
        if (previous != null && CoursePlan.metres(previous.last(), geometry.first()) < 1.0) {
            pieces[pieces.lastIndex] = previous + geometry.drop(1)
        } else {
            pieces += geometry
        }
    }
}
