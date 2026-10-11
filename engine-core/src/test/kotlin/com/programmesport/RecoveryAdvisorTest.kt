package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

/**
 * FAMILLE 7 — contre-tests du moteur de récupération.
 * Absence de données physiologiques, fatigue élevée, activités rapprochées, historique
 * insuffisant, douleur préoccupante, adaptation de charge, explicabilité.
 */
class RecoveryAdvisorTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun activity(
        id: String,
        at: Long,
        duration: Long? = 3600,
        rpe: Double? = 8.0,
        sport: String = "run",
    ) = Activity(id, sport, at, "Europe/Paris", duration = duration, rpe = rpe,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)))

    private fun input(vararg activities: Activity, pain: List<Pain> = emptyList()) =
        Input(activities.toList(), emptyList(), pain, emptyList(), Settings())

    private fun observation(metric: String, value: Double, at: Long, unit: String = "h") =
        Observation("o-$metric-$at", metric, value, unit, at, "Europe/Paris",
            Source(Origin.MEASURED, "montre", at = at))

    @Test
    fun `aucune montre, aucune donnee - le moteur fonctionne sur la charge seule`() {
        val r = RecoveryAdvisor.review(input(), null, emptyList(), now, zone)
        assertTrue("l'absence est dite", r.dataHonesty.any { it.contains("inconnu") || it.contains("absence") })
        assertTrue("aucun diagnostic", r.explanation.contains("pas un dispositif de diagnostic"))
        assertTrue(r.recommendations.isNotEmpty())
    }

    @Test
    fun `fatigue declaree elevee avec historique insuffisant - intensite reduite proposee`() {
        val r = RecoveryAdvisor.review(
            input(activity("a1", now - day)),
            RecoveryAdvisor.PerceivedState(fatigue1to10 = 9, at = now - 3_600_000),
            emptyList(), now, zone,
        )
        assertTrue(r.recommendations.any { it.kind == RecoveryAdvisor.RecommendationKind.REDUCE_INTENSITY })
        assertTrue(r.dataHonesty.any { it.contains("insuffisant") })
    }

    @Test
    fun `surcharge aigue-chronique plus fatigue - volume reduit, deux signaux cites`() {
        val acts = (1..4).map { activity("a$it", now - it * day, duration = 7200) }
        val r = RecoveryAdvisor.review(
            input(*acts.toTypedArray()),
            RecoveryAdvisor.PerceivedState(fatigue1to10 = 8, at = now - 3_600_000),
            emptyList(), now, zone,
        )
        val rec = r.recommendations.first { it.kind == RecoveryAdvisor.RecommendationKind.REDUCE_VOLUME }
        assertTrue(rec.suggestion.contains("réduire le volume"))
        assertTrue(rec.confidence.contains("concordan"))
        assertTrue(r.warnings.any { it.contains("aigu/chronique") })
    }

    @Test
    fun `seances difficiles rapprochees - jour de recuperation propose`() {
        val acts = listOf(
            activity("a1", now - 12 * 3_600_000L, rpe = 9.0),
            activity("a2", now - 30 * 3_600_000L, rpe = 8.0),
        )
        val r = RecoveryAdvisor.review(input(*acts.toTypedArray()), null, emptyList(), now, zone)
        assertTrue(r.recommendations.any { it.kind == RecoveryAdvisor.RecommendationKind.REST_DAY })
    }

    @Test
    fun `donnees physiologiques - disponibles, anciennes, absentes, distinguees`() {
        val obs = listOf(
            observation("sleep", 7.5, now - 6 * 3_600_000L),
            observation("hrv", 60.0, now - 10 * day, unit = "ms"),
        )
        val r = RecoveryAdvisor.review(input(), null, obs, now, zone)
        val sleep = r.signals.first { it.metric == "sleep" }
        assertEquals(RecoveryAdvisor.DataState.AVAILABLE, sleep.state)
        val hrv = r.signals.first { it.metric == "hrv" }
        assertEquals(RecoveryAdvisor.DataState.STALE, hrv.state)
        assertTrue("l'absence de FC repos est dite", r.dataHonesty.any { it.contains("FC de repos") })
    }

    @Test
    fun `douleur preoccupante - suspension et avis medical, jamais un diagnostic`() {
        val pain = Pain("p1", "genou", "droit", 7, now, "run", emptySet(), redFlag = true, status = "active")
        val r = RecoveryAdvisor.review(input(pain = listOf(pain)), null, emptyList(), now, zone)
        val rec = r.recommendations.first { it.kind == RecoveryAdvisor.RecommendationKind.SUSPEND_AND_MEDICAL }
        assertTrue(rec.suggestion.contains("avis médical"))
        assertTrue(rec.suggestion.contains("pas un diagnostic"))
        assertTrue(r.warnings.isNotEmpty())
    }

    @Test
    fun `fatigue declaree hors bornes refusee`() {
        try {
            RecoveryAdvisor.review(input(), RecoveryAdvisor.PerceivedState(fatigue1to10 = 11, at = now), emptyList(), now, zone)
            fail("fatigue 11/10 refusée")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("bornes"))
        }
    }

    @Test
    fun `charge normale - poursuivre, mais l'absence de preuve de fraicheur est dite`() {
        val acts = (1..4).map { activity("a$it", now - it * 2 * day, rpe = 5.0, duration = 3600) }
        val r = RecoveryAdvisor.review(input(*acts.toTypedArray()), null, emptyList(), now, zone)
        val keep = r.recommendations.first { it.kind == RecoveryAdvisor.RecommendationKind.KEEP }
        assertTrue(keep.confidence.contains("pas une preuve de fraîcheur"))
    }

    @Test
    fun `activites importees et annulees - charge calculee sur le compte reel`() {
        val imported = activity("imp", now - day).copy(
            sources = listOf(Source(Origin.IMPORTED, "Samsung Health", at = now - day)),
        )
        val cancelled = activity("c1", now - 2 * day, rpe = 9.0).copy(state = ActivityState.CANCELLED)
        val r = RecoveryAdvisor.review(input(imported, cancelled), null, emptyList(), now, zone)
        assertEquals("l'import compte, l'annulée non", 1, r.recentLoad.sessions7d)
    }

    @Test
    fun `explicabilite - chaque recommandation cite ses faits`() {
        val acts = (1..4).map { activity("a$it", now - it * day, duration = 7200) }
        val r = RecoveryAdvisor.review(
            input(*acts.toTypedArray()),
            RecoveryAdvisor.PerceivedState(fatigue1to10 = 8, at = now - 3_600_000),
            emptyList(), now, zone,
        )
        r.recommendations.forEach { assertTrue("faits présents", it.facts.isNotEmpty()) }
        assertNotNull(r.perceived)
        assertTrue(r.perceived!!.statement.contains("déclaration subjective"))
    }

    @Test
    fun `determinisme - meme entree, meme avis`() {
        val acts = (1..4).map { activity("a$it", now - it * day, duration = 7200) }
        val p = RecoveryAdvisor.PerceivedState(fatigue1to10 = 8, at = now - 3_600_000)
        val r1 = RecoveryAdvisor.review(input(*acts.toTypedArray()), p, emptyList(), now, zone)
        val r2 = RecoveryAdvisor.review(input(*acts.toTypedArray()), p, emptyList(), now, zone)
        assertEquals(r1.explanation, r2.explanation)
        assertEquals(r1.recommendations.map { it.kind }, r2.recommendations.map { it.kind })
        assertEquals(r1.recentLoad.acuteChronicRatio, r2.recentLoad.acuteChronicRatio)
    }
}
