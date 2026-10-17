package com.programmesport.place

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

/**
 * Verrou d'un dossier de magasin (D-STORE-04) : exclusion entre instances du même processus (verrou JVM par chemin canonique)
 * ET entre processus (verrou de fichier `root/.lock`). Réentrant dans un même fil. Le fichier de verrou est vide et jamais supprimé
 * ni recréé : son inode reste stable, condition de l'exclusion entre processus.
 *
 * GEO-S-01 (Work S) : le fichier est ouvert SANS suivre de lien (`NOFOLLOW_LINKS` = `O_NOFOLLOW`, refus atomique à l'ouverture,
 * sans fenêtre vérification/ouverture). Un `.lock` lien symbolique, même vers une cible absente, est REFUSÉ : rien n'est créé ni
 * ouvert hors du magasin et l'opération échoue. Une entrée qui n'est pas un fichier ordinaire (dossier, tube…) est refusée aussi.
 */
class StoreLock private constructor(private val root: File, private val jvm: ReentrantLock) {
    inline fun <T> with(block: () -> T): T { acquire(); try { return block() } finally { release() } }

    private var depth = 0
    private var channel: FileChannel? = null
    private var fileLock: java.nio.channels.FileLock? = null

    fun acquire() {
        jvm.lock()
        if (depth++ == 0) try {
            root.mkdirs(); val ch = openNoFollow(File(root, ".lock")); channel = ch; fileLock = ch.lock()
        } catch (e: Exception) { depth--; runCatching { channel?.close() }; channel = null; jvm.unlock(); throw e }
    }
    fun release() {
        if (--depth == 0) { runCatching { fileLock?.release() }; runCatching { channel?.close() }; fileLock = null; channel = null }
        jvm.unlock()
    }

    companion object {
        private val locks = ConcurrentHashMap<String, StoreLock>()
        fun of(root: File): StoreLock { val key = runCatching { root.absoluteFile.normalize().path }.getOrDefault(root.path)
            return locks.computeIfAbsent(key) { StoreLock(root, ReentrantLock()) } }

        internal fun openNoFollow(f: File): FileChannel {
            val p = f.toPath()
            if (Files.isSymbolicLink(p)) throw IOException("Verrou de magasin non sûr (lien symbolique) : ${f.name}")
            val ch = try {
                FileChannel.open(p, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
            } catch (e: IOException) { throw IOException("Verrou de magasin non sûr ou inaccessible : ${f.name}", e) }
            val regular = runCatching { Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS).isRegularFile }.getOrDefault(false)
            if (!regular) { runCatching { ch.close() }; throw IOException("Verrou de magasin non sûr (pas un fichier ordinaire) : ${f.name}") }
            return ch
        }
    }
}
