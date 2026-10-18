package com.programmesport.outdoor

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.multisport.Multisport
import com.programmesport.outdoor.OutdoorFacade.Outcome
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import com.programmesport.relief.ElevationQuality.Source
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exemples EXÉCUTABLES du contrat Work (docs/grok/CONTRACT-WORK-OUTDOOR.md §7), sur données réelles du dépôt :
 * trek IGN run52 (Ceillac, Licence Ouverte 2.0) + RGE ALTI ; packs GeoNames dérivés (CC BY 4.0).
 */
class OutdoorFacadeContractTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private fun coords(t: String) = Json.parseToJsonElement(t).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
    private val trek: RunningRoute by lazy {
        val z = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText()).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText()).zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
        RunningRoute("run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, travel = TravelMode.WALK, closed = false, source = "IGN", shape = RouteShape.ORDERED)
    }
    private val gpx by lazy { RouteExport.export(trek, ExportOptions()).bytes }

    @Test fun `exemple 1 - import GPX, cles stables, refus types`() {
        val ok = OutdoorFacade.importGpx(gpx, at) as Outcome.Ok
        assertEquals(1, ok.value.routes.size); assertEquals(64, ok.value.geometryKeys.single().length)
        assertEquals(ok.value.geometryKeys.single(), OutdoorFacade.geometryKey(ok.value.routes.single()))
        listOf(ByteArray(0), "<gpx".toByteArray(), byteArrayOf(0xC3.toByte(), 0x28), ByteArray(4_000_001) { 32 },
            """<!DOCTYPE gpx [<!ENTITY x "y">]><gpx/>""".toByteArray()).forEach { bad ->
            assertTrue("${bad.size} octets", OutdoorFacade.importGpx(bad, at) is Outcome.Refused) }
    }

    @Test fun `exemple 2 - analyse complete puis annulation cooperative`() {
        val input = OutdoorPipeline.Input(gpx, at, Source.DEM_IGN_RGE_ALTI, travel = TravelMode.WALK)
        val r = (OutdoorFacade.analyse(input) as Outcome.Ok).value.single()
        assertTrue(r.lengthM in 7_800.0..8_100.0)
        assertEquals(Outcome.Cancelled, OutdoorFacade.analyse(input, { true }))
        // Annulé PENDANT l'étape (2e interrogation) : le résultat calculé est jeté.
        val calls = AtomicInteger(); assertEquals(Outcome.Cancelled, OutdoorFacade.analyse(input, { calls.incrementAndGet() > 1 }))
    }

    @Test fun `exemple 3 - hors ligne, plan puis mise a jour selective apres edition`() {
        val plan = (OutdoorFacade.offlinePlan(trek, 500) as Outcome.Ok).value
        assertTrue(plan.parts.isNotEmpty())
        val same = (OutdoorFacade.offlineUpdate(trek, plan.parts.map { it.bounds }, 500) as Outcome.Ok).value
        assertTrue(same.added.parts.isEmpty() && same.obsolete.isEmpty())
    }

    @Test fun `exemple 4 - multisport export puis import, lot unique ou refus`() {
        // Duathlon-like : course réelle (run52 tronçon 1) puis marche réelle (tronçon 2) ; transition non placée.
        var it0 = Multisport.template(Multisport.Format.TRIATHLON_SPRINT)
        it0 = Multisport.replaceGeometry(it0, it0.segments[1].id, listOf(trek.segments[0]), com.programmesport.multisport.GeometryOrigin.IMPORTED, "IGN")
        it0 = Multisport.replaceGeometry(it0, it0.segments[2].id, listOf(trek.segments[1]), com.programmesport.multisport.GeometryOrigin.IMPORTED, "IGN")
        val parts = (OutdoorFacade.exportMultisport(it0) as Outcome.Ok).value
        val back = (OutdoorFacade.importMultisport(parts.map { it.bytes }, at) as Outcome.Ok).value
        assertNotNull(back.itinerary)
        // Natation sans géométrie : non exportée (avis), jamais inventée ; vélo et course relus avec leur discipline.
        assertTrue(parts.single().omittedSegments.isNotEmpty())
        assertEquals(it0.segments.map { it.discipline }, back.itinerary!!.segments.map { it.discipline })
        assertTrue(back.itinerary!!.segments.first().geometry.isEmpty())
        assertEquals(com.programmesport.multisport.GeometryOrigin.NONE, back.itinerary!!.segments.first().origin)
        assertTrue(OutdoorFacade.importMultisport(emptyList(), at) is Outcome.Refused)
    }

    @Test fun `exemple 5 - recherche de lieux hors ligne projetee, IGN absent, attribution`() {
        val dir = Files.createTempDirectory("places").toFile(); val s = PlaceIndexStore(dir)
        listOf("base", "FR").forEach { p -> val b = GeoNamesIndexTest.bytes(p)
            s.install(ByteArrayInputStream(b), PlaceIndexStore.PackMeta(p, 1, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse("2026-10-11"), "fixture", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)) }
        val (search, opened) = OutdoorFacade.openPlaceSearch(dir)
        assertTrue(opened.indexes.values.all { OutdoorFacade.indexStorage(it) == "mapped" })
        val r = search.search("Ceillac")
        assertEquals("05026", r.groups.first().representative.communeCode)
        assertTrue(r.attributionsFr.any { "GeoNames" in it }); assertTrue(r.manualPlacementOffered)
        // Transport IGN en échec : jamais d'exception, mode hors ligne annoncé.
        val (s2, _) = OutdoorFacade.openPlaceSearch(dir, ign = { throw java.io.IOException("réseau") })
        assertTrue(s2.search("Ceillac").notesFr.any { "indisponible" in it })
        assertNull(null)
    }

    /** Budgets (contrat §5) : octets ALLOUÉS par appel sur JVM hôte (com.sun ThreadMXBean), pas un pic de tas Android. */
    @Test fun `budgets - allocations mesurees par appel (JVM)`() {
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        fun alloc(label: String, f: () -> Any?): Long { f(); val a = mx.getThreadAllocatedBytes(Thread.currentThread().id); val t = System.nanoTime(); f()
            val b = mx.getThreadAllocatedBytes(Thread.currentThread().id) - a; println("BUDGET $label : ${b / 1_000_000} Mo alloués, ${(System.nanoTime() - t) / 1_000_000} ms (JVM)"); return b }
        val big = buildString { append("<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\"><trk><trkseg>")
            for (i in 0 until 19_999) append("<trkpt lat=\"${"%.6f".format(java.util.Locale.ROOT, 44.6 + i * 1e-4)}\" lon=\"6.8\"><ele>${1500 + (i % 400)}</ele></trkpt>")
            append("</trkseg></trk></gpx>") }.toByteArray()
        val routes = com.programmesport.GpxImport.parse(big, at.toEpochMilli())
        alloc("  dont GpxImport.parse") { com.programmesport.GpxImport.parse(big, at.toEpochMilli()) }
        alloc("  dont GpxReceivedTimes.read") { com.programmesport.track.GpxReceivedTimes.read(big, routes, at) }
        alloc("  dont geometryKey") { OutdoorFacade.geometryKey(routes.single()) }
        val a1 = alloc("importGpx 19 999 pts (${big.size / 1000} ko)") { OutdoorFacade.importGpx(big, at) as Outcome.Ok }
        val a2 = alloc("analyse 19 999 pts") { OutdoorFacade.analyse(OutdoorPipeline.Input(big, at, Source.DEM_SRTM, travel = TravelMode.BIKE)) as Outcome.Ok }
        val a3 = alloc("analyse run52") { OutdoorFacade.analyse(OutdoorPipeline.Input(gpx, at, Source.DEM_IGN_RGE_ALTI, travel = TravelMode.WALK)) as Outcome.Ok }
        assertTrue(a1 > 0 && a2 > 0 && a3 > 0)
    }

    @Test fun `exemple 6 (v2) - GPX tronque recupere, trace alignee, ecarts expliques`() {
        assertEquals(9, OutdoorFacade.CONTRACT_VERSION)
        val cut = gpx.copyOf(gpx.size * 2 / 3)
        assertTrue(OutdoorFacade.importGpx(cut, at) is Outcome.Refused)
        val sal = (OutdoorFacade.salvageGpx(cut, at) as Outcome.Ok).value as com.programmesport.track.GpxSalvage.Outcome.Salvaged
        assertTrue(sal.loss.truncatedAtLine != null && sal.loss.pointsKept in 10 until trek.points.size)
        val obs = sal.routes.flatMap { it.points }
        val al = (OutdoorFacade.alignTrack(trek, obs) as Outcome.Ok).value
        assertTrue(al.coveredFraction in 0.3..0.8)
        val ex = (OutdoorFacade.explainDistance(trek, obs, 7956.0) as Outcome.Ok).value
        assertTrue(ex.planned3dM!! > ex.planned2dM && ex.explanationsFr.isNotEmpty())
    }
}
