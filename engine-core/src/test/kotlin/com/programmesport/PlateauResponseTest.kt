package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contre-tests famille 3 P2 : déchargement sur plateau + substitution par douleur.
 * Distinctions obligatoires : plateau ≠ douleur ; proposition ≠ imposition ;
 * substitution ≠ déchargement ; jamais de performance transférée entre exercices.
 */
class PlateauResponseTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun benchStep(loadKg: Double? = 60.0): Step {
        val load = if (loadKg != null) Load(LoadKind.BAR_TOTAL, kg = loadKg, tare = 20.0) else Load(LoadKind.BODYWEIGHT)
        return Step(
            "bench-main", "bench", Block.MAIN, 4, reps = 8, load = load,
            rest = 120, rir = 2, instruction = "Fixture", purpose = "Fixture",
        )
    }

    private fun exposure(id: String, daysAgo: Long, reps: Int, rir: Int, step: Step = benchStep()): Activity {
        val at = now - daysAgo * day
        val sets = (1..step.sets).map { n ->
            SetResult("$id-$n", step.id, step.exercise, Block.MAIN, n, at, step.load, reps = reps, rir = rir, techniqueOk = true)
        }
        return Activity(id, "strength", at, "UTC", duration = 2400, sources = emptyList(), sets = sets, targets = listOf(step))
    }

    private fun pain(zone: String, id: String = "p1", redFlag: Boolean = false): Pain =
        Pain(id, zone, "bilateral", 3, now - 2L * day, "normal", setOf("zone"), redFlag = redFlag)

    // ---------- DÉCHARGEMENT ----------

    @Test
    fun `deload - quatre echecs comparables sur six, plateau date de 14 jours, propose 90 pourcents`() {
        val step = benchStep()
        // 6 expositions comparables : 2 réussites anciennes puis 4 échecs (plateau).
        val acts = listOf(
            exposure("ok1", 60, reps = 8, rir = 3, step),
            exposure("ok2", 50, reps = 8, rir = 2, step),
            exposure("f1", 40, reps = 6, rir = 1, step),
            exposure("f2", 30, reps = 6, rir = 0, step),
            exposure("f3", 20, reps = 7, rir = 1, step),
            exposure("f4", 3, reps = 6, rir = 1, step),
        )
        val d = PlateauResponse.deload(pack, step, acts, emptyList(), now)
        assertNotNull(d)
        assertEquals(90, d!!.percent)
        assertEquals(4, d.flatExposures)
        assertEquals(listOf("f1", "f2", "f3", "f4"), d.evidence)
        assertTrue("le déchargement est proposé, jamais imposé", d.reason.contains("Proposition"))
        assertTrue("jamais d'affirmation médicale", d.reason.contains("aucune cause médicale"))
    }

    @Test
    fun `deload - refuse si douleur active causale (restriction, pas plateau)`() {
        val step = benchStep()
        val acts = listOf(
            exposure("f1", 40, 6, 1, step), exposure("f2", 30, 6, 1, step),
            exposure("f3", 20, 6, 1, step), exposure("f4", 3, 6, 1, step),
        )
        assertNull(PlateauResponse.deload(pack, step, acts, listOf(pain("thorax")), now))
    }

    @Test
    fun `deload - refuse si moins de quatre echecs ou plateau trop recent`() {
        val step = benchStep()
        val three = listOf(
            exposure("f1", 20, 6, 1, step), exposure("f2", 10, 6, 1, step), exposure("f3", 3, 6, 1, step)
        )
        assertNull(PlateauResponse.deload(pack, step, three, emptyList(), now))
        // 4 échecs mais tous récents (< 14 jours depuis le premier) :
        val recent = listOf(
            exposure("f1", 8, 6, 1, step), exposure("f2", 6, 6, 1, step),
            exposure("f3", 4, 6, 1, step), exposure("f4", 2, 6, 1, step),
        )
        assertNull(PlateauResponse.deload(pack, step, recent, emptyList(), now))
    }

    @Test
    fun `deload - refuse si technique non confirmee ou contexte non normal`() {
        val step = benchStep()
        val at = now - 40L * day
        val badTech = (1..step.sets).map { n ->
            SetResult("bt-$n", step.id, step.exercise, Block.MAIN, n, at, step.load, reps = 6, rir = 1, techniqueOk = false)
        }
        val acts = listOf(
            Activity("bt", "strength", at, "UTC", duration = 2400, sources = emptyList(), sets = badTech, targets = listOf(step)),
            exposure("f2", 30, 6, 1, step), exposure("f3", 20, 6, 1, step), exposure("f4", 3, 6, 1, step),
        )
        assertNull(PlateauResponse.deload(pack, step, acts, emptyList(), now))
    }

    // ---------- SUBSTITUTION ----------

    private fun pullupStep(): Step =
        Step(
            "pull-main", "pullup", Block.MAIN, 4, reps = 8, load = Load(LoadKind.BODYWEIGHT),
            rest = 120, rir = 2, instruction = "Fixture", purpose = "Fixture",
        )

    private fun cable(id: String = "cable", confirmed: Boolean = true): Equipment =
        Equipment(id, "Poulie", LoadKind.MACHINE, values = listOf(5.0, 10.0, 15.0), confirmed = confirmed)

    @Test
    fun `substitution - douleur poignet sur pullup remplace par low_row direct pull sans zone douloureuse`() {
        val sub = PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet")), listOf(cable()), now)
        assertNotNull("une alternative honnête existe dans le pack : low_row (dos, coude, épaule)", sub)
        assertEquals("pullup", sub!!.fromExercise)
        assertEquals("low_row", sub.toExercise)
        assertTrue(sub.painZones.contains("poignet"))
        assertTrue("Remplacé au nom de la douleur", sub.reason.contains("Remplacé au nom de la douleur"))
        assertTrue("jamais de transfert inventé", sub.reason.contains("aucune performance transférée"))
        assertAvoidsPainZone(sub.toExercise, "poignet")
    }

    private fun assertAvoidsPainZone(id: String, zone: String) {
        val rep = pack.exercises.firstOrNull { it.id == id }!!
        assertTrue(
            "le remplaçant ne doit solliciter aucune zone douloureuse",
            rep.zones.none { BodyLocation.affects(zone, setOf(it)) },
        )
        assertTrue(
            "le remplaçant doit être direct pour la même qualité",
            rep.direct.any { it in pack.exercises.first { it.id == "pullup" }.direct },
        )
    }

    @Test
    fun `substitution - bench avec douleur thorax reste sans remplaçant honnête (pas de substitution inventée)`() {
        // Toutes les alternatives push du pack sollicitent épaule/coude/poignet : le moteur
        // ne doit PAS inventer un remplaçant qui continuerait à solliciter la zone douloureuse.
        val sub = PlateauResponse.substitution(pack, benchStep(), listOf(pain("thorax")), emptyList(), now)
        assertNull(sub)
    }

    @Test
    fun `substitution - refuse sur red flag (arret, pas remplacement)`() {
        assertNull(PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet", redFlag = true)), listOf(cable()), now))
    }

    @Test
    fun `substitution - refuse sans douleur causale sur l'exercice`() {
        assertNull(PlateauResponse.substitution(pack, pullupStep(), listOf(pain("cheville")), listOf(cable()), now))
        assertNull(PlateauResponse.substitution(pack, pullupStep(), emptyList(), listOf(cable()), now))
    }

    @Test
    fun `substitution - materiel non confirme ecarte le remplacant`() {
        // low_row requiert « cable » : sans matériel confirmé, aucune substitution honnête.
        assertNull(PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet")), listOf(cable(confirmed = false)), now))
        assertNull(PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet")), emptyList(), now))
    }

    @Test
    fun `substitution - deterministe (meme douleur, meme remplacant)`() {
        val a = PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet")), listOf(cable()), now)
        val b = PlateauResponse.substitution(pack, pullupStep(), listOf(pain("poignet")), listOf(cable()), now)
        assertEquals(a!!.toExercise, b!!.toExercise)
    }
}
