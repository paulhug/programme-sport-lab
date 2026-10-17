package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.track.TrackAnomalies.Kind
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackAnomaliesTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun route(segs: List<List<GeoPoint>>, travel: TravelMode = TravelMode.WALK) = RunningRoute("t", "t", segs[0][0], segs.flatten(),
        segs.sumOf { s -> s.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } }, null, null, mode = RunMode.EASY, computedAt = 0,
        segments = segs, travel = travel, closed = false, imported = true)

    @Test
    fun `trace reelle IGN run52 - aucun point disparate`() {
        (0..2).forEach { i ->
            val pts = Json.parseToJsonElement(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()).jsonObject["geometry"]!!
                .jsonObject["coordinates"]!!.jsonArray.map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
            val f = TrackAnomalies.check(route(listOf(pts))).filter { it.kind != Kind.DUPLICATE }
            assertTrue("leg-$i $f", f.isEmpty())
        }
    }

    @Test
    fun `saut, doublon, pointe, altitude aberrante, ecart de troncons - situes, rien repare`() {
        val a = GeoPoint(44.660, 6.770, 1650.0); val b = GeoPoint(44.6605, 6.770, 1652.0)
        val spike = GeoPoint(44.700, 6.770, 1655.0)            // ~4,4 km au nord puis retour
        val c = GeoPoint(44.6606, 6.770, 1653.0)
        val far = GeoPoint(44.680, 6.770, 1700.0)              // saut ~2,2 km
        val wild = GeoPoint(44.68003, 6.770, 1900.0)           // +200 m sur ~3 m
        val seg2 = listOf(GeoPoint(44.690, 6.770, 1710.0), GeoPoint(44.6905, 6.770, 1712.0))
        val r = route(listOf(listOf(a, b, b, spike, c, far, GeoPoint(44.6801, 6.770, 1701.0), wild.copy(lat = 44.6801 + 10 / 111_195.0)), seg2))
        val f = TrackAnomalies.check(r)
        val kinds = f.map { it.kind }
        assertTrue(f.toString(), Kind.DUPLICATE in kinds && Kind.SPIKE in kinds && Kind.JUMP in kinds && Kind.ELEVATION_SPIKE in kinds && Kind.SEGMENT_GAP in kinds)
        assertEquals(3, f.single { it.kind == Kind.SPIKE }.index)
        assertEquals(1, f.single { it.kind == Kind.SEGMENT_GAP }.segment)
        assertEquals(8, r.points.size + 0 - 2) // rien retiré
    }

    @Test
    fun `antimeridien et pole - pas de faux saut a 180 degres, saut reel pres du pole mesure`() {
        val across = route(listOf(listOf(GeoPoint(-16.8, 179.9995), GeoPoint(-16.8, -179.9995))))
        assertTrue(TrackAnomalies.check(across).isEmpty())
        val polar = route(listOf(listOf(GeoPoint(84.0, 0.0), GeoPoint(84.0, 10.0))))
        val j = TrackAnomalies.check(polar).single()
        assertEquals(Kind.JUMP, j.kind); assertTrue(j.valueM in 100_000.0..120_000.0)
    }

    @Test
    fun `gros volume - 20 000 points GPX (plafond GpxImport) importes puis controles en temps borne`() {
        val sb = StringBuilder("<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><trkseg>")
        for (i in 0 until 20_000) sb.append("<trkpt lat=\"${"%.6f".format(java.util.Locale.ROOT, 44.0 + i * 0.00005)}\" lon=\"6.0\"><ele>${1000 + (i % 100)}</ele></trkpt>")
        sb.append("</trkseg></trk></gpx>")
        val t0 = System.nanoTime()
        val r = GpxImport.parse(sb.toString().toByteArray(), 0).single()
        val f = TrackAnomalies.check(r)
        val ms = (System.nanoTime() - t0) / 1e6
        println("BENCH TrackAnomalies 20 000 points : import + contrôle ${"%.0f".format(ms)} ms, ${f.size} constats, ${"%.1f".format(r.distanceM / 1000)} km")
        assertEquals(20_000, r.points.size)
        // 99 m de chute tous les 100 points sur ~5,6 m : signalé, pas corrigé.
        assertEquals(199, f.count { it.kind == Kind.ELEVATION_SPIKE })
        assertTrue(ms < 10_000)
    }
}
