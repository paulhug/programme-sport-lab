package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Lecteur PMTiles v3 contre un ORACLE INDÉPENDANT (bibliothèque Python `pmtiles` 3.4.1 de protomaps, empreintes SHA-256 par tuile) :
 * - monaco-z14.pmtiles : généré par tilemaker 3.0.0 (schéma OpenMapTiles) depuis monaco-latest.osm.pbf Geofabrik — © contributeurs OSM, ODbL ;
 * - synthetic-leaves-antimeridian.pmtiles : synthétique (répertoires feuilles, répétitions, tuiles des deux côtés de 180°), aucun contenu OSM.
 */
class PmTilesTest {
    private fun res(n: String) = File(javaClass.getResource("/tiles/$n")!!.toURI())
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
    private fun route(pts: List<GeoPoint>) = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0,
        segments = listOf(pts), travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED)

    @Test fun `identifiants Hilbert - valeurs de reference et aller-retour`() {
        assertEquals(0, PmTiles.zxyToId(0, 0, 0)); assertEquals(1, PmTiles.zxyToId(1, 0, 0)); assertEquals(2, PmTiles.zxyToId(1, 0, 1))
        assertEquals(3, PmTiles.zxyToId(1, 1, 1)); assertEquals(4, PmTiles.zxyToId(1, 1, 0)); assertEquals(5, PmTiles.zxyToId(2, 0, 0))
        val rnd = Random(3)
        repeat(5000) { val z = rnd.nextInt(0, 27); val x = rnd.nextInt(1 shl z); val y = rnd.nextInt(1 shl z)
            assertEquals(Triple(z, x, y), PmTiles.idToZxy(PmTiles.zxyToId(z, x, y))) }
    }

    @Test fun `Monaco tilemaker - chaque tuile identique a l'oracle, statistiques par zoom, metadonnees`() {
        val t = PmTiles.open(res("monaco-z14.pmtiles"))
        assertEquals(0, t.header.minZoom); assertEquals(14, t.header.maxZoom); assertEquals(2, t.header.tileCompression); assertEquals(1, t.header.tileType)
        assertTrue(t.header.minLon in 7.40..7.42 && t.header.maxLon in 7.59..7.60)
        val oracle = res("monaco-z14.oracle.tsv").readLines().filter { it.isNotBlank() }.map { it.split('\t') }
        oracle.forEach { (z, x, y, h) -> assertEquals("$z/$x/$y", h, sha(t.tile(z.toInt(), x.toInt(), y.toInt())!!)) }
        assertEquals(oracle.size.toLong(), t.zoomStats().sumOf { it.tiles })
        assertNull(t.tile(14, 0, 0)); assertNull(t.tile(15, 0, 0)); assertNull(t.tile(14, -1, 0)); assertNull(t.tile(3, 99, 0))
        assertTrue(t.metadataJson().contains("vector_layers"))
        assertEquals("défaut d'en-tête tilemaker 3.0.0 signalé", 1, t.warningsFr.size)
        assertTrue(PmTiles.open(res("synthetic-leaves-antimeridian.pmtiles")).warningsFr.isEmpty())
    }

    @Test fun `repertoires feuilles et repetitions - empreinte globale egale a l'oracle`() {
        val t = PmTiles.open(res("synthetic-leaves-antimeridian.pmtiles"))
        assertTrue("archive avec feuilles", t.header.leafLength > 0)
        val o = res("synthetic-leaves-antimeridian.oracle.txt").readLines()
        val count = o[0].removePrefix("count=").toInt(); val digest = o[1].removePrefix("digest=")
        val lines = t.entries().flatMap { e -> (0 until e.runLength).asSequence().map { k -> PmTiles.idToZxy(e.tileId + k) } }
            .map { (z, x, y) -> "$z/$x/$y:" + sha(t.tile(z, x, y)!!) }.toList().sorted()
        assertEquals(count, lines.size); assertEquals(digest, sha(lines.joinToString("\n").toByteArray()))
        o.drop(2).filter { it.isNotBlank() }.forEach { l -> val (zxy, h) = l.split(':'); val (z, x, y) = zxy.split('/').map(String::toInt); assertEquals(l, h, sha(t.tile(z, x, y)!!)) }
        assertArrayEquals(t.tile(2, 0, 0), t.tile(2, 3, 3))  // répétition (run-length)
    }

    @Test fun `archives corrompues - toujours Invalid type, jamais une autre exception ni une lecture partielle`() {
        val good = res("synthetic-leaves-antimeridian.pmtiles").readBytes()
        fun bad(b: ByteArray, why: String) { try { PmTiles.parse(b); fail(why) } catch (e: PmTiles.Invalid) { } }
        bad(ByteArray(0), "vide"); bad(good.copyOf(126), "en-tête tronqué"); bad(good.copyOf(good.size / 2), "moitié")
        bad(good.copyOf().also { it[0] = 'X'.code.toByte() }, "signature"); bad(good.copyOf().also { it[7] = 2 }, "version 2")
        bad(good.copyOf().also { java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(8, good.size.toLong() + 10) }, "racine hors archive")
        bad(good.copyOf().also { java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(8, -5) }, "décalage négatif")
        bad(good.copyOf().also { it[100] = 15; it[101] = 3 }, "zooms inversés")
        // Fuzz : 600 archives altérées (octets du répertoire racine, des feuilles, de l'en-tête) : Invalid ou lecture cohérente.
        val rnd = Random(11); var refused = 0
        repeat(600) { val b = good.copyOf(); repeat(rnd.nextInt(1, 6)) { val i = when (rnd.nextInt(3)) { 0 -> rnd.nextInt(127); 1 -> 127 + rnd.nextInt(16_384); else -> rnd.nextInt(b.size) }; b[i] = rnd.nextInt(256).toByte() }
            try { val t = PmTiles.parse(b); t.entries().take(50).forEach { e -> val (z, x, y) = PmTiles.idToZxy(e.tileId); t.tile(z, x, y) } }
            catch (e: PmTiles.Invalid) { refused++ } }
        assertTrue("des altérations sont refusées ($refused)", refused > 100)
    }

    @Test fun `couverture le long d'un itineraire - Monaco complet z14, sortie de zone signalee`() {
        val t = PmTiles.open(res("monaco-z14.pmtiles"))
        val inside = route(listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.7396, 7.4270), GeoPoint(43.7410, 7.4300)))
        val r = TileCoverage.check(inside, listOf(t), 14, marginM = 100.0); assertTrue(r.noticeFr, r.missingTiles.isEmpty())
        val out = route(listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.80, 7.55)))
        val r2 = TileCoverage.check(out, listOf(t), 14, marginM = 100.0); assertTrue(r2.missingTiles.isNotEmpty() && r2.coveredFraction < 1)
        assertTrue("incomplète" in r2.noticeFr)
        assertTrue(TileCoverage.check(inside, listOf(t), 15).missingTiles.isNotEmpty())  // zoom absent de l'archive
    }

    @Test fun `couverture a travers l'antimeridien - colonnes 255 et 0 au zoom 8`() {
        val t = PmTiles.open(res("synthetic-leaves-antimeridian.pmtiles"))
        val fiji = route(listOf(GeoPoint(-16.9, 179.3), GeoPoint(-16.95, 179.95), GeoPoint(-17.0, -179.6), GeoPoint(-17.1, -179.0)))
        val r = TileCoverage.check(fiji, listOf(t), 8, marginM = 500.0)
        assertTrue(r.noticeFr + r.missingTiles, r.missingTiles.isEmpty())
        val cols = (0..3).map { PmTiles.lonLatToTile(fiji.points[it].lon, fiji.points[it].lat, 8).first }.toSet(); assertTrue(255 in cols && 0 in cols)
        val far = route(listOf(GeoPoint(-17.0, 170.0), GeoPoint(-17.0, 170.5)))
        assertFalse(TileCoverage.check(far, listOf(t), 8).missingTiles.isEmpty())
    }

    // ---- Magasin de packs (mêmes garanties que PlaceIndexStore après GEO-STORE) ----
    private val bytes by lazy { res("monaco-z14.pmtiles").readBytes() }
    private fun meta(p: String, v: Int, b: ByteArray = bytes, lic: String = "ODbL 1.0") = TilePackStore.PackMeta(p, v, sha(b), b.size.toLong(), LocalDate.parse("2026-10-11"), lic, TilePackStore.OSM_ATTRIBUTION_FR, "openmaptiles/tilemaker-3.0.0")
    private fun tmp() = Files.createTempDirectory("tiles").toFile()
    private fun wire(m: TilePackStore.PackMeta) = """{"pack":"${m.pack}","version":"${m.version}","sha256":"${m.sha256}","bytes":"${m.bytes}","dataDate":"2026-10-11","licence":"ODbL","attributionFr":"a","schema":"s"}"""

    @Test fun `magasin - installation, ouverture, attribution ODbL, retour arriere`() {
        val s = TilePackStore(tmp())
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 1)) is TilePackStore.Install.Installed)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 2)) is TilePackStore.Install.Installed)
        val o = s.open(); assertEquals(TilePackStore.Health.OK, o.health["MC"]); assertTrue(o.attributionsFr.single().contains("OpenStreetMap"))
        assertTrue(s.rollback("MC")); assertEquals(TilePackStore.Health.OK, s.open().health["MC"])
    }

    @Test fun `magasin - refus empreinte, archive invalide a empreinte juste, licence absente, version ancienne`() {
        val s = TilePackStore(tmp())
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 1).copy(sha256 = "0".repeat(64))) is TilePackStore.Install.Rejected)
        val broken = bytes.copyOf().also { it[0] = 'X'.code.toByte() }
        val r = s.install(ByteArrayInputStream(broken), meta("MC", 1, broken)); assertTrue(r.toString(), r is TilePackStore.Install.Rejected && "PMTiles" in r.reasonFr)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 1, lic = "propriétaire")) is TilePackStore.Install.Rejected)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 1)) is TilePackStore.Install.Installed)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 1)) is TilePackStore.Install.Rejected)
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("../x", 2)) is TilePackStore.Install.Rejected)
    }

    @Test fun `magasin - manifeste altere, chemin hors magasin, lien symbolique, interruption`() {
        val parent = tmp(); val root = File(parent, "store").apply { mkdirs() }; val outside = File(parent, "outside").apply { mkdirs() }
        val sentinel = File(outside, "9.pmtiles").apply { writeBytes(bytes) }
        File(root, "packs/MC").mkdirs(); File(root, "packs/MC/1.pmtiles").writeBytes(bytes)
        File(root, "manifest.json").writeText("""{"format":"programme-sport-tile-pack/1","packs":{"MC":{"active":${wire(meta("../../outside", 9))},"previous":${wire(meta("MC", 1))}}}}""")
        val s = TilePackStore(root)
        assertFalse(s.rollback("MC")); assertTrue(sentinel.isFile); assertEquals(TilePackStore.Health.INVALID_ENTRY, s.open().health["MC"])
        File(root, "manifest.json").writeText("{}"); assertTrue(s.open().notesFr.isNotEmpty())
        assertTrue(s.install(ByteArrayInputStream(bytes), meta("MC", 3)) is TilePackStore.Install.Rejected)
        val root2 = File(parent, "s2"); File(root2, "packs").mkdirs(); Files.createSymbolicLink(File(root2, "packs/MC").toPath(), outside.toPath())
        assertTrue(TilePackStore(root2).install(ByteArrayInputStream(bytes), meta("MC", 1)) is TilePackStore.Install.Rejected); assertFalse(File(outside, "1.pmtiles").exists())
        val root3 = tmp(); val s3 = TilePackStore(root3); s3.install(ByteArrayInputStream(bytes), meta("MC", 1))
        File(root3, "packs/MC/2.pmtiles.part").writeBytes(bytes.copyOf(500))
        assertEquals(TilePackStore.Health.OK, s3.open().health["MC"]); assertFalse(File(root3, "packs/MC/2.pmtiles.part").exists())
        File(root3, "packs/MC/1.pmtiles").writeBytes(bytes.copyOf(bytes.size - 10)); assertEquals(TilePackStore.Health.CORRUPT, s3.open().health["MC"])
    }

    /** Banc : archive Andorre générée localement (si présente), statistiques par zoom et temps d'ouverture. */
    @Test fun `banc - Andorre si disponible`() {
        val f = File(System.getProperty("user.home"), "data/osm/andorra-z14.pmtiles"); if (!f.isFile) return
        val t0 = System.nanoTime(); val t = PmTiles.open(f); val open = (System.nanoTime() - t0) / 1e6
        val st = t.zoomStats()
        println("TILES andorre ${f.length()} o, ouverture+validation ${"%.1f".format(java.util.Locale.ROOT, open)} ms ; " + st.joinToString { "z${it.zoom}:${it.tiles}t/${it.bytes / 1024}Kio" })
        val t1 = System.nanoTime(); var n = 0; t.entries().forEach { val (z, x, y) = PmTiles.idToZxy(it.tileId); t.tile(z, x, y); n++ }
        println("TILES andorre lecture de $n tuiles : ${"%.1f".format(java.util.Locale.ROOT, (System.nanoTime() - t1) / 1e6)} ms")
    }
}
