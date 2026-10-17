package com.programmesport.outing

import java.time.LocalDate

enum class StatFamily { FOOT, CYCLE, OTHER }

data class PlannedOuting(val sessionId: String, val kind: OutdoorKind, val day: LocalDate)

data class RecordedOuting(val activityId: String, val kind: OutdoorKind, val day: LocalDate, val fingerprint: String?)

sealed interface SessionLink {
    data class SameSession(val sessionId: String) : SessionLink
    data object KindMismatch : SessionLink
    data object Unrelated : SessionLink
}

/** Contrats vers le calendrier et les statistiques. Ne crée pas la séance de l'autre famille. */
object FamilyLink {
    fun statFamily(kind: OutdoorKind): StatFamily = when (kind) {
        OutdoorKind.BIKE, OutdoorKind.MTB -> StatFamily.CYCLE
        OutdoorKind.LONG_DISTANCE -> StatFamily.OTHER
        else -> StatFamily.FOOT
    }

    fun link(planned: PlannedOuting?, recorded: RecordedOuting): SessionLink {
        if (planned == null || planned.day != recorded.day) return SessionLink.Unrelated
        if (planned.kind != recorded.kind) return SessionLink.KindMismatch
        return SessionLink.SameSession(planned.sessionId)
    }

    /** Un GPX déjà importé ne crée pas une deuxième activité. */
    fun alreadyImported(known: Set<String>, fingerprint: String): Boolean = fingerprint in known
}
