package com.programmesport.place

import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Mesures JVM sur les dumps complets (~/data/geonames, hors git). Ignoré si absents. Chiffres JVM hôte, pas Android. */
class GeoNamesBench {
    private val d = File(System.getProperty("user.home"), "data/geonames")
    private fun zipped(f: File): Long { val b = ByteArrayOutputStream(); java.util.zip.GZIPOutputStream(b).use { z -> f.inputStream().use { it.copyTo(z) } }; return b.size().toLong() }
    @Test fun mesures() {
        assumeTrue(File(d, "derived-base.tsv").isFile)
        val a1 = GeoNamesIndex.adminNames(File(d, "admin1CodesASCII.txt").readLines().asSequence())
        val a2 = GeoNamesIndex.adminNames(File(d, "admin2Codes.txt").readLines().asSequence())
        val co = GeoNamesIndex.countryNames(File(d, "countryInfo.txt").readLines().asSequence())
        // base15000 / base1000 : équivalents cities15000 / cities1000 (filtre population sur cities500).
        fun lines(p: String) = when (p) {
            "base15000" -> File(d, "derived-base.tsv").readLines().asSequence().filter { (it.split('\t')[10].toLongOrNull() ?: 0) >= 15000 }
            "base1000" -> File(d, "derived-base.tsv").readLines().asSequence().filter { (it.split('\t')[10].toLongOrNull() ?: 0) >= 1000 }
            else -> File(d, "derived-$p.tsv").readLines().asSequence() }
        listOf(listOf("base15000"), listOf("base1000"), listOf("base"), listOf("FR"), listOf("FJ"), listOf("base", "FR", "FJ")).forEach { packs ->
            System.gc()
            val t0 = System.nanoTime(); val out = ByteArrayOutputStream()
            GeoNamesIndex.build(packs.map { p -> p to lines(p) }, a1, a2, co, out)
            val build = (System.nanoTime() - t0) / 1e6
            val f = File(d, "index-${packs.joinToString("+")}.gnx"); f.writeBytes(out.toByteArray()); val size = f.length()
            out.reset()
            System.gc(); Thread.sleep(200); System.gc(); val rt = Runtime.getRuntime(); val m0 = rt.totalMemory() - rt.freeMemory()
            // Variante projetée en mémoire : tas mesuré AVANT le chargement tas (références retenues pendant la mesure).
            val tm = System.nanoTime(); val mapped = GeoNamesIndex.map(f); val mapMs = (System.nanoTime() - tm) / 1e6
            System.gc(); val mapHeap = (rt.totalMemory() - rt.freeMemory() - m0) / 1e6
            val probe = listOf("Springfield", "San José", "Genf", "東京", "Москва", "Αθήνα", "Suva", "Ceillac", "Paris", "s", "xyzzyqwv")
            val mappedAnswers = probe.map { mapped.find(it) }
            repeat(300) { mapped.find(probe[it % probe.size]) }
            val mlat = (0 until 2000).map { val q = probe[it % probe.size]; val t = System.nanoTime(); mapped.find(q); (System.nanoTime() - t) / 1e3 }.sorted()
            println("GNBENCH-MAP ${packs.joinToString("+")} : projection ${"%.1f".format(mapMs)} ms, tas ≈ ${"%.1f".format(mapHeap)} Mo, requêtes p50 ${"%.0f".format(mlat[1000])} µs p95 ${"%.0f".format(mlat[1900])} µs (JVM, cache page chaud)")
            System.gc(); Thread.sleep(200); System.gc()
            val m0h = rt.totalMemory() - rt.freeMemory()
            val t1 = System.nanoTime(); val idx = f.inputStream().use { GeoNamesIndex.load(it) }; val load = (System.nanoTime() - t1) / 1e6
            System.gc(); val heap = (rt.totalMemory() - rt.freeMemory() - m0h) / 1e6
            org.junit.Assert.assertEquals("projection ≡ tas", mappedAnswers, probe.map { idx.find(it) })
            val rnd = Random(1)
            val qs = (0 until 2000).map { i -> val n = idx.candidate(GeoNamesIndex.Hit(rnd.nextInt(idx.size), "", true)).name; if (i % 2 == 0) n else n.take(3) } +
                listOf("Springfield", "San José", "Genf", "東京", "Москва", "Moskva", "Αθήνα", "Suva", "Taveuni", "Longyearbyen", "Ushuaia", "Ceillac", "xyzzyqwv", "a", "s")
            repeat(300) { idx.find(qs[it]) }   // chauffe
            val lat = qs.map { q -> val t = System.nanoTime(); idx.find(q); (System.nanoTime() - t) / 1e3 }.sorted()
            fun pct(p: Double) = lat[((lat.size - 1) * p).toInt()]
            println("GNBENCH ${packs.joinToString("+")} : ${idx.size} lieux, ${idx.keyCount} clés, index ${"%.1f".format(size / 1e6)} Mo (zip ${"%.1f".format(zipped(f) / 1e6)} Mo), construction ${"%.0f".format(build)} ms, " +
                "chargement ${"%.0f".format(load)} ms, tas ≈ ${"%.0f".format(heap)} Mo, requêtes p50 ${"%.0f".format(pct(0.5))} µs p95 ${"%.0f".format(pct(0.95))} µs max ${"%.0f".format(lat.last())} µs (JVM)")
        }
    }
}
