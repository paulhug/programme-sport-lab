package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cas synthétiques déterministes : aucune donnée de terrain réelle n'est simulée ni revendiquée. */
class GradeSectionsTest {
    private fun route(vararg legs: List<GeoPoint>) =
        RunningRoute("g", "g", legs[0][0], legs.flatMap { it }, 0.0, null, null, mode = RunMode.EASY, computedAt = 0, segments = legs.toList(), imported = true)

    /** Ligne vers l'est, un point tous les `stepM` mètres, altitude donnée par `z(distance)`. */
    private fun line(lat: Double, lon: Double, n: Int, stepM: Double, z: (Double) -> Double?): List<GeoPoint> {
        val dLon = stepM / (111_195.0 * Math.cos(Math.toRadians(lat)))
        return (0 until n).map { i -> GeoPoint(lat, GeoWrap.normalizeLon(lon + i * dLon), z(i * stepM)) }
    }

    private fun analyse(r: RunningRoute, o: GradeSections.Options = GradeSections.Options()) = GradeSections.analyse(RouteProfile(RouteIndex(r)), o)

    @Test
    fun `trace dense a 5 m - l ancien calcul ne voit rien, la fenetre localise la rampe`() {
        // 5 km plats, rampe de 100 m à 20 % entre 2 000 et 2 100 m, puis plat.
        val z = { d: Double -> 1000.0 + 20.0 * ((d - 2000).coerceIn(0.0, 100.0) / 100.0) }
        val pts = line(44.66, 6.65, 1001, 5.0, z)
        // Défaut caractérisé d'engine-core : aucune paire ≥ 20 m, donc aucune pente.
        val legacy = com.programmesport.RouteProfile.slopes(pts)
        assertEquals(0, legacy.pairs); assertNull(legacy.uphillPercent)

        val res = analyse(route(pts))
        assertEquals(1, res.sections.size)
        val s = res.sections.single()
        assertEquals(GradeSections.Direction.UP, s.direction)
        assertTrue("début ${s.startM}", s.startM >= 1900.0 - 5 && s.startM <= 2000.0 + 5)
        assertTrue("fin ${s.endM}", s.endM <= 2200.0 + 5)
        assertTrue("longueur ${s.lengthM}", s.lengthM <= 200.0 + 10)
        assertEquals(20.0, s.steepestWindowPercent, 1.0)
        assertEquals(1.0, res.coverage, 1e-3)
        assertTrue(!res.partial)
    }

    @Test
    fun `bruit d altitude de 1 m ne cree pas de pente raide`() {
        val pts = line(45.0, 6.0, 2001, 5.0) { d -> 1500.0 + if ((d / 5).toInt() % 2 == 0) 1.0 else -1.0 }
        val res = analyse(route(pts))
        assertTrue(res.sections.isEmpty())
        assertTrue((res.maxUphillPercent ?: 0.0) < 3.0)
    }

    @Test
    fun `descente distincte de la montee, jamais fusionnees`() {
        val z = { d: Double -> when { d < 1000 -> 1000.0; d < 1300 -> 1000.0 + (d - 1000) * 0.25; d < 1600 -> 1075.0 - (d - 1300) * 0.25; else -> 1000.0 } }
        val res = analyse(route(line(44.7, 6.8, 601, 5.0, z)))
        assertEquals(listOf(GradeSections.Direction.UP, GradeSections.Direction.DOWN), res.sections.map { it.direction })
        assertTrue(res.sections[0].endM <= res.sections[1].startM + 100.0 + 1e-6)
        assertEquals(-25.0, res.maxDownhillPercent!!, 1.0)
    }

    @Test
    fun `troncon sans relief - inconnu, aucune pente recollee entre troncons`() {
        val a = line(44.66, 6.65, 201, 5.0) { 1000.0 }
        // Second tronçon décalé de 300 m vers le nord, SANS altitude ; troisième à 1 300 m : une liaison
        // fictive a→c donnerait une pente de ~100 %.
        val b = line(44.6627, 6.65, 201, 5.0) { null }
        val c = line(44.6654, 6.65, 201, 5.0) { 1300.0 }
        val res = analyse(route(a, b, c))
        assertTrue(res.sections.isEmpty())
        assertEquals(1, res.gaps.count { it.reason == GradeSections.GapReason.LEG_WITHOUT_RELIEF && it.leg == 1 })
        assertTrue(res.partial)
        assertTrue(res.coverage in 0.6..0.7)
    }

    @Test
    fun `trou d echantillonnage - declare, pas interpole`() {
        val pts = line(44.0, 7.0, 400, 5.0) { d -> if (d in 600.0..1200.0) null else 900.0 + d * 0.3 }
            .filter { it.elevation != null }
        // Le tronçon garde la géométrie complète ; seuls les échantillons manquent.
        val geometry = line(44.0, 7.0, 400, 5.0) { null }
        val r = route(geometry).copy(elevationSegments = listOf(pts))
        val res = analyse(r)
        val gap = res.gaps.single { it.reason == GradeSections.GapReason.SAMPLE_GAP }
        assertEquals(595.0, gap.startM, 6.0); assertEquals(1205.0, gap.endM, 6.0)
        res.sections.forEach { s -> assertTrue("$s chevauche le trou", s.endM <= gap.startM + 1e-6 || s.startM >= gap.endM - 1e-6) }
        assertEquals(2, res.sections.size)
    }

    @Test
    fun `antimeridien et greenwich - distances continues`() {
        listOf(179.99 to 1000.0, -0.002 to 0.0).forEach { (lon, base) ->
            val pts = line(-17.0, lon, 401, 5.0) { d -> base + d * 0.2 }
            val res = analyse(route(pts))
            assertEquals("lon $lon", 1, res.sections.size)
            assertEquals(20.0, res.sections.single().meanPercent, 0.5)
            assertEquals(2000.0, res.sections.single().lengthM, 10.0)
        }
    }

    @Test
    fun `trek public reel sans altitude - zero pente inventee`() {
        val res = GradeSections.analyse(RouteProfile(RouteIndex(PublicTrek.route)))
        assertTrue(res.sections.isEmpty())
        assertEquals(0.0, res.analysedM, 0.0)
        assertEquals(5, res.gaps.count { it.reason == GradeSections.GapReason.LEG_WITHOUT_RELIEF })
        assertNull(res.maxUphillPercent)
    }

    @Test
    fun `banc - 20 000 points, 200 km de velo`() {
        val pts = line(45.5, 4.8, 20_000, 10.0) { d -> 200.0 + 400.0 * Math.sin(d / 7_000.0) }
        val t0 = System.nanoTime()
        val profile = RouteProfile(RouteIndex(route(pts)))
        val t1 = System.nanoTime()
        val res = GradeSections.analyse(profile)
        val t2 = System.nanoTime()
        println("BENCH GradeSections 20000 pts/200 km : profil ${(t1 - t0) / 1_000_000} ms, analyse ${(t2 - t1) / 1_000_000} ms, sections ${res.sections.size}")
        assertEquals(1.0, res.coverage, 1e-3)
        // Pente max théorique : 400/7000 = 5,7 % → aucune section à 15 %.
        assertTrue(res.sections.isEmpty())
        assertEquals(5.7, res.maxUphillPercent!!, 0.2)
        assertTrue((t2 - t1) / 1e6 < 2_000)
    }

    @Test
    fun `boucle fermee et profil sous-echantillonne - altitudes des points, distances exactes`() {
        // Carré fermé de 4 × 500 m, altitude sur chaque point ; profil grossier de 3 points (comme BicycleRoutes.sampled).
        val side = 101
        val east = line(45.0, 6.0, side, 5.0) { d -> 1000.0 + d * 0.01 }
        val north = (1 until side).map { i -> GeoPoint(45.0 + i * 5.0 / 111_195.0, east.last().lon, 1005.0) }
        val west = (1 until side).map { i -> GeoPoint(north.last().lat, east.last().lon - (east.last().lon - 6.0) * i / (side - 1), 1005.0) }
        val south = (1 until side).map { i -> GeoPoint(north.last().lat - (north.last().lat - 45.0) * i / (side - 1), 6.0, 1000.0) }
        val pts = east + north + west + south
        val r = route(pts).copy(elevationProfile = listOf(pts.first(), pts[200], pts.last()))
        val profile = RouteProfile(RouteIndex(r))
        assertEquals(pts.size, profile.legs.single().samples.size)
        assertEquals(RouteIndex(r).lengthM, profile.legs.single().samples.last().distanceM, 1e-6)
        val res = GradeSections.analyse(profile)
        assertTrue(res.gaps.toString(), res.gaps.isEmpty())
    }
}
