package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * CW-ENGINES-002 — non-régression contre la sortie HISTORIQUE enregistrée à la base
 * e6723468 (avant toute modification de ce mandat) : mêmes refus, mêmes avis, mêmes plans,
 * mêmes chaînes, pour toute la matrice [CwEngines002Scenarios].
 *
 * Enregistrement (uniquement à la base historique) : variable d'environnement `CWENGINES_RECORD=true`.
 */
class CwEngines002GoldenTest {
    private val goldenPath = "src/test/resources/cw-engines-002/golden-base-e6723468.txt.gz"

    @Test
    fun `historical outputs are unchanged on the whole scenario matrix`() {
        val actual = CwEngines002Scenarios.serialize(CwEngines002Scenarios.recordAll())
        val file = File(goldenPath)
        if (System.getenv("CWENGINES_RECORD") == "true") {
            file.parentFile.mkdirs()
            java.util.zip.GZIPOutputStream(file.outputStream()).bufferedWriter(Charsets.UTF_8).use { it.write(actual) }
            return
        }
        val expected = java.util.zip.GZIPInputStream(file.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val e = expected.split("\n=== ").associateBy { it.substringBefore('\n') }
        val a = actual.split("\n=== ").associateBy { it.substringBefore('\n') }
        assertEquals("même ensemble de scénarios", e.keys, a.keys)
        e.forEach { (k, v) -> assertEquals("scénario $k", v, a.getValue(k)) }
        assertEquals(expected, actual)
    }
}
