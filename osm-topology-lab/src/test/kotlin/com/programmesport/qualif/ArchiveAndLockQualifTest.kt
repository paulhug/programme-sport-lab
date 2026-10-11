package com.programmesport.qualif

import com.programmesport.offline.PmTiles
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Mutants survivants tués : identifiants non croissants, bombe de décompression, verrou ENTRE PROCESSUS. */
class ArchiveAndLockQualifTest {
    private fun varint(o: ByteArrayOutputStream, v: Long) { var x = v; while (x >= 0x80) { o.write(((x and 0x7f) or 0x80).toInt()); x = x ushr 7 }; o.write(x.toInt()) }
    /** Archive PMTiles minimale écrite à la main : répertoire racine `root`, feuilles `leaf`, compression interne `comp`. */
    private fun archive(root: ByteArray, leaf: ByteArray = ByteArray(0), comp: Int = 1, data: ByteArray = ByteArray(16)): ByteArray {
        val h = ByteBuffer.allocate(127).order(ByteOrder.LITTLE_ENDIAN); h.put("PMTiles".toByteArray()); h.put(3)
        val rootOff = 127L; val metaOff = rootOff + root.size; val meta = "{}".toByteArray(); val leafOff = metaOff + meta.size; val dataOff = leafOff + leaf.size
        listOf(rootOff, root.size.toLong(), metaOff, meta.size.toLong(), leafOff, leaf.size.toLong(), dataOff, data.size.toLong(), 1L, 1L, 1L).forEach { h.putLong(it) }
        h.put(0); h.put(comp.toByte()); h.put(1); h.put(1); h.put(0); h.put(14); repeat(4) { h.putInt(0) }; h.put(0); h.putInt(0); h.putInt(0)
        return h.array() + root + meta + leaf + data
    }
    private fun dir(ids: List<Long>, runs: List<Long>, lens: List<Long>, offs: List<Long>) = ByteArrayOutputStream().also { o ->
        varint(o, ids.size.toLong()); var last = 0L; ids.forEach { varint(o, it - last); last = it }; runs.forEach { varint(o, it) }; lens.forEach { varint(o, it) }; offs.forEach { varint(o, it + 1) } }.toByteArray()

    @Test fun `identifiants non croissants refuses`() {
        val ok = archive(dir(listOf(1, 2), listOf(1, 1), listOf(4, 4), listOf(0, 4))); PmTiles.parse(ok)
        val o = ByteArrayOutputStream(); varint(o, 2); varint(o, 5); varint(o, 0); varint(o, 1); varint(o, 1); varint(o, 4); varint(o, 4); varint(o, 1); varint(o, 5)
        try { PmTiles.parse(archive(o.toByteArray())); fail() } catch (e: PmTiles.Invalid) { assertTrue(e.message!!.contains("croissants")) }
    }

    @Test fun `bombe de decompression dans un repertoire feuille refusee sans epuiser la memoire`() {
        val bomb = ByteArrayOutputStream().also { GZIPOutputStream(it).use { g -> val z = ByteArray(1 shl 20); repeat(80) { g.write(z) } } }.toByteArray()
        val root = ByteArrayOutputStream().also { GZIPOutputStream(it).use { g -> g.write(dir(listOf(0), listOf(0), listOf(bomb.size.toLong()), listOf(0))) } }.toByteArray()
        try { PmTiles.parse(archive(root, bomb, comp = 2)); fail() } catch (e: PmTiles.Invalid) { assertTrue(e.message, e.message!!.contains("volumineuse")) }
    }

    @Test fun `verrou entre processus - un autre processus qui tient le verrou bloque l'installation`() {
        val root = Files.createTempDirectory("xproc").toFile()
        val java = File(System.getProperty("java.home"), "bin/java").path
        val p = ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "com.programmesport.qualif.LockHolder", File(root, ".lock").path, "3000").redirectErrorStream(true).start()
        val line = p.inputStream.bufferedReader().readLine(); assertTrue(line, line == "LOCKED")
        val b = GeoNamesIndexTest.bytes("FJ"); val t0 = System.nanoTime()
        PlaceIndexStore(root).install(ByteArrayInputStream(b), PlaceIndexStore.PackMeta("FJ", 1, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse("2026-10-11"), "s", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR))
        val waited = (System.nanoTime() - t0) / 1_000_000; p.waitFor()
        assertTrue("attente $waited ms", waited >= 2000)
    }
}

/** Processus auxiliaire de test : tient le verrou de fichier du magasin pendant N ms. */
object LockHolder {
    @JvmStatic fun main(a: Array<String>) {
        RandomAccessFile(a[0], "rw").use { r -> r.channel.lock().use { println("LOCKED"); System.out.flush(); Thread.sleep(a[1].toLong()) } }
    }
}
