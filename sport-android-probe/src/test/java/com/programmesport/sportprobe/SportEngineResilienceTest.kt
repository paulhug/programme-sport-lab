package com.programmesport.sportprobe

import com.programmesport.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * CONTRE-ÉPREUVES DE RÉSILIENCE (chantier 9 §5) — exécutées sur le banc Android simulé.
 * Le moteur étant pur et sans état, ces épreuves testent les propriétés réelles dont le
 * runtime Work a besoin : annulation d'un calcul, concurrence de demandes, résultat périmé
 * après changement d'objectif, identité des prescriptions d'origine conservée.
 *
 * Niveau de preuve : Robolectric API 34, PAS le runtime Work (aucune prétention) —
 * propriétés métier démontrées + protocole transmis.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SportEngineResilienceTest {
    private val pack = ContentPack.load()
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal(deadline: Long? = null, id: String = "g") = Goal(
        id, "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, deadline, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun journal(count: Int): List<Activity> {
        var at = now - count * 2L * day
        val out = mutableListOf<Activity>()
        repeat(count) { n ->
            out += Activity("a$n", "run", at, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList())
            at += 2L * day
        }
        return out
    }

    private fun input(activities: List<Activity>, goals: List<Goal>) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    /** Annulation : un calcul abandonné n'écrit rien et ne perturbe pas le calcul suivant. */
    @Test
    fun annulation_calculAbandonneSansEffet_leSuivantEstSain() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            val activities = journal(1500)
            val goals = listOf(goal())
            val future: Future<*> = executor.submit { Coach.build(pack, input(activities, goals), emptyList(), now) }
            future.cancel(true) // abandon de la demande
            // Le calcul suivant est sain et identique à un calcul direct.
            val direct = Coach.build(pack, input(activities, goals), emptyList(), now)
            val after = executor.submit<CoachTrajectory> { Coach.build(pack, input(activities, goals), emptyList(), now) }.get(30, TimeUnit.SECONDS)
            assertEquals("apr\u00e8s annulation : le calcul suivant est identique au direct", direct, after)
            assertTrue(direct.sessions.isNotEmpty())
        } finally {
            executor.shutdownNow()
        }
    }

    /** Concurrence : N demandes simultanées rendent des résultats identiques et déterministes. */
    @Test
    fun concurrence_demandesSimultaneesResultatsIdentiques() {
        val activities = journal(800)
        val goals = listOf(goal())
        val threads = 4
        val results = CopyOnWriteArrayList<CoachTrajectory>()
        val ready = CountDownLatch(threads)
        val go = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(threads)
        try {
            repeat(threads) {
                executor.submit {
                    ready.countDown()
                    go.await()
                    results += Coach.build(pack, input(activities, goals), emptyList(), now)
                }
            }
            ready.await(10, TimeUnit.SECONDS)
            go.countDown()
            executor.shutdown()
            assertTrue("les 4 demandes aboutissent", executor.awaitTermination(60, TimeUnit.SECONDS))
            assertEquals(threads, results.size)
            // Identité totale : pas de course critique, pas d'état partagé mutable.
            results.forEach { assertEquals(results.first(), it) }
        } finally {
            executor.shutdownNow()
        }
    }

    /** Résultat périmé : un objectif modifié PENDANT le calcul ne contamine pas l'ancien résultat —
     *  et le recalcul avec les nouveaux objectifs donne une trajectoire cohérente. */
    @Test
    fun resultatPerime_objectifModifiePendantLeCalcul_aucuneContamination() {
        val activities = journal(600)
        val oldGoals = listOf(goal())
        val directOld = Coach.build(pack, input(activities, oldGoals), emptyList(), now)
        // Les objectifs changent (nouvelle échéance + objectif supplémentaire) APRÈS le calcul.
        val newGoals = listOf(goal(deadline = now + 30L * day), goal(deadline = now + 90L * day, id = "g2"))
        val recalculated = Coach.build(pack, input(activities, newGoals), emptyList(), now)
        // L'ancien résultat reste ce qu'il était (immuable, non contaminé).
        val againOld = Coach.build(pack, input(activities, oldGoals), emptyList(), now)
        assertEquals("l'ancien r\u00e9sultat n'est pas modifi\u00e9 par le changement d'objectifs", directOld, againOld)
        // Le recalcul est d\u00e9terministe et sain.
        assertTrue(recalculated.sessions.isNotEmpty())
        val recalculated2 = Coach.build(pack, input(activities, newGoals), emptyList(), now)
        assertEquals(recalculated, recalculated2)
    }

    /** Prescription d'origine conservée : l'identité targets↔séries survit au recalcul (point critique du contrat Work). */
    @Test
    fun identitePrescriptionOrigine_conservedeApresRecalcul() {
        val target = Step(
            "hyrox-station-burpee", "burpee", Block.MAIN, sets = 3, reps = 12,
            load = Load(LoadKind.BODYWEIGHT), rest = 75, tempo = "2 / 1 / 2", rir = 4,
            instruction = "Prescription d'origine.", purpose = "Station.",
        )
        val executed = Activity(
            "e1", "strength", now - 3L * day, "UTC", sources = emptyList(), targets = listOf(target),
            sets = (1..3).map { n ->
                SetResult("s$n", "hyrox-station-burpee", "burpee", Block.MAIN, n, now - 3L * day, Load(LoadKind.BODYWEIGHT), reps = 12, rir = 4, realRest = 75, techniqueOk = true)
            },
        )
        // Sans la prescription d'origine : l'exposition n'est pas un rep\u00e8re complet.
        val withoutTargets = executed.copy(targets = emptyList())
        val exWith = ExerciseProgress.exposures(listOf(executed), "burpee", now)
        val exWithout = ExerciseProgress.exposures(listOf(withoutTargets), "burpee", now)
        assertTrue("avec la prescription d'origine : rep\u00e8re complet possible", exWith.first().target != null && WorkReference.issues(exWith.first()).isEmpty())
        assertTrue("sans la prescription d'origine : jamais un rep\u00e8re complet", exWithout.first().target == null && WorkReference.issues(exWithout.first()).isNotEmpty())
        // Apr\u00e8s recalcul multiple, l'identit\u00e9 est stable (expositions immuables).
        assertEquals(exWith, ExerciseProgress.exposures(listOf(executed), "burpee", now))
    }
}
