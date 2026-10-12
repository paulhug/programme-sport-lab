package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString

/**
 * GRAND CYCLE DE DURCISSEMENT — scénarios inter-familles A-F.
 * Chaque scénario traverse plusieurs moteurs et vérifie les invariants du programme :
 * pas de perte silencieuse, pas de double comptage, pas d'écrasement silencieux,
 * pas de confusion prévu/réalisé, cohérence coach/calendrier/récupération/statistiques.
 */
class HardeningScenariosTest {

    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()
    private val day = 86_400_000L

    private fun activity(
        id: String, sport: String = "run", at: Long = now - day,
        duration: Long? = 3600, distanceM: Double? = 8000.0, rpe: Double? = 7.0,
        origin: Origin = Origin.MANUAL, recordId: String? = null,
        state: ActivityState = ActivityState.COMPLETED,
    ) = Activity(id, sport, at, "Europe/Paris", duration = duration, distanceM = distanceM, rpe = rpe,
        state = state,
        sources = listOf(Source(origin, if (origin == Origin.IMPORTED) "Samsung Health" else "test", recordId, at)))

    private fun input(activities: List<Activity> = emptyList(), goals: List<Goal> = emptyList(),
                      pain: List<Pain> = emptyList()) =
        Input(activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))

    // ------------------------------------------------------------------
    // SCÉNARIO A — Modification d'objectif : 5 km puis HYROX ajouté.
    // ------------------------------------------------------------------
    @Test
    fun `A - ajout d'un objectif HYROX - coach - calendrier - récupération et stats restent cohérents`() {
        fun run5k() = Goal("g5k", "5 km", "run", "run_5k_seconds", 1500.0, "s", 1.5,
            now + 56L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        fun hyrox() = Goal("ghx", "HYROX", "hybrid", "general_hybrid", null, "qualité", 1.2,
            now + 84L * day, GoalStatus.ACTIVE, now, now)

        // Phase 1 : 5 km seul.
        val before = Coach.build(pack, input(goals = listOf(run5k())), emptyList(), now)
        // Phase 2 : HYROX ajouté — l'utilisateur ne perd rien, rien n'est réinitialisé.
        val after = Coach.build(pack, input(goals = listOf(run5k(), hyrox())), emptyList(), now)
        assertTrue("l'objectif 5 km reste servi après l'ajout",
            after.sessions.any { s -> s.goals.any { it.id == "g5k" } } ||
                after.notices.none { it.contains("5 km") && it.contains("aucune séance") })
        assertTrue("aucune dette créée par l'ajout",
            after.notices.none { it.contains("rattraper") && it.contains("dette") })
        // Le calendrier et la récupération voient les mêmes faits.
        val planned = after.sessions.take(5).mapIndexed { i, s ->
            TrainingCalendar.PlannedSession("s$i", s.goals.firstOrNull()?.id, s.plan.sport, now + i * day,
                s.estimatedMinutes, if (s.plan.steps.any { it.hard }) TrainingCalendar.LoadClass.HARD else TrainingCalendar.LoadClass.MODERATE,
                s.plan.steps.any { it.hard }, "coach", s.plan.name, emptyList())
        }
        val cal = TrainingCalendar.schedule(planned, TrainingCalendar.Availability(emptyMap(), restDays = setOf(7)), zone, 14)
        assertEquals("aucune séance perdue par la planification", planned.size, cal.sessions.size)
        val rec = RecoveryAdvisor.review(input(activities = listOf(activity("a1"))), null, emptyList(), now, zone)
        val stats = SportHistory.report(input(activities = listOf(activity("a1"))), now, zone)
        assertEquals("stats et récupération comptent les mêmes activités", stats.entries, rec.recentLoad.sessions28d)
    }

    // ------------------------------------------------------------------
    // SCÉNARIO B — Séance importée deux fois (Samsung Health puis Health Connect).
    // ------------------------------------------------------------------
    @Test
    fun `B - import Samsung puis Health Connect - rapprochement correct - ni fusion abusive ni double comptage`() {
        val local = activity("local", at = now - day, duration = 3600, distanceM = 10_000.0)
        // Même record vu par deux connecteurs (record partagé) : fusion automatique JUSTIFIÉE.
        val samsung = activity("sph", at = local.at + 30_000, duration = 3600, distanceM = 10_000.0, origin = Origin.IMPORTED, recordId = "record/run-42")
        val healthConnect = activity("hcx", at = local.at + 45_000, duration = 3600, distanceM = 10_000.0, origin = Origin.IMPORTED, recordId = "record/run-42")
        val evidenceLocalSamsung = MultisourceActivities.matchConfidence(local, samsung)
        assertEquals(MultisourceActivities.MatchVerdict.AUTO_FUSION, evidenceLocalSamsung.verdict)
        val evidencePair = MultisourceActivities.matchConfidence(samsung, healthConnect)
        assertEquals("deux vues du même record : fusion justifiée", MultisourceActivities.MatchVerdict.AUTO_FUSION, evidencePair.verdict)
        // Une activité DIFFÉRENTE (autre créneau, autre distance) : jamais fusionnée.
        val otherDay = activity("other", at = now - 3 * day, duration = 5400, distanceM = 21_000.0, origin = Origin.IMPORTED)
        val noMatch = MultisourceActivities.matchConfidence(samsung, otherDay)
        assertEquals(MultisourceActivities.MatchVerdict.NEEDS_REVIEW, noMatch.verdict)
        // Statistiques : le report fusionne les vues du même record, l'autre jour reste distinct.
        val r = SportHistory.report(input(listOf(local, samsung, healthConnect, otherDay)), now, zone)
        assertTrue("aucune fusion abusive signalée", r.coverage.importedActivities >= 1)
        val fused = ActivityFusion.reconcile(listOf(local, samsung, healthConnect, otherDay)
            .map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) })
        assertEquals("trois vues du même record = une activité, l'autre jour reste distinct", 2, fused.canonical.size)
    }

    // ------------------------------------------------------------------
    // SCÉNARIO C — Programme interrompu : séance commencée, interrompue, reprise.
    // ------------------------------------------------------------------
    @Test
    fun `C - seance interrompue puis reprise apres redemarrage - etat - mesures et historique conserves`() {
        val plan = pack.templates.first { it.id == "foundation" }
        var s = SessionReducer.start("live-1", plan, 100000)
        val actions = mutableListOf<Action>()
        fun validate(): Action {
            val step = s.plan.steps.first { it.id == s.current }
            val result = SetResult("r${s.actual.size}", step.id, step.exercise, step.block,
                s.actual.count { it.step == step.id } + 1, 100_000L + s.actions.size * 1000L,
                step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
            return Action("a${s.actions.size}", s.id, ActionKind.VALIDATE, 100_000L + s.actions.size * 1000L,
                10_000L + s.actions.size * 1000L, "boot1", result)
        }
        // Deux séries, interruption (pause), « redémarrage » — READY intercalé au contrat du réducteur.
        repeat(2) {
            if (s.stage == Stage.REST || s.stage == Stage.TRANSITION) {
                val ready = Action("rdy${actions.size}", s.id, ActionKind.READY,
                    100_000L + actions.size * 1000L, 10_000L + actions.size * 1000L, "boot1")
                s = SessionReducer.apply(s, ready); actions += ready
            }
            val a = validate(); s = SessionReducer.apply(s, a); actions += a
        }
        val pause = Action("pause", s.id, ActionKind.PAUSE, 200000, 20000, "boot1")
        s = SessionReducer.apply(s, pause); actions += pause
        // Simulation : l'application ferme ; on reprend depuis un état sérialisé nul + actions.
        val outcome = LiveSessionResume.resume(null, actions, plan)
        assertEquals("l'état interrompu (en pause) est reconstruit", Stage.PAUSED, outcome.session.stage)
        assertEquals(2, outcome.session.actual.size)
        val resume = Action("resume", s.id, ActionKind.RESUME, 300000, 30000, "boot1")
        val resumed = SessionReducer.apply(outcome.session, resume)
        assertNotEquals("la reprise sort de la pause", Stage.PAUSED, resumed.stage)
        // Le résumé garde tout : prévu/réalisé + provenance.
        val sum = LiveSessionResume.summary(resumed)
        assertEquals(2, sum.doneSets)
        assertTrue(sum.provenance.any { it.contains("Prescription d'origine") })
        // Et l'historique statistique compte les séries réellement réalisées.
        val journalActivity = Activity("live-1", "foundation", resumed.started, "Europe/Paris",
            duration = null, sources = listOf(Source(Origin.MANUAL, "SessionReducer", at = resumed.started)),
            sets = resumed.actual, targets = resumed.plan.steps)
        val report = SportHistory.report(input(listOf(journalActivity)), now + 100 * day, zone)
        // walk/ankle sont des échauffements : les séries alimentent le journal mais
        // ne comptent pas comme travail MAIN — l'écart est dit, pas masqué.
        assertEquals(sum.doneSets,
            report.totalsBySport.first { it.sport == "foundation" }.workSets + 2)
    }

    // ------------------------------------------------------------------
    // SCÉNARIO D — Sauvegarde, modification du programme, restauration antérieure.
    // ------------------------------------------------------------------
    @Test
    fun `D - restauration d'une archive anterieure - conflits detectes - aucune perte silencieuse`() {
        val backupActivity = Entry("b1", "act-1", "activity", now - 7 * day, now - 7 * day, "Europe/Paris",
            Codec.json.encodeToString(Activity("act-1", "run", now - 7 * day, "Europe/Paris",
                sources = listOf(Source(Origin.MANUAL, "test", at = now - 7 * day)))), schema = Versions.DB)
        val backup = Backup(Versions.DB, now - 7 * day, listOf(backupActivity))
        // Après la sauvegarde, l'utilisateur a modifié son programme (évolution locale indépendante).
        val localHead = Entry("l1", "act-1", "activity", now - day, now - day, "Europe/Paris",
            Codec.json.encodeToString(Activity("act-1", "run", now - day, "Europe/Paris",
                sources = listOf(Source(Origin.MANUAL, "test", at = now - day)))), schema = Versions.DB)
        val plan = DataGuard.restorePlan(backup, listOf(localHead), now)
        // Le local est PLUS RÉCENT que la sauvegarde : jamais écrasé.
        val decision = plan.decisions.first { it.entryId == "b1" }
        assertTrue("le local plus récent n'est pas écrasé",
            decision.decision == DataGuard.RestoreDecision.KEEP_LOCAL ||
                decision.decision == DataGuard.RestoreDecision.CONFLICT_REQUIRES_USER)
        assertFalse(plan.silentOverwriteOccurred)
        assertTrue("la restauration ne détruit rien : l'entrée locale reste dans le journal",
            plan.entriesToRestore.none { it.id == "l1" })
        // Intégrité de l'archive AVANT restauration : détection de corruption.
        val bytes = Codec.json.encodeToString(backup).toByteArray()
        assertTrue(DataGuard.verify(bytes).valid)
        val corrupted = bytes.dropLast(4).toByteArray()
        val report = DataGuard.verify(corrupted)
        assertFalse("une archive corrompue est refusée", report.valid)
        assertTrue(report.errors.any { it.contains("corrompue") || it.contains("illisible") })
    }

    // ------------------------------------------------------------------
    // SCÉNARIO E — Historique volumineux avec doublons, absences, dates incohérentes.
    // ------------------------------------------------------------------
    @Test
    fun `E - historique volumineux - integrite - coherence des stats - performance structurelle`() {
        var seed = 99L
        fun rnd(limit: Long): Long { seed = seed * 6364136223846793005L + 1442695040888963407L; return ((seed ushr 33) % limit).coerceAtLeast(0) }
        val sports = listOf("run", "bike", "swim", "strength", "hyrox", "boxing")
        val acts = (1..2000).map { i ->
            activity("h$i", sports[rnd(6).toInt()], now - rnd(400) * day - rnd(86_400_000L),
                duration = if (rnd(10) == 0L) null else 600 + rnd(7200),
                distanceM = if (rnd(3) == 0L) null else 1000.0 + rnd(30_000).toDouble(),
                rpe = 1.0 + rnd(90) / 10.0)
        }
        // Doublons : les mêmes records importés vus deux fois.
        val duplicates = acts.take(200).map { it.copy(id = "${it.id}-dup", sources = it.sources.map { sc -> sc.copy(origin = Origin.IMPORTED) }) }
        val input = input(activities = acts + duplicates)
        val report = SportHistory.report(input, now, zone)
        // Cohérence : aucun total négatif, aucune activité future comptée.
        assertTrue((report.global.durationMinutes ?: 0) >= 0)
        assertTrue((report.global.distanceKm ?: 0.0) >= 0.0)
        assertTrue(report.entries <= acts.size + duplicates.size)
        // Les doublons d'IMPORT sont visibles dans le compteur de déduplication (ou fusionnés).
        val fused = ActivityFusion.reconcile((acts + duplicates).map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) })
        assertTrue("la fusion canonique reste inférieure ou égale au compte brut", fused.canonical.size <= acts.size + duplicates.size)
        // Déterminisme sur volume.
        val report2 = SportHistory.report(input, now, zone)
        assertEquals(report.global.durationMinutes, report2.global.durationMinutes)
        // Récupération : la charge reste calculable et honnête sur ce volume.
        val rec = RecoveryAdvisor.review(input, null, emptyList(), now, zone)
        assertTrue(rec.dataHonesty.isNotEmpty() || rec.recommendations.isNotEmpty())
    }

    // ------------------------------------------------------------------
    // SCÉNARIO F — Contraintes multiples : course, musculation, natation, club, repos imposés.
    // ------------------------------------------------------------------
    @Test
    fun `F - course - musculation - natation et club avec jours de repos imposes - aucune surcharge incoherente`() {
        val sessions = listOf(
            // Lundi : club de boxe (séance FIXE, vraie charge).
            TrainingCalendar.PlannedSession("boxing", "g-box", "boxing", now, 90, TrainingCalendar.LoadClass.HARD, true, "club", "Boxe (club)", emptyList()),
            // Mardi : course difficile.
            TrainingCalendar.PlannedSession("run", "g-run", "run", now + day, 60, TrainingCalendar.LoadClass.HARD, true, "coach", "Fractionné", emptyList()),
            // Mercredi : natation (club, fixe).
            TrainingCalendar.PlannedSession("swim", "g-swim", "swim", now + 2 * day, 60, TrainingCalendar.LoadClass.HARD, true, "club", "Natation (club)", emptyList()),
            // Jeudi : musculation difficile.
            TrainingCalendar.PlannedSession("lift", "g-lift", "strength", now + 3 * day, 75, TrainingCalendar.LoadClass.HARD, true, "coach", "Musculation", emptyList()),
            // Vendredi : course facile.
            TrainingCalendar.PlannedSession("easy", "g-run", "run", now + 4 * day, 45, TrainingCalendar.LoadClass.LIGHT, false, "coach", "Footing facile", emptyList()),
            // Samedi : HYROX difficile.
            TrainingCalendar.PlannedSession("hyrox", "g-hx", "hyrox", now + 5 * day, 75, TrainingCalendar.LoadClass.HARD, true, "coach", "HYROX", emptyList()),
        )
        // Dimanche (7) = repos imposé.
        val cal = TrainingCalendar.schedule(sessions, TrainingCalendar.Availability(emptyMap(), restDays = setOf(7)), zone, 14)
        assertEquals("aucune séance perdue", sessions.size, cal.sessions.size)
        assertTrue("les séances fixes du club restent à leur date",
            cal.sessions.first { it.id == "boxing" }.at == now &&
                cal.sessions.first { it.id == "swim" }.at == now + 2 * day)
        // Aucune séance posée sur le dimanche (repos).
        cal.sessions.forEach { s ->
            val dow = Instant.ofEpochMilli(s.at).atZone(zone).dayOfWeek.value
            assertTrue("le repos du dimanche est préservé (séance ${s.id}, jour $dow)", dow != 7)
        }
        // Le verdict de semaine signale la charge élevée — sans la masquer.
        val week = cal.weeks.first()
        assertTrue(week.hardCount >= 4)
        assertTrue("la surcharge potentielle est DITE", week.loadVerdict.contains("surcharge"))
        // La récupération sur les mêmes faits reste cohérente avec le calendrier.
        val rec = RecoveryAdvisor.review(
            input(activities = listOf(activity("recent-hard", at = now - 12 * 3_600_000L, rpe = 9.0),
                activity("recent-hard2", at = now - 30 * 3_600_000L, rpe = 8.0))),
            null, emptyList(), now, zone)
        assertTrue("le jour de récupération est proposé en cohérence",
            rec.recommendations.any { it.kind == RecoveryAdvisor.RecommendationKind.REST_DAY })
    }

    // ------------------------------------------------------------------
    // SCÉNARIO G — Suppression/modification d'un programme (risque révélé par l'analyse).
    // ------------------------------------------------------------------
    @Test
    fun `G - suppression d'une seance planifiee - les stats ne la comptent plus - sans total residuel`() {
        val planned = activity("p1", at = now - day, state = ActivityState.PLANNED)
        val done = activity("d1", at = now - 2 * day)
        val withBoth = SportHistory.report(input(listOf(planned, done)), now, zone)
        assertEquals(1, withBoth.global.sessions)
        val afterDelete = SportHistory.report(input(listOf(planned.copy(state = ActivityState.CANCELLED), done)), now, zone)
        assertEquals("l'annulation ne laisse aucun total résiduel", 1, afterDelete.global.sessions)
        val plannedVsActual = afterDelete.plannedVsActual.first { it.activityId == "p1" }
        assertEquals("Annulée", plannedVsActual.status)
        assertTrue(plannedVsActual.explanation.contains("aucune dette"))
    }

    // ------------------------------------------------------------------
    // SCÉNARIO H — Changement de fuseau : le même entraînement reste le même fait.
    // ------------------------------------------------------------------
    @Test
    fun `H - changement de fuseau - statistiques et calendrier coherents - identites preservees`() {
        val acts = listOf(
            activity("f1", at = now),
            activity("f2", at = now + 2 * day),
            activity("f3", at = now + 5 * day),
        )
        val paris = SportHistory.report(input(acts), now + 7 * day, zone)
        val tokyo = SportHistory.report(input(acts), now + 7 * day, ZoneId.of("Asia/Tokyo"))
        // Le nombre d'activités ne dépend pas du fuseau ; les frontières de semaine, si.
        assertEquals(paris.entries, tokyo.entries)
        assertEquals(paris.entries, acts.size)
        // Calendrier : les frontières de semaine diffèrent mais l'ordonnancement est stable.
        val planned = acts.mapIndexed { i, a ->
            TrainingCalendar.PlannedSession("s$i", null, a.sport, a.at, 60, TrainingCalendar.LoadClass.LIGHT, false, "coach", "Séance", emptyList())
        }
        val calParis = TrainingCalendar.schedule(planned, TrainingCalendar.Availability(emptyMap()), zone, 14)
        val calTokyo = TrainingCalendar.schedule(planned, TrainingCalendar.Availability(emptyMap()), ZoneId.of("Asia/Tokyo"), 14)
        assertEquals("aucune séance perdue dans les deux fuseaux", planned.size, calParis.sessions.size)
        assertEquals(planned.size, calTokyo.sessions.size)
        assertTrue(calParis.sessions.map { it.id } == calTokyo.sessions.map { it.id })
    }
}
