package com.programmesport.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Revue contradictoire (ACCEPTANCE §5) : formes d'adresse réelles hors France, choisies avant correction. */
class OsmAddressReviewTest {
    private val mc = OsmAddressPack.load(javaClass.getResource("/osm-address/monaco-addr.tsv")!!.readText().lineSequence(), "MC")
    private fun first(q: String) = mc.find(q).firstOrNull()

    @Test fun `numero apres la rue (usage espagnol, catalan, allemand)`() {
        assertEquals("4 Avenue de la Madone", first("Avenue de la Madone 4")?.name)
        assertEquals("4 Avenue de la Madone", first("Avenue de la Madone, 4")?.name)
    }
    @Test fun `virgule et abreviations courantes`() {
        assertEquals("4 Avenue de la Madone", first("4, Avenue de la Madone")?.name)
        assertEquals("4 Avenue de la Madone", first("4 av. de la Madone")?.name)
        assertEquals("30 Boulevard Princesse Charlotte", first("30 bd Princesse Charlotte")?.name)
    }
    @Test fun `rue au nom numerique ne devient pas un numero`() {
        // « Quai Antoine 1er » : le « 1er » fait partie du nom.
        assertTrue(mc.find("6 Quai Antoine 1er").first().name == "6 Quai Antoine 1er")
    }
}
