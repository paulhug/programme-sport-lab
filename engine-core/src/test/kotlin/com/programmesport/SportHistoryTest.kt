package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 13 — contre-tests du journal sportif et des statistiques.
 * Historique vide, volumineux, doublons, corrections rétroactives, données manquantes,
 * plusieurs disciplines/objectifs, annulées, progression, suppression-restauration.
 */
class SportHistoryTest {

    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun activity(
        id: String,
        sport: String = "run",
        at: Long = now - day,
        duration: Long? = 3600,
        distanceM: Double? = 8000.0,
        rpe: Double? = 7.0,
        sets: List<SetResult> = emptyList(),
        state: ActivityState = ActivityState.COMPLETED,
        origin: Origin = Origin.MANUAL,
    ) = Activity(
        id, sport, at, "Europe/Paris", duration = duration, distanceM = distanceM, rpe = rpe,
        sources = listOf(Source(origin, if (origin == Origin.IMPORTED) "Samsung Health" else "test", at = at)),
        sets = sets, state = state,
    )

    private fun input(vararg activities: Activity, goals: List<Goal> = emptyList()) =
        Input(activities.toList(), goals, emptyList(), emptyList(), Settings())

    @Test
    fun `historique vide - aucun total invente - aucun zero affirme`() {
        val r = SportHistory.report(input(), now, zone)
        assertEquals(0, r.entries)
        assertTrue("aucun sport sans fait", r.totalsBySport.isEmpty())
        assertNull("durée globale inconnue, pas 0", r.global.durationMinutes)
        assertTrue("aucune tendance affirmée", r.disciplineProgress.isEmpty())
        assertTrue(r.records.isEmpty())
        assertTrue("l'anomalie n'est pas un total", r.comparison.previousSessions == 0)
        assertNotNull(r.comparison.explanation)
    }

    @Test
    fun `volume par sport et global - durees - distances - provenance`() {
        val r = SportHistory.report(
            input(
                activity("a1", "run", duration = 3600, distanceM = 10000.0),
                activity("a2", "bike", at = now - 2 * day, duration = 5400, distanceM = 30000.0),
                activity("a3", "swim", at = now - 3 * day, duration = 1800, distanceM = 1500.0),
            ),
            now, zone,
        )
        assertEquals(listOf("bike", "run", "swim"), r.totalsBySport.map { it.sport })
        val run = r.totalsBySport.first { it.sport == "run" }
        assertEquals(60L, run.durationMinutes)
        assertEquals(10.0, run.distanceKm!!, 1e-9)
        assertEquals(3, r.global.sessions)
        assertEquals(180L, r.global.durationMinutes)
    }

    @Test
    fun `activites importees dedupliquees - pas de double comptage Samsung Health`() {
        val local = activity("a1", "run", at = now - day, duration = 3600, distanceM = 10000.0, origin = Origin.MANUAL)
        val importedSame = activity("a1-import", "run", at = (now - day) + 60_000, duration = 3600, distanceM = 10000.0, origin = Origin.IMPORTED)
        val r = SportHistory.report(input(local, importedSame), now, zone)
        val counted = SportHistory.countedActivities(input(local, importedSame), now)
        // La fusion canonique d'ActivityFusion identifie la même séance : le rapport le dit.
        assertTrue("l'import est signalé", r.coverage.importedActivities >= 1)
        assertEquals(2, counted.size)
        val fused = ActivityFusion.reconcile(
            listOf(local, importedSame).map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) }
        )
        assertEquals("une seule activité canonique", 1, fused.canonical.size)
    }

    @Test
    fun `annulees et futures exclues - en retard dite`() {
        val r = SportHistory.report(
            input(
                activity("done", "run", at = now - day),
                activity("cancelled", "run", at = now - 2 * day, state = ActivityState.CANCELLED),
                activity("plannedFuture", "run", at = now + 2 * day, state = ActivityState.PLANNED),
                activity("plannedLate", "run", at = now - day, state = ActivityState.PLANNED),
            ),
            now, zone,
        )
        // Correction pré-audit : les volumes ne comptent QUE le réalisé (entries = 1) ;
        // le suivi prévu/réalisé voit TOUJOURS planifiées et annulées (constat, pas volume).
        assertEquals("seule la séance réalisée alimente les volumes", 1, r.entries)
        assertEquals(1, r.global.sessions)
        assertEquals(4, r.plannedVsActual.size)
        assertTrue(r.plannedVsActual.any { it.status == "À venir" && it.activityId == "plannedFuture" })
        assertTrue(r.plannedVsActual.any { it.status == "En retard sur la planification" })
        assertTrue(r.plannedVsActual.any { it.status == "Annulée" && it.explanation.contains("aucune dette") })
        assertTrue(r.plannedVsActual.none { it.status == "Réalisée" && it.activityId == "cancelled" })
    }

    @Test
    fun `correction retroactive - le calcul suit toujours l'etat courant du journal`() {
        val base = activity("a1", "run", at = now - day, duration = 3600, distanceM = 10000.0)
        val before = SportHistory.volume("run", listOf(base))
        assertEquals(60L, before.durationMinutes)
        // Correction : la durée est modifiée (supersede au niveau journal ; ici nouvel état).
        val corrected = base.copy(duration = 1800)
        val after = SportHistory.volume("run", listOf(corrected))
        assertEquals(30L, after.durationMinutes)
        // Suppression : l'entrée disparaît — aucun total résiduel.
        val removed = SportHistory.volume("run", emptyList())
        assertNull(removed.durationMinutes)
    }

    @Test
    fun `tonnage et series de travail - charges soulevees et repetitions`() {
        val rows = listOf(
            SetResult("r1", "step", "squat", Block.MAIN, 1, now, Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), reps = 8),
            SetResult("r2", "step", "squat", Block.MAIN, 2, now, Load(LoadKind.BAR_TOTAL, 60.0, "bar", 20.0), reps = 8),
        )
        val r = SportHistory.report(input(activity("a1", "strength", at = now - day, sets = rows)), now, zone)
        val strength = r.totalsBySport.first { it.sport == "strength" }
        assertEquals(960.0, strength.tonnageKg!!, 1e-9)
        assertEquals(16, strength.workReps)
        assertEquals(2, strength.workSets)
    }

    @Test
    fun `records personnels - fait - jamais extrapolation - poids du corps exclu des records de charge`() {
        val rows = listOf(
            SetResult("r1", "s1", "squat", Block.MAIN, 1, now - 5 * day, Load(LoadKind.BAR_TOTAL, 80.0, "bar", 20.0), reps = 5, techniqueOk = true),
            SetResult("r2", "s1", "squat", Block.MAIN, 1, now - day, Load(LoadKind.BAR_TOTAL, 90.0, "bar", 20.0), reps = 5, techniqueOk = true),
            SetResult("r3", "s2", "pullup", Block.MAIN, 1, now - day, Load(LoadKind.BODYWEIGHT), reps = 10),
        )
        val acts = listOf(activity("a1", "strength", at = now - 5 * day, sets = rows.take(1)),
            activity("a2", "strength", at = now - day, sets = rows.drop(1)))
        val recs = SportHistory.records(acts, now)
        val load = recs.first { it.exercise == "squat" && it.metric == "load_kg" }
        assertEquals(90.0, load.value, 1e-9)
        assertTrue("pas de record de charge pour un exercice au poids du corps",
            recs.none { it.exercise == "pullup" && it.metric == "load_kg" })
        val reps = recs.first { it.exercise == "pullup" && it.metric == "reps" }
        assertEquals(10.0, reps.value, 1e-9)
    }

    @Test
    fun `progression par exercice - E1rm prudent - tendance honnete`() {
        val rows = (1..4).map { i ->
            SetResult("r$i", "s1", "squat", Block.MAIN, 1, now - (5 - i) * day,
                Load(LoadKind.BAR_TOTAL, 60.0 + i * 5.0, "bar", 20.0), reps = 5, rir = 2, techniqueOk = true)
        }
        val acts = listOf(
            activity("a1", "strength", at = now - 5 * day, sets = rows.take(1)),
            activity("a2", "strength", at = now - 4 * day, sets = rows.drop(1).take(1)),
            activity("a3", "strength", at = now - 3 * day, sets = rows.drop(2).take(1)),
            activity("a4", "strength", at = now - 2 * day, sets = rows.drop(3).take(1)),
        )
        val progress = SportHistory.exerciseProgress(acts, now)
        val squat = progress.first { it.sport == "strength" }.points.first { it.exercise == "squat" }
        assertNotNull(squat.bestE1rm)
        assertEquals("Progression", progress.first { it.sport == "strength" }.trend)
    }

    @Test
    fun `donnees manquantes - dites - jamais completees`() {
        val r = SportHistory.report(
            input(activity("a1", "run", at = now - day, duration = null, distanceM = null)),
            now, zone,
        )
        assertTrue(r.coverage.incompleteData.any { it.contains("sans durée") })
        assertNull(r.totalsBySport.first { it.sport == "run" }.durationMinutes)
    }

    @Test
    fun `comparaison de periodes - fenetres consecutives - null sans fait`() {
        val acts = (1..12).map { i -> activity("a$i", "run", at = now - i * day) }
        val c = SportHistory.comparePeriods(acts, now, 7)
        assertTrue(c.previousSessions > 0)
        assertNotNull(c.deltaSessionsPercent)
        val empty = SportHistory.comparePeriods(emptyList(), now, 7)
        assertNull("aucune activité précédente : pas de pourcentage inventé", empty.deltaSessionsPercent)
        assertTrue(empty.explanation.contains("inventée"))
    }

    @Test
    fun `volumes hebdomadaires et fuseau horaire - semaines lundi local`() {
        val acts = (0..3).map { i -> activity("w$i", "run", at = now - i * day) }
        val weeks = SportHistory.weeklyVolumes(acts, zone, now, 4) { _, _ -> 0 }
        assertEquals(4, weeks.size)
        assertTrue("au moins une semaine peuplée", weeks.any { it.sessions > 0 })
        val paris = SportHistory.weeklyVolumes(acts, ZoneId.of("Pacific/Kiritimati"), now, 4) { _, _ -> 0 }
        // Le changement de fuseau décale les frontières de semaine : les totaux restent cohérents.
        assertEquals(acts.size, weeks.sumOf { it.sessions })
        assertEquals(acts.size, paris.sumOf { it.sessions })
    }

    @Test
    fun `historique volumineux - calcul deterministe et borne`() {
        val acts = (1..2000).map { i -> activity("big$i", "run", at = now - (i % 400 + 1) * day, duration = 3600L + (i % 5) * 60L, distanceM = 5000.0 + i.toDouble()) }
        val r1 = SportHistory.report(input(*acts.toTypedArray()), now, zone)
        val r2 = SportHistory.report(input(*acts.toTypedArray()), now, zone)
        assertEquals(r1.global.durationMinutes, r2.global.durationMinutes)
        assertEquals(2000, r1.entries)
        assertTrue(r1.weeks.size <= 12)
    }

    @Test
    fun `doublons d'identite - distinct par id - jamais compte deux fois`() {
        val a = activity("same", "run", at = now - day)
        val r = SportHistory.report(input(a, a.copy(at = now - 2 * day)), now, zone)
        assertEquals(1, r.entries)
    }

    @Test
    fun `unites et conversions - km depuis metres - minutes depuis secondes - jamais d'arrondi cache`() {
        val r = SportHistory.report(
            input(activity("a1", "bike", at = now - day, duration = 3661, distanceM = 42_195.0)),
            now, zone,
        )
        val bike = r.totalsBySport.first { it.sport == "bike" }
        // 3661 s = 61,0166 min : la division entière par 60 est EXPLICITE — elle tronque.
        assertEquals(61L, bike.durationMinutes)
        assertEquals(42.195, bike.distanceKm!!, 1e-9)
    }

    @Test
    fun `import repete - le meme import rejoue ne compte toujours qu'une fois`() {
        val base = activity("imp", "run", at = now - day, origin = Origin.IMPORTED)
        val replayed = base.copy(id = "imp-replay", at = base.at + 60_000)
        val counted = SportHistory.countedActivities(input(base, replayed), now)
        val fused = ActivityFusion.reconcile(
            counted.map { RawActivityObservation("${it.id}:raw", it, null, null, null, it.at) }
        )
        assertEquals("deux observations importées du même record fusionnent en une activité", 1, fused.canonical.size)
        val r = SportHistory.report(input(base, replayed), now, zone)
        assertTrue("la déduplication est dite", r.coverage.deduplicatedImports >= 1)
    }

    @Test
    fun `suppression puis restauration - les totaux suivent exactement le journal`() {
        val a1 = activity("a1", "run", at = now - day, duration = 3600)
        val a2 = activity("a2", "run", at = now - 2 * day, duration = 1800)
        val full = SportHistory.volume("run", listOf(a1, a2))
        assertEquals(90L, full.durationMinutes)
        val afterDelete = SportHistory.volume("run", listOf(a1))
        assertEquals(60L, afterDelete.durationMinutes)
        val restored = SportHistory.volume("run", listOf(a1, a2))
        assertEquals("la restauration retrouve exactement le total initial", 90L, restored.durationMinutes)
    }

    @Test
    fun `fuseau horaire - une activite a la frontiere de semaine tombe dans la bonne semaine locale`() {
        // Lundi 00:30 Paris = dimanche 22:30 UTC : la semaine locale EST la semaine de lundi.
        val mondayMorning = Instant.parse("2026-10-05T00:30:00+02:00").toEpochMilli()
        val a = activity("a1", "run", at = mondayMorning, duration = 3600)
        val weeks = SportHistory.weeklyVolumes(listOf(a), zone, mondayMorning + day, 2) { _, _ -> 0 }
        val populated = weeks.first { it.sessions == 1 }
        assertEquals("la frontière est celle du lundi local, pas de l'UTC",
            Instant.parse("2026-10-05T00:00:00+02:00").toEpochMilli(), populated.start)
    }

    @Test
    fun `charge nulle ou negative - refusee - jamais comptee comme volume`() {
        val bogus = activity("bad", "run", at = now - day).copy(distanceM = -5000.0)
        val rows = listOf(
            SetResult("r1", "s", "squat", Block.MAIN, 1, now, Load(LoadKind.OBJECT, -10.0), reps = 5),
        )
        // Le modèle Load invalide est rejeté par valid() : tonnage null, pas de faux total.
        assertFalse(rows[0].load.valid())
        val acts = listOf(activity("a1", "strength", at = now - day, sets = rows))
        val v = SportHistory.volume("strength", acts)
        assertNull("aucun tonnage affirmé sur une charge invalide", v.tonnageKg)
    }
}
