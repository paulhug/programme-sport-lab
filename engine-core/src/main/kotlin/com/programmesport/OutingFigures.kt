package com.programmesport

/**
 * Classe une distance, un dénivelé et une durée déjà calculés.
 * Ne crée ni point, ni pente, ni allure. Un nombre seul n'est pas une fiabilité.
 */
object OutingFigures {
    /** Même terme que la marche : 1 min pour 10 m montés. Ce n'est pas un modèle de course. */
    const val CLIMB_SECONDS_PER_METRE = 6.0

    /** Part du terme de montée à partir de laquelle l'allure de plat n'est plus une durée. */
    const val CLIMB_SHARE_OF_FLAT = 0.5

    /**
     * Au-delà, une corde ou deux altitudes ne justifient pas une durée.
     * Les réponses IGN conservées restent en dessous de 80 m entre sommets.
     */
    const val BROKEN_M = 2_000.0

    /** Au-delà, le profil existe mais il est trop lâche pour une estimation serrée. Même ordre que la fenêtre de pente. */
    const val LOOSE_M = 250.0

    /** Corde à pied au-delà de laquelle la distance reçue n'est plus un chemin démontré. Le vélo utilise [BROKEN_M]. */
    const val FOOT_CHORD_M = 500.0

    /** Écart entre deux tronçons encore compté comme une continuité. Au-delà, la somme ne le franchit pas. */
    const val JOIN_M = 10.0

    enum class Kind { MEASURED, JUSTIFIED_ESTIMATE, UNCERTAIN, NOT_CALCULABLE }

    data class Figure(
        val kind: Kind,
        val value: Double?,
        val textFr: String,
        /** Vide si la phrase historique n'a pas encore de cause typée. L'Experience lit cette liste, pas [textFr]. */
        val causes: List<GeoCause> = emptyList(),
    )

    data class Report(val distance: Figure, val ascent: Figure, val duration: Figure)

    fun tooBrokenForTime(route: RunningRoute): Boolean {
        if (longChordM(route) > BROKEN_M) return true
        val gap = reliefGapM(route)
        return gap != null && gap > BROKEN_M
    }

    /** Plus longue corde entre deux points consécutifs d'un même tronçon. */
    fun longChordM(route: RunningRoute): Double {
        var max = 0.0
        for (seg in RouteMath.segments(route)) {
            for ((a, b) in seg.zipWithNext()) max = maxOf(max, RouteMath.distance(a, b))
        }
        return max
    }

    /**
     * Plus grand écart, le long du tronçon, entre deux altitudes reçues.
     * Null s'il n'y a pas au moins une paire : l'espacement n'est alors pas vérifiable.
     */
    fun reliefGapM(route: RunningRoute): Double? {
        fun span(pts: List<GeoPoint>): Double? {
            var since = 0.0
            var max: Double? = null
            var prev = false
            for (i in pts.indices) {
                if (i > 0) since += RouteMath.distance(pts[i - 1], pts[i])
                if (pts[i].elevation != null) {
                    if (prev) max = maxOf(max ?: since, since)
                    prev = true
                    since = 0.0
                }
            }
            return max
        }
        val onPoints = RouteMath.segments(route).mapNotNull { span(it) }
        if (onPoints.isNotEmpty()) return onPoints.max()
        span(route.elevationProfile)?.let { return it }
        return route.elevationSegments.mapNotNull { span(it) }.maxOrNull()
    }

    /** Aucune altitude, ou des altitudes manquantes. Ne renvoie pas un zéro. */
    fun elevationAbsence(route: RunningRoute): GeoCause {
        val any = route.points.any { it.elevation != null } ||
            route.elevationProfile.any { it.elevation != null } ||
            route.elevationSegments.any { leg -> leg.any { it.elevation != null } }
        return if (any) GeoCause.ELEVATION_INCOMPLETE else GeoCause.ELEVATION_UNKNOWN
    }

    fun assess(route: RunningRoute): Report {
        val chord = longChordM(route)
        val jump = if (route.travel == TravelMode.BIKE) BROKEN_M else FOOT_CHORD_M
        val gaps = RouteMath.segments(route).zipWithNext().map { (a, b) ->
            RouteMath.distance(a.last(), b.first())
        }
        val distance = when {
            !route.distanceM.isFinite() || route.distanceM <= 0 ->
                Figure(Kind.NOT_CALCULABLE, null, "Distance non calculable.", listOf(GeoCause.GEOMETRY_INSUFFICIENT))
            chord > jump ->
                Figure(Kind.UNCERTAIN, route.distanceM,
                    "Somme des cordes reçues, dont une de ${chord.toInt()} m. Cette corde n'est pas un chemin démontré.",
                    listOf(if (chord > BROKEN_M) GeoCause.GAP_OR_DISCONTINUITY else GeoCause.GEOMETRY_INSUFFICIENT))
            else ->
                Figure(Kind.MEASURED, route.distanceM,
                    if (gaps.any { it > JOIN_M }) "Somme des tronçons reçus. Les écarts entre tronçons ne sont pas comptés."
                    else "Somme des segments reçus.")
        }
        val gap = reliefGapM(route)
        val ascent = when {
            route.ascentM == null ->
                Figure(Kind.NOT_CALCULABLE, null, "Dénivelé non calculé : altitudes absentes ou incomplètes.",
                    listOf(elevationAbsence(route)))
            gap == null ->
                Figure(Kind.UNCERTAIN, route.ascentM,
                    "Dénivelé fourni sans profil. L'espacement des altitudes n'est pas vérifiable.",
                    listOf(GeoCause.RELIEF_NOT_COMPARABLE))
            gap > BROKEN_M ->
                Figure(Kind.UNCERTAIN, route.ascentM,
                    "Altitudes séparées de ${gap.toInt()} m. Le total n'est pas le relief du chemin.",
                    listOf(GeoCause.GAP_OR_DISCONTINUITY))
            gap > LOOSE_M ->
                Figure(Kind.UNCERTAIN, route.ascentM,
                    "Altitudes espacées de ${gap.toInt()} m. Total utilisable, pas une estimation serrée.",
                    listOf(GeoCause.GEOMETRY_INSUFFICIENT))
            else ->
                Figure(Kind.JUSTIFIED_ESTIMATE, route.ascentM,
                    "Hystérésis de 3 m sur les altitudes reçues. Ce n'est pas un levé du sentier.")
        }
        val seconds = route.durationEstimateSeconds?.toDouble()
        val caresAboutBreak = route.travel == TravelMode.WALK ||
            (route.travel == TravelMode.RUN && route.mode != RunMode.ROAD)
        val durationCauses = buildList {
            if (seconds == null && tooBrokenForTime(route) && caresAboutBreak) add(GeoCause.GAP_OR_DISCONTINUITY)
            if (seconds == null && route.ascentM == null &&
                (route.travel == TravelMode.WALK || route.mode == RunMode.TRAIL || route.mode == RunMode.HILLS)
            ) add(elevationAbsence(route))
            if (seconds == null && route.travel == TravelMode.RUN &&
                (route.mode == RunMode.TRAIL || route.mode == RunMode.HILLS) &&
                (route.ascentM ?: 0.0) > 0
            ) add(GeoCause.SLOPE_TOO_STEEP)
            if (seconds != null && (route.travel == TravelMode.BIKE || route.mode == RunMode.ROAD || route.travel == TravelMode.RUN))
                add(GeoCause.RELIEF_EXCLUDED)
            if (seconds != null && route.travel == TravelMode.WALK &&
                !(ascent.kind == Kind.JUSTIFIED_ESTIMATE && distance.kind == Kind.MEASURED)
            ) add(GeoCause.ARRIVAL_NOT_RELIABLE)
            if (seconds != null && (route.travel == TravelMode.BIKE || route.mode == RunMode.ROAD || route.travel == TravelMode.RUN))
                add(GeoCause.ARRIVAL_NOT_RELIABLE)
        }
        val duration = when {
            seconds == null ->
                Figure(Kind.NOT_CALCULABLE, null,
                    route.notes.firstOrNull { it.startsWith("Durée indicative") || it.startsWith("Repère") }
                        ?: "Durée non calculée.",
                    durationCauses)
            route.travel == TravelMode.WALK && ascent.kind == Kind.JUSTIFIED_ESTIMATE && distance.kind == Kind.MEASURED ->
                Figure(Kind.JUSTIFIED_ESTIMATE, seconds,
                    "Règle de marche : 4 km/h ou allure saisie, plus 1 min par 10 m montés. Pauses, descente, terrain, météo et charge non modélisés.",
                    durationCauses)
            route.travel == TravelMode.BIKE || route.mode == RunMode.ROAD ->
                Figure(Kind.UNCERTAIN, seconds,
                    "Repère distance × vitesse ou allure, hors relief. Ce n'est pas une durée de montagne.",
                    durationCauses)
            route.travel == TravelMode.WALK ->
                Figure(Kind.UNCERTAIN, seconds,
                    "Règle de marche appliquée à un relief ou une distance qui n'est pas serré. À ne pas lire comme une heure d'arrivée.",
                    durationCauses)
            else ->
                Figure(Kind.UNCERTAIN, seconds,
                    "Repère d'allure sur le plat. La montée, si elle existe, n'est pas dans ce nombre.",
                    durationCauses)
        }
        return Report(distance, ascent, duration)
    }
}
