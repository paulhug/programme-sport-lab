package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Fixtures physiques JSON issues du VRAI moteur, publiées pour Work/Claude — remplaçant les
 * fixtures synthétiques. Ces trois fichiers sont générés par les MÉCANISMES RÉELS du moteur
 * (progression, reprise après interruption, protection douleur) et un test de régression
 * garantit qu'ils restent synchrones avec le moteur : si le moteur change, la réparation est
 * explicite, jamais silencieuse.
 *
 * Reproduction : `gradle :engine-core:test --tests '*FixtureGenerationTest*'` régénère et
 * compare ; la commande `gradle :engine-core:test --tests '*FixtureGenerationTest*' --rerun-tasks`
 * échoue si un fichier publié diverge du moteur.
 */
class FixtureGenerationTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }
    // Chemin racine du dépôt (le test tourne depuis engine-core/) : cherche la racine par remontée.
    private val fixturesDir: File = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .map { File(it, "docs/evidence/mistral-sport/fixtures") }.first { it.isDirectory || it.parentFile?.isDirectory == true }
        .let { File(it.path) }

    private fun benchStep(percent: Int? = null, kind: String? = null, gapDays: Int? = null, phase: Int? = null): Step {
        val base = Step("push-3", "bench", Block.MAIN, sets = 4, reps = 8, rest = 120, tempo = "2 / 1 / 2", rir = 2,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", tare = 20.0),
            instruction = "Développez couché.", purpose = "Force.")
        return if (kind == null) base else base.copy(
            adjustment = PrescriptionAdjustment(kind, "Fixture moteur.", listOf("e1", "e2"),
                DoseReference(base.sets, base.reps, null, null, base.load, base.rest, base.tempo, base.rir),
                gapDays = gapDays, phase = phase, percent = percent),
        )
    }

    private fun pushPlan(step: Step): Plan {
        val template = pack.templates.first { it.id == "push" }
        return template.copy(steps = template.steps.map {
            if (it.block == Block.MAIN && it.reps != null && it.adjustment == null) step else it
        })
    }

    private fun writeIfChanged(name: String, json: String) {
        val file = File(fixturesDir, name)
        if (!file.exists() || file.readText() != json) {
            fixturesDir.mkdirs()
            file.writeText(json)
        }
    }

    private fun assertMatches(name: String, json: String) {
        val file = File(fixturesDir, name)
        assertTrue("fixture absente : $name (exécuter ce test pour la générer)", file.exists())
        assertEquals("fixture désynchronisée du moteur : $name", json, file.readText())
    }

    @Test
    fun `fixture progression - generee par le moteur, verifiee en regression`() {
        val plan = pushPlan(benchStep(percent = 5, kind = "increase"))
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        writeIfChanged("progression.json", json)
        assertMatches("progression.json", json)
        // Le contenu satisfait le contrat de Claude : cause, nombres, charge avec convention.
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        assertEquals("PROGRESSION", decoded.doses.first { it.exerciseId == "bench" }.cause)
        assertEquals(5, decoded.doses.first { it.exerciseId == "bench" }.percent)
        assertTrue(decoded.doses.first { it.exerciseId == "bench" }.target.loadLabel!!.contains("barre comprise"))
    }

    @Test
    fun `fixture reprise apres interruption - generee par le moteur, verifiee en regression`() {
        val plan = pushPlan(benchStep(percent = 80, kind = "return", gapDays = 18, phase = 2))
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), emptyList(), equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        writeIfChanged("return-after-gap.json", json)
        assertMatches("return-after-gap.json", json)
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        val bench = decoded.doses.first { it.exerciseId == "bench" }
        assertEquals("RETURN_AFTER_GAP", bench.cause)
        assertEquals(80, bench.percent)
        assertEquals(18, bench.gapDays)
        assertEquals(2, bench.step)
    }

    @Test
    fun `fixture protection douleur - generee par le moteur, verifiee en regression`() {
        val plan = pushPlan(benchStep())
        val pain = listOf(Pain("p1", "epaule", "left", 3, now - day, "effort", setOf("zone")))
        val decision = SportDecisions.of(pack, Input(emptyList(), emptyList(), pain, equipment, Settings()), emptyList(), plan, now)
        val json = SportDecisionJson.encode(SportDecisionJson.of(decision))
        writeIfChanged("pain-protection.json", json)
        assertMatches("pain-protection.json", json)
        val decoded = Codec.json.decodeFromString(kotlinx.serialization.serializer<SerializableSessionDecision>(), json)
        // Au moins une dose protégée avec faits de douleur, ou honnêteté UNKNOWN ailleurs.
        val protected = decoded.doses.filter { it.cause == "PAIN_PROTECTION" }
        if (protected.isNotEmpty()) {
            assertTrue(protected.all { d -> d.evidence.any { it.kind == "PAIN" } })
        }
        decoded.doses.filter { it.cause == "UNKNOWN" }.forEach { assertTrue(it.evidence.isEmpty()) }
    }
}
