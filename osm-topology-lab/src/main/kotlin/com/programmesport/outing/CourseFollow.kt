package com.programmesport.outing

import com.programmesport.GeoPoint

/**
 * Curseur sur un parcours déjà géométrisé. Le tracé réel n'est jamais recopié dans le parcours prévu.
 * Sans géométrie, le suivi refuse de s'inventer un chemin.
 *
 * La recherche reste dans une fenêtre autour du curseur. Un point proche du départ commun d'une boucle
 * ne termine pas le tour suivant : à égalité de distance, le passage attendu l'emporte sur l'extrémité.
 * Un aller-retour rebrousse la géométrie fournie ; aucun chemin retour n'est ajouté.
 */
class CourseFollow(val plan: CoursePlan) {
    data class Progress(
        val alongM: Double,
        val remainingM: Double?,
        val offsetM: Double?,
        val offRoute: Boolean,
        val finished: Boolean,
    )

    private val stages = plan.stages
    private var stageAt = 0
    private var repeatAt = 0
    private var segmentAt = 0
    private var along = 0.0
    private var offCount = 0
    private var progressInto = 0.0
    private var inbound = false
    var offRoute: Boolean = false
        private set

    fun update(lat: Double, lon: Double): Progress {
        val here = GeoPoint(lat, lon)
        check(here.valid())
        if (plan.pathAbsent || plan.distanceM == null) {
            return Progress(0.0, null, null, false, false)
        }
        val stage = stages.getOrNull(stageAt)
            ?: return Progress(plan.distanceM, 0.0, null, false, true)
        val best = nearest(stage.geometry, here)
        val off = best.offsetM > 50.0
        offCount = if (off) offCount + 1 else 0
        if (offCount >= 3) offRoute = true
        if (!off && best.offsetM < 25.0) offRoute = false
        if (!off) {
            val stageBase = plan.measures[stageAt].baseM ?: 0.0
            val into = best.alongOnStage
            val previous = progressInto
            val snapToFarEnd = !inbound && previous < 20.0 && into >= stageBase - 20.0 && stageBase > 40.0
            if (!snapToFarEnd) {
                segmentAt = best.segment
                along = traveled(stage, stageBase, into)
                progressInto = into
                when {
                    stage.role == StageRole.OUT_AND_BACK && !inbound && into >= stageBase - 20.0 -> {
                        inbound = true
                        progressInto = stageBase
                    }
                    stage.role == StageRole.OUT_AND_BACK && inbound && into <= 20.0 && previous > 25.0 -> advance(stage)
                    stage.role != StageRole.OUT_AND_BACK && into >= stageBase - 20.0 -> advance(stage)
                }
            }
        }
        val total = plan.distanceM
        val finished = stageAt >= stages.size
        return Progress(along, if (finished) 0.0 else (total - along).coerceAtLeast(0.0), best.offsetM, offRoute, finished)
    }

    private fun traveled(stage: Stage, stageBase: Double, into: Double): Double {
        val per = if (stage.role == StageRole.OUT_AND_BACK) stageBase * 2 else stageBase
        val onTrip = if (inbound) stageBase + (stageBase - into) else into
        return completedBefore(stageAt) + per * repeatAt + onTrip
    }

    private fun advance(stage: Stage) {
        val counted = plan.measures[stageAt].countedM ?: return
        repeatAt += 1
        segmentAt = 0
        progressInto = 0.0
        inbound = false
        if (repeatAt >= stage.repeats) {
            along = completedBefore(stageAt) + counted
            stageAt += 1
            repeatAt = 0
        }
    }

    private fun completedBefore(index: Int): Double {
        var sum = 0.0
        for (i in 0 until index) sum += plan.measures[i].countedM ?: 0.0
        return sum
    }

    private data class Hit(val segment: Int, val alongOnStage: Double, val offsetM: Double)

    private fun nearest(points: List<GeoPoint>, here: GeoPoint): Hit {
        if (points.size < 2) return Hit(0, 0.0, Double.POSITIVE_INFINITY)
        val from = (segmentAt - 8).coerceAtLeast(0)
        val to = (segmentAt + 8).coerceAtMost(points.lastIndex - 1)
        val hits = ArrayList<Hit>()
        var walked = 0.0
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val len = CoursePlan.metres(a, b)
            if (i in from..to && len > 0.0) {
                val bx = east(a, b)
                val by = north(a, b)
                val hx = east(a, here)
                val hy = north(a, here)
                val denom = bx * bx + by * by
                val t = if (denom == 0.0) 0.0 else ((hx * bx + hy * by) / denom).coerceIn(0.0, 1.0)
                val offset = kotlin.math.hypot(hx - t * bx, hy - t * by)
                hits += Hit(i, walked + t * len, offset)
            }
            walked += len
        }
        if (hits.isEmpty()) return Hit(segmentAt, progressInto, Double.POSITIVE_INFINITY)
        val expect = progressInto
        val near = hits.filter {
            it.offsetM <= 40.0 && it.alongOnStage >= expect - 40.0 && it.alongOnStage <= expect + 40.0
        }
        if (near.isNotEmpty()) {
            val bestOffset = near.minOf { it.offsetM }
            return near.filter { it.offsetM <= bestOffset + 8.0 }.minBy { kotlin.math.abs(it.alongOnStage - expect) }
        }
        return hits.minWith(compareBy<Hit> { it.offsetM }.thenByDescending { it.alongOnStage })
    }

    private fun east(origin: GeoPoint, point: GeoPoint): Double {
        var dLon = point.lon - origin.lon
        if (dLon > 180) dLon -= 360
        if (dLon < -180) dLon += 360
        return Math.toRadians(dLon) * kotlin.math.cos(Math.toRadians(origin.lat)) * 6_371_008.8
    }

    private fun north(origin: GeoPoint, point: GeoPoint): Double =
        Math.toRadians(point.lat - origin.lat) * 6_371_008.8
}
