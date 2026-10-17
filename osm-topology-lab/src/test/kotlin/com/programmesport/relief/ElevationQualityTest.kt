package com.programmesport.relief

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.relief.ElevationQuality.Source
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElevationQualityTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun route(segs: List<List<GeoPoint>>) = RunningRoute("q", "q", segs[0][0], segs.flatten(), 1.0, null, null, mode = RunMode.TRAIL,
        computedAt = 0, segments = segs, travel = TravelMode.WALK, closed = false, imported = true)
    private fun profile(segs: List<List<GeoPoint>>) = RouteProfile(RouteIndex(route(segs)))

    @Test
    fun `seuil 3 m identique a RouteMath ascent, bruit plat absorbe`() {
        val rnd = java.util.Random(7)
        val flat = (0 until 400).map { GeoPoint(44.0 + it * 0.0001, 6.0, 1000 + rnd.nextGaussian() * 1.2) }
        val r = ElevationQuality.assess(profile(listOf(flat)), Source.RECEIVED_GPS)
        assertEquals(RouteMath.ascent(flat)!!, r.bands!!.single { it.thresholdM == 3.0 }.ascentM, 1e-9)
        val raw = r.bands!!.first().ascentM
        println("RELIEF bruit gaussien σ=1,2 m sur 4,4 km plats : D+ brut ${"%.0f".format(raw)} m, à 3 m ${"%.0f".format(r.bands!![2].ascentM)} m, à 10 m ${"%.0f".format(r.bands!!.last().ascentM)} m")
        // Constat : l'hystérésis 3 m de RouteMath laisse ~15 % du D+ de bruit pour σ = 1,2 m ; 10 m l'absorbe.
        assertTrue(raw > 150 && r.bands!![2].ascentM < raw * 0.2 && r.bands!!.last().ascentM < 5)
        assertFalse(r.durationReliable)
    }

    @Test
    fun `RGE ALTI reel run52 - bande de D+ etroite, duree fiable, aucun artefact`() {
        val z = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i ->
            val c = Json.parseToJsonElement(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            c.map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }.zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) }
        }
        val r = ElevationQuality.assess(profile(legs), Source.DEM_IGN_RGE_ALTI)
        println("RELIEF run52 RGE ALTI : ${r.bands!!.map { "${it.thresholdM.toInt()} m→+${it.ascentM.toInt()}/-${it.descentM.toInt()}" }} écart ${"%.2f".format(r.ascentSpread)}")
        assertTrue(r.durationReliable && r.artefacts.isEmpty())
    }

    @Test
    fun `SRTM Table Mountain - falaise signalee comme artefact probable`() {
        val o = Json.parseToJsonElement(javaClass.getResource("/elevation/srtm30m-world-2026-10-11.json")!!.readText()).jsonObject["ways"]!!.jsonObject["tablemountain"]!!.jsonObject
        val id = o["way"]!!.jsonPrimitive.long
        val w = Json.parseToJsonElement(javaClass.getResource("/osm/world/tablemountain-2026-10-11.json")!!.readText()).jsonObject["elements"]!!.jsonArray.map { it.jsonObject }.single { it["id"]!!.jsonPrimitive.long == id }
        val pts = w["geometry"]!!.jsonArray.map { GeoPoint(it.jsonObject["lat"]!!.jsonPrimitive.double, it.jsonObject["lon"]!!.jsonPrimitive.double) }
            .zip(o["elevations"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) }
        val r = ElevationQuality.assess(profile(listOf(pts)), Source.DEM_SRTM)
        assertTrue(r.artefacts.isNotEmpty())
        assertTrue(r.noticesFr.any { it.contains("artefact") } && r.noticesFr.any { it.contains("SRTM") })
    }

    @Test
    fun `troncon sans relief - pas de D+ total, duree non fiable, jamais recolle`() {
        val a = (0 until 50).map { GeoPoint(44.0 + it * 0.0002, 6.0, 1000.0 + it) }
        val b = (0 until 50).map { GeoPoint(44.02 + it * 0.0002, 6.0) }
        val r = ElevationQuality.assess(profile(listOf(a, b)), Source.DEM_IGN_RGE_ALTI)
        assertNull(r.bands); assertFalse(r.durationReliable)
        assertTrue(r.noticesFr.any { it.contains("incomplet") })
    }
}
