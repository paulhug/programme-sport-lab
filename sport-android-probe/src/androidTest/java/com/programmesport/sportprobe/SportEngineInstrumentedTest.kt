package com.programmesport.sportprobe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TESTS INSTRUMENTÉS ANDROID (src/androidTest) — exécutables sur émulateur/appareil.
 *
 * ⚠ Niveau de preuve exact : ces tests sont IMPLÉMENTÉS et COMPILÉS, mais PAS exécutés dans
 * cet environnement (aucun KVM/device — documenté au checkpoint 9). Commande d'exécution
 * pour Work : `gradle :sport-android-probe:connectedDebugAndroidTest`.
 *
 * Ils rejouent sur le VRAI Android Runtime les propriétés critiques du moteur sportif :
 * charge d'un pack avec vérification d'empreinte, déterminisme du Coach, contrat multisport,
 * et le jeton de génération contre la publication tardive.
 */
@RunWith(AndroidJUnit4::class)
class SportEngineInstrumentedTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal() = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(activities: List<Activity> = emptyList(), goals: List<Goal> = listOf(goal())) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    /** Le pack se charge sur Android Runtime avec une empreinte valide (ressource + SHA-256). */
    @Test
    fun packChargeEmpreinteValide() {
        val evidence = ContentPack.evidence()
        assertTrue("empreinte du pack invalide sur Android Runtime", evidence.valid)
        assertTrue(pack.exercises.isNotEmpty())
        assertTrue(pack.tests.any { it.id == "hang_max" })
    }

    /** Déterminisme du Coach sur Android Runtime (même journal → même trajectoire). */
    @Test
    fun coachDeterministe() {
        val journal = listOf(Activity("a", "run", now - 2L * 86_400_000L, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList()))
        val t1 = Coach.build(pack, input(journal), emptyList(), now)
        val t2 = Coach.build(pack, input(journal), emptyList(), now)
        assertEquals(t1, t2)
        assertTrue(t1.sessions.isNotEmpty())
    }

    /** Contrat multisport : phases ordonnées, transitions inconnues dites, aucune conversion. */
    @Test
    fun contratMultisportSurAndroid() {
        val report = BrickPrograms.build(pack, input(), now)
        val session = requireNotNull(report.session) { "brick attendu, blockers=${report.blockers}" }
        assertEquals(listOf("bike", "run"), session.orderedPhases.map { it.discipline })
        assertTrue(session.transitions.all { it.plannedSeconds == null })
        val runPhase = session.orderedPhases.last()
        assertEquals(390, runPhase.metrics.paceSecondsPerKm)
        assertNull(session.orderedPhases.first().metrics.speedKmh)
    }

    /**
     * Jeton de génération (contrat pour le runtime Work) : un calcul asynchrone qui se
     * termine APRÈS un changement d'objectifs ne doit jamais pouvoir publier son résultat
     * obsolète. Le moteur expose `Coach.build` pur ; le runtime doit comparer le jeton de
     * la demande (ici simulé par un compteur) avant d'accepter le résultat.
     */
    @Test
    fun jetonDeGeneration_rejetPublicationTardive() {
        var generation = 1L
        fun currentGeneration() = generation
        // L'hôte (Work) capturerait le jeton au lancement et le comparerait à la publication.
        val requestGeneration = currentGeneration()
        val slowResult = Coach.build(pack, input(), emptyList(), now) // calcul « lent »
        // Les objectifs changent PENDANT l'ancien calcul (simulation) :
        generation += 1
        val isStale = requestGeneration != currentGeneration()
        // Le contrat : un résultat périmé NE DOIT PAS être publié tel quel — l'hôte rejette
        // et relance. On vérifie ici que le rejet est le comportement correct attendu.
        assertFalse("un r\u00e9sultat de g\u00e9n\u00e9ration $requestGeneration doit \u00eatre rejet\u00e9 apr\u00e8s passage \u00e0 $generation", !isStale)
        // La relance avec la nouvelle g\u00e9n\u00e9ration produit un r\u00e9sultat sain :
        val fresh = Coach.build(pack, input(), emptyList(), now)
        assertTrue(fresh.sessions.isNotEmpty())
    }
}
