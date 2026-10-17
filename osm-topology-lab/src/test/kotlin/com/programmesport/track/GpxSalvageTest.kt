package com.programmesport.track

import com.programmesport.GpxImport
import com.programmesport.track.GpxSalvage.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GpxSalvageTest {
    private val head = """<?xml version="1.0" encoding="UTF-8"?><gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1"><wpt lat="44.66" lon="6.78"><name>Col</name></wpt><trk><name>Sortie</name><trkseg>"""
    private fun pt(i: Int, lat: String = "${44.65 + i * 1e-4}") = """<trkpt lat="$lat" lon="6.78"><ele>${1500 + i}</ele><time>2026-10-11T${"%02d".format(8 + i / 60)}:${"%02d".format(i % 60)}:00Z</time></trkpt>"""
    private val full = head + (0 until 100).joinToString("") { pt(it) } + "</trkseg></trk></gpx>"

    @Test fun `ABSENCE demontree - GpxImport refuse tout le fichier tronque`() {
        val cut = full.take(full.length * 2 / 3).toByteArray()
        try { GpxImport.parse(cut, 0); fail("accepté") } catch (_: Exception) {}
    }

    @Test fun `tronque - points complets gardes, rien au-dela, heures et altitudes conservees, rapport`() {
        val cut = full.take(full.length * 2 / 3).toByteArray()
        val s = GpxSalvage.salvage(cut, 0) as Outcome.Salvaged
        val pts = s.routes.single().points
        assertTrue(pts.size in 60..67); assertEquals(1500.0, pts.first().elevation!!, 1e-9)
        assertTrue(pts.zipWithNext().all { (a, b) -> b.lat > a.lat })
        assertTrue(s.loss.truncatedAtLine != null); assertEquals(1, s.loss.waypointsKept)
        assertTrue(String(s.rebuiltGpx).contains("<time>2026-10-11T08:00:00Z</time>"))
        // Re-lecture des heures par le lab : alignées sur la géométrie reconstruite.
        assertTrue(GpxReceivedTimes.read(s.rebuiltGpx, s.routes, java.time.Instant.parse("2026-10-12T00:00:00Z")).flags.isEmpty())
    }

    @Test fun `point invalide au milieu - trace coupee, jamais reliee par-dessus le trou`() {
        val bad = (head + (0 until 50).joinToString("") { pt(it) } + pt(50, "95.0") + (51 until 100).joinToString("") { pt(it) } + "</trkseg></trk></gpx>").toByteArray()
        try { GpxImport.parse(bad, 0); fail() } catch (_: IllegalArgumentException) {}
        val s = GpxSalvage.salvage(bad, 0) as Outcome.Salvaged
        val r = s.routes.single()
        assertEquals(2, r.segments.size); assertEquals(listOf(50, 49), r.segments.map { it.size })
        assertEquals(1, s.loss.pointsDroppedInvalid); assertEquals(1, s.loss.segmentsSplit)
    }

    @Test fun `contre-epreuves - intact inchange, DTD, encodage, rien de valide`() {
        val ok = GpxSalvage.salvage(full.toByteArray(), 0)
        assertTrue(ok is Outcome.Intact); assertEquals(GpxImport.parse(full.toByteArray(), 0).map { it.points }, (ok as Outcome.Intact).routes.map { it.points })
        assertTrue(GpxSalvage.salvage(("<!DOCTYPE gpx [<!ENTITY x \"y\">]>" + full.take(300)).toByteArray(), 0) is Outcome.Unrecoverable)
        assertTrue(GpxSalvage.salvage(byteArrayOf(0xC3.toByte(), 0x28) + full.toByteArray(), 0) is Outcome.Unrecoverable)
        assertTrue(GpxSalvage.salvage((head + pt(1)).toByteArray(), 0) is Outcome.Unrecoverable)
        assertTrue(GpxSalvage.salvage("pas du xml".toByteArray(), 0) is Outcome.Unrecoverable)
    }

    @Test fun `noms hostiles echappes a la reconstruction`() {
        val evil = full.replace("<name>Sortie</name>", "<name>a&amp;b &lt;script&gt;</name>").take(full.length - 40).toByteArray()
        val s = GpxSalvage.salvage(evil, 0) as Outcome.Salvaged
        assertEquals("a&b <script>", s.routes.single().name)
    }
}
