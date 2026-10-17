package com.programmesport.place

import com.programmesport.RouteGeography
import com.programmesport.RouteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CONSTATS sur le code actuel (copie labo de `RouteGeography` / `RouteMath.parsePlaces`, propriété Work), sur réponses IGN
 * réelles. Ces tests DOCUMENTENT le comportement actuel ; ils ne le modifient pas. Voir PLACE-SEARCH-CONTRACT.md.
 */
class RouteGeographyFindingsTest {
    private fun fx(n: String) = javaClass.getResource("/geocoding/$n.json")!!.readText()

    @Test fun `autocompletion actuelle - commune et departement de Paris ont le meme libelle`() {
        val r = RouteGeography.completion(fx("completion-paris"))
        val labels = r.take(2).map { it.label }
        assertEquals(listOf("Paris — France", "Paris — France"), labels)   // indiscernables pour la personne
        val ours = PlaceSearch.group("Paris", PlaceSearch.fromIgnCompletion(fx("completion-paris")))
        assertTrue(ours[0].subtitleFr != ours[1].subtitleFr)
    }

    @Test fun `recherche actuelle - nature du lieu perdue et France ajoutee partout`() {
        val r = RouteGeography.disambiguate(RouteMath.parsePlaces(fx("search-ceillac")))
        assertTrue(r.all { it.label.endsWith(", France") })
        assertEquals(setOf("poi"), r.map { it.kind }.toSet())   // sommet, site de vol libre, commune : tous « poi »
        // Les communes homonymes Saint-Martin : libellés actuels identiques sans département.
        val sm = RouteGeography.disambiguate(RouteMath.parsePlaces(fx("search-saint-martin"))).take(4).map { it.label }
        println("CONSTAT Saint-Martin actuel : $sm")
        assertEquals(1, sm.toSet().size)
    }
}
