package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.place.OsmGeocoding
import com.programmesport.place.PlaceMerge
import com.programmesport.place.PlaceSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Adaptateur OSM et fusion IGN+OSM sur le runtime Android (Robolectric), réponses réelles enregistrées (ODbL). */
@RunWith(AndroidJUnit4::class)
class OsmGeocodingProbeTest {
    @Test fun homonymes_ecritures_et_fusion_par_INSEE() {
        val sj = Env.measure("Photon San José → PlaceSearch") { PlaceSearch.group("San José", OsmGeocoding.fromPhoton(Env.asset("geocoding-osm/photon-san-jose.json"))) }
        assertTrue(sj.map { it.representative.countryCode }.toSet().containsAll(setOf("US", "CR")))
        assertEquals("Tokyo", OsmGeocoding.fromNominatim(Env.asset("geocoding-osm/nominatim-tokyo-kanji.json")).single().name)
        val ign = PlaceSearch.fromIgnSearch(Env.asset("geocoding/search-ceillac.json"))
        val noId = PlaceMerge.merge("Ceillac", ign, OsmGeocoding.fromNominatim(Env.asset("geocoding-osm/nominatim-ceillac.json")))
        assertEquals(1, noId.possibleDuplicates.size)
        val withId = PlaceMerge.merge("Ceillac", ign, OsmGeocoding.fromNominatim(Env.asset("geocoding-osm/nominatim-ceillac-extratags.json")))
        assertEquals(1, withId.groups.count { it.titleFr == "Ceillac" && it.representative.category == PlaceSearch.Category.COMMUNE })
        assertTrue(withId.possibleDuplicates.isEmpty())
    }
}
