package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute

/**
 * Profil altimétrique par tronçon, aligné sur la distance de [RouteIndex].
 *
 * Source des altitudes, dans l'ordre : `elevationSegments[i]` (relief échantillonné par tronçon),
 * puis les altitudes portées par tous les points du tronçon, puis `elevationProfile` si l'itinéraire
 * n'a qu'un tronçon (ordre modifié par Grok 2027 : le profil est souvent un sous-échantillon). Un tronçon sans relief reste SANS relief : pas de zéro, pas d'interpolation
 * avec le voisin. D+ et D- suivent l'hystérésis de 3 m de `RouteMath.ascent` (vérifié par test).
 */
class RouteProfile(val index: RouteIndex) {
    data class Sample(val leg: Int, val distanceM: Double, val elevationM: Double, val point: GeoPoint)

    data class LegProfile(val leg: Int, val samples: List<Sample>) {
        val available get() = samples.size >= 2
    }

    data class Stats(
        val lengthM: Double,
        /** Null si au moins un tronçon n'a pas de relief : un total partiel ne se présente pas comme complet. */
        val ascentM: Double?,
        val descentM: Double?,
        val minElevationM: Double?,
        val maxElevationM: Double?,
        val legsWithoutRelief: List<Int>,
        /** Somme sur les seuls tronçons qui ont un relief, avec la liste de ceux qui en manquent. */
        val partialAscentM: Double?,
    )

    val legs: List<LegProfile> = index.legs.map { leg ->
        val route = index.route
        val source: List<GeoPoint> = route.elevationSegments.getOrNull(leg.index)?.takeIf { it.isNotEmpty() }
            // Altitudes portées par TOUS les points du tronçon : préférées à `elevationProfile`, qui n'en est
            // souvent qu'un sous-échantillon (BicycleRoutes : 180 points sur 210 km, ~1,2 km d'écart).
            ?: leg.points.takeIf { pts -> pts.size >= 2 && pts.all { it.elevation != null } }
            ?: route.elevationProfile.takeIf { index.legs.size == 1 && it.isNotEmpty() }
            ?: emptyList()
        // Points mêmes du tronçon : leur distance est connue exactement (pas de recherche, qui choisirait
        // le départ pour l'arrivée d'une boucle fermée).
        if (source === leg.points) return@map LegProfile(leg.index, leg.points.mapIndexed { k, p -> Sample(leg.index, leg.startM + leg.cumulative[k], p.elevation!!, p) })
        // Défaut corrigé (Grok, cycle C) : la recherche du point le plus proche plaçait les échantillons du RETOUR d'un
        // aller-retour sur l'aller (couverture ~50 %, D+ mêlant les deux sens). Les échantillons sont pris DANS L'ORDRE :
        // chaque échantillon est cherché à partir du précédent (égalité de coordonnées, sinon projection non régressive).
        var k0 = 0; var last = -1.0
        val samples = source.filter { it.elevation != null }.mapNotNull { p ->
            val k = (k0 until leg.points.size).firstOrNull { j -> leg.points[j].lat == p.lat && leg.points[j].lon == p.lon }
            val d = if (k != null) { k0 = k; leg.startM + leg.cumulative[k] }
                else index.locate(p, 30.0)?.takeIf { it.leg == leg.index && it.distanceM >= last }?.distanceM ?: return@mapNotNull null
            last = d
            Sample(leg.index, d, p.elevation!!, p)
        }
        LegProfile(leg.index, samples)
    }

    val stats: Stats by lazy {
        val missing = legs.filter { !it.available }.map { it.leg }
        val ascents = legs.filter { it.available }.map { hysteresis(it.samples.map { s -> s.elevationM }) }
        val elevations = legs.flatMap { it.samples.map { s -> s.elevationM } }
        Stats(
            lengthM = index.lengthM,
            ascentM = if (missing.isEmpty() && ascents.isNotEmpty()) ascents.sumOf { it.first } else null,
            descentM = if (missing.isEmpty() && ascents.isNotEmpty()) ascents.sumOf { it.second } else null,
            minElevationM = elevations.minOrNull(),
            maxElevationM = elevations.maxOrNull(),
            legsWithoutRelief = missing,
            partialAscentM = ascents.takeIf { it.isNotEmpty() }?.sumOf { it.first },
        )
    }

    /** Altitude à une distance donnée, interpolée entre deux échantillons DU MÊME tronçon ; sinon null. */
    fun elevationAt(distanceM: Double): Double? {
        val pos = index.pointAt(distanceM) ?: return null
        val samples = legs[pos.leg].samples
        if (samples.size < 2) return null
        if (distanceM < samples.first().distanceM - 1e-6 || distanceM > samples.last().distanceM + 1e-6) return null
        val k = samples.indexOfFirst { it.distanceM >= distanceM }.coerceAtLeast(1)
        val a = samples[k - 1]; val b = samples[k]
        val span = b.distanceM - a.distanceM
        return if (span <= 0) a.elevationM else a.elevationM + (b.elevationM - a.elevationM) * (distanceM - a.distanceM) / span
    }

    companion object {
        const val HYSTERESIS_M = 3.0

        /** (D+, D-) avec la même hystérésis que `RouteMath.ascent`. */
        fun hysteresis(z: List<Double>): Pair<Double, Double> {
            if (z.size < 2) return 0.0 to 0.0
            var anchor = z.first(); var up = 0.0; var down = 0.0
            z.drop(1).forEach { v ->
                if (v - anchor >= HYSTERESIS_M) { up += v - anchor; anchor = v }
                else if (anchor - v >= HYSTERESIS_M) { down += anchor - v; anchor = v }
            }
            return up to down
        }
    }
}
