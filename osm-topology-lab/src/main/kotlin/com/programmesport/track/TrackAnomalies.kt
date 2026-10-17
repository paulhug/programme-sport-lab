package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import com.programmesport.TravelMode

/**
 * Points disparates d'une trace reçue (mandat §3.A « points disparates », §3.D traces incomplètes) :
 * SIGNALE, ne répare jamais (aucun point retiré, déplacé ni interpolé). Chaque constat porte le tronçon,
 * l'indice du point et la distance cumulée depuis le départ. Les seuils sont des paramètres explicites.
 */
object TrackAnomalies {
    enum class Kind {
        /** Saut entre deux points consécutifs d'un même tronçon au-delà du seuil : géométrie manquante. */
        JUMP,
        /** Points consécutifs identiques (même position). */
        DUPLICATE,
        /** Aller-retour isolé A→B→C avec B très loin et C proche de A : point aberrant probable. */
        SPIKE,
        /** Variation d'altitude impossible à pied/vélo entre points rapprochés (> [Limits.maxGradePercent]). */
        ELEVATION_SPIKE,
        /** Écart entre la fin d'un tronçon et le début du suivant (jamais recollé). */
        SEGMENT_GAP,
    }

    data class Finding(val kind: Kind, val segment: Int, val index: Int, val atM: Double, val valueM: Double)

    data class Limits(val maxJumpM: Double, val spikeM: Double = 200.0, val maxGradePercent: Double = 150.0, val minRunForGradeM: Double = 5.0) {
        init { require(maxJumpM > 0 && spikeM > 0 && maxGradePercent > 0) }
    }

    /** Seuils par défaut : saut > 500 m à pied/course, > 2 km à vélo (paramètres, pas des vérités). */
    fun defaults(travel: TravelMode) = Limits(if (travel == TravelMode.BIKE) 2_000.0 else 500.0)

    fun check(route: RunningRoute, limits: Limits = defaults(route.travel)): List<Finding> {
        val out = mutableListOf<Finding>()
        var along = 0.0
        val segs = RouteMath.segments(route)
        segs.forEachIndexed { s, pts ->
            if (s > 0) {
                val gap = RouteMath.distance(segs[s - 1].last(), pts.first())
                if (gap > 0) out += Finding(Kind.SEGMENT_GAP, s, 0, along, gap)
            }
            for (i in 1 until pts.size) {
                val a = pts[i - 1]; val b = pts[i]
                val d = RouteMath.distance(a, b)
                if (d == 0.0) out += Finding(Kind.DUPLICATE, s, i, along, 0.0)
                if (d > limits.maxJumpM) out += Finding(Kind.JUMP, s, i, along, d)
                if (i + 1 < pts.size) {
                    val c = pts[i + 1]
                    val bc = RouteMath.distance(b, c); val ac = RouteMath.distance(a, c)
                    if (d > limits.spikeM && bc > limits.spikeM && ac < 0.2 * minOf(d, bc)) out += Finding(Kind.SPIKE, s, i, along + d, minOf(d, bc))
                }
                val za = a.elevation; val zb = b.elevation
                if (za != null && zb != null && d >= limits.minRunForGradeM && kotlin.math.abs(zb - za) / d * 100 > limits.maxGradePercent)
                    out += Finding(Kind.ELEVATION_SPIKE, s, i, along, zb - za)
                along += d
            }
        }
        return out
    }

}
