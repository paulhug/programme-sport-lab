package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.place.OsmAddressPack
import com.programmesport.place.PlaceSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Pack d'adresses OSM réel (Monaco, ODbL) sur runtime Android. */
@RunWith(AndroidJUnit4::class)
class OsmAddressProbeTest {
    @Test fun adresse_exacte_et_rue_sans_numero_invente() {
        val p = Env.measure("OsmAddressPack chargement") { OsmAddressPack.load(Env.asset("osm-address/monaco-addr.tsv").lineSequence(), "MC") }
        assertEquals(749, p.size)
        assertEquals(PlaceSearch.Precision.ADDRESS, p.find("4 Avenue de la Madone").first().precision)
        assertTrue(p.find("999 Avenue de la Madone").none { it.category == PlaceSearch.Category.ADDRESS })
    }
}
