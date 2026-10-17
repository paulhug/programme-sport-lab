package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Limites de format GPX (50 traces, 20 000 points, relief séparé) : solutions candidates, relisibles par GpxImport. */
class GpxFormatAdaptTest {
    private fun line(lat0: Double, lon0: Double, n: Int, step: Double = 0.0001, ele: ((Int) -> Double)? = null) =
        List(n) { i -> GeoPoint(lat0 + i * step * 0.3, lon0 + i * step, ele?.invoke(i)) }
    private fun seg(id: String, d: Discipline, g: List<GeoPoint>) = Segment(id, d, listOf(g), GeometryOrigin.IMPORTED, source = "test")

    @Test fun `relief separe - repris sur l'aller ET le retour, inconnu loin du profil, jamais ecrase`() {
        val out = line(45.0, 6.0, 200); val back = out.reversed()
        val geom = out + back.drop(1)
        // Profil le long de TOUTE la géométrie (comme l'altimétrie IGN échantillonnée sur le tracé).
        val prof = geom.mapIndexed { i, p -> p.copy(elevation = 1000.0 + (if (i < 200) i else 398 - i)) }
        val s = Segment("s1", Discipline.RUN, listOf(geom), GeometryOrigin.IMPORTED, elevationProfile = prof, elevationSource = "IGN RGE ALTI")
        val f = GpxFormatAdapt.elevationFromProfile(s)
        val pts = f.segment.geometry.single()
        assertEquals(1000.0, pts.first().elevation!!, 0.0); assertEquals(1199.0, pts[199].elevation!!, 0.0)
        assertEquals("retour : même point, même altitude", 1000.0, pts.last().elevation!!, 0.0)
        assertEquals(geom.size, f.filled)
        // Avant : relief perdu à l'export. Après : relu par GpxImport.
        val it0 = Itinerary("x", "x", listOf(s), emptyList())
        assertNull(MultisportGpx.read(MultisportGpx.write(it0).bytes, 0).itinerary.segments.single().geometry.flatten().first().elevation)
        val re = MultisportGpx.read(MultisportGpx.write(it0.copy(segments = listOf(f.segment))).bytes, 0).itinerary.segments.single()
        assertEquals(RouteMath.ascent(pts)!!, RouteMath.ascent(re.geometry.flatten())!!, 0.5)
        // Profil couvrant l'aller seulement : le retour reste INCONNU (recherche vers l'avant), jamais projeté sur l'aller.
        val half = GpxFormatAdapt.elevationFromProfile(s.copy(elevationProfile = prof.take(200)))
        assertTrue("seuls les points à ≤ 30 m du demi-tour sont repris : ${half.left}", half.left in 190..199)
        // Point éloigné : inconnu.
        val far = s.copy(geometry = listOf(geom + GeoPoint(45.5, 6.5)))
        val ff = GpxFormatAdapt.elevationFromProfile(far)
        assertEquals(1, ff.left); assertNull(ff.segment.geometry.single().last().elevation); assertTrue(ff.noteFr!!.contains("inconnue"))
        // Altitude existante jamais remplacée.
        val own = s.copy(geometry = listOf(geom.map { it.copy(elevation = 5.0) }))
        assertTrue(GpxFormatAdapt.elevationFromProfile(own).segment.geometry.single().all { it.elevation == 5.0 })
    }

    @Test fun `plus de 20 000 points - allegement mesure, extremites conservees, ecart borne, relisible`() {
        val bike = line(44.0, 5.0, 26_000, 0.00005) { i -> 500 + 200 * Math.sin(i / 900.0) }
        val run = line(44.4, 5.4, 4_000, 0.00005) { 300.0 }
        val it0 = Itinerary("d", "Duathlon dense", listOf(seg("s1", Discipline.BIKE, bike), seg("s2", Discipline.RUN, run)), listOf(Transition("t1", run.first())))
        assertTrue(runCatching { GpxImport.parse(MultisportGpx.write(it0).bytes, 0) }.isFailure)    // témoin rouge : refus actuel
        val r = GpxFormatAdapt.simplify(it0)
        println("SIMPL ${r.pointsBefore} -> ${r.pointsAfter}, écart ${r.maxDeviationM} m, D+ ${r.ascentBefore} -> ${r.ascentAfter}")
        assertTrue(r.pointsAfter <= 20_000); assertTrue(r.maxDeviationM < 5.0)
        println("SIMPL écart vertical ${r.maxVerticalDeviationM} m"); assertTrue(r.maxVerticalDeviationM!! < 5.0)
        assertEquals(bike.first(), r.itinerary.segments[0].geometry[0].first()); assertEquals(bike.last(), r.itinerary.segments[0].geometry[0].last())
        assertEquals(r.ascentBefore["s1"]!!, r.ascentAfter["s1"]!!, r.ascentBefore["s1"]!! * 0.05)
        val back = MultisportGpx.read(MultisportGpx.write(r.itinerary).bytes, 0)
        assertEquals(listOf(Discipline.BIKE, Discipline.RUN), back.itinerary.segments.map { it.discipline })
        assertTrue(r.noteFr!!.contains("écart maximal"))
    }

    @Test fun `swimrun 64 manches - export en parties relisibles, transitions frontiere conservees, assemblage exact`() {
        val segs = List(64) { i -> seg("s${i + 1}", if (i % 2 == 0) Discipline.RUN else Discipline.SWIM_OPEN_WATER, line(58.0 + i * 0.01, 11.0, 30)) }
        val trs = List(63) { i -> Transition("t${i + 1}", segs[i + 1].geometry[0].first()) }
        val it0 = Itinerary("sr", "Swimrun 64", segs, trs)
        assertTrue(runCatching { GpxImport.parse(MultisportGpx.write(it0).bytes, 0) }.isFailure)
        val parts = GpxFormatAdapt.writeParts(it0)
        assertEquals(2, parts.size)
        parts.forEach { p -> assertTrue(GpxImport.parse(p.bytes, 0).size <= 50) }
        val back = GpxFormatAdapt.readParts(parts.map { it.bytes }.reversed(), 0)   // ordre des fichiers indifférent
        val b = back.itinerary!!
        assertEquals(it0.segments.map { it.discipline }, b.segments.map { it.discipline })
        assertEquals(63, b.transitions.size)
        b.transitions.zip(trs).forEach { (x, y) -> assertTrue(RouteMath.distance(x.location!!, y.location!!) < 0.05) }
        // Partie manquante ou en double : rien n'est assemblé.
        assertNull(GpxFormatAdapt.readParts(listOf(parts[0].bytes), 0).itinerary)
        assertNull(GpxFormatAdapt.readParts(listOf(parts[0].bytes, parts[0].bytes), 0).itinerary)
        assertNull(GpxFormatAdapt.readParts(listOf(parts[0].bytes, MultisportGpx.write(Itinerary("z", "z", segs.take(2), trs.take(1))).bytes), 0).itinerary)
    }

    @Test fun `segment unique trop dense - refus explicite de decoupage, alleger d'abord`() {
        val big = Itinerary("b", "b", listOf(seg("s1", Discipline.BIKE, line(44.0, 5.0, 21_000, 0.00005))), emptyList())
        assertTrue(runCatching { GpxFormatAdapt.writeParts(big) }.exceptionOrNull()!!.message!!.contains("simplify"))
        assertEquals(1, GpxFormatAdapt.writeParts(GpxFormatAdapt.simplify(big).itinerary).size)
    }
}

/** Revue contradictoire : parties de DEUX itinéraires de même forme ne doivent jamais être assemblées. */
class GpxPartsIdentityReviewTest {
    private fun itin(lat: Double, name: String): Itinerary {
        val segs = List(60) { i -> Segment("s${i + 1}", Discipline.RUN, listOf(List(5) { k -> GeoPoint(lat + i * 0.01 + k * 0.0001, 11.0) }), GeometryOrigin.IMPORTED) }
        return Itinerary(name, name, segs, List(59) { i -> Transition("t${i + 1}", segs[i + 1].geometry[0][0]) })
    }
    @Test fun `parties melangees de deux itineraires - refus`() {
        val a = GpxFormatAdapt.writeParts(itin(58.0, "A")); val b = GpxFormatAdapt.writeParts(itin(40.0, "B"))
        assertEquals(2, a.size); assertEquals(2, b.size)
        assertTrue(GpxFormatAdapt.readParts(listOf(a[0].bytes, a[1].bytes), 0).itinerary != null)
        val mixed = GpxFormatAdapt.readParts(listOf(a[0].bytes, b[1].bytes), 0)
        assertNull("assemblage de parties étrangères", mixed.itinerary)
    }
}
