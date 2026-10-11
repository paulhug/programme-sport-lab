package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.place.GeoNamesIndex
import com.programmesport.place.WorldPlaceSearch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Scénario A sur le runtime Android (Robolectric) : IGN rejoué + index GeoNames, noms de pays via la locale Android. */
@RunWith(AndroidJUnit4::class)
class WorldPlaceSearchProbeTest {
    @Test fun recherche_mondiale_ign_et_hors_ligne() {
        fun lines(n: String) = Env.asset("geonames/$n").lineSequence()
        val out = ByteArrayOutputStream()
        GeoNamesIndex.build(listOf("base", "FR", "FJ").map { p -> p to lines("fixture-$p.tsv").filter { it.isNotBlank() } },
            GeoNamesIndex.adminNames(lines("admin1.txt")), GeoNamesIndex.adminNames(lines("admin2.txt")), GeoNamesIndex.countryNames(lines("countryInfo.txt")), out)
        val idx = GeoNamesIndex.load(ByteArrayInputStream(out.toByteArray()))
        val rec = mapOf("Paris" to "search-paris", "Genève" to "search-geneve", "Saas-Almagell" to "search-saas-almagell-hors-couverture")
        val svc = WorldPlaceSearch(idx) { q -> rec[q]?.let { Env.asset("geocoding/$it.json") } }
        assertEquals("75056", Env.measure("WorldPlaceSearch Paris") { svc.search("Paris") }.groups.first().representative.communeCode)
        val g = svc.search("Genève").groups.first()
        assertEquals("CH", g.representative.countryCode); assertTrue(g.subtitleFr, g.subtitleFr.endsWith("Suisse"))
        assertTrue(svc.search("Saas-Almagell").groups.none { it.match.name == "EXACT" })
        assertEquals(WorldPlaceSearch.Mode.OFFLINE_ONLY, WorldPlaceSearch(idx) { null }.search("Ceillac").mode)
    }
}
