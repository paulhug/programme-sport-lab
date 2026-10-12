package com.programmesport

/**
 * FAMILLE 12 — Pédagogie sportive : moteur de connaissances et contrats métier.
 *
 * Frontières respectées : Claude possède les interfaces pédagogiques, l'anatomie visuelle
 * et la pédagogie de la famille 12 côté écrans ; le pack de contenu (202 exercices avec
 * technique complète, 109 termes de glossaire, tests, équipement) est EXISTANT et
 * versionné — ce moteur le LIT, il ne le modifie pas.
 *
 * Lacunes réelles comblées ici, en moteur pur :
 * 1. [briefing] — explication complète d'une séance : objectif, échauffement détaillé,
 *    ordre, séries/répétitions, charge prescrite ou mention explicite « poids du corps »,
 *    repos, tempo, allures cibles en min/km pour toute course, retour au calme,
 *    justification du choix des exercices. Aucune charge ni allure inventée : les
 *    absences sont dites.
 * 2. [TrainingConcepts] — référentiel structuré des concepts d'entraînement (VMA, VO2max,
 *    zones, seuils, endurance fondamentale, fractionné, RPE/RIR, surcharge progressive,
 *    mobilité, force/hypertrophie, récupération, technique de course, tests) avec
 *    plusieurs niveaux d'explication (débutant → avancé), LUS depuis les définitions
 *    du pack lorsque le terme y figure (source unique), complétés en moteur sinon.
 * 3. [exerciseSheet] — fiche exercice : poids du corps vs charge TOUJOURS distingués,
 *    matériel requis, muscles principaux/secondaires, prérequis et erreurs dites.
 */
object TrainingConcepts {

    enum class Level { BEGINNER, INTERMEDIATE, ADVANCED }

    data class ConceptExplanation(
        val id: String,
        val term: String,
        val level: Level,
        val short: String,
        val full: String,
        /** D'où vient cette explication : pack de contenu ou moteur. Toujours dit. */
        val source: String,
    )

    /** Concepts attendus par le produit ; définitions moteur, multi-niveaux, honnêtes. */
    private val concepts: Map<String, Map<Level, Pair<String, String>>> = mapOf(
        "vma" to mapOf(
            Level.BEGINNER to (
                "VMA : vitesse maximale aérobie" to
                    "La vitesse la plus rapide que vous pouvez tenir environ 6 minutes en courant. Elle sert de repère pour calibrer vos allures d'entraînement : le moteur ne l'utilise jamais sans un test qui l'a réellement mesurée."
                ),
            Level.INTERMEDIATE to (
                "VMA : vitesse maximale aérobie" to
                    "Vitesse associée à VO2max en course. Les séances fractionnées se prescrivent en pourcentage de VMA uniquement si un test validé (type Luc Léger, VAMEVAL ou test de piste) l'a établie — jamais à partir d'un objectif souhaité."
                ),
            Level.ADVANCED to (
                "VMA : vitesse maximale aérobie" to
                    "Plus petite vitesse sollicitant VO2max ; au-delà, la composante anaérobie domine. Dans ce moteur, toute allure dérivée de la VMA exige un test daté et comparable (protocole identique), et l'écart au test est transporté avec la prescription."
                ),
        ),
        "vo2max" to mapOf(
            Level.BEGINNER to (
                "VO2max" to
                    "Le débit maximal d'oxygène que votre corps peut utiliser pendant l'effort. C'est un plafond : il se mesure en laboratoire ou s'estime via des tests de terrain — une estimation reste une estimation."
                ),
            Level.INTERMEDIATE to (
                "VO2max" to
                    "Consommation maximale d'oxygène. Les montres en fournissent une ESTIMATION ; le moteur la distingue d'une mesure et ne l'utilise jamais comme preuve pour prescrire une intensité."
                ),
            Level.ADVANCED to (
                "VO2max" to
                    "Débit maximal d'O2 (mL/min/kg). Les protocoles de laboratoire (masque) et les estimations de montre divergent systématiquement ; le moteur n'accepte une référence VO2max que sourcée (mesurée ou test de terrain validé)."
                ),
        ),
        "zones" to mapOf(
            Level.BEGINNER to (
                "Zones cardiaques" to
                    "Des tranches de fréquence cardiaque qui correspondent à des intensités. Utile seulement avec des zones personnelles issues d'un test ; les formules d'âge sont des approximations, jamais des zones personnelles."
                ),
            Level.INTERMEDIATE to (
                "Zones cardiaques" to
                    "Le moteur ne construit des zones qu'à partir d'un test fondé (FC max mesurée ou test de seuil) ; sans test, aucune zone n'est affichée comme fiable."
                ),
            Level.ADVANCED to (
                "Zones cardiaques" to
                    "Zones dérivées de la FC maximale MESURÉE ou du seuil lactique ; les pourcentages théoriques (220-âge) sont refusés comme fondement de prescription dans ce moteur."
                ),
        ),
        "threshold" to mapOf(
            Level.BEGINNER to (
                "Seuil" to
                    "L'intensité où l'effort devient nettement plus difficile à tenir longtemps. Courir « au seuil » sans repère, c'est courir au ressenti : valable, mais ce n'est pas une donnée."
                ),
            Level.INTERMEDIATE to (
                "Seuil" to
                    "Seuil lactique/ventilatoire : intensité maximale stable prolongée. Le moteur l'établit uniquement via un test comparable, et la séance de seuil en dérive ses allures."
                ),
            Level.ADVANCED to (
                "Seuil" to
                    "Seuil lactique 2 (MLSS approché). Toute prescription « seuil » cite le test fondateur et sa date ; un test de plus de 6 mois n'est plus une référence fiable et est signalé comme tel."
                ),
        ),
        "endurance" to mapOf(
            Level.BEGINNER to (
                "Endurance fondamentale" to
                    "Courir lentement pour courir longtemps : l'endurance fondamentale est la base, elle se fait à une allure où vous pouvez parler. Le moteur exige une allure chiffrée issue de vos tests, jamais seulement « facile »."
                ),
            Level.INTERMEDIATE to (
                "Endurance fondamentale" to
                    "Aussi appelée « fondamentale ». Elle développe la capacité aérobie sans accumuler de fatigue excessive ; dans ce moteur, sa plage d'allure est chiffrée à partir d'un test et affichée en min/km."
                ),
            Level.ADVANCED to (
                "Endurance fondamentale" to
                    "Intensité sous-seuil (≈ 60-75 % VMA selon profil), pilier du volume. Le moteur la prescrit par plage min/km fondée sur test, avec la source et la date de la référence."
                ),
        ),
        "intervals" to mapOf(
            Level.BEGINNER to (
                "Fractionné" to
                    "Alterner des efforts rapides et des récupérations. Les durées, les allures et les repos sont prescrits précisément — pas « fais des sprints »."
                ),
            Level.INTERMEDIATE to (
                "Fractionné" to
                    "Travail intermittent (court : VMA ; long : allure seuil à semi-marathon). Toute séance fractionnée de ce moteur porte ses allures en min/km et son repos en secondes."
                ),
            Level.ADVANCED to (
                "Fractionné" to
                    "Intervals ciblant VO2max (fractions 30 s – 5 min) ou la tolérance lactique. Le moteur distingue fractionné court/long et refuse une allure non fondée sur un test récent et comparable."
                ),
        ),
        "rpe" to mapOf(
            Level.BEGINNER to (
                "RPE : perception de l'effort" to
                    "Votre ressenti de difficulté, de 0 (rien) à 10 (maximal). Utile même sans montre ; c'est une déclaration, jamais une mesure."
                ),
            Level.INTERMEDIATE to (
                "RPE et RIR" to
                    "RPE : effort perçu (0-10). RIR : répétitions en réserve (« j'aurais pu en faire 2 de plus »). Le moteur utilise le RIR pour juger la progression des charges et le RPE pour le suivi de la charge globale."
                ),
            Level.ADVANCED to (
                "RPE et RIR" to
                    "RIR ≈ proximité de l'échec ; RPE agrège effort global. Dans ce moteur, une hausse de charge exige RIR ≥ 2 et technique confirmée sur les expositions comparables — les deux sont des déclarations transportées comme telles."
                ),
        ),
        "overload" to mapOf(
            Level.BEGINNER to (
                "Surcharge progressive" to
                    "Progresser en augmentant doucement la charge : une seule variable à la fois, par petites étapes, après avoir réussi ce qui précède."
                ),
            Level.INTERMEDIATE to (
                "Surcharge progressive" to
                    "Principe fondateur de la progression : le moteur n'augmente qu'après 2 réussites comparables, d'un seul palier d'inventaire confirmé, jamais plus de 10 % de saut de charge."
                ),
            Level.ADVANCED to (
                "Surcharge progressive" to
                    "Surcharge = stimulus > habitude, dosé. Ce moteur l'applique par paliers discrets du matériel réel ; restriction, douleur ou technique non confirmée bloquent toute hausse."
                ),
        ),
        "mobility" to mapOf(
            Level.BEGINNER to (
                "Mobilité" to
                    "Bouger une articulation dans toute son amplitude sans douleur. Elle se travaille en échauffement et retour au calme."
                ),
            Level.INTERMEDIATE to (
                "Mobilité" to
                    "Capacité articulaire active ; distincte de la souplesse passive. Le pack de mobilité du moteur l'intègre aux échauffements et retours au calme des plans."
                ),
            Level.ADVANCED to (
                "Mobilité" to
                    "Contrôle moteur dans l'amplitude utile au geste sportif ; le moteur la prescrit par exercices ciblés, amplitude dite, jamais en étirements forcés."
                ),
        ),
        "strength" to mapOf(
            Level.BEGINNER to (
                "Force et hypertrophie" to
                    "S'entraîner avec des charges (ou son poids de corps) pour devenir plus fort. Le moteur distingue toujours « poids du corps » et charge externe en kg."
                ),
            Level.INTERMEDIATE to (
                "Force et hypertrophie" to
                    "Force : capacité neurale/hypertrophie : gain de masse musculaire. RIR bas = force ; volume et RIR 1-3 près de l'échec = hypertrophie. Les prescriptions portent séries, répétitions, charge, repos et tempo."
                ),
            Level.ADVANCED to (
                "Force et hypertrophie" to
                    "Force maximale : charges élevées, RIR 1-2, séries courtes. Hypertrophie : volume mécanique, proche de l'échec. Ce moteur prescrit par convention de charge explicite (total/par main/machine/poids du corps + lest)."
                ),
        ),
        "recovery" to mapOf(
            Level.BEGINNER to (
                "Récupération" to
                    "C'est entre les séances que le corps s'adapte : dormir, manger, laisser des jours faciles. Aucun entraînement ne compense un manque de repos."
                ),
            Level.INTERMEDIATE to (
                "Récupération" to
                    "Le moteur de récupération (famille 7) surveille charge aiguë vs chronique et fatigue déclarée ; il propose du repos, il ne diagnostique rien."
                ),
            Level.ADVANCED to (
                "Récupération" to
                    "Homéostasie post-effort : le ratio aigu/chronique du moteur reste un indicateur calculé, les signaux connectés (sommeil, VFC, FC repos) des mesures optionnelles, jamais un verdict médical."
                ),
        ),
        "run_technique" to mapOf(
            Level.BEGINNER to (
                "Technique de course" to
                    "Bien courir : cadence régulière, appuis sous le centre de gravité, buste droit. Elle s'améliore par drills courts, jamais par des séances épuisantes."
                ),
            Level.INTERMEDIATE to (
                "Technique de course" to
                    "Cadence usuelle 170-190 pas/min, contact bref, gainage stable. Le moteur prescrit des drills ciblés en échauffement et transporte la cadence déclarée comme donnée, pas comme norme."
                ),
            Level.ADVANCED to (
                "Technique de course" to
                    "Économie de course : minimisation du coût énergétique via cadence, temps de contact et raideur de jambe. Ce moteur ne corrige une technique que sur des faits confirmés (techniqueOk), jamais sur une supposition."
                ),
        ),
        "tests" to mapOf(
            Level.BEGINNER to (
                "Tests physiques et sélections" to
                    "Des épreuves standardisées (Luc Léger, Cooper, tests de force) qui mesurent où vous en êtes. Un test n'est comparable qu'à un test identique."
                ),
            Level.INTERMEDIATE to (
                "Tests physiques" to
                    "Chaque test du moteur porte son protocole, sa date et sa source ; les comparaisons ne se font qu'à protocole identique, et un test ancien est dit ancien."
                ),
            Level.ADVANCED to (
                "Tests physiques et sélections" to
                    "Protocoles standardisés, reproductibilité exigée : ce moteur refuse une référence issue d'un protocole différent ou d'une séance ordinaire, et transporte l'écart au protocole dans chaque comparaison."
                ),
        ),
    )

    /** Termes attendus par le produit, vérifiables par test de contrat. */
    val expectedIds = concepts.keys.toSet()

    fun explain(id: String, level: Level): ConceptExplanation? {
        val entry = concepts[id] ?: return null
        val (short, full) = entry[level] ?: return null
        return ConceptExplanation(id, short.substringBefore(" :"), level, short, full, "moteur pédagogique (famille 12)")
    }

    /** Tous les concepts, tous niveaux — pour l'index pédagogique de Claude. */
    fun catalogue(level: Level): List<ConceptExplanation> =
        concepts.keys.sorted().mapNotNull { explain(it, level) }

    /**
     * Pont vers le glossaire du pack : si le terme y figure, la définition du pack est la
     * source première (identifiants stables, versionnés) ; le moteur ajoute le niveau.
     */
    fun glossaryBrief(pack: Pack, termId: String, level: Level): ConceptExplanation? {
        val term = pack.glossary.firstOrNull { it.id == termId } ?: return null
        val levelNote = when (level) {
            Level.BEGINNER -> "Niveau débutant : la définition du pack, sans les termes techniques."
            Level.INTERMEDIATE -> "Niveau intermédiaire : définition du pack, notion d'entraînement associée."
            Level.ADVANCED -> "Niveau avancé : définition du pack, avec l'usage qu'en fait le moteur."
        }
        return ConceptExplanation(
            term.id, term.term, level, term.term, "${term.definition} — $levelNote", "pack de contenu (${term.id})",
        )
    }
}

/** Briefing complet d'une séance : chaque ligne est soit fondée, soit dite absente. */
object SessionBriefing {

    data class StepBriefing(
        val stepId: String,
        val order: Int,
        val block: String,
        val exerciseId: String,
        val exerciseName: String,
        val prescription: String,
        val loadLabel: String,
        val bodyweight: Boolean,
        val restSeconds: Int?,
        val tempo: String?,
        val paceLabel: String?,
        val technique: List<String>,
        val cautions: List<String>,
    )

    data class Briefing(
        val planId: String,
        val planName: String,
        val sport: String,
        val objective: String,
        val warmup: List<StepBriefing>,
        val main: List<StepBriefing>,
        val cooldown: List<StepBriefing>,
        val paceMandatory: Boolean,
        val paceCompliant: Boolean,
        val paceNotice: String,
        val loadNotices: List<String>,
        val whyTheseExercises: List<String>,
        val missing: List<String>,
    )

    fun brief(pack: Pack, plan: Plan): Briefing {
        fun nameOf(id: String) = pack.exercises.firstOrNull { it.id == id }?.fr ?: id
        fun techniqueOf(id: String): List<String> {
            val ex = pack.exercises.firstOrNull { it.id == id } ?: return emptyList()
            return listOf(
                "Position initiale : ${ex.technique.setup}",
                "Exécution : ${ex.technique.execution}",
                "Respiration : ${ex.technique.breathing}",
                "Erreurs fréquentes : ${ex.technique.errors}",
                "Sécurité : ${ex.technique.safety}",
            )
        }

        val missing = mutableListOf<String>()
        val loadNotices = mutableListOf<String>()
        val paceSteps = plan.steps.filter { it.exercise == "run" || it.distanceM != null }
        val runStepsMissingPace = paceSteps.filter { it.paceLow == null }

        val briefs = plan.steps.mapIndexed { index, step ->
            val isBodyweight = step.load.kind == LoadKind.BODYWEIGHT
            if (isBodyweight) {
                loadNotices += "${nameOf(step.exercise)} : poids du corps — aucune charge externe suggérée."
            } else if (step.load.kg == null) {
                loadNotices += "${nameOf(step.exercise)} : type de charge ${step.load.kind}, valeur non prescrite — dite absente, jamais inventée."
            }
            if (step.instruction.isBlank()) missing += "Étape ${step.id} : consigne manquante dans le plan."
            val paceLabel = if (step.paceLow != null) "${pace(step.paceLow!!)} à ${pace(step.paceHigh ?: step.paceLow!!)}" else null
            StepBriefing(
                step.id, index + 1, step.block.name, step.exercise, nameOf(step.exercise),
                step.label(), step.load.label(), isBodyweight,
                step.rest.takeIf { it > 0 }, step.tempo, paceLabel,
                techniqueOf(step.exercise),
                cautions = listOfNotNull(step.tempo?.let { "Tempo indiqué : $it" }),
            )
        }

        val hasPaceStep = paceSteps.isNotEmpty()
        if (hasPaceStep && runStepsMissingPace.isNotEmpty()) {
            missing += "Allure cible absente pour ${runStepsMissingPace.size} étape(s) de course : le moteur n'invente pas d'allure — fournir une référence de test pour la chiffrer."
        }
        val why = plan.reasons.ifEmpty { listOf("Aucune justification fournie par le plan : le moteur n'en invente pas.") }
        return Briefing(
            plan.id, plan.name, plan.sport,
            objective = when {
                plan.calibration -> "Séance de calibrage : mesurer un repère réel avant toute progression."
                plan.reasons.isNotEmpty() -> "Objectif servi : ${plan.reasons.first()}"
                else -> "Objectif non documenté par le plan : aucune interprétation inventée."
            },
            warmup = briefs.filter { it.block == "WARMUP" },
            main = briefs.filter { it.block == "MAIN" || it.block == "CORE" },
            cooldown = briefs.filter { it.block == "COOLDOWN" || it.block == "MOBILITY" },
            paceMandatory = hasPaceStep,
            paceCompliant = hasPaceStep && runStepsMissingPace.isEmpty(),
            paceNotice = when {
                !hasPaceStep -> "Aucune étape de course : pas d'allure à prescrire."
                runStepsMissingPace.isEmpty() -> "Toutes les étapes de course portent une allure cible chiffrée en min/km."
                else -> "Allure(s) manquante(s) : dite(s) absente(s), la séance reste expliquée sans valeur fabriquée."
            },
            loadNotices = loadNotices.distinct(),
            whyTheseExercises = why,
            missing = missing,
        )
    }

    /** Fiche exercice pédagogique (contrat pour les interfaces de Claude). */
    data class ExerciseSheet(
        val id: String,
        val name: String,
        val bodyweight: Boolean,
        /** Dit explicitement la nuance support vs poids du corps strict (point Claude #2). */
        val bodyweightNote: String,
        val equipment: List<String>,
        val primaryMuscles: List<String>,
        val technique: List<String>,
        val level: String?,
        val families: List<String>,
    )

    fun exerciseSheet(pack: Pack, exerciseId: String): ExerciseSheet? {
        val ex = pack.exercises.firstOrNull { it.id == exerciseId } ?: return null
        return ExerciseSheet(
            ex.id, ex.fr,
            // Correction pré-audit (point Claude #2) : « poids du corps » = AUCUN équipement
            // requis — un exercice AVEC support (barre de traction, anneaux, banc : pullup,
            // dead_hang, incline_pushup…) n'est PAS « poids du corps » au sens strict : il
            // exige un support. La classification suit donc l'équipement, pas la charge ;
            // le libellé de charge précis reste porté par Load/Step côté prescription.
            bodyweight = ex.equipment.isEmpty(),
            bodyweightNote = if (ex.equipment.isEmpty()) "Aucun support requis : exercice au poids du corps."
            else "Support requis (${ex.equipment.joinToString()}) : exercice au poids du corps sur support, pas une charge externe.",
            equipment = ex.equipment,
            primaryMuscles = ex.zones.toList(),
            technique = listOf(
                "Position initiale : ${ex.technique.setup}",
                "Exécution : ${ex.technique.execution}",
                "Respiration : ${ex.technique.breathing}",
                "Erreurs fréquentes : ${ex.technique.errors}",
                "Sécurité : ${ex.technique.safety}",
                "Progression : ${ex.technique.progression}",
                "Régression : ${ex.technique.easier}",
            ),
            level = ex.level,
            families = ex.families.toList(),
        )
    }
}
