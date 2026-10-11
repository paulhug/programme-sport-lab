package com.programmesport.qualif

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OfflineCoverage
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.RouteIndex
import com.programmesport.nav.LiveGuidance
import com.programmesport.privacy.ResumeSnapshotStore
import com.programmesport.track.GpxSalvage
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scénarios bout en bout (campagnes A/B/E/F) sur le trek public run52 (IGN, 2 étapes, altitudes RGE ALTI). */
class EndToEndQualifTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "docs/grok").isDirectory }
    private val trek: RunningRoute by lazy {
        fun coords(f: File) = Json.parseToJsonElement(f.readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            .map { GeoPoint(it.jsonArray[1].jsonPrimitive.content.toDouble(), it.jsonArray[0].jsonPrimitive.content.toDouble()) }
        val z = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json")).zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.content.toDouble() }) { p, h -> p.copy(elevation = h) } }
        RunningRoute("run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, travel = TravelMode.WALK, closed = false, source = "IGN", shape = RouteShape.ORDERED,
            waypoints = listOf(RouteWaypoint("w1", "Chalet", legs[0][legs[0].size / 2]), RouteWaypoint("w2", "Lac", legs[1].last())))
    }
    private val at = Instant.parse("2026-10-11T12:00:00Z").toEpochMilli()

    @Test fun `itineraire - export GPX - reimport - comparaison - guidage interrompu - reprise - suppression`() {
        val gpx = RouteExport.export(trek, ExportOptions()).bytes
        val back = GpxImport.parse(gpx, at).single()
        assertEquals(trek.segments.size, back.segments.size)
        trek.segments.zip(back.segments).forEach { (a, b) -> assertEquals(a.size, b.size)
            a.zip(b).forEach { (p, q) -> assertTrue(kotlin.math.abs(p.lat - q.lat) < 1e-6 && kotlin.math.abs(p.lon - q.lon) < 1e-6)
                assertEquals("altitude arrondie au décimètre à l'export", p.elevation!!, q.elevation!!, 0.0501) } }
        assertEquals(trek.waypoints.map { it.label }, back.waypoints.map { it.label })
        assertEquals("même géométrie ⇒ même clé (reprise possible après réimport)", OfflineCoverage.geometryKey(trek), OfflineCoverage.geometryKey(back))
        // Guidage simulé sur l'itinéraire réimporté, interrompu à mi-parcours, instantané persisté, reprise sur l'original.
        val idx = RouteIndex(back); val g = LiveGuidance(back); var t = 1_000_000L
        val fixes = generateSequence(0.0) { it + 8.0 }.takeWhile { it <= idx.lengthM }.map { d -> idx.pointAt(d)!!.point.let { LiveGuidance.Fix(it.lat, it.lon, t.also { t += 4000 }, 6.0) } }.toList() +
            idx.pointAt(idx.lengthM)!!.point.let { LiveGuidance.Fix(it.lat, it.lon, t + 4000, 4.0) }
        fixes.take(fixes.size / 2).forEach { g.feed(it) }
        val dir = Files.createTempDirectory("e2e").toFile(); val store = ResumeSnapshotStore(dir, { Instant.ofEpochMilli(at) })
        store.save(g.snapshot())
        val g2 = LiveGuidance.restore(trek, store.load()!!)!!
        val ups = fixes.drop(fixes.size / 2).map(g2::feed)
        assertEquals(LiveGuidance.State.FINISHED, ups.last().state)
        assertEquals("les deux étapes signalées une seule fois au total", 2, (g.snapshot().reachedWaypoints + g2.snapshot().reachedWaypoints).size)
        assertTrue(ups.none { LiveGuidance.Alert.OFF_ROUTE in it.alerts })
        store.save(g2.snapshot()); assertNull("arrivée : instantané purgé", store.load())
    }

    @Test fun `GPX abime - recuperation - pertes affichees - reexport - rien d'invente (fuzz 300, graine fixe)`() {
        val gpx = String(RouteExport.export(trek, ExportOptions()).bytes, Charsets.UTF_8)
        val orig = trek.points.map { Math.round(it.lat * 1e6) to Math.round(it.lon * 1e6) }.toSet()
        val rnd = Random(2026); var salvaged = 0; var unrecoverable = 0
        repeat(300) { k ->
            var s = gpx
            when (k % 5) {
                0 -> s = s.substring(0, rnd.nextInt(s.length / 4, s.length))
                1 -> { val i = s.indexOf("lat=\"", rnd.nextInt(s.length / 2)); if (i > 0) s = s.substring(0, i + 5) + "999" + s.substring(i + 5) }
                2 -> { val i = rnd.nextInt(s.length); s = s.substring(0, i) + "<<" + s.substring(i) }
                3 -> { val i = s.indexOf("<trkpt", rnd.nextInt(s.length / 2)); val j = s.indexOf("</trkpt>", i) + 8; if (i > 0 && j > i) s = s.substring(0, j) + s.substring(i, j) + s.substring(j) }
                else -> { val i = s.indexOf("<ele>", rnd.nextInt(s.length / 2)); val j = s.indexOf("</ele>", i) + 6; if (i > 0 && j > i) s = s.substring(0, i) + s.substring(j) }
            }
            when (val o = GpxSalvage.salvage(s.toByteArray(), at)) {
                is GpxSalvage.Outcome.Salvaged -> { salvaged++
                    val pts = o.routes.flatMap { it.points }
                    assertTrue("cas $k : point inventé", pts.all { (Math.round(it.lat * 1e6) to Math.round(it.lon * 1e6)) in orig })
                    assertTrue(o.loss.reasonFr.isNotEmpty())
                    val again = GpxImport.parse(RouteExport.export(o.routes.first(), ExportOptions()).bytes, at).single()
                    assertEquals("cas $k : réexport fidèle", o.routes.first().segments.map { it.size }, again.segments.map { it.size }) }
                is GpxSalvage.Outcome.Intact -> o.routes.flatMap { it.points }.forEach { p -> assertTrue("cas $k", (Math.round(p.lat * 1e6) to Math.round(p.lon * 1e6)) in orig) }
                is GpxSalvage.Outcome.Unrecoverable -> unrecoverable++
            }
        }
        println("QUALIF salvage fuzz : récupérés=$salvaged irrécupérables=$unrecoverable")
        assertTrue(salvaged > 100)
    }
}
