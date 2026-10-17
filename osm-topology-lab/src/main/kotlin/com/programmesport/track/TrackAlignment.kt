package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import kotlin.math.abs

/**
 * Alignement d'une trace OBSERVÉE (GPS reçu, ordre temporel) sur un itinéraire PLANIFIÉ qui peut repasser par les mêmes lieux
 * (circuit à plusieurs tours, aller-retour, huit). Choix par CONTINUITÉ le long du parcours, jamais « le passage le plus proche » :
 * au 3e tour d'un circuit, un point est rattaché au 3e tour. Aucune position inventée : hors tolérance → hors itinéraire.
 *
 * Sorties : distance le long de l'itinéraire par point (ou null), portions hors itinéraire, portions planifiées sautées,
 * retours en arrière cumulés au-delà de `backtrackM`, et points ambigus (plusieurs passages compatibles avec la continuité).
 * La longueur d'un détour n'avance pas le tour attendu. `coveredFraction` ne compte pas une avance non observée.
 */
object TrackAlignment {
    data class Options(val toleranceM: Double = 30.0, val backtrackM: Double = 40.0, val slackM: Double = 150.0)
    enum class Kind { OFF_ROUTE, SKIPPED, BACKTRACK, AMBIGUOUS_START,
        /** v3, seulement si des heures reçues sont fournies : saut le long du parcours pendant une coupure d'enregistrement. Portion NON observée (ni couverte, ni sautée). */
        SIGNAL_GAP }
    data class Event(val kind: Kind, val fromObs: Int, val toObs: Int, val fromM: Double?, val toM: Double?)
    data class Result(
        val alongM: List<Double?>,
        val events: List<Event>,
        /** Part de l'itinéraire réellement parcourue dans l'ordre (somme des avancées alignées) / longueur planifiée. */
        val coveredFraction: Double,
        val plannedLengthM: Double,
    )

    private fun hav(a: GeoPoint, b: GeoPoint) = RouteIndex.haversine(a, b)

    /**
     * `times` (facultatif, v3, réversible : null = comportement v2 exact) : heures REÇUES par point, déjà validées par
     * [GpxReceivedTimes] pour CETTE géométrie. Elles servent seulement à distinguer une coupure d'enregistrement
     * (≥ `signalGapS` sans point) d'un raccourci. Aucune heure n'est inventée ni déduite.
     */
    fun align(route: RunningRoute, observed: List<GeoPoint>, o: Options = Options(), times: List<java.time.Instant?>? = null, signalGapS: Long = 60): Result {
        require(times == null || times.size == observed.size) { "Heures non alignées sur la trace" }
        val idx = RouteIndex(route)
        val out = ArrayList<Double?>(observed.size); val ev = mutableListOf<Event>()
        var prev: Double? = null; var prevObs: GeoPoint? = null; var gapSinceAligned = 0.0
        var offStart = -1; var covered = 0.0; var lastAlignedObs = 0
        var retreat = 0.0; var retreatNoted = false
        observed.forEachIndexed { i, p ->
            gapSinceAligned += prevObs?.let { hav(it, p) } ?: 0.0
            prevObs = p
            val cands = idx.candidates(p, o.toleranceM).map { it.distanceM }
            val wasOff = offStart >= 0
            val chosen: Double? = if (prev == null) {
                // Départ : premier passage ; plusieurs passages distincts → ambiguïté signalée (pas de choix caché).
                val passes = cands.sorted().fold(mutableListOf<Double>()) { acc, d -> if (acc.isEmpty() || d - acc.last() > 2 * o.toleranceM) acc += d; acc }
                if (passes.size > 1) ev += Event(Kind.AMBIGUOUS_START, i, i, passes.first(), passes.last())
                passes.firstOrNull()
            } else {
                val expect = prev!! + gapSinceAligned
                // Hors écart : la fenêtre suit la distance observée (un raccourci peut rejoindre jusqu'à 3 × cette distance).
                // Après une portion hors itinéraire, cette distance n'est pas une progression : on reprend le passage
                // le plus proche de la dernière position alignée, pas le tour que la longueur du détour rendrait « attendu ».
                val window = cands.filter { it >= prev!! - o.backtrackM && it <= prev!! + 3 * gapSinceAligned + o.slackM }
                if (wasOff) {
                    val near = window.filter { it <= prev!! + o.slackM }
                    if (near.isNotEmpty()) near.minBy { abs(it - prev!!) } else window.minByOrNull { it }
                } else window.minByOrNull { abs(it - expect) }
            }
            if (chosen == null) {
                if (offStart < 0) offStart = i
                out += null
            } else {
                if (offStart >= 0) { ev += Event(Kind.OFF_ROUTE, offStart, i - 1, prev, chosen); offStart = -1 }
                prev?.let { pv ->
                    val walked = gapSinceAligned
                    val jump = chosen - pv
                    val shortcut = jump > walked + o.slackM / 2 && jump > 2 * o.toleranceM
                    // Avance planifiée pendant que la trace était hors itinéraire : portion non observée, jamais couverte.
                    val unobserved = wasOff && jump > 2 * o.toleranceM
                    if (shortcut || unobserved) {
                        val gapS = times?.let { t -> val a = t.getOrNull(lastAlignedObs); val b = t[i]; if (a != null && b != null) java.time.Duration.between(a, b).seconds else null }
                        val recordedBetween = i - lastAlignedObs > 1
                        ev += Event(if (!recordedBetween && gapS != null && gapS >= signalGapS) Kind.SIGNAL_GAP else Kind.SKIPPED, lastAlignedObs, i, pv, chosen)
                    }
                    if (chosen < pv) {
                        retreat += pv - chosen
                        if (retreat > o.backtrackM && !retreatNoted) {
                            ev += Event(Kind.BACKTRACK, i - 1, i, pv, chosen)
                            retreatNoted = true
                        }
                    } else { retreat = 0.0; retreatNoted = false }
                    if (jump > 0 && !shortcut && !unobserved) covered += jump
                }
                prev = chosen; gapSinceAligned = 0.0; lastAlignedObs = i
                out += chosen
            }
        }
        if (offStart >= 0) ev += Event(Kind.OFF_ROUTE, offStart, observed.lastIndex, prev, null)
        return Result(out, ev, if (idx.lengthM > 0) (covered / idx.lengthM).coerceAtMost(1.0) else 0.0, idx.lengthM)
    }
}
