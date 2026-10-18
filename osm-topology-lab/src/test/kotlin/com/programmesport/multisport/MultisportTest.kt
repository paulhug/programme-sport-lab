package com.programmesport.multisport

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.multisport.Multisport.Kind
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Multisport sur géométries réelles du corpus (run52 IGN + RGE ALTI, boucle BRouter 210 km) et tracés MANUELS
 * synthétiques déclarés comme tels pour la nage (aucune donnée de plan d'eau inventée comme « réelle »).
 */
class MultisportTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
    private fun text(p: String) = File(root, p).readText()
    private fun coords(t: String) = Json.parseToJsonElement(t).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
    private val run52: List<List<GeoPoint>> by lazy {
        val z = Json.parseToJsonElement(text("map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json")).jsonObject["legs"]!!.jsonObject
        (1..2).map { i -> coords(text("connectors/src/test/resources/run52-public-trek/leg-$i.json")).zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
    }
    private val bike by lazy { BicycleRoutes.parse(text("engine-core/src/test/resources/brouter-public-long-loop.json"),
        RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0) }
    /** Tracé manuel synthétique : `n` points depuis `a` vers l'est-nord-est sur `m` mètres. */
    private fun manual(a: GeoPoint, m: Double, n: Int = 20, dLat: Double = 0.3) = List(n) { i -> val f = i * m / (n - 1) / 111_195.0
        GeoPoint(a.lat + f * dLat, a.lon + f * (1 - dLat) / Math.cos(Math.toRadians(a.lat))) }

    @Test fun `gabarits - tout inconnu, transitions T1 T2 sans duree inventee`() {
        val it = Multisport.template(Multisport.Format.IRONMAN)
        val r = Multisport.analyse(it)
        assertEquals(listOf("T1", "T2"), r.transitions.map { t -> t.label })
        assertEquals(listOf(3800.0, 180200.0, 42195.0), r.segments.map { s -> s.declaredDistanceM })
        assertEquals(3, r.findings.count { f -> f.kind == Kind.GEOMETRY_MISSING })
        assertEquals(2, r.findings.count { f -> f.kind == Kind.TRANSITION_LOCATION_UNKNOWN })
        assertFalse(r.complete); assertNull(r.userTransitionTotalS); assertEquals(0.0, r.knownLengthM, 0.0)
        assertTrue(r.transitions.all { t -> t.userDurationS == null })
        Multisport.Format.entries.forEach { f -> assertEquals(f.disciplines.size - 1, Multisport.template(f).transitions.size) }
        assertEquals(List(23) { "T${it + 1}" }, Multisport.analyse(Multisport.swimrun(24)).transitions.map { t -> t.label })
    }

    @Test fun `nage jamais calculee sur routes - refus et rappel de securite`() {
        val it = Multisport.template(Multisport.Format.TRIATHLON_SPRINT)
        try { Multisport.replaceGeometry(it, "s1", listOf(manual(GeoPoint(44.65, 6.78), 750.0)), GeometryOrigin.ROUTED, "BRouter"); fail() } catch (_: IllegalArgumentException) {}
        val forced = it.copy(segments = it.segments.mapIndexed { i, s -> if (i == 0) s.copy(geometry = listOf(manual(GeoPoint(44.65, 6.78), 750.0)), origin = GeometryOrigin.ROUTED) else s })
        val r = Multisport.analyse(forced)
        assertTrue(r.blocking && !r.complete)
        val ok = Multisport.analyse(Multisport.replaceGeometry(it, "s1", listOf(manual(GeoPoint(44.65, 6.78), 750.0)), GeometryOrigin.MANUAL, "tracé à la main"))
        assertFalse(ok.blocking)
        assertTrue(ok.findings.any { f -> f.kind == Kind.NO_WATER_SAFETY_GUARANTEE && f.segmentId == "s1" })
        assertNull("pas de dénivelé pour la nage", ok.segments[0].ascentM)
        assertTrue(ok.findings.none { f -> f.kind == Kind.RELIEF_UNKNOWN && f.segmentId == "s1" })
    }

    @Test fun `segments eloignes - lacune explicite, jamais de ligne droite, y compris a l'export`() {
        // Vélo réel (Paris, 210 km) puis course réelle (Ceillac) : 600 km d'écart.
        val it = Multisport.custom(listOf(Discipline.BIKE, Discipline.RUN)).let { x ->
            Multisport.replaceGeometry(Multisport.replaceGeometry(x, "s1", bike.segments.ifEmpty { listOf(bike.points) }, GeometryOrigin.ROUTED, "BRouter"), "s2", run52, GeometryOrigin.ROUTED, "IGN") }
        val r = Multisport.analyse(it)
        val gap = r.findings.single { f -> f.kind == Kind.GAP_INCOMPLETE }
        assertTrue(gap.distanceM!! > 500_000); assertFalse(r.complete)
        // run52 : 3,4 m entre tronçons IGN, sous la tolérance → pas de lacune interne inventée.
        assertTrue(r.findings.none { f -> f.kind == Kind.INTERNAL_GAP })
        assertEquals(bike.points.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } + run52.sumOf { l -> l.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }, r.knownLengthM, 1.0)
        val w = MultisportGpx.write(it)
        val back = GpxImport.parse(w.bytes, 0)
        assertEquals(2, back.size)
        // Aucun segment de l'export ne contient un pas de plus de 2 km (pas de jonction ajoutée).
        assertTrue(back.all { t -> t.segments.all { s -> s.zipWithNext().all { (a, b) -> RouteMath.distance(a, b) < 2000 } } })
        assertTrue(w.noticesFr.any { n -> n.contains("aucun raccord") })
    }

    @Test fun `boucle multisport reelle - relief par discipline, reutilisation des moteurs`() {
        // Course run52 aller, puis marche retour sur la même géométrie inversée : boucle fermée, transition au lac.
        val run = run52; val back = run52.reversed().map { l -> l.reversed() }
        var it = Multisport.custom(listOf(Discipline.RUN, Discipline.WALK), name = "Ceillac aller-retour")
        it = Multisport.replaceGeometry(it, "s1", run, GeometryOrigin.ROUTED, "IGN Géoplateforme")
        it = Multisport.replaceGeometry(it, "s2", back, GeometryOrigin.ROUTED, "IGN Géoplateforme")
        it = Multisport.moveTransition(it, "t1", run.last().last())
        val r = Multisport.analyse(it)
        assertTrue(r.complete); assertEquals(true, r.closedLoop)
        assertEquals(r.segments[0].ascentM!!, r.segments[1].descentM!!, 2.0)
        val rt = Multisport.toRoute(it.segments[0])!!
        assertEquals(TravelMode.RUN, rt.travel)
        assertTrue(GradeSections.analyse(RouteProfile(RouteIndex(rt))).coverage > 0.99)
        assertNull(Multisport.toRoute(Multisport.template(Multisport.Format.TRIATHLON_SPRINT).segments[0]))
        assertEquals(setOf("s1", "s2"), Multisport.offlinePlan(it, 500).keys)
    }

    @Test fun `transition deplacee et sports reordonnes - perimes seulement les segments concernes`() {
        val base = Multisport.custom(listOf(Discipline.RUN, Discipline.BIKE, Discipline.RUN)).let { x ->
            var y = x
            listOf("s1" to GeoPoint(44.60, 6.70), "s2" to GeoPoint(44.61, 6.72), "s3" to GeoPoint(44.70, 6.80)).forEach { (id, a) ->
                y = Multisport.replaceGeometry(y, id, listOf(manual(a, 1500.0)), GeometryOrigin.MANUAL, "tracé à la main") }
            y }
        val moved = Multisport.moveTransition(base, "t2", GeoPoint(44.65, 6.75))
        assertEquals(setOf("s2", "s3"), Multisport.stale(base, moved))
        assertTrue(Multisport.fingerprint(base) != Multisport.fingerprint(moved))
        val reordered = Multisport.reorder(base, listOf("s3", "s1", "s2"))
        assertEquals(setOf("s1", "s2", "s3"), Multisport.stale(base, reordered))
        assertEquals(listOf("T1", "T2"), Multisport.analyse(reordered).transitions.map { t -> t.label })
        assertEquals(emptySet<String>(), Multisport.stale(base, base))
        try { Multisport.reorder(base, listOf("s1", "s2")); fail() } catch (_: IllegalArgumentException) {}
    }

    @Test fun `segment vide au milieu - l ecart entre les traces recues reste dit, sans raccord`() {
        var it = Multisport.custom(listOf(Discipline.BIKE, Discipline.SWIM_OPEN_WATER, Discipline.RUN), name = "Paris Ceillac trou")
        it = Multisport.replaceGeometry(it, "s1", bike.segments.ifEmpty { listOf(bike.points) }, GeometryOrigin.IMPORTED, "BRouter")
        it = Multisport.replaceGeometry(it, "s3", run52, GeometryOrigin.IMPORTED, "IGN")
        val report = Multisport.analyse(it)
        assertEquals(GeometryOrigin.NONE, report.segments[1].origin)
        assertNull(report.segments[1].lengthM)
        assertTrue(report.findings.any { it.kind == Kind.GEOMETRY_MISSING && it.segmentId == "s2" })
        val gaps = report.findings.filter { it.kind == Kind.GAP_INCOMPLETE }
        assertEquals(1, gaps.size)
        assertTrue((gaps.single().distanceM ?: 0.0) > 500_000)
        assertFalse(report.complete)
        assertNull(report.userTransitionTotalS)
        assertEquals(report.segments[0].lengthM!! + report.segments[2].lengthM!!, report.knownLengthM, 1.0)
        val written = MultisportGpx.write(it)
        val back = GpxImport.parse(written.bytes, 0)
        assertEquals(2, back.size)
        assertTrue(back.all { track -> track.segments.all { leg -> leg.zipWithNext().all { (a, b) -> RouteMath.distance(a, b) < 2_000 } } })
    }

    @Test fun `GPX - disciplines, transitions, libelle libre et nom non latin conserves, GPX ordinaire sans type`() {
        val a = GeoPoint(-16.80, 179.97)   // Taveuni (Fidji), traversée de l'antiméridien par la nage
        val swim = listOf(GeoPoint(-16.80, 179.995), GeoPoint(-16.80, -179.995), GeoPoint(-16.801, -179.99))
        var it = Itinerary("x", "スイムラン Taveuni — 測試", listOf(
            Segment("s1", Discipline.RUN, listOf(manual(a, 2000.0)), GeometryOrigin.MANUAL),
            Segment("s2", Discipline.SWIM_OPEN_WATER, listOf(swim), GeometryOrigin.MANUAL),
            Segment("s3", Discipline.CUSTOM, listOf(manual(GeoPoint(-16.80, -179.99), 1000.0)), GeometryOrigin.IMPORTED, customLabel = "paddle debout"),
            Segment("s4", Discipline.BIKE, emptyList(), GeometryOrigin.NONE),
        ), listOf(Transition("t1", GeoPoint(-16.80, 179.99), userDurationS = 90), Transition("t2"), Transition("t3")))
        val r = Multisport.analyse(it)
        assertTrue(r.segments[1].lengthM!! < 2000)   // ±180° : quelques centaines de mètres, pas 40 000 km
        val w = MultisportGpx.write(it)
        assertEquals(listOf("s4"), w.omittedSegments); assertEquals(listOf("t2", "t3"), w.omittedTransitions)
        assertTrue(w.noticesFr.any { n -> n.contains("Durées de transition") })
        val read = MultisportGpx.read(w.bytes, 0)
        assertEquals("スイムラン Taveuni — 測試", read.itinerary.name)
        assertEquals(listOf(Discipline.RUN, Discipline.SWIM_OPEN_WATER, Discipline.CUSTOM, Discipline.BIKE), read.itinerary.segments.map { s -> s.discipline })
        assertTrue(read.itinerary.segments[3].geometry.isEmpty())
        assertEquals(GeometryOrigin.NONE, read.itinerary.segments[3].origin)
        assertEquals("paddle debout", read.itinerary.segments[2].customLabel)
        assertEquals(GeoPoint(-16.80, 179.99), read.itinerary.transitions[0].location)
        assertNull(read.itinerary.transitions[1].location)
        assertNull(read.itinerary.transitions[2].location)
        assertNull("durée jamais recréée", read.itinerary.transitions[0].userDurationS)
        assertEquals(listOf(true, true, true, true), read.disciplineFromFile)
        // route-export-v2 écrit déjà <type> d'après le mode : relu correctement (RUN).
        assertEquals(Discipline.RUN, MultisportGpx.read(com.programmesport.export.RouteExport.export(Multisport.toRoute(it.segments[0])!!).bytes, 0).itinerary.segments.single().discipline)
        // Un GPX ordinaire d'une autre application, sans <type> : rien deviné.
        val plain = ("<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"x\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>sortie</name><trkseg>" +
            "<trkpt lat=\"45.0\" lon=\"6.0\"/><trkpt lat=\"45.01\" lon=\"6.0\"/></trkseg></trk></gpx>").toByteArray()
        val pr = MultisportGpx.read(plain, 0)
        assertEquals(Discipline.CUSTOM, pr.itinerary.segments.single().discipline)
        assertEquals(listOf(false), pr.disciplineFromFile)
        assertTrue(pr.noticesFr.any { n -> n.contains("rien n'est deviné") })
    }

    @Test fun `trace partielle - lacune interne et relief partiel signales, distance connue seulement`() {
        val l1 = run52[0].take(100); val l2 = run52[0].drop(200).map { p -> p.copy(elevation = null) }
        val it = Itinerary("p", "partielle", listOf(Segment("s1", Discipline.RUN, listOf(l1, l2), GeometryOrigin.IMPORTED)), emptyList())
        val r = Multisport.analyse(it)
        assertTrue(r.findings.any { f -> f.kind == Kind.INTERNAL_GAP && f.distanceM!! > 50 })
        assertTrue(r.findings.any { f -> f.kind == Kind.RELIEF_UNKNOWN })
        assertNull(r.segments[0].ascentM); assertFalse(r.complete)
    }

    @Test fun `tres longue distance - Ironman avec velo reel 210 km et swimrun 24 manches`() {
        var it = Multisport.template(Multisport.Format.IRONMAN)
        it = Multisport.replaceGeometry(it, "s2", bike.segments.ifEmpty { listOf(bike.points) }, GeometryOrigin.ROUTED, "BRouter")
        val r = Multisport.analyse(it)
        assertTrue(r.findings.any { f -> f.kind == Kind.DECLARED_DISTANCE_DIFFERS && f.segmentId == "s2" })   // ~210 km vs 180,2 annoncés
        val t0 = System.nanoTime()
        var sr = Multisport.swimrun(24)
        var p = GeoPoint(59.30, 18.40)   // archipel de Stockholm (coordonnées indicatives ; tracés synthétiques)
        sr.segments.forEach { s -> val g = manual(p, if (s.discipline == Discipline.RUN) 3000.0 else 600.0, 200); sr = Multisport.replaceGeometry(sr, s.id, listOf(g), GeometryOrigin.MANUAL, "synthétique"); p = g.last() }
        sr.transitions.forEachIndexed { i, t -> sr = Multisport.moveTransition(sr, t.id, sr.segments[i].geometry.last().last()) }
        val rr = Multisport.analyse(sr)
        val gpx = MultisportGpx.write(sr); val back = MultisportGpx.read(gpx.bytes, 0)
        println("PERF swimrun 24 manches × 200 points : analyse+export+relecture ${(System.nanoTime() - t0) / 1_000_000} ms, ${gpx.bytes.size / 1024} Ko")
        assertTrue(rr.complete); assertEquals(12, rr.findings.count { f -> f.kind == Kind.NO_WATER_SAFETY_GUARANTEE })
        assertEquals(sr.segments.map { s -> s.discipline }, back.itinerary.segments.map { s -> s.discipline })
        sr.transitions.zip(back.itinerary.transitions).forEach { (a, b) -> assertTrue(RouteMath.distance(a.location!!, b.location!!) < 0.05) }   // 7 décimales ≈ 1 cm
    }
}
