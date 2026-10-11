package com.programmesport.topology

import com.programmesport.OsmTopologyEvidence
import com.programmesport.OsmWayRef
import com.programmesport.TravelMode
import com.programmesport.topology.OsmTagChecks.Kind
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmTagChecksTest {
    private val ref = LocalDate.of(2026, 10, 11)
    private fun way(id: Long, tags: String, nodes: String = "[$id,${id + 1}]") =
        """{"type":"way","id":$id,"nodes":$nodes,"geometry":[{"lat":44.0,"lon":6.0},{"lat":44.001,"lon":6.0}],"tags":{$tags}}"""

    @Test
    fun `sens unique - velo a contresens signale, pieton non, exception cyclable respectee`() {
        val osm = OsmTopologyEvidence.parse("""{"elements":[${way(1, "\"highway\":\"residential\",\"oneway\":\"yes\"")},
            ${way(3, "\"highway\":\"residential\",\"oneway\":\"yes\",\"oneway:bicycle\":\"no\"")},${way(5, "\"highway\":\"residential\",\"oneway\":\"-1\"")}]}""")
        fun kinds(refs: List<OsmWayRef>, t: TravelMode) = OsmTagChecks.check(osm.assess(refs, t), refs, t, ref).filter { it.kind == Kind.ONEWAY_AGAINST }.map { it.way }
        assertEquals(listOf(1L), kinds(listOf(OsmWayRef(1, true)), TravelMode.BIKE))
        assertEquals(emptyList<Long>(), kinds(listOf(OsmWayRef(1, false)), TravelMode.BIKE))
        assertEquals(emptyList<Long>(), kinds(listOf(OsmWayRef(1, true)), TravelMode.WALK))
        assertEquals(emptyList<Long>(), kinds(listOf(OsmWayRef(3, true)), TravelMode.BIKE))
        assertEquals(listOf(5L), kinds(listOf(OsmWayRef(5, false)), TravelMode.BIKE))
    }

    @Test
    fun `contradictions, structures, acces propre au mode, age des releves`() {
        val osm = OsmTopologyEvidence.parse("""{"elements":[
            ${way(1, "\"highway\":\"footway\",\"foot\":\"no\",\"bridge\":\"yes\",\"check_date\":\"2018-05\"")},
            ${way(3, "\"highway\":\"residential\",\"sac_scale\":\"alpine_hiking\",\"access\":\"no\",\"foot\":\"yes\",\"survey:date\":\"2025-06-01\"")},
            ${way(5, "\"highway\":\"steps\",\"tunnel\":\"no\"")}]}""")
        val refs = listOf(OsmWayRef(1), OsmWayRef(3), OsmWayRef(5))
        val f = OsmTagChecks.check(osm.assess(refs, TravelMode.WALK), refs, TravelMode.WALK, ref)
        fun at(w: Long) = f.filter { it.way == w }.map { it.kind }.toSet()
        assertEquals(setOf(Kind.CONTRADICTORY_TAGS, Kind.STRUCTURE, Kind.SURVEY_OLD), at(1))
        assertEquals(setOf(Kind.CONTRADICTORY_TAGS, Kind.MODE_SPECIFIC_ACCESS), at(3))
        assertEquals(setOf(Kind.STRUCTURE, Kind.SURVEY_DATE_UNKNOWN), at(5))
    }

    @Test
    fun `donnees reelles - Table Mountain non officiel et deconseille, dates de releve rares`() {
        val text = javaClass.getResource("/osm/world/tablemountain-2026-10-11.json")!!.readText()
        val osm = OsmTopologyEvidence.parse(text)
        val ids = Json.parseToJsonElement(text).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }
            .filter { it["type"]!!.jsonPrimitive.content == "way" }.map { it["id"]!!.jsonPrimitive.long }
        var unknown = 0; var informal = 0
        ids.forEach { id ->
            val refs = listOf(OsmWayRef(id))
            val f = OsmTagChecks.check(osm.assess(refs, TravelMode.WALK), refs, TravelMode.WALK, ref)
            if (f.any { it.kind == Kind.SURVEY_DATE_UNKNOWN }) unknown++
            if (f.any { it.kind == Kind.INFORMAL_OR_DISCOURAGED }) informal++
        }
        println("TAGCHECK Table Mountain : ${ids.size} voies, non officielles/déconseillées $informal, sans date de relevé $unknown")
        val blink = listOf(OsmWayRef(452727348))
        val f = OsmTagChecks.check(osm.assess(blink, TravelMode.WALK), blink, TravelMode.WALK, ref).map { it.detail }
        assertTrue(f.toString(), "informal=yes" in f && "access=discouraged" in f && "access=discouraged, foot=yes" in f)
        assertTrue(informal >= 1)
    }

    @Test
    fun `dates OSM - formats courants seulement`() {
        assertEquals(LocalDate.of(2020, 1, 1), OsmTagChecks.parse("2020"))
        assertEquals(LocalDate.of(2020, 6, 1), OsmTagChecks.parse("2020-06"))
        assertEquals(null, OsmTagChecks.parse("summer 2020"))
        assertEquals(null, OsmTagChecks.parse("2020-13-45"))
    }
}
