package com.programmesport.multisport

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.messages.OutdoorMessage
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.track.GpxReceivedTimes
import com.programmesport.track.GpxSalvage
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chaîne export → réimport des longs itinéraires.
 * La boucle BRouter est une géométrie de référence. Les grilles et la ligne droite sont des charges synthétiques,
 * nommées comme telles. L'horloge du test n'est pas une heure de passage.
 */
class LongGpxChainTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun reference() = BicycleRoutes.parse(
        File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
        RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200_000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
        0,
    )

    @Test fun `boucle de reference - relue, pas une activite, heures partielles, tronque, dtd refusee`() {
        val loop = reference()
        assertTrue(loop.distanceM > 200_000)
        assertTrue(loop.points.size in 1_001..19_999)
        val it = Itinerary(
            "ref", "Boucle BRouter publique",
            listOf(Segment("s1", Discipline.BIKE, loop.segments.ifEmpty { listOf(loop.points) }, GeometryOrigin.IMPORTED, source = "BRouter")),
            emptyList(),
        )
        val ex = (OutdoorFacade.exportLong(it) as OutdoorFacade.Outcome.Ok).value
        println("PERF référence ${loop.points.size} pts, ${loop.distanceM.toInt()} m, brut ${ex.raw.bytes.size} o, ${ex.elapsedMs} ms, relisible=${ex.rawReimportable}")
        assertTrue(ex.rawReimportable)
        assertNull(ex.lightened)
        assertFalse(ex.rejoinedFromLightened)
        val back = checkNotNull(ex.rejoined)
        val orig = it.segments[0].geometry.flatten()
        val got = back.segments.single().geometry.flatten()
        assertEquals(orig.size, got.size)
        assertTrue(orig.zip(got).maxOf { (a, b) -> RouteMath.distance(a, b) } < 0.05)
        val measured = orig.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        assertEquals(measured, Multisport.analyse(back).knownLengthM, 1.0)
        assertTrue(kotlin.math.abs(loop.distanceM - measured) < 1_000)
        assertEquals(GeometryOrigin.IMPORTED, back.segments.single().origin)

        val exported = RouteExport.export(loop, ExportOptions(exportedAtMillis = Instant.parse("2026-10-18T08:00:00Z").toEpochMilli()))
        assertTrue(exported.text.contains("non réalisé"))
        assertFalse(exported.text.substringAfter("<trk>").contains("<time>"))
        val imported = GpxImport.parse(exported.bytes, 0)
        assertTrue(imported.single().imported)
        assertNull(imported.single().durationEstimateSeconds)
        val none = GpxReceivedTimes.read(exported.bytes, imported, Instant.parse("2026-10-18T12:00:00Z"))
        assertTrue(GpxReceivedTimes.Flag.NONE_RECEIVED in none.flags)
        val timed = exported.text.replaceFirst("</trkpt>", "<time>2026-10-18T08:00:00Z</time></trkpt>")
        val timedRoutes = GpxImport.parse(timed.toByteArray(), 0)
        val partial = GpxReceivedTimes.read(timed.toByteArray(), timedRoutes, Instant.parse("2026-10-18T12:00:00Z"))
        assertTrue(GpxReceivedTimes.Flag.PARTIAL in partial.flags)
        assertNotNull(partial.forRoute(0, timedRoutes[0]))
        val moved = timedRoutes[0].let { route ->
            val legs = RouteMath.segments(route).mapIndexed { i, leg ->
                if (i != 0) leg else leg.mapIndexed { j, p -> if (j == 0) p.copy(lat = p.lat + 0.01) else p }
            }
            route.copy(points = legs.flatten(), segments = if (route.segments.isEmpty()) emptyList() else legs)
        }
        assertNull(partial.forRoute(0, moved))

        val ends = Regex("</trkpt>").findAll(exported.text).map { it.range.last }.toList()
        assertTrue(ends.size > 40)
        val broken = exported.text.substring(0, ends[ends.size / 5] + 1) + "<trkpt lat=\"48.860000\" lon=\""
        val salvaged = GpxSalvage.salvage(broken.toByteArray(), 0) as GpxSalvage.Outcome.Salvaged
        assertTrue(salvaged.loss.pointsKept >= 2 && salvaged.loss.pointsKept < ends.size)
        assertEquals(loop.points.first().lat, salvaged.routes.single().points.first().lat, 1e-4)
        val hostile = GpxSalvage.salvage(
            "<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY x \"y\">]><gpx version=\"1.1\">&x;</gpx>".toByteArray(), 0,
        )
        assertTrue(hostile is GpxSalvage.Outcome.Unrecoverable)
    }

    @Test fun `meme boucle repetee - au-dela de 20 000 points, decoupage sans perte`() {
        val loop = reference()
        val copies = (GpxFormatAdapt.MAX_POINTS / loop.points.size) + 1
        val segs = List(copies) { i ->
            Segment("s${i + 1}", Discipline.BIKE, loop.segments.ifEmpty { listOf(loop.points) }, GeometryOrigin.IMPORTED, source = "BRouter, répétition de charge")
        }
        val it = Itinerary(
            "rep", "Même boucle de référence répétée, pas des sorties mesurées",
            segs, List(copies - 1) { i -> Transition("t${i + 1}", loop.points.last()) },
        )
        assertTrue(segs.sumOf { s -> s.geometry.sumOf { g -> g.size } } > GpxFormatAdapt.MAX_POINTS)
        val ex = GpxFormatAdapt.exchange(it)
        println("PERF répétition x$copies : ${ex.pointCount} pts, brut ${ex.raw.bytes.size} o, relisible=${ex.rawReimportable}, parties ${ex.losslessParts?.size}, ${ex.elapsedMs} ms, max partie ${ex.losslessParts?.maxOf { it.bytes.size }} o")
        assertFalse(ex.rawReimportable)
        assertNull(ex.lightened)
        assertFalse(ex.rejoinedFromLightened)
        val parts = checkNotNull(ex.losslessParts)
        assertTrue(parts.size >= 2)
        parts.forEach { p ->
            assertTrue(p.bytes.size <= GpxImport.MAX_BYTES)
            assertTrue(GpxImport.parse(p.bytes, 0).size <= GpxFormatAdapt.MAX_TRACKS)
        }
        val back = checkNotNull(ex.rejoined)
        assertEquals(copies, back.segments.size)
        assertEquals(ex.pointCount, back.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } })
        assertEquals(copies - 1, back.transitions.size)
        back.transitions.forEach { t -> assertTrue(RouteMath.distance(t.location!!, loop.points.last()) < 0.05) }
    }

    @Test fun `64 segments - plafond du modele, trou conserve, lot etranger refuse`() {
        val n = 64
        val segs = List(n) { i ->
            val lat = 59.0 + i * 0.002
            val empty = i == 10
            Segment(
                "s${i + 1}", if (i % 2 == 0) Discipline.RUN else Discipline.SWIM_OPEN_WATER,
                if (empty) emptyList() else listOf(listOf(GeoPoint(lat, 18.0), GeoPoint(lat + 0.0001, 18.0))),
                if (empty) GeometryOrigin.NONE else GeometryOrigin.MANUAL,
                source = "synthétique de charge, pas un parcours réel",
            )
        }
        val trs = List(n - 1) { i -> Transition("t${i + 1}", GeoPoint(59.0 + i * 0.002, 18.05)) }
        val ex = GpxFormatAdapt.exchange(Itinerary("syn", "Charge 64 segments", segs, trs))
        println("PERF 64 segments : ${ex.losslessParts?.size} parties, ${ex.elapsedMs} ms, brut ${ex.raw.bytes.size} o, traces écrites ${ex.writtenTrackCount}")
        assertFalse(ex.rawReimportable)
        assertNull(ex.lightened)
        val back = checkNotNull(ex.rejoined)
        assertEquals(n, back.segments.size)
        assertTrue(back.segments[10].geometry.isEmpty())
        assertEquals(n - 1, back.transitions.size)
        back.transitions.forEachIndexed { i, t -> assertTrue(RouteMath.distance(checkNotNull(t.location), checkNotNull(trs[i].location)) < 0.05) }
        val parts = checkNotNull(ex.losslessParts)
        assertTrue(parts.size >= 2)
        assertNull(GpxFormatAdapt.readParts(listOf(parts[0].bytes), 0).itinerary)
        assertNull(GpxFormatAdapt.readParts(listOf(parts[0].bytes, parts[0].bytes), 0).itinerary)
        val other = GpxFormatAdapt.writeParts(Itinerary("z", "z", segs.take(60), trs.take(59)))
        val mixed = GpxFormatAdapt.readParts(listOf(parts[0].bytes, other.last().bytes), 0)
        assertNull(mixed.itinerary)
        assertTrue(OutdoorMessage.GPX_PARTS_FOREIGN in mixed.codes || OutdoorMessage.GPX_PARTS_INCOMPLETE in mixed.codes)
        val refused = runCatching {
            Itinerary(
                "x", "x",
                List(65) { i -> Segment("s$i", Discipline.RUN, emptyList(), GeometryOrigin.NONE) },
                List(64) { i -> Transition("t$i") },
            )
        }
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("64"))
    }

    @Test fun `trou reel - transition connue gardee, inconnue vide, relief retire, marqueur incoherent ignore`() {
        val loop = reference()
        val head = loop.points.take(80)
        val mid = loop.points.size / 2
        val tail = loop.points.subList(mid, mid + 80).map { it.copy(elevation = null) }
        val it = Itinerary(
            "hole", "Boucle réelle, nage sans tracé, altitudes retirées sur la portion du milieu",
            listOf(
                Segment("s1", Discipline.BIKE, listOf(head), GeometryOrigin.IMPORTED, source = "BRouter"),
                Segment("s2", Discipline.SWIM_OPEN_WATER, emptyList(), GeometryOrigin.NONE),
                Segment("s3", Discipline.RUN, listOf(tail), GeometryOrigin.IMPORTED, source = "BRouter, altitudes retirées pour le cas"),
            ),
            listOf(Transition("t1", head.last()), Transition("t2")),
        )
        val ex = GpxFormatAdapt.exchange(it)
        val back = checkNotNull(ex.rejoined)
        assertEquals(listOf(Discipline.BIKE, Discipline.SWIM_OPEN_WATER, Discipline.RUN), back.segments.map { it.discipline })
        assertTrue(back.segments[1].geometry.isEmpty())
        assertEquals(GeometryOrigin.NONE, back.segments[1].origin)
        assertTrue(RouteMath.distance(checkNotNull(back.transitions[0].location), head.last()) < 0.05)
        assertNull(back.transitions[1].location)
        assertTrue(back.segments[2].geometry.flatten().all { it.elevation == null })
        val tracks = Regex("<trk>.*?</trk>", RegexOption.DOT_MATCHES_ALL).findAll(ex.raw.bytes.decodeToString()).map { it.value }.toList()
        assertEquals(2, tracks.size)
        assertFalse(tracks[1].contains("<ele>"))
        val gap = Multisport.analyse(back).findings.filter { it.kind == Multisport.Kind.GAP_INCOMPLETE }
        assertEquals(1, gap.size)
        assertTrue(gap.single().distanceM!! > 1_000)
        assertTrue(back.segments[0].geometry.flatten().zipWithNext().all { (a, b) -> RouteMath.distance(a, b) < 2_000 })
        assertTrue(back.segments[2].geometry.flatten().zipWithNext().all { (a, b) -> RouteMath.distance(a, b) < 2_000 })
        assertTrue(OutdoorMessage.GPX_OMITTED_RESTORED in ex.codes)
        val bad = MultisportGpx.read(
            ex.raw.bytes.decodeToString().replace("programme-sport-sans-trace=1:swimming", "programme-sport-sans-trace=9:swimming").toByteArray(),
            0,
        )
        assertEquals(2, bad.itinerary.segments.size)
        assertTrue(OutdoorMessage.GPX_OMITTED_MARKER_BAD in bad.codes)
    }

    @Test fun `charge synthetique - proposition allegee mesuree, original intact`() {
        val n = 25_000
        val pts = List(n) { i -> GeoPoint(44.0 + i * 0.00002, 5.0 + i * 0.00002, 400 + 80 * Math.sin(i / 500.0)) }
        val it = Itinerary(
            "dense", "Charge synthétique, pas un parcours réel",
            listOf(Segment("s1", Discipline.BIKE, listOf(pts), GeometryOrigin.MANUAL, source = "synthétique")),
            emptyList(),
        )
        val ex = GpxFormatAdapt.exchange(it)
        val light = checkNotNull(ex.lightened)
        println("PERF synthétique $n : ${light.pointsBefore}->${light.pointsAfter}, écart ${light.maxDeviationM} m, vertical ${light.maxVerticalDeviationM} m, ${ex.elapsedMs} ms")
        assertEquals(n, it.segments[0].geometry[0].size)
        assertFalse(ex.rawReimportable)
        assertNull(ex.losslessParts)
        assertTrue(light.withinLimit && light.pointsAfter <= GpxFormatAdapt.MAX_POINTS && light.pointsAfter < n)
        assertTrue(light.maxDeviationM < 15)
        assertTrue(ex.rejoinedFromLightened)
        val got = checkNotNull(ex.rejoined).segments.single().geometry.flatten()
        assertEquals(pts.first().lat, got.first().lat, 1e-6)
        assertEquals(pts.last().lat, got.last().lat, 1e-6)
        assertTrue(got.size <= GpxFormatAdapt.MAX_POINTS)
    }

    @Test fun `ligne synthetique 50 000 points - mesure lineaire`() {
        val n = 50_000
        val pts = List(n) { i ->
            val t = i.toDouble() / (n - 1)
            GeoPoint(44.0, 6.0 + 0.4 * t, 1000.0 + 50.0 * t)
        }
        val it = Itinerary(
            "line", "Ligne synthétique de charge, pas un parcours réel",
            listOf(Segment("s1", Discipline.BIKE, listOf(pts), GeometryOrigin.MANUAL, source = "synthétique")),
            emptyList(),
        )
        val t0 = System.nanoTime()
        val sim = GpxFormatAdapt.simplify(it)
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("PERF ligne $n : ${sim.pointsBefore}->${sim.pointsAfter}, écart ${sim.maxDeviationM} m, $ms ms")
        assertTrue(sim.withinLimit)
        assertTrue(sim.pointsAfter < 100)
        assertTrue("régression de coût sur cette JVM : $ms ms", ms < 8_000)
        assertEquals(n, it.segments[0].geometry[0].size)
    }
}
