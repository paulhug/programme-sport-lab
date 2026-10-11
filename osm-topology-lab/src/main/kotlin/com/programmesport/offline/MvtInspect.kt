package com.programmesport.offline

/**
 * Inspection minimale d'une tuile Mapbox Vector Tile 2.1 (protobuf) : noms de couches, clés et valeurs texte par clé.
 * Sert à VÉRIFIER un style (couches et valeurs de filtres réellement présentes), pas à dessiner. Entrée hostile → [PmTiles.Invalid].
 */
object MvtInspect {
    data class Layer(val name: String, val values: Map<String, Set<String>>, val features: Int)

    fun layers(tile: ByteArray): List<Layer> {
        val out = mutableListOf<Layer>(); val r = Pb(tile, 0, tile.size)
        while (r.more()) { val (f, w) = r.tag(); if (f == 3 && w == 2) { val (s, e) = r.lenRange(); out += layer(Pb(tile, s, e)) } else r.skip(w) }
        return out
    }
    private fun layer(r: Pb): Layer {
        var name = ""; val keys = mutableListOf<String>(); val vals = mutableListOf<String?>(); val feats = mutableListOf<IntArray>()
        while (r.more()) { val (f, w) = r.tag()
            when {
                f == 1 && w == 2 -> name = r.string()
                f == 3 && w == 2 -> keys += r.string()
                f == 4 && w == 2 -> { val (s, e) = r.lenRange(); val v = Pb(r.b, s, e); var str: String? = null
                    while (v.more()) { val (vf, vw) = v.tag(); if (vf == 1 && vw == 2) str = v.string() else v.skip(vw) }; vals += str }
                f == 2 && w == 2 -> { val (s, e) = r.lenRange(); val ft = Pb(r.b, s, e); var tags = IntArray(0)
                    while (ft.more()) { val (ff, fw) = ft.tag(); if (ff == 2 && fw == 2) { val (ts, te) = ft.lenRange(); val tp = Pb(r.b, ts, te); val l = mutableListOf<Int>(); while (tp.more()) l += tp.varint().toInt(); tags = l.toIntArray() } else ft.skip(fw) }
                    feats += tags }
                else -> r.skip(w)
            } }
        val m = HashMap<String, MutableSet<String>>()
        feats.forEach { t -> var i = 0; while (i + 1 < t.size) { val k = keys.getOrNull(t[i]); val v = vals.getOrNull(t[i + 1]); if (k != null) m.getOrPut(k) { HashSet() }.apply { if (v != null) add(v) }; i += 2 } }
        return Layer(name, m, feats.size)
    }
    private class Pb(val b: ByteArray, var p: Int, val end: Int) {
        init { if (p < 0 || end > b.size || p > end) throw PmTiles.Invalid("Tuile MVT tronquée") }
        fun more() = p < end
        fun varint(): Long { var r = 0L; var s = 0; while (true) { if (p >= end || s > 63) throw PmTiles.Invalid("Tuile MVT tronquée"); val c = b[p++].toInt() and 0xff; r = r or ((c and 0x7f).toLong() shl s); if (c and 0x80 == 0) return r; s += 7 } }
        fun tag(): Pair<Int, Int> { val t = varint(); return (t ushr 3).toInt() to (t and 7).toInt() }
        fun lenRange(): Pair<Int, Int> { val l = varint(); if (l < 0 || l > end - p) throw PmTiles.Invalid("Tuile MVT tronquée"); val s = p; p += l.toInt(); return s to p }
        fun string(): String { val (s, e) = lenRange(); return String(b, s, e - s, Charsets.UTF_8) }
        fun skip(w: Int) { when (w) { 0 -> varint(); 1 -> p += 8; 2 -> lenRange(); 5 -> p += 4; else -> throw PmTiles.Invalid("Type protobuf $w inconnu") }; if (p > end) throw PmTiles.Invalid("Tuile MVT tronquée") }
    }
}
