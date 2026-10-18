package com.programmesport.multisport

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Cycle D — propriétés sur itinéraires aléatoires (graine fixe, reproductibles), contre-exemples, volume et mémoire. */
class MultisportPropertyTest {
    private fun randomItinerary(rnd: Random): Itinerary {
        val n = rnd.nextInt(1, 31)
        // Zones : Alpes, 78° N (Svalbard), antiméridien (Fidji), hémisphère sud (Andes).
        val base = listOf(GeoPoint(44.6, 6.8), GeoPoint(78.2, 15.6), GeoPoint(-16.8, 179.99), GeoPoint(-33.0, -70.0))[rnd.nextInt(4)]
        var cur = base
        val segs = (1..n).map { i ->
            val d = Discipline.entries[rnd.nextInt(Discipline.entries.size)]
            val parts = if (rnd.nextInt(8) == 0) emptyList() else (1..rnd.nextInt(1, 4)).map {
                if (rnd.nextInt(3) == 0) cur = GeoPoint(cur.lat + rnd.nextDouble(-0.01, 0.01), wrap(cur.lon + rnd.nextDouble(-0.01, 0.01)))   // lacune
                List(rnd.nextInt(2, 40)) { _ -> cur = GeoPoint((cur.lat + rnd.nextDouble(-0.0005, 0.0005)).coerceIn(-89.0, 89.0), wrap(cur.lon + rnd.nextDouble(-0.0005, 0.0005)),
                    if (rnd.nextBoolean()) rnd.nextDouble(0.0, 3000.0) else null); cur }
            }
            Segment("s$i", d, parts, if (parts.isEmpty()) GeometryOrigin.NONE else GeometryOrigin.MANUAL, customLabel = if (d == Discipline.CUSTOM) "libre $i — ü" else null)
        }
        return Itinerary("r", "aléatoire", segs, List(n - 1) { i -> Transition("t${i + 1}", if (rnd.nextBoolean()) GeoPoint(cur.lat, cur.lon) else null, if (rnd.nextInt(4) == 0) rnd.nextLong(0, 900) else null) })
    }
    private fun wrap(l: Double) = if (l > 180) l - 360 else if (l < -180) l + 360 else l

    @Test fun `proprietes - 400 itineraires aleatoires`() {
        val rnd = Random(20261011)
        repeat(400) { k ->
            val it = randomItinerary(rnd)
            val r = Multisport.analyse(it)
            assertEquals(r.segments.sumOf { s -> s.lengthM ?: 0.0 }, r.knownLengthM, 1e-6)
            assertEquals(Multisport.fingerprint(it), Multisport.fingerprint(it.copy()))
            assertTrue(Multisport.stale(it, it).isEmpty())
            // Aucune longueur de tour du monde à l'antiméridien.
            assertTrue("cas $k", r.segments.all { s -> (s.lengthM ?: 0.0) < 200_000 })
            // Déplacer une transition ne périme que ses voisins.
            if (it.transitions.isNotEmpty()) {
                val i = rnd.nextInt(it.transitions.size)
                val moved = Multisport.moveTransition(it, it.transitions[i].id, GeoPoint(0.5, 0.5))
                assertTrue("cas $k", Multisport.stale(it, moved).all { id -> id == it.segments[i].id || id == it.segments[i + 1].id })
            }
            // GPX : disciplines et transitions conservées, aucune paire de points inventée.
            val w = MultisportGpx.write(it)
            val written = it.segments.filter { s -> s.geometry.sumOf { g -> g.size } >= 2 }
            if (written.isEmpty() || written.any { s -> s.geometry.sumOf { g -> g.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } } < 1.0 }) return@repeat
            val back = try { MultisportGpx.read(w.bytes, 0) } catch (e: IllegalArgumentException) { fail("cas $k : ${e.message}"); return@repeat }
            assertEquals("cas $k", it.segments.map { s -> s.discipline }, back.itinerary.segments.map { s -> s.discipline })
            assertEquals("cas $k", it.transitions.size, back.itinerary.transitions.size)
            it.transitions.zip(back.itinerary.transitions).forEach { (a, b) ->
                if (a.location == null) assertNull("cas $k", b.location)
                else assertTrue("cas $k", RouteMath.distance(a.location, b.location!!) < 0.05)
            }
            back.itinerary.segments.zip(it.segments).forEach { (got, src) ->
                if (src.geometry.sumOf { g -> g.size } < 2) assertTrue("cas $k", got.geometry.isEmpty())
            }
            val pairs = it.segments.flatMap { s -> s.geometry.flatMap { g -> g.zipWithNext() } }.map { (a, b) -> key(a) to key(b) }.toSet()
            back.itinerary.segments.forEach { s -> s.geometry.forEach { g -> g.zipWithNext().forEach { (a, b) -> assertTrue("cas $k : paire inventée $a -> $b (${RouteMath.distance(a, b)} m) dans ${s.discipline}", (key(a) to key(b)) in pairs) } } }
        }
    }
    // Même arrondi que l'écrivain GPX (7 décimales) : un arrondi différent fabriquait de faux contre-exemples.
    private fun key(p: GeoPoint) = "%.7f,%.7f".format(java.util.Locale.ROOT, p.lat, p.lon)

    private val dir = File(javaClass.getResource("/routing")!!.toURI())
    private val rec = dir.listFiles()!!.filter { it.name.endsWith(".json") }.associate { File(it.path + ".url").readText().trim() to it.readText() }
    private val lake = GeoPoint(44.61673, 6.813112); private val guil = GeoPoint(44.660355, 6.651146); private val mtd = GeoPoint(44.6676, 6.6265)

    @Test fun `planificateur - suites d'editions aleatoires, appels minimaux, jamais de geometrie d'une autre demande`() {
        val rnd = Random(7)
        val bikeOptions = listOf(SegmentRequest(lake, guil), SegmentRequest(lake, GeoPoint(44.70, 6.70)))
        val runOptions = listOf(SegmentRequest(guil, guil, listOf(mtd)), SegmentRequest(guil, guil, listOf(mtd), RunMode.TRAIL), SegmentRequest(guil, mtd))
        val base0 = Multisport.replaceGeometry(Multisport.template(Multisport.Format.SWIM_BIKE_RUN), "s1", listOf(listOf(lake, GeoPoint(44.6172, 6.8136))), GeometryOrigin.MANUAL, "m")
        var prev: MultisportPlanner.Plan? = null; var prevReq: Map<String, SegmentRequest>? = null
        repeat(60) {
            val req = mapOf("s2" to bikeOptions[rnd.nextInt(2)], "s3" to runOptions[rnd.nextInt(3)])
            val start: Itinerary = prev?.itinerary ?: base0
            val p = MultisportPlanner.plan(start, req, ContractRouter(ReplayTransport(rec)), prev)
            val changed = req.count { (id, r) -> prevReq?.get(id) != r || prev!!.results.single { x -> x.segmentId == id }.state !in setOf(MultisportPlanner.State.ROUTED, MultisportPlanner.State.REUSED) }
            assertEquals(changed, p.serviceCalls)
            p.itinerary.segments.forEach { s -> req[s.id]?.let { r -> if (s.origin == GeometryOrigin.ROUTED) {
                assertTrue(RouteMath.distance(s.geometry.first().first(), r.from) < 50 && RouteMath.distance(s.geometry.last().last(), r.to) < 50) } } }
            assertTrue(MultisportPlanner.publishable(p, p.itinerary, req))
            prev = p; prevReq = req
        }
    }

    @Test fun `editions concurrentes - seul le dernier resultat est publiable`() {
        val base = Multisport.replaceGeometry(Multisport.template(Multisport.Format.SWIM_BIKE_RUN), "s1", listOf(listOf(lake, GeoPoint(44.6172, 6.8136))), GeometryOrigin.MANUAL, "m")
        val variants = listOf(RunMode.EASY, RunMode.TRAIL).map { m -> mapOf("s2" to SegmentRequest(lake, guil), "s3" to SegmentRequest(guil, guil, listOf(mtd), m)) }
        val pool = Executors.newFixedThreadPool(4)
        val futures = (0 until 20).map { i -> pool.submit<MultisportPlanner.Plan> { MultisportPlanner.plan(base, variants[i % 2], ContractRouter(ReplayTransport(rec))) } }
        val plans = futures.map { f -> f.get(60, TimeUnit.SECONDS) }
        pool.shutdown()
        val latest = variants[19 % 2]
        plans.forEachIndexed { i, p -> assertEquals(i % 2 == 19 % 2, MultisportPlanner.publishable(p, base, latest)) }
    }

    @Test fun `volume - velo 5 x 210 km, swimrun 64 manches, memoire, limites GPX`() {
        val bt = File(generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }, "engine-core/src/test/resources/brouter-public-long-loop.json").readText()
        val bike = BicycleRoutes.parse(bt, RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0)
        val rt = Runtime.getRuntime(); System.gc(); val m0 = rt.totalMemory() - rt.freeMemory()
        val t0 = System.nanoTime()
        val long = Itinerary("l", "cinq jours de vélo", (1..5).map { i -> Segment("s$i", Discipline.BIKE, listOf(bike.points), GeometryOrigin.IMPORTED) }, List(4) { Transition("t${it + 1}", bike.points.last()) })
        val r = Multisport.analyse(long); val w = MultisportGpx.write(long)
        val ms = (System.nanoTime() - t0) / 1e6; val m1 = rt.totalMemory() - rt.freeMemory()
        println("PERF JVM 5×210 km (${long.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } }} points) : analyse+export ${"%.0f".format(ms)} ms, GPX ${w.bytes.size / 1024} Ko, tas +${(m1 - m0) / 1024 / 1024} Mo")
        assertEquals(5 * bike.points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }, r.knownLengthM, 5.0)
        // Limite réelle du produit : GpxImport refuse > 4 Mo ; le fichier multi-jours peut dépasser → refus explicite, pas de troncature.
        if (w.bytes.size > GpxImport.MAX_BYTES || long.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } } > 20_000) {
            try { MultisportGpx.read(w.bytes, 0); fail("fichier > 4 Mo accepté") } catch (e: IllegalArgumentException) { println("LIMITE GPX : ${e.message}") }
        } else assertEquals(5, MultisportGpx.read(w.bytes, 0).itinerary.segments.size)
        val t1 = System.nanoTime()
        val sr = Multisport.swimrun(64); var cur = GeoPoint(59.3, 18.4)
        val filled = sr.copy(segments = sr.segments.map { s -> val g = List(300) { i -> GeoPoint(cur.lat + i * 0.00003, cur.lon + i * 0.00003) }; cur = g.last(); s.copy(geometry = listOf(g), origin = GeometryOrigin.MANUAL) })
        val rr = Multisport.analyse(filled); val w64 = MultisportGpx.write(filled)
        println("PERF JVM swimrun 64 manches × 300 points : ${(System.nanoTime() - t1) / 1_000_000} ms")
        assertEquals(63, rr.transitions.size)
        // Limite produit : 50 traces par GPX → l'export le dit, la relecture refuse (pas de troncature silencieuse).
        assertTrue(w64.noticesFr.any { it.contains("50 segments") })
        try { MultisportGpx.read(w64.bytes, 0); fail() } catch (e: IllegalArgumentException) { println("LIMITE GPX : ${e.message}") }
        assertEquals(40, MultisportGpx.read(MultisportGpx.write(filled.copy(segments = filled.segments.take(40), transitions = filled.transitions.take(39))).bytes, 0).itinerary.segments.size)
    }

    @Test fun `contre-exemples - GPX multisport hostile ou contradictoire`() {
        val head = "<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"x\" xmlns=\"http://www.topografix.com/GPX/1/1\">"
        val trk = "<trk><type>running</type><trkseg><trkpt lat=\"45\" lon=\"6\"/><trkpt lat=\"45.01\" lon=\"6\"/></trkseg></trk>"
        val trk2 = "<trk><type>cycling</type><trkseg><trkpt lat=\"45.02\" lon=\"6\"/><trkpt lat=\"45.03\" lon=\"6\"/></trkseg></trk>"
        // Transition hors séquence, doublon de T1, coordonnées invalides, type inconnu : rien deviné.
        // Coordonnée invalide : tout le fichier est refusé par GpxImport (garde-fou produit), rien n'est « réparé ».
        try { MultisportGpx.read((head + "<wpt lat=\"95\" lon=\"6\"><name>T1</name><type>transition</type></wpt>" + trk + "</gpx>").toByteArray(), 0); fail() } catch (_: IllegalArgumentException) {}
        val bad = head + "<wpt lat=\"45.005\" lon=\"6\"><name>T1</name><type>transition</type></wpt><wpt lat=\"45.006\" lon=\"6\"><name>T1</name><type>transition</type></wpt><wpt lat=\"45.015\" lon=\"6\"><name>T9</name><type>transition</type></wpt>" + trk + trk2.replace("cycling", "kitesurf") + "</gpx>"
        val r = MultisportGpx.read(bad.toByteArray(), 0)
        assertEquals(listOf(Discipline.RUN, Discipline.CUSTOM), r.itinerary.segments.map { it.discipline })
        assertEquals("kitesurf", r.itinerary.segments[1].customLabel)
        r.noticesFr.forEach { println("AVIS $it") }
        println("T1 lu : ${r.itinerary.transitions.single().location}")
        assertEquals(1, r.itinerary.transitions.size)
        assertEquals("T1 en double : aucune position choisie au hasard", null, r.itinerary.transitions.single().location)
        assertTrue(r.noticesFr.any { it.contains("en double") })
        // Données contradictoires : distance annoncée 42 km pour 1 km mesuré → signalé, pas corrigé.
        val c = Multisport.analyse(Itinerary("c", "c", listOf(Segment("s1", Discipline.RUN, listOf(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.009, 6.0))), GeometryOrigin.IMPORTED, declaredDistanceM = 42_195.0)), emptyList()))
        assertTrue(c.findings.any { it.kind == Multisport.Kind.DECLARED_DISTANCE_DIFFERS })
        // DTD : refus (garde-fou GpxImport conservé).
        try { MultisportGpx.read("<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY x \"y\">]><gpx version=\"1.1\">&x;</gpx>".toByteArray(), 0); fail() } catch (_: IllegalArgumentException) {}
        assertFalse(Multisport.analyse(r.itinerary).complete)
    }
}
