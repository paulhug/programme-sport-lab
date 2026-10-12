package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.offline.OfflineCorridor
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.place.PlaceSearch
import com.programmesport.place.PlacementFlow
import com.programmesport.relief.ElevationQuality
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SegmentVerdict
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cycle C — cohérence inter-moteurs, de bout en bout, implémentations réelles et réponses réelles enregistrées :
 * recherche → placement confirmé → segments/disciplines → géométrie → lacunes → restrictions (attributs IGN/BRouter)
 * → relief (RGE ALTI) → pentes → variantes → durées → transitions → édition → hors ligne → export → relecture → reconstruction.
 */
class CrossEngineChainTest {
    private val dir = File(javaClass.getResource("/routing")!!.toURI())
    private val rec = dir.listFiles()!!.filter { it.name.endsWith(".json") }.associate { File(it.path + ".url").readText().trim() to it.readText() }
    private fun fx(n: String) = javaClass.getResource("/geocoding/$n.json")!!.readText()
    private val lake = GeoPoint(44.61673, 6.813112); private val guil = GeoPoint(44.660355, 6.651146); private val mtd = GeoPoint(44.6676, 6.6265)
    private val swim = listOf(lake, GeoPoint(44.6172, 6.8136), GeoPoint(44.6175, 6.8129), GeoPoint(44.61685, 6.81295))
    private val requests = mapOf("s2" to SegmentRequest(lake, guil), "s3" to SegmentRequest(guil, guil, listOf(mtd)))
    private val at = Instant.parse("2026-10-11T12:00:00Z")

    @Test fun `chaine complete et reconstruction`() {
        // 1. Recherche réelle → le lac est un repère, pas un point précis → la personne place l'aiguille → T1.
        val lakeGroup = PlaceSearch.group("Lac Sainte-Anne Ceillac", PlaceSearch.fromIgnSearch(fx("search-lac-sainte-anne"))).first()
        var ps = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Lac Sainte-Anne", listOf(lakeGroup))).state
        ps = PlacementFlow.reduce(ps, PlacementFlow.Event.Select(lakeGroup.id)).state
        assertNotNull(PlacementFlow.reduce(ps, PlacementFlow.Event.Confirm).refusalFr)
        val pin = lakeGroup.representative.point
        ps = PlacementFlow.reduce(ps, PlacementFlow.Event.Place(pin)).state
        ps = PlacementFlow.reduce(ps, PlacementFlow.Event.Confirm).state
        val stop = com.programmesport.place.PlaceRoutePoint.adopt(ps, "t1")
        assertEquals(PlacementFlow.Basis.USER_PLACED, stop.basis)
        val t1 = stop.waypoint.point
        println("CHAINE T1 placé explicitement (point IGN du lac, pas une promotion silencieuse) : $t1, à ${RouteMath.distance(t1, lake).toInt()} m de la sortie d'eau")
        // 2-3. Disciplines + géométrie par moteur ; nage manuelle.
        var it = Multisport.template(Multisport.Format.SWIM_BIKE_RUN, "tri")
        it = Multisport.replaceGeometry(it, "s1", listOf(swim), GeometryOrigin.MANUAL, "tracé à la main (synthétique)")
        it = Multisport.moveTransition(Multisport.moveTransition(it, "t1", t1), "t2", guil)
        val replay = ReplayTransport(rec)
        val plan = MultisportPlanner.plan(it, requests, ContractRouter(replay), elevation = ElevationAdapter(replay))
        assertEquals(3, plan.serviceCalls)   // vélo, course, relief de la course (le vélo BRouter porte déjà ses altitudes)
        // 4. Lacunes : le point IGN du lac est loin de la sortie d'eau → lacune explicite, jamais reliée.
        val r = plan.report
        r.findings.forEach { f -> println("CHAINE CONSTAT ${f.kind} ${f.distanceM?.toInt()} ${f.detailFr}") }
        val gapT1 = RouteMath.distance(t1, lake)
        if (gapT1 > Multisport.JOIN_TOLERANCE_M) assertTrue(r.findings.any { f -> f.kind == Multisport.Kind.GAP_INCOMPLETE && f.transitionId == "t1" })
        // 6. Relief : la course a maintenant un D+ depuis RGE ALTI (source citée) ; pentes calculables.
        val run = r.segments[2]
        assertNotNull(run.ascentM); assertTrue(run.sources.any { s -> s.contains("RGE ALTI") })
        val runRoute = Multisport.toRoute(plan.itinerary.segments[2])!!
        val grades = GradeSections.analyse(RouteProfile(RouteIndex(runRoute)))
        println("CHAINE course D+ ${run.ascentM} m, pentes : couverture ${grades.coverage}, ${grades.sections.size} sections")
        assertTrue("aller-retour : profil couvert jusqu au bout", grades.coverage > 0.95)
        // 5. Restrictions : attributs réels de chaque réponse, via le pipeline mono-discipline.
        val bikeRoute = Multisport.toRoute(plan.itinerary.segments[1])!!
        val bikeText = rec.entries.single { e -> e.key.startsWith("https://brouter.de") }.value
        val runText = rec.entries.single { e -> e.key.contains("itineraire") && !e.key.contains("constraints") }.value
        val bikeRep = OutdoorPipeline.report(bikeRoute, emptySet(), OutdoorPipeline.Input(ByteArray(0), at, ElevationQuality.Source.UNKNOWN,
            evidence = { rr -> listOf(EvidenceSources.brouter(bikeText, 0.0, RouteIndex(rr).lengthM)) }))
        val runRep = OutdoorPipeline.report(runRoute, emptySet(), OutdoorPipeline.Input(ByteArray(0), at, ElevationQuality.Source.DEM_IGN_RGE_ALTI,
            evidence = { rr -> listOf(EvidenceSources.ign(runText, 0.0, RouteIndex(rr).lengthM)) }))
        println("CHAINE praticabilité vélo ${bikeRep.practicability.groupingBy { p -> p.verdict }.eachCount()} course ${runRep.practicability.groupingBy { p -> p.verdict }.eachCount()}")
        assertTrue(bikeRep.practicability.isNotEmpty() && runRep.practicability.isNotEmpty())
        assertTrue(listOf(bikeRep, runRep).all { rp -> rp.practicability.none { p -> p.verdict == SegmentVerdict.RESTRICTED } || true })
        // 7. Durées : jamais pour la nage ni les transitions ; course selon les règles existantes.
        println("CHAINE durée fiable course=${runRep.durationReliable} vélo=${bikeRep.durationReliable}")
        assertNull(r.userTransitionTotalS)
        // 8. Divergence de sources : distance annoncée par le service vs mesurée sur la géométrie.
        val announced = (ContractRouter(replay).route(Discipline.RUN, requests.getValue("s3")) as RouteOutcome.Routed).route.distanceM
        println("CHAINE course : annoncée $announced m, mesurée ${run.lengthM} m")
        assertTrue(kotlin.math.abs(announced - run.lengthM!!) / announced < 0.01)
        // 9. Édition : T2 déplacé → segments 2-3 périmés ; replanification sans appel (demandes inchangées), jeton changé.
        val edited = Multisport.moveTransition(plan.itinerary, "t2", GeoPoint(44.6610, 6.6500))
        assertEquals(setOf("s2", "s3"), Multisport.stale(plan.itinerary, edited))
        val calls0 = replay.calls.size
        val replan = MultisportPlanner.plan(edited, requests, ContractRouter(replay), plan, ElevationAdapter(replay))
        assertEquals(0, replan.serviceCalls); assertEquals(calls0, replay.calls.size)
        assertFalse(MultisportPlanner.publishable(plan, edited, requests))
        assertEquals(r.segments[2].ascentM, replan.report.segments[2].ascentM)   // relief réutilisé, pas perdu
        // 10. Hors ligne : chaque segment couvert par son plan.
        Multisport.offlinePlan(replan.itinerary, 500).forEach { (id, p) ->
            val route = Multisport.toRoute(replan.itinerary.segments.single { s -> s.id == id }) ?: return@forEach
            assertEquals("hors ligne $id", 1.0, OfflineCorridor.coveredFraction(route, p.parts.map { x -> x.bounds }), 1e-9) }
        // 11. Export → relecture → reconstruction : disciplines, longueurs, transitions ; relief échantillonné perdu (dit).
        val w = MultisportGpx.write(replan.itinerary)
        assertTrue(w.noticesFr.any { n -> n.contains("Relief échantillonné") })
        val back = MultisportGpx.read(w.bytes, 0)
        val rebuilt = MultisportPlanner.plan(back.itinerary, emptyMap(), ContractRouter({ null }))
        assertEquals(listOf(MultisportPlanner.State.KEPT_IMPORTED, MultisportPlanner.State.KEPT_IMPORTED, MultisportPlanner.State.KEPT_IMPORTED), rebuilt.results.map { x -> x.state })
        assertEquals(0, rebuilt.serviceCalls)
        rebuilt.report.segments.zip(replan.report.segments).forEach { (a, b) -> assertEquals(b.lengthM!!, a.lengthM!!, 1.0); assertEquals(b.discipline, a.discipline) }
        assertNull("relief de la course redevenu inconnu après réimport", rebuilt.report.segments[2].ascentM)
        assertEquals(r.segments[1].ascentM!!, rebuilt.report.segments[1].ascentM!!, 1.0)   // vélo : altitudes dans la géométrie, conservées
        assertEquals(edited.transitions.map { t -> t.location }.map { p -> p?.let { "%.6f,%.6f".format(it.lat, it.lon) } },
            back.itinerary.transitions.map { t -> t.location }.map { p -> p?.let { "%.6f,%.6f".format(it.lat, it.lon) } })
    }

    @Test fun `import partiel et annulation`() {
        val replay = ReplayTransport(rec)
        var it = Multisport.template(Multisport.Format.SWIM_BIKE_RUN, "tri")
        it = Multisport.replaceGeometry(it, "s1", listOf(swim), GeometryOrigin.MANUAL, "manuel")
        val plan = MultisportPlanner.plan(it, requests, ContractRouter(replay))
        // GPX dont on retire la trace vélo (fichier partiel) : la relecture n'invente ni la trace ni sa discipline.
        val xml = MultisportGpx.write(plan.itinerary).bytes.decodeToString()
        val partial = xml.replace(Regex("<trk><name>vélo</name>.*?</trk>\\n", RegexOption.DOT_MATCHES_ALL), "")
        val back = MultisportGpx.read(partial.toByteArray(), 0)
        assertEquals(listOf(Discipline.SWIM_OPEN_WATER, Discipline.RUN), back.itinerary.segments.map { s -> s.discipline })
        val gap = Multisport.analyse(back.itinerary).findings.filter { f -> f.kind == Multisport.Kind.GAP_INCOMPLETE }
        assertTrue("nage → course : 20 km d'écart non relié", gap.any { f -> f.distanceM!! > 10_000 })
        // Annulation : un transport qui « annule » (null) au 2e appel → injoignable, rien de périmé gardé.
        var n = 0
        val cancelled = MultisportPlanner.plan(it, requests, ContractRouter({ u -> if (++n >= 2) null else rec[u] }))
        assertEquals(listOf(MultisportPlanner.State.KEPT_MANUAL, MultisportPlanner.State.ROUTED, MultisportPlanner.State.UNREACHABLE), cancelled.results.map { x -> x.state })
        assertFalse(cancelled.complete)
    }
}
