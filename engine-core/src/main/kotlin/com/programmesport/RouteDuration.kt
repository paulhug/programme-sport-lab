package com.programmesport

import kotlin.math.roundToInt

/** An indicative moving time, never a safety assessment or a multi-day schedule.
 * Walking: Naismith's planning rule (4 km/h + 1 minute per 10 m climbed), with an
 * explicitly entered walking pace replacing the flat-ground assumption.
 * A flat running pace is not used when the climb term would be at least half of it,
 * nor when the geometry or the relief samples jump by more than 2 km. Road running
 * and cycling keep their pace marker and say that relief is excluded.
 * [decide] is the same formula, with stable causes. It does not invent a second time. */
object RouteDuration {
    data class Decision(val seconds: Int?, val causes: List<GeoCause>, val source: GeoSource)

    fun decide(route: RunningRoute, request: RouteRequest): Decision {
        require(route.travel == request.travel)
        val pace = RouteMath.pace(request)
        val gain = route.ascentM
        val broken = OutingFigures.tooBrokenForTime(route) &&
            (request.travel == TravelMode.WALK || (request.travel == TravelMode.RUN && request.mode != RunMode.ROAD))
        val hilly = request.mode in setOf(RunMode.TRAIL, RunMode.HILLS)
        val flat = pace?.let { route.distanceM / 1000 * it }
        val climb = gain?.times(OutingFigures.CLIMB_SECONDS_PER_METRE)
        val climbBesideFlat = request.travel == TravelMode.RUN && request.mode != RunMode.ROAD &&
            flat != null && climb != null && gain != null && gain > 0 &&
            climb >= flat * OutingFigures.CLIMB_SHARE_OF_FLAT
        val raw: Double? = when (request.travel) {
            TravelMode.WALK -> if (broken) null
            else gain?.let { route.distanceM / 1000 * (pace ?: 900.0) + it * OutingFigures.CLIMB_SECONDS_PER_METRE }
            TravelMode.RUN -> when {
                hilly && (gain == null || gain > 0) -> null
                broken || climbBesideFlat -> null
                else -> flat
            }
            TravelMode.BIKE -> pace?.let { route.distanceM / 1000 * it }
        }
        val causes = buildList {
            if (broken) add(GeoCause.GAP_OR_DISCONTINUITY)
            if (request.travel == TravelMode.WALK && gain == null) add(OutingFigures.elevationAbsence(route))
            if (request.travel == TravelMode.RUN && hilly && gain == null) add(OutingFigures.elevationAbsence(route))
            if (request.travel == TravelMode.RUN && hilly && gain != null && gain > 0) add(GeoCause.SLOPE_TOO_STEEP)
            if (climbBesideFlat) add(GeoCause.SLOPE_TOO_STEEP)
            if (request.travel != TravelMode.WALK && pace == null) add(GeoCause.PACE_OR_SPEED_ABSENT)
        }.distinct()
        val bounded = raw?.takeIf { it.isFinite() && it > 0 && it <= Int.MAX_VALUE }?.roundToInt()?.coerceAtLeast(1)
        val produced = bounded != null
        val withReliability = if (!produced) causes else causes + when {
            request.travel == TravelMode.WALK -> {
                val gap = OutingFigures.reliefGapM(route)
                val chord = OutingFigures.longChordM(route)
                val jump = if (route.travel == TravelMode.BIKE) OutingFigures.BROKEN_M else OutingFigures.FOOT_CHORD_M
                val measured = route.distanceM.isFinite() && route.distanceM > 0 && chord <= jump
                val tight = gain != null && gap != null && gap <= OutingFigures.LOOSE_M
                if (measured && tight) emptyList() else listOf(GeoCause.ARRIVAL_NOT_RELIABLE)
            }
            else -> listOf(GeoCause.RELIEF_EXCLUDED, GeoCause.ARRIVAL_NOT_RELIABLE)
        }
        val source = when {
            !produced -> GeoSource.NONE
            request.travel == TravelMode.BIKE -> GeoSource.ENTERED_SPEED
            request.travel == TravelMode.WALK && pace == null -> GeoSource.WALK_RULE
            else -> GeoSource.ENTERED_PACE
        }
        return Decision(bounded, withReliability.distinct(), source)
    }

    fun apply(route: RunningRoute, request: RouteRequest): RunningRoute {
        require(route.travel == request.travel)
        val pace = RouteMath.pace(request)
        val decision = decide(route, request)
        val gain = route.ascentM
        val broken = OutingFigures.tooBrokenForTime(route) &&
            (request.travel == TravelMode.WALK || (request.travel == TravelMode.RUN && request.mode != RunMode.ROAD))
        val hilly = request.mode in setOf(RunMode.TRAIL, RunMode.HILLS)
        val note = when (request.travel) {
            TravelMode.WALK -> {
                val basis = if (pace == null) "base indicative de 4 km/h" else "allure de marche saisie"
                when {
                    broken -> "Durée indicative non calculée : la géométrie ou le relief est trop discontinu."
                    gain == null -> "Durée indicative non calculée : le dénivelé reste inconnu."
                    else -> "Durée indicative de marche : $basis, plus 1 min par 10 m de montée. " +
                        "Pauses, descente, terrain technique, météo et charge non modélisés ; ce n’est pas un découpage en journées."
                }
            }
            TravelMode.RUN -> when {
                decision.seconds == null && pace != null && hilly && gain == null ->
                    "Durée indicative de course non calculée : le dénivelé reste inconnu et l’allure sur le plat ne suffit pas en trail."
                decision.seconds == null && broken ->
                    "Durée indicative de course non calculée : la géométrie ou le relief est trop discontinu."
                decision.seconds == null && pace != null && hilly && gain != null && gain > 0 ->
                    "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Pour un trek, choisissez Marche."
                decision.seconds == null && pace != null && gain != null && gain > 0 ->
                    "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour cette montée. Aucune allure de montagne n’est inventée."
                decision.seconds == null && hilly && gain == null ->
                    "Durée indicative de course non calculée : le dénivelé reste inconnu. Aucune allure de référence n'est saisie."
                decision.seconds == null && hilly && gain != null && gain > 0 ->
                    "Durée indicative de course non calculée : l’allure sur le plat ne suffit pas pour ce relief. Aucune allure de référence n'est saisie."
                decision.seconds == null ->
                    "Durée indicative de course non calculée : aucune allure de référence."
                else -> "Repère d’allure de course : distance × allure saisie, hors relief, difficulté et pauses ; ce n’est pas une durée de trek."
            }
            TravelMode.BIKE -> if (pace == null)
                "Durée indicative non calculée : aucune vitesse de référence."
            else
                "Repère de vitesse à vélo : hors relief, difficulté, circulation et pauses."
        }
        return route.copy(
            durationEstimateSeconds = decision.seconds,
            notes = route.notes.filterNot {
                it.startsWith("Durée indicative") || it.startsWith("Repère d’allure") || it.startsWith("Repère de vitesse")
            } + note,
        )
    }
}
