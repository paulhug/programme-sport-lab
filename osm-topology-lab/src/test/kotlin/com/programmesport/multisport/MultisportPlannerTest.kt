package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.multisport.MultisportPlanner.State
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cycle A — acceptation : « triathlon découverte » sur terrain d'essai Queyras avec les VRAIS adaptateurs de calcul
 * (URL et analyse du produit) rejouant 3 réponses réelles enregistrées le 11/10/2026 (BRouter ; IGN itinéraire piéton,
 * Licence Ouverte 2.0). La nage est un tracé manuel synthétique déclaré. Toute demande non enregistrée = injoignable.
 */
class MultisportPlannerTest {
    private val dir = File(javaClass.getResource("/routing")!!.toURI())
    private val recorded = dir.listFiles()!!.filter { it.name.endsWith(".json") }.associate { File(it.path + ".url").readText().trim() to it.readText() }
    private val lake = GeoPoint(44.61673, 6.813112); private val guil = GeoPoint(44.660355, 6.651146); private val mtd = GeoPoint(44.6676, 6.6265)
    private val swim = listOf(lake, GeoPoint(44.6172, 6.8136), GeoPoint(44.6175, 6.8129), GeoPoint(44.61685, 6.81295))
    private fun skeleton() = Multisport.template(Multisport.Format.SWIM_BIKE_RUN, "tri").let { x ->
        var y = Multisport.replaceGeometry(x, "s1", listOf(swim), GeometryOrigin.MANUAL, "tracé à la main (synthétique)")
        y = Multisport.moveTransition(y, "t1", GeoPoint(44.61690, 6.81300))   // aire de transition ≠ sortie d'eau ≠ départ vélo
        Multisport.moveTransition(y, "t2", guil) }
    private val requests = mapOf("s2" to SegmentRequest(lake, guil), "s3" to SegmentRequest(guil, guil, listOf(mtd)))

    @Test fun `chaine complete - geometrie par discipline, provenance, aucun raccord invente`() {
        val replay = ReplayTransport(recorded); val router = ContractRouter(replay)
        val p = MultisportPlanner.plan(skeleton(), requests, router)
        p.results.forEach { println("RESULT ${it.segmentId} ${it.state} ${it.messageFr}") }
        assertEquals(listOf(State.KEPT_MANUAL, State.ROUTED, State.ROUTED), p.results.map { it.state })
        assertEquals(2, p.serviceCalls); assertTrue("toutes les URL rejouées", replay.calls.all { it in recorded })
        assertEquals("BRouter (brouter.de)", p.results[1].provenance!!.provider)
        assertTrue(p.results[2].provenance!!.provider.startsWith("IGN"))
        val r = p.report
        r.segments.forEach { println("SEGMENT ${it.label} ${"%.0f".format(it.lengthM)} m D+ ${it.ascentM} origine ${it.origin}") }
        r.findings.forEach { println("CONSTAT ${it.kind} ${it.segmentId ?: ""} ${it.transitionId ?: ""} ${it.distanceM?.toInt()} — ${it.detailFr}") }
        assertEquals(20_784.0, r.segments[1].lengthM!!, 300.0)   // BRouter track-length 20 784 m
        assertEquals(8_434.3, r.segments[2].lengthM!!, 100.0)    // IGN distance 8 434 m
        // T1 : lieu de transition distinct de la sortie d'eau et du départ vélo, écarts mesurés et non reliés.
        val t1 = r.transitions[0]
        assertTrue(t1.gapBeforeM!! > 0 && t1.gapAfterM!! > 0)
        assertTrue(r.findings.any { it.kind == Multisport.Kind.NO_WATER_SAFETY_GUARANTEE })
        assertNull("aucune durée de transition inventée", r.userTransitionTotalS)
        // Export : aucune jonction ajoutée entre disciplines.
        val back = MultisportGpx.read(MultisportGpx.write(p.itinerary).bytes, 0)
        assertEquals(3, back.itinerary.segments.size)
        assertEquals(p.itinerary.segments.map { it.discipline }, back.itinerary.segments.map { it.discipline })
    }

    @Test fun `edition locale - seul le segment modifie rappelle le service, resultat tardif non publie`() {
        val router = ContractRouter(ReplayTransport(recorded))
        val p1 = MultisportPlanner.plan(skeleton(), requests, router)
        // Même demande : rien n'est recalculé.
        val p2 = MultisportPlanner.plan(p1.itinerary, requests, router, p1)
        assertEquals(0, p2.serviceCalls); assertEquals(listOf(State.KEPT_MANUAL, State.REUSED, State.REUSED), p2.results.map { it.state })
        assertEquals(Multisport.fingerprint(p1.itinerary), Multisport.fingerprint(p2.itinerary))
        // La course change de mode (trail). La nouvelle préférence n'a pas de réponse enregistrée :
        // injoignable, l'ancienne géométrie n'est pas réutilisée, rien n'est inventé.
        val req3 = requests + ("s3" to requests.getValue("s3").copy(mode = RunMode.TRAIL))
        val p3 = MultisportPlanner.plan(p2.itinerary, req3, router, p2)
        assertEquals(1, p3.serviceCalls); assertEquals(State.REUSED, p3.results[1].state); assertEquals(State.UNREACHABLE, p3.results[2].state)
        assertTrue(p3.itinerary.segments[2].geometry.isEmpty())
        // Un calcul lancé pour l'ancienne demande et arrivé après l'édition n'est pas publiable.
        assertFalse(MultisportPlanner.publishable(p2, p3.itinerary, req3))
        assertTrue(MultisportPlanner.publishable(p3, p3.itinerary, req3))
        // Déplacer T2 : jeton changé (transitions), segments adjacents périmés.
        val moved = Multisport.moveTransition(p3.itinerary, "t2", GeoPoint(44.6610, 6.6500))
        assertFalse(MultisportPlanner.publishable(p3, moved, req3))
        assertEquals(setOf("s2", "s3"), Multisport.stale(p3.itinerary, moved))
    }

    @Test fun `echecs - injoignable, nage sans trace, sans demande, trop de points, jamais d'ancienne geometrie gardee`() {
        val router = ContractRouter(ReplayTransport(recorded))
        val p1 = MultisportPlanner.plan(skeleton(), requests, router)
        // Le vélo est déplacé vers une arrivée jamais enregistrée → injoignable ; l'ancien tracé vélo n'est PAS gardé.
        val req = requests + ("s2" to SegmentRequest(lake, GeoPoint(44.70, 6.70)))
        val p2 = MultisportPlanner.plan(p1.itinerary, req, router, p1)
        assertEquals(State.UNREACHABLE, p2.results[1].state)
        assertTrue(p2.itinerary.segments[1].geometry.isEmpty()); assertFalse(p2.complete)
        assertTrue(p2.report.findings.any { it.kind == Multisport.Kind.GEOMETRY_MISSING && it.segmentId == "s2" })
        // Nage sans tracé : jamais routée, même si une demande est fournie.
        val noSwim = Multisport.template(Multisport.Format.SWIM_BIKE_RUN)
        val p3 = MultisportPlanner.plan(noSwim, mapOf("s1" to SegmentRequest(lake, lake)), router)
        assertEquals(listOf(State.WATER_TRACE_MISSING, State.NO_REQUEST, State.NO_REQUEST), p3.results.map { it.state })
        assertEquals(0, p3.serviceCalls)
        // Trop de passages : refus avant tout appel.
        val many = SegmentRequest(lake, guil, List(16) { i -> GeoPoint(44.62 + i * 0.002, 6.80 - i * 0.01) })
        assertEquals(State.FAILED, MultisportPlanner.plan(skeleton(), mapOf("s2" to many), router).results[1].state)
        // Réponse altérée (tronquée) : refusée par les garde-fous du produit.
        val broken = ContractRouter({ u -> recorded[u]?.take(5000) })
        assertEquals(State.FAILED, MultisportPlanner.plan(skeleton(), requests, broken).results[1].state)
        // Transport qui lève : injoignable, pas d'exception remontée.
        assertEquals(State.UNREACHABLE, MultisportPlanner.plan(skeleton(), requests, ContractRouter({ throw java.io.IOException("x") })).results[1].state)
    }

    @Test fun `variantes - comparaison factuelle, variantes identiques dites, sans recommandation`() {
        val v = MultisportPlanner.variants(skeleton(), "s3", requests.getValue("s3"), listOf("standard" to RunMode.EASY, "sentier préféré" to RunMode.TRAIL), ContractRouter(ReplayTransport(recorded)))
        assertTrue(v.variants[0].outcome is RouteOutcome.Routed)
        assertTrue("la nouvelle URL trail n'est pas dans l'enregistrement du 11/10", v.variants[1].outcome is RouteOutcome.Unreachable)
        assertNull(v.comparison)
        val easy = File(dir, "ign-guillestre-montdauphin-aller-retour.json").readText()
        val old = File(dir, "ign-guillestre-montdauphin-aller-retour-trail.json").readText()
        val easyGeom = Json.parseToJsonElement(easy).jsonObject["geometry"]
        val oldGeom = Json.parseToJsonElement(old).jsonObject["geometry"]
        assertEquals(easyGeom, oldGeom)
    }

    @Test fun `limites de service par discipline`() {
        val r = ContractRouter({ null })
        assertNull(r.limits(Discipline.SWIM_OPEN_WATER)); assertNull(r.limits(Discipline.PADDLE)); assertNull(r.limits(Discipline.CUSTOM))
        assertEquals(2..17, r.limits(Discipline.BIKE)!!.pointsPerRequest)
        assertTrue(r.limits(Discipline.RUN)!!.notesFr.any { it.contains("France") })
        assertTrue(r.route(Discipline.SWIM_OPEN_WATER, SegmentRequest(lake, lake)) is RouteOutcome.Unsupported)
        assertTrue(RouteMath.maxCalculatedDistanceM(com.programmesport.TravelMode.BIKE) > RouteMath.maxCalculatedDistanceM(com.programmesport.TravelMode.WALK))
    }
}
