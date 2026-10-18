package com.programmesport.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pack d'adresses OSM réel (Monaco, ODbL) : numéro exact, rue seule, numéro absent jamais interpolé, attribution. */
class OsmAddressPackTest {
    private val pack = OsmAddressPack.load(javaClass.getResource("/osm-address/monaco-addr.tsv")!!.readText().lineSequence(), "MC")

    @Test fun `numero present - adresse precise, confirmable`() {
        val r = pack.find("4 Avenue de la Madone")
        assertEquals("4 Avenue de la Madone", r.first().name); assertEquals(PlaceSearch.Precision.ADDRESS, r.first().precision)
        assertEquals("98000", r.first().postcode)
    }

    @Test fun `numero absent du pack - rue proposee, aucun numero invente`() {
        val r = pack.find("999 Avenue de la Madone")
        assertTrue(r.isNotEmpty() && r.none { it.category == PlaceSearch.Category.ADDRESS })
        assertEquals(PlaceSearch.Precision.STREET, r.first().precision)
    }

    @Test fun `accents et casse, rue inconnue, requete trop courte`() {
        assertTrue(pack.find("boulevard princesse charlotte").isNotEmpty())
        assertTrue(pack.find("Rue qui n'existe pas à Monaco").isEmpty())
        assertTrue(pack.find("Av").isEmpty())
    }

    @Test fun `integration - recherche mondiale, placement, attribution ODbL`() {
        val w = WorldPlaceSearch(listOf(GeoNamesIndexTest.all), null, listOf(pack))
        val r = w.search("30 Boulevard Princesse Charlotte")
        val g = r.groups.first()
        assertEquals(PlaceSearch.Category.ADDRESS, g.representative.category)
        assertTrue(r.attributionsFr.toString(), r.attributionsFr.any { it.contains("OpenStreetMap") })
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results(r.query, r.groups)).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(g.id)).state
        assertEquals(PlacementFlow.Basis.PRECISE_RESULT, PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).state.confirmed!!.basis)
        // Rue seule : la confirmation exige un placement manuel.
        val street = w.search("999 Avenue de la Madone")
        var s2 = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results(street.query, street.groups)).state
        s2 = PlacementFlow.reduce(s2, PlacementFlow.Event.Select(street.groups.first().id)).state
        assertTrue(PlacementFlow.reduce(s2, PlacementFlow.Event.Confirm).refusalFr != null)
    }

    @Test fun `pack adresses seul - source locale, aucun lieu invente`() {
        val only = WorldPlaceSearch(emptyList(), null, listOf(pack))
        val hit = only.search("4 Avenue de la Madone")
        assertEquals(WorldPlaceSearch.Mode.OFFLINE_ONLY, hit.mode)
        assertEquals(PlaceSearch.Category.ADDRESS, hit.groups.first().representative.category)
        assertFalse(hit.notesFr.any { it.startsWith("Aucune source") || it.contains("France en ligne") })
        assertEquals(WorldPlaceSearch.Mode.OFFLINE_ONLY, only.search(" ").mode)

        val lost = WorldPlaceSearch(emptyList(), ign = { throw java.io.IOException("réseau") }, addressPacks = listOf(pack))
            .search("4 Avenue de la Madone")
        assertEquals(WorldPlaceSearch.Mode.OFFLINE_ONLY, lost.mode)
        assertTrue(lost.groups.isNotEmpty())
        assertTrue(lost.notesFr.any { it.startsWith("Recherche IGN indisponible") })
        assertFalse(lost.notesFr.any { it.contains("pas d'adresses") || it.startsWith("Aucune source") })
    }
}
