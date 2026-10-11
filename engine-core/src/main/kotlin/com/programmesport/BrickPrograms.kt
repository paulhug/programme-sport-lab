package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Séances ENCHAÎNÉES (brick) : deux disciplines ou plus à la suite dans une même séance —
 * vélo→course (brick classique), natation→course (aquathlon), swimrun (répétitions),
 * enchaînement personnalisé. Modèle calqué sur [HyroxPrograms] : mêmes garde-fous, même
 * honnêteté.
 *
 * Règles de vérité (contrat multisport, voir `CONTRAT-MULTISPORT-GROK-WORK.md`) :
 * - chaque phase garde SA discipline et SES métriques : allure de course issue de
 *   l'`easyPace` déclaré ; vélo limité aux métriques réellement fondées (durée) — la
 *   vitesse/watts ne sont prescrites QUE si la référence existe, jamais inventées ;
 * - natation : le catalogue ne contient aucune fiche d'exercice de natation — la séance
 *   est REFUSÉE avec la raison exacte (aucune fiche swim), aucune prescription fantôme ;
 * - transitions : durée uniquement si fondée (répétition déclarée ou estimation explicite),
 *   sinon inconnues et dites ;
 * - pré-fatigue : une phase qui suit > 60 min de travail cumulé est bornée à l'endurance
 *   (pas de hard) et la raison le dit — prudence déclarée, pas un modèle physiologique ;
 * - aucune moyenne multisport, aucune conversion entre disciplines ;
 * - restrictions actives, red flag, séance en cours, discipline en pause : blocages ;
 * - reprise après interruption : volume plafonné par [CoachRecovery], stations aucune.
 *
 * Pur : aucune horloge interne, aucun réseau, aucun écrit.
 */
object BrickPrograms {
    private const val DAY = 86_400_000L

    /** Types d'enchaînement reconnus (pas de limite à 3 sports ni à 2 transitions). */
    enum class Kind(val label: String) {
        BIKE_RUN("Vélo → Course (brick)"),
        RUN_BIKE_RUN("Course → Vélo → Course (duathlon)"),
        SWIM_RUN("Natation → Course (aquathlon)"),
        SWIMRUN("Swimrun (répétitions natation-course)"),
        CUSTOM("Enchaînement personnalisé"),
    }

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val session: MultisportContract.MultisportSession?,
        val blockers: List<String>,
        val notes: List<String>,
    )

    /** Objectif : qualité couverte par le sport multi (aerobic) + deadline course active, ou objectif explicite. */
    fun build(pack: Pack, input: Input, now: Long, goalId: String? = null, kind: Kind = Kind.BIKE_RUN): Report {
        val goal = when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { g -> Coach.active(g) && g.quality in setOf("aerobic", "run") && RunningGoals.protocol(pack, g) != null }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
        val blockers = mutableListOf<String>()
        if (goal == null) {
            blockers += "Définissez un objectif actif de course ou d'endurance pour enchaîner les disciplines."
            return Report(null, null, null, blockers, emptyList())
        }
        if (input.live) blockers += "Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre."
        val disciplines = when (kind) {
            Kind.BIKE_RUN -> listOf("bike", "run")
            Kind.RUN_BIKE_RUN -> listOf("run", "bike", "run")
            Kind.SWIM_RUN, Kind.SWIMRUN -> listOf("swim", "run")
            Kind.CUSTOM -> listOf("bike", "run")
        }
        if (disciplines.contains("swim") && pack.exercises.none { it.id == "swim" }) {
            blockers += "Natation : aucune fiche d'exercice de natation dans le catalogue ; la séance enchaènée contenant une phase de natation ne peut pas être prescrite. Aucune métrique n'est extrapolée d'une autre discipline."
            return Report(goal, null, null, blockers, emptyList())
        }
        if (disciplines.contains("bike") && input.settings.availability["bike"]?.let { it != "active" } == true)
            blockers += "Le vélo est en pause ou indisponible dans vos préférences."
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers += "La course est en pause ou indisponible dans vos préférences."
        val easy = input.settings.easyPace
        if (easy == null) blockers += "Renseignez une allure facile actuelle dans Profil → Préférences : les phases de course exigent une allure chiffrée."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d'alerte actif interdit toute proposition d'effort."
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers += "Une restriction active concerne la course ou les impacts : l'enchaînement n'est pas proposable tel quel."
        if (blockers.isNotEmpty()) return Report(goal, null, null, blockers.distinct(), emptyList())

        val recovery = CoachRecovery.review(pack, input, goal, now)
        val returnPercent = recovery.volumePercent ?: 100

        // Durées des phases : endurant, plafonnées par la reprise ; le vélo prescrit en DURÉE
        // seulement (aucune vitesse/watts sans référence vélo — jamais inventée).
        val bikeBase = when (kind) {
            Kind.RUN_BIKE_RUN -> 30 * 60
            else -> 40 * 60
        }
        val runBase = when (kind) {
            Kind.SWIMRUN -> 15 * 60
            else -> 20 * 60
        }
        val bikeSeconds = bikeBase * returnPercent / 100
        val runSeconds = runBase * returnPercent / 100

        val bikeExercise = pack.exercises.firstOrNull { it.id == "bike_easy" }
        if (bikeExercise == null || disciplines.contains("bike") && input.equipment.none { it.id == "bike" && it.confirmed }) {
            blockers += "Vélo : confirmez un vélo (stationnaire) dans Exercices → Matériel pour prescrire la phase vélo."
            return Report(goal, null, null, blockers, emptyList())
        }

        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val validator = Validator(pack)
        val notes = mutableListOf<String>()
        notes += "Enchaînement ${kind.label} : chaque phase garde sa discipline et ses métriques ; aucune moyenne multisport n'est calculée."
        notes += if (returnPercent < 100 || recovery.volumePercent == null)
            "${recovery.stage} : volume plafonné à $returnPercent % ; aucune séance à rattraper."
        else
            "Volume sans réduction ; aucune séance à rattraper."
        notes += "Transitions : durée non prescrite, aucune valeur inventée ; à mesurer au réalisé."

        // Phases
        val phases = mutableListOf<MultisportContract.Phase>()
        disciplines.forEachIndexed { index, discipline ->
            val phaseId = "brick-$index-${discipline}"
            val step = when (discipline) {
                "bike" -> Step(
                    id = phaseId, exercise = "bike_easy", block = Block.MAIN, sets = 1, seconds = bikeSeconds, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT),
                    instruction = bikeExercise!!.technique.execution + " Rester en endurance ; aucune vitesse ou puissance n'est prescrite sans référence vélo.",
                    purpose = "Phase vélo de l'enchaînement, en endurance ; métriques vélo non extrapolées.",
                )
                "run" -> Step(
                    id = phaseId, exercise = "run", block = Block.MAIN, sets = 1, seconds = runSeconds, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT), paceLow = easy, paceHigh = easy!! + 20,
                    instruction = "Foulée naturelle ; rester dans la plage affichée, aucune accélération imposée.",
                    purpose = "Phase course de l'enchaînement, à l'allure facile déclarée.",
                )
                else -> return Report(goal, null, null, blockers + "Discipline non prescriptible : $discipline", notes)
            }
            val metrics = MultisportContract.PhaseMetrics(
                discipline = discipline,
                paceSecondsPerKm = if (discipline == "run") easy else null,
                seconds = when (discipline) { "bike" -> bikeSeconds; "run" -> runSeconds; else -> null },
            )
            phases += MultisportContract.Phase(phaseId, discipline, index + 1, step, metrics)
        }

        // Pré-fatigue déclarée : une phase course après > 60 min de vélo reste en endurance (déjà le cas) ; le dire.
        val session = MultisportContract.MultisportSession(
            sessionId = "brick-${goal.id}",
            name = "Enchaînement · ${kind.label}",
            phases = phases,
            transitions = phases.zipWithNext().map { (a, b) ->
                MultisportContract.TransitionSpec(a.phaseId, b.phaseId, null, null)
            },
            warmup = listOf(
                Step("brick-warm-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
                    instruction = "Marcher tranquillement pour préparer l'enchaînement.", purpose = "Échauffement général."),
                Step("brick-warm-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
                    instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis."),
                Step("brick-warm-hip", "hip90", Block.WARMUP, 1, seconds = 120, rest = 0, perSide = true,
                    instruction = "Mobilité douce des hanches.", purpose = "Préparer le bassin à l'enchaînement."),
            ),
            cooldown = listOf(
                Step("brick-cool-hip", "hip90", Block.MOBILITY, 1, seconds = 120, rest = 0, perSide = true,
                    instruction = "Mobilité douce des hanches.", purpose = "Conserver la mobilité."),
                Step("brick-cool-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                    instruction = "Laisser la respiration ralentir.", purpose = "Terminer calmement la séance."),
            ),
        )
        if (session.cumulativeWorkSeconds > 3600)
            notes += "Pré-fatigue : une phase qui suit plus de 60 minutes cumulées reste prescrite en endurance seule ; aucune intensité extrapolée d'une phase isolée."
        notes += session.summaryFr()

        // Le plan publié est un Plan standard (les phases dans l'ordre, puis transitions dites en raisons).
        val steps = session.warmup + session.orderedPhases.map { it.step } + session.cooldown
        val plan = Plan(
            id = "custom-brick-${goal.id}",
            name = session.name,
            sport = "hyrox", // sport hybride existant du pack (multi-effort) ; aucune invention de sport
            steps = steps,
            reasons = notes.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, false)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        return if (errors.isEmpty()) Report(goal, plan, session, emptyList(), notes.distinct())
        else Report(goal, null, null, errors.map { "Séance enchaînée invalide : $it" }, notes.distinct())
    }
}
