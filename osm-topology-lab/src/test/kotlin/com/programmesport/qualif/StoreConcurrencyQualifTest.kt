package com.programmesport.qualif

import com.programmesport.offline.TilePackStore
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Campagne C : deux instances du magasin sur le MÊME dossier (deux écrans, un service et l'activité…) installant en parallèle
 * des packs différents. Défaut D-STORE-04 (rouge sur 64aaee4) : mise à jour perdue du manifeste (lire–modifier–écrire non verrouillé).
 */
class StoreConcurrencyQualifTest {
    private fun race(n: Int, op: (Int) -> Unit) {
        val pool = Executors.newFixedThreadPool(n); val go = CountDownLatch(1)
        val fs = (0 until n).map { i -> pool.submit { go.await(); op(i) } }; go.countDown(); fs.forEach { it.get(60, TimeUnit.SECONDS) }; pool.shutdown()
    }

    @Test fun `D-STORE-04 index de lieux - 8 instances, 8 packs en parallele, aucun perdu`() {
        val b = GeoNamesIndexTest.bytes("FJ")
        repeat(5) { round ->
            val root = Files.createTempDirectory("conc").toFile()
            race(8) { i -> PlaceIndexStore(root).install(ByteArrayInputStream(b), PlaceIndexStore.PackMeta("P$i", 1, PlaceIndexStore.sha256(b), b.size.toLong(),
                LocalDate.parse("2026-10-11"), "s", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)) }
            assertEquals("tour $round", (0 until 8).map { "P$it" }.toSet(), PlaceIndexStore(root).manifest().keys)
        }
    }

    @Test fun `D-STORE-04 cartes - 8 instances, 8 packs en parallele, aucun perdu`() {
        val b = javaClass.getResourceAsStream("/tiles/monaco-z14.pmtiles")!!.readBytes(); val sha = PlaceIndexStore.sha256(b)
        repeat(5) { round ->
            val root = Files.createTempDirectory("conct").toFile()
            race(8) { i -> TilePackStore(root).install(ByteArrayInputStream(b), TilePackStore.PackMeta("T$i", 1, sha, b.size.toLong(), LocalDate.parse("2026-10-11"),
                "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "omt")) }
            assertEquals("tour $round", (0 until 8).map { "T$it" }.toSet(), TilePackStore(root).readManifest().entries.keys)
        }
    }

    @Test fun `installation et retour arriere concurrents sur le meme pack - etat final coherent et ouvrable`() {
        val b = GeoNamesIndexTest.bytes("FJ"); val root = Files.createTempDirectory("conc2").toFile()
        fun meta(v: Int) = PlaceIndexStore.PackMeta("FJ", v, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse("2026-10-11"), "s", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
        PlaceIndexStore(root).install(ByteArrayInputStream(b), meta(1))
        race(8) { i -> val s = PlaceIndexStore(root); if (i % 2 == 0) s.install(ByteArrayInputStream(b), meta(2 + i)) else s.rollback("FJ") }
        val o = PlaceIndexStore(root).open()
        assertEquals(PlaceIndexStore.Health.OK, o.health["FJ"])
        val files = File(root, "packs/FJ").list()!!.filter { it.endsWith(".gnx") }
        assertTrue("au plus actif + précédent (+ orphelins tolérés ≤ 1) : $files", files.size <= 3)
    }
}
