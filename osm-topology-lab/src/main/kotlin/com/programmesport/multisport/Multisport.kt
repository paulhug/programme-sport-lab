package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.offline.OfflineCorridor
import java.security.MessageDigest

/**
 * Moteur GÉOGRAPHIQUE candidat d'un itinéraire multisport : disciplines successives ordonnées, transitions identifiées.
 * Modèle de travail du labo, pas le modèle persistant (propriété de Work). Règles :
 * - deux segments séparés ne sont JAMAIS reliés par une ligne droite : l'écart est une lacune explicite ;
 * - la natation en eau libre n'est jamais calculée sur routes/sentiers : géométrie importée ou tracée à la main seulement,
 *   et sans aucune garantie de sécurité ;
 * - aucune durée de transition inventée : seule une valeur fournie par la personne est conservée.
 */
enum class Discipline(val fr: String, val travel: TravelMode?, val reliefRelevant: Boolean, val gpxType: String) {
    SWIM_OPEN_WATER("natation en eau libre", null, false, "swimming"),
    BIKE("vélo", TravelMode.BIKE, true, "cycling"),
    RUN("course à pied", TravelMode.RUN, true, "running"),
    WALK("marche", TravelMode.WALK, true, "hiking"),
    PADDLE("pagaie", null, false, "paddling"),
    /** Discipline libre : libellé fourni par la personne ; relief calculé s'il est présent. */
    CUSTOM("discipline personnalisée", null, true, "other"),
}

/** Origine de la géométrie d'un segment. */
enum class GeometryOrigin { ROUTED, IMPORTED, MANUAL, NONE }

data class Segment(
    val id: String,
    val discipline: Discipline,
    /** Tronçons de la géométrie, sans raccord ajouté ; vide = géométrie inconnue. */
    val geometry: List<List<GeoPoint>>,
    val origin: GeometryOrigin,
    val source: String? = null,
    val customLabel: String? = null,
    /** Distance annoncée par un format de course (déclaration, pas mesure). */
    val declaredDistanceM: Double? = null,
    /** Contraintes connues (fermeture, horaires, combinaison…), texte de la source. */
    val constraints: List<String> = emptyList(),
    /** Profil d'altitude échantillonné d'une autre source (ex. RGE ALTI) quand la géométrie n'en porte pas. */
    val elevationProfile: List<GeoPoint> = emptyList(),
    val elevationSource: String? = null,
) {
    init { require(id.isNotBlank()); require(geometry.all { s -> s.all { it.valid() } }) }
    val label: String get() = customLabel?.takeIf { it.isNotBlank() } ?: discipline.fr
}

data class Transition(
    val id: String,
    val location: GeoPoint? = null,
    /** Durée SEULEMENT si la personne l'a fournie. Jamais estimée. */
    val userDurationS: Long? = null,
    val note: String? = null,
) { init { require(id.isNotBlank()); require(location?.valid() != false); require(userDurationS == null || userDurationS >= 0) } }

data class Itinerary(val id: String, val name: String, val segments: List<Segment>, val transitions: List<Transition>) {
    init {
        require(segments.isNotEmpty() && segments.size <= 64) { "1 à 64 segments" }
        require(transitions.size == segments.size - 1) { "une transition entre chaque paire de segments successifs" }
        require(segments.map { it.id }.toSet().size == segments.size && transitions.map { it.id }.toSet().size == transitions.size) { "identifiants uniques" }
    }
}

object Multisport {
    /** Écart toléré entre fin de segment, transition et début du segment suivant (positionnement GPS/saisie). */
    const val JOIN_TOLERANCE_M = 50.0

    enum class Format(val fr: String, val disciplines: List<Discipline>, val declaredKm: List<Double>?) {
        // Distances de référence World Triathlon / IRONMAN (déclarations de format, pas des mesures d'un parcours).
        TRIATHLON_SPRINT("triathlon sprint", listOf(Discipline.SWIM_OPEN_WATER, Discipline.BIKE, Discipline.RUN), listOf(0.75, 20.0, 5.0)),
        TRIATHLON_OLYMPIC("triathlon distance olympique", listOf(Discipline.SWIM_OPEN_WATER, Discipline.BIKE, Discipline.RUN), listOf(1.5, 40.0, 10.0)),
        IRONMAN_70_3("IRONMAN 70.3", listOf(Discipline.SWIM_OPEN_WATER, Discipline.BIKE, Discipline.RUN), listOf(1.9, 90.0, 21.1)),
        IRONMAN("IRONMAN", listOf(Discipline.SWIM_OPEN_WATER, Discipline.BIKE, Discipline.RUN), listOf(3.8, 180.2, 42.195)),
        SWIM_BIKE_RUN("nage-vélo-course (libre)", listOf(Discipline.SWIM_OPEN_WATER, Discipline.BIKE, Discipline.RUN), null),
        DUATHLON("duathlon", listOf(Discipline.RUN, Discipline.BIKE, Discipline.RUN), null),
        RUN_BIKE("course-vélo", listOf(Discipline.RUN, Discipline.BIKE), null),
        AQUATHLON_RUN_SWIM_RUN("course-nage-course", listOf(Discipline.RUN, Discipline.SWIM_OPEN_WATER, Discipline.RUN), null),
    }

    /** Squelette sans géométrie (tout est inconnu jusqu'à import/tracé). */
    fun template(format: Format, id: String = "it"): Itinerary = skeleton(id, format.fr, format.disciplines, format.declaredKm)

    /** Swimrun : alternance course/nage, `legs` ≥ 2, commence par la course. */
    fun swimrun(legs: Int, id: String = "it"): Itinerary {
        require(legs in 2..64)
        return skeleton(id, "swimrun", List(legs) { if (it % 2 == 0) Discipline.RUN else Discipline.SWIM_OPEN_WATER }, null)
    }

    fun custom(disciplines: List<Discipline>, id: String = "it", name: String = "multisport personnalisé") = skeleton(id, name, disciplines, null)

    private fun skeleton(id: String, name: String, ds: List<Discipline>, km: List<Double>?) = Itinerary(id, name,
        ds.mapIndexed { i, d -> Segment("s${i + 1}", d, emptyList(), GeometryOrigin.NONE, declaredDistanceM = km?.get(i)?.times(1000)) },
        List(ds.size - 1) { Transition("t${it + 1}") })

    // ---------- Analyse ----------
    enum class Kind {
        GEOMETRY_MISSING, INTERNAL_GAP, GAP_INCOMPLETE, TRANSITION_LOCATION_UNKNOWN,
        /** Natation calculée par un moteur routier/sentier : refusé. */
        SWIM_ROUTED_REFUSED,
        /** Rappel systématique : aucune garantie de sécurité en eau libre. */
        NO_WATER_SAFETY_GUARANTEE,
        RELIEF_UNKNOWN, DECLARED_DISTANCE_DIFFERS,
    }

    data class Finding(val kind: Kind, val segmentId: String?, val transitionId: String?, val distanceM: Double?, val detailFr: String)

    data class SegmentReport(
        val id: String, val position: Int, val discipline: Discipline, val label: String, val origin: GeometryOrigin,
        val lengthM: Double?, val ascentM: Double?, val descentM: Double?, val reliefRelevant: Boolean,
        val declaredDistanceM: Double?, val sources: List<String>, val constraints: List<String>,
    )

    data class TransitionReport(val id: String, val label: String, val between: Pair<String, String>, val location: GeoPoint?,
                                val userDurationS: Long?, val gapBeforeM: Double?, val gapAfterM: Double?)

    data class Report(
        val fingerprint: String, val segments: List<SegmentReport>, val transitions: List<TransitionReport>,
        val findings: List<Finding>, val knownLengthM: Double, val complete: Boolean, val closedLoop: Boolean?,
        /** Somme des durées de transition fournies, null si une seule manque (jamais complétée). */
        val userTransitionTotalS: Long?,
    ) { val blocking: Boolean get() = findings.any { it.kind == Kind.SWIM_ROUTED_REFUSED } }

    private fun length(seg: Segment) = if (seg.geometry.isEmpty()) null else seg.geometry.sumOf { s -> s.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }
    private fun first(seg: Segment) = seg.geometry.firstOrNull { it.isNotEmpty() }?.first()
    private fun last(seg: Segment) = seg.geometry.lastOrNull { it.isNotEmpty() }?.last()

    /** Un segment sans point ne doit pas cacher l'écart jusqu'à la géométrie suivante. Une seule fois : au départ du trou. */
    private fun spanPastMissing(it: Itinerary, i: Int, left: GeoPoint, label: String, transitionId: String, out: MutableList<Finding>) {
        val right = ((i + 2) until it.segments.size).firstNotNullOfOrNull { k -> first(it.segments[k]) } ?: return
        val d = RouteMath.distance(left, right)
        if (d > JOIN_TOLERANCE_M) out += Finding(
            Kind.GAP_INCOMPLETE, null, transitionId, d,
            "$label : ${d.toInt()} m entre les géométries connues, de part et d'autre d'un segment sans tracé. Non relié.",
        )
    }

    fun analyse(it: Itinerary): Report {
        val out = mutableListOf<Finding>()
        val segs = it.segments.mapIndexed { i, s ->
            val len = length(s)
            if (s.geometry.isEmpty() || s.origin == GeometryOrigin.NONE) out += Finding(Kind.GEOMETRY_MISSING, s.id, null, null, "${s.label} : tracé inconnu")
            s.geometry.zipWithNext().forEach { (a, b) -> if (a.isNotEmpty() && b.isNotEmpty()) {
                val d = RouteMath.distance(a.last(), b.first())
                if (d > JOIN_TOLERANCE_M) out += Finding(Kind.INTERNAL_GAP, s.id, null, d, "${s.label} : lacune de ${d.toInt()} m entre tronçons, non raccordée") } }
            if (s.discipline == Discipline.SWIM_OPEN_WATER || s.discipline == Discipline.PADDLE) {
                if (s.origin == GeometryOrigin.ROUTED) out += Finding(Kind.SWIM_ROUTED_REFUSED, s.id, null, null, "${s.label} : un parcours sur l'eau ne se calcule pas sur routes ou sentiers ; importer ou tracer à la main")
                out += Finding(Kind.NO_WATER_SAFETY_GUARANTEE, s.id, null, null, "${s.label} : tracé indicatif, aucune garantie de sécurité (courants, navigation, balisage, autorisations)")
            }
            val pts = s.geometry.flatten()
            val rel = s.discipline.reliefRelevant && pts.isNotEmpty()
            fun sum(f: (List<GeoPoint>) -> Double?) = s.geometry.map(f).let { l -> if (l.all { a -> a != null }) l.sumOf { a -> a!! } else null }
            // Altitudes portées par la géométrie d'abord ; sinon profil échantillonné complet (source indiquée), sinon inconnu.
            val asc = if (!rel) null else sum { RouteMath.ascent(it) } ?: s.elevationProfile.takeIf { it.size >= 2 }?.let { RouteMath.ascent(it) }
            val desc = if (!rel) null else sum { RouteMath.ascent(it.reversed()) } ?: s.elevationProfile.takeIf { it.size >= 2 }?.let { RouteMath.ascent(it.reversed()) }
            if (rel && asc == null) out += Finding(Kind.RELIEF_UNKNOWN, s.id, null, null, "${s.label} : altitudes absentes ou partielles, dénivelé inconnu")
            if (len != null && s.declaredDistanceM != null && kotlin.math.abs(len - s.declaredDistanceM) > maxOf(100.0, 0.05 * s.declaredDistanceM))
                out += Finding(Kind.DECLARED_DISTANCE_DIFFERS, s.id, null, len - s.declaredDistanceM, "${s.label} : ${"%.2f".format(java.util.Locale.ROOT, len / 1000)} km mesurés pour ${"%.2f".format(java.util.Locale.ROOT, s.declaredDistanceM / 1000)} km annoncés")
            SegmentReport(s.id, i, s.discipline, s.label, s.origin, len, asc, desc, s.discipline.reliefRelevant, s.declaredDistanceM,
                listOfNotNull(s.source, s.elevationSource), s.constraints)
        }
        val trs = it.transitions.mapIndexed { i, t ->
            val a = it.segments[i]; val b = it.segments[i + 1]; val end = last(a); val start = first(b)
            val label = "T${i + 1}"
            var before: Double? = null; var after: Double? = null
            if (t.location == null) {
                out += Finding(Kind.TRANSITION_LOCATION_UNKNOWN, null, t.id, null, "$label : emplacement non défini")
                if (end != null && start != null) {
                    val d = RouteMath.distance(end, start); before = d
                    if (d > JOIN_TOLERANCE_M) out += Finding(Kind.GAP_INCOMPLETE, null, t.id, d, "$label : ${d.toInt()} m entre ${a.label} et ${b.label}, non relié")
                } else if (end != null) {
                    spanPastMissing(it, i, end, label, t.id, out)
                }
            } else {
                if (end != null) { before = RouteMath.distance(end, t.location)
                    if (before > JOIN_TOLERANCE_M) out += Finding(Kind.GAP_INCOMPLETE, a.id, t.id, before, "${a.label} s'arrête à ${before.toInt()} m de $label : non relié") }
                if (start != null) { after = RouteMath.distance(t.location, start)
                    if (after > JOIN_TOLERANCE_M) out += Finding(Kind.GAP_INCOMPLETE, b.id, t.id, after, "${b.label} commence à ${after.toInt()} m de $label : non relié") }
                else if (end != null) spanPastMissing(it, i, end, label, t.id, out)
            }
            TransitionReport(t.id, label, a.id to b.id, t.location, t.userDurationS, before, after)
        }
        val firstPt = first(it.segments.first()); val lastPt = last(it.segments.last())
        val incompleteKinds = setOf(Kind.GEOMETRY_MISSING, Kind.INTERNAL_GAP, Kind.GAP_INCOMPLETE, Kind.SWIM_ROUTED_REFUSED)
        return Report(fingerprint(it), segs, trs, out, segs.sumOf { s -> s.lengthM ?: 0.0 }, out.none { f -> f.kind in incompleteKinds },
            if (firstPt != null && lastPt != null) RouteMath.distance(firstPt, lastPt) <= JOIN_TOLERANCE_M else null,
            it.transitions.map { t -> t.userDurationS }.let { l -> if (l.all { d -> d != null }) l.sumOf { d -> d!! } else null })
    }

    // ---------- Fraîcheur et éditions ----------
    fun segmentKey(s: Segment): String = sha(buildString {
        append(s.elevationProfile.size).append(s.elevationSource).append('|')
        append(s.discipline.name).append('|').append(s.customLabel).append('|').append(s.origin.name)
        s.geometry.forEach { seg -> append('['); seg.forEach { p -> append(p.lat).append(',').append(p.lon).append(',').append(p.elevation).append(';') }; append(']') }
    })
    fun fingerprint(it: Itinerary): String = sha(it.segments.joinToString("/") { segmentKey(it) } + "#" +
        it.transitions.joinToString("/") { t -> "${t.id}@${t.location?.lat},${t.location?.lon}:${t.userDurationS}" })
    private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }

    fun moveTransition(it: Itinerary, transitionId: String, to: GeoPoint?): Itinerary {
        require(it.transitions.any { t -> t.id == transitionId }) { "transition inconnue" }
        return it.copy(transitions = it.transitions.map { t -> if (t.id == transitionId) t.copy(location = to) else t })
    }

    /** Réordonne les segments ; les transitions restent POSITIONNELLES (T1 entre les deux premiers) et seront revérifiées. */
    fun reorder(it: Itinerary, order: List<String>): Itinerary {
        require(order.sorted() == it.segments.map { s -> s.id }.sorted()) { "permutation des segments existants" }
        val byId = it.segments.associateBy { s -> s.id }
        return it.copy(segments = order.map { id -> byId.getValue(id) })
    }

    fun replaceGeometry(it: Itinerary, segmentId: String, geometry: List<List<GeoPoint>>, origin: GeometryOrigin, source: String?): Itinerary {
        val s = it.segments.single { s -> s.id == segmentId }
        if ((s.discipline == Discipline.SWIM_OPEN_WATER || s.discipline == Discipline.PADDLE)) require(origin != GeometryOrigin.ROUTED) { "Natation : pas de calcul d'itinéraire, importer ou tracer" }
        return it.copy(segments = it.segments.map { x -> if (x.id == segmentId) x.copy(geometry = geometry, origin = origin, source = source) else x })
    }

    /**
     * Éléments à recalculer après une édition : un segment est périmé si sa géométrie a changé, s'il a changé de position,
     * ou si une transition adjacente a bougé. Le reste conserve ses résultats.
     */
    fun stale(before: Itinerary, after: Itinerary): Set<String> {
        val old = before.segments.mapIndexed { i, s -> s.id to Triple(i, segmentKey(s), adjacent(before, i)) }.toMap()
        return after.segments.mapIndexedNotNull { i, s ->
            val o = old[s.id]
            if (o == null || o.first != i || o.second != segmentKey(s) || o.third != adjacent(after, i)) s.id else null
        }.toSet()
    }
    private fun adjacent(it: Itinerary, i: Int) = listOfNotNull(it.transitions.getOrNull(i - 1), it.transitions.getOrNull(i)).joinToString { t -> "${t.id}@${t.location}" }

    // ---------- Réutilisation des moteurs mono-discipline ----------
    /** Segment terrestre → RunningRoute pour RouteProfile/GradeSections/OutdoorPipeline/OfflineCoverage. Null pour l'eau. */
    fun toRoute(s: Segment, computedAt: Long = 0): RunningRoute? {
        val travel = s.discipline.travel ?: return null
        val pts = s.geometry.flatten(); if (pts.size < 2) return null
        return RunningRoute(s.id, s.label, pts.first(), pts, length(s)!!, s.declaredDistanceM, null,
            ascentM = s.geometry.map { RouteMath.ascent(it) }.let { l -> if (l.all { a -> a != null }) l.sumOf { a -> a!! } else null },
            mode = if (travel == TravelMode.RUN) RunMode.EASY else RunMode.EASY, source = s.source ?: "multisport", computedAt = computedAt,
            segments = s.geometry.filter { it.isNotEmpty() }, imported = s.origin == GeometryOrigin.IMPORTED, closed = false,
            travel = travel, shape = RouteShape.ORDERED, elevationProfile = s.elevationProfile)
    }

    /** Préparation hors ligne : un plan par segment (eau comprise : fond de carte autour du plan d'eau). */
    fun offlinePlan(it: Itinerary, marginM: Int): Map<String, OfflineCorridor.Plan> = it.segments.mapNotNull { s ->
        val pts = s.geometry.flatten(); if (pts.size < 2) return@mapNotNull null
        s.id to OfflineCorridor.plan(RunningRoute(s.id, s.label, pts.first(), pts, length(s)!!, null, null, mode = RunMode.EASY, computedAt = 0,
            segments = s.geometry.filter { g -> g.isNotEmpty() }, closed = false), marginM)
    }.toMap()
}
