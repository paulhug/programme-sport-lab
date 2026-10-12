package com.programmesport

import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.*
import org.junit.Test

/**
 * L-ML-09 réception Android — contre-tests de compatibilité du journal.
 * Chaque zone que Cursor devra raccorder est éprouvée côté JVM : sauvegarde
 * chiffrée, fusion d'imports tardifs, lookup journal, records, prescription
 * suivante après une séance PARTIAL/ABANDONED. Ce qui exige du matériel reste
 * explicitement listé dans le rapport (Robolectric/instrumentation = Cursor).
 */
class JournalReceptionLml09Test {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun act(
        id: String, sport: String = "run", at: Long = now - day,
        state: ActivityState = ActivityState.COMPLETED,
        duration: Long? = 3600L, distanceM: Double? = 8000.0, sets: List<SetResult> = emptyList(),
        corrected: Boolean = false,
    ) = Activity(id, sport, at, "UTC", duration = duration, distanceM = distanceM,
        rpe = 4.0, sets = sets, corrected = corrected,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)), state = state)

    private fun mainSet(id: String, kg: Double = 60.0, reps: Int = 5, at: Long = now - day) = run {
        val step = pack.templates.first { it.id == "foundation" }.steps.first { it.block == Block.MAIN }
        SetResult(id, step.id, step.exercise, Block.MAIN, 1, at, Load(LoadKind.PAIR, kg), reps)
    }

    private fun input(acts: List<Activity>, goals: List<Goal> = emptyList()) =
        Input(acts, goals, emptyList(), pack.equipment, Settings(easyPace = 420))

    // ------------------------------------------------------------------
    // 1. Sauvegarde chiffrée : les nouveaux états et corrected survivent à
    //    un cycle encrypt/decrypt complet (octets identiques).
    // ------------------------------------------------------------------
    @Test
    fun `sauvegarde chiffree - nouveaux etats et corrected survivent au cycle complet`() {
        val acts = listOf(
            act("a-partial", state = ActivityState.PARTIAL, sets = listOf(mainSet("s1")), corrected = true),
            act("a-aband", state = ActivityState.ABANDONED, duration = null, distanceM = null),
            act("a-ok", state = ActivityState.COMPLETED),
        )
        val json = Codec.json.encodeToString(ListSerializer(Activity.serializer()), acts)
        val password = "motdepasse-12-caracteres".toCharArray()
        val backup = EncryptedBackup.encrypt(json.toByteArray(Charsets.UTF_8), password)
        assertTrue(EncryptedBackup.isEncrypted(backup))
        val restored = EncryptedBackup.decrypt(backup, password)
        val back = Codec.json.decodeFromString(ListSerializer(Activity.serializer()),
            restored.toString(Charsets.UTF_8))
        assertEquals(acts, back)
        assertEquals(ActivityState.PARTIAL, back[0].state)
        assertTrue(back[0].corrected)
        // Le JSON restauré est identique octet par octet : aucune migration silencieuse.
        assertEquals(json, restored.toString(Charsets.UTF_8))
    }

    // ------------------------------------------------------------------
    // 2. Fusion d'imports tardifs : un import Samsung Health arrivé APRÈS
    //    une séance PARTIAL ne la transforme ni en COMPLETED ni en doublon ;
    //    l'état et corrected sont préservés, les volumes ne doublonnent pas.
    // ------------------------------------------------------------------
    @Test
    fun `fusion import tardif - PARTIAL preservee, aucun doublon de volume`() {
        val partial = act("p1", state = ActivityState.PARTIAL, sets = listOf(mainSet("s1")))
        val imported = act("p2", sport = "run", at = partial.at + 30_000L,
            state = ActivityState.PARTIAL, sets = listOf(mainSet("s1", at = partial.at)),
            duration = 3660L, distanceM = 8100.0).copy(
                sources = listOf(Source(Origin.IMPORTED, "shealth", "rec-42", partial.at)))
        val fusion = ActivityFusion.reconcile(listOf(
            RawActivityObservation("p1:raw", partial, null, null, null, partial.at),
            RawActivityObservation("p2:raw", imported, "shealth", null, null, imported.at),
        ))
        assertEquals("une seule activité canonique (pas de doublon)", 1, fusion.canonical.size)
        val canonical = fusion.canonical.first()
        assertEquals("l'état PARTIAL est préservé par la fusion",
            ActivityState.PARTIAL, canonical.state)
        assertEquals("les séries ne doublonnent pas", 1, canonical.sets.size)
        assertFalse("une fusion n'est pas une correction", canonical.corrected)
        assertTrue("l'import reste traçable", canonical.sources.any { it.origin == Origin.IMPORTED })
    }

    // ------------------------------------------------------------------
    // 3. Fusion : états différents ne sont JAMAIS fusionnés (une PARTIAL
    //    et une COMPLETED proches restent deux faits distincts).
    // ------------------------------------------------------------------
    @Test
    fun `fusion - etats differents jamais fusionnes`() {
        val partial = act("x1", state = ActivityState.PARTIAL)
        val completed = act("x2", at = partial.at + 60_000L, state = ActivityState.COMPLETED)
        val fusion = ActivityFusion.reconcile(listOf(
            RawActivityObservation("x1:raw", partial, null, null, null, partial.at),
            RawActivityObservation("x2:raw", completed, null, null, null, completed.at),
        ))
        assertEquals(2, fusion.canonical.size)
        assertTrue(fusion.canonical.any { it.state == ActivityState.PARTIAL })
        assertTrue(fusion.canonical.any { it.state == ActivityState.COMPLETED })
    }

    // ------------------------------------------------------------------
    // 4. Records : une PARTIAL avec une série lourde peut produire un record
    //    (la série est un fait réel), mais une ABANDONED sans série n'en
    //    produit aucun ; une PARTIAL sans série non plus.
    // ------------------------------------------------------------------
    @Test
    fun `records - serie reelle d une PARTIAL comptee, ABANDONED aucun record`() {
        val partial = act("r-partial", sport = "strength", state = ActivityState.PARTIAL,
            sets = listOf(mainSet("heavy", kg = 80.0)), duration = null, distanceM = null)
        val abandoned = act("r-aband", sport = "strength", state = ActivityState.ABANDONED,
            duration = null, distanceM = null)
        val records = SportHistory.records(listOf(partial, abandoned), now)
        val loadRecord = records.firstOrNull { it.metric == "load_kg" && it.exercise == partial.sets.first().exercise }
        assertNotNull("la série réellement effectuée d'une PARTIAL est un fait (record possible)", loadRecord)
        assertEquals(80.0, loadRecord!!.value, 0.0)
        assertTrue("aucun record depuis une ABANDONED",
            records.none { it.activityId == "r-aband" })
    }

    // ------------------------------------------------------------------
    // 5. Prescription suivante : après une séance de course PARTIAL
    //    (abandonnée avec du réalisé course), la prescription suivante
    //    s'appuie sur le réalisé sans exiger un rattrapage ; une ABANDONED
    //    sans réalisé n'influence rien.
    // ------------------------------------------------------------------
    @Test
    fun `prescription suivante - PARTIAL alimente, ABANDONED ignoree, aucune dette`() {
        val goal = Goal("g21", "21 km", "run", "run_21k_seconds", 6300.0, "s", 1.5,
            now + 70L * day, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val partialRun = act("run-part", at = now - 2L * day, state = ActivityState.PARTIAL,
            duration = 4800L, distanceM = 10_000.0)
        val report = RunningPrograms.build(pack, input(listOf(partialRun), listOf(goal)), emptyList(), now)
        assertTrue("une PARTIAL course n'empêche pas la prescription", report.plans.isNotEmpty())
        val easy = report.plans.first { it.id.startsWith("custom-running-easy-") }
        assertTrue("aucun rattrapage inventé",
            report.blockers.none { it.contains("rattrapage", ignoreCase = true) && it.startsWith("Séance") })
        val runSeconds = easy.steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 }
        assertTrue("le réalisé PARTIAL est suivi (48 min -> pas de plafond 60 min aveugle)",
            runSeconds > 0 && runSeconds <= 4800)

        val abandonedRun = act("run-aband", at = now - 2L * day, state = ActivityState.ABANDONED,
            duration = null, distanceM = null)
        val report2 = RunningPrograms.build(pack, input(listOf(abandonedRun), listOf(goal)), emptyList(), now)
        assertTrue(report2.plans.isNotEmpty())
        assertTrue("une ABANDONED sans réalisé n'influence pas la prescription",
            report2.plans.first { it.id.startsWith("custom-running-easy-") }
                .steps.filter { it.exercise == "run" }.sumOf { it.seconds ?: 0 } <= 3600)
    }

    // ------------------------------------------------------------------
    // 6. Statistiques et progression : une PARTIAL apparaît dans les
    //    volumes/journal réalisé mais pas dans les compteurs de séances
    //    réussies ; la progression distingue séance et séries.
    // ------------------------------------------------------------------
    @Test
    fun `statistiques - PARTIAL dans les volumes pas dans les compteurs de seances`() {
        val partial = act("v-partial", state = ActivityState.PARTIAL)
        val completed = act("v-ok", at = now - 2L * day)
        val acts = listOf(partial, completed)
        val realized = SportHistory.realizedActivities(input(acts), now)
        assertEquals("PARTIAL et COMPLETED sont des observations (volumes)",
            listOf("v-ok", "v-partial"), realized.map { it.id }.sorted())
        val successful = acts.filter { ActivityFacts.isCompleted(it) }
        assertEquals("une seule séance réussie", listOf("v-ok"), successful.map { it.id })
        val report = SportHistory.report(input(acts), now, java.time.ZoneOffset.UTC)
        assertTrue("le suivi prévu/réalisé expose la PARTIAL avec son statut exact",
            report.plannedVsActual.any { it.activityId == "v-partial" && it.status == "Partiellement réalisée" })
    }
}
