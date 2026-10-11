package com.programmesport.offline

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.TravelMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Scénario B : boucle vélo réelle 210 km (BRouter, ODbL), édition d'un tronçon → seuls les paquets nécessaires sont ajoutés. */
class OfflineCorridorUpdateTest {
    private val route = BicycleRoutes.parse(File("../engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
        RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 0)

    @Test fun `edition locale - paquets conserves, obsoletes et ajoutes, couverture totale verifiee independamment`() {
        val m = 500
        val plan = OfflineCorridor.plan(route, m); val boxes = plan.parts.map { it.bounds }
        val n = route.points.size; val a = n / 3; val b = a + n / 20
        fun shifted(dLat: Double) = route.copy(points = route.points.mapIndexed { i, p -> if (i in a..b) p.copy(lat = p.lat + dLat) else p })
        // Détour de ~5 km : reste dans les emprises existantes (≈ 20 km de côté) → rien à télécharger, vérifié indépendamment.
        val small = OfflineCorridor.update(shifted(0.045), boxes, m)
        assertTrue(small.added.parts.isEmpty()); assertEquals(1.0, OfflineCorridor.coveredFraction(shifted(0.045), boxes), 0.0)
        // Détour de ~22 km vers le nord : sort des emprises.
        val edited = shifted(0.2)
        val u = OfflineCorridor.update(edited, boxes, m)
        println("CORRIDOR ${boxes.size} paquets initiaux ; après édition : ${u.keep.size} gardés, ${u.obsolete.size} inutiles, ${u.added.parts.size} ajoutés, ${u.uncoveredPoints} points non couverts")
        assertTrue(u.added.parts.isNotEmpty() && u.added.parts.size < boxes.size)
        assertEquals(1.0, OfflineCorridor.coveredFraction(edited, u.keep + u.added.parts.map { it.bounds }), 0.0)
        // Oracle indépendant (sans marge) : chaque arête doit tenir dans UNE emprise.
        fun edgesOk(bx: List<com.programmesport.MapBounds>) = edited.points.zipWithNext().count { (p, q) -> bx.none { b ->
            listOf(p, q).all { x -> x.lat in b.south..b.north && x.lon in b.west..b.east } } }
        assertEquals(0, edgesOk(u.keep + u.added.parts.map { it.bounds }))
        // Contre-épreuve : l'ancien jeu laisse des arêtes à cheval/hors emprise (les points isolés, eux, peuvent sembler couverts).
        println("CORRIDOR arêtes non couvertes par l'ancien jeu : ${edgesOk(boxes)}")
        assertTrue(edgesOk(boxes) > 0)
        // Sans édition : rien à ajouter, rien d'inutile.
        val same = OfflineCorridor.update(route, boxes, m)
        assertTrue(same.added.parts.isEmpty() && same.obsolete.isEmpty() && same.uncoveredPoints == 0)
        // Tracé entièrement différent : tout l'ancien devient inutile.
        val elsewhere = route.copy(points = route.points.map { it.copy(lat = it.lat - 3.0) })
        assertEquals(boxes.size, OfflineCorridor.update(elsewhere, boxes, m).obsolete.size)
    }
}
