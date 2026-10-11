package com.programmesport.map

import kotlin.math.abs

/**
 * Pentes LOCALISÉES le long d'un [RouteProfile] (mandat Grok Outdoor 2027, §3.B).
 *
 * Problème traité : `RouteProfile.slopes` d'engine-core ignore toute paire de points distants de moins
 * de 20 m. Sur une trace dense (GPS ou géométrie IGN rééchantillonnée tous les 5 m) il ne mesure donc
 * AUCUNE pente ; et il travaille sur une liste plate, sans distinguer les tronçons.
 *
 * Méthode, explicite et reproductible :
 * - la pente est mesurée sur une FENÊTRE glissante d'au moins [Options.windowM] mètres le long du
 *   tronçon, entre deux échantillons d'altitude réels (pas de lissage caché, pas de modèle de terrain) ;
 * - une fenêtre ne franchit jamais une jonction de tronçons ni un trou d'échantillonnage supérieur à
 *   [Options.maxSampleGapM] : la portion est alors déclarée sans relief exploitable ([Gap]) ;
 * - une section raide couvre exactement l'union des fenêtres raides de même sens : une rampe de 100 m
 *   ne rend pas raides les kilomètres suivants ;
 * - le résultat est une pente moyenne entre échantillons cartographiques. Ce n'est ni la pente
 *   maximale du terrain, ni une difficulté, ni une garantie de praticabilité.
 */
object GradeSections {
    data class Options(
        /** Longueur minimale de la fenêtre de mesure (m). */
        val windowM: Double = 100.0,
        /** Seuil, en % absolu, à partir duquel une fenêtre est signalée raide. */
        val steepPercent: Double = 15.0,
        /** Écart maximal entre deux échantillons d'altitude consécutifs avant de déclarer un trou (m). */
        val maxSampleGapM: Double = 250.0,
    ) {
        init {
            require(windowM.isFinite() && windowM >= 10.0) { "fenêtre ≥ 10 m" }
            require(steepPercent.isFinite() && steepPercent > 0.0)
            require(maxSampleGapM.isFinite() && maxSampleGapM >= windowM) { "trou maximal ≥ fenêtre" }
        }
    }

    enum class Direction { UP, DOWN }

    /** Portion raide, en distance le long de l'itinéraire (mêmes repères que [RouteIndex]). */
    data class Section(
        val leg: Int,
        val startM: Double,
        val endM: Double,
        val direction: Direction,
        /** Pente moyenne de la fenêtre la plus raide de la section (%, signée). */
        val steepestWindowPercent: Double,
        /** Pente moyenne entre les deux bornes de la section (%, signée). */
        val meanPercent: Double,
    ) {
        val lengthM: Double get() = endM - startM
    }

    enum class GapReason { LEG_WITHOUT_RELIEF, SAMPLE_GAP, BEFORE_FIRST_SAMPLE, AFTER_LAST_SAMPLE, RUN_SHORTER_THAN_WINDOW }

    /** Portion où AUCUNE pente n'est calculée ; elle n'est ni plate ni raide : inconnue. */
    data class Gap(val leg: Int, val startM: Double, val endM: Double, val reason: GapReason)

    data class Result(
        val options: Options,
        val sections: List<Section>,
        val gaps: List<Gap>,
        /** Longueur où une pente a effectivement été mesurée (m). */
        val analysedM: Double,
        val lengthM: Double,
        val maxUphillPercent: Double?,
        val maxDownhillPercent: Double?,
    ) {
        val coverage: Double get() = if (lengthM <= 0) 0.0 else (analysedM / lengthM).coerceIn(0.0, 1.0)
        /** Vrai si une partie de l'itinéraire n'a pas de pente mesurée : aucune conclusion globale possible. */
        val partial: Boolean get() = gaps.any { it.endM - it.startM > 1e-6 }
    }

    private data class Window(val startM: Double, val endM: Double, val percent: Double)

    fun analyse(profile: RouteProfile, options: Options = Options()): Result {
        val sections = mutableListOf<Section>()
        val gaps = mutableListOf<Gap>()
        var analysed = 0.0
        var maxUp: Double? = null
        var maxDown: Double? = null
        for (leg in profile.index.legs) {
            val samples = profile.legs[leg.index].samples
            if (samples.size < 2) {
                if (leg.lengthM > 0) gaps += Gap(leg.index, leg.startM, leg.endM, GapReason.LEG_WITHOUT_RELIEF)
                continue
            }
            if (samples.first().distanceM - leg.startM > 1e-6)
                gaps += Gap(leg.index, leg.startM, samples.first().distanceM, GapReason.BEFORE_FIRST_SAMPLE)
            // Suites d'échantillons sans trou.
            val runs = mutableListOf<List<RouteProfile.Sample>>()
            var current = mutableListOf(samples.first())
            for (s in samples.drop(1)) {
                if (s.distanceM - current.last().distanceM > options.maxSampleGapM) {
                    runs += current
                    gaps += Gap(leg.index, current.last().distanceM, s.distanceM, GapReason.SAMPLE_GAP)
                    current = mutableListOf(s)
                } else current += s
            }
            runs += current
            for (run in runs) {
                val runLength = run.last().distanceM - run.first().distanceM
                if (runLength < options.windowM) {
                    if (runLength > 0) gaps += Gap(leg.index, run.first().distanceM, run.last().distanceM, GapReason.RUN_SHORTER_THAN_WINDOW)
                    continue
                }
                analysed += runLength
                val windows = windows(run, options.windowM)
                windows.forEach { w ->
                    if (w.percent > 0) maxUp = maxOf(maxUp ?: w.percent, w.percent)
                    if (w.percent < 0) maxDown = minOf(maxDown ?: w.percent, w.percent)
                }
                sections += merge(leg.index, run, windows.filter { abs(it.percent) >= options.steepPercent })
            }
            if (leg.endM - samples.last().distanceM > 1e-6)
                gaps += Gap(leg.index, samples.last().distanceM, leg.endM, GapReason.AFTER_LAST_SAMPLE)
        }
        return Result(options, sections.sortedBy { it.startM }, gaps.sortedBy { it.startM }, analysed, profile.index.lengthM, maxUp, maxDown)
    }

    /** Pour chaque échantillon i, la première fenêtre [i, j] d'au moins `windowM` (deux pointeurs, O(n)). */
    private fun windows(run: List<RouteProfile.Sample>, windowM: Double): List<Window> {
        val out = ArrayList<Window>()
        var j = 0
        for (i in run.indices) {
            if (j <= i) j = i + 1
            while (j < run.size && run[j].distanceM - run[i].distanceM < windowM) j++
            if (j >= run.size) break
            val span = run[j].distanceM - run[i].distanceM
            out += Window(run[i].distanceM, run[j].distanceM, 100.0 * (run[j].elevationM - run[i].elevationM) / span)
        }
        return out
    }

    private fun merge(leg: Int, run: List<RouteProfile.Sample>, steep: List<Window>): List<Section> {
        val out = mutableListOf<Section>()
        var start = 0.0; var end = 0.0; var dir: Direction? = null; var steepest = 0.0
        fun flush() {
            val d = dir ?: return
            val zStart = run.first { abs(it.distanceM - start) < 1e-9 }.elevationM
            val zEnd = run.first { abs(it.distanceM - end) < 1e-9 }.elevationM
            out += Section(leg, start, end, d, steepest, 100.0 * (zEnd - zStart) / (end - start))
            dir = null
        }
        for (w in steep) {
            val d = if (w.percent > 0) Direction.UP else Direction.DOWN
            if (dir == d && w.startM <= end + 1e-9) {
                end = maxOf(end, w.endM)
                if (abs(w.percent) > abs(steepest)) steepest = w.percent
            } else {
                flush()
                start = w.startM; end = w.endM; dir = d; steepest = w.percent
            }
        }
        flush()
        return out
    }
}
