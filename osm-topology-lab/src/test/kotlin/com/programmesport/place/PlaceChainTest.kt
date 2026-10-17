package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.messages.OutdoorMessage
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.outdoor.OutdoorFacade.Outcome
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlaceSearch.Precision
import com.programmesport.place.PlacementFlow.Basis
import com.programmesport.place.PlacementFlow.Event
import com.programmesport.place.PlacementFlow.Phase
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chaîne réelle : recherche → lignes distinctes → aperçu → placement → confirmation → étape.
 * Fixtures IGN du 11/10/2026 (Licence Ouverte 2.0) et index GeoNames dérivé (CC BY 4.0), sans réseau.
 */
class PlaceChainTest {
    private val recorded = mapOf(
        "Paris" to "search-paris", "Ceillac" to "search-ceillac", "Geneve" to "search-geneve", "Genève" to "search-geneve",
        "Tokyo" to "search-tokyo", "Saas-Almagell" to "search-saas-almagell-hors-couverture",
        "Saint-Martin" to "search-saint-martin", "Lac d'Annecy" to "search-lac-d-annecy",
        "10 rue de Rivoli Paris" to "search-10-rue-de-rivoli-paris",
    )
    private fun ign(q: String): String? = recorded[q]?.let { javaClass.getResource("/geocoding/$it.json")!!.readText() }
    private val world = WorldPlaceSearch(GeoNamesIndexTest.all, ::ign)

    private fun pinNear(p: GeoPoint) = GeoPoint(p.lat + 0.004, p.lon + 0.004)

    private fun located(query: String, groups: List<PlaceSearch.Group>, id: String): PlacementFlow.State {
        var s = PlacementFlow.reduce(PlacementFlow.State(), Event.Results(query, groups)).state
        assertEquals(Phase.RESULTS, s.phase); assertNull(s.confirmed)
        s = PlacementFlow.reduce(s, Event.Select(id)).state
        assertEquals(Phase.LOCATED, s.phase); assertNotNull(s.provisional); assertNull(s.confirmed)
        return s
    }

    private fun placed(s0: PlacementFlow.State, pin: GeoPoint): PlacementFlow.State {
        assertNotNull(PlacementFlow.reduce(s0, Event.Confirm).refusalFr)
        val browsed = PlacementFlow.reduce(s0, Event.Browse(GeoPoint(0.0, 0.0))).state
        assertNull(browsed.confirmed); assertEquals(GeoPoint(0.0, 0.0), browsed.mapCenter)
        assertTrue(OutdoorFacade.placeAsWaypoint(browsed, "depart") is Outcome.Refused)
        var s = PlacementFlow.reduce(s0, Event.Place(pin)).state
        assertEquals(Phase.ADJUSTING, s.phase)
        assertTrue(OutdoorFacade.placeAsWaypoint(s, "depart") is Outcome.Refused)
        s = PlacementFlow.reduce(s, Event.Confirm).state
        assertEquals(pin, s.confirmed!!.point); assertEquals(Basis.USER_PLACED, s.confirmed!!.basis)
        assertNull(s.confirmed!!.point.elevation)
        return s
    }

    @Test fun `Paris et Ceillac - commune distincte, centre refuse, aiguille devenue etape`() {
        val paris = world.search("Paris")
        assertEquals("75056", paris.groups.first().representative.communeCode)
        assertTrue(paris.groups.any { it.representative.countryCode == "US" })
        assertTrue(paris.notesFr.any { it.startsWith("Plusieurs communes portent exactement ce nom") })
        assertTrue(OutdoorMessage.PLACE_HOMONYM_COMMUNES in paris.codes)
        assertTrue(paris.attributionsFr.any { "GeoNames" in it && "CC BY 4.0" in it })
        assertTrue(paris.attributionsFr.any { "Licence Ouverte" in it })
        val center = paris.groups.first().representative.point
        val pin = pinNear(center)
        assertTrue(RouteMath.distance(center, pin) > 400)
        val done = placed(located("Paris", paris.groups, paris.groups.first().id), pin)
        val step = OutdoorFacade.placeAsWaypoint(done, "depart") as Outcome.Ok
        assertEquals(pin, step.value.stop.waypoint.point)
        assertNotEquals(center, step.value.stop.waypoint.point)
        assertEquals(Basis.USER_PLACED, step.value.stop.basis)
        assertEquals(1, step.value.change.after.size)
        val again = PlacementFlow.reduce(done, Event.Results("Paris", paris.groups)).state
        assertTrue("une nouvelle recherche ne republie pas l'ancienne confirmation", OutdoorFacade.placeAsWaypoint(again, "autre") is Outcome.Refused)
        val kept = PlacementFlow.reduce(again, Event.Cancel).state
        assertEquals(pin, (OutdoorFacade.placeAsWaypoint(kept, "depart") as Outcome.Ok).value.stop.waypoint.point)

        val ceillac = world.search("Ceillac")
        assertEquals("05026", ceillac.groups.first().representative.communeCode)
        assertTrue(ceillac.notesFr.none { it.startsWith("Plusieurs communes") })
        val off = WorldPlaceSearch(GeoNamesIndexTest.all, { null }).search("Ceillac")
        assertEquals("05026", off.groups.first().representative.communeCode)
        val cPin = pinNear(ceillac.groups.first().representative.point)
        val cDone = placed(located("Ceillac", ceillac.groups, ceillac.groups.first().id), cPin)
        assertEquals(cPin, PlaceRoutePoint.adopt(cDone, "depart").waypoint.point)
    }

    @Test fun `Geneve Tokyo - ville etrangere, pas de centre confirme`() {
        listOf("Genève" to "CH", "Tokyo" to "JP").forEach { (q, cc) ->
            val r = world.search(q)
            val top = r.groups.first()
            assertEquals(cc, top.representative.countryCode)
            assertEquals(Category.COMMUNE, top.representative.category)
            assertEquals(Precision.AREA, top.representative.precision)
            assertTrue(r.groups.filter { it.representative.countryCode == "FR" }.none { it.match == PlaceSearch.Match.EXACT && it.representative.category == Category.COMMUNE })
            val pin = pinNear(top.representative.point)
            val done = placed(located(q, r.groups, top.id), pin)
            assertEquals(pin, PlaceRoutePoint.adopt(done, "depart").waypoint.point)
            assertNotEquals(top.representative.point, PlaceRoutePoint.adopt(done, "depart").waypoint.point)
        }
    }

    @Test fun `petite commune hors France - Aebtissinwisch, et absence de fournisseur`() {
        var calls = 0
        val off = WorldPlaceSearch(GeoNamesIndexTest.all, { calls++; null }).search("Äbtissinwisch")
        assertTrue(calls > 0)
        val g = off.groups.first()
        assertEquals("Aebtissinwisch", g.titleFr)
        assertEquals("DE", g.representative.countryCode)
        assertEquals(Precision.AREA, g.representative.precision)
        assertTrue(g.subtitleFr.contains("Allemagne") || g.subtitleFr.contains(g.representative.countryName ?: "DE"))
        assertTrue(off.groups.none { it.representative.countryCode == "FR" && it.match == PlaceSearch.Match.EXACT })
        val pin = pinNear(g.representative.point)
        assertEquals(pin, PlaceRoutePoint.adopt(placed(located("Äbtissinwisch", off.groups, g.id), pin), "depart").waypoint.point)

        val none = WorldPlaceSearch(null, null).search("Aebtissinwisch")
        assertEquals(WorldPlaceSearch.Mode.NO_SOURCE, none.mode)
        assertTrue(none.groups.isEmpty() && none.manualPlacementOffered)
        val hand = GeoPoint(53.96723, 9.28865)
        var s = PlacementFlow.reduce(PlacementFlow.State(), Event.Results(none.query, none.groups)).state
        s = PlacementFlow.reduce(s, Event.Place(hand)).state
        s = PlacementFlow.reduce(s, Event.Confirm).state
        val step = PlaceRoutePoint.adopt(s, "depart")
        assertEquals(hand, step.waypoint.point)
        assertEquals(Basis.USER_PLACED, step.basis)
        assertEquals("Point placé sur la carte", step.waypoint.label)
    }

    @Test fun `homonymes Saint-Martin - lignes distinctes, rien n est retenu`() {
        val r = world.search("Saint-Martin")
        val communes = r.groups.filter { it.representative.category == Category.COMMUNE && it.match == PlaceSearch.Match.EXACT }
        assertTrue(communes.size >= 2)
        assertEquals(communes.size, communes.map { it.subtitleFr }.toSet().size)
        assertTrue(OutdoorMessage.PLACE_HOMONYM_COMMUNES in r.codes)
        val s = PlacementFlow.reduce(PlacementFlow.State(), Event.Results("Saint-Martin", r.groups)).state
        assertTrue(OutdoorFacade.placeAsWaypoint(s, "depart") is Outcome.Refused)
        assertNull(s.selected)
    }

    @Test fun `recherche vide, fournisseur non appele, resultat approche non promu`() {
        var calls = 0
        val empty = WorldPlaceSearch(GeoNamesIndexTest.all, { calls++; ign(it) }).search("  ")
        assertEquals(0, calls)
        assertTrue(empty.groups.isEmpty())
        assertEquals(listOf(OutdoorMessage.PLACE_EMPTY_QUERY), empty.codes)
        assertEquals(WorldPlaceSearch.Mode.NO_SOURCE, WorldPlaceSearch(null, null).search("").mode)
        val forgedNote = WorldPlaceSearch(null, null).search("Saas-Almagell")
        assertTrue(forgedNote.groups.none { it.titleFr == "Saas-Almagell" })
        assertTrue(forgedNote.groups.none { it.match == PlaceSearch.Match.EXACT })

        val annecy = world.search("Lac d'Annecy")
        val lake = annecy.groups.first { it.representative.category == Category.WATER }
        assertEquals(Precision.AREA, lake.representative.precision)
        val loc = located("Lac d'Annecy", annecy.groups, lake.id)
        assertNotNull(PlacementFlow.reduce(loc, Event.Confirm).refusalFr)
        val confirmable = com.programmesport.multisport.MapLibreData.placement(loc)["features"]!!
            .jsonArray[0].jsonObject["properties"]!!.jsonObject["confirmable"]!!.jsonPrimitive.content
        assertEquals("false", confirmable)

        val addr = world.search("10 rue de Rivoli Paris").groups.first { it.representative.category == Category.ADDRESS }
        var s = located("10 rue de Rivoli Paris", listOf(addr), addr.id)
        s = PlacementFlow.reduce(s, Event.Confirm).state
        assertEquals(Basis.PRECISE_RESULT, s.confirmed!!.basis)
        assertEquals(addr.representative.point, s.confirmed!!.point)
        assertNull(s.confirmed!!.point.elevation)
        s = PlacementFlow.reduce(s, Event.Browse(GeoPoint(48.0, 2.0))).state
        val step = PlaceRoutePoint.adopt(s, "adresse")
        assertEquals(addr.representative.point, step.waypoint.point)
        assertNotEquals(GeoPoint(48.0, 2.0), step.waypoint.point)
        val lie = s.copy(confirmed = s.confirmed!!.copy(basis = Basis.PRECISE_RESULT, precision = Precision.AREA))
        assertTrue(OutdoorFacade.placeAsWaypoint(lie, "adresse") is Outcome.Refused)
    }

    @Test fun `ecritures non latines - Tokyo et Moscou hors ligne, sans commune francaise exacte`() {
        val off = WorldPlaceSearch(GeoNamesIndexTest.all, { null })
        val tokyo = off.search("東京")
        assertEquals("JP", tokyo.groups.first().representative.countryCode)
        assertTrue(tokyo.groups.none { it.representative.countryCode == "FR" && it.match == PlaceSearch.Match.EXACT && it.representative.category == Category.COMMUNE })
        val moscow = off.search("Москва")
        assertEquals("RU", moscow.groups.first().representative.countryCode)
        assertNotNull(PlacementFlow.reduce(located("Москва", moscow.groups, moscow.groups.first().id), Event.Confirm).refusalFr)
        assertEquals(Precision.AREA, GeoNamesIndex.categorize("H.LK").second)
        assertEquals(Precision.AREA, GeoNamesIndex.categorize("H.STM").second)
        assertEquals(Precision.FEATURE, GeoNamesIndex.categorize("H.SPNG").second)
        assertEquals(Precision.AREA, OsmGeocoding.categorize("natural", "water", null, false).second)
        assertEquals(Precision.AREA, OsmGeocoding.categorize("waterway", "river", null, false).second)
        assertEquals(Precision.FEATURE, OsmGeocoding.categorize("natural", "spring", null, false).second)
    }

    @Test fun `temps sur la fixture - pas un index mondial d adresses`() {
        val idx = GeoNamesIndexTest.all
        val queries = listOf("Paris", "Ceillac", "Genève", "東京", "Москва", "Springfield", "Aebtissinwisch", "Saint-Martin")
        val t0 = System.nanoTime()
        repeat(20) { queries.forEach { world.search(it) } }
        val ms = (System.nanoTime() - t0) / 1e6 / (20.0 * queries.size)
        println("PLACE chaîne : ${idx.size} lieux GeoNames, moyenne ${"%.2f".format(ms)} ms/requête (20 × ${queries.size}, fixture, pas cities500 complet)")
        assertTrue("moyenne ${ms} ms", ms < 200)
        val spring = world.search("Springfield")
        assertTrue(spring.groups.size >= 5)
        assertEquals(spring.groups.size, spring.groups.map { it.subtitleFr }.toSet().size)
        assertTrue(OutdoorMessage.PLACE_HOMONYM_COMMUNES in spring.codes)
    }
}
