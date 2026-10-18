package com.programmesport

/**
 * Faits typés des moteurs sportifs déjà là (CV-MOTEURS-1, CW-ENGINES-002).
 *
 * Les phrases françaises historiques restent la compatibilité. Elles ne sont plus
 * la seule API : un code, un remède et des nombres sont posés au moment de la
 * décision, jamais relus dans la phrase. Changer la phrase ne change pas le code.
 * `PlanDurations` (affichage Experience) n'est pas recopié : [Coach.estimateMinutes] reste à part.
 *
 * Rien ici ne choisit une autre séance, une autre charge, une autre allure,
 * ni une autre politique HYROX. `Coach.estimateMinutes` n'est pas remplacé.
 */
object SportFacts {

    enum class RefusalCode {
        /** Aucun test Luc Léger ou Cooper dans la fenêtre. */
        VMA_ABSENT,
        /** Un test de course existe, mais il n'est plus admissible (date, conditions, protocole). */
        VMA_UNUSABLE,
        /** Douleur, signal d'alerte, ou règle qui interdit le geste. */
        PAIN_OR_RESTRICTION,
        /** Le matériel exigé n'est pas confirmé. */
        EQUIPMENT_ABSENT,
        /** Un identifiant de matériel n'existe pas au catalogue. */
        EQUIPMENT_UNKNOWN,
        /** Bassin surveillé non confirmé. */
        POOL_UNCONFIRMED,
        /** Le budget ne couvre pas une séance complète non tronquée. */
        DURATION_TOO_SHORT,
        /** Une séance est déjà en direct. */
        SESSION_LIVE,
        /** Le jour a déjà été refusé : pas une séance en direct, mais le même blocage de phrase. */
        SESSION_DECLINED_TODAY,
        /** L'intensité demandée n'a pas de référence qui la justifie. */
        INTENSITY_NOT_JUSTIFIED,
        /** La progression ou l'exercice ne tient pas dans le contexte disponible. */
        PROGRESSION_INCOMPATIBLE,
        /** La discipline est en pause. */
        SPORT_PAUSED,
        /** L'objectif que le moteur exige n'est pas actif. Politique inchangée. */
        GOAL_REQUIRED,
        /** Allure facile absente là où le moteur la refuse. */
        PACE_MISSING,
        /** Sortie longue sans base d'endurance déjà démontrée. */
        ENDURANCE_BASE_MISSING,
        /** Le catalogue ne porte pas la fiche demandée. */
        CATALOGUE_GAP,
        /** La demande elle-même est hors bornes ou se contredit. */
        REQUEST_INVALID,
        /** Sécurité du moteur : la phrase reste celle de l'erreur, le code est unique. */
        SAFETY_REJECTED,
    }

    /** Solution métier déjà admise par le moteur. NONE : aucune n'existe. */
    enum class Remedy {
        NONE,
        RECORD_EASY_PACE,
        TAKE_LUC_LEGER_OR_COOPER,
        CONFIRM_EQUIPMENT,
        CONFIRM_SUPERVISED_POOL,
        FINISH_OR_INTERRUPT_LIVE,
        ASK_LONGER_BUDGET,
        LENGTHEN_EASY_RUN,
        CREATE_HYBRID_GOAL,
        CHOOSE_OTHER_DISCIPLINE,
        ENTER_CARRIED_WEIGHT,
    }

    data class Refusal(
        val code: RefusalCode,
        /** Phrase historique, conservée. Le code n'en dépend pas. */
        val legacyText: String,
        val requestedMinutes: Int? = null,
        val admissibleMinutes: Int? = null,
        val factor: Double? = null,
        val referenceAt: Long? = null,
        val referenceId: String? = null,
        val carriedKg: Double? = null,
        val remedy: Remedy = Remedy.NONE,
    )

    /** Ce que l'Experience doit faire : uniquement le remède typé, jamais la phrase. */
    fun action(refusal: Refusal): Remedy = refusal.remedy

    enum class DurationCause {
        /** Pas d'historique admissible : volume prudent de démarrage. */
        PRUDENT_WITHOUT_HISTORY,
        /** Plafond = dernière sortie admissible × facteur, sous le budget. */
        DEMONSTRATED_FACTOR,
        /** Le facteur dépasserait le budget : c'est le budget qui borne. */
        BUDGET_CAP,
        /** La séance complète ne tient pas dans le budget : refus, pas une séance coupée. */
        INSUFFICIENT_FOR_COMPLETE_SESSION,
        /** Le catalogue et les restrictions plafonnent en dessous de la demande. */
        CATALOGUE_AND_RESTRICTIONS,
    }

    enum class Limitation {
        NONE,
        PRUDENT_START,
        DEMONSTRATED_LEVEL,
        BUDGET,
        CATALOGUE,
        RECOVERY,
        UNKNOWN_CARRIED_WEIGHT,
    }

    data class DurationAdjustment(
        val requestedMinutes: Int,
        /** Durée de travail principal retenue, en secondes. Null si la séance est refusée avant. */
        val mainWorkSeconds: Int?,
        /** Durée de séance selon [Coach.estimateMinutes], si un plan existe. */
        val engineMinutes: Int?,
        val cause: DurationCause,
        val factor: Double? = null,
        val referenceId: String? = null,
        val referenceAt: Long? = null,
        val referenceOrigin: Origin? = null,
        val limitation: Limitation = Limitation.NONE,
        /** Confirmation ponctuelle encore exigée (charge portée inconnue, matériel de séance). */
        val needsOneTimeConfirmation: Boolean = false,
        val carriedKg: Double? = null,
    )

    enum class StepRole { WARMUP, WORK, COOLDOWN, MOBILITY, CORE }

    /**
     * Lecture d'une étape déjà prescrite. Aucun champ n'est rempli par une valeur inventée :
     * charge, allure, RIR et tempo restent ceux du [Step], ou absents.
     */
    data class StepReading(
        val stepId: String,
        val exerciseId: String,
        val role: StepRole,
        val sets: Int,
        val reps: Int?,
        val seconds: Int?,
        val distanceM: Double?,
        val restSeconds: Int,
        val loadKind: LoadKind,
        val loadKg: Double?,
        /** Identifiant de matériel déjà porté par la charge. Null si la charge n'en a pas. */
        val equipmentId: String?,
        val band: String?,
        val tareKg: Double?,
        val perSide: Boolean,
        val rir: Int?,
        val tempo: String?,
        val paceLow: Int?,
        val paceHigh: Int?,
        val hard: Boolean,
    )

    fun readStep(step: Step) = StepReading(
        stepId = step.id,
        exerciseId = step.exercise,
        role = when (step.block) {
            Block.WARMUP -> StepRole.WARMUP
            Block.MAIN -> StepRole.WORK
            Block.COOLDOWN -> StepRole.COOLDOWN
            Block.MOBILITY -> StepRole.MOBILITY
            Block.CORE -> StepRole.CORE
        },
        sets = step.sets,
        reps = step.reps,
        seconds = step.seconds,
        distanceM = step.distanceM,
        restSeconds = step.rest,
        loadKind = step.load.kind,
        loadKg = step.load.kg,
        equipmentId = step.load.equipment,
        band = step.load.band,
        tareKg = step.load.tare,
        perSide = step.perSide,
        rir = step.rir,
        tempo = step.tempo,
        paceLow = step.paceLow,
        paceHigh = step.paceHigh,
        hard = step.hard,
    )

    /**
     * Adaptateur pur : le plan déjà écrit par [HyroxPrograms] (ou une séance composée
     * du même gabarit) devient une [MultisportContract.MultisportSession].
     * Aucune durée de transition, aucune allure, aucune charge n'est ajoutée :
     * le repos reste sur le [Step], la fenêtre d'allure aussi.
     * `paceSecondsPerKm` reprend uniquement `paceLow` déjà prescrit, comme [BrickPrograms].
     * Null si le plan n'est pas une alternance d'au moins deux disciplines.
     */
    fun hyroxSession(plan: Plan): MultisportContract.MultisportSession? {
        if (plan.sport != "hyrox") return null
        val firstMain = plan.steps.indexOfFirst { it.block == Block.MAIN }
        val lastMain = plan.steps.indexOfLast { it.block == Block.MAIN }
        if (firstMain < 0 || lastMain < firstMain) return null
        val mains = plan.steps.subList(firstMain, lastMain + 1)
        if (mains.any { it.block != Block.MAIN } || mains.size < 2) return null
        if (mains.map { it.id }.distinct().size != mains.size) return null
        val phases = mains.mapIndexed { index, step ->
            val discipline = if (step.exercise == "run") "run" else "strength"
            MultisportContract.Phase(
                phaseId = step.id,
                discipline = discipline,
                order = index + 1,
                step = step,
                metrics = MultisportContract.PhaseMetrics(
                    discipline = discipline,
                    paceSecondsPerKm = if (discipline == "run") step.paceLow?.takeIf { it > 0 } else null,
                    seconds = if (step.sets == 1) step.seconds?.takeIf { it > 0 } else null,
                ),
            )
        }
        if (phases.map { it.discipline }.distinct().size < 2) return null
        val transitions = phases.zipWithNext { a, b ->
            MultisportContract.TransitionSpec(a.phaseId, b.phaseId, plannedSeconds = null, basis = null)
        }
        return MultisportContract.MultisportSession(
            sessionId = plan.id,
            name = plan.name,
            phases = phases,
            transitions = transitions,
            warmup = plan.steps.take(firstMain),
            cooldown = plan.steps.drop(lastMain + 1),
        )
    }

    enum class VmaState { USABLE, ABSENT, UNUSABLE }

    data class VmaReading(
        val state: VmaState,
        val referenceAt: Long? = null,
        val referenceId: String? = null,
        val estimated: Boolean? = null,
    )

    /** Même fenêtre que [RunTrainingZones.applicable], avec la distinction absent / inutilisable. */
    fun vma(pack: Pack, tests: List<TestResult>, now: Long): VmaReading {
        val (ref, _) = RunTrainingZones.applicable(pack, tests, now)
        if (ref != null) return VmaReading(VmaState.USABLE, ref.at, null, ref.estimated)
        val leger = pack.tests.firstOrNull { it.id == "leger_20m" }?.id
        val cooper = pack.tests.firstOrNull { it.id == "cooper_720" }?.id
        val related = tests.filter { it.protocol == leger || it.protocol == cooper }
        val newest = related.maxByOrNull { it.at }
        return if (newest == null) VmaReading(VmaState.ABSENT)
        else VmaReading(VmaState.UNUSABLE, newest.at, newest.id, null)
    }

    /**
     * Politique HYROX à la demande, inchangée : sans objectif hybride actif, pas de séance.
     * Ce n'est pas un second moteur.
     */
    enum class HyroxOnDemandPolicy { REQUIRES_ACTIVE_HYBRID_GOAL }

    val HYROX_ON_DEMAND: HyroxOnDemandPolicy = HyroxOnDemandPolicy.REQUIRES_ACTIVE_HYBRID_GOAL

    enum class DoseExclusion { NOT_PRACTICED, DURATION_NOT_ADMISSIBLE, NOT_RELEVANT_TO_GOAL }

    data class ExposureAccount(
        val activityId: String,
        /** Sortie faite, dans le passé. Une sortie incomplète peut rester pratiquée. */
        val practiced: Boolean,
        /** Compte aujourd'hui dans [CoachRecovery.review]. La règle n'est pas changée. */
        val countsInRecovery: Boolean,
        /**
         * Dose de travail complète au sens de [WorkReference], si une cible comparable existe.
         * Null : le moteur ne peut pas le dire (pas de cible, ou endurance sans séries).
         */
        val doseComplete: Boolean?,
        val exclusion: DoseExclusion? = null,
    )

    /**
     * Une randonnée (`sport = hike`) n'entre pas dans le volume démontré de la marche
     * (`sport = walk`). Le Coach ne la compte que si [CoachRecovery.account] le dit
     * pour l'objectif reçu. Aucune des deux règles n'est élargie ici.
     */
    data class HikeReading(
        val activityId: String,
        val countsAsWalkDemonstratedVolume: Boolean,
        val countsForCoachGoal: Boolean?,
    )

    fun hike(pack: Pack, activity: Activity, walkGoal: Goal?, now: Long) = HikeReading(
        activityId = activity.id,
        countsAsWalkDemonstratedVolume = activity.sport == "walk" &&
            activity.at <= now &&
            ActiveDuration.admissibleSeconds(activity) != null,
        countsForCoachGoal = walkGoal?.let { CoachRecovery.account(pack, activity, it, now).countsInRecovery },
    )

    data class LongRunFeed(
        val activityId: String,
        val admissibleSeconds: Long?,
        val continuousDemonstrated: Boolean,
        /** « Couru sans arrêt » posé à la main : continuité déclarée, pas une mesure de plus. */
        val manualContinuousDeclaration: Boolean,
        /** Peut alimenter la base de la sortie longue si c'est la dernière course admissible. */
        val feedsBaseIfLatest: Boolean,
    )

    fun longRunFeed(activity: Activity): LongRunFeed {
        val admissible = if (activity.sport == "run") ActiveDuration.admissibleSeconds(activity) else null
        val manual = activity.effortContinuity == EffortContinuity.CONTINUOUS &&
            activity.sources.any { it.origin == Origin.MANUAL }
        return LongRunFeed(
            activityId = activity.id,
            admissibleSeconds = admissible,
            continuousDemonstrated = ActiveDuration.demonstratesContinuousRun(activity),
            manualContinuousDeclaration = manual,
            feedsBaseIfLatest = admissible != null,
        )
    }

    data class Sheet(
        val refusals: List<Refusal> = emptyList(),
        val duration: DurationAdjustment? = null,
        val steps: List<StepReading> = emptyList(),
        /** Séance HYROX déjà prescrite, lue comme enchaînement. Null hors de ce gabarit. */
        val chain: MultisportContract.MultisportSession? = null,
        /**
         * Minutes [Coach.estimateMinutes] du plan produit.
         * Ce n'est pas la durée d'affichage Experience (`PlanDurations`) : elle n'est pas reconstruite ici.
         */
        val engineEstimateMinutes: Int? = null,
        val hyroxWithoutGoal: Boolean? = null,
        /** Matériel déclaré pour cette séance seulement, pas dans l'inventaire permanent. */
        val oneTimeEquipmentConfirmation: Boolean = false,
        /** Identifiants de matériel hors catalogue : ignorés, ni inventés ni mobilisés. */
        val unknownEquipmentIds: List<String> = emptyList(),
    )

    class Draft {
        private val refusals = mutableListOf<Refusal>()
        var duration: DurationAdjustment? = null
        var hyroxWithoutGoal: Boolean? = null
        var oneTimeEquipmentConfirmation: Boolean = false
        var unknownEquipmentIds: List<String> = emptyList()

        fun refuse(
            code: RefusalCode,
            text: String,
            remedy: Remedy = Remedy.NONE,
            requestedMinutes: Int? = null,
            admissibleMinutes: Int? = null,
            factor: Double? = null,
            referenceAt: Long? = null,
            referenceId: String? = null,
            carriedKg: Double? = null,
        ): String {
            refusals += Refusal(
                code, text, requestedMinutes, admissibleMinutes, factor, referenceAt, referenceId, carriedKg, remedy,
            )
            return text
        }

        fun absorb(sheet: Sheet) {
            refusals += sheet.refusals
            if (duration == null) duration = sheet.duration
            if (hyroxWithoutGoal == null) hyroxWithoutGoal = sheet.hyroxWithoutGoal
            if (unknownEquipmentIds.isEmpty()) unknownEquipmentIds = sheet.unknownEquipmentIds
        }

        fun freeze(plan: Plan? = null): Sheet {
            val engineMinutes = plan?.let { Coach.estimateMinutes(it) }
            val adjusted = duration?.let { current ->
                if (current.engineMinutes == null && engineMinutes != null) current.copy(engineMinutes = engineMinutes) else current
            }
            return Sheet(
                refusals = refusals.toList(),
                duration = adjusted,
                steps = plan?.steps?.map { readStep(it) }.orEmpty(),
                chain = plan?.let { hyroxSession(it) },
                engineEstimateMinutes = engineMinutes,
                hyroxWithoutGoal = hyroxWithoutGoal,
                oneTimeEquipmentConfirmation = oneTimeEquipmentConfirmation,
                unknownEquipmentIds = unknownEquipmentIds,
            )
        }
    }
}
