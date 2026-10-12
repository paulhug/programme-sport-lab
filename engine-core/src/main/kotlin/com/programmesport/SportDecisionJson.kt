package com.programmesport

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Sérialisation des faits exposés à l'Experience (contrat Claude CW-ENGINES-001) :
 * `SessionDecision`, `ProgressionState` et `MultisportProgress.DisciplineSeries` deviennent
 * du JSON stable, régénérable et vérifiable — remplacer les fixtures synthétiques de Claude
 * par des sorties du VRAI moteur. Aucune donnée personnelle : uniquement les faits structurés.
 *
 * Ces types sont des miroirs sérialisables des structures du moteur ; le moteur reste la
 * source de vérité, ce module ne fait que la rendre transportable (aller simple : le
 * retour se fait par les types du moteur, jamais par re-parse de ces JSON).
 */
@Serializable
data class SerializableEvidenceRef(
    val kind: String,
    val id: String,
    val at: Long,
)

@Serializable
data class SerializableDose(
    val sets: Int,
    val reps: Int? = null,
    val seconds: Int? = null,
    val distanceM: Double? = null,
    val loadLabel: String? = null,
    val perSide: Boolean = false,
    val restSeconds: Int? = null,
    val targetRir: Int? = null,
)

@Serializable
data class SerializableDoseDecision(
    val exerciseId: String,
    val target: SerializableDose,
    val baseline: SerializableDose? = null,
    val baselineAt: Long? = null,
    val cause: String,
    val percent: Int? = null,
    val step: Int? = null,
    val gapDays: Int? = null,
    val evidence: List<SerializableEvidenceRef> = emptyList(),
    val confidence: String? = null,
    val confidenceLimitedBy: List<String> = emptyList(),
    val phaseDiscipline: String? = null,
    val phaseOrder: Int? = null,
)

@Serializable
data class SerializableChangeTrigger(
    val trigger: String,
    val effect: String,
)

@Serializable
data class SerializableFeedbackRequest(
    val question: String,
    val exerciseId: String? = null,
    val necessary: Boolean,
)

@Serializable
data class SerializableSessionDecision(
    val planId: String,
    val engine: String,
    val engineVersion: String,
    val decidedAt: Long,
    val inputsDigest: String,
    val doses: List<SerializableDoseDecision>,
    val wouldChange: List<SerializableChangeTrigger>,
    val feedback: List<SerializableFeedbackRequest>,
)

@Serializable
data class SerializableStagnation(
    val lastProgressAt: Long,
    val exposuresSince: Int,
    val evidence: List<String>,
)

@Serializable
data class SerializableProgressionState(
    val goalId: String,
    val phase: String,
    val weekN: Int? = null,
    val weekM: Int? = null,
    val stagnation: SerializableStagnation? = null,
    val explanation: String,
)

@Serializable
data class SerializableDisciplineFact(
    val discipline: String,
    val at: Long,
    val seconds: Long,
    val distanceM: Double? = null,
    val activityId: String,
    val phaseId: String,
)

@Serializable
data class SerializableDisciplineSeries(
    val discipline: String,
    val facts: List<SerializableDisciplineFact>,
    val trend: String,
    val explanation: String,
)

/** Conversion moteur → sérialisable, sans perte et sans invention. */
object SportDecisionJson {
    fun of(decision: SportDecisions.SessionDecision): SerializableSessionDecision = SerializableSessionDecision(
        planId = decision.planId,
        engine = decision.engine,
        engineVersion = decision.engineVersion,
        decidedAt = decision.decidedAt,
        inputsDigest = decision.inputsDigest,
        doses = decision.doses.map { d ->
            SerializableDoseDecision(
                exerciseId = d.exerciseId,
                target = of(d.target),
                baseline = d.baseline?.let(::of),
                baselineAt = d.baselineAt,
                cause = d.cause.name,
                percent = d.percent,
                step = d.step,
                gapDays = d.gapDays,
                evidence = d.evidence.map { SerializableEvidenceRef(it.kind.name, it.id, it.at) },
                confidence = d.confidence?.name,
                confidenceLimitedBy = d.confidenceLimitedBy,
            )
        },
        wouldChange = decision.wouldChange.map { SerializableChangeTrigger(it.trigger, it.effect.name) },
        feedback = decision.feedback.map { SerializableFeedbackRequest(it.question, it.exerciseId, it.necessary) },
    )

    fun ofMultisport(decision: SportDecisions.SessionDecision, session: MultisportContract.MultisportSession): SerializableSessionDecision {
        val byExercise = session.orderedPhases.associateBy { it.step.exercise }
        val base = of(decision)
        return base.copy(
            doses = base.doses.map { d ->
                val phase = byExercise[d.exerciseId]
                if (phase == null) d
                else d.copy(phaseDiscipline = phase.discipline, phaseOrder = phase.order)
            },
        )
    }

    fun of(state: ProgressionStates.ProgressionState): SerializableProgressionState = SerializableProgressionState(
        goalId = state.goalId,
        phase = state.phase.claudeLabel,
        weekN = state.weekN,
        weekM = state.weekM,
        stagnation = state.stagnation?.let { SerializableStagnation(it.lastProgressAt, it.exposuresSince, it.evidence) },
        explanation = state.explanation,
    )

    fun of(series: MultisportProgress.DisciplineSeries): SerializableDisciplineSeries = SerializableDisciplineSeries(
        discipline = series.discipline,
        facts = series.facts.map { SerializableDisciplineFact(it.discipline, it.at, it.seconds, it.distanceM, it.activityId, it.phaseId) },
        trend = series.trend,
        explanation = series.explanation,
    )

    private fun of(dose: SportDecisions.Dose): SerializableDose = SerializableDose(
        sets = dose.sets,
        reps = dose.reps,
        seconds = dose.seconds,
        distanceM = dose.distanceM,
        loadLabel = dose.loadLabel,
        perSide = dose.perSide,
        restSeconds = dose.restSeconds,
        targetRir = dose.targetRir,
    )

    fun encode(value: Any): String = when (value) {
        is SerializableSessionDecision -> Codec.json.encodeToString(kotlinx.serialization.serializer(), value)
        is SerializableProgressionState -> Codec.json.encodeToString(kotlinx.serialization.serializer(), value)
        is SerializableDisciplineSeries -> Codec.json.encodeToString(kotlinx.serialization.serializer(), value)
        else -> throw IllegalArgumentException("Type non sérialisable pour l'Experience : ${value::class.simpleName}")
    }
}
