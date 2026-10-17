package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.RouteMath

/**
 * Solutions candidates (pour Work) aux limites de format observées : GpxImport refuse > 50 traces, > 20 000 points, > 4 Mo ;
 * le relief échantillonné à part (IGN) était perdu à l'export. Chaque adaptation est EXPLICITE, mesurée et réversible :
 * rien n'est fait en silence, l'original reste la vérité.
 */
object GpxFormatAdapt {
    const val MAX_TRACKS = 50
    const val MAX_POINTS = 20_000

    data class Filled(val segment: Segment, val filled: Int, val left: Int, val noteFr: String?)

    /**
     * Altitude des points depuis le profil d'une autre source (ex. RGE ALTI) : échantillon le plus proche, cherché vers
     * l'avant seulement (aller-retour correct), à moins de [toleranceM] ; au-delà, l'altitude reste inconnue.
     * Altitudes déjà présentes jamais remplacées.
     */
    fun elevationFromProfile(s: Segment, toleranceM: Double = 30.0, window: Int = 400): Filled {
        val prof = s.elevationProfile.filter { it.elevation != null }
        if (prof.isEmpty() || s.geometry.flatten().none { it.elevation == null }) return Filled(s, 0, s.geometry.flatten().count { it.elevation == null }, null)
        var j = 0; var filled = 0; var left = 0
        val g = s.geometry.map { part -> part.map { p ->
            if (p.elevation != null) return@map p
            var best = -1; var bd = Double.MAX_VALUE
            for (k in j until minOf(prof.size, j + window)) { val d = RouteMath.distance(p, prof[k]); if (d < bd) { bd = d; best = k } }
            if (best >= 0 && bd <= toleranceM) { j = best; filled++; p.copy(elevation = prof[best].elevation) } else { left++; p }
        } }
        val note = "Altitude de $filled point(s) reprise du profil « ${s.elevationSource ?: "source séparée"} » (échantillon à ≤ ${toleranceM.toInt()} m)" +
            (if (left > 0) " ; $left point(s) sans échantillon proche : altitude inconnue." else ".")
        return Filled(s.copy(geometry = g), filled, left, note)
    }

    data class Simplified(val itinerary: Itinerary, val pointsBefore: Int, val pointsAfter: Int, val maxDeviationM: Double,
                          val ascentBefore: Map<String, Double?>, val ascentAfter: Map<String, Double?>, val noteFr: String?,
                          /** Écart d'altitude max entre un point retiré et l'altitude interpolée du tracé allégé (null si sans altitude). */
                          val maxVerticalDeviationM: Double? = null)

    /** Réduction Douglas-Peucker par tronçon jusqu'à [maxPoints] ; extrémités de chaque tronçon (lacunes, transitions) conservées. */
    fun simplify(it: Itinerary, maxPoints: Int = MAX_POINTS): Simplified {
        val before = it.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } }
        fun asc(i: Itinerary) = i.segments.associate { s -> s.id to s.geometry.mapNotNull { g -> RouteMath.ascent(g) }.takeIf { a -> a.size == s.geometry.size && a.isNotEmpty() }?.sum() }
        if (before <= maxPoints) return Simplified(it, before, before, 0.0, asc(it), asc(it), null)
        var lo = 0.0; var hi = 2000.0; var best: Itinerary? = null
        repeat(24) { _ ->
            val eps = (lo + hi) / 2
            val c = it.copy(segments = it.segments.map { s -> s.copy(geometry = s.geometry.map { g -> dp(g, eps) }) })
            if (c.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } } <= maxPoints) { best = c; hi = eps } else lo = eps
        }
        val out = best ?: it
        val dev = it.segments.zip(out.segments).maxOf { (a, b) -> a.geometry.zip(b.geometry).maxOfOrNull { (ga, gb) -> ga.maxOf { p -> distToPolyline(p, gb) } } ?: 0.0 }
        val vdev = it.segments.zip(out.segments).flatMap { (a, b) -> a.geometry.zip(b.geometry).map { (ga, gb) -> vertical(ga, gb) } }.filterNotNull().maxOrNull()
        val after = out.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } }
        return Simplified(out, before, after, dev, asc(it), asc(out),
            "Tracé allégé de $before à $after points pour respecter la limite de relecture ; écart maximal ${"%.1f".format(java.util.Locale.ROOT, dev)} m" +
            (vdev?.let { v -> ", ${"%.1f".format(java.util.Locale.ROOT, v)} m en altitude" } ?: "") + ", dénivelé recalculé à vérifier.", vdev)
    }

    /** Même allègement pour un itinéraire simple (tronçons conservés) ; renvoie la route allégée et le constat. */
    fun simplifyRoute(r: com.programmesport.RunningRoute, maxPoints: Int = MAX_POINTS): Pair<com.programmesport.RunningRoute, Simplified> {
        val parts = r.segments.ifEmpty { listOf(r.points) }
        val sim = simplify(Itinerary(r.id, r.name, listOf(Segment("s1", Discipline.CUSTOM, parts, GeometryOrigin.IMPORTED)), emptyList()), maxPoints)
        val g = sim.itinerary.segments.single().geometry
        return r.copy(points = g.flatten(), segments = if (r.segments.isEmpty()) emptyList() else g) to sim
    }

    /** Export découpé en fichiers relisibles (≤ 50 traces, ≤ 20 000 points chacun), transitions frontière conservées. */
    fun writeParts(it: Itinerary, maxTracks: Int = MAX_TRACKS, maxPoints: Int = MAX_POINTS): List<MultisportGpx.Written> {
        val groups = mutableListOf<MutableList<Int>>(); var pts = 0
        it.segments.forEachIndexed { i, s ->
            val n = s.geometry.sumOf { g -> g.size }
            require(n <= maxPoints) { "Segment ${s.id} : $n points > $maxPoints, alléger d'abord (simplify)" }
            if (groups.isEmpty() || groups.last().size >= maxTracks || pts + n > maxPoints) { groups += mutableListOf<Int>(); pts = 0 }
            groups.last() += i; pts += n
        }
        // Identité du lot = empreinte de l'itinéraire complet : des parties de deux itinéraires ne s'assemblent jamais.
        val lot = Multisport.analyse(it).fingerprint.filter { c -> c in "0123456789abcdef" }.take(16).padEnd(16, '0')
        return groups.mapIndexed { k, idx ->
            val sub = Itinerary(it.id, it.name, idx.map { i -> it.segments[i] }, idx.dropLast(1).map { i -> it.transitions[i] })
            val trailing = if (k < groups.lastIndex) it.transitions[idx.last()] else null
            MultisportGpx.write(sub, MultisportGpx.Part(k + 1, groups.size, idx.first(), lot), trailing)
        }
    }

    data class Rejoined(val itinerary: Itinerary?, val noticesFr: List<String>) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(noticesFr)
    }

    /** Relecture d'un export découpé : toutes les parties, même total, sans trou ; sinon rien n'est assemblé. */
    fun readParts(files: List<ByteArray>, at: Long, id: String = "importé"): Rejoined {
        val reads = files.map { MultisportGpx.read(it, at, id) }
        val parts = reads.mapNotNull { r -> r.part?.let { p -> p to r } }.sortedBy { it.first.k }
        val n = parts.firstOrNull()?.first?.n
        if (parts.map { it.first.lot }.distinct().let { l -> l.size != 1 || l[0] == null })
            return Rejoined(null, listOf("Parties d'itinéraires différents (ou sans identifiant de lot) : rien n'est assemblé."))
        if (parts.size != reads.size || n == null || parts.map { it.first.k } != (1..n).toList() || parts.any { it.first.n != n })
            return Rejoined(null, listOf("Parties manquantes, en double ou étrangères : rien n'est assemblé."))
        var expected = 0
        parts.forEach { (p, r) -> if (p.offset != expected) return Rejoined(null, listOf("Parties incohérentes (décalage ${p.offset} ≠ $expected)."))
            expected += r.itinerary.segments.size }
        val segs = parts.flatMap { it.second.itinerary.segments }.mapIndexed { i, s -> s.copy(id = "s${i + 1}") }
        val trs = parts.flatMap { (_, r) -> r.itinerary.transitions + listOfNotNull(r.trailing) }.mapIndexed { i, t -> t.copy(id = "t${i + 1}") }
        return Rejoined(Itinerary(id, parts.first().second.itinerary.name, segs, trs), parts.flatMap { it.second.noticesFr }.distinct())
    }

    /** Écart vertical : chaque point d'origine contre l'altitude interpolée (par rang) entre les points gardés qui l'encadrent. */
    private fun vertical(orig: List<GeoPoint>, kept: List<GeoPoint>): Double? {
        if (orig.any { it.elevation == null }) return null
        var k = 0; var md = 0.0; var ia = 0
        for (i in orig.indices) {
            if (k + 1 < kept.size && orig[i] == kept[k + 1]) { k++; ia = i }
            if (orig[i] == kept[k]) { ia = i; continue }
            val ib = (i until orig.size).first { orig[it] == kept[k + 1] }
            val z = kept[k].elevation!! + (kept[k + 1].elevation!! - kept[k].elevation!!) * (i - ia).toDouble() / (ib - ia)
            md = maxOf(md, kotlin.math.abs(orig[i].elevation!! - z))
        }
        return md
    }

    private fun dp(g: List<GeoPoint>, eps: Double): List<GeoPoint> {
        if (g.size < 3) return g
        val keep = BooleanArray(g.size); keep[0] = true; keep[g.lastIndex] = true
        val stack = ArrayDeque<Pair<Int, Int>>().apply { add(0 to g.lastIndex) }
        while (stack.isNotEmpty()) {
            val (a, b) = stack.removeLast(); var idx = -1; var md = 0.0
            for (i in a + 1 until b) {
                // Écart plan ET vertical (altitude interpolée linéairement par rang) : le relief ne disparaît pas sous l'allègement.
                val ea = g[a].elevation; val eb = g[b].elevation; val ei = g[i].elevation
                val dz = if (ea != null && eb != null && ei != null) kotlin.math.abs(ei - (ea + (eb - ea) * (i - a).toDouble() / (b - a))) else 0.0
                val d = maxOf(segDist(g[i], g[a], g[b]), dz); if (d > md) { md = d; idx = i } }
            if (idx >= 0 && md > eps) { keep[idx] = true; stack.add(a to idx); stack.add(idx to b) }
        }
        return g.filterIndexed { i, _ -> keep[i] }
    }
    private fun distToPolyline(p: GeoPoint, l: List<GeoPoint>) = if (l.size == 1) RouteMath.distance(p, l[0]) else l.zipWithNext().minOf { (a, b) -> segDist(p, a, b) }
    private fun segDist(p: GeoPoint, a: GeoPoint, b: GeoPoint): Double {
        val k = Math.cos(Math.toRadians(a.lat)) * 111_320.0; val m = 110_540.0
        val ax = 0.0; val ay = 0.0
        fun dl(x: Double) = ((x + 540) % 360) - 180
        val bx = dl(b.lon - a.lon) * k; val by = (b.lat - a.lat) * m; val px = dl(p.lon - a.lon) * k; val py = (p.lat - a.lat) * m
        val l2 = bx * bx + by * by; val t = if (l2 == 0.0) 0.0 else ((px - ax) * bx + (py - ay) * by).div(l2).coerceIn(0.0, 1.0)
        val dx = px - t * bx; val dy = py - t * by; return Math.sqrt(dx * dx + dy * dy)
    }
}
