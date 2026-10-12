package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * FAMILLE 2 — contre-tests des scènes R4 (tests course 2027) et R5 (zones FC).
 * Protocole du pack seul fondement ; résultat = fait daté avec comparabilité dite ;
 * zones FC depuis une FC max MESURÉE uniquement, formules d'âge refusées.
 */
class RunTestScenesTest {

    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-05T08:00:00Z").toEpochMilli()

    @Test
    fun `protocole - fiche du pack - conditions et comparabilite dites avant le chrono`() {
        val scene = RunTestScenes.protocol(pack, "leger_20m")
        assertNotNull(scene); val nnscene = scene!!
        assertEquals("Test Luc Léger · navettes de 20 m", nnscene.titleFr)
        assertTrue(nnscene.audioRequiredFr.contains("audio"))
        assertTrue(nnscene.comparabilityFr.contains("n'est comparable qu'à un test identique"))
        assertEquals("Commencer le test", nnscene.startLabelFr)
        assertNull("protocole inconnu : null, jamais une fiche inventée",
            RunTestScenes.protocol(pack, "inexistant"))
    }

    @Test
    fun `protocole - cooper - la mesure est dite en mots propres`() {
        val scene = RunTestScenes.protocol(pack, "cooper_720")
        assertTrue(scene!!.measuresFr.contains("12 minutes"))
    }

    @Test
    fun `resultat - fait date - comparabilite etablie quand protocole standardise`() {
        val test = TestResult(
            "t1", "cooper_720", 2750.0, now, warmupDone = true, respected = true,
            context = "standardized", version = pack.tests.first { it.id == "cooper_720" }.version,
            distanceM = 2750.0,
        )
        val scene = RunTestScenes.result(pack, test, zone)
        assertNotNull(scene); val nnscene = scene!!
        assertEquals("2,75 km", nnscene.valueFr)
        assertTrue(nnscene.statusFr.contains("Repère établi"))
    }

    @Test
    fun `resultat - non comparable dit pourquoi et ne fonde aucune prescription`() {
        val test = TestResult(
            "t2", "cooper_720", 2600.0, now, warmupDone = false, respected = true,
            context = "estimation", version = pack.tests.first { it.id == "cooper_720" }.version,
        )
        val scene = RunTestScenes.result(pack, test, zone)
        assertTrue(scene!!.statusFr.contains("non comparable"))
        assertTrue(scene.statusFr.contains("échauffement non fait"))
        assertTrue(scene.statusFr.contains("aucune prescription"))
    }

    @Test
    fun `zones fc - sans fc max mesuree - indisponibilite dite - formules d'age refusees`() {
        val scene = RunTestScenes.hrZones(null)
        assertTrue(scene.zones.isEmpty())
        assertTrue(scene.unavailableFr!!.contains("mesurée"))
        assertTrue(scene.unavailableFr.contains("approximations"))
        val negative = RunTestScenes.hrZones(0.0)
        assertTrue(negative.zones.isEmpty())
    }

    @Test
    fun `zones fc - plage chiffree plus mot - jamais seule couleur`() {
        val scene = RunTestScenes.hrZones(190.0)
        assertEquals(4, scene.zones.size)
        assertNull(scene.unavailableFr)
        val endurance = scene.zones[0]
        assertEquals("Endurance fondamentale", endurance.nameFr)
        assertEquals("114 à 137 bpm", endurance.rangeFr)
        assertTrue(endurance.hintFr.isNotBlank())
        val vma = scene.zones[3]
        assertEquals("175 à 190 bpm", vma.rangeFr)
        assertTrue(vma.hintFr.contains("jamais en continu"))
    }
}
