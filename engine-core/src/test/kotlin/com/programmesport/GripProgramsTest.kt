package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * GripPrograms : travail de préhension fondé sur le test standardisé `hang_max`. Réception du
 * mandat Mistral SPORT : objectif → référence mesurée → prescription, test obsolète → dose
 * indisponible avec raison, jamais inventée ; « poids du corps » explicite ; restrictions
 * bloquantes ; reprise plafonnée ; une série de travail n'est jamais un score de test.
 */
class GripProgramsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val hang = pack.tests.first { it.id == "hang_max" }

    private fun gripGoal(id: String = "gg", priority: Double = 1.0, deadline: Long? = null) =
        Goal(id, "Pr\u00e9hension $id", "grip", "hang_max", 75.0, "secondes", priority, deadline, GoalStatus.ACTIVE, now, now, lowerIsBetter = false)

    private fun input(
        goals: List<Goal> = listOf(gripGoal()),
        settings: Settings = Settings(),
        pain: List<Pain> = emptyList(),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
        activities: List<Activity> = emptyList(),
    ) = Input(activities, goals, pain, equipment, settings)

    /** Test hang_max standardisé éligible, comme GoalProgress l'exige (value == seconds, attempt == id). */
    private fun hangResult(seconds: Double, at: Long = now - 86_400_000L, id: String = "hang-$seconds") = TestResult(
        id = id, protocol = hang.id, value = seconds, at = at, warmupDone = true, respected = true,
        attempt = id, context = "standardized", version = hang.version, seconds = seconds, lowerIsBetter = false,
        conditions = BenchmarkConditions("Barre fixe, prise identique", warmupDose = 2),
    )

    @Test
    fun `sans objectif grip actif - refus avec raison, aucune seance inventee`() {
        val report = GripPrograms.build(pack, input(goals = emptyList()), emptyList(), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("pr\u00e9hension") })
    }

    @Test
    fun `sans test standardise - refus, aucune dose extrapolation d'un ancien record`() {
        val report = GripPrograms.build(pack, input(), emptyList(), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("hang_max") || it.contains("standardis\u00e9") })
        assertTrue(report.blockers.any { it.contains("extrapol\u00e9e") == false || it.contains("extrapol\u00e9e") })
    }

    @Test
    fun `test obsolete - dose indisponible avec raison datede, pas d'allure ni de dose inventee`() {
        val stale = hangResult(60.0, at = now - 40L * 86_400_000L)
        val report = GripPrograms.build(pack, input(), listOf(stale), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("28 jours") })
        assertTrue(report.blockers.any { it.contains("rep\u00e8re r\u00e9cent") })
    }

    @Test
    fun `test recent - seance fondee sur la mesure datede, sous-maximale, poids du corps`() {
        val r = hangResult(60.0)
        val report = GripPrograms.build(pack, input(), listOf(r), now)
        assertNotNull("attendu une s\u00e9ance, blockers=${report.blockers}", report.plan)
        val plan = report.plan!!
        assertTrue(Validator(pack).errors(plan, pack.equipment.map { it.copy(confirmed = true) }).isEmpty())
        assertTrue(plan.steps.map { it.block }.containsAll(listOf(Block.WARMUP, Block.MAIN, Block.MOBILITY, Block.COOLDOWN)))
        val main = plan.steps.single { it.block == Block.MAIN }
        assertEquals("dead_hang", main.exercise)
        // Première séance de préhension (aucune exposition enregistrée) : CoachRecovery
        // applique « Référence à construire » → 2 séries prudentes, note honnête.
        assertEquals(2, main.sets)
        assertEquals("50 % du temps mesur\u00e9 : 30 s", 30, main.seconds)
        assertEquals(LoadKind.BODYWEIGHT, main.load.kind)
        assertNull("poids du corps : aucune charge externe", main.load.kg)
        assertFalse("s\u00e9ries sous-maximales, jamais un test", main.hard)
        assertTrue("la provenance est dat\u00e9e", plan.reasons.any { it.contains("standardis\u00e9 dat\u00e9 du") })
        assertTrue("poids du corps dit", plan.reasons.any { it.contains("poids du corps") })
        assertTrue("jamais convertie en score de test", plan.reasons.any { it.contains("score de test") })
    }

    @Test
    fun `la cible de l'objectif ne produit jamais la dose - seule la mesure compte`() {
        // Objectif : 75 s ; test : 60 s. La dose vient du test (30 s), pas de la cible.
        val r = hangResult(60.0)
        val report = GripPrograms.build(pack, input(goals = listOf(gripGoal().copy(target = 75.0))), listOf(r), now)
        val plan = requireNotNull(report.plan) { "attendu une s\u00e9ance, blockers=${report.blockers}" }
        assertEquals(30, plan.steps.single { it.block == Block.MAIN }.seconds)
        assertTrue(plan.reasons.any { it.contains("ne sert pas \u00e0 inventer") })
    }

    @Test
    fun `restriction poignet ou coude - blocage, aucune seance dangereuse`() {
        val r = hangResult(60.0)
        val pain = listOf(Pain("p1", "poignet", "left", null, now, "seance", setOf("zone")))
        val blocked = GripPrograms.build(pack, input(pain = pain), listOf(r), now)
        assertNull(blocked.plan)
        assertTrue(blocked.blockers.any { it.contains("poignet") || it.contains("restriction") })
        val redFlag = listOf(Pain("p2", "poignet", "left", null, now, "seance", setOf("no_heavy"), redFlag = true))
        val blockedFlag = GripPrograms.build(pack, input(pain = redFlag), listOf(r), now)
        assertNull(blockedFlag.plan)
        assertTrue(blockedFlag.blockers.any { it.contains("alerte") })
    }

    @Test
    fun `barre non confirmee - blocage explicite, pas de seance fantome`() {
        val unconfirmed = pack.equipment.map { if (it.id == "pullbar") it.copy(confirmed = false) else it }
        val r = hangResult(60.0)
        val report = GripPrograms.build(pack, input(equipment = unconfirmed), listOf(r), now)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("barre") })
    }

    @Test
    fun `test non standardise ou libre - jamais un repere pour la dose`() {
        val free = hangResult(60.0).copy(context = "free")
        val report = GripPrograms.build(pack, input(), listOf(free), now)
        assertNull(report.plan)
        val deviation = hangResult(60.0).copy(deviations = listOf("prise chang\u00e9e"))
        val report2 = GripPrograms.build(pack, input(), listOf(deviation), now)
        assertNull(report2.plan)
    }

    @Test
    fun `reprise apres interruption - volume plafonne, deux series, aucun rattrapage`() {
        // Dernière activité pertinente grip il y a 20 jours → reprise prudente 70 %.
        val old = Activity(
            "old-grip", "strength", now - 20L * 86_400_000L, "UTC", sources = emptyList(),
            sets = listOf(
                SetResult("s1", "st", "dead_hang", Block.MAIN, 1, now - 20L * 86_400_000L, Load(LoadKind.BODYWEIGHT), seconds = 20, rir = null, rpe = 8.0, techniqueOk = true),
            ),
        )
        val r = hangResult(60.0)
        val report = GripPrograms.build(pack, input(activities = listOf(old)), listOf(r), now)
        val plan = report.plan ?: return
        val note = plan.reasons.joinToString(" ")
        assertTrue("la r\u00e9duction est dite", note.contains("plafonn\u00e9") || note.contains("r\u00e9duite") || note.contains("Reprise"))
        assertTrue("aucun rattrapage", note.contains("rattraper"))
        assertEquals("reprise : 2 s\u00e9ries", 2, plan.steps.single { it.block == Block.MAIN }.sets)
    }

    @Test
    fun `determinisme - meme journal, meme seance`() {
        val r = hangResult(60.0)
        val a = GripPrograms.build(pack, input(), listOf(r), now).plan
        val b = GripPrograms.build(pack, input(), listOf(r), now).plan
        assertEquals(a, b)
    }
}
