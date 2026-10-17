package com.programmesport.qualif

import com.programmesport.offline.TilePackStore
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import com.programmesport.place.StoreLock
import com.programmesport.privacy.ActivityStore
import com.programmesport.privacy.TrackOrigin
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GEO-S-01 (Work S, PR #3 commentaire du 11/10 23:32 UTC, run 38183781673, source Work 3ec2c5b) : `root/.lock` posé d'avance en LIEN
 * SYMBOLIQUE vers une cible ABSENTE d'une autre racine. `StoreLock.acquire()` ouvrait `RandomAccessFile(..., "rw")` en suivant le lien :
 * installation réussie ET fichier extérieur créé (`lock.must_not_create_file_outside` rouge). Même cas sur les trois magasins qui
 * partagent StoreLock (index de lieux, cartes, activités enregistrées), plus lien vers une cible existante et stabilité de l'inode.
 */
class StoreLockLinkQualifTest {
    private val gnx = GeoNamesIndexTest.bytes("FJ")
    private fun placeMeta() = PlaceIndexStore.PackMeta("fixture", 1, PlaceIndexStore.sha256(gnx), gnx.size.toLong(), LocalDate.parse("2026-10-11"), "s", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
    private val pm by lazy { javaClass.getResourceAsStream("/tiles/monaco-z14.pmtiles")!!.readBytes() }
    private fun tileMeta() = TilePackStore.PackMeta("MC", 1, PlaceIndexStore.sha256(pm), pm.size.toLong(), LocalDate.parse("2026-10-11"), "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "omt")
    private fun activity() = ActivityStore.Activity("a1", TrackOrigin.IMPORTED_GPX, Instant.EPOCH, listOf(ActivityStore.Sample(43.7, 7.4, Instant.EPOCH)))

    /** `.lock` lié vers une cible absente : l'opération doit être refusée et AUCUN fichier ne doit apparaître hors du magasin. */
    private fun danglingLock(op: (File) -> Unit) {
        val tmp = Files.createTempDirectory("lock-adv").toFile(); val root = File(tmp, "store").apply { mkdirs() }
        val outside = File(File(tmp, "other-root").apply { mkdirs() }, "created-by-lock")
        Files.createSymbolicLink(File(root, ".lock").toPath(), outside.toPath())
        val r = runCatching { op(root) }
        assertFalse("fichier extérieur créé via le lien .lock", Files.exists(outside.toPath(), LinkOption.NOFOLLOW_LINKS))
        assertTrue("l'opération aurait dû être refusée (verrou non sûr)", r.isFailure)
        assertTrue("le lien lui-même reste en place, non suivi", Files.isSymbolicLink(File(root, ".lock").toPath()))
    }
    /** `.lock` lié vers un témoin existant : témoin intact, opération refusée. */
    private fun existingLock(op: (File) -> Unit) {
        val tmp = Files.createTempDirectory("lock-adv").toFile(); val root = File(tmp, "store").apply { mkdirs() }
        val original = "SYNTHETIC SENTINEL, NEVER A USER FILE".toByteArray()
        val sentinel = File(File(tmp, "other-root").apply { mkdirs() }, "sentinel").apply { writeBytes(original) }
        Files.createSymbolicLink(File(root, ".lock").toPath(), sentinel.toPath())
        assertTrue(runCatching { op(root) }.isFailure); assertArrayEquals(original, sentinel.readBytes())
    }

    @Test fun `GEO-S-01 index de lieux - lock lie vers cible absente`() = danglingLock { PlaceIndexStore(it).install(ByteArrayInputStream(gnx), placeMeta()) }
    @Test fun `GEO-S-01 cartes - lock lie vers cible absente`() = danglingLock { TilePackStore(it).install(ByteArrayInputStream(pm), tileMeta()) }
    @Test fun `GEO-S-01 activites enregistrees - lock lie vers cible absente`() = danglingLock { ActivityStore(it).save(activity()) }
    @Test fun `GEO-S-01 lock lie vers temoin existant - trois magasins`() {
        existingLock { PlaceIndexStore(it).install(ByteArrayInputStream(gnx), placeMeta()) }
        existingLock { TilePackStore(it).install(ByteArrayInputStream(pm), tileMeta()) }
        existingLock { ActivityStore(it).save(activity()) }
    }
    @Test fun `verrou ordinaire - inode stable entre acquisitions, jamais recree ni supprime`() {
        val root = Files.createTempDirectory("lock-ok").toFile()
        val lock = StoreLock.of(root); val f = File(root, ".lock").toPath()
        fun key() = Files.readAttributes(f, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS).fileKey()
        lock.with { }; val k1 = key(); lock.with { lock.with { } }; lock.with { }
        assertEquals(k1, key()); assertTrue(Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS))
        PlaceIndexStore(root).install(ByteArrayInputStream(gnx), placeMeta()); assertEquals(k1, key())
    }
}
