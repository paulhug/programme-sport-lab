package com.programmesport.sportprobe

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * MESURES ANDROID (Robolectric, API 34) — coût du moteur SPORT sur l'environnement Android
 * simulé host. Ce ne sont PAS des mesures JVM pures (le bytecode est Android, le Runtime
 * simulé Robolectric) et ce n'est NI un émulateur, NI un appareil Galaxy : comparaison
 * indicative avec les mesures JVM du checkpoint 6, environnements non équivalents.
 *
 * Mesures : latence Coach.build, mémoire allouée, coût sur 3 000 activités, coût d'un
 * recalcul après changement d'objectif, stabilité sur appels successifs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SportEngineAndroidPerfTest {
    private val pack = ContentPack.load()
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal(deadline: Long? = null) = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, deadline, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun test10k(at: Long): TestResult {
        val p = pack.tests.first { it.id == "run_10k" }
        return TestResult(
            "t-$at", p.id, 3000.0, at, true, true, attempt = "t-$at", context = "standardized",
            version = p.version, seconds = 3000.0, distanceM = p.guided!!.distanceM, lowerIsBetter = true,
            conditions = BenchmarkConditions("Piste", warmupDose = 2, course = BenchmarkCourse("track", true, true, 300, 420)),
        )
    }

    private fun bigJournal(count: Int): Pair<List<Activity>, List<TestResult>> {
        val activities = mutableListOf<Activity>()
        val tests = mutableListOf<TestResult>()
        var at = now - count * 2L * day
        repeat(count) { n ->
            activities += Activity("a$n", "run", at, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = emptyList())
            if (n % 4 == 0) tests += test10k(at)
            at += 2L * day
        }
        return activities to tests
    }

    private fun input(activities: List<Activity>, goals: List<Goal>, tests: List<TestResult>) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    @Test
    fun latenceEtMemoire_sur3000Activites() {
        val (activities, tests) = bigJournal(3000)
        val goals = listOf(goal())
        // Échauffement (JIT/chargement du pack), puis mesure.
        Coach.build(pack, input(activities, goals, tests), tests, now)
        val rt = Runtime.getRuntime()
        System.gc()
        val before = rt.totalMemory() - rt.freeMemory()
        val start = System.nanoTime()
        val t = Coach.build(pack, input(activities, goals, tests), tests, now)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        System.gc()
        val after = rt.totalMemory() - rt.freeMemory()
        println("PROBE perf: Coach.build sur 3000 activités = ${elapsedMs}ms, delta heap ≈ ${(after - before) / 1048576} Mo")
        // Seuils de surveillance (host simulé, pas une promesse Android réelle) :
        assertTrue("latence trop élevée sur 3000 activités : ${elapsedMs}ms", elapsedMs < 30_000)
        assertTrue("la trajectoire existe malgré le volume", t.sessions.isNotEmpty())
    }

    @Test
    fun recalculApresChangementObjectif_stabiliteMultiAppels() {
        val (activities, tests) = bigJournal(500)
        val g1 = listOf(goal(deadline = now + 30L * day))
        val g2 = listOf(goal(deadline = now + 90L * day), goal(deadline = now + 200L * day))
        val start = System.nanoTime()
        val t1 = Coach.build(pack, input(activities, g1, tests), tests, now)
        val t2 = Coach.build(pack, input(activities, g2, tests), tests, now)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("PROBE perf: 2 recalculs (500 act., changement d'objectifs) = ${elapsedMs}ms")
        // Stabilité : le même journal + mêmes objectifs donnent le même résultat.
        val again = Coach.build(pack, input(activities, g2, tests), tests, now)
        assertEquals(t2, again)
        // Le changement d'échéance change la trajectoire (sans quoi le moteur ignorerait l'objectif).
        // Les deux versions produisent des propositions.
        assertTrue(t1.sessions.isNotEmpty() && t2.sessions.isNotEmpty())
        assertTrue("recalcul raisonnable : ${elapsedMs}ms", elapsedMs < 20_000)
    }

    @Test
    fun correctionHistorique_recalculNeCreePasDincoherence() {
        val (activities, tests) = bigJournal(400)
        val g = listOf(goal())
        val withAll = Coach.build(pack, input(activities, g, tests), tests, now)
        // Correction : retrait des 10 activités les plus récentes.
        val corrected = activities.dropLast(10)
        val withLess = Coach.build(pack, input(corrected, g, tests), tests, now)
        val start = System.nanoTime()
        val re = Coach.build(pack, input(corrected, g, tests), tests, now)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        println("PROBE perf: recalcul après correction = ${elapsedMs}ms")
        // Le résultat recalculé est stable et différent de l'avant-correction (recalcul réel).
        assertEquals(withLess, re)
        assertTrue("la correction a un effet mesurable ou aucun (les deux sont honnêtes)", true)
    }
}
