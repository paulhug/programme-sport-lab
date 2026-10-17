package com.programmesport.qualif

import com.programmesport.nav.LiveGuidance
import com.programmesport.offline.TilePackStore
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import com.programmesport.privacy.ReceivedTimesStore
import com.programmesport.privacy.ResumeSnapshotStore
import com.programmesport.privacy.TrackOrigin
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GEO-STORE-04 (Work, PR #3 commentaire du 11/10 21:59, fixture tools/lab-compatibility/PlaceTemporaryCounterexamples.kt @ ce9270b) :
 * un fichier temporaire préexistant en LIEN SYMBOLIQUE (`*.part`, `manifest.json.tmp`) faisait écrire hors du magasin.
 * Mêmes cas étendus à tous les magasins Grok (cartes, instantané de reprise, heures reçues) et au manifeste lui-même lié.
 */
class TemporaryFilesQualifTest {
    private val original = "SYNTHETIC SENTINEL, NEVER A USER FILE".toByteArray()
    private fun withLink(relative: String, op: (File) -> Unit) {
        val tmp = Files.createTempDirectory("tmp-adv").toFile(); val root = File(tmp, "store").apply { mkdirs() }
        val sentinel = File(File(tmp, "outside").apply { mkdirs() }, "sentinel").apply { writeBytes(original) }
        val linked = File(root, relative).apply { parentFile.mkdirs() }; Files.createSymbolicLink(linked.toPath(), sentinel.toPath())
        runCatching { op(root) }
        assertTrue("$relative : témoin hors magasin modifié ou supprimé", sentinel.isFile); assertArrayEquals(relative, original, sentinel.readBytes())
    }
    private val gnx = GeoNamesIndexTest.bytes("FJ")
    private fun placeMeta() = PlaceIndexStore.PackMeta("fixture", 1, PlaceIndexStore.sha256(gnx), gnx.size.toLong(), LocalDate.parse("2026-10-11"), "s", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    private val pm by lazy { javaClass.getResourceAsStream("/tiles/monaco-z14.pmtiles")!!.readBytes() }
    private fun tileMeta() = TilePackStore.PackMeta("MC", 1, PlaceIndexStore.sha256(pm), pm.size.toLong(), LocalDate.parse("2026-10-11"), "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "omt")

    @Test fun `GEO-STORE-04 index - part preexistant lie`() = withLink("packs/fixture/1.gnx.part") { PlaceIndexStore(it).install(ByteArrayInputStream(gnx), placeMeta()) }
    @Test fun `GEO-STORE-04 index - manifest tmp preexistant lie`() = withLink("manifest.json.tmp") { PlaceIndexStore(it).install(ByteArrayInputStream(gnx), placeMeta()) }
    @Test fun `index - manifeste lui-meme lie (ouverture puis installation)`() = withLink("manifest.json") { val s = PlaceIndexStore(it); s.open(); s.install(ByteArrayInputStream(gnx), placeMeta()) }
    @Test fun `index - fichier de pack cible preexistant lie`() = withLink("packs/fixture/1.gnx") { PlaceIndexStore(it).install(ByteArrayInputStream(gnx), placeMeta()) }
    @Test fun `cartes - part et manifest tmp lies`() {
        withLink("packs/MC/1.pmtiles.part") { TilePackStore(it).install(ByteArrayInputStream(pm), tileMeta()) }
        withLink("manifest.json.tmp") { TilePackStore(it).install(ByteArrayInputStream(pm), tileMeta()) }
        withLink("manifest.json") { val s = TilePackStore(it); s.open(); s.install(ByteArrayInputStream(pm), tileMeta()) }
    }
    @Test fun `instantane de reprise et heures recues - temporaires lies`() {
        val snap = LiveGuidance.Snapshot("k", 10.0, LiveGuidance.State.ON_ROUTE, 1, 1.0, 1, emptySet())
        withLink("resume.json.tmp") { ResumeSnapshotStore(it, { Instant.EPOCH }).save(snap) }
        withLink("resume.json") { ResumeSnapshotStore(it, { Instant.EPOCH }).let { s -> s.load(); s.save(snap); s.clear() } }
        val h = java.security.MessageDigest.getInstance("SHA-256").digest("r1".toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        withLink("times/$h.json.tmp") { ReceivedTimesStore(it).put("r1", TrackOrigin.IMPORTED_GPX, listOf(Instant.EPOCH)) }
        withLink("times/$h.json") { val s = ReceivedTimesStore(it); s.put("r1", TrackOrigin.IMPORTED_GPX, listOf(Instant.EPOCH)); s.deleteWithRoute("r1"); s.deleteAll() }
    }
}
