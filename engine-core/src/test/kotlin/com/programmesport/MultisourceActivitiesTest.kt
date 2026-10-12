package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * FAMILLE 8 — contre-tests multisource : métriques unifiées avec provenance,
 * correspondance à preuve suffisante, fusion avec journal des corrections.
 */
class MultisourceActivitiesTest {

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun activity(
        id: String,
        at: Long = now - day,
        duration: Long? = 3600,
        distanceM: Double? = 10_000.0,
        origin: Origin = Origin.MANUAL,
        recordId: String? = null,
        sport: String = "run",
    ) = Activity(
        id, sport, at, "Europe/Paris", duration = duration, distanceM = distanceM,
        sources = listOf(Source(origin, if (origin == Origin.IMPORTED) "Samsung Health" else "test", recordId, at)),
    )

    @Test
    fun `metriques unifiees - presentes - absentes - provenance transportee`() {
        val a = activity("a1")
        val m = MultisourceActivities.metrics(a)
        assertTrue(m.reading("duration_s")!!.present)
        assertEquals(3600.0, m.reading("duration_s")!!.value!!, 1e-9)
        assertEquals(Origin.MANUAL, m.reading("duration_s")!!.origin)
        // Métrique capteur absente : dite absente, jamais fabriquée.
        assertFalse(m.reading("hr_mean_bpm")!!.present)
        assertTrue(m.reading("hr_mean_bpm")!!.statement.contains("jamais fabriqué"))
        // Pace : calculée, dite comme calculée.
        assertTrue(m.reading("pace_s_per_km")!!.present)
        assertEquals(MultisourceActivities.MetricQuality.CALCULATED, m.reading("pace_s_per_km")!!.quality)
    }

    @Test
    fun `metriques capteur - observations liees par fenetre et sport`() {
        val a = activity("a1", duration = 3600)
        val obs = listOf(
            Observation("o1", "heart_rate", 150.0, "bpm", a.at + 600_000, "Europe/Paris", Source(Origin.MEASURED, "montre", at = a.at)),
            Observation("o2", "power", 210.0, "W", a.at + 900_000, "Europe/Paris", Source(Origin.MEASURED, "capteur vélo", at = a.at)),
        )
        val m = MultisourceActivities.metrics(a, obs)
        assertEquals(150.0, m.reading("hr_mean_bpm")!!.value!!, 1e-9)
        assertEquals(Origin.MEASURED, m.reading("hr_mean_bpm")!!.origin)
        assertEquals(210.0, m.reading("power_w")!!.value!!, 1e-9)
        // Une observation hors de la fenêtre de la séance ne pollue pas la lecture.
        val far = obs[0].copy(at = a.at - 2 * day)
        val m2 = MultisourceActivities.metrics(a, listOf(far))
        assertFalse(m2.reading("hr_mean_bpm")!!.present)
    }

    @Test
    fun `record source partage - fusion automatique - preuve citee`() {
        val local = activity("local", recordId = "record/abc")
        val imported = activity("imported", at = local.at + 30_000, origin = Origin.IMPORTED, recordId = "record/abc")
        val evidence = MultisourceActivities.matchConfidence(local, imported)
        assertEquals(MultisourceActivities.MatchVerdict.AUTO_FUSION, evidence.verdict)
        assertTrue(evidence.corroborations.any { it.contains("record source partagé") })
    }

    @Test
    fun `preuves insuffisantes - jamais de fusion aveugle`() {
        // Même créneau, mais sport différent : fusion impossible.
        val local = activity("local", sport = "run")
        val imported = activity("imported", sport = "bike", origin = Origin.IMPORTED)
        val e1 = MultisourceActivities.matchConfidence(local, imported)
        assertEquals(MultisourceActivities.MatchVerdict.NEEDS_REVIEW, e1.verdict)
        assertTrue(e1.reasons.any { it.contains("Sports différents") })
        // Durée incompatible sur le même sport : à arbitrer, pas fusionné.
        val fast = activity("fast", duration = 1200)
        val slow = activity("slow", duration = 7200, origin = Origin.IMPORTED)
        val e2 = MultisourceActivities.matchConfidence(fast, slow)
        assertEquals(MultisourceActivities.MatchVerdict.NEEDS_REVIEW, e2.verdict)
        assertTrue(e2.reasons.any { it.contains("Durées incompatibles") })
        // Durée absente d'un côté : pas de contradiction, mais pas de preuve suffisante non plus.
        val noDuration = activity("nd", duration = null, distanceM = null)
        val other = activity("other", origin = Origin.IMPORTED)
        val e3 = MultisourceActivities.matchConfidence(noDuration, other)
        assertEquals(MultisourceActivities.MatchVerdict.NEEDS_REVIEW, e3.verdict)
        assertTrue(e3.reasons.any { it.contains("Aucune preuve suffisante") })
    }

    @Test
    fun `fusion avec journal - chaque champ cite sa source et les valeurs ecartees`() {
        val local = activity("local", duration = 3600, distanceM = 10_000.0)
        val imported = activity(
            "imported", at = local.at + 30_000, duration = 3660, distanceM = 10_050.0,
            origin = Origin.IMPORTED, recordId = "record/abc",
        )
        val log = MultisourceActivities.mergeWithLog(listOf(local, imported))
        // Une seule activité canonique, deux identités conservées.
        assertEquals(listOf("local", "imported"), log.mergedIds)
        // Le journal de corrections liste les champs retenus.
        assertTrue(log.corrections.isNotEmpty())
        log.corrections.forEach { c ->
            assertNotNull(c.chosenValue)
            assertTrue("les valeurs écartées sont citées", c.discarded.isNotEmpty() || c.chosenValue == "inconnu")
        }
    }

    @Test
    fun `groupe heterogene - fusion refusee avec la raison`() {
        val a = activity("a1", sport = "run")
        val b = activity("b1", sport = "swim", origin = Origin.IMPORTED)
        try {
            MultisourceActivities.mergeWithLog(listOf(a, b))
            fail("sports différents : fusion refusée")
        } catch (expected: IllegalArgumentException) {
            // La garde vient d'ActivityFusion : le message cite les sports.
            assertNotNull(expected.message)
        }
    }

    @Test
    fun `charge volumineuse - correspondances deterministes sur 2000 paires`() {
        var seed = 7L
        fun rnd(limit: Long): Long { seed = seed * 6364136223846793005L + 1442695040888963407L; return ((seed ushr 33) % limit).coerceAtLeast(0) }
        val locals = (1..1000).map { activity("l$it", at = now - rnd(300) * day - rnd(86_400_000L)) }
        val imports = (1..1000).map {
            val base = locals[it - 1]
            activity("i$it", at = base.at + rnd(600_000), origin = Origin.IMPORTED,
                duration = base.duration?.let { d -> d + rnd(120) - 60 },
                distanceM = base.distanceM?.let { dm -> dm + rnd(500).toDouble() - 250 })
        }
        var auto = 0
        var review = 0
        locals.zip(imports).forEach { (l, i) ->
            when (MultisourceActivities.matchConfidence(l, i).verdict) {
                MultisourceActivities.MatchVerdict.AUTO_FUSION -> auto++
                else -> review++
            }
        }
        assertEquals(2000, auto + review)
        // Deuxième passage : mêmes verdicts (déterminisme).
        var auto2 = 0
        locals.zip(imports).forEach { (l, i) ->
            if (MultisourceActivities.matchConfidence(l, i).verdict == MultisourceActivities.MatchVerdict.AUTO_FUSION) auto2++
        }
        assertEquals(auto, auto2)
    }
}
