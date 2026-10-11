package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch
import com.programmesport.place.PlacementFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapLibreDataTest {
    private fun roles(fc: JsonObject) = fc["features"]!!.jsonArray.map { it.jsonObject["properties"]!!.jsonObject["role"]!!.jsonPrimitive.content }

    @Test fun `lacune jamais dessinee comme une ligne, antimeridien deroule`() {
        val a = listOf(GeoPoint(-16.80, 179.98), GeoPoint(-16.80, -179.99))
        val b = listOf(GeoPoint(-16.70, -179.90), GeoPoint(-16.69, -179.89))
        val it = Itinerary("x", "x", listOf(Segment("s1", Discipline.SWIM_OPEN_WATER, listOf(a), GeometryOrigin.MANUAL),
            Segment("s2", Discipline.RUN, listOf(b), GeometryOrigin.MANUAL)), listOf(Transition("t1", GeoPoint(-16.80, -179.985))))
        val fc = MapLibreData.itinerary(Multisport.analyse(it), it)
        val lines = fc["features"]!!.jsonArray.map { it.jsonObject }.filter { f -> f["geometry"]!!.jsonObject["type"]!!.jsonPrimitive.content == "LineString" }
        assertEquals(2, lines.size)   // uniquement les segments : aucune ligne de raccord
        val c = lines[0]["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        assertEquals(180.01, (c[1] as JsonArray)[0].jsonPrimitive.double, 1e-9)   // -179,99 déroulé en 180,01
        assertTrue(roles(fc).contains("gap_marker"))
        val bb = MapLibreData.bounds(it)!!
        assertTrue("emprise étroite, pas le tour du monde : ${bb.toList()}", bb[2] - bb[0] < 1.0)
    }

    @Test fun `placement - provisoire et confirme distingues`() {
        val g = PlaceSearch.group("Ceillac", PlaceSearch.fromIgnSearch(javaClass.getResource("/geocoding/search-ceillac.json")!!.readText()))
        var s = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Ceillac", g)).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Select(g.first().id)).state
        assertEquals(listOf("provisional"), roles(MapLibreData.placement(s)))
        assertEquals("false", MapLibreData.placement(s)["features"]!!.jsonArray[0].jsonObject["properties"]!!.jsonObject["confirmable"]!!.jsonPrimitive.content)
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Place(GeoPoint(44.65, 6.78))).state
        s = PlacementFlow.reduce(s, PlacementFlow.Event.Confirm).state
        assertTrue(roles(MapLibreData.placement(s)).contains("confirmed"))
        assertEquals(g.size, MapLibreData.searchResults(g)["features"]!!.jsonArray.size)
    }
}
