package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.map.GeoWrap
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Rapprochement IGN BD TOPO (étapes d'itinéraire, identifiant `cleabs`) ↔ voies OSM, SANS jamais déduire
 * une identité de la proximité (mandat §3.A ; OsmTopologyEvidence : « IGN CLEABS, nearby lines and relation
 * ordering are never silently converted into OSM IDs »).
 *
 * - [Kind.EXPLICIT_REFERENCE] : UNE SEULE voie OSM porte le `cleabs` bien formé sous une clé de
 *   [REFERENCE_KEYS]. Seul cas où [Match.identityProven] est vrai ; c'est la source OSM qui l'affirme.
 *   Une coïncidence dans `name`, `note`, `ref`… n'est jamais une référence.
 * - [Kind.AMBIGUOUS_REFERENCE] : plusieurs voies portent la même référence : aucune identité.
 * - [Kind.GEOMETRIC_CANDIDATE] / [Kind.AMBIGUOUS] : voies proches (écart maximal mesuré ≤ tolérance).
 *   Ce sont des CANDIDATES : utiles pour signaler un désaccord d'attributs ou chercher une preuve, jamais
 *   pour transférer des attributs comme s'il s'agissait du même tronçon.
 * - [Kind.NO_CANDIDATE] : extrait OSM couvrant l'étape mais aucune voie assez proche.
 * - [Kind.OUT_OF_COVERAGE] : l'étape sort de l'emprise de l'extrait OSM : on ne sait pas.
 */
object IgnOsmMatcher {
    data class IgnStep(val cleabs: String, val nature: String?, val accesPieton: String?, val geometry: List<GeoPoint>)
    data class OsmWay(val id: Long, val geometry: List<GeoPoint>, val tags: Map<String, String>)
    data class Coverage(val south: Double, val west: Double, val north: Double, val east: Double) {
        /** `west > east` : emprise qui franchit l'antiméridien (de `west` à 180° puis de −180° à `east`). */
        fun contains(p: GeoPoint) = p.lat in south..north && (if (west <= east) p.lon in west..east else p.lon >= west || p.lon <= east)
    }

    enum class Kind { EXPLICIT_REFERENCE, AMBIGUOUS_REFERENCE, GEOMETRIC_CANDIDATE, AMBIGUOUS, NO_CANDIDATE, OUT_OF_COVERAGE, INVALID_STEP }
    enum class Category { ROAD, TRACK, PATH, OTHER, UNKNOWN }

    data class Candidate(val wayId: Long, val maxOffsetM: Double, val meanOffsetM: Double, val osmCategory: Category, val categoryConflict: Boolean)

    data class Match(val step: IgnStep, val kind: Kind, val candidates: List<Candidate>, val referencedWay: Long?, val referencingWays: List<Long> = emptyList()) {
        val identityProven: Boolean get() = kind == Kind.EXPLICIT_REFERENCE
        val ignCategory: Category get() = ignCategory(step.nature)
    }

    /** Valeurs `nature` observées dans les réponses IGN des fixtures ; le reste est OTHER, jamais deviné. */
    fun ignCategory(nature: String?): Category = when (nature?.trim()?.lowercase()) {
        null, "" -> Category.UNKNOWN
        "route à 1 chaussée", "route à 2 chaussées", "route empierrée", "bretelle", "rond-point", "type autoroutier" -> Category.ROAD
        "chemin" -> Category.TRACK
        "sentier", "escalier" -> Category.PATH
        else -> Category.OTHER
    }

    fun osmCategory(highway: String?): Category = when (highway) {
        null -> Category.UNKNOWN
        "motorway", "trunk", "primary", "secondary", "tertiary", "unclassified", "residential", "living_street", "service",
        "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link" -> Category.ROAD
        "track" -> Category.TRACK
        "path", "footway", "steps", "bridleway", "cycleway", "pedestrian" -> Category.PATH
        else -> Category.OTHER
    }

    /**
     * Seule clé OSM retenue : `ref:FR:BDTOPO` (taginfo 11/10/2026 : 172 objets, valeurs au format cleabs,
     * ex. « BATIMENT0000000243928517 »). `ref:FR:IGN` : 0 usage ; `ref:IGN` : 135 objets surtout des nœuds
     * (repères géodésiques), sens différent — exclus.
     */
    val REFERENCE_KEYS = listOf("ref:FR:BDTOPO")
    private val CLEABS = Regex("^[A-Z]{8}[0-9]{16}$")
    /** Format cleabs BD TOPO observé : 8 lettres majuscules (classe) + 16 chiffres. */
    fun wellFormedCleabs(v: String) = CLEABS.matches(v)

    fun match(steps: List<IgnStep>, ways: List<OsmWay>, coverage: Coverage, toleranceM: Double = 8.0): List<Match> {
        require(toleranceM > 0 && toleranceM <= 50) { "tolérance bornée : la proximité n'est qu'un indice" }
        val byRef = HashMap<String, MutableSet<Long>>()
        ways.forEach { w -> REFERENCE_KEYS.forEach { k -> w.tags[k]?.split(';')?.map { it.trim() }?.filter(::wellFormedCleabs)?.forEach { byRef.getOrPut(it) { linkedSetOf() } += w.id } } }
        return steps.map { step ->
            if (step.geometry.size < 2 || step.geometry.any { !it.valid() }) return@map Match(step, Kind.INVALID_STEP, emptyList(), null)
            if (wellFormedCleabs(step.cleabs)) byRef[step.cleabs]?.let { ids ->
                return@map if (ids.size == 1) Match(step, Kind.EXPLICIT_REFERENCE, emptyList(), ids.single(), ids.toList())
                else Match(step, Kind.AMBIGUOUS_REFERENCE, emptyList(), null, ids.sorted())
            }
            if (!step.geometry.all { coverage.contains(it) }) return@map Match(step, Kind.OUT_OF_COVERAGE, emptyList(), null)
            val probes = densify(step.geometry, 5.0)
            val ign = ignCategory(step.nature)
            val candidates = ways.mapNotNull { w ->
                if (w.geometry.size < 2) return@mapNotNull null
                val offsets = probes.map { distanceToPolyline(it, w.geometry) }
                val max = offsets.max()
                if (max > toleranceM) return@mapNotNull null
                val osm = osmCategory(w.tags["highway"])
                Candidate(w.id, max, offsets.average(), osm, ign !in setOf(Category.UNKNOWN, Category.OTHER) && osm !in setOf(Category.UNKNOWN, Category.OTHER) && ign != osm)
            }.sortedBy { it.maxOffsetM }
            val kind = when (candidates.size) { 0 -> Kind.NO_CANDIDATE; 1 -> Kind.GEOMETRIC_CANDIDATE; else -> Kind.AMBIGUOUS }
            Match(step, kind, candidates, null)
        }
    }

    private fun densify(line: List<GeoPoint>, stepM: Double): List<GeoPoint> = buildList {
        line.zipWithNext().forEach { (a, b) ->
            val n = maxOf(1, (planar(a, b) / stepM).toInt())
            for (i in 0 until n) add(GeoWrap.interpolate(a, b, i.toDouble() / n))
        }
        add(line.last())
    }

    private const val M_PER_DEG = 111_195.0
    private fun planar(a: GeoPoint, b: GeoPoint): Double {
        val k = cos(Math.toRadians((a.lat + b.lat) / 2))
        return hypot(GeoWrap.deltaLon(a.lon, b.lon) * M_PER_DEG * k, (b.lat - a.lat) * M_PER_DEG)
    }

    /**
     * Distance (m) d'un point à une polyligne, projection locale équirectangulaire (échelle d'une étape),
     * longitudes ramenées par le plus court chemin (antiméridien). Non validée au-delà de quelques km ni
     * à moins de ~1° des pôles (cos(lat) → 0).
     */
    fun distanceToPolyline(p: GeoPoint, line: List<GeoPoint>): Double {
        val k = cos(Math.toRadians(p.lat))
        var best = Double.POSITIVE_INFINITY
        line.zipWithNext().forEach { (a, b) ->
            val ax = GeoWrap.deltaLon(p.lon, a.lon) * M_PER_DEG * k; val ay = (a.lat - p.lat) * M_PER_DEG
            val dx = GeoWrap.deltaLon(a.lon, b.lon) * M_PER_DEG * k; val dy = (b.lat - a.lat) * M_PER_DEG
            val sq = dx * dx + dy * dy
            val t = if (sq == 0.0) 0.0 else (-(ax * dx + ay * dy) / sq).coerceIn(0.0, 1.0)
            best = minOf(best, hypot(ax + dx * t, ay + dy * t))
        }
        return best
    }
}
