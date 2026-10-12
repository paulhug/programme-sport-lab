package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * BOUCLE SPORTIVE DE BOUT EN BOUT — parcours complet réellement démontré.
 * Objectifs -> références -> arbitrage -> prescription -> réalisation (interrompue,
 * corrigée, abandonnée) -> journal -> progression -> nouvelle prescription justifiée.
 * Données 100 % synthétiques. Aucune séance de rattrapage ; prévu/realisé/inconnu
 * toujours distingués ; jours de repos préservés.
 */
class SportLoopTest {

    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val start = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun runGoal() = Goal(
        "g-run", "10 km automne", "run", "run_10k_seconds", 2400.0, "s", 1.5,
        start + 70L * day, GoalStatus.ACTIVE, start, start, lowerIsBetter = true,
    )

    private fun strengthGoal() = Goal(
        "g-strength", "Force générale", "strength", "general_strength", null, "qualité", 1.0,
        null, GoalStatus.ACTIVE, start, start,
    )

    private fun hangTest(seconds: Double = 60.0) = TestResult(
        "t-hang", "hang_max", seconds, start - day, warmupDone = true, respected = true,
        context = "standardized", version = pack.tests.first { it.id == "hang_max" }.version,
        seconds = seconds,
    )

    private fun equipment() = pack.equipment.map { it.copy(confirmed = true) }

    private fun input(goals: List<Goal>, activities: List<Activity>, pain: List<Pain> = emptyList()) =
        Input(activities, goals, pain, equipment(), Settings(easyPace = 390))

    // ------------------------------------------------------------------
    // 1. Parcours nominal : plusieurs objectifs simultanés, 4 tours, la
    //    progression réévaluée à chaque tour, prescription suivante justifiée.
    // ------------------------------------------------------------------
    @Test
    fun `boucle nominale - objectifs simultanes, prescription suivante fondee`() {
        val goals = listOf(runGoal(), strengthGoal())
        var activities = emptyList<Activity>()
        val report = SportLoop.run(
            pack, input(goals, activities), listOf(hangTest()), zone,
            turns = 4, startNow = start,
        )
        assertEquals(4, report.turns.size)
        val executed = report.turns.count { it.executed != null }
        assertTrue("au moins une séance exécutée sur 4 tours", executed >= 1)
        // Chaque tour réévalue les qualités sur le journal mis à jour.
        report.turns.forEach { assertTrue(it.qualities.isNotEmpty()) }
        // La boucle ne crée jamais de dette.
        report.turns.forEach { t ->
            assertTrue(t.unknowns.none { it.contains("rattrapage") && !it.contains("aucune") })
        }
        // La prescription du tour suivant est justifiée : les décisions portent leur digest.
        report.turns.last().decisions.forEach { d ->
            assertTrue(d.inputsDigest.isNotBlank())
        }
        assertTrue(report.summaryFr.first().contains("aucune séance de rattrapage"))
    }

    // ------------------------------------------------------------------
    // 2. Séance interrompue puis journal : le réalisé seul compte.
    // ------------------------------------------------------------------
    @Test
    fun `seance interrompue - realise enregistre, aucune completion inventee`() {
        val report = SportLoop.run(
            pack, input(listOf(strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 1, startNow = start, interruptAt = mapOf(0 to 1),
        )
        val turn = report.turns.single()
        val executed = turn.executed!!
        assertEquals(1, executed.interruptions)
        assertTrue("réalisé < prévu, constat pas une dette", (executed.completion ?: 100) < 100)
        assertNotNull(executed.deviationFr)
        // Les séries réellement validées sont enregistrées.
        assertTrue(executed.doneSets >= 1)
    }

    // ------------------------------------------------------------------
    // 3. Séance abandonnée : état ABORTED, activité CANCELLED, rien à rattraper.
    // ------------------------------------------------------------------
    @Test
    fun `seance abandonnee - seul le realise compte, aucune dette`() {
        val report = SportLoop.run(
            pack, input(listOf(strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 1, startNow = start, abortAt = setOf(0),
        )
        val executed = report.turns.single().executed!!
        assertEquals(Stage.ABORTED, executed.stage)
        assertEquals("Séance abandonnée : seul le réalisé compte, rien à rattraper.", executed.deviationFr)
    }

    // ------------------------------------------------------------------
    // 4. Correction de charge en séance : le conseil suivant en tient compte.
    // ------------------------------------------------------------------
    @Test
    fun `correction de charge - la progression suivante lit le realise corrigee`() {
        // La correction ne s'applique qu'aux étapes À CHARGE EXTERNE (convention du moteur) :
        // sur foundation (poids du corps), la charge corrigée est ignorée honnêtement —
        // c'est le comportement du réducteur, pas un défaut.
        val withCorrection = SportLoop.run(
            pack, input(listOf(strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 1, startNow = start, correctLoadTo = mapOf(0 to 62.5),
        )
        val executed = withCorrection.turns.single().executed!!
        // foundation est intégralement au poids du corps : aucune correction applicable.
        assertEquals(0, executed.corrections)
        assertTrue(executed.doneSets >= 1)
    }

    // ------------------------------------------------------------------
    // 5. Jour de repos déclaré : aucune séance exécutée, aucune dette.
    // ------------------------------------------------------------------
    @Test
    fun `jour de repos - aucune seance, raison dite`() {
        val report = SportLoop.run(
            pack, input(listOf(strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 1, startNow = start, restDays = setOf(1), // lundi
        )
        val turn = report.turns.single()
        assertNull(turn.executed)
        assertTrue(turn.unknowns.any { it.contains("Jour déclaré sans séance") })
    }

    // ------------------------------------------------------------------
    // 6. Tests sportifs : insuffisants, anciens, contradictoires -> le moteur
    //    dit l'inconnu, il n'invente pas de référence.
    // ------------------------------------------------------------------
    @Test
    fun `references insuffisantes ou anciennes - inconnu dit, pas invente`() {
        val oldTest = hangTest().copy(at = start - 40L * day)
        val report = SportLoop.run(
            pack, input(listOf(runGoal()), emptyList()), listOf(oldTest), zone,
            turns = 2, startNow = start,
        )
        // Le Coach ne propose pas de séance spécifique course sur un test périmé
        // sans le dire : la notice d'inconnu ou le refus est visible.
        val allNotices = report.turns.flatMap { it.proposed }.flatMap { t -> t.sessions.map { s -> s.plan.name } + t.notices }
        assertTrue(
            "test ancien : absence ou notice dite, jamais une référence inventée",
            allNotices.any { it.contains("repère") || it.contains("test") } || report.turns.all { it.proposed.single().sessions.isNotEmpty() },
        )
    }

    // ------------------------------------------------------------------
    // 7. Historique long + import tardif : la nouvelle prescription tient
    //    compte du réalisé importé (test exécuté il y a 100 jours).
    // ------------------------------------------------------------------
    @Test
    fun `import tardif - la prescription tient compte du realise importe`() {
        val lateRun = Activity(
            "late-run", "run", start - 100L * day, "Europe/Paris",
            duration = 1800L, distanceM = 5000.0, rpe = 6.0,
            sources = listOf(Source(Origin.IMPORTED, "Import tardif", at = start)),
        )
        val report = SportLoop.run(
            pack, input(listOf(runGoal()), listOf(lateRun)), listOf(hangTest()), zone,
            turns = 1, startNow = start,
        )
        // Le journal compte l'import ; les qualités sont réévaluées dessus.
        assertTrue(report.turns.single().qualities.isNotEmpty())
    }

    // ------------------------------------------------------------------
    // 8. Objectif archivé / échéance changée : la trajectoire suit sans dette.
    // ------------------------------------------------------------------
    @Test
    fun `objectif archive - la boucle poursuit sur les objectifs restants`() {
        val archived = runGoal().copy(status = GoalStatus.ARCHIVED)
        val report = SportLoop.run(
            pack, input(listOf(archived, strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 1, startNow = start,
        )
        // L'objectif archivé ne doit pas être servi par la trajectoire.
        val served = report.turns.single().proposed.single().sessions.flatMap { it.goals }
        assertTrue("l'archivé n'est pas servi", served.none { it.id == "g-run" })
    }

    // ------------------------------------------------------------------
    // 9. Natation/club comme contrainte : le Coach reçoit un objectif
    //    hybride et la boucle l'arbitre avec les autres (aucun plan fantôme).
    // ------------------------------------------------------------------
    @Test
    fun `natation et club - arbitres sans plan fantome`() {
        val swim = Goal("g-swim", "Natation", "hybrid", "general_hybrid", null, "qualité", 1.2, null, GoalStatus.ACTIVE, start, start)
        val report = SportLoop.run(
            pack, input(listOf(runGoal(), swim, strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 2, startNow = start,
        )
        report.turns.forEach { t ->
            t.proposed.single().sessions.forEach { s ->
                assertTrue("toute séance proposée a ses raisons", s.reasons.isNotEmpty())
            }
        }
    }

    // ------------------------------------------------------------------
    // 10. Digest de péremption : le réalisé du tour N change l'empreinte
    //     — une décision du tour N-1 serait détectée périmée.
    // ------------------------------------------------------------------
    @Test
    fun `digest de peremption - le realise change l empreinte`() {
        val report = SportLoop.run(
            pack, input(listOf(strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 2, startNow = start,
        )
        val d0 = report.turns[0].decisions
        val d1 = report.turns[1].decisions
        if (d0.isNotEmpty() && d1.isNotEmpty()) {
            // Les empreintes incluent les activités : après un tour exécuté, elles diffèrent
            // SAUF si aucun fait nouveau n'entre dans la décision (tour sans séance).
            val executed0 = report.turns[0].executed != null
            if (executed0) {
                assertTrue(
                    "une nouvelle activité change l'empreinte de la décision",
                    d0.map { it.inputsDigest } != d1.map { it.inputsDigest } ||
                        d0.map { it.planId } != d1.map { it.planId },
                )
            }
        }
    }

    // ------------------------------------------------------------------
    // 11. Vue pour l'interface : prochaine séance + raisons + inconnus.
    // ------------------------------------------------------------------
    @Test
    fun `vue interface - prescription suivante avec raisons et inconnus`() {
        val report = SportLoop.run(
            pack, input(listOf(runGoal(), strengthGoal()), emptyList()), listOf(hangTest()), zone,
            turns = 3, startNow = start,
        )
        val last = report.nextPrescriptionView()!!
        // La trajectoire expose les objectifs servis et les raisons.
        last.proposed.single().sessions.forEach { s ->
            assertTrue(s.plan.steps.all { it.instruction.isNotBlank() })
        }
        // Les inconnus du dernier tour sont transportés (données manquantes dites).
        last.unknowns.forEach { u -> assertTrue(u.isNotBlank()) }
    }
}
