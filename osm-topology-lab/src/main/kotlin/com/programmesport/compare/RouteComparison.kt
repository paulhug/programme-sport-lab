package com.programmesport.compare

import com.programmesport.RouteMath
import com.programmesport.RunningRoute
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.safety.RouteAssessment
import com.programmesport.safety.SegmentVerdict

/**
 * Comparaison EXPLIQUÉE de variantes déjà calculées (mandat §3.B : « exposer pourquoi un choix est proposé,
 * ce qui manque, et ce qui demande une vérification sur place »). Aucun calcul d'itinéraire, aucun réseau,
 * aucune substitution automatique : [Comparison.recommended] est toujours nul — le choix reste à la personne.
 * Un chiffre absent d'une variante n'est jamais comparé à celui de l'autre.
 */
object RouteComparison {
    data class Variant(val label: String, val route: RunningRoute, val assessment: RouteAssessment?)

    data class Facts(
        val label: String,
        val source: String,
        val lengthM: Double,
        val legs: Int,
        /** Null si au moins un tronçon est sans relief. */
        val ascentM: Double?,
        val reliefCoverage: Double,
        val steepLengthM: Double?,
        val lengthByVerdict: Map<SegmentVerdict, Double>?,
        val practicabilityCoverage: Double?,
    )

    data class Comparison(
        val endpointsMatch: Boolean,
        val facts: List<Facts>,
        val differencesFr: List<String>,
        val unknownsFr: List<String>,
        val toVerifyFr: List<String>,
    ) {
        val recommended: Nothing? get() = null
    }

    const val ENDPOINT_TOLERANCE_M = 50.0

    fun facts(v: Variant): Facts {
        val index = RouteIndex(v.route)
        val profile = RouteProfile(index)
        val grades = GradeSections.analyse(profile)
        return Facts(v.label, v.route.source, index.lengthM, index.legs.size, profile.stats.ascentM, grades.coverage,
            if (grades.coverage > 0) grades.sections.sumOf { it.lengthM } else null,
            v.assessment?.lengthByVerdict, v.assessment?.coverage)
    }

    fun compare(a: Variant, b: Variant): Comparison {
        val fa = facts(a); val fb = facts(b)
        fun ends(r: RunningRoute) = RouteMath.segments(r).let { it.first().first() to it.last().last() }
        val (sa, ea) = ends(a.route); val (sb, eb) = ends(b.route)
        val match = RouteMath.distance(sa, sb) <= ENDPOINT_TOLERANCE_M && RouteMath.distance(ea, eb) <= ENDPOINT_TOLERANCE_M
        val diff = mutableListOf<String>(); val unknown = mutableListOf<String>(); val verify = mutableListOf<String>()
        if (!match) diff += "Les deux variantes ne relient pas les mêmes points (écart > ${ENDPOINT_TOLERANCE_M.toInt()} m) : comparaison indicative seulement."
        val dl = fb.lengthM - fa.lengthM
        val samePath = a.route.points.size == b.route.points.size && a.route.points.zip(b.route.points).all { (p, q) -> RouteMath.distance(p, q) < 1.0 }
        // Défaut corrigé (cycle A) : « plus longue de 0 m » pour deux variantes identiques.
        diff += when {
            samePath -> "Tracés identiques : « ${fb.label} » ne change rien par rapport à « ${fa.label} » (${"%.0f".format(java.util.Locale.ROOT, fa.lengthM)} m)."
            kotlin.math.abs(dl) < 1.0 -> "Même longueur (${"%.0f".format(java.util.Locale.ROOT, fa.lengthM)} m) mais tracés différents."
            else -> "« ${fb.label} » est ${if (dl >= 0) "plus longue" else "plus courte"} de ${"%.0f".format(java.util.Locale.ROOT, kotlin.math.abs(dl))} m (« ${fa.label} » ${"%.0f".format(java.util.Locale.ROOT, fa.lengthM)} m, « ${fb.label} » ${"%.0f".format(java.util.Locale.ROOT, fb.lengthM)} m)."
        }
        if (fa.ascentM != null && fb.ascentM != null)
            diff += "Dénivelé positif : ${"%.0f".format(java.util.Locale.ROOT, fa.ascentM)} m (« ${fa.label} ») contre ${"%.0f".format(java.util.Locale.ROOT, fb.ascentM)} m (« ${fb.label} »)."
        listOf(fa, fb).forEach { f ->
            if (f.ascentM == null) unknown += "« ${f.label} » : relief inconnu sur ${"%.0f".format(java.util.Locale.ROOT, (1 - f.reliefCoverage) * 100)} % du tracé ; dénivelé et pentes non comparables."
            if (f.lengthByVerdict == null) unknown += "« ${f.label} » : praticabilité non évaluée."
            f.lengthByVerdict?.let { m ->
                val restricted = (m[SegmentVerdict.RESTRICTED] ?: 0.0) + (m[SegmentVerdict.INCOMPATIBLE] ?: 0.0)
                val uncertain = m[SegmentVerdict.INSUFFICIENT_DATA] ?: 0.0
                if (restricted > 0) verify += "« ${f.label} » : ${"%.0f".format(java.util.Locale.ROOT, restricted)} m interdits, restreints ou incompatibles selon la source."
                if (uncertain > 0) unknown += "« ${f.label} » : ${"%.0f".format(java.util.Locale.ROOT, uncertain)} m sans données suffisantes."
            }
            f.steepLengthM?.takeIf { it > 0 }?.let { verify += "« ${f.label} » : ${"%.0f".format(java.util.Locale.ROOT, it)} m de portions raides mesurées sur le modèle de relief (pente de géométrie, pas du terrain)." }
        }
        if (fa.source != fb.source) diff += "Sources différentes : ${fa.source} / ${fb.source}."
        verify += "Conditions du jour (météo, neige, fermeture, trafic) et accès réels : à vérifier sur place pour les deux variantes."
        return Comparison(match, listOf(fa, fb), diff, unknown, verify)
    }
}
