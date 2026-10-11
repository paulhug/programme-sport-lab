package com.programmesport

import com.programmesport.messages.OutdoorMessage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrat de messages Claude : document ↔ enum `OutdoorMessage` ↔ textes réellement émis. */
class MessagesContractTest {
    private val doc = File("../docs/grok/MESSAGES-CLAUDE.md").readText()
    private val refs = Regex("^\\| ([A-Z_]+) \\| `([^`]+)`", RegexOption.MULTILINE).findAll(doc).map { it.groupValues[1] to it.groupValues[2].trimEnd() }.toList()

    @Test fun `document et enum identiques - codes, ordre, textes`() {
        assertEquals(refs, OutdoorMessage.entries.map { it.name to it.textPrefix })
    }

    @Test fun `chaque texte est emis par le code hors de l'enum`() {
        val src = File("src/main/kotlin").walk().filter { it.extension == "kt" && it.name != "OutdoorMessage.kt" }.joinToString("\n") { it.readText() }
        val missing = OutdoorMessage.entries.filter { !src.contains(it.textPrefix) }
        assertTrue("textes non émis : $missing", missing.isEmpty())
    }

    @Test fun `codes portes par les sorties reelles`() {
        val it0 = com.programmesport.multisport.Itinerary("x", "x", List(51) { i -> com.programmesport.multisport.Segment("s$i", com.programmesport.multisport.Discipline.RUN,
            listOf(listOf(GeoPoint(45.0 + i * 0.01, 6.0), GeoPoint(45.0 + i * 0.01, 6.001))), com.programmesport.multisport.GeometryOrigin.IMPORTED) },
            List(50) { i -> com.programmesport.multisport.Transition("t$i") })
        val w = com.programmesport.multisport.MultisportGpx.write(it0)
        assertTrue(w.codes.toString(), OutdoorMessage.GPX_TOO_MANY_TRACKS in w.codes)
        val r = com.programmesport.place.WorldPlaceSearch(null, null).search("Nulle part")
        assertEquals(listOf(OutdoorMessage.PLACE_NO_OFFLINE_INDEX, OutdoorMessage.PLACE_NO_RESULT), r.codes)
        assertEquals(OutdoorMessage.PLACE_PACK_REJECTED_SHA, OutdoorMessage.of("Empreinte SHA-256 différente : pack refusé"))
        assertEquals(null, OutdoorMessage.of("texte hors contrat"))
    }
}
