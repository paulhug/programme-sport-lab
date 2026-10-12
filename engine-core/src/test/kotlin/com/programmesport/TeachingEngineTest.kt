package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * FAMILLE 12 — contre-tests du moteur pédagogique : briefing complet de séance,
 * concepts multi-niveaux, fiches exercices, allures obligatoires pour la course,
 * poids du corps vs charge toujours distingués. Le pack de contenu est LU, jamais modifié.
 */
class TeachingEngineTest {

    private val pack = ContentPack.load()

    @Test
    fun `briefing - structure complete d'un plan du pack`() {
        val plan = pack.templates.first { it.id == "foundation" }
        val b = SessionBriefing.brief(pack, plan)
        assertEquals(plan.id, b.planId)
        assertTrue("l'échauffement est détaillé", b.warmup.isNotEmpty())
        assertTrue("le retour au calme est détaillé", b.cooldown.isNotEmpty())
        assertTrue(b.main.isNotEmpty())
        // Le plan foundation est intégralement au poids du corps : chaque étape le dit.
        assertTrue(b.loadNotices.any { it.contains("poids du corps") })
        assertTrue(b.main.all { !it.bodyweight || it.loadLabel.contains("poids du corps") })
    }

    @Test
    fun `briefing - prescription portee par etape et technique citable`() {
        val plan = pack.templates.first { it.id == "foundation" }
        val b = SessionBriefing.brief(pack, plan)
        b.main.forEach { step ->
            assertTrue("la prescription est complète", step.prescription.isNotBlank())
            assertTrue("l'ordre est explicite", step.order > 0)
            assertNotNull(step.restSeconds)
        }
        // La technique vient du pack (source unique), jamais réécrite par le moteur.
        val squat = b.main.firstOrNull { it.exerciseId == "squat" }
        if (squat != null) {
            assertTrue(squat.technique.any { it.contains("Position initiale") })
            assertTrue(squat.technique.any { it.contains("Exécution") })
        }
    }

    @Test
    fun `course - allure cible obligatoire, absente dite absente`() {
        // Un plan de course SANS allure : le briefing le dit, il n'invente rien.
        val runStep = Step(
            "run-1", "run", Block.MAIN, 1, seconds = 1800, distanceM = 5000.0,
            rest = 0, instruction = "Sortie facile", purpose = "Endurance",
        )
        val plan = Plan("no-pace", "Sortie", "run", listOf(runStep))
        val b = SessionBriefing.brief(pack, plan)
        assertTrue(b.paceMandatory)
        assertFalse(b.paceCompliant)
        assertTrue(b.missing.any { it.contains("Allure cible absente") })
        assertTrue(b.paceNotice.contains("absente"))
        // Le même plan AVEC allure : conforme et chiffré en min/km.
        val paced = runStep.copy(paceLow = 390, paceHigh = 420)
        val plan2 = Plan("paced", "Sortie", "run", listOf(paced))
        val b2 = SessionBriefing.brief(pack, plan2)
        assertTrue(b2.paceCompliant)
        assertEquals("6:30/km à 7:00/km", b2.main.first().paceLabel)
    }

    @Test
    fun `concepts - tous les attends presents, trois niveaux, non vides`() {
        val expected = setOf(
            "vma", "vo2max", "zones", "threshold", "endurance", "intervals",
            "rpe", "overload", "mobility", "strength", "recovery", "run_technique", "tests",
        )
        assertEquals(expected, TrainingConcepts.expectedIds)
        expected.forEach { id ->
            TrainingConcepts.Level.values().forEach { level ->
                val e = TrainingConcepts.explain(id, level)
                assertNotNull("concept $id au niveau $level", e)
                assertTrue(e!!.full.length > 40)
                assertFalse("aucune explication vide", e.short.isBlank())
            }
        }
        // Niveau intermédiaire : catalogue complet ordonné.
        val catalogue = TrainingConcepts.catalogue(TrainingConcepts.Level.INTERMEDIATE)
        assertEquals(expected.size, catalogue.size)
        assertEquals(expected.sorted(), catalogue.map { it.id })
    }

    @Test
    fun `concepts - honnetete pedagogique, jamais de certitude medicale`() {
        val recovery = TrainingConcepts.explain("recovery", TrainingConcepts.Level.INTERMEDIATE)!!
        assertTrue(recovery.full.contains("ne diagnostique rien"))
        val zones = TrainingConcepts.explain("zones", TrainingConcepts.Level.ADVANCED)!!
        assertTrue("les formules d'âge ne fondent pas une prescription", zones.full.contains("refusés"))
    }

    @Test
    fun `fiche exercice - poids du corps distingue des charges, materiel et muscles cites`() {
        val squat = SessionBriefing.exerciseSheet(pack, "squat")
        assertNotNull(squat)
        assertTrue("squat du pack = poids du corps", squat!!.bodyweight)
        assertTrue(squat.technique.isNotEmpty())
        // Un exercice inconnu : null, jamais une fiche inventée.
        assertNull(SessionBriefing.exerciseSheet(pack, "exercice-inexistant"))
    }

    @Test
    fun `glossaire du pack - pont sans duplication de la source`() {
        val term = pack.glossary.first()
        val brief = TrainingConcepts.glossaryBrief(pack, term.id, TrainingConcepts.Level.BEGINNER)
        assertNotNull(brief)
        assertTrue(brief!!.source.startsWith("pack de contenu"))
        assertTrue(brief.full.contains(term.definition))
        assertNull("terme hors pack : null, jamais inventé", TrainingConcepts.glossaryBrief(pack, "aucun-terme", TrainingConcepts.Level.BEGINNER))
    }

    @Test
    fun `pack non modifie - compteurs de contenu intacts`() {
        // Le moteur pédagogique LIT le pack : sa cohérence est un contrat.
        assertEquals(202, pack.exercises.size)
        assertEquals(109, pack.glossary.size)
    }
}
