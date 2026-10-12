package com.programmesport.outing

import com.programmesport.GeoPoint

/**
 * Suivi d'un parcours déjà géométrisé. Le tracé réel n'est jamais recopié dans le parcours prévu.
 * Sans géométrie, le suivi refuse de s'inventer un chemin.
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
        val best = nearest(stage.geometry, here, segmentAt)
        val off = best.offsetM > 50.0
        offCount = if (off) offCount + 1 else 0
        if (offCount >= 3) offRoute = true
        if (!off && best.offsetM < 25.0) offRoute = false
        if (!off) {
            segmentAt = best.segment
            val stageBase = plan.measures[stageAt].baseM ?: 0.0
            val into = best.alongOnStage
            along = completedBefore(stageAt) + stageBase * repeatAt + into
            if (into >= stageBase - 20.0) advance(stage)
        }
        val total = plan.distanceM
        val finished = stageAt >= stages.size
        return Progress(along, if (finished) 0.0 else total - along, best.offsetM, offRoute, finished)
    }

    private fun advance(stage: Stage) {
        val base = plan.measures[stageAt].baseM ?: return
        val repeats = if (stage.role == StageRole.OUT_AND_BACK) stage.repeats * 2 else stage.repeats
        repeatAt += 1
        segmentAt = 0
        if (repeatAt >= repeats) {
            along = completedBefore(stageAt) + base * repeats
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

    private fun nearest(points: List<GeoPoint>, here: GeoPoint, cursor: Int): Hit {
        if (points.size < 2) return Hit(0, 0.0, Double.POSITIVE_INFINITY)
        var from = (cursor - 8).coerceAtLeast(0)
        var to = (cursor + 8).coerceAtMost(points.lastIndex - 1)
        var hit = search(points, here, from, to)
        if (hit.offsetM > 40.0) hit = search(points, here, 0, points.lastIndex - 1)
        return hit
    }

    private fun search(points: List<GeoPoint>, here: GeoPoint, from: Int, to: Int): Hit {
        var best = Hit(from, 0.0, Double.POSITIVE_INFINITY)
        var walked = 0.0
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val len = CoursePlan.metres(a, b)
            if (i in from..to && len > 0.0) {
                val ax = 0.0
                val ay = 0.0
                val bx = east(a, b)
                val by = north(a, b)
                val hx = east(a, here)
                val hy = north(a, here)
                val t = ((hx * bx + hy * by) / (bx * bx + by * by)).coerceIn(0.0, 1.0)
                val px = ax + t * bx
                val py = ay + t * by
                val offset = kotlin.math.hypot(hx - px, hy - py)
                if (offset < best.offsetM) best = Hit(i, walked + t * len, offset)
            }
            walked += len
        }
        return best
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
