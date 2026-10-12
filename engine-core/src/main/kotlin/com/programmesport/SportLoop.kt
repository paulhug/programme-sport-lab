package com.programmesport

import java.time.ZoneId

/**
 * BOUCLE SPORTIVE DE BOUT EN BOUT — assemblage (pas un nouveau moteur).
 *
 * Enchaîne les moteurs existants dans l'ordre du parcours produit :
 * objectifs -> références réelles -> arbitrage -> prescription -> séance réalisée ->
 * enregistrement/correction -> progression évaluée -> nouvelle prescription justifiée.
 * Chaque étape délègue : Coach.build (arbitrage+trajectoire), PrescriptionPlanning
 * (répétition fondée sur le réalisé), SessionReducer (exécution), SportHistory
 * (journal/progression), Progression/ExerciseProgress (conseil de charge), SportDecisions
 * (faits+digest). Aucune règle sportive nouvelle ici : l'objet porte les FAITS de la
 * boucle pour l'interface et l'audit, en distinguant prévu / réalisé / inconnu.
 */
object SportLoop {

    data class Turn(
        val turn: Int,
        val now: Long,
        /** Trajectoire proposée cette fois (sessions avec objectifs servis et raisons). */
        val proposed: List<CoachTrajectory>,
        /** Séance réellement exécutée (null si aucune). */
        val executed: Executed?,
        /** État de progression après enregistrement (par qualité). */
        val qualities: Map<String, QualityState>,
        /** Faits de décision de la séance exécutée (causes, doses, digest). */
        val decisions: List<SportDecisions.SessionDecision>,
        /** Conseils de charge évalués pour le tour suivant, par étape ciblée. */
        val loadAdvices: List<LoadAdvice>,
        /** Données manquantes ou incertaines dites, jamais converties en fait. */
        val unknowns: List<String>,
    ) {
        data class Executed(
            val sessionId: String,
            val planId: String,
            val stage: Stage,
            val doneSets: Int,
            val plannedSets: Int,
            val completion: Int?,
            val corrections: Int,
            val interruptions: Int,
            val deviationFr: String?,
        )
    }

    data class LoopReport(
        val goals: List<Goal>,
        val turns: List<Turn>,
        val summaryFr: List<String>,
    ) {
        /** L'aperçu de la prochaine séance pour l'interface : prévu, réalisé et inconnus dits. */
        fun nextPrescriptionView(): Turn? = turns.lastOrNull()
    }

    /**
     * Exécute [turns] tours de la boucle. Chaque tour :
     * (1) Coach.build arbitre les objectifs et propose la trajectoire ;
     * (2) la séance proposée est exécutée sur SessionReducer (éventuellement interrompue,
     *     corrigée ou abandonnée selon [interruptAt] / [abortAt] / [correctLoadTo]) ;
     * (3) le réalisé devient une Activity du journal (origine SessionReducer) ;
     * (4) Engine.replay réévalue les qualités ; SportHistory lit la progression ;
     *     Progression.advise produit le conseil de charge fondé pour le tour suivant ;
     *     SportDecisions expose les faits de la décision avec digest de péremption.
     * Aucune séance de rattrapage, aucune dette : si rien n'est exécuté, le tour le dit.
     */
    fun run(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        zone: ZoneId,
        turns: Int,
        dayMs: Long = 86_400_000L,
        startNow: Long,
        interruptAt: Map<Int, Int> = emptyMap(),      // tour -> nombre de séries avant interruption
        abortAt: Set<Int> = emptySet(),               // tours où la séance est abandonnée
        correctLoadTo: Map<Int, Double> = emptyMap(), // tour -> charge réellement utilisée (correction)
        restDays: Set<Int> = emptySet(),              // jours de semaine déclarés sans séance
    ): LoopReport {
        require(turns in 1..60)
        var activities = input.activities
        val turnReports = mutableListOf<Turn>()
        val engine = Engine(pack, java.time.Clock.fixed(
            java.time.Instant.ofEpochMilli(startNow), java.time.ZoneOffset.UTC))

        for (t in 0 until turns) {
            val now = startNow + t * dayMs
            val currentInput = input.copy(activities = activities)
            val trajectory = Coach.build(pack, currentInput, tests, now)
            val unknowns = mutableListOf<String>()
            unknowns += trajectory.notices.filter { it.contains("aucune donnée") || it.contains("repère") || it.contains("vérifi") }

            // (2) Exécution de la première séance proposée, si compatible avec un jour de repos.
            var executed: Turn.Executed? = null
            var newActivities = activities
            val head = trajectory.sessions.firstOrNull()
            if (head != null) {
                val dow = java.time.Instant.ofEpochMilli(now).atZone(zone).dayOfWeek.value
                val isRestDay = dow in restDays
                if (!isRestDay) {
                    var s = SessionReducer.start("loop-$t", head.plan, now)
                    // Séries exécutables du plan (toutes étapes : l'échauffement se
                    // valide aussi) ; l'interruption ne peut survenir que s'il existe
                    // au moins une série à interrompre.
                    val totalSets = head.plan.steps.sumOf { it.sets }
                    val stopAfter = interruptAt[t]
                    val abort = t in abortAt
                    var performed = 0
                    var corrections = 0
                    var interruptions = 0
                    runLoop@ while (performed < totalSets && s.stage != Stage.COMPLETE && s.stage != Stage.ABORTED) {
                        if (abort) { val a = action(s, ActionKind.ABORT); s = SessionReducer.apply(s, a); break@runLoop }
                        val current = s.plan.steps.firstOrNull { it.id == s.current } ?: break@runLoop
                        if (s.stage == Stage.REST || s.stage == Stage.TRANSITION) {
                            val ready = action(s, ActionKind.READY); s = SessionReducer.apply(s, ready); continue@runLoop
                        }
                        if (stopAfter != null && performed >= stopAfter) {
                            val pause = action(s, ActionKind.PAUSE); s = SessionReducer.apply(s, pause); interruptions++
                            break@runLoop
                        }
                        val correction = correctLoadTo[t]
                        val load = if (correction != null && current.load.kg != null) current.load.copy(kg = correction) else current.load
                        val result = SetResult(
                            "t$t-s${s.actual.size}", current.id, current.exercise, current.block,
                            s.actual.count { it.step == current.id } + 1, now + performed * 60_000L,
                            load, current.reps, current.seconds, current.distanceM,
                            perSide = current.perSide,
                        )
                        if (correction != null && current.load.kg != null) corrections++
                        val validate = Action("t$t-a${s.actions.size}", s.id, ActionKind.VALIDATE,
                            now + performed * 60_000L, performed * 1000L, "boot-loop", result)
                        s = SessionReducer.apply(s, validate)
                        performed++
                    }
                    val sum = LiveSessionResume.summary(s)
                    // (3) Le réalisé rejoint le journal — prescription d'origine conservée (targets).
                    val activity = Activity(
                        id = "loop-$t", sport = head.plan.sport, at = now, zone = zone.id,
                        duration = null, rpe = null,
                        sources = listOf(Source(Origin.MANUAL, "SportLoop", at = now)),
                        sets = s.actual, targets = head.plan.steps,
                        state = if (s.stage == Stage.ABORTED) ActivityState.CANCELLED else ActivityState.COMPLETED,
                    )
                    newActivities = newActivities + activity
                    executed = Turn.Executed(
                        sessionId = s.id, planId = head.plan.id, stage = s.stage,
                        doneSets = sum.doneSets, plannedSets = sum.plannedSets,
                        completion = sum.completionPercent, corrections = sum.corrections,
                        interruptions = interruptions,
                        deviationFr = sum.explanations.firstOrNull { it.contains("non terminée") }
                            ?: if (s.stage == Stage.ABORTED) "Séance abandonnée : seul le réalisé compte, rien à rattraper." else null,
                    )
                } else {
                    unknowns += "Jour déclaré sans séance : aucune séance proposée exécutée, aucune dette créée."
                }
            } else {
                unknowns += "Aucune séance compatible proposée ce tour : raison visible dans les notices de trajectoire."
            }

            // (4) Progression évaluée sur le journal mis à jour.
            val nextInput = input.copy(activities = newActivities)
            val qualities = engine.replay(nextInput)
            // Conseil de charge fondé pour la prochaine prescription (étapes MAIN chargées du plan tête).
            val advices = (head?.plan?.steps ?: emptyList()).filter { it.block == Block.MAIN && it.rir != null }
                .map { step ->
                    Progression.advise(
                        step, newActivities.filter { a -> a.at <= now && a.sets.any { it.exercise == step.exercise } },
                        inventory = nextInput.equipment.firstOrNull { it.allows(step.load) },
                        now = now, restricted = false, policy = pack.policy,
                    )
                }
            val decisions = (head?.plan)?.let { plan ->
                listOf(SportDecisions.of(pack, nextInput, tests, plan, now))
            } ?: emptyList()
            // Faits digest : une décision du tour N-1 périmée par le réalisé du tour N est détectable.
            activities = newActivities
            turnReports += Turn(
                turn = t, now = now,
                proposed = listOf(trajectory),
                executed = executed,
                qualities = qualities,
                decisions = decisions,
                loadAdvices = advices,
                unknowns = unknowns.distinct(),
            )
        }

        val summary = mutableListOf<String>()
        val executedCount = turnReports.count { it.executed != null }
        summary += "Boucle : $turns tour(s), $executedCount séance(s) réellement exécutée(s), aucune séance de rattrapage."
        turnReports.lastOrNull()?.let { last ->
            val changed = last.loadAdvices.count { it.changed }
            summary += "Dernier tour : ${last.executed?.doneSets ?: 0} série(s) validée(s) ; $changed conseil(s) de charge fondé(s) changent la prochaine prescription."
            summary += "Qualités réévaluées : ${last.qualities.entries.sortedBy { it.key }.joinToString { "${it.key}=${it.value.urgency}" }}."
        }
        return LoopReport(goals = input.goals, turns = turnReports, summaryFr = summary)
    }

    private fun action(s: Session, kind: ActionKind) =
        Action("t-a${s.actions.size}", s.id, kind, s.started + s.actions.size * 1000L, s.actions.size * 1000L, "boot-loop")
}
