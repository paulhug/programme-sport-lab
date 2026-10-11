package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import com.programmesport.OfflineMapGeometry
import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.RunMode

/**
 * Découpe d'un long tracé en plusieurs emprises hors ligne, chacune acceptée telle quelle par
 * `OfflineMapGeometry.area` (même marge, même plafond de 500 km²) : aucune règle de taille réinventée.
 * Les arêtes qui franchissent ±180° ne peuvent être couvertes par aucun `MapBounds` : elles sont rapportées,
 * jamais déclarées couvertes. Le téléchargement et le stockage restent à `OfflineMapService` (Work).
 */
object OfflineCorridor {
    data class Part(val bounds: MapBounds, val fromPoint: Int, val toPoint: Int)
    data class Plan(val parts: List<Part>, val uncrossableEdges: List<Int>)

    private fun sub(points: List<GeoPoint>) = RunningRoute("corridor", "corridor", points.first(), points,
        points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }.coerceAtLeast(1.0), null, null,
        mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK, imported = true)

    private fun fits(points: List<GeoPoint>, marginM: Int) = points.size >= 2 && runCatching { OfflineMapGeometry.area(sub(points), marginM) }.isSuccess

    fun plan(route: RunningRoute, marginM: Int): Plan {
        val pts = route.points
        require(pts.size >= 2)
        val parts = mutableListOf<Part>(); val uncrossable = mutableListOf<Int>()
        var start = 0
        while (start < pts.size - 1) {
            if (kotlin.math.abs(pts[start + 1].lon - pts[start].lon) > 180) { uncrossable += start; start++; continue }
            // Plus long préfixe acceptable (recherche par doublement puis dichotomie), sans franchir 180°.
            var limit = start + 1
            while (limit + 1 < pts.size && kotlin.math.abs(pts[limit + 1].lon - pts[limit].lon) <= 180) limit++
            var good = start + 1
            require(fits(pts.subList(start, good + 1), marginM)) { "Arête trop longue pour un paquet (point $start)" }
            var step = 1
            while (good + step <= limit && fits(pts.subList(start, good + step + 1), marginM)) { good += step; step *= 2 }
            var lo = good; var hi = minOf(good + step, limit + 1)
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (fits(pts.subList(start, mid + 1), marginM)) lo = mid else hi = mid }
            good = lo
            parts += Part(OfflineMapGeometry.area(sub(pts.subList(start, good + 1)), marginM), start, good)
            start = good // le dernier point est partagé : aucune arête orpheline
        }
        return Plan(parts, uncrossable)
    }

    /** Part des points du tracé contenus dans au moins une emprise (contrôle indépendant du découpage). */
    fun coveredFraction(route: RunningRoute, boxes: List<MapBounds>): Double =
        route.points.count { p -> boxes.any { b -> p.lat in b.south..b.north && p.lon in b.west..b.east } }.toDouble() / route.points.size
}
