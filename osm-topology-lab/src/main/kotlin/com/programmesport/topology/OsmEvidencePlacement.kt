package com.programmesport.topology

import com.programmesport.OsmPathEvidence
import com.programmesport.safety.EvidenceSource
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SegmentEvidence
import kotlin.math.abs

/**
 * Raccord proposé par CLAUDE-WORK-RELAYS (CW-OUTDOOR-004) : `OsmTopologyEvidence` → `EvidenceSources.Placed`
 * (source OSM). `positional` n'est vrai QUE si :
 * - la chaîne de voies est prouvée par identifiants de nœuds partagés (`topologyProven`) ;
 * - chaque voie a une géométrie valide et une longueur ;
 * - la somme des longueurs retrouve la longueur du tronçon à [EvidenceSources.POSITION_TOLERANCE] près.
 * Sinon les faits restent disponibles pour le résumé, sans position. Aucune proximité n'est convertie
 * en identité ; aucun verdict n'est produit ici (les règles restent celles de `SegmentRules`).
 */
object OsmEvidencePlacement {
    /** Clés OSM transmises aux règles existantes ; les autres (noms, etc.) ne sont pas nécessaires. */
    val FORWARDED_KEYS = setOf(
        "highway", "access", "foot", "bicycle", "foot:conditional", "bicycle:conditional", "access:conditional",
        "sac_scale", "trail_visibility", "surface", "smoothness", "incline", "mtb:scale",
        "bridge", "tunnel", "ford", "sidewalk", "cycleway", "cycleway:both", "maxspeed", "motor_vehicle",
    )

    enum class Refusal { TOPOLOGY_NOT_PROVEN, MISSING_LENGTH, LENGTH_MISMATCH, EMPTY }

    data class Placement(val placed: EvidenceSources.Placed, val refusal: Refusal?, val sumLengthM: Double?)

    fun place(path: OsmPathEvidence, legStartM: Double, legLengthM: Double): Placement {
        require(legStartM.isFinite() && legLengthM.isFinite() && legLengthM >= 0)
        if (path.ways.isEmpty()) return Placement(EvidenceSources.Placed(emptyList(), positional = false), Refusal.EMPTY, null)
        var at = 0.0
        val evidence = path.ways.mapNotNull { w ->
            val len = w.lengthM ?: return@mapNotNull null
            val tags = w.rawTags.filterKeys { it in FORWARDED_KEYS } +
                ("osm:way" to w.id.toString()) +
                (if (w.walkingRelations.isNotEmpty()) mapOf("osm:hiking_relations" to w.walkingRelations.joinToString(";")) else emptyMap())
            SegmentEvidence(legStartM + at, legStartM + at + len, EvidenceSource.OSM, tags).also { at += len }
        }
        val missing = path.ways.any { it.lengthM == null }
        val refusal = when {
            !path.topologyProven -> Refusal.TOPOLOGY_NOT_PROVEN
            missing -> Refusal.MISSING_LENGTH
            legLengthM <= 0 || abs(at - legLengthM) / legLengthM > EvidenceSources.POSITION_TOLERANCE -> Refusal.LENGTH_MISMATCH
            else -> null
        }
        return Placement(EvidenceSources.Placed(evidence, positional = refusal == null), refusal, if (missing) null else at)
    }
}
