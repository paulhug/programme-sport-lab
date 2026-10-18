package com.programmesport.outing

import com.programmesport.GeoCause
import com.programmesport.GeoPoint
import com.programmesport.GeoSource
import com.programmesport.OutingFigures
import com.programmesport.RouteDuration
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunningRoute
import com.programmesport.offline.OfflinePreparation

/**
 * Lecture typée des décisions déjà prises par [OutingFigures], [RouteDuration], [RoadbookSheet],
 * [OfflinePreparation] et [com.programmesport.compare.RouteComparison].
 * Aucun second calcul de distance, de pente ou d'heure. L'objet reçu n'est pas modifié.
 * Une valeur inconnue est null, jamais zéro.
 */
object GeoFidelity {
    enum class Display { MEASURED, ESTIMATED, UNKNOWN }

    data class Value(
        val amount: Double?,
        val display: Display,
        /** Vrai seulement pour une mesure ou une estimation justifiée, sans cause qui l'empêche. */
        val reliable: Boolean,
        val causes: List<GeoCause>,
        val source: GeoSource,
        /** Secours stable. L'Experience affiche à partir de [causes], pas en analysant cette phrase. */
        val plainFr: String,
    ) {
        val canDisplay: Boolean get() = display != Display.UNKNOWN && amount != null

        init {
            if (display == Display.UNKNOWN) require(amount == null) { "Une valeur inconnue n'est pas un nombre." }
            if (amount == null) require(display == Display.UNKNOWN)
            if (amount != null) require(amount.isFinite() && amount >= 0.0)
        }
    }

    data class RouteReading(
        val distance: Value,
        val ascent: Value,
        val duration: Value,
        /** Le relief peut servir à une estimation serrée. Un total incertain ne suffit pas. */
        val reliefUsable: Boolean,
        /** Le relief est entré dans la durée affichée. */
        val reliefInDuration: Boolean,
        /** Heure limite de départ : seulement une durée justifiée. */
        val deadlineAllowed: Boolean,
        val segmentsContinuous: Boolean,
        val continuityCauses: List<GeoCause>,
        /** Null si aucune lecture de carte n'a été fournie. */
        val offlineMapReady: Boolean?,
        val offlineCauses: List<GeoCause>,
        /** Un classement de voie n'est jamais une garantie de sécurité. */
        val guaranteedSafe: Boolean,
    ) {
        init {
            require(!guaranteedSafe)
        }
    }

    data class StageReading(
        val id: String,
        val justified: Boolean,
        /** Null si l'heure n'est pas justifiée, même si le roadbook a enchaîné une heure incertaine. */
        val arriveUtcMillis: Long?,
        val causes: List<GeoCause>,
    ) {
        init {
            if (!justified) require(arriveUtcMillis == null)
        }
    }

    data class WeightReading(
        val shownFirst: String,
        val shorterIsFirst: Boolean,
        val recommended: Nothing?,
        val guaranteedSafe: Boolean,
        val orderIsAChoice: Boolean,
        /** Null s'il n'y a pas deux géométries à comparer. */
        val reliefComparable: Boolean?,
        val causes: List<GeoCause>,
    ) {
        init {
            require(!guaranteedSafe && !orderIsAChoice)
        }
    }

    fun route(
        route: RunningRoute,
        request: RouteRequest? = null,
        offline: OfflinePreparation.Report? = null,
    ): RouteReading {
        val filled = route.withAscentFromProfile()
        val timed = if (request == null) filled else RouteDuration.apply(filled, request)
        val plan = OutdoorUse.plan(timed)
        val decision = request?.let { RouteDuration.decide(filled, it) }
        val durationCauses = decision?.causes ?: plan.duration.causes
        val durationSource = decision?.source ?: GeoSource.NONE
        val distance = valueOf(plan.distance, plan.distance.causes, GeoSource.RECEIVED_GEOMETRY, ::distancePlain)
        val ascentSource = when {
            plan.ascent.kind == OutingFigures.Kind.NOT_CALCULABLE -> GeoSource.NONE
            OutingFigures.reliefGapM(timed) == null -> GeoSource.PROVIDER_TOTAL
            else -> GeoSource.RECEIVED_PROFILE
        }
        val ascent = valueOf(plan.ascent, plan.ascent.causes, ascentSource, ::ascentPlain)
        val duration = valueOf(plan.duration, durationCauses, durationSource, ::durationPlain)
        val mapReady = offline?.announceMapReady
        val offlineCauses = if (offline != null && offline.trace == OfflinePreparation.Trace.ON_DEVICE && mapReady == false)
            listOf(GeoCause.OFFLINE_MAP_ABSENT) else emptyList()
        val continuity = continuityOf(timed)
        return RouteReading(
            distance = distance,
            ascent = ascent,
            duration = duration,
            reliefUsable = ascent.reliable,
            reliefInDuration = duration.reliable && GeoCause.RELIEF_EXCLUDED !in duration.causes,
            deadlineAllowed = plan.duration.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE && duration.reliable,
            segmentsContinuous = continuity.first,
            continuityCauses = continuity.second,
            offlineMapReady = mapReady,
            offlineCauses = offlineCauses,
            guaranteedSafe = false,
        )
    }

    fun stages(sheet: RoadbookSheet.Sheet): List<StageReading> {
        var open = true
        val blocked = ArrayList<GeoCause>()
        return sheet.points.mapIndexed { i, point ->
            if (i > 0) {
                val moving = sheet.legs.getOrNull(i - 1)?.moving
                val legOk = moving != null &&
                    moving.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE &&
                    moving.value != null
                if (!legOk) {
                    open = false
                    val extra = moving?.causes?.takeIf { it.isNotEmpty() } ?: listOf(GeoCause.ARRIVAL_NOT_RELIABLE)
                    blocked += extra
                }
            }
            val justified = open && point.arriveUtcMillis != null
            val causes = if (justified) emptyList() else (blocked + GeoCause.ARRIVAL_NOT_RELIABLE).distinct()
            if (point.role == Roadbook.Role.PAUSE && point.leaveUtcMillis == null) open = false
            StageReading(point.id, justified, if (justified) point.arriveUtcMillis else null, causes)
        }
    }

    fun weighing(weighing: OutdoorUse.Weighing): WeightReading {
        val facts = weighing.comparison?.facts
        val comparable = facts?.let { rows -> rows.all { it.ascentM != null } }
        val causes = if (comparable == false) listOf(GeoCause.RELIEF_NOT_COMPARABLE) else emptyList()
        return WeightReading(
            shownFirst = weighing.shownFirst,
            shorterIsFirst = weighing.shorterIsFirst,
            recommended = null,
            guaranteedSafe = false,
            orderIsAChoice = false,
            reliefComparable = comparable,
            causes = causes,
        )
    }

    /** Deux géométries déjà reçues. Un écart au-delà de [OutingFigures.JOIN_M] n'est pas continu, et n'est pas comblé. */
    fun continuous(before: List<GeoPoint>, after: List<GeoPoint>): Boolean {
        if (before.size < 2 || after.size < 2) return false
        return RouteMath.distance(before.last(), after.first()) <= OutingFigures.JOIN_M
    }

    private fun continuityOf(route: RunningRoute): Pair<Boolean, List<GeoCause>> {
        val segs = RouteMath.segments(route)
        if (segs.isEmpty() || segs.any { it.size < 2 }) return false to listOf(GeoCause.GEOMETRY_INSUFFICIENT)
        val jump = if (route.travel == com.programmesport.TravelMode.BIKE) OutingFigures.BROKEN_M else OutingFigures.FOOT_CHORD_M
        val chord = OutingFigures.longChordM(route)
        val joined = segs.zipWithNext().all { (a, b) -> RouteMath.distance(a.last(), b.first()) <= OutingFigures.JOIN_M }
        val causes = buildList {
            if (!joined || chord > OutingFigures.BROKEN_M) add(GeoCause.GAP_OR_DISCONTINUITY)
            else if (chord > jump) add(GeoCause.GEOMETRY_INSUFFICIENT)
        }
        return causes.isEmpty() to causes
    }

    private fun valueOf(
        figure: OutingFigures.Figure,
        causes: List<GeoCause>,
        source: GeoSource,
        plain: (OutingFigures.Figure, List<GeoCause>) -> String,
    ): Value {
        val amount = figure.value
        if (figure.kind == OutingFigures.Kind.NOT_CALCULABLE || amount == null || !amount.isFinite()) {
            return Value(null, Display.UNKNOWN, false, causes, GeoSource.NONE, plain(figure, causes))
        }
        val blocking = causes.any {
            it == GeoCause.GAP_OR_DISCONTINUITY || it == GeoCause.GEOMETRY_INSUFFICIENT ||
                it == GeoCause.RELIEF_NOT_COMPARABLE || it == GeoCause.RELIEF_EXCLUDED ||
                it == GeoCause.ARRIVAL_NOT_RELIABLE || it == GeoCause.ELEVATION_INCOMPLETE ||
                it == GeoCause.SLOPE_TOO_STEEP
        }
        val reliable = !blocking && (figure.kind == OutingFigures.Kind.MEASURED || figure.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE)
        val display = if (figure.kind == OutingFigures.Kind.MEASURED) Display.MEASURED else Display.ESTIMATED
        return Value(amount, display, reliable, causes, source, plain(figure, causes))
    }

    private fun distancePlain(figure: OutingFigures.Figure, causes: List<GeoCause>): String = when {
        figure.value == null -> "Distance non estimée."
        GeoCause.GAP_OR_DISCONTINUITY in causes -> "Distance incertaine : le parcours a un trou."
        GeoCause.GEOMETRY_INSUFFICIENT in causes -> "Distance incertaine : une portion n'est pas un chemin démontré."
        else -> "Distance des tronçons reçus."
    }

    private fun ascentPlain(figure: OutingFigures.Figure, causes: List<GeoCause>): String = when {
        GeoCause.ELEVATION_UNKNOWN in causes -> "Relief inconnu sur ce tracé."
        GeoCause.ELEVATION_INCOMPLETE in causes -> "Relief incomplet : des altitudes manquent."
        GeoCause.GAP_OR_DISCONTINUITY in causes -> "Relief trop discontinu pour être celui du chemin."
        GeoCause.GEOMETRY_INSUFFICIENT in causes -> "Relief trop lâche pour une estimation serrée."
        GeoCause.RELIEF_NOT_COMPARABLE in causes -> "Relief reçu sans profil comparable."
        figure.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE -> "Dénivelé estimé sur les altitudes reçues."
        else -> "Dénivelé non estimé."
    }

    private fun durationPlain(figure: OutingFigures.Figure, causes: List<GeoCause>): String = when (causes.firstOrNull()) {
        GeoCause.PACE_OR_SPEED_ABSENT -> "Aucune allure ni vitesse de référence."
        GeoCause.SLOPE_TOO_STEEP -> "La montée compte trop pour une allure de plat."
        GeoCause.ELEVATION_UNKNOWN, GeoCause.ELEVATION_INCOMPLETE -> "Durée non estimée : relief inconnu sur ce tracé."
        GeoCause.GAP_OR_DISCONTINUITY -> "Durée non estimée : le parcours est discontinu."
        GeoCause.GEOMETRY_INSUFFICIENT -> "Durée non estimée : la géométrie ne suffit pas."
        GeoCause.RELIEF_EXCLUDED -> "Durée approximative, sans la montée."
        GeoCause.ARRIVAL_NOT_RELIABLE -> "Durée approximative : l'heure d'arrivée n'est pas fiable."
        GeoCause.RELIEF_NOT_COMPARABLE -> "Durée non estimée : le relief n'est pas comparable."
        GeoCause.OFFLINE_MAP_ABSENT -> "Durée non estimée."
        null -> if (figure.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE)
            "Durée estimée : règle de marche, pauses non comprises."
        else "Durée non estimée."
    }
}
