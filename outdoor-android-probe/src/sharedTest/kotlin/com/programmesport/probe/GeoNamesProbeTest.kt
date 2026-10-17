package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.place.GeoNamesIndex
import com.programmesport.place.PlaceSearch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Index GeoNames hors ligne sur le runtime Android (Robolectric) : construction, relecture, requêtes adverses. */
@RunWith(AndroidJUnit4::class)
class GeoNamesProbeTest {
    @Test fun index_hors_ligne_construction_lecture_requetes() {
        fun lines(n: String) = Env.asset("geonames/$n").lineSequence()
        val out = ByteArrayOutputStream()
        Env.measure("GeoNamesIndex.build fixture 3 211 lieux") {
            GeoNamesIndex.build(listOf("base", "FR", "FJ").map { p -> p to lines("fixture-$p.tsv").filter { it.isNotBlank() } },
                GeoNamesIndex.adminNames(lines("admin1.txt")), GeoNamesIndex.adminNames(lines("admin2.txt")), GeoNamesIndex.countryNames(lines("countryInfo.txt")), out)
        }
        val idx = Env.measure("GeoNamesIndex.load") { GeoNamesIndex.load(ByteArrayInputStream(out.toByteArray())) }
        val lat = listOf("Springfield", "San José", "Genf", "東京", "Москва", "Moskva", "Αθήνα", "Suva", "Taveuni", "Longyearbyen", "Ushuaia", "Ceillac", "xyzzyqwv")
            .map { q -> val t = System.nanoTime(); idx.find(q); (System.nanoTime() - t) / 1000 }.sorted()
        Env.log("GeoNames requêtes (${Env.label}) p50 ${lat[lat.size / 2]} µs max ${lat.last()} µs")
        assertEquals("JP", PlaceSearch.group("東京", idx.find("東京")).first().representative.countryCode)
        assertEquals("RU", PlaceSearch.group("Moskva", idx.find("Moskva")).first().representative.countryCode)
        assertEquals("05026", idx.find("Ceillac").single().communeCode)
        assertTrue(idx.find("xyzzyqwv").isEmpty())
        // Variante projetée (FileChannel.map) dans le stockage privé de l'app : mêmes réponses.
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val f = java.io.File(ctx.filesDir, "probe-geonames.gnx").apply { writeBytes(out.toByteArray()) }
        val mapped = Env.measure("GeoNamesIndex.map filesDir") { GeoNamesIndex.map(f) }
        listOf("Springfield", "東京", "Moskva", "Ceillac", "Genf", "s", "xyzzyqwv").forEach { q -> assertEquals(q, idx.find(q), mapped.find(q)) }
        assertEquals("mapped", mapped.storage)
        f.delete()
    }
}
