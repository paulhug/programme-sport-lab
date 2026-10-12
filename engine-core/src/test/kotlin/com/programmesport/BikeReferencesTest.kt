package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * BikeReferences — références vélo fondées (lacune n°2 du HANDOFF) : la vitesse/puissance
 * d'une phase vélo n'est prescrite QUE depuis une sortie mesurée déclarée (durée + distance
 * datées), jamais inventée, jamais extrapolée d'un objectif. Watts uniquement si capteur
 * déclaré. Référence périmée ou invalide → durée seule avec raison dite.
 */
class BikeReferencesTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    @Test
    fun `sortie mesuree valide - vitesse calculee de la mesure, jamais d'autre source`() {
        val ride = BikeReferences.DeclaredRide(at = now - 5L * day, seconds = 3600, distanceM = 30_000.0)
        assertEquals(30.0, ride.speedKmh, 0.001)
        val (reference, reason) = BikeReferences.applicable(listOf(ride), now)
        assertNotNull(reference)
        assertNull(reason)
        assertEquals(30.0, reference!!.speedKmh, 0.001)
        assertNull("aucun capteur declar\u00e9 : pas de watts fabriqu\u00e9s", reference.watts)
        assertTrue(reference.basis.contains("30 km"))
    }

    @Test
    fun `sortie avec capteur - watts prescrits uniquement depuis la mesure declaree`() {
        val ride = BikeReferences.DeclaredRide(at = now - 2L * day, seconds = 5400, distanceM = 45_000.0, averageWatts = 150)
        val (reference, _) = BikeReferences.applicable(listOf(ride), now)
        assertNotNull(reference)
        assertEquals(150, reference!!.watts)
        assertEquals(30.0, reference.speedKmh, 0.001)
    }

    @Test
    fun `sortie perimee - reference ignoree avec raison, aucune vitesse fantome`() {
        val old = BikeReferences.DeclaredRide(at = now - 40L * day, seconds = 3600, distanceM = 30_000.0)
        val (reference, reason) = BikeReferences.applicable(listOf(old), now)
        assertNull(reference)
        assertNotNull("la raison est dite", reason)
        assertTrue(reason!!.contains("28"))
        // La m\u00e9trique reste absente : la phase v\u00e9lo restera en dur\u00e9e seule.
        val (metrics, reason2) = BikeReferences.metricsOrReason(listOf(old), now)
        assertNull(metrics)
        assertNotNull(reason2)
    }

    @Test
    fun `la plus recente valide est retenue - les anciennes ignorees`() {
        val older = BikeReferences.DeclaredRide(at = now - 20L * day, seconds = 3600, distanceM = 25_000.0)
        val newer = BikeReferences.DeclaredRide(at = now - 3L * day, seconds = 3600, distanceM = 30_000.0)
        val (reference, _) = BikeReferences.applicable(listOf(older, newer), now)
        assertEquals(30.0, reference!!.speedKmh, 0.001)
    }

    @Test
    fun `donnees invalides - duree ou distance nulle refusee a la construction`() {
        val failed = try {
            BikeReferences.DeclaredRide(at = now, seconds = 0, distanceM = 10_000.0)
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue("dur\u00e9e nulle : refus\u00e9e", failed)
        val failed2 = try {
            BikeReferences.DeclaredRide(at = now, seconds = 3600, distanceM = 0.0)
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue("distance nulle : refus\u00e9e", failed2)
        val failed3 = try {
            BikeReferences.DeclaredRide(at = now, seconds = 3600, distanceM = 10_000.0, averageWatts = 0)
            false
        } catch (e: IllegalArgumentException) { true }
        assertTrue("puissance nulle : refus\u00e9e", failed3)
    }

    @Test
    fun `vitesse implausible - hors bornes, reference ignoree avec raison`() {
        // 500 km en 1 h = 500 km/h : mesure invalide, pas prescrite.
        val absurd = BikeReferences.DeclaredRide(at = now - day, seconds = 3600, distanceM = 500_000.0)
        val (reference, reason) = BikeReferences.applicable(listOf(absurd), now)
        assertNull(reference)
        assertNotNull(reason)
    }

    @Test
    fun `dans le brick - phase velo prescrite a la vitesse mesuree, raison dite sinon`() {
        val pack = ContentPack.load()
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val goal = Goal("g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val input = Input(emptyList(), listOf(goal), emptyList(), equipment, Settings(easyPace = 390))

        // Avec une sortie mesur\u00e9e r\u00e9cente : la consigne porte la vitesse chiffr\u00e9e.
        val ride = BikeReferences.DeclaredRide(at = now - 3L * day, seconds = 5400, distanceM = 45_000.0)
        val withRef = BrickPrograms.build(pack, input, now, declaredRides = listOf(ride))
        val bikeStep = requireNotNull(withRef.plan) { "brick attendu, blockers=${withRef.blockers}" }.steps.first { it.exercise == "bike_easy" }
        assertTrue(
            "la consigne v\u00e9lo porte la vitesse mesur\u00e9e",
            bikeStep.instruction.contains("30 km/h"),
        )
        assertTrue(bikeStep.instruction.contains("45 km"))
        // La m\u00e9trique de la session porte la vitesse fond\u00e9e.
        val bikePhase = withRef.session!!.orderedPhases.first { it.discipline == "bike" }
        assertEquals(30.0, bikePhase.metrics.speedKmh!!, 0.001)

        // Sans r\u00e9f\u00e9rence : aucune vitesse invent\u00e9e, raison dite.
        val without = BrickPrograms.build(pack, input, now)
        val bikeStep2 = without.plan!!.steps.first { it.exercise == "bike_easy" }
        assertTrue(bikeStep2.instruction.contains("aucune vitesse"))
        val bikePhase2 = without.session!!.orderedPhases.first { it.discipline == "bike" }
        assertNull(bikePhase2.metrics.speedKmh)
        assertTrue(without.notes.any { it.contains("aucune vitesse n'est invent\u00e9e") } || without.plan.reasons.any { it.contains("aucune vitesse") })
    }
}
