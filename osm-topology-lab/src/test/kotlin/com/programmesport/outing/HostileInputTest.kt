package com.programmesport.outing

import com.programmesport.multisport.MultisportGpx
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostileInputTest {
    @Test
    fun gpxExternalEntityDoesNotLeakALocalFile() {
        val secret = File.createTempFile("ps-secret", ".txt")
        secret.writeText("SECRET-GPS-MARKER")
        secret.deleteOnExit()
        val xml = """<?xml version="1.0"?>
            <!DOCTYPE gpx [<!ENTITY xxe SYSTEM "file://${secret.absolutePath}">]>
            <gpx><trk><name>boucle</name><type>&xxe;</type>
            <trkseg><trkpt lat="45.0" lon="6.0"></trkpt><trkpt lat="45.001" lon="6.0"></trkpt></trkseg>
            </trk></gpx>"""
        val outcome = runCatching { MultisportGpx.read(xml.toByteArray(), 0).toString() }.fold(
            onSuccess = { it },
            onFailure = { (it.message ?: "") + (it.cause?.message ?: "") },
        )
        assertFalse(outcome.contains("SECRET-GPS-MARKER"))
    }

    @Test
    fun tornJournalKeepsTheCompleteLines() {
        val root = Files.createTempDirectory("outing-torn").toFile()
        val store = OutingStore(root)
        store.appendJournal("act", GpsSample(45.0, 6.0, 0, 5.0, null, SampleUse.ACCEPTED))
        val journal = root.walkTopDown().first { it.isFile && it.parentFile.name == "journals" }
        journal.appendText("{\"lat\":45.0,\"lon\":")
        val read = store.readJournal("act")
        assertEquals(1, read.size)
        assertEquals(SampleUse.ACCEPTED, read.single().use)
    }

    @Test
    fun sampleTextDoesNotExposeCoordinates() {
        val sample = GpsSample(48.8566, 2.3522, 10, 5.0, 35.0, SampleUse.ACCEPTED)
        assertFalse(sample.toString().contains("48.8566"))
        assertFalse(sample.toString().contains("2.3522"))
        assertTrue(sample.toString().contains("masquée"))
    }

    @Test
    fun journalSymlinkIsNotFollowed() {
        val root = Files.createTempDirectory("outing-link").toFile()
        val store = OutingStore(root)
        val outside = File(root, "outside.txt")
        outside.writeText("SAFE")
        store.appendJournal("act", GpsSample(45.0, 6.0, 0, 5.0, null, SampleUse.ACCEPTED))
        val journal = File(root, "journals").listFiles()!!.first { it.name.endsWith(".json") }
        journal.delete()
        Files.createSymbolicLink(journal.toPath(), outside.toPath())
        assertTrue(runCatching { store.appendJournal("act", GpsSample(45.1, 6.1, 1, 5.0, null, SampleUse.ACCEPTED)) }.isFailure)
        assertEquals("SAFE", outside.readText())
    }
}
