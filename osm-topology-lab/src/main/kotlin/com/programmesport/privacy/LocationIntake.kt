package com.programmesport.privacy

import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorProgress

/**
 * Admission d'une position avant le guidage. Ne lit pas le GPS, ne démarre pas de service, ne demande pas de permission.
 * Une position absente, périmée ou imprécise ne devient pas une progression.
 */
object LocationIntake {
    enum class Verdict { NO_SESSION, PERMISSION_REVOKED, ABSENT, STALE, UNCERTAIN, ACCEPTED }

    fun verdict(
        session: LocationPolicy.Session,
        permission: LocationPolicy.Permission,
        fix: OutdoorLocationFix?,
        nowElapsedRealtimeNanos: Long,
    ): Verdict {
        if (permission == LocationPolicy.Permission.DENIED) return Verdict.PERMISSION_REVOKED
        if (session == LocationPolicy.Session.NONE) return Verdict.NO_SESSION
        if (fix == null || !fix.valid()) return Verdict.ABSENT
        if (!fix.fresh(nowElapsedRealtimeNanos, OutdoorProgress.MAX_FIX_AGE_MILLIS)) return Verdict.STALE
        val accuracy = fix.accuracyM
        if (permission != LocationPolicy.Permission.PRECISE || accuracy == null || accuracy > OutdoorProgress.MAX_PROGRESS_ACCURACY_M) {
            return Verdict.UNCERTAIN
        }
        return Verdict.ACCEPTED
    }

    /** Après révocation, l'ancienne position ne reste pas affichée. */
    fun retained(
        previous: OutdoorLocationFix?,
        incoming: OutdoorLocationFix?,
        permission: LocationPolicy.Permission,
        nowElapsedRealtimeNanos: Long,
    ): OutdoorLocationFix? {
        if (permission == LocationPolicy.Permission.DENIED) return null
        if (incoming == null) return previous?.takeIf { it.fresh(nowElapsedRealtimeNanos, OutdoorProgress.MAX_FIX_AGE_MILLIS) }
        return OutdoorProgress.acceptedFix(previous, incoming, nowElapsedRealtimeNanos)
    }
}
