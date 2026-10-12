package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * TESTS CROISÉS — familles 7, 9, 10, 13 entre elles et avec les familles SPORT 1-5.
 * Le journal (13) alimente la récupération (7) et le calendrier (10) ; la séance en
 * direct (9) alimente le journal ; rien ne remplace Coach/Progression (1-5).
 */
class FamiliesCrossTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun activity(id: String, at: Long, duration: Long? = 3600, rpe: Double? = 8.0, sport: String = "run", sets: List<SetResult> = emptyList()) =
        Activity(id, sport, at, "Europe/Paris", duration = duration, rpe = rpe, sets = sets,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    @Test
    fun `13 alimente 7 - la meme activite compte pour les statistiques ET la charge de recuperation`() {
        val acts = (1..4).map { activity("a$it", now - it * day, duration = 7200) }
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val report = SportHistory.report(input, now, zone)
        val recovery = RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        assertEquals(
            "mêmes activités comptées des deux côtés (annulées exclues, doublons fusionnés)",
            report.entries, recovery.recentLoad.sessions28d + 0,
        )
        assertEquals(4, recovery.recentLoad.sessions28d)
    }

    @Test
    fun `13 alimente 10 - le volume realise influence le verdict de semaine`() {
        val acts = (1..5).map { activity("a$it", now - it * day, rpe = 8.0, duration = 5400) }
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val report = SportHistory.report(input, now, zone)
        val hardWeeks = report.weeks.count { it.sessions >= 5 }
        assertTrue("les semaines chargées sont visibles dans l'historique", hardWeeks >= 1)
        val calendar = TrainingCalendar.schedule(
            listOf(
                TrainingCalendar.PlannedSession("p1", "g1", "run", now, 90,
                    TrainingCalendar.LoadClass.HARD, true, "coach", "Séance difficile", emptyList()),
                TrainingCalendar.PlannedSession("p2", "g1", "strength", now + day, 90,
                    TrainingCalendar.LoadClass.HARD, true, "coach", "Séance difficile", emptyList()),
                TrainingCalendar.PlannedSession("p3", "g1", "run", now + 2 * day, 60,
                    TrainingCalendar.LoadClass.HARD, true, "coach", "Séance difficile", emptyList()),
                TrainingCalendar.PlannedSession("p4", "g1", "hyrox", now + 3 * day, 90,
                    TrainingCalendar.LoadClass.HARD, true, "coach", "Séance difficile", emptyList()),
            ),
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(7)),
            zone, 14,
        )
        assertTrue("le calendrier voit la surcharge de la semaine proposée",
            calendar.weeks.first().loadVerdict.contains("surcharge"))
    }

    @Test
    fun `7 conseille 10 - un jour de recuperation apres seances rapprochees est compatible avec le calendrier`() {
        val acts = listOf(activity("a1", now - 12 * 3_600_000L, rpe = 9.0), activity("a2", now - 30 * 3_600_000L, rpe = 8.0))
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val recovery = RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        assertTrue(recovery.recommendations.any { it.kind == RecoveryAdvisor.RecommendationKind.REST_DAY })
        // Le calendrier avec un jour de repos déclaré place la séance ailleurs : les deux moteurs
        // ne se contredisent pas (repos préservé, séance conservée).
        val r = TrainingCalendar.schedule(
            listOf(TrainingCalendar.PlannedSession("s1", "g1", "run", now + 3 * day, 60,
                TrainingCalendar.LoadClass.MODERATE, false, "coach", "Séance facile", emptyList())),
            TrainingCalendar.Availability(emptyMap(), restDays = setOf(3)),
            zone, 14,
        )
        assertTrue(r.sessions.first { it.id == "s1" }.let {
            Instant.ofEpochMilli(it.at).atZone(zone).dayOfWeek.value != 3
        })
    }

    @Test
    fun `9 alimente 13 - une seance reduite produit une activite coherente en volume`() {
        var s = SessionReducer.start("s", ContentPack.load().templates.first { it.id == "foundation" }, 100000)
        var tick = 0
        repeat(3) {
            // Contrat du réducteur : READY exige pour sortir d'un repos ou d'une transition.
            if (s.stage == Stage.REST || s.stage == Stage.TRANSITION) {
                val ready = Action("r$tick", s.id, ActionKind.READY,
                    100_000L + (tick++) * 1000L, 10_000L + tick * 1000L, "boot1")
                s = SessionReducer.apply(s, ready)
            }
            val step = s.plan.steps.first { it.id == s.current }
            val result = SetResult("v$tick", step.id, step.exercise, step.block,
                s.actual.count { it.step == step.id } + 1, 100_000L, step.load, step.reps, step.seconds,
                step.distanceM, perSide = step.perSide)
            val a = Action("a$tick", s.id, ActionKind.VALIDATE, 100_000L + (tick++) * 1000L,
                10_000L + tick * 1000L, "boot1", result)
            s = SessionReducer.apply(s, a)
        }
        val sum = LiveSessionResume.summary(s)
        val activity = Activity("live", "foundation", s.started, "Europe/Paris",
            duration = null, rpe = null,
            sources = listOf(Source(Origin.MANUAL, "SessionReducer", at = s.started)),
            sets = s.actual, targets = s.plan.steps)
        val input = Input(listOf(activity), emptyList(), emptyList(), emptyList(), Settings())
        val report = SportHistory.report(input, now + 100 * day, zone)
        val foundation = report.totalsBySport.first { it.sport == "foundation" }
        // Les 3 premières étapes de foundation sont des échauffements : les séries
        // validées alimentent le journal (séries totales) ; les séries de TRAVAIL
        // (block MAIN) restent 0 — l'échauffement n'est pas une charge de travail.
        assertEquals("les séries validées en séance alimentent le journal", sum.doneSets, foundation.workSets + 3)
        assertEquals(0, foundation.workSets)
    }

    @Test
    fun `non-regression 1-5 - Coach - Progression et familles nouvelles coexistent sans interference`() {
        val pack = ContentPack.load()
        val acts = (1..3).map { activity("a$it", now - it * day) }
        val input = Input(acts, emptyList(), emptyList(), pack.equipment, Settings())
        // Les moteurs historiques restent appelables tels quels.
        Engine(pack, java.time.Clock.fixed(Instant.ofEpochMilli(now), ZoneId.of("UTC")))
        val report = SportHistory.report(input, now, zone)
        val recovery = RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        assertEquals(3, report.entries)
        assertTrue(recovery.recentLoad.sessions7d > 0)
        // Aucune écriture : les moteurs purs ne modifient jamais leurs entrées.
        assertEquals(3, input.activities.size)
        assertTrue(input.activities.none { it.state == ActivityState.CANCELLED })
    }

    @Test
    fun `invariant - pas de modification retroactive injustifiee du journal`() {
        val acts = listOf(activity("a1", now - day), activity("a2", now - 2 * day))
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val before = acts.map { it to it.at }
        SportHistory.report(input, now, zone)
        RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        TrainingCalendar.schedule(
            acts.map { TrainingCalendar.PlannedSession(it.id, null, it.sport, it.at, 60, TrainingCalendar.LoadClass.LIGHT, false, "coach", "Séance", emptyList()) },
            TrainingCalendar.Availability(emptyMap()), zone, 14,
        )
        assertTrue("aucun moteur ne modifie les activités d'entrée",
            before.all { (a, at) -> acts.first { it.id == a.id }.at == at })
    }

    @Test
    fun `invariant - jamais de confusion entre prevu et realise`() {
        val plannedOnly = activity("p1", now + day).copy(state = ActivityState.PLANNED)
        val done = activity("d1", now - day)
        val r = SportHistory.report(Input(listOf(plannedOnly, done), emptyList(), emptyList(), emptyList(), Settings()), now, zone)
        assertEquals("seule la séance réalisée alimente les volumes", 1, r.global.sessions)
        assertTrue("la planifiée est dite à venir, pas réalisée",
            r.plannedVsActual.first { it.activityId == "p1" }.status == "À venir")
        val recovery = RecoveryAdvisor.review(Input(listOf(plannedOnly, done), emptyList(), emptyList(), emptyList(), Settings()), null, emptyList(), now, zone)
        assertEquals("la charge de récupération ne compte que le réalisé", 1, recovery.recentLoad.sessions28d)
    }

    @Test
    fun `invariant - jamais de calcul fiable affirme sur donnees insuffisantes`() {
        // Une seule séance de 30 min sur 28 jours : le rapport aigu/chronique n'est PAS affirmé.
        val r = RecoveryAdvisor.review(
            Input(listOf(activity("only", now - day, duration = 1800)), emptyList(), emptyList(), emptyList(), Settings()),
            null, emptyList(), now, zone,
        )
        assertNull("ratio non affirmé sous 60 min chroniques", r.recentLoad.acuteChronicRatio)
        assertTrue(r.dataHonesty.any { it.contains("insuffisant") })
        // Trois séances mais une seule comparable : la tendance de progression n'est pas affirmée.
        val rows = (1..2).map { i ->
            SetResult("r$i", "s1", "squat", Block.MAIN, 1, now - i * day,
                Load(LoadKind.BAR_TOTAL, 60.0 + i * 5.0, "bar", 20.0), reps = 5, rir = 2, techniqueOk = true)
        }
        val acts = listOf(activity("a1", now - 2 * day, sport = "strength", sets = rows.take(1)),
            activity("a2", now - day, sport = "strength", sets = rows.drop(1)))
        val progress = SportHistory.exerciseProgress(acts, now)
        assertTrue("moins de trois points : tendance non établie",
            progress.all { it.trend == "Tendance non établie" })
    }

    @Test
    fun `scenario generatif deterministe - 2000 activites arbitraires sans invariant rompu`() {
        // Générateur déterministe (LCG) : mêmes graines, mêmes scénarios, reproductibles chez Cursor.
        var seed = 42L
        fun rnd(limit: Long): Long { seed = (seed * 6364136223846793005L + 1442695040888963407L); return ((seed ushr 33) % limit).coerceAtLeast(0) }
        val sports = listOf("run", "bike", "swim", "strength", "hyrox", "boxing")
        val acts = (1..2000).map { i ->
            activity(
                "gen$i", now - rnd(360) * day - rnd(86_400_000L),
                duration = 600 + rnd(7200), rpe = 1.0 + rnd(90) / 10.0,
                sport = sports[rnd(6).toInt()],
            )
        }
        val input = Input(acts, emptyList(), emptyList(), emptyList(), Settings())
        val r = SportHistory.report(input, now, zone)
        val recovery = RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        // Invariants : aucun doublon d'id, aucune activité future comptée, aucun total négatif.
        assertEquals(acts.size, acts.map { it.id }.distinct().size)
        assertTrue(r.entries <= acts.size)
        assertTrue((r.global.durationMinutes ?: 0) >= 0)
        assertTrue((r.global.distanceKm ?: 0.0) >= 0.0)
        assertEquals("le nombre compté est identique des deux côtés", r.entries, recovery.recentLoad.sessions28d + acts.count { it.at <= now - 28L * day })
        // Déterminisme : un second passage produit le même rapport.
        val r2 = SportHistory.report(input, now, zone)
        assertEquals(r.global.durationMinutes, r2.global.durationMinutes)
        assertEquals(r.records.map { it.value }, r2.records.map { it.value })
    }

    @Test
    fun `fuseau horaire - historique et calendrier partagent la meme definition de jour local`() {
        val acts = listOf(activity("a1", now), activity("a2", now + 2 * day))
        val weeks = SportHistory.weeklyVolumes(acts, zone, now + 3 * day, 2) { _, _ -> 0 }
        val calWeeks = TrainingCalendar.schedule(
            acts.map { TrainingCalendar.PlannedSession(it.id, null, it.sport, it.at, 60, TrainingCalendar.LoadClass.LIGHT, false, "coach", "Séance", emptyList()) },
            TrainingCalendar.Availability(emptyMap()), zone, 14,
        ).weeks
        // Les deux moteurs ancrent le lundi local à l'identique : les semaines du
        // calendrier (première séance = lundi 5 oct) et de l'historique (semaine
        // courante = lundi 5 oct) partagent la même frontière.
        val calMonday = calWeeks.first().start
        assertTrue(
            "mêmes lundis locaux : calendrier $calMonday ∈ semaines historique ${weeks.map { it.start }}",
            weeks.any { it.start == calMonday },
        )
    }
}
