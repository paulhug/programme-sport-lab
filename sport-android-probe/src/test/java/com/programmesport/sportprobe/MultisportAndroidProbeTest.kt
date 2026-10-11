package com.programmesport.sportprobe

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * BANC ANDROID MULTISPORT (Robolectric, API 34) — les encha\u00eenements (BrickPrograms) et le
 * contrat multisport ex\u00e9cut\u00e9s sur l'environnement Android simul\u00e9. Niveau de preuve :
 * Robolectric, PAS un \u00e9mulateur ni un appareil.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultisportAndroidProbeTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun goal() = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(goals: List<Goal> = listOf(goal()), activities: List<Activity> = emptyList()) =
        Input(activities, goals, emptyList(), equipment, Settings(easyPace = 390))

    @Test
    fun `brick sur Android - phases discipline par discipline, aucune moyenne`() {
        val report = BrickPrograms.build(pack, input(), now)
        val session = requireNotNull(report.session) { "session attendue, blockers=${report.blockers}" }
        assertEquals(listOf("bike", "run"), session.orderedPhases.map { it.discipline })
        val bike = session.orderedPhases.first()
        val run = session.orderedPhases.last()
        assertNull("v\u00e9lo : aucune vitesse invent\u00e9e", bike.metrics.speedKmh)
        assertNull(bike.metrics.watts)
        assertEquals("course : allure chiffr\u00e9e depuis la pr\u00e9f\u00e9rence", 390, run.metrics.paceSecondsPerKm)
        assertTrue("transitions inconnues et dites", session.transitions.all { it.plannedSeconds == null })
        // Le plan est publiable via le flux standard (Validator propre).
        assertTrue(Validator(pack).errors(report.plan!!, equipment).isEmpty())
    }

    @Test
    fun `triathlon incomplet sur Android - natation refusee honnetement, brick velo-course reste possible`() {
        val swim = BrickPrograms.build(pack, input(), now, kind = BrickPrograms.Kind.SWIM_RUN)
        assertNull(swim.plan)
        assertTrue(swim.blockers.any { it.contains("natation") })
        // Le brick sans natation reste prescriptible : le refus est cibl\u00e9, pas global.
        val brick = BrickPrograms.build(pack, input(), now)
        assertNotNull(brick.plan)
    }

    @Test
    fun `trajectoire commune sur Android - course, brick et familles coexistent`() {
        val hybrid = Goal("gh", "Hybride", "hybrid", "general_hybrid", null, "qualit\u00e9", 1.0, null, GoalStatus.ACTIVE, now, now)
        val t = Coach.build(pack, input(listOf(goal(), hybrid)), emptyList(), now)
        val ids = t.sessions.map { it.plan.id }
        assertTrue("course pr\u00e9sente", ids.any { it.startsWith("custom-running-") })
        assertTrue("brick pr\u00e9sent", ids.any { it.startsWith("custom-brick-") })
        assertTrue("hybride pr\u00e9sent", ids.any { it.startsWith("custom-hyrox-") })
        // Z\u00e9ro dette : aucune mention de rattraper hors n\u00e9gation.
        val text = t.notices.joinToString(" ") + " " + t.sessions.flatMap { it.reasons }.joinToString(" ")
        val debts = text.split("rattraper").dropLast(1).count { before ->
            val b = before.takeLast(60)
            !listOf("aucune s\u00e9ance \u00e0", "manqu\u00e9e \u00e0", "rien n'est \u00e0", "rien ne sera \u00e0").any { b.contains(it, ignoreCase = true) }
        }
        assertEquals("aucune dette de s\u00e9ance", 0, debts)
    }
}
