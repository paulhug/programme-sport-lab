package com.programmesport.topology

import com.programmesport.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Banc de volume : grille synthétique 300 étapes × 6 000 voies (ordre de grandeur d'un extrait OSM de vallée). */
class IgnOsmMatcherScaleTest {
    @Test
    fun `grand volume - resultat identique a la reference, temps borne`() {
        val ways = (0 until 6_000).map { i ->
            val lat = 44.0 + (i / 100) * 0.001; val lon = 6.0 + (i % 100) * 0.001
            IgnOsmMatcher.OsmWay(i.toLong(), listOf(GeoPoint(lat, lon), GeoPoint(lat, lon + 0.0008)), mapOf("highway" to "path"))
        }
        val steps = (0 until 300).map { k ->
            val i = k * 20; val lat = 44.0 + (i / 100) * 0.001 + 2 / 111_195.0; val lon = 6.0 + (i % 100) * 0.001
            IgnOsmMatcher.IgnStep("TRONROUT%016d".format(k), "Sentier", null, listOf(GeoPoint(lat, lon + 0.0001), GeoPoint(lat, lon + 0.0007)))
        }
        val cov = IgnOsmMatcher.Coverage(43.9, 5.9, 44.2, 6.2)
        val t0 = System.nanoTime()
        val m = IgnOsmMatcher.match(steps, ways, cov)
        val ms = (System.nanoTime() - t0) / 1e6
        println("BENCH IgnOsmMatcher 300 étapes × 6 000 voies : ${"%.0f".format(ms)} ms")
        m.forEachIndexed { k, r -> assertEquals(IgnOsmMatcher.Kind.GEOMETRIC_CANDIDATE, r.kind); assertEquals((k * 20).toLong(), r.candidates.single().wayId) }
        assertTrue(ms < 20_000)
    }
}
