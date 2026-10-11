package com.programmesport

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le contrat de messages pour Claude ne doit pas dériver du code : chaque texte de référence existe dans les sources. */
class MessagesContractTest {
    @Test fun `chaque texte de reference du contrat existe dans le code`() {
        val doc = File("../docs/grok/MESSAGES-CLAUDE.md").readText()
        val src = File("src/main/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        val refs = Regex("^\\| ([A-Z_]+) \\| `([^`]+)`", RegexOption.MULTILINE).findAll(doc).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertTrue(refs.size >= 15)
        val missing = refs.filter { (_, t) -> !src.contains(t.trimEnd()) }
        assertTrue("textes absents du code : $missing", missing.isEmpty())
    }
}
