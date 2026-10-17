package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import kotlin.math.sqrt

/**
 * Pourquoi la distance PLANIFIÉE, la distance CALCULÉE et la distance OBSERVÉE (GPS) diffèrent — composantes MESURÉES sur
 * les données fournies, jamais estimées par une constante : 2D/3D, échantillonnage, bruit (part retirée par un lissage
 * déclaré), portions hors itinéraire et portions sautées (via [TrackAlignment]). Une composante non mesurable reste null.
 */
object DistanceExplain {
    data class Report(
        val declaredM: Double?,
        val planned2dM: Double, val planned3dM: Double?,
        val observed2dM: Double?, val observed3dM: Double?,
        /** Longueur observée après lissage (moyenne glissante de `smoothWindow` points) : différence = part attribuable au bruit. */
        val observedSmoothedM: Double?, val noiseShareM: Double?,
        /** Longueur observée en ne gardant qu'un point sur `decimation` : sensibilité à l'échantillonnage. */
        val observedDecimatedM: Double?,
        val offRouteM: Double?, val skippedPlannedM: Double?,
        val explanationsFr: List<String>,
    )

    private fun d2(a: GeoPoint, b: GeoPoint) = RouteIndex.haversine(a, b)
    private fun d3(a: GeoPoint, b: GeoPoint): Double? { val ea = a.elevation ?: return null; val eb = b.elevation ?: return null
        val h = d2(a, b); val v = eb - ea; return sqrt(h * h + v * v) }
    private fun len2(p: List<GeoPoint>) = p.zipWithNext().sumOf { (a, b) -> d2(a, b) }
    private fun len3(p: List<GeoPoint>): Double? { var s = 0.0; for ((a, b) in p.zipWithNext()) s += d3(a, b) ?: return null; return s }
    private fun smooth(p: List<GeoPoint>, w: Int): List<GeoPoint> = p.indices.map { i ->
        val lo = maxOf(0, i - w / 2); val hi = minOf(p.lastIndex, i + w / 2); val sub = p.subList(lo, hi + 1)
        GeoPoint(sub.sumOf { it.lat } / sub.size, sub.sumOf { it.lon } / sub.size) }

    fun explain(planned: RunningRoute, observed: List<GeoPoint>?, declaredM: Double? = null, smoothWindow: Int = 5, decimation: Int = 5): Report {
        val segs = planned.segments.ifEmpty { listOf(planned.points) }
        val p2 = segs.sumOf(::len2)
        val p3 = segs.map(::len3).let { l -> if (l.any { it == null }) null else l.sumOf { it!! } }
        val notes = mutableListOf<String>()
        fun km(m: Double) = "%.2f km".format(java.util.Locale.ROOT, m / 1000)
        fun mm(m: Double) = "%.0f m".format(java.util.Locale.ROOT, m)
        if (declaredM != null) notes += "Distance annoncée ${km(declaredM)} ; distance du tracé planifié ${km(p2)} (écart ${mm(p2 - declaredM)}, origine de l'annonce inconnue)."
        if (p3 != null) notes += "Relief : la longueur 3D du tracé dépasse la 2D de ${mm(p3 - p2)} (les distances affichées sont 2D)."
        else notes += "Relief incomplet : longueur 3D non calculée."
        if (observed == null || observed.size < 2) {
            notes += "Aucune trace observée : seules les distances planifiées sont comparables."
            return Report(declaredM, p2, p3, null, null, null, null, null, null, null, notes)
        }
        val o2 = len2(observed); val o3 = len3(observed)
        val sm = if (observed.size >= smoothWindow) len2(smooth(observed, smoothWindow)) else null
        val dec = if (observed.size > 2 * decimation) len2(observed.filterIndexed { i, _ -> i % decimation == 0 || i == observed.lastIndex }) else null
        val al = TrackAlignment.align(planned, observed)
        var off = 0.0; al.events.filter { it.kind == TrackAlignment.Kind.OFF_ROUTE }.forEach { e ->
            off += len2(observed.subList(maxOf(0, e.fromObs - 1), minOf(observed.size, e.toObs + 2))) }
        val skipped = al.events.filter { it.kind == TrackAlignment.Kind.SKIPPED }.sumOf { (it.toM ?: 0.0) - (it.fromM ?: 0.0) }
        notes += "Trace observée ${km(o2)} pour ${km(p2)} planifiés (écart ${mm(o2 - p2)}). Composantes mesurées :"
        if (sm != null) notes += "- bruit GPS : un lissage sur $smoothWindow points retire ${mm(o2 - sm)} (zigzags du signal, pas du chemin)."
        if (dec != null) notes += "- échantillonnage : un point sur $decimation seulement donne ${km(dec)} (${mm(dec - o2)}) ; les virages serrés sont coupés quand l'échantillonnage est lâche."
        if (off > 0) notes += "- hors itinéraire : ${mm(off)} parcourus en dehors du tracé planifié."
        if (skipped > 0) notes += "- portions planifiées non suivies : ${mm(skipped)}."
        if (o3 != null) notes += "- relief observé : 3D − 2D = ${mm(o3 - o2)}."
        notes += "Ces composantes se recouvrent en partie : elles expliquent l'écart, elles ne s'additionnent pas exactement."
        return Report(declaredM, p2, p3, o2, o3, sm, sm?.let { o2 - it }, dec, off, skipped, notes)
    }
}
