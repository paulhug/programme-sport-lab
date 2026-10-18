package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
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
                          val maxVerticalDeviationM: Double? = null,
                          /** Faux si la tolérance d'écart ne suffit pas à passer sous [maxPoints] : l'original est conservé. */
                          val withinLimit: Boolean = true)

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
        val dev = it.segments.zip(out.segments).maxOf { (a, b) -> a.geometry.zip(b.geometry).maxOfOrNull { (ga, gb) -> planDeviation(ga, gb) } ?: 0.0 }
        val vdev = it.segments.zip(out.segments).flatMap { (a, b) -> a.geometry.zip(b.geometry).map { (ga, gb) -> vertical(ga, gb) } }.filterNotNull().maxOrNull()
        val after = out.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } }
        val within = after <= maxPoints
        val note = if (within)
            "Tracé allégé de $before à $after points pour respecter la limite de relecture ; écart maximal ${"%.1f".format(java.util.Locale.ROOT, dev)} m" +
                (vdev?.let { v -> ", ${"%.1f".format(java.util.Locale.ROOT, v)} m en altitude" } ?: "") + ", dénivelé recalculé à vérifier."
        else
            "Allègement insuffisant pour rester relisible : $after points restent au-delà de $maxPoints (tolérance d'écart poussée à 2 000 m). Tracé d'origine conservé, rien n'est retiré."
        return Simplified(out, before, after, dev, asc(it), asc(out), note, vdev, within)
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

    /**
     * Export puis réimport d'un itinéraire long. Le découpage sans perte est préféré.
     * L'allègement n'est qu'une proposition mesurée : l'objet reçu n'est pas modifié.
     * Un fichier unique illisible n'est pas présenté comme la sortie à garder.
     */
    data class Exchange(
        val pointCount: Int,
        val writtenTrackCount: Int,
        val raw: MultisportGpx.Written,
        val rawReimportable: Boolean,
        val losslessParts: List<MultisportGpx.Written>?,
        val lightened: Simplified?,
        val proposalParts: List<MultisportGpx.Written>?,
        val rejoined: Itinerary?,
        val rejoinedFromLightened: Boolean,
        val noticesFr: List<String>,
        val elapsedMs: Long,
    ) {
        val codes: List<com.programmesport.messages.OutdoorMessage>
            get() = com.programmesport.messages.OutdoorMessage.codes(noticesFr + raw.noticesFr + listOfNotNull(lightened?.noteFr))
    }

    fun exchange(it: Itinerary): Exchange {
        val t0 = System.nanoTime()
        val pointCount = it.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } }
        val writtenTrackCount = it.segments.count { s -> s.geometry.sumOf { g -> g.size } >= 2 }
        val raw = MultisportGpx.write(it)
        val rawReimportable = raw.bytes.size <= GpxImport.MAX_BYTES && runCatching { GpxImport.parse(raw.bytes, 0) }.isSuccess
        val dense = it.segments.any { s -> s.geometry.sumOf { g -> g.size } > MAX_POINTS }
        val notes = mutableListOf<String>()
        var lossless: List<MultisportGpx.Written>? = null
        var light: Simplified? = null
        var proposal: List<MultisportGpx.Written>? = null
        var rejoined: Itinerary? = null
        var fromLight = false
        if (!dense) {
            val parts = writeParts(it)
            val readable = parts.all { p -> p.bytes.size <= GpxImport.MAX_BYTES && runCatching { GpxImport.parse(p.bytes, 0) }.isSuccess }
            if (readable) {
                lossless = parts
                val back = readParts(parts.map { p -> p.bytes }, 0)
                rejoined = back.itinerary
                notes += back.noticesFr
                notes += if (parts.size > 1)
                    "Export en ${parts.size} parties : chaque fichier reste dans les limites de relecture. Aucun point retiré."
                else "Un seul fichier suffit. Aucun point retiré."
                if (rejoined == null) notes += "Découpage produit, mais l'assemblage a été refusé. Rien n'est inventé à la place."
            } else notes += "Des parties dépassent encore la relecture. Rien n'est substitué."
        } else {
            light = simplify(it)
            if (light.noteFr != null) notes += light.noteFr
            if (light.withinLimit) {
                val parts = runCatching { writeParts(light.itinerary) }.getOrNull()
                val readable = parts != null && parts.all { p -> p.bytes.size <= GpxImport.MAX_BYTES && runCatching { GpxImport.parse(p.bytes, 0) }.isSuccess }
                if (readable && parts != null) {
                    proposal = parts
                    rejoined = readParts(parts.map { p -> p.bytes }, 0).itinerary
                    fromLight = rejoined != null
                    notes += "Proposition allégée relisible en ${parts.size} fichier(s). Le tracé d'origine n'est pas remplacé."
                } else notes += "La proposition allégée n'est pas relisible. Le tracé d'origine est conservé."
            }
        }
        if (!rawReimportable) notes += "Le fichier unique n'est pas relisible (${raw.bytes.size} octets, $pointCount points, $writtenTrackCount traces avec géométrie)."
        return Exchange(
            pointCount, writtenTrackCount, raw, rawReimportable, lossless, light, proposal, rejoined, fromLight, notes,
            (System.nanoTime() - t0) / 1_000_000,
        )
    }

    /** Indices des sommets conservés, dans l'ordre. Null si [kept] n'est pas une sous-suite de [orig]. */
    private fun keptIndex(orig: List<GeoPoint>, kept: List<GeoPoint>): IntArray? {
        val idx = IntArray(kept.size)
        var k = 0
        for (i in orig.indices) if (k < kept.size && orig[i] == kept[k]) { idx[k] = i; k++ }
        return if (k == kept.size) idx else null
    }

    /** Écart plan au segment conservé qui encadre le point. Linéaire, pas la distance à toute la polyligne. */
    private fun planDeviation(orig: List<GeoPoint>, kept: List<GeoPoint>): Double {
        if (orig.isEmpty() || kept.isEmpty()) return 0.0
        val idx = keptIndex(orig, kept) ?: return orig.maxOf { p -> distToPolyline(p, kept) }
        if (kept.size == 1) return orig.maxOf { p -> RouteMath.distance(p, kept[0]) }
        var md = 0.0
        for (s in 0 until kept.lastIndex) {
            val a = idx[s]; val b = idx[s + 1]
            for (i in a + 1 until b) md = maxOf(md, segDist(orig[i], kept[s], kept[s + 1]))
        }
        return md
    }

    /** Écart vertical : chaque point d'origine contre l'altitude interpolée (par rang) entre les points gardés qui l'encadrent. */
    private fun vertical(orig: List<GeoPoint>, kept: List<GeoPoint>): Double? {
        if (kept.size < 2 || orig.any { it.elevation == null } || kept.any { it.elevation == null }) return null
        val idx = keptIndex(orig, kept) ?: return null
        var md = 0.0
        for (s in 0 until kept.lastIndex) {
            val ia = idx[s]; val ib = idx[s + 1]
            if (ib <= ia) continue
            val za = kept[s].elevation!!; val zb = kept[s + 1].elevation!!
            for (i in ia + 1 until ib) {
                val z = za + (zb - za) * (i - ia).toDouble() / (ib - ia)
                md = maxOf(md, kotlin.math.abs(orig[i].elevation!! - z))
            }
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
