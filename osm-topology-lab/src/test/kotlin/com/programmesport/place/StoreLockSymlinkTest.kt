package com.programmesport.place

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** GEO-S-01 : un `.lock` lien ne doit pas créer sa cible. Un fichier ordinaire reste le même verrou. */
class StoreLockSymlinkTest {
    @Test fun `GEO-S-01 - un lock lien ne cree pas la cible exterieure`() {
        val root = Files.createTempDirectory("geo-s-01").toFile()
        val outside = File(root.parentFile, "hors-magasin-" + System.nanoTime())
        Files.createSymbolicLink(File(root, ".lock").toPath(), outside.toPath())
        assertFalse(outside.exists())
        try {
            StoreLock.of(root).acquire()
            fail("un lien ne doit pas être ouvert")
        } catch (e: Exception) {
            assertFalse("cible créée : ${e.message}", outside.exists())
        }
    }

    @Test fun `un lock ordinaire est cree puis rouvert sans etre remplace`() {
        val root = Files.createTempDirectory("geo-s-01-ok").toFile()
        val lock = StoreLock.of(root)
        lock.acquire()
        val file = File(root, ".lock")
        assertTrue(file.isFile)
        assertFalse(Files.isSymbolicLink(file.toPath()))
        val inode = Files.readAttributes(file.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java).fileKey()
        lock.release()
        lock.acquire()
        val again = Files.readAttributes(file.toPath(), java.nio.file.attribute.BasicFileAttributes::class.java).fileKey()
        assertTrue(inode == again)
        lock.release()
    }
}
