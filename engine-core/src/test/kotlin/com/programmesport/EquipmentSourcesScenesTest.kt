package com.programmesport

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

/**
 * R7 (famille 3) et R15 (famille 8) — contre-tests des scènes matériel et sources.
 * Matériel confirmé vs déclaré, paliers jamais par défaut, connecteurs disent
 * pourquoi ils sont indisponibles, jamais demandé ≠ refusé, fuseau et confidentialité dits.
 */
class EquipmentSourcesScenesTest {

    private val zone = ZoneId.of("Europe/Paris")

    @Test
    fun `materiel - conventions dites en mots - valeurs declarees - confirmation distinguee`() {
        val bar = Equipment("bar", "Barre olympique", LoadKind.BAR_TOTAL, listOf(60.0, 62.5, 65.0), confirmed = true, tare = 20.0)
        val dbs = Equipment("db", "Haltères", LoadKind.PAIR, listOf(10.0, 12.0), confirmed = false)
        val input = Input(emptyList(), emptyList(), emptyList(), listOf(bar, dbs), Settings())
        val scene = EquipmentScenes.equipment(ContentPack.load(), input)
        assertEquals(2, scene.rows.size)
        val barRow = scene.rows.first { it.id == "bar" }
        assertTrue(barRow.conventionFr.contains("barre comprise"))
        assertTrue(barRow.conventionFr.contains("barre 20"))
        assertEquals("60 kg, 62,5 kg, 65 kg", barRow.valuesFr)
        assertEquals("Confirmé", barRow.confirmedFr)
        val dbRow = scene.rows.first { it.id == "db" }
        assertTrue("non confirmé dit : aucune progression ne s'appuie dessus",
            dbRow.confirmedFr.contains("non confirmé"))
        assertTrue("la règle des paliers est énoncée", scene.headlineFr.contains("jamais d'un incrément par défaut"))
    }

    @Test
    fun `materiel - vide - le poids du corps reste dit disponible`() {
        val scene = EquipmentScenes.equipment(
            ContentPack.load(), Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings()))
        assertTrue(scene.rows.isEmpty())
        assertTrue(scene.emptyFr!!.contains("poids du corps"))
    }

    @Test
    fun `materiel - bande elastique - valeurs nominales - pas de kg fabriques`() {
        val band = Equipment("band", "Élastique", LoadKind.BAND, bands = listOf("léger", "moyen"), confirmed = true)
        val input = Input(emptyList(), emptyList(), emptyList(), listOf(band), Settings())
        val scene = EquipmentScenes.equipment(ContentPack.load(), input)
        val row = scene.rows.single()
        assertEquals("léger, moyen", row.valuesFr)
        assertTrue(row.conventionFr.contains("résistance nominale"))
    }

    @Test
    fun `sources - connecteurs reels du registre - disponibilite et blocage dits`() {
        val scene = SourcesScenes.sources(ConnectorRegistry.all, emptySet(), zone)
        assertTrue(scene.rows.isNotEmpty())
        val available = scene.rows.filter { it.readinessFr == "Disponible" }
        assertTrue("au moins un connecteur disponible (Health Connect)", available.isNotEmpty())
        val blocked = scene.rows.filter { it.readinessFr != "Disponible" }
        assertTrue(blocked.all { it.detailFr.isNotBlank() })
        assertTrue(blocked.none { it.readinessFr.contains("non configuré") })
        assertTrue("jamais demandé ≠ refusé", scene.rows.none { it.consentStateFr.contains("Refusé") })
    }

    @Test
    fun `sources - consentement accorde - revocable - dite comme telle`() {
        val hc = ConnectorRegistry.all.first()
        val scene = SourcesScenes.sources(listOf(hc), setOf(hc.id), zone)
        assertEquals("Accordé — révocable à tout moment", scene.rows.single().consentStateFr)
    }

    @Test
    fun `sources - fuseau et confidentialite toujours dits`() {
        val scene = SourcesScenes.sources(ConnectorRegistry.all.firstOrNull()?.let { listOf(it) } ?: emptyList(), emptySet(), zone)
        assertTrue(scene.timezoneFr.contains("Europe/Paris"))
        assertTrue(scene.timezoneFr.contains("fuseau d'origine"))
        assertTrue(scene.privacyFr.contains("n'émettent rien vers l'extérieur"))
    }
}
