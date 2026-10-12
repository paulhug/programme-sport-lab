package com.programmesport.track

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.track.TrackAlignment.Kind
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Itinéraires qui repassent au même endroit : circuit 3 tours, aller-retour, huit, détour, raccourci, ±180°, vélo 210 km réel. */
class TrackAlignmentTest {
    private fun route(pts: List<GeoPoint>) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0,
        segments = listOf(pts), travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED)
    private fun circle(lat: Double, lon: Double, rM: Double, n: Int = 120) = (0..n).map { k -> val a = 2 * Math.PI * k / n
        GeoPoint(lat + rM * sin(a) / 111_195.0, lon + rM * cos(a) / (111_195.0 * cos(Math.toRadians(lat)))) }
    /** Trace observée : l'itinéraire rééchantillonné tous les `stepM` avec bruit GPS ±noise m (graine fixe). */
    private fun observe(r: RunningRoute, stepM: Double = 10.0, noise: Double = 6.0, seed: Int = 1): List<GeoPoint> {
        val idx = RouteIndex(r); val rnd = Random(seed)
        return generateSequence(0.0) { it + stepM }.takeWhile { it <= idx.lengthM }.map { d -> val p = idx.pointAt(d)!!.point
            GeoPoint(p.lat + (rnd.nextDouble() * 2 - 1) * noise / 111_195.0, p.lon + (rnd.nextDouble() * 2 - 1) * noise / 80_000.0) }.toList()
    }
    private fun monotone(a: List<Double?>, back: Double = 40.0) = a.filterNotNull().zipWithNext().all { (x, y) -> y >= x - back }

    @Test fun `circuit 3 tours - le passage naif se trompe, l'alignement suit le tour`() {
        val lap = circle(44.65, 6.78, 400.0); val r = route(lap + lap.drop(1) + lap.drop(1)); val L = RouteIndex(r).lengthM / 3
        val obs = observe(r); val res = TrackAlignment.align(r, obs)
        // Défaut de l'usage naïf (RouteIndex.locate sans indice) : au 3e tour, rattaché au 1er.
        val third = obs.indices.filter { it > obs.size * 0.75 }
        val naiveWrong = third.count { (RouteIndex(r).locate(obs[it], 30.0)?.distanceM ?: 0.0) < 2 * L - 50 }
        assertTrue("naïf faux sur $naiveWrong/${third.size}", naiveWrong > third.size * 0.9)
        assertTrue(third.all { (res.alongM[it] ?: 0.0) > 2 * L - 50 })
        assertTrue(monotone(res.alongM)); assertTrue(res.coveredFraction > 0.97)
        assertTrue("départ sur 3 passages signalé", res.events.any { it.kind == Kind.AMBIGUOUS_START })
        assertTrue(res.events.none { it.kind == Kind.SKIPPED || it.kind == Kind.OFF_ROUTE })
    }

    @Test fun `aller-retour - le retour n'est jamais projete sur l'aller`() {
        val out = (0..200).map { GeoPoint(44.65 + it * 1e-4, 6.78) }; val r = route(out + out.reversed().drop(1)); val half = RouteIndex(r).lengthM / 2
        val obs = observe(r); val res = TrackAlignment.align(r, obs)
        assertTrue(obs.indices.filter { it > obs.size * 0.6 }.all { (res.alongM[it] ?: 0.0) > half })
        assertTrue(monotone(res.alongM)); assertTrue(res.coveredFraction > 0.97)
    }

    @Test fun `huit - le croisement central est rattache au bon passage`() {
        val a = circle(44.65, 6.78, 300.0); val b = circle(44.65, 6.78 + 600.0 / 79_000.0, 300.0).map { GeoPoint(it.lat, it.lon) }
        // Huit : boucle A puis boucle B tangentes au point (44.65, 6.78 + r).
        val r = route(a + b.drop(1)); val res = TrackAlignment.align(r, observe(r))
        assertTrue(monotone(res.alongM)); assertTrue(res.coveredFraction > 0.95)
    }

    @Test fun `detour hors itineraire puis retour - portion signalee, rien d'invente`() {
        val line = (0..300).map { GeoPoint(44.65 + it * 1e-4, 6.78) }; val r = route(line)
        val obs = observe(r).toMutableList()
        val k = obs.size / 2; val detour = (1..30).map { GeoPoint(obs[k].lat, obs[k].lon + it * 2e-4) } + (30 downTo 1).map { GeoPoint(obs[k].lat + 5e-5, obs[k].lon + it * 2e-4) }
        obs.addAll(k + 1, detour)
        val res = TrackAlignment.align(r, obs)
        val off = res.events.single { it.kind == Kind.OFF_ROUTE }
        assertTrue(off.toObs - off.fromObs + 1 in 50..60)
        assertTrue((off.fromObs..off.toObs).all { res.alongM[it] == null })
        assertTrue(res.events.none { it.kind == Kind.SKIPPED }); assertTrue(monotone(res.alongM))
    }

    @Test fun `raccourci - portion planifiee sautee signalee et couverture reduite`() {
        val lap = circle(44.65, 6.78, 500.0); val r = route(lap)
        val obs = observe(r).filterIndexed { i, _ -> true }.let { o -> o.take(o.size / 4) + o.drop(o.size * 3 / 4) }   // coupe la moitié du cercle
        val res = TrackAlignment.align(r, obs)
        assertTrue(res.events.any { it.kind == Kind.SKIPPED })
        assertTrue(res.coveredFraction in 0.4..0.6)
    }

    @Test fun `antimeridien - circuit traversant 180 degres`() {
        val lap = circle(-16.8, 179.999, 400.0).map { GeoPoint(it.lat, if (it.lon > 180) it.lon - 360 else it.lon) }
        val r = route(lap + lap.drop(1)); val res = TrackAlignment.align(r, observe(r, noise = 4.0))
        assertTrue(monotone(res.alongM)); assertTrue("${res.coveredFraction}", res.coveredFraction > 0.95)
        assertTrue(res.events.none { it.kind == Kind.OFF_ROUTE })
    }

    @Test fun `velo 210 km reel BRouter - trace observee bruitee alignee sans saut`() {
        val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").isFile }
        val r = BicycleRoutes.parse(File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0)
        val obs = observe(r, stepM = 25.0, noise = 8.0)
        val t = System.nanoTime(); val res = TrackAlignment.align(r, obs); val ms = (System.nanoTime() - t) / 1e6
        println("ALIGN 210 km : ${obs.size} points observés, ${"%.0f".format(ms)} ms (JVM), couverture ${"%.3f".format(res.coveredFraction)}, événements ${res.events.groupingBy { it.kind }.eachCount()}")
        assertTrue(res.coveredFraction > 0.97); assertTrue(monotone(res.alongM))
        assertTrue(res.events.none { it.kind == Kind.SKIPPED || it.kind == Kind.OFF_ROUTE })
        assertEquals(obs.size, res.alongM.size)
    }

    @Test fun `contre-epreuve - longue pause GPS au passage de tour, le tour suivant n'est pas saute`() {
        val lap = circle(44.65, 6.78, 400.0); val r = route(lap + lap.drop(1) + lap.drop(1)); val L = RouteIndex(r).lengthM / 3
        val obs = observe(r).toMutableList(); val k = obs.indexOfFirst { RouteIndex.haversine(it, lap[0]) < 8 && obs.indexOf(it) > 50 }
        val rnd = Random(9); obs.addAll(k, (1..300).map { GeoPoint(lap[0].lat + (rnd.nextDouble() - .5) * 1.5e-4, lap[0].lon + (rnd.nextDouble() - .5) * 2e-4) })
        val res = TrackAlignment.align(r, obs)
        assertTrue(monotone(res.alongM)); assertTrue(res.events.none { it.kind == Kind.SKIPPED })
        assertTrue(res.alongM.filterNotNull().max() > 3 * L - 60); assertTrue(res.coveredFraction > 0.95)
    }

    /** Proposition heures GPS (v3, dépend de l'adoption Work du sidecar) : réversible, null = v2 exact. */
    @Test fun `heures recues - coupure d'enregistrement distinguee d'un raccourci, sans heure = v2 inchange`() {
        val lap = circle(44.65, 6.78, 500.0); val r = route(lap)
        val full = observe(r); val obs = full.take(full.size / 4) + full.drop(full.size * 3 / 4)
        val t0 = java.time.Instant.parse("2026-10-11T08:00:00Z")
        val times = obs.indices.map { i -> t0.plusSeconds(if (i < full.size / 4) i * 3L else (i + full.size / 2) * 3L) }   // 3 s/point, trou d'enregistrement
        val v2 = TrackAlignment.align(r, obs); val v3null = TrackAlignment.align(r, obs, times = null)
        assertEquals(v2, v3null)
        assertTrue(v2.events.any { it.kind == Kind.SKIPPED })
        val v3 = TrackAlignment.align(r, obs, times = times)
        assertTrue(v3.events.any { it.kind == Kind.SIGNAL_GAP }); assertTrue(v3.events.none { it.kind == Kind.SKIPPED })
        assertEquals("portion non observée jamais comptée couverte", v2.coveredFraction, v3.coveredFraction, 1e-9)
        // Raccourci réel (heures continues) : reste SKIPPED.
        val cont = obs.indices.map { t0.plusSeconds(it * 3L) }
        assertTrue(TrackAlignment.align(r, obs, times = cont).events.any { it.kind == Kind.SKIPPED })
        // Heures inconnues (null) autour du saut : aucun avis inventé.
        assertTrue(TrackAlignment.align(r, obs, times = obs.map { null }).events.any { it.kind == Kind.SKIPPED })
        try { TrackAlignment.align(r, obs, times = times.drop(1)); org.junit.Assert.fail() } catch (_: IllegalArgumentException) {}
    }

    /** Détour plus long qu'un demi-tour : le retour reste sur le passage quitté. */
    @Test fun `retour apres long ecart sur un circuit - le tour suivant n'est pas invente`() {
        val lap = circle(44.65, 6.78, 400.0); val r = route(lap + lap.drop(1) + lap.drop(1)); val L = RouteIndex(r).lengthM / 3
        val obs = observe(r, noise = 0.0); val leave = 20; val here = obs[leave]
        val steps = 200
        val detour = (1..steps).map { GeoPoint(here.lat + it * 2e-4, here.lon + it * 2e-4) } +
            (steps - 1 downTo 1).map { GeoPoint(here.lat + it * 2e-4, here.lon + it * 2e-4) }
        val with = obs.take(leave + 1) + detour + obs.drop(leave + 1)
        val res = TrackAlignment.align(r, with)
        val rejoin = leave + detour.size + 1
        val along = res.alongM[rejoin]
        assertTrue("retour à ${along} m, tour ${L}", along != null && along < L - 50)
        val offCount = res.events.filter { it.kind == Kind.OFF_ROUTE }.sumOf { it.toObs - it.fromObs + 1 }
        assertTrue("hors itinéraire $offCount / ${detour.size}", offCount > detour.size / 2)
        assertTrue(res.events.any { it.kind == Kind.OFF_ROUTE })
        assertTrue(res.events.none { it.kind == Kind.SIGNAL_GAP })
        assertTrue(res.events.none { it.kind == Kind.SKIPPED && (it.toM ?: 0.0) - (it.fromM ?: 0.0) > L * 0.5 })
        assertTrue(monotone(res.alongM))
        assertTrue(res.alongM.filterNotNull().max() > 3 * L - 80)
        assertEquals(with.size, res.alongM.size)
        val holeCut = (L * 0.7 / 10.0).toInt()
        val hole = obs.take(leave + 1) + obs.drop(holeCut)
        val t0 = java.time.Instant.parse("2026-10-12T08:00:00Z")
        val continuous = hole.indices.map { t0.plusSeconds(it * 3L) }
        val gapped = hole.indices.map { i -> t0.plusSeconds(if (i <= leave) i * 3L else i * 3L + 600) }
        assertTrue(TrackAlignment.align(r, hole, times = continuous).events.any { it.kind == Kind.SKIPPED })
        assertTrue(TrackAlignment.align(r, hole, times = gapped).events.any { it.kind == Kind.SIGNAL_GAP })
        assertTrue(TrackAlignment.align(r, hole).events.none { it.kind == Kind.SIGNAL_GAP })
        val back = TrackAlignment.align(r, hole)
        assertTrue("raccord au premier passage", (back.alongM[leave + 1] ?: 9e9) < L)
    }

    @Test fun `aller-retour - long ecart ne bascule pas sur le retour`() {
        val out = (0..200).map { GeoPoint(44.65 + it * 1e-4, 6.78) }; val r = route(out + out.reversed().drop(1)); val half = RouteIndex(r).lengthM / 2
        val obs = observe(r, noise = 0.0); val leave = 30; val here = obs[leave]
        val steps = 160
        val detour = (1..steps).map { GeoPoint(here.lat, here.lon + it * 3e-4) } + (steps - 1 downTo 1).map { GeoPoint(here.lat, here.lon + it * 3e-4) }
        val with = obs.take(leave + 1) + detour + obs.drop(leave + 1)
        val res = TrackAlignment.align(r, with); val along = res.alongM[leave + detour.size + 1]
        assertTrue("retour à $along, moitié $half", along != null && along < half)
        assertTrue(res.alongM.filterNotNull().max() > half)
        assertTrue(monotone(res.alongM))
    }

    @Test fun `demi-tour sur une ligne - recul signale, pas de point invente`() {
        val line = (0..80).map { GeoPoint(44.65 + it * 1e-4, 6.78) }; val r = route(line)
        val obs = observe(r, noise = 0.0); val res = TrackAlignment.align(r, obs + obs.asReversed().drop(1))
        assertTrue(res.events.any { it.kind == Kind.BACKTRACK })
        assertTrue(res.alongM.last()!! < 80)
        assertEquals(obs.size * 2 - 1, res.alongM.size)
        assertTrue(res.alongM.none { it == null })
    }
}
