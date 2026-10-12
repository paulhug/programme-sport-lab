package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contre-tests famille 3 P3 : tractions lestées.
 * Lest uniquement sur faits démontrés + matériel déclaré ; jamais de valeur inventée.
 */
class WeightedPullupsTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun pullupAct(id: String, daysAgo: Long, reps: Int, rir: Int, techniqueOk: Boolean = true): Activity {
        val at = now - daysAgo * day
        val sets = (1..3).map { n ->
            SetResult("$id-$n", "pullup-main", "pullup", Block.MAIN, n, at, Load(LoadKind.BODYWEIGHT), reps = reps, rir = rir, techniqueOk = techniqueOk)
        }
        val target = Step(
            "pullup-main", "pullup", Block.MAIN, 3, reps = reps, load = Load(LoadKind.BODYWEIGHT),
            rest = 150, rir = rir, instruction = "Fixture", purpose = "Fixture",
        )
        return Activity(id, "strength", at, "UTC", duration = 1500, sources = emptyList(), sets = sets, targets = listOf(target))
    }

    @Test
    fun `deux reussites comparables - propose le plus petit palier declare, convention poids du corps plus kg`() {
        val acts = listOf(pullupAct("p1", 10, 8, 3), pullupAct("p2", 4, 8, 2))
        val advice = WeightedPullups.advise(pack, acts, listOf(5.0, 2.5, 10.0), true, 8, now)
        assertNotNull(advice)
        assertEquals(2.5, advice!!.addedKg, 0.0)
        assertEquals(listOf("p1", "p2"), advice.evidence)
        assertTrue("convention explicite poids du corps + kg", advice.reason.contains("poids du corps + 2,5 kg"))
        assertTrue("aucune extrapolation", advice.reason.contains("Aucune performance extrapolée"))
    }

    @Test
    fun `sans materiel confirme - aucun lest, jamais une valeur inventee`() {
        val acts = listOf(pullupAct("p1", 10, 8, 3), pullupAct("p2", 4, 8, 2))
        assertNull(WeightedPullups.advise(pack, acts, listOf(2.5), false, 8, now))
        assertNull(WeightedPullups.advise(pack, acts, emptyList(), true, 8, now))
        assertNull(WeightedPullups.advise(pack, acts, listOf(0.0, -1.0), true, 8, now))
    }

    @Test
    fun `sans demonstration au poids du corps - aucun lest`() {
        val one = listOf(pullupAct("p1", 4, 8, 3))
        assertNull(WeightedPullups.advise(pack, one, listOf(2.5), true, 8, now))
        val failed = listOf(pullupAct("p1", 10, 5, 1), pullupAct("p2", 4, 6, 1))
        assertNull("cible non atteinte : consolider avant de lester", WeightedPullups.advise(pack, failed, listOf(2.5), true, 8, now))
        val badTech = listOf(pullupAct("p1", 10, 8, 3, techniqueOk = false), pullupAct("p2", 4, 8, 2))
        assertNull("technique non confirmée : aucun lest", WeightedPullups.advise(pack, badTech, listOf(2.5), true, 8, now))
    }

    @Test
    fun `interruption recente - consolider avant de lester`() {
        val stale = listOf(pullupAct("p1", 40, 8, 3), pullupAct("p2", 30, 8, 2))
        assertNull("dernière exposition ancienne : aucune proposition", WeightedPullups.advise(pack, stale, listOf(2.5), true, 8, now))
        val gap = listOf(pullupAct("p1", 20, 8, 3), pullupAct("p2", 4, 8, 2))
        assertNull("écart > 7 jours entre les deux réussites : consolider", WeightedPullups.advise(pack, gap, listOf(2.5), true, 8, now))
    }

    @Test
    fun `determinisme - meme historique, meme palier`() {
        val acts = listOf(pullupAct("p1", 10, 8, 3), pullupAct("p2", 4, 8, 2))
        val a = WeightedPullups.advise(pack, acts, listOf(5.0, 2.5), true, 8, now)
        val b = WeightedPullups.advise(pack, acts, listOf(5.0, 2.5), true, 8, now)
        assertEquals(a!!.addedKg, b!!.addedKg, 0.0)
        assertEquals(a.reason, b.reason)
    }
}
