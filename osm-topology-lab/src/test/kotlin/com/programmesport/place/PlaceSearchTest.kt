package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlacementFlow.Event
import com.programmesport.place.PlacementFlow.Phase
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Réponses RÉELLES du géocodage IGN Géoplateforme enregistrées le 11/10/2026 (Licence Ouverte 2.0) : `resources/geocoding/`. */
class PlaceSearchTest {
    private fun fx(n: String) = javaClass.getResource("/geocoding/$n.json")!!.readText()
    private fun search(q: String, f: String) = PlaceSearch.group(q, PlaceSearch.fromIgnSearch(fx(f)))

    @Test fun `normalisation - accents latins, tirets, casse, ecritures non latines conservees`() {
        assertEquals("saint martin", PlaceSearch.normalize("  Saint-Martin "))
        assertEquals("saint martin", PlaceSearch.normalize("St Martin"))
        assertEquals("pic d escreins", PlaceSearch.normalize("Pic d’Escreins"))
        assertEquals("ceillac", PlaceSearch.normalize("CÉILLAC"))
        assertEquals("東京", PlaceSearch.normalize("東京"))
        assertEquals(PlaceSearch.normalize("ελλάδα"), PlaceSearch.normalize("ΕΛΛΆΔΑ"))
        assertTrue("accent grec conservé", PlaceSearch.normalize("ελλάδα").contains('ά'))
        assertEquals("москва", PlaceSearch.normalize("Москва"))
    }

    @Test fun `Paris - la commune d'abord, une seule entite, le departement et les rues homonymes restent distincts`() {
        val g = search("Paris", "search-paris")
        g.forEach { println("PARIS ${it.titleFr} — ${it.subtitleFr} (${it.members.size})") }
        val top = g.first()
        assertEquals(Category.COMMUNE, top.representative.category)
        assertEquals("75056", top.representative.communeCode)
        assertEquals(3, top.members.size)   // poi commune + adresse « municipality » + lieu-dit habité Paris (75056)
        assertEquals(Category.ADMIN_AREA, g[1].representative.category)
        assertTrue(g[1].subtitleFr.contains("département", ignoreCase = true))
        val streets = g.filter { it.representative.category == Category.STREET }
        assertTrue(streets.size >= 5 && streets.map { it.representative.communeCode }.toSet().size == streets.size)
        assertTrue(streets.any { it.subtitleFr == "Voie · Saint-Caprais-de-Bordeaux (33)" })
        assertTrue(g.any { it.titleFr == "Disneyland Paris" && it.match == PlaceSearch.Match.CONTAINS })
        assertEquals(PlaceSearch.Precision.AREA, top.representative.precision)
    }

    @Test fun `Ceillac - commune, sites de vol libre et sommets accessibles et differencies`() {
        val g = search("Ceillac", "search-ceillac")
        assertEquals(Category.COMMUNE, g.first().representative.category); assertEquals(2, g.first().members.size)
        assertEquals("Commune · (05)", g.first().subtitleFr)
        val sites = g.filter { it.representative.category == Category.SPORT_SITE }.map { it.titleFr }
        assertEquals(setOf("Ceillac 1", "Ceillac 2", "Ceillac Sud"), sites.toSet())
        assertTrue(g.first { it.titleFr == "Ceillac 1" }.subtitleFr.startsWith("Site de vol libre · Ceillac (05)"))
        assertTrue(g.any { it.titleFr == "Pic d'Escreins" && it.representative.category == Category.NATURAL })
        assertEquals(15, g.sumOf { it.members.size })   // rien de perdu
    }

    @Test fun `Saint-Martin - quatre communes homonymes jamais fusionnees`() {
        val g = search("Saint-Martin", "search-saint-martin")
        val communes = g.filter { it.representative.category == Category.COMMUNE }
        assertEquals(listOf("32389", "54480", "65392", "67426"), communes.mapNotNull { it.representative.communeCode }.sorted())
        assertTrue(communes.all { it.homonyms == 4 })
        assertEquals(4, communes.map { it.subtitleFr }.toSet().size)
        assertEquals(communes, g.take(4))
        // Proximité : autour de Strasbourg, la commune du Bas-Rhin (67) passe en tête des communes.
        val near = PlaceSearch.group("Saint-Martin", PlaceSearch.fromIgnSearch(fx("search-saint-martin")), around = GeoPoint(48.58, 7.75))
        assertEquals("67426", near.first().representative.communeCode)
    }

    @Test fun `autocompletion sans code commune - regroupement prudent`() {
        val c = PlaceSearch.group("Ceillac", PlaceSearch.fromIgnCompletion(fx("completion-ceillac")))
        assertEquals(Category.COMMUNE, c.first().representative.category); assertEquals(3, c.first().members.size)
        val p = PlaceSearch.group("Paris", PlaceSearch.fromIgnCompletion(fx("completion-paris")))
        assertEquals(Category.COMMUNE, p.first().representative.category)
        assertTrue(p.any { it.representative.category == Category.ADMIN_AREA })
        // Rue « Paris » et lieu-dit « Paris » de Saint-Léon : objets de nature différente, deux lignes distinctes.
        assertEquals(2, p.count { it.representative.communeName == "Saint-Léon" })
    }

    @Test fun `lac - plan d eau non confirmable, commune - placement exige`() {
        val lake = search("Lac Sainte-Anne Ceillac", "search-lac-sainte-anne").first()
        assertEquals(Category.WATER, lake.representative.category)
        assertEquals(PlaceSearch.Precision.AREA, lake.representative.precision)
        var s = PlacementFlow.reduce(PlacementFlow.State(), Event.Results("Lac Sainte-Anne", listOf(lake))).state
        s = PlacementFlow.reduce(s, Event.Select(lake.id)).state
        val lakeRefused = PlacementFlow.reduce(s, Event.Confirm)
        assertNotNull("un plan d'eau n'est pas une position précise", lakeRefused.refusalFr)
        assertNull(lakeRefused.state.confirmed)

        val g = search("Ceillac", "search-ceillac")
        var t = PlacementFlow.reduce(PlacementFlow.State(), Event.Results("Ceillac", g)).state
        t = PlacementFlow.reduce(t, Event.Select(g.first().id)).state
        assertEquals(Phase.LOCATED, t.phase); assertNotNull(t.provisional)
        val refused = PlacementFlow.reduce(t, Event.Confirm)
        assertNotNull("centre de commune jamais enregistré comme point final", refused.refusalFr); assertNull(refused.state.confirmed)
        t = PlacementFlow.reduce(t, Event.Browse(GeoPoint(44.70, 6.80))).state
        assertNull("naviguer ne confirme rien", t.confirmed); assertEquals(Phase.LOCATED, t.phase)
        t = PlacementFlow.reduce(t, Event.Place(GeoPoint(44.6512, 6.7801))).state
        t = PlacementFlow.reduce(t, Event.Confirm).state
        assertEquals(GeoPoint(44.6512, 6.7801), t.confirmed!!.point); assertEquals(PlacementFlow.Basis.USER_PLACED, t.confirmed!!.basis)
        // Nouvelle recherche puis annulation : la confirmation précédente reste la seule valeur enregistrée.
        t = PlacementFlow.reduce(t, Event.Results("Paris", search("Paris", "search-paris"))).state
        t = PlacementFlow.reduce(t, Event.Select(t.results.first().id)).state
        assertEquals(GeoPoint(44.6512, 6.7801), t.confirmed!!.point)
        t = PlacementFlow.reduce(t, Event.Cancel).state
        assertEquals(Phase.CONFIRMED, t.phase); assertNull(t.provisional)
        assertNotNull(PlacementFlow.reduce(t, Event.Place(GeoPoint(91.0, 0.0))).refusalFr)
    }

    @Test fun `international - aucun pays suppose, hors couverture dit`() {
        val tokyo = PlaceSearch.Candidate("東京都庁", Category.POI, PlaceSearch.Precision.FEATURE, GeoPoint(35.6895, 139.6917), "新宿区", null, null, "JP", emptyList(), "fixture synthétique", null)
        val g = PlaceSearch.group("東京", listOf(tokyo))
        assertEquals(PlaceSearch.Match.PREFIX, g.single().match)
        assertTrue("pas de « France » ajouté", !g.single().subtitleFr.contains("France"))
        assertNotNull(PlaceSearch.coverageNoteFr(emptyList(), setOf("FR"), "JP"))
        assertNull(PlaceSearch.coverageNoteFr(g, setOf("FR"), "FR"))
    }
}
