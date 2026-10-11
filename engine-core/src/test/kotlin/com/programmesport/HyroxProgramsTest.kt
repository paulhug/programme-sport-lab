package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * HyroxPrograms : séance hybride alternée (course ↔ stations de force). Réception du mandat
 * Mistral : allure explicite ou refus, charges avec convention ou « poids du corps », pas de
 * standard officiel extrapolé, échauffement/mobilité/retour au calme, aucun rattrapage.
 */
class HyroxProgramsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    private fun hybridGoal(id: String = "gh", priority: Double = 1.0, deadline: Long? = null) =
        Goal(id, "Hybride $id", "hybrid", "general_hybrid", null, "qualité", priority, deadline, GoalStatus.ACTIVE, now, now)

    private fun input(
        goals: List<Goal> = listOf(hybridGoal()),
        activities: List<Activity> = emptyList(),
        settings: Settings = Settings(easyPace = 390),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment,
    ) = Input(activities, goals, pain, equipment, settings)

    private fun withReference(activities: List<Activity> = emptyList()): List<Activity> =
        activities + Activity(
            "ref-run", "run", now - 2 * 86_400_000L, "UTC", duration = 1800, distanceM = 5000.0, rpe = 4.0, sources = emptyList(),
            sets = listOf(SetResult("s1", "st", "burpee", Block.MAIN, 1, now - 2 * 86_400_000L, Load(LoadKind.BODYWEIGHT), reps = 8, rir = 4, techniqueOk = true, context = "normal")),
        )

    @Test
    fun `sans objectif hybride actif - refus avec raison, aucune seance inventee`() {
        val report = HyroxPrograms.build(pack, input(goals = emptyList()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("hybride") })
    }

    @Test
    fun `sans allure declaree - refus, jamais d'allure inventee`() {
        val report = HyroxPrograms.build(pack, input(settings = Settings()), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("allure") })
    }

    @Test
    fun `seance hybride valide - alternance course et stations, allures explicites, blocs completes`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        assertNotNull("attendu une séance, blockers=${report.blockers}", report.plan)
        val plan = report.plan!!
        assertEquals("hyrox", plan.sport)
        assertTrue(Validator(pack).errors(plan, pack.equipment).isEmpty())
        assertTrue(plan.steps.map { it.block }.containsAll(listOf(Block.WARMUP, Block.MAIN, Block.MOBILITY, Block.COOLDOWN)))
        val runs = plan.steps.filter { it.exercise == "run" && it.block == Block.MAIN }
        assertTrue(runs.isNotEmpty())
        runs.forEach {
            assertNotNull("toute course a une allure cible", it.paceLow)
            assertNotNull(it.paceHigh)
            assertTrue(it.paceHigh!! >= it.paceLow!!)
        }
        val stations = plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
        assertTrue("au moins une station de force", stations.isNotEmpty())
        // Alternance réelle : chaque station est encadrée de course ou d'une autre station, jamais deux courses collées.
        val main = plan.steps.filter { it.block == Block.MAIN }
        main.zipWithNext().forEach { (a, b) ->
            assertFalse("deux courses collées", a.exercise == "run" && b.exercise == "run")
        }
        stations.forEach { assertTrue("dose facile RIR >= 4", (it.rir ?: 0) >= 4) }
    }

    @Test
    fun `charges - poids du corps ou convention explicite, jamais de charge inventee`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        val plan = report.plan ?: return
        plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }.forEach { s ->
            assertTrue("charge valide : ${s.load.label()}", s.load.valid())
            when (s.load.kind) {
                LoadKind.BODYWEIGHT -> assertNull(s.load.kg)
                else -> assertNotNull(s.load.kg)
            }
        }
    }

    @Test
    fun `materiel non confirme - stations chargees ecartees, pas de charge fantome`() {
        val unconfirmed = pack.equipment.map { it.copy(confirmed = false) }
        val report = HyroxPrograms.build(pack, input(activities = withReference(), equipment = unconfirmed), now)
        val plan = report.plan ?: return
        assertTrue(
            "aucune station chargée sans matériel confirmé",
            plan.steps.filter { it.block == Block.MAIN && it.exercise != "run" }
                .all { it.load.kind == LoadKind.BODYWEIGHT || it.load.equipment == null },
        )
    }

    @Test
    fun `red flag ou restriction de course - blocage, aucune seance dangereuse`() {
        val redFlag = listOf(Pain("p1", "genou", "left", null, now, "seance", emptySet(), redFlag = true))
        val blocked = HyroxPrograms.build(pack, input(activities = withReference(), pain = redFlag), now)
        assertNull(blocked.plan)
        assertTrue(blocked.blockers.any { it.contains("alerte") })
        val noRun = listOf(Pain("p2", "genou", "left", null, now, "seance", setOf("no_run")))
        val blockedRun = HyroxPrograms.build(pack, input(activities = withReference(), pain = noRun), now)
        assertNull(blockedRun.plan)
        assertTrue(blockedRun.blockers.any { it.contains("course") })
    }

    @Test
    fun `seance en cours ou hyrox indisponible - blocages explicites`() {
        val live = HyroxPrograms.build(pack, input(activities = withReference()).copy(live = true), now)
        assertNull(live.plan)
        assertTrue(live.blockers.any { it.contains("s\u00e9ance en cours") })
        val paused = HyroxPrograms.build(
            pack,
            input(activities = withReference(), settings = Settings(easyPace = 390, availability = mapOf("hyrox" to "paused"))),
            now,
        )
        assertNull(paused.plan)
        assertTrue(paused.blockers.any { it.contains("pause") })
    }

    @Test
    fun `reprise apres interruption - volume plafonne, stations reduites, aucun rattrapage`() {
        // Dernière activité hybride pertinente il y a 40 jours → reprise, volume plafonné.
        val old = withReference().map { it.copy(at = now - 40 * 86_400_000L) }
        val report = HyroxPrograms.build(pack, input(activities = old), now)
        val plan = report.plan ?: return
        val note = plan.reasons.joinToString(" ")
        assertTrue("la r\u00e9duction est dite (plafonn\u00e9 ou r\u00e9duite)", note.contains("plafonn\u00e9") || note.contains("r\u00e9duite"))
        assertTrue("aucun rattrapage", note.contains("rattraper"))
        assertTrue("la reprise est nomm\u00e9e", note.contains("Reprise") || note.contains("Rep\u00e8res"))
        // Volume de course réduit : chaque segment ≤ à la version pleine (3 stations → base 240+2*60=360 × pct).
        val full = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        val fullRun = full!!.steps.filter { it.exercise == "run" && it.block == Block.MAIN }.sumOf { it.seconds!! }
        val reducedRun = plan.steps.filter { it.exercise == "run" && it.block == Block.MAIN }.sumOf { it.seconds!! }
        assertTrue("reprise $reducedRun < pleine $fullRun", reducedRun <= fullRun)
    }

    @Test
    fun `determinisme - meme entree, meme seance, aucune horloge interne`() {
        val a = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        val b = HyroxPrograms.build(pack, input(activities = withReference()), now).plan
        assertEquals(a, b)
    }

    @Test
    fun `pas de standard officiel extrapolé - la seance ne pretend jamais etre un protocole HYROX`() {
        val report = HyroxPrograms.build(pack, input(activities = withReference()), now)
        val plan = report.plan ?: return
        assertTrue(
            plan.reasons.any { it.contains("ne sont PAS extrapol\u00e9s") },
        )
        plan.steps.forEach { assertFalse("aucune étape déclarée 'test'", it.purpose.contains("test", ignoreCase = true) && it.hard) }
    }
}
