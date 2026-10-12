package com.programmesport

/**
 * Profil sportif déclaratif (famille 1, P2) — données que le sportif déclare sur lui-même,
 * strictement séparées des FAITS mesurés du journal.
 *
 * Lois du domaine :
 * - Une donnée non déclarée reste INCONNUE : elle n'est jamais devinée, jamais convertie
 *   en « débutant », en indisponibilité ou en contrainte. Le niveau par discipline n'est
 *   pas déduit de l'âge ni des séances/semaine.
 * - Le niveau déclaratif est une PRÉFÉRENCE DE FORMULATION, pas une capacité prouvée :
 *   il peut orienter les formulations et les filtres de présentation, jamais l'intensité
 *   d'une prescription (qui dépend des références mesurées) ni la charge (qui dépend du
 *   journal et de la récupération).
 * - Les séances/semaine visées sont un VOULU, jamais une dette : le moteur ne crée jamais
 *   de séances de rattrapage pour atteindre le nombre déclaré.
 * - L'âge est transporté, jamais interprété : aucune formule physiologique dérivée de
 *   l'âge (FC max, VMA ajustée) n'est calculée ici.
 */
object AthleteProfile {

    /** Niveau déclaratif par discipline — formulation, jamais une capacité mesurée. */
    enum class DeclaredLevel(val labelFr: String) {
        DISCOVERY("Découverte"),
        REGULAR("Régulier"),
        EXPERIENCED("Expérimenté"),
    }

    data class DisciplineProfile(
        val discipline: String,
        val level: DeclaredLevel?,
        /** Séances par semaine visées pour cette discipline — un voulu, jamais une dette. */
        val targetSessionsPerWeek: Int?,
    )

    data class Profile(
        /** Âge déclaré — transporté, jamais interprété (aucune formule physiologique). */
        val age: Int?,
        val disciplines: List<DisciplineProfile>,
    ) {
        fun levelOf(discipline: String): DeclaredLevel? =
            disciplines.firstOrNull { it.discipline == discipline }?.level

        fun targetSessionsPerWeek(discipline: String): Int? =
            disciplines.firstOrNull { it.discipline == discipline }?.targetSessionsPerWeek

        fun describeFr(discipline: String): String {
            val level = levelOf(discipline)
            val target = targetSessionsPerWeek(discipline)
            val known = disciplines.any { it.discipline == discipline }
            if (!known) return "Profil $discipline non déclaré : aucune supposition de niveau, aucune contrainte dérivée."
            return buildString {
                if (level != null) append("Niveau déclaré : ${level.labelFr}.")
                else append("Niveau non déclaré.")
                if (target != null) append(" Objectif personnel : $target séance(s)/semaine (un voulu, jamais une dette).")
                else append(" Rythme hebdomadaire non déclaré.")
                append(" Ces déclarations orientent la formulation, jamais l'intensité (références mesurées) ni la charge (journal et récupération).")
            }
        }
    }

    /**
     * Construit le profil avec validation prudente : valeurs invalides (âge négatif,
     * séances/semaine nulles, discipline inconnue du pack) refusées avec la raison —
     * jamais silencieusement corrigées ni interprétées.
     */
    fun of(
        pack: Pack,
        age: Int?,
        disciplines: List<DisciplineProfile>,
    ): Pair<Profile?, List<String>> {
        val errors = mutableListOf<String>()
        if (age != null && age < 0) errors += "Âge déclaré invalide : $age. Aucun profil construit sur une valeur impossible."
        val known = pack.sports.map { it.id }.toSet()
        val seen = mutableSetOf<String>()
        val cleaned = mutableListOf<DisciplineProfile>()
        disciplines.forEach { d ->
            if (d.discipline !in known) {
                errors += "Discipline déclarée inconnue du pack : ${d.discipline}. Aucune supposition ajoutée."
                return@forEach
            }
            if (!seen.add(d.discipline)) {
                errors += "Discipline déclarée en double : ${d.discipline}. Une seule entrée par discipline."
                return@forEach
            }
            if (d.targetSessionsPerWeek != null && d.targetSessionsPerWeek <= 0) {
                errors += "Séances/semaine déclarées invalides pour ${d.discipline} : ${d.targetSessionsPerWeek}. Zéro ou négatif n'est pas un rythme."
                return@forEach
            }
            cleaned += d
        }
        if (errors.isNotEmpty()) return null to errors
        return Profile(age, cleaned) to emptyList()
    }

    /**
     * Le profil déclaratif ne crée JAMAIS de séance, jamais de dette : cette fonction
     * expose seulement les faits déclaratifs exploitables pour la formulation — ici,
     * l'écart entre le rythme visé et le rythme réellement observé, DIT comme un constat,
     * jamais comme un rattrapage à effectuer.
     */
    fun declaredVsObserved(
        profile: Profile,
        input: Input,
        now: Long,
    ): List<String> {
        val week = 7L * 86_400_000L
        return profile.disciplines.map { d ->
            val observed = input.activities.count { a ->
                a.state == ActivityState.COMPLETED && a.at <= now && now - a.at <= week && a.sport == d.discipline
            }
            val target = d.targetSessionsPerWeek
            when {
                target == null -> "${d.discipline} : rythme visé non déclaré ; $observed séance(s) observée(s) sur 7 jours (constat, aucune action dérivée)."
                observed < target -> "${d.discipline} : $observed séance(s) observée(s) sur 7 jours pour un rythme visé de $target — constat seul, aucune séance de rattrapage n'est créée ni suggérée comme dette."
                else -> "${d.discipline} : $observed séance(s) observée(s) sur 7 jours, rythme visé de $target atteint ou dépassé (constat, aucune action dérivée)."
            }
        }
    }
}
