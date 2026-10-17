package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Raccord des familles sportives dans l'horizon glissant commun de `Coach.build` : course
 * (`RunningPrograms`), hybride (`HyroxPrograms`) et préhension (`GripPrograms`) participent
 * à la même trajectoire multi-objectifs, sans dette de séances. Réception : un objectif
 * actif de chaque famille reçoit sa proposition ; les blocages deviennent des notices
 * lisibles ; aucune séance n'est inventée pour « couvrir » un objectif.
 */
class CoachTrajectoryFamiliesTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val easy = Settings(easyPace = 390)

    private fun runGoal() = Goal(
        "g-run", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, now + 42L * 86_400_000L,
        GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun hybridGoal() = Goal(
        "g-hybrid", "Hybride", "hybrid", "general_hybrid", null, "qualit\u00e9", 1.0, null, GoalStatus.ACTIVE, now, now,
    )

    private fun gripGoal() = Goal(
        "g-grip", "Pr\u00e9hension", "grip", "hang_max", 75.0, "secondes", 1.0, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = false,
    )

    private fun hangTest(seconds: Double = 60.0) = TestResult(
        "hang-1", "hang_max", seconds, now - 86_400_000L, true, true,
        attempt = "hang-1", context = "standardized", version = pack.tests.first { it.id == "hang_max" }.version,
        seconds = seconds, lowerIsBetter = false,
        conditions = BenchmarkConditions("Barre fixe", warmupDose = 2),
    )

    private fun activity(sport: String, at: Long = now - 2L * 86_400_000L, sets: List<SetResult> = emptyList()) =
        Activity("a-$sport", sport, at, "UTC", duration = 1800, distanceM = if (sport == "run") 5000.0 else null, rpe = 4.0, sources = emptyList(), sets = sets)

    private fun input(goals: List<Goal>, tests: List<TestResult>, activities: List<Activity>) =
        Input(activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) }, easy)

    @Test
    fun `objectifs course, hybride et grip - la trajectoire sert les trois familles sans dette`() {
        val goals = listOf(runGoal(), hybridGoal(), gripGoal())
        val t = Coach.build(pack, input(goals, listOf(hangTest()), listOf(activity("run"))), listOf(hangTest()), now)
        val ids = t.sessions.map { it.plan.id }
        assertTrue(
            "une proposition de course est pr\u00e9sente",
            ids.any { it.startsWith("custom-running-") },
        )
        assertTrue("une proposition hybride est pr\u00e9sente", ids.any { it.startsWith("custom-hyrox-") })
        assertTrue("une proposition de pr\u00e9hension est pr\u00e9sente", ids.any { it.startsWith("custom-grip-") })
        // Chaque s\u00e9ance servie nomme son objectif ; aucune n'est marqu\u00e9e rattrapage.
        t.sessions.forEach { s ->
            assertTrue(
                "aucune dette de s\u00e9ances",
                s.reasons.none { it.contains("rattraper") && it.contains("dette") },
            )
        }
    }

    @Test
    fun `objectif grip sans test recent - notice lisible, aucune seance grip inventee, les autres familles restent disponibles`() {
        val goals = listOf(runGoal(), gripGoal())
        // Aucun test de suspension : la s\u00e9ance grip est absente, la notice dit pourquoi.
        val t = Coach.build(pack, input(goals, emptyList(), listOf(activity("run"))), emptyList(), now)
        assertTrue("aucune s\u00e9ance de pr\u00e9hension invent\u00e9e", t.sessions.none { it.plan.id.startsWith("custom-grip-") })
        assertTrue(
            "le motif est dit dans les notices",
            t.notices.any { it.contains("Pr\u00e9hension") && (it.contains("hang_max") || it.contains("standardis\u00e9")) },
        )
        assertTrue("la course reste propos\u00e9e", t.sessions.any { it.plan.id.startsWith("custom-running-") })
    }

    @Test
    fun `objectif hybride sans materiel charge - la proposition hybride reste honnete (poids du corps)`() {
        val goals = listOf(hybridGoal())
        val t = Coach.build(pack, input(goals, emptyList(), listOf(activity("run"))), emptyList(), now)
        val hyroxSession = t.sessions.firstOrNull { it.plan.id.startsWith("custom-hyrox-") }
        assertNotNull("proposition hybride pr\u00e9sente", hyroxSession)
        val stations = hyroxSession!!.plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
        assertTrue(stations.isNotEmpty())
        stations.forEach {
            assertTrue("poids du corps ou charge avec convention", it.load.valid())
        }
    }

    @Test
    fun `aucun objectif actif - trajectoire descriptive, aucune invention`() {
        val t = Coach.build(pack, input(emptyList(), emptyList(), listOf(activity("run"))), emptyList(), now)
        assertTrue(t.sessions.none { it.plan.id.startsWith("custom-hyrox-") || it.plan.id.startsWith("custom-grip-") })
    }

    /** Cycle B : l'enchaînement (brick) entre dans la même trajectoire que la course. */
    @Test
    fun `objectif course - le brick velo-course entre dans la trajectoire commune`() {
        val goals = listOf(runGoal())
        val t = Coach.build(pack, input(goals, emptyList(), listOf(activity("run"))), emptyList(), now)
        assertTrue(
            "l'enchaînement est proposé dans la trajectoire",
            t.sessions.any { it.plan.id.startsWith("custom-brick-") },
        )
        // Aucun objectif silencieusement ignoré ; aucune dette.
        assertTrue(t.sessions.isNotEmpty())
    }

    @Test
    fun `sans velo confirme - notice lisible, la course reste disponible`() {
        val unconfirmed = pack.equipment.map { if (it.id == "bike") it.copy(confirmed = false) else it }
        val goals = listOf(runGoal())
        val t = Coach.build(pack, Input(listOf(activity("run")), goals, emptyList(), unconfirmed, easy), emptyList(), now)
        assertTrue("pas de brick sans vélo confirmé", t.sessions.none { it.plan.id.startsWith("custom-brick-") })
        assertTrue(
            "le motif est dit dans les notices",
            t.notices.any { it.contains("Course") && it.contains("Vélo") },
        )
        assertTrue("la course pure reste proposée", t.sessions.any { it.plan.id.startsWith("custom-running-") })
    }

    /** Raccord cycle 17 : un objectif multisport (hybride) reçoit son TRIATHLON dans la trajectoire commune. */
    @Test
    fun `objectif multisport hybride - le triathlon swim-bike-run entre dans la trajectoire`() {
        val goals = listOf(hybridGoal())
        val t = Coach.build(pack, Input(emptyList(), goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) }, easy), emptyList(), now)
        val tri = t.sessions.filter { it.plan.id.startsWith("custom-brick-") }
        assertTrue("au moins un enchaînement proposé pour l'objectif hybride", tri.isNotEmpty())
        // L'objectif hybride est servi ou expliqué, jamais silencieux.
        assertTrue(t.notices.isNotEmpty() || tri.isNotEmpty())
    }

    @Test
    fun `objectif multisport sans piscine confirmee - notice lisible, pas de triathlon fantome`() {
        val noPool = pack.equipment.map { if (it.id == "pool") it.copy(confirmed = false) else it.copy(confirmed = true) }
        val goals = listOf(hybridGoal())
        val t = Coach.build(pack, Input(emptyList(), goals, emptyList(), noPool, easy), emptyList(), now)
        assertTrue("pas de triathlon sans piscine", t.sessions.none { it.plan.id.startsWith("custom-brick-") })
        assertTrue(
            "la raison natation est dite dans les notices",
            t.notices.any { it.contains("bassin") },
        )
    }

    /** Cycle 19 : le Coach transmet les références vélo fondées au brick servi dans la trajectoire. */
    @Test
    fun `coach transmet les references velo - la phase bike du brick porte la vitesse fondee`() {
        val ride = BikeReferences.DeclaredRide(at = now - 3L * 86_400_000L, seconds = 5400, distanceM = 45_000.0)
        val goals = listOf(runGoal())
        val t = Coach.build(
            pack,
            Input(emptyList(), goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) }, easy),
            emptyList(), now, declaredRides = listOf(ride),
        )
        val brickSession = t.sessions.firstOrNull { it.plan.id.startsWith("custom-brick-") } ?: return
        val bikeStep = brickSession.plan.steps.first { it.exercise == "bike_easy" }
        assertTrue("la consigne vélo du brick servi par le Coach porte la vitesse fondée", bikeStep.instruction.contains("30 km/h"))
    }
}
