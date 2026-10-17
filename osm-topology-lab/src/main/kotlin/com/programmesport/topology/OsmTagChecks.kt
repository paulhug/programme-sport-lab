package com.programmesport.topology

import com.programmesport.OsmPathEvidence
import com.programmesport.OsmWayRef
import com.programmesport.TravelMode
import java.time.LocalDate

/**
 * Contrôles de tags OSM complémentaires à `OsmTopologyEvidence` (mandat §3.A : erreurs de sens, pont/tunnel,
 * restrictions propres au mode, tags contradictoires, vieillissement des sources). Ils SIGNALENT ; ils ne
 * produisent ni verdict ni substitution d'itinéraire (les verdicts restent ceux de ROUTE-SAFETY-V2).
 * Aucune règle nationale : seuls les tags lus et le mode demandé comptent.
 */
object OsmTagChecks {
    enum class Kind {
        /** Voie à sens unique parcourue à contresens par un mode qui y est soumis. */
        ONEWAY_AGAINST,
        /** Pont, tunnel, gué ou escaliers : relief du modèle non représentatif, passage particulier. */
        STRUCTURE,
        /** Tags incompatibles entre eux sur la même voie. */
        CONTRADICTORY_TAGS,
        /** Voie non officielle ou accès déconseillé selon la source. */
        INFORMAL_OR_DISCOURAGED,
        /** Le mode demandé a une règle différente de l'accès général (ex. foot=yes, access=no). */
        MODE_SPECIFIC_ACCESS,
        /** Date de relevé plus ancienne que le seuil demandé. */
        SURVEY_OLD,
        /** Aucune date de relevé : âge de l'information inconnu. */
        SURVEY_DATE_UNKNOWN,
    }

    data class Finding(val ordinal: Int, val way: Long, val kind: Kind, val detail: String)

    private val roads = setOf("motorway", "trunk", "primary", "secondary", "tertiary", "unclassified", "residential", "living_street", "service",
        "motorway_link", "trunk_link", "primary_link", "secondary_link", "tertiary_link")

    fun check(path: OsmPathEvidence, refs: List<OsmWayRef>, travel: TravelMode, referenceDate: LocalDate, maxSurveyAgeYears: Long = 5): List<Finding> {
        require(refs.size == path.ways.size) { "Références et preuves non alignées" }
        val mode = if (travel == TravelMode.BIKE) "bicycle" else "foot"
        val out = mutableListOf<Finding>()
        path.ways.forEachIndexed { i, w ->
            val t = w.rawTags
            fun add(k: Kind, d: String) { out += Finding(i, w.id, k, d) }
            // Sens unique : général pour les véhicules (vélo compris), pas pour la marche sauf oneway:foot.
            val oneway = (t["oneway:$mode"] ?: if (mode == "bicycle") t["oneway"] else null)?.lowercase()
            val bikeException = mode == "bicycle" && (t["oneway:bicycle"] == "no" || t["cycleway"]?.startsWith("opposite") == true ||
                t["cycleway:left"]?.startsWith("opposite") == true || t["cycleway:right"]?.startsWith("opposite") == true)
            if (!bikeException && oneway != null) {
                val forwardOnly = oneway in setOf("yes", "1", "true"); val backwardOnly = oneway == "-1"
                if ((forwardOnly && refs[i].reversed) || (backwardOnly && !refs[i].reversed)) add(Kind.ONEWAY_AGAINST, "oneway=$oneway")
            }
            listOf("bridge", "tunnel", "ford").forEach { k -> t[k]?.takeIf { it != "no" }?.let { add(Kind.STRUCTURE, "$k=$it") } }
            if (t["highway"] == "steps") add(Kind.STRUCTURE, "highway=steps")
            val hw = t["highway"]
            if (hw == "footway" && t["foot"] == "no") add(Kind.CONTRADICTORY_TAGS, "highway=footway + foot=no")
            if (hw == "cycleway" && t["bicycle"] == "no") add(Kind.CONTRADICTORY_TAGS, "highway=cycleway + bicycle=no")
            if (hw in roads && t["sac_scale"] != null && t["sac_scale"] != "hiking") add(Kind.CONTRADICTORY_TAGS, "highway=$hw + sac_scale=${t["sac_scale"]}")
            if (hw in setOf("motorway", "motorway_link") && t["foot"] in setOf("yes", "designated")) add(Kind.CONTRADICTORY_TAGS, "highway=$hw + foot=${t["foot"]}")
            if (t["informal"] == "yes") add(Kind.INFORMAL_OR_DISCOURAGED, "informal=yes")
            if (t["access"] == "discouraged" || t[mode] == "discouraged") add(Kind.INFORMAL_OR_DISCOURAGED, "${if (t[mode] == "discouraged") mode else "access"}=discouraged")
            val general = t["access"]; val specific = t[mode]
            if (general != null && specific != null && general != specific) add(Kind.MODE_SPECIFIC_ACCESS, "access=$general, $mode=$specific")
            val date = listOf("check_date", "survey:date", "check_date:surface", "source:date").firstNotNullOfOrNull { k -> t[k]?.let { parse(it) } }
            when {
                date == null -> add(Kind.SURVEY_DATE_UNKNOWN, "aucune date de relevé")
                date.plusYears(maxSurveyAgeYears).isBefore(referenceDate) -> add(Kind.SURVEY_OLD, "relevé du $date")
            }
        }
        return out
    }

    /** AAAA, AAAA-MM ou AAAA-MM-JJ (valeurs courantes des clés de date OSM) ; autre format : ignoré. */
    fun parse(v: String): LocalDate? {
        val s = v.trim()
        return runCatching {
            when {
                Regex("""\d{4}-\d{2}-\d{2}""").matches(s) -> LocalDate.parse(s)
                Regex("""\d{4}-\d{2}""").matches(s) -> LocalDate.parse("$s-01")
                Regex("""\d{4}""").matches(s) -> LocalDate.parse("$s-01-01")
                else -> null
            }
        }.getOrNull()
    }
}
