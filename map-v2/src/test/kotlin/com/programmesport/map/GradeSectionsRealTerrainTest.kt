package com.programmesport.map

import com.programmesport.RouteMath
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Relief RÉEL : altitudes IGN RGE ALTI (Licence Ouverte 2.0, voir resources/rge-alti/README.md) aux
 * sommets réels des tronçons 1–2 du trek run52 (Ceillac → Lac Miroir → Lac Sainte-Anne).
 * Les valeurs vérifiées ci-dessous sont des propriétés du fichier, pas une affirmation de terrain.
 */
class GradeSectionsRealTerrainTest {
    private val bytes = javaClass.getResource("/rge-alti/run52-legs-1-2-2026-10-11.json")!!.readBytes()
    private val z = Json.parseToJsonElement(bytes.decodeToString()).jsonObject["legs"]!!.jsonObject
    private val legs = PublicTrek.legs.mapIndexed { i, leg ->
        val e = z[i.toString()]?.jsonArray?.map { it.jsonPrimitive.double }
        if (e == null) leg else leg.zip(e).map { (p, h) -> p.copy(elevation = h) }
    }
    private val route = PublicTrek.route.copy(segments = legs, points = legs.flatten())
    private val profile = RouteProfile(RouteIndex(route))

    @Test
    fun `fixture intacte et alignee sur la geometrie`() {
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals("5a1758e2001f9da29281f1aef88f490dd2c181c6db8e4849a4ebc164aad166d3", sha)
        assertEquals(PublicTrek.legs[1].size, z["1"]!!.jsonArray.size)
        assertEquals(PublicTrek.legs[2].size, z["2"]!!.jsonArray.size)
        // Les deux tronçons se raccordent au même sommet : même altitude des deux côtés (même modèle, même point).
        assertEquals(legs[1].last().elevation!!, legs[2].first().elevation!!, 1.0)
    }

    @Test
    fun `relief reel - pentes situees sur les seuls troncons mesures`() {
        val res = GradeSections.analyse(profile)
        val idx = profile.index
        println("RGE-ALTI sections=" + res.sections.map { "${it.leg}:${it.startM.toInt()}-${it.endM.toInt()} ${"%.1f".format(it.steepestWindowPercent)}%" } +
            " maxUp=${res.maxUphillPercent} maxDown=${res.maxDownhillPercent} coverage=${"%.3f".format(res.coverage)}")
        // Seuls les tronçons 1 et 2 ont un relief : les autres sont déclarés inconnus, pas plats.
        assertEquals(setOf(0, 3, 4), res.gaps.filter { it.reason == GradeSections.GapReason.LEG_WITHOUT_RELIEF }.map { it.leg }.toSet())
        assertTrue(res.partial)
        val measured = idx.legs[1].lengthM + idx.legs[2].lengthM
        assertTrue("analysé ${res.analysedM} / $measured", res.analysedM > measured * 0.95 && res.analysedM <= measured + 1e-6)
        assertTrue(res.sections.isNotEmpty())
        res.sections.forEach { s ->
            assertTrue(s.leg in 1..2)
            assertTrue(s.startM >= idx.legs[s.leg].startM - 1e-6 && s.endM <= idx.legs[s.leg].endM + 1e-6)
        }
        // Les sections raides ne couvrent pas tout : la rampe ne « contamine » pas les tronçons.
        assertTrue(res.sections.sumOf { it.lengthM } < measured)
        // Montée globale Ceillac → Lac Miroir cohérente avec le fichier (hystérésis 3 m de RouteMath).
        val climb = RouteMath.ascent(legs[1])!!
        assertTrue("D+ $climb", climb >= legs[1].last().elevation!! - legs[1].first().elevation!!)
    }

    @Test
    fun `ancien calcul engine-core comparé sur le meme relief`() {
        val legacy = com.programmesport.RouteProfile.slopes(legs[1])
        val res = GradeSections.analyse(profile)
        println("RGE-ALTI legacy pairs=${legacy.pairs}/${legs[1].size - 1} up=${legacy.uphillPercent} covered=${legacy.coveredM.toInt()} m ; fenêtre maxUp=${res.maxUphillPercent}")
        // Constat : l'ancien calcul ignore les paires < 20 m et n'en mesure qu'une partie ; la fenêtre couvre tout le tronçon.
        assertTrue(legacy.pairs < legs[1].size - 1)
        assertTrue(legacy.coveredM < profile.index.legs[1].lengthM)
        val leg1 = res.sections.filter { it.leg == 1 }.sumOf { it.lengthM }
        assertTrue(leg1 > 0)
    }
}
