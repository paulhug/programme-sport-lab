package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.WorldPlaceSearch.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scénario de réception A (MISSION.md) de bout en bout avec les vraies implémentations : réponses IGN réelles rejouées
 * par requête (transport injecté), index GeoNames réel (fixture CC BY 4.0), fusion, placement, carte.
 */
class WorldPlaceSearchTest {
    private val recorded = mapOf("Paris" to "search-paris", "Ceillac" to "search-ceillac", "Geneve" to "search-geneve", "Genève" to "search-geneve",
        "Tokyo" to "search-tokyo", "Saas-Almagell" to "search-saas-almagell-hors-couverture")
    private fun ign(q: String): String? = recorded[q]?.let { javaClass.getResource("/geocoding/$it.json")!!.readText() }
    private val svc = WorldPlaceSearch(GeoNamesIndexTest.all, ::ign)
    private fun show(r: WorldPlaceSearch.Response) = r.also { x -> x.groups.take(5).forEach { g -> println("WPS « ${x.query} » ${x.mode} → ${g.titleFr} — ${g.subtitleFr} [${g.representative.category} ${g.match}] ${g.members.map { it.source.substringBefore(' ') }.toSet()} pop=${g.members.mapNotNull { it.population }.maxOrNull()}") }; x.notesFr.forEach { println("WPS   note : $it") } }

    @Test fun `Paris - commune francaise d'abord, avant Paris Texas, sans doublon GeoNames francais`() {
        val r = show(svc.search("Paris"))
        assertEquals(Mode.ONLINE_FR_AND_OFFLINE, r.mode)
        val top = r.groups.first()
        assertEquals("75056", top.representative.communeCode)
        assertTrue("population prêtée ou IGN", top.members.any { (it.population ?: 0) > 2_000_000 })
        assertTrue("aucune entrée GeoNames FR quand l'IGN répond", r.groups.none { g -> g.members.any { it.source.startsWith("GeoNames") && it.countryCode == "FR" } })
        assertTrue(r.groups.any { it.representative.countryCode == "US" })
        assertTrue(r.attributionsFr.any { it.contains("GeoNames") } && r.attributionsFr.any { it.contains("IGN") })
    }

    @Test fun `Ceillac - en ligne IGN, hors ligne GeoNames pack FR, meme code INSEE`() {
        val on = show(svc.search("Ceillac")); assertEquals("05026", on.groups.first().representative.communeCode)
        val off = show(WorldPlaceSearch(GeoNamesIndexTest.all, { null }).search("Ceillac"))
        assertEquals(Mode.OFFLINE_ONLY, off.mode)
        assertEquals("05026", off.groups.first().representative.communeCode)
        assertTrue(off.notesFr.any { it.contains("hors ligne seulement") })
    }

    @Test fun `Geneve et Tokyo - la ville etrangere d'abord, les homonymes francais ensuite et situes`() {
        listOf("Genève", "Geneve", "Tokyo").forEach { q ->
            val r = show(svc.search(q))
            val first = r.groups.first()
            assertFalse("$q : premier résultat français trompeur", first.representative.countryCode == "FR")
            assertEquals(Category.COMMUNE, first.representative.category)
            if (q != "Tokyo") assertEquals("Genève, pays en français, région non répétée", "Suisse", first.subtitleFr.substringAfter("· "))
            else assertTrue(first.subtitleFr.endsWith("Japon"))
            r.groups.filter { it.representative.countryCode == "FR" }.forEach { g -> assertTrue("$q : ${g.subtitleFr}", g.representative.category != Category.COMMUNE || g.match != PlaceSearch.Match.EXACT) }
        }
    }

    @Test fun `petite commune hors couverture - aucun faux exact, placement manuel propose`() {
        val r = show(svc.search("Saas-Almagell"))
        assertTrue(r.groups.none { it.match == PlaceSearch.Match.EXACT })
        assertTrue(r.notesFr.any { it.contains("exactement") || it.contains("Aucun résultat") })
        assertTrue(r.manualPlacementOffered)
        // Sans réseau ni index : toujours une issue (placement manuel), jamais d'exception.
        val none = WorldPlaceSearch(null, null).search("Saas-Almagell")
        assertEquals(Mode.NO_SOURCE, none.mode); assertTrue(none.groups.isEmpty()); assertTrue(none.manualPlacementOffered)
        assertTrue(none.notesFr.any { it.startsWith("Aucune source de lieux") })
        assertFalse(none.notesFr.any { it.contains("France en ligne") || it.contains("hors ligne seulement") })
        val lost = WorldPlaceSearch(null) { throw java.io.IOException("réseau") }.search("Ceillac")
        assertEquals(Mode.NO_SOURCE, lost.mode)
        assertTrue(lost.groups.isEmpty())
        assertTrue(lost.notesFr.any { it.startsWith("Aucune source de lieux") })
    }

    @Test fun `saisie rapide - reponse tardive jamais publiee, transport en erreur sans exception`() {
        val s = WorldPlaceSearch(GeoNamesIndexTest.all, ::ign)
        val t1 = s.begin(); val t2 = s.begin()
        val late = s.search("Pari", t1); val cur = s.search("Paris", t2)
        assertFalse(s.publishable(late)); assertTrue(s.publishable(cur))
        val broken = WorldPlaceSearch(GeoNamesIndexTest.all, { throw java.io.IOException("réseau") }).search("Paris")
        assertEquals(Mode.OFFLINE_ONLY, broken.mode)
        val garbage = WorldPlaceSearch(GeoNamesIndexTest.all, { "{pas du json" }).search("Paris")
        assertTrue(garbage.notesFr.any { it.contains("illisible") })
    }

    @Test fun `chaine complete - recherche, apercu, centre carte, aiguille, confirmation, donnees carte`() {
        val r = svc.search("Tokyo")
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Tokyo", r.groups)).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(r.groups.first().id)).state
        assertNull("aucune écriture avant confirmation", s.confirmed)
        assertNotNull(PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).refusalFr)   // centre de ville = approximatif
        val pin = GeoPoint(35.6812, 139.7671)
        s = PlacementFlow.reduce(PlacementFlow.reduce(s, PlacementFlow.Event.Place(pin)).state, PlacementFlow.Event.Confirm).state
        assertEquals(pin, s.confirmed!!.point)
        val fc = com.programmesport.multisport.MapLibreData.searchResults(r.groups).toString()
        assertTrue(fc.contains("\"role\":\"result\"") && fc.contains("Tokyo"))
    }
}
