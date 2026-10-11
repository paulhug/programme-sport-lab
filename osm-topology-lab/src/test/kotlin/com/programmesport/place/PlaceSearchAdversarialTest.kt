package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlaceSearch.Match
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cycle B — banc ADVERSE : 13 réponses IGN réelles enregistrées le 11/10/2026 sur des requêtes choisies AVANT d'en voir
 * le résultat (quartier, rue, adresse, sommet, lac, équipement, faute, langue/étranger, homonymes, sans tiret, ancien nom,
 * abréviation, autocomplétion tronquée). Les échecs du fournisseur sont constatés, pas masqués.
 */
class PlaceSearchAdversarialTest {
    private fun fx(n: String) = javaClass.getResource("/geocoding/$n.json")!!.readText()
    private fun g(q: String, f: String, around: GeoPoint? = null) = PlaceSearch.group(q, PlaceSearch.fromIgnSearch(fx(f)), around)
        .also { gs -> gs.take(5).forEach { println("ADV « $q » → ${it.titleFr} — ${it.subtitleFr} [${it.match}]") } }

    @Test fun `Montmartre - proximite seulement si demandee`() {
        val plain = g("Montmartre", "search-montmartre")
        assertTrue("sans position : rien n'est présumé parisien", plain.first().representative.communeCode != "75118")
        val paris = g("Montmartre", "search-montmartre", around = GeoPoint(48.8566, 2.3522))
        // Constat honnête : le lieu-dit exact de Barbery (Oise, ~45 km) reste devant ; la Butte remonte dans les 5 premiers.
        assertEquals("Barbery", paris.first().representative.communeName)
        val butte = paris.indexOfFirst { it.titleFr == "Butte Montmartre" }
        assertTrue("Butte en position $butte", butte in 0..4)
        assertTrue(plain.take(5).none { it.representative.communeCode?.startsWith("75") == true })
        assertEquals(Category.NATURAL, paris[butte].representative.category)   // nature IGN réelle : « sommet »
    }

    @Test fun `rue et adresse - lignes distinctes et lisibles, adresse confirmable`() {
        val rue = g("rue de Rivoli Paris", "search-rue-de-rivoli-paris")
        val rivoli = rue.filter { it.titleFr == "Rue de Rivoli" }
        assertEquals(2, rivoli.size)
        assertEquals("deux lignes à l'écran ne sont jamais identiques", 2, rivoli.map { it.subtitleFr }.toSet().size)
        assertTrue(rivoli.all { it.match == Match.TOKENS || it.match == Match.PREFIX })
        val adr = g("10 rue de Rivoli Paris", "search-10-rue-de-rivoli-paris").first()
        assertEquals(Category.ADDRESS, adr.representative.category)
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("10 rue de Rivoli", listOf(adr))).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(adr.id)).state
        assertNull(PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).refusalFr)
    }

    @Test fun `Mont Blanc - sommets homonymes distincts, commune contenant le nom ensuite`() {
        val r = g("Mont Blanc", "search-mont-blanc")
        val peaks = r.filter { it.titleFr == "Mont Blanc" && it.representative.category == Category.NATURAL }
        assertTrue(peaks.size >= 2); assertEquals(peaks.size, peaks.map { it.subtitleFr }.toSet().size)
        assertTrue(r.indexOfFirst { it.titleFr == "Chamonix-Mont-Blanc" } > r.indexOf(peaks.first()))
    }

    @Test fun `lac, equipement et intercommunalite differencies`() {
        val lac = g("Lac d'Annecy", "search-lac-d-annecy")
        assertEquals(Category.WATER, lac.first().representative.category)
        assertTrue(lac.any { it.subtitleFr.startsWith("Intercommunalité") })
        assertTrue(lac.any { it.representative.rawCategories.firstOrNull() == "camping" && it.representative.category == Category.POI })
        val pis = g("piscine Guillestre", "search-piscine-guillestre").first()
        assertEquals(Category.SPORT_SITE, pis.representative.category); assertEquals(Match.TOKENS, pis.match)
        assertTrue(pis.subtitleFr.startsWith("Piscine"))
    }

    @Test fun `faute de frappe et ancien nom - rien de corrige, absence d'exact dite`() {
        val typo = g("Celliac", "search-celliac-faute")
        assertTrue("le fournisseur ne renvoie pas Ceillac : on ne l'invente pas", typo.none { it.titleFr == "Ceillac" })
        assertNotNull(PlaceSearch.noExactNoteFr("Celliac", typo))
        val old = g("Châlons-sur-Marne", "search-chalons-sur-marne-ancien-nom")
        assertTrue(old.none { it.representative.category == Category.COMMUNE && it.match == Match.EXACT })
        assertNotNull(PlaceSearch.noExactNoteFr("Châlons-sur-Marne", old))
        // Autocomplétion tronquée « ceilla » : l'IGN ne propose pas Ceillac (constat), d'où la recherche complète à la validation.
        val c = PlaceSearch.group("ceilla", PlaceSearch.fromIgnCompletion(fx("completion-ceilla-prefixe")))
        assertTrue(c.none { it.titleFr == "Ceillac" })
    }

    @Test fun `variantes d'ecriture - sans tiret, sans accent, abreviation`() {
        val se = g("Saint Etienne", "search-saint-etienne-sans-tiret")
        assertEquals("42218", se.first().representative.communeCode); assertEquals(Match.EXACT, se.first().match)
        val bsm = g("Bourg St Maurice", "search-bourg-st-maurice-abrege")
        assertEquals("73054", bsm.first().representative.communeCode); assertEquals(Match.EXACT, bsm.first().match)
    }

    @Test fun `Valence - trois communes, aucune fusion, Bourg-les-Valence apres`() {
        val v = g("Valence", "search-valence")
        val communes = v.filter { it.representative.category == Category.COMMUNE && it.match == Match.EXACT }
        assertEquals(setOf("26362", "82186", "16392"), communes.map { it.representative.communeCode }.toSet())
        assertTrue(v.indexOfFirst { it.titleFr == "Bourg-lès-Valence" } > 2)
    }

    @Test fun `etranger - Geneve n'est pas la ville suisse, couverture dite`() {
        val r = g("Geneve", "search-geneve")
        assertTrue(r.all { it.representative.countryCode == "FR" })
        assertTrue(r.none { it.representative.category == Category.COMMUNE })
        assertTrue(r.any { it.representative.category == Category.QUARTER })
        assertEquals("Résultats limités à la France (IGN).", PlaceSearch.providerCoverageFr(r.first().representative.source))
        assertNotNull(PlaceSearch.coverageNoteFr(emptyList(), setOf("FR"), "CH"))
    }

    @Test fun `proprietes - aucun membre perdu, jamais deux codes commune dans un groupe, sur tout le banc`() {
        val files = listOf("search-paris", "search-ceillac", "search-saint-martin", "search-lac-sainte-anne", "search-montmartre", "search-rue-de-rivoli-paris",
            "search-10-rue-de-rivoli-paris", "search-mont-blanc", "search-lac-d-annecy", "search-piscine-guillestre", "search-celliac-faute", "search-geneve",
            "search-valence", "search-saint-etienne-sans-tiret", "search-chalons-sur-marne-ancien-nom", "search-bourg-st-maurice-abrege")
        files.forEach { f ->
            val cands = PlaceSearch.fromIgnSearch(fx(f))
            listOf(null, GeoPoint(45.0, 6.0), GeoPoint(48.85, 2.35)).forEach { a ->
                val gs = PlaceSearch.group(f.removePrefix("search-").replace('-', ' '), cands, a)
                assertEquals(f, cands.size, gs.sumOf { it.members.size })
                assertTrue(f, gs.all { grp -> grp.members.mapNotNull { it.communeCode }.toSet().size <= 1 })
                assertTrue(f, gs.all { grp -> grp.members.map { it.departmentCode ?: it.postcode?.take(2) }.filterNotNull().toSet().size <= 1 })
                assertEquals(f, gs.size, gs.map { it.id }.toSet().size)
            }
        }
    }
}
