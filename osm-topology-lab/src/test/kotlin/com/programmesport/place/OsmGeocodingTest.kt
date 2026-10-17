package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Géocodeurs OSM : 32 réponses réelles enregistrées le 11/10/2026 (Nominatim public ≤ 1 req/s, User-Agent identifiant ;
 * Photon komoot), requêtes choisies AVANT de voir les résultats. Données © contributeurs OpenStreetMap, ODbL.
 */
class OsmGeocodingTest {
    private fun fx(n: String) = javaClass.getResource("/geocoding-osm/$n.json")!!.readText()
    private fun nom(n: String) = OsmGeocoding.fromNominatim(fx("nominatim-$n"))
    private fun pho(n: String) = OsmGeocoding.fromPhoton(fx("photon-$n"))
    private fun show(q: String, gs: List<PlaceSearch.Group>) = gs.also { it.take(6).forEach { g -> println("OSM « $q » → ${g.titleFr} — ${g.subtitleFr} [${g.representative.category} ${g.match}] ${g.representative.source}") } }

    @Test fun `Geneve et Geneve accentue - la ville suisse, region et pays distinguent`() {
        listOf("geneve", "geneve-accent").forEach { f ->
            val g = show(f, PlaceSearch.group(if (f == "geneve") "Geneve" else "Genève", pho(f)))
            assertEquals("CH", g.first().representative.countryCode)
            assertEquals(Category.COMMUNE, g.first().representative.category)
            assertTrue(g.first().subtitleFr.contains("Suisse"))
            assertEquals(PlaceSearch.Match.EXACT, g.first().match)   // « Geneve » sans accent = Genève (accents latins ignorés)
        }
    }

    @Test fun `homonymes mondiaux - Springfield et San Jose jamais fusionnes, lignes distinctes`() {
        listOf("springfield" to "Springfield", "san-jose" to "San José").forEach { (f, q) ->
            listOf(nom(f), pho(f)).forEach { c ->
                val g = show(q, PlaceSearch.group(q, c))
                val communes = g.filter { it.representative.category == Category.COMMUNE && it.match == PlaceSearch.Match.EXACT }
                assertTrue("$q : ${communes.size}", communes.size >= 2)
                assertEquals("$q : lignes identiques", communes.size, communes.map { it.subtitleFr }.toSet().size)
            }
        }
        assertTrue(PlaceSearch.group("San José", pho("san-jose")).map { it.representative.countryCode }.toSet().containsAll(setOf("US", "CR")))
    }

    @Test fun `ecritures non latines et translitterations - constats par fournisseur`() {
        // Kanji : Nominatim → Tokyo (préfecture/ville) ; Photon → d'abord une GARE, constat à ne pas masquer.
        assertEquals("Tokyo", nom("tokyo-kanji").single().name)
        assertEquals(Category.POI, pho("tokyo-kanji").first().category)
        // Cyrillique : Moscou des deux côtés (nom localisé « fr »).
        assertTrue(nom("moskva-cyrillique").any { it.name == "Moscou" && it.category == Category.COMMUNE })
        // Translittération « Moskva » : Nominatim trouve Moscou, Photon renvoie une rivière et un village tadjik.
        assertTrue(nom("moskva-translit").any { it.name == "Moscou" })
        val p = pho("moskva-translit")
        assertTrue(p.first().name != "Moscou")
        // Après classement : le nom localisé « Moscou » ne correspond pas textuellement à « Moskva » → derrière les homonymes
        // exacts (village tadjik…). Constat : la translittération n'est pas résolue par le modèle, seulement par le fournisseur.
        val g = show("Moskva", PlaceSearch.group("Moskva", p))
        val moscou = g.indexOfFirst { it.titleFr == "Moscou" }
        assertTrue(moscou == -1 || g.take(moscou).any { it.match == PlaceSearch.Match.EXACT })
        // Grec : Athènes.
        assertEquals("GR", nom("athina-grec").single().countryCode)
    }

    @Test fun `antimeridien, haute latitude, sud, introuvable`() {
        val suva = nom("suva").single(); assertEquals("FJ", suva.countryCode); assertTrue(suva.point.lon > 178)
        val tav = nom("taveuni").single(); assertEquals(Category.LOCALITY, tav.category)   // île : jamais un point de départ précis
        assertTrue(tav.point.lon > 179 || tav.point.lon < -179)
        assertTrue(nom("longyearbyen").single().point.lat > 78)
        assertTrue(nom("ushuaia").all { it.countryCode == "AR" })
        assertTrue(nom("introuvable").isEmpty() && pho("introuvable").isEmpty())
        assertEquals("Aucun résultat dans aucune source : placez le point sur la carte.", PlaceMerge.merge("xyzzyqwv", emptyList(), emptyList()).notesFr.single())
    }

    @Test fun `INSEE explicite seulement s'il est communal - 75 departement refuse`() {
        val paris = nom("paris-extratags")
        assertEquals(setOf("75056"), paris.mapNotNull { it.communeCode }.toSet())
        assertTrue(paris.none { it.communeCode == "75" || it.communeCode == "751" })
        assertEquals("05026", nom("ceillac-extratags").single().communeCode)
        assertNull("sans extratags : aucun code inventé", nom("ceillac").single().communeCode)
    }

    @Test fun `fusion IGN + OSM - identite par code INSEE seulement, jamais par proximite`() {
        val ign = PlaceSearch.fromIgnSearch(javaClass.getResource("/geocoding/search-ceillac.json")!!.readText())
        // Sans identifiant explicite : deux lignes « Ceillac », signalées doublon possible, jamais fusionnées.
        val noId = PlaceMerge.merge("Ceillac", ign, nom("ceillac"))
        val ceillacs = noId.groups.filter { it.titleFr == "Ceillac" && it.representative.category == Category.COMMUNE }
        assertEquals(2, ceillacs.size)
        assertEquals(1, noId.possibleDuplicates.size); assertTrue(noId.possibleDuplicates.single().noteFr.contains("non prouvée"))
        assertTrue(noId.attributionsFr.any { it.contains("ODbL") } && noId.attributionsFr.any { it.contains("IGN") })
        // Avec ref:INSEE=05026 explicite : une seule entité, deux sources.
        val withId = PlaceMerge.merge("Ceillac", ign, nom("ceillac-extratags"))
        val one = withId.groups.filter { it.titleFr == "Ceillac" && it.representative.category == Category.COMMUNE }
        assertEquals(1, one.size); assertEquals(setOf("IGN", "OpenStreetMap"), one.single().members.map { it.source.substringBefore(' ') }.toSet())
        assertTrue(withId.possibleDuplicates.isEmpty())
        // Paris : IGN + Photon (sans INSEE) → jamais fusionné ; Paris (Texas) distinct par pays.
        val px = PlaceMerge.merge("Paris", PlaceSearch.fromIgnSearch(javaClass.getResource("/geocoding/search-paris.json")!!.readText()), pho("paris"))
        assertTrue(px.groups.all { g -> g.members.map { it.source.substringBefore(' ') }.toSet().size == 1 })
        show("Paris IGN+OSM", px.groups)
    }

    @Test fun `proprietes - aucune perte, aucun groupe multi-pays ou multi-sources sans INSEE, sur les 32 reponses`() {
        val dir = java.io.File(javaClass.getResource("/geocoding-osm")!!.toURI())
        dir.listFiles()!!.filter { it.name.endsWith(".json") }.forEach { f ->
            val c = if (f.name.startsWith("nominatim")) OsmGeocoding.fromNominatim(f.readText()) else OsmGeocoding.fromPhoton(f.readText())
            listOf(null, GeoPoint(0.0, 0.0), GeoPoint(-16.8, 179.9)).forEach { a ->
                val gs = PlaceSearch.group(f.name, c, a)
                assertEquals(f.name, c.size, gs.sumOf { it.members.size })
                assertTrue(f.name, gs.all { g -> g.members.map { it.countryCode }.toSet().size <= 1 })
                assertTrue(f.name, c.all { it.attributionFr == OsmGeocoding.ATTRIBUTION })
            }
        }
    }
}
