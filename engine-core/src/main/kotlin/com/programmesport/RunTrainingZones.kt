package com.programmesport

import kotlin.math.roundToInt

/**
 * Zones d'entraînement de course dérivées UNIQUEMENT d'un test standardisé valide (P0, famille 2).
 *
 * ## Ce que ce fichier ne fait jamais
 * - Il n'invente aucune VMA : sans test Luc Léger ou Cooper valide et daté, `fromTest` rend
 *   null avec la raison ; aucune valeur par défaut, aucun « 60 % de la vitesse max supposée ».
 * - Il n'extrapole pas : la VMA vient du protocole réel (vitesse du dernier palier complet
 *   pour Luc Léger ; pour le Cooper, VO2max estimée puis convertie en vitesse — dit comme
 *   ESTIMATION avec sa limite, jamais comme une mesure).
 *
 * ## Unités (CW-ENGINES-002, défaut corrigé)
 * `VmaReference.vmaMs` est en m/s. `ShuttleBenchmark.speed` rend des km/h (protocole Léger) :
 * la conversion km/h → m/s est explicite ([KMH_PER_MS]). Auparavant la vitesse du palier était
 * lue comme des m/s (palier 6 = « 11 m/s ») et le Cooper donnait `d × 105 / 12 000` m/s
 * (22,75 m/s pour 2600 m), d'où des allures de 42 à 99 s/km.
 * - Il ne convertit pas une discipline en une autre et ne touche pas aux zones FC (données
 *   capteur : Work).
 *
 * ## Zones exposées (part des vitesses de VMA, fractions usuelles, bornées et sourcées)
 * ENDURANCE (0.60–0.72) · FOND/TEMPO (0.72–0.82) · SEUIL (0.82–0.92) · VMA (0.92–1.05)
 * Les fenêtres d'allure en s/km et km/h (tapis) découlent de la VMA ; l'incertitude de
 * l'estimation est transportée dans chaque zone.
 */
object RunTrainingZones {
    private const val DAY = 86_400_000L

    /** Fenêtre de validité du test servant de référence (28 j, même règle que le spécifique course). */
    const val WINDOW_DAYS = 28

    /** 1 m/s = 3,6 km/h. */
    const val KMH_PER_MS = 3.6

    /**
     * Cooper (1968) : VO2max (ml/kg/min) = (distance en 12 min, m − 504,9) / 44,73.
     * Cooper K.H., « A means of assessing maximal oxygen intake. Correlation between field
     * and treadmill testing », JAMA 203(3):201–204, 1968.
     */
    const val COOPER_INTERCEPT_M = 504.9
    const val COOPER_SLOPE_M_PER_ML = 44.73

    /**
     * Coût énergétique de la course sur piste, 8 à 25 km/h : VO2 (ml/kg/min) ≈ 3,5 × vitesse
     * (km/h). Léger L., Mercier D., « Gross energy cost of horizontal treadmill and track
     * running », Sports Medicine 1:270–277, 1984 (doi:10.2165/00007256-198401040-00003).
     */
    const val TRACK_VO2_PER_KMH = 3.5

    enum class ZoneKind(val label: String, val lowFraction: Double, val highFraction: Double) {
        ENDURANCE("Endurance fondamentale", 0.60, 0.72),
        TEMPO("Tempo / fond actif", 0.72, 0.82),
        SEUIL("Seuil", 0.82, 0.92),
        VMA("VMA", 0.92, 1.05),
    }

    data class PaceWindow(
        val kind: ZoneKind,
        /** Allure la plus rapide de la zone (s/km) — la plus petite valeur. */
        val fastestSecondsPerKm: Int,
        /** Allure la plus lente de la zone (s/km). */
        val slowestSecondsPerKm: Int,
    ) {
        init {
            require(fastestSecondsPerKm > 0 && slowestSecondsPerKm >= fastestSecondsPerKm) { "Fenêtre d'allure invalide." }
        }

        /** Vitesse haute de la zone en km/h (tapis). */
        val fastestKmh: Double = 3600.0 / fastestSecondsPerKm
        val slowestKmh: Double = 3600.0 / slowestSecondsPerKm

        fun labelFr(): String =
            "${kind.label} : ${RunningGoals.paceLabel(fastestSecondsPerKm.toDouble())} à ${RunningGoals.paceLabel(slowestSecondsPerKm.toDouble())}/km" +
                " · ${"%.1f".format(slowestKmh)} à ${"%.1f".format(fastestKmh)} km/h"
    }

    data class VmaReference(
        /** VMA en m/s. */
        val vmaMs: Double,
        val at: Long,
        val basis: String,
        /** Une VMA issue du Cooper (Astrand) est une ESTIMATION ; un Luc Léger complet est une mesure de palier. */
        val estimated: Boolean,
    ) {
        init {
            require(vmaMs.isFinite() && vmaMs > 0) { "VMA invalide." }
        }

        val vmaKmh: Double = vmaMs * 3.6
        val vmaSecondsPerKm: Int = (1000.0 / vmaMs).roundToInt()
    }

    /**
     * VMA depuis un test Luc Léger valide : vitesse du DERNIER PALIER COMPLÈTEMENT réussi.
     * Aucune extrapolation au-delà du protocole ; le palier courant sans navette complète
     * ne compte pas.
     */
    fun fromShuttle(stage: Int, shuttle: Int, at: Long): VmaReference? {
        if (stage <= 0) return null
        // km/h du palier : 8,0 + 0,5 × palier (Léger L., Mercier D., Gadoury C., Lambert J.,
        // « The multistage 20 metre shuttle run test for aerobic fitness », J Sports Sci
        // 6(2):93–101, 1988, doi:10.1080/02640418808729800).
        val speedKmh = ShuttleBenchmark.speed(stage)
        // Le palier n'est réussi que si sa dernière navette est annoncée complète : 0/0 = aucun.
        if (shuttle <= 0) return null
        if (shuttle > ShuttleBenchmark.count(stage)) return null
        return VmaReference(speedKmh / KMH_PER_MS, at, "Luc Léger : palier $stage, navette $shuttle (${speedKmh} km/h du palier)", estimated = false)
    }

    /**
     * VMA depuis un test Cooper valide : distance maximale courue en 12 minutes.
     * VMA estimée : VO2max de Cooper (1968), puis vitesse de même coût sur piste
     * (Léger & Mercier 1984, VO2 ≈ 3,5 × km/h) — ESTIMATION dite comme telle, jamais une
     * mesure directe. DÉCISION À CONFIRMER : l'ancienne formule citait une « relation
     * d'Astrand ×105 » non retrouvée et dimensionnellement fausse ; la chaîne Cooper →
     * VO2max → VMA ci-dessus est la référence standard publiée.
     */
    fun fromCooper(distanceM: Double, at: Long): VmaReference? {
        if (!distanceM.isFinite() || distanceM <= COOPER_INTERCEPT_M) return null
        val vo2max = (distanceM - COOPER_INTERCEPT_M) / COOPER_SLOPE_M_PER_ML
        val vmaKmh = vo2max / TRACK_VO2_PER_KMH
        return VmaReference(vmaKmh / KMH_PER_MS, at, "Cooper : ${number(distanceM)} m en 12 min ; VMA estimée (Cooper 1968 puis Léger & Mercier 1984)", estimated = true)
    }

    /**
     * Référence applicable depuis un test standardisé daté ; null avec raison si absent,
     * périmé ou d'un protocole non-course. Aucune invention.
     */
    fun applicable(pack: Pack, tests: List<TestResult>, now: Long): Pair<VmaReference?, String?> {
        val leger = pack.tests.firstOrNull { it.id == "leger_20m" }
        val cooper = pack.tests.firstOrNull { it.id == "cooper_720" }
        val valid = tests.filter { t ->
            t.at in (now - WINDOW_DAYS * DAY)..now && t.attempt == t.id && t.context == "standardized" &&
                t.warmupDone && t.respected && t.deviations.isEmpty() && BenchmarkReducer.validResult(t)
        }
        val legerRef = valid
            .filter { leger != null && it.protocol == leger.id && it.shuttle != null && it.shuttle!!.stage > 0 }
            .maxByOrNull { it.at }
            ?.let { fromShuttle(it.shuttle!!.stage, it.shuttle!!.shuttle, it.at) }
        val cooperRef = valid
            .filter { cooper != null && it.protocol == cooper.id && it.distanceM != null }
            .maxByOrNull { it.at }
            ?.let { fromCooper(it.distanceM!!, it.at) }
        // Un Luc Léger complet (mesure de palier) prime sur un Cooper (estimation).
        val ref = legerRef ?: cooperRef
        return ref to if (ref == null)
            "Aucun test de course valide dans les $WINDOW_DAYS derniers jours : aucune zone ni allure spécifique ne peut être prescrite ; passez un Luc Léger ou un Cooper."
        else null
    }

    /** Fenêtre d'allure d'une zone depuis la VMA ; null si la référence manque. */
    fun paceWindow(reference: VmaReference?, kind: ZoneKind): PaceWindow? {
        val vma = reference ?: return null
        // Allure (s/km) = 1000 / (fraction × VMA m/s). Plus la fraction est haute, plus l'allure est rapide.
        val fastest = (1000.0 / (kind.highFraction * vma.vmaMs)).roundToInt()
        val slowest = (1000.0 / (kind.lowFraction * vma.vmaMs)).roundToInt()
        return PaceWindow(kind, fastest.coerceAtLeast(1), slowest.coerceAtLeast(fastest.coerceAtLeast(1)))
    }

    /** Toutes les fenêtres, avec l'estimation transportée. */
    fun allWindows(reference: VmaReference?): Map<ZoneKind, PaceWindow> =
        ZoneKind.entries.associateWith { paceWindow(reference, it)!!.copy() }

    /** Conversion s/km → km/h (tapis), sans arrondi trompeur. */
    fun kmh(secondsPerKm: Int): Double {
        require(secondsPerKm > 0) { "Allure invalide." }
        return 3600.0 / secondsPerKm
    }

    /** Conversion km/h → s/km ; null si la valeur est incohérente. */
    fun secondsPerKm(kmh: Double): Int? {
        if (!kmh.isFinite() || kmh <= 0) return null
        return (3600.0 / kmh).roundToInt()
    }
}
