package com.programmesport.relief

import com.programmesport.map.GradeSections
import com.programmesport.map.RouteProfile

/**
 * Qualité du relief d'un profil (mandat §3.B) : sensibilité du D+/D- au seuil d'hystérésis, artefacts
 * probables du modèle numérique de terrain, et fiabilité d'une durée dépendant du relief. Aucun lissage
 * appliqué au profil : on MESURE l'incertitude, on ne la masque pas. Tronçons jamais recollés.
 */
object ElevationQuality {
    /** Nature de la source d'altitude, déclarée par l'appelant (jamais devinée). */
    enum class Source { DEM_IGN_RGE_ALTI, DEM_SRTM, RECEIVED_GPS, UNKNOWN }

    data class Band(val thresholdM: Double, val ascentM: Double, val descentM: Double)

    data class Artefact(val leg: Int, val startM: Double, val endM: Double, val windowPercent: Double)

    data class Report(
        val source: Source,
        /** D+/D- par seuil d'hystérésis (0, 1, 3, 5, 10 m) ; null si relief incomplet. */
        val bands: List<Band>?,
        /** (D+ à 0 m − D+ à 10 m) / D+ à 3 m : part du D+ qui dépend du bruit. */
        val ascentSpread: Double?,
        val reliefCoverage: Double,
        val artefacts: List<Artefact>,
        /** Vrai seulement si relief complet, couverture ≥ 95 % et D+ peu sensible au seuil (< 35 %). */
        val durationReliable: Boolean,
        val noticesFr: List<String>,
    )

    val THRESHOLDS = listOf(0.0, 1.0, 3.0, 5.0, 10.0)

    /** Hystérésis identique à `RouteMath.ascent` (3 m) quand thresholdM = 3. */
    fun gainLoss(z: List<Double>, thresholdM: Double): Pair<Double, Double> {
        var anchor = z.first(); var up = 0.0; var down = 0.0
        for (v in z.drop(1)) {
            val d = v - anchor
            if (thresholdM == 0.0) { if (d > 0) up += d else down -= d; anchor = v }
            else if (d >= thresholdM) { up += d; anchor = v } else if (-d >= thresholdM) { down -= d; anchor = v }
        }
        return up to down
    }

    fun assess(profile: RouteProfile, source: Source, grades: GradeSections.Result = GradeSections.analyse(profile), artefactPercent: Double = 60.0): Report {
        val legs = profile.legs.map { l -> l.samples.map { it.elevationM } }
        val complete = profile.index.legs.all { profile.legs[it.index].samples.size >= 2 }
        val bands = if (!complete) null else THRESHOLDS.map { t ->
            val (u, d) = legs.filter { it.size >= 2 }.map { gainLoss(it, t) }.fold(0.0 to 0.0) { a, b -> a.first + b.first to a.second + b.second }
            Band(t, u, d)
        }
        val spread = bands?.let { b -> val ref = b.first { it.thresholdM == 3.0 }.ascentM; if (ref <= 0) null else (b.first().ascentM - b.last().ascentM) / ref }
        val artefacts = if (source == Source.DEM_SRTM || source == Source.DEM_IGN_RGE_ALTI || source == Source.UNKNOWN)
            grades.sections.filter { it.steepestWindowPercent >= artefactPercent }.map { Artefact(it.leg, it.startM, it.endM, it.steepestWindowPercent) } else emptyList()
        val reliable = complete && grades.coverage >= 0.95 && (spread == null || spread < 0.35)
        val notices = buildList {
            add("Pentes calculées sur un modèle de relief (${source.name}), pas mesurées sur le sentier ; un lacet ou un escalier peut différer fortement.")
            if (!complete) add("Relief incomplet : dénivelé total et durée liée au relief non calculés.")
            spread?.let { if (it >= 0.35) add("Dénivelé sensible au bruit du modèle : ${"%.0f".format(java.util.Locale.ROOT, it * 100)} % d'écart selon le seuil retenu.") }
            if (artefacts.isNotEmpty()) add("${artefacts.size} portion(s) au-delà de ${artefactPercent.toInt()} % : falaise ou artefact du modèle probable, à ne pas lire comme la pente du chemin.")
            if (source == Source.DEM_SRTM) add("SRTM : résolution ~30 m, précision verticale de l'ordre de 10 m ; absent au-delà de 60° N/56° S.")
        }
        return Report(source, bands, spread, grades.coverage, artefacts, reliable, notices)
    }
}
