package com.programmesport

/**
 * FAMILLE 11 ← FAMILLES 7/10/13/15 — pont en lecture seule.
 *
 * Constat de complétude (vérifié ligne à ligne) : les 21 moteurs Assistant (héritage
 * Work/Claude, cycles 0.3x) ne référencent AUCUN des moteurs des familles 7, 10, 13
 * et 15 livrés par Mistral Lab — l'assistant ne peut donc ni citer les statistiques du
 * journal sportif, ni l'avis de récupération, ni l'état du calendrier, ni l'intégrité
 * des sauvegardes.
 *
 * Ce pont ne modifie AUCUN moteur Assistant historique (frontière) : il produit des
 * lignes de faits au même format que `AssistantSelectedContext.Evidence`, que
 * l'orchestrateur peut joindre à un contexte sans réécriture. Règles :
 * - lecture seule, aucun état, aucune écriture ;
 * - chaque ligne cite sa source et ses limites (inconnu ≠ zéro, estimation dite) ;
 * - absence de données = ligne explicite d'absence, jamais une invention.
 */
object AssistantSportBridges {

    data class BridgeFact(
        /** Identifiant stable du pont, citable dans un garde-fou. */
        val id: String,
        val label: String,
        val facts: List<String>,
    )

    /** Statistiques et journal (famille 13) — volumes, records, prévu/réalisé. */
    fun journalFacts(world: AssistantWorld): BridgeFact {
        val report = SportHistory.report(world.input, world.now, world.zone)
        val facts = mutableListOf<String>()
        facts += "Journal sportif : ${report.entries} activité(s) comptée(s) — annulées et futures exclues, doublons d'identité fusionnés."
        report.totalsBySport.forEach { v ->
            val sportLabel = ContextLabels.sport(v.sport).replaceFirstChar { it.uppercase(java.util.Locale.FRANCE) }
            facts += "$sportLabel : ${v.sessions} séance(s) terminée(s)" + (if (v.partialSessions > 0) ", ${v.partialSessions} partielle(s) (faits conservés, non comptées comme terminées)" else "") +
                (v.durationMinutes?.let { ", ${it} min" } ?: ", durée inconnue (jamais zéro)") +
                (v.distanceKm?.let { ", ${number(it)} km" } ?: "") +
                (v.tonnageKg?.let { ", ${number(it)} kg soulevés (séries de travail chargées)" } ?: "")
        }
        report.records.take(5).forEach { r ->
            facts += "Record : ${r.exercise} · ${r.metric} = ${number(r.value)} ${r.unit} (fait validé, ${r.provenance})."
        }
        val late = report.plannedVsActual.count { it.status == "En retard sur la planification" }
        if (late > 0) facts += "$late séance(s) planifiée(s) dont la date est passée sans réalisation constatée — constat seul, aucun rattrapage inventé."
        report.coverage.incompleteData.take(3).forEach { facts += it }
        return BridgeFact("sport_journal", "Journal sportif", facts)
    }

    /** Récupération (famille 7) — charge, signaux, recommandations, jamais un diagnostic. */
    fun recoveryFacts(world: AssistantWorld): BridgeFact {
        val report = RecoveryAdvisor.review(world.input, null, world.observations, world.now, world.zone)
        val facts = mutableListOf<String>()
        facts += "Charge 7 jours : ${report.recentLoad.sessions7d} séance(s), ${report.recentLoad.minutes7d} min dont ${report.recentLoad.hard7d} difficile(s)."
        val ratio = report.recentLoad.acuteChronicRatio
        facts += if (ratio != null)
            "Rapport de charge aigu/chronique : ${"%.2f".format(ratio)} — indicateur calculé, pas un état physiologique mesuré."
        else
            "Rapport de charge aigu/chronique non affirme : historique insuffisant (moins de 60 minutes sur 28 jours)."
        report.signals.forEach { s -> facts += s.statement }
        report.perceived?.let { facts += it.statement }
        report.recommendations.forEach { r ->
            facts += "Recommandation (${r.kind}) : ${r.headline} — ${r.suggestion} Confiance : ${r.confidence}"
        }
        facts += "Cet avis n'est pas un diagnostic médical : aucune blessure n'est détectée, aucune valeur n'est certaine."
        return BridgeFact("sport_recovery", "Récupération", facts)
    }

    /** Calendrier (famille 10) — uniquement des PROPOSITIONS, jamais un agenda imposé. */
    fun calendarFacts(world: AssistantWorld, planned: List<TrainingCalendar.PlannedSession>): BridgeFact {
        val facts = mutableListOf<String>()
        if (planned.isEmpty()) {
            facts += "Aucune séance planifiée transmise au pont : rien n'est inventé pour l'assistant."
            return BridgeFact("sport_calendar", "Calendrier", facts)
        }
        val report = TrainingCalendar.schedule(
            planned, TrainingCalendar.Availability(emptyMap()), world.zone, 28,
        )
        facts += "Calendrier : ${report.sessions.size} proposition(s) — ce ne sont pas des séances imposées ; aucune date n'est une dette."
        report.sessions.take(5).forEach { s ->
            facts += "${s.title} · ${java.time.Instant.ofEpochMilli(s.at).atZone(world.zone).toLocalDate()} · ${s.minutes} min · charge ${s.load}${if (s.hardWork) " (difficile)" else ""}."
        }
        report.weeks.firstOrNull()?.let { w ->
            facts += "Semaine : ${w.hardCount} séance(s) difficile(s), ${w.minutes} min. ${w.loadVerdict}"
        }
        report.conflicts.take(3).forEach { facts += it }
        report.unknowns.take(3).forEach { facts += it }
        return BridgeFact("sport_calendar", "Calendrier", facts)
    }

    /** Sauvegardes et intégrité (famille 15) — état de la dernière vérification, si fournie. */
    fun dataGuardFacts(lastVerify: DataGuard.IntegrityReport?, entriesCount: Int): BridgeFact {
        val facts = mutableListOf<String>()
        if (lastVerify == null) {
            facts += "Aucune vérification de sauvegarde transmise : aucune affirmation d'intégrité sans preuve."
        } else {
            facts += if (lastVerify.valid) "Dernière sauvegarde vérifiée : structure et intégrité validées (schéma ${lastVerify.schema})."
            else "Dernière sauvegarde vérifiée : REFUSÉE — ${lastVerify.errors.firstOrNull() ?: "raison inconnue"}. Les données locales n'ont pas été modifiées."
        }
        facts += "Journal : $entriesCount entrée(s). Les données restent locales ; aucun envoi, aucune télémétrie."
        return BridgeFact("sport_dataguard", "Données et sauvegardes", facts)
    }

    /** Tous les faits sportifs prêts à joindre — l'orchestrateur choisit, le pont n'impose rien. */
    fun allFacts(world: AssistantWorld, planned: List<TrainingCalendar.PlannedSession> = emptyList(),
                 lastVerify: DataGuard.IntegrityReport? = null): List<BridgeFact> =
        listOf(
            journalFacts(world),
            recoveryFacts(world),
            calendarFacts(world, planned),
            dataGuardFacts(lastVerify, world.input.activities.size),
        )
}
