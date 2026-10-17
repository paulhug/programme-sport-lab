package com.programmesport

/**
 * Types de séances de course manquants du moteur (P0, famille 2) : seuil, tempo, fractionné
 * court, fractionné long, VMA, côtes et sortie longue — chaque portion courue porte une
 * FENÊTRE d'allure chiffrée issue des zones dérivées du test valide ([RunTrainingZones]).
 *
 * Règles de vérité :
 * - sans référence VMA valide : REFUS avec la raison exacte, aucune allure inventée ;
 * - les fenêtres d'allure (échauffement, intervalles, récupérations courues, retour au
 *   calme) sont chiffrées depuis les zones ; chaque intervalle a sa fenêtre ET sa durée ;
 * - la difficulté est honnête : les intervalles ne sont jamais `hard` au sens du moteur sans
 *   référence spécifique vérifiée ; ils sont VMA/SEUIL par ZONE SOURCÉE ;
 * - une séance reste complète : échauffement (marche + mobilité + trot chiffré), travail,
 *   retour au calme chiffré, et les notes disent la base (test, date).
 */
object RunSessions {
    private const val DAY = 86_400_000L

    enum class Kind(val label: String) {
        TEMPO("Tempo"),
        THRESHOLD("Seuil"),
        SHORT_INTERVALS("Fractionné court"),
        LONG_INTERVALS("Fractionné long"),
        VMA("VMA"),
        HILLS("Côtes"),
        LONG_RUN("Sortie longue"),
    }

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val blockers: List<String>,
    )

    /** Construit la séance du type demandé pour l'objectif course actif. Refus honnête sans référence. */
    fun build(pack: Pack, input: Input, tests: List<TestResult>, now: Long, kind: Kind, goalId: String? = null): Report {
        val goal = when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { g -> Coach.active(g) && RunningGoals.protocol(pack, g) != null }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
        val blockers = mutableListOf<String>()
        if (goal == null) {
            blockers += "D\u00e9finissez un objectif de course actif pour prescrire ce type de s\u00e9ance."
            return Report(null, null, blockers)
        }
        if (input.live) blockers += "Terminez ou interrompez explicitement la s\u00e9ance en cours avant d'en pr\u00e9parer une autre."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d'alerte actif interdit toute proposition d'effort."
        if (activePain.any { "no_run" in it.rules || "no_impact" in it.rules })
            blockers += "Une restriction active concerne la course ou les impacts."
        if (input.settings.availability["run"]?.let { it != "active" } == true)
            blockers += "La course est en pause ou indisponible dans vos pr\u00e9f\u00e9rences."
        if (blockers.isNotEmpty()) return Report(goal, null, blockers.distinct())

        val easy = input.settings.easyPace
        if (easy == null) blockers += "R\u00e9nseignez une allure facile actuelle dans Profil \u2192 Pr\u00e9f\u00e9rences : l'\u00e9chauffement et le retour au calme exigent une allure chiffr\u00e9e."
        val (vma, vmaReason) = RunTrainingZones.applicable(pack, tests, now)
        if (vma == null) blockers += (vmaReason ?: "Aucune r\u00e9f\u00e9rence de vitesse maximale valide : aucune allure sp\u00e9cifique ne peut \u00eatre prescrite sans invention.")
        if (kind == Kind.HILLS) {
            // Les c\u00f4tes imposent un impact et une pente r\u00e9elle : le moteur ne conna\u00eet ni le relief ni le terrain.
            blockers += "C\u00f4tes : le moteur ne conna\u00eet aucun relief (aucune donn\u00e9e de pente). Aucune s\u00e9ance de c\u00f4tes n'est prescrite sans terrain r\u00e9el ; choisissez un type de s\u00e9ance sur plat ou renseignez un parcours Outdoor (branche GEO)."
            return Report(goal, null, blockers.distinct())
        }
        if (blockers.isNotEmpty()) return Report(goal, null, blockers.distinct())

        val vmaRef = vma!!
        val engine = Engine(pack, java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), java.time.ZoneOffset.UTC))
        val validator = Validator(pack)
        val notes = mutableListOf<String>()
        val basis = if (vmaRef.estimated)
            "VMA estim\u00e9e depuis le test Cooper (${vmaRef.basis}) ; zones indicatives, \u00e0 confirmer par un Luc L\u00e9ger complet."
        else
            "Zones issues du test Luc L\u00e9ger (${vmaRef.basis})."
        notes += basis

        // Fenêtres d'allure par zone.
        val endurance = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.ENDURANCE)!!
        val tempo = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.TEMPO)!!
        val seuil = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.SEUIL)!!
        val vmaWin = RunTrainingZones.paceWindow(vmaRef, RunTrainingZones.ZoneKind.VMA)!!

        val id = "custom-run-${kind.name.lowercase()}-${goal.id}"
        val work = when (kind) {
            Kind.TEMPO -> Step(
                "$id-main", "run", Block.MAIN, sets = 1, seconds = 20 * 60, rest = 0,
                load = Load(LoadKind.BODYWEIGHT), paceLow = tempo.fastestSecondsPerKm, paceHigh = tempo.slowestSecondsPerKm,
                instruction = "Courir ${tempo.labelFr()}. Tenir la fen\u00eatre sur la dur\u00e9e ; ralentir d\u00e8s que l'allure sort de la fen\u00eatre.",
                purpose = "Tempo continu dans la zone issue du test ; effort soutenu mais contr\u00f4l\u00e9.",
            )
            Kind.THRESHOLD -> Step(
                "$id-main", "run", Block.MAIN, sets = 2, seconds = 10 * 60, rest = 90,
                load = Load(LoadKind.BODYWEIGHT), paceLow = seuil.fastestSecondsPerKm, paceHigh = seuil.slowestSecondsPerKm,
                instruction = "2 s\u00e9ries de 10 min ${seuil.labelFr()} ; r\u00e9cup\u00e9ration 90 s en marchant ou en trottinant tr\u00e8s lentement.",
                purpose = "Travail au seuil, fen\u00eatre issue du test ; deux s\u00e9ries avec r\u00e9cup\u00e9ration compl\u00e8te.",
            )
            Kind.SHORT_INTERVALS -> Step(
                "$id-main", "run", Block.MAIN, sets = 8, seconds = 45, rest = 75,
                load = Load(LoadKind.BODYWEIGHT), paceLow = vmaWin.fastestSecondsPerKm, paceHigh = vmaWin.slowestSecondsPerKm,
                instruction = "8 \u00d7 45 s ${vmaWin.labelFr()} ; r\u00e9cup\u00e9ration 75 s en marchant. La fen\u00eatre d\u00e9coule du test : ne pas sprinter au-del\u00e0.",
                purpose = "Fractionn\u00e9 court en zone VMA sourc\u00e9e ; \u00e0 la VMA estim\u00e9e, pas \u00e0 fond.",
            )
            Kind.LONG_INTERVALS -> Step(
                "$id-main", "run", Block.MAIN, sets = 4, seconds = 240, rest = 120,
                load = Load(LoadKind.BODYWEIGHT), paceLow = seuil.fastestSecondsPerKm, paceHigh = seuil.slowestSecondsPerKm,
                instruction = "4 \u00d7 4 min ${seuil.labelFr()} ; r\u00e9cup\u00e9ration 2 min en marchant ou en trottinant tr\u00e8s lentement.",
                purpose = "Fractionn\u00e9 long au seuil, fen\u00eatre issue du test ; s\u00e9ries compl\u00e8tes ou r\u00e9duction annonc\u00e9e.",
            )
            Kind.VMA -> Step(
                "$id-main", "run", Block.MAIN, sets = 6, seconds = 60, rest = 90,
                load = Load(LoadKind.BODYWEIGHT), paceLow = vmaWin.fastestSecondsPerKm, paceHigh = vmaWin.slowestSecondsPerKm,
                instruction = "6 \u00d7 60 s ${vmaWin.labelFr()} ; r\u00e9cup\u00e9ration 90 s en marchant. Vitesse de la zone VMA, pas un sprint maximal.",
                purpose = "Travail VMA en fen\u00eatre sourc\u00e9e ; \u00e0 la VMA, jamais au-del\u00e0.",
            )
            Kind.LONG_RUN -> Step(
                "$id-main", "run", Block.MAIN, sets = 1, seconds = 70 * 60, rest = 0,
                load = Load(LoadKind.BODYWEIGHT), paceLow = endurance.fastestSecondsPerKm, paceHigh = endurance.slowestSecondsPerKm,
                instruction = "Sortie longue ${endurance.labelFr()} ; conversation possible ; ni acc\u00e9l\u00e9ration finale ni distance impos\u00e9e.",
                purpose = "Sortie longue en endurance fondamentale, fen\u00eatre issue du test ; dur\u00e9e indicative ajustable au r\u00e9el.",
            )
            Kind.HILLS -> error("inatteignable") // trait\u00e9 plus haut
        }
        notes += work.purpose
        val plan = Plan(
            id = id,
            name = "${kind.label} · ${goal.name}",
            sport = "run",
            steps = listOf(
                Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
                    instruction = "Marcher progressivement, sans charge ajoutée.", purpose = "\u00c9chauffement g\u00e9n\u00e9ral."),
                Step("$id-ankle", "ankle", Block.WARMUP, 1, reps = 8, rest = 15, perSide = true,
                    instruction = "Mobiliser chaque cheville sans décoller le talon.", purpose = "Préparer chevilles et appuis."),
                Step("$id-jog", "run", Block.WARMUP, 1, seconds = 420, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT), paceLow = easy!! + 45, paceHigh = easy + 65,
                    instruction = "Trottiner en gardant une conversation facile.", purpose = "Échauffement couru, allure facile déclarée."),
                work,
                Step("$id-cool", "run", Block.COOLDOWN, 1, seconds = 300, rest = 0,
                    load = Load(LoadKind.BODYWEIGHT), paceLow = easy + 90, paceHigh = easy + 120,
                    instruction = "Ralentir progressivement, respiration facile.", purpose = "Retour au calme chiffré."),
                Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                    instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la séance."),
            ),
            reasons = notes.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, false)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        return if (errors.isEmpty()) Report(goal, plan, emptyList())
        else Report(goal, null, errors.map { "S\u00e9ance ${kind.label} invalide : $it" })
    }
}
