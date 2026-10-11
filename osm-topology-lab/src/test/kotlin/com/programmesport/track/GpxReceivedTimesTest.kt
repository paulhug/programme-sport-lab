package com.programmesport.track

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.track.GpxReceivedTimes.Flag
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxReceivedTimesTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private fun gpx(body: String) = ("<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\">$body</gpx>").toByteArray()
    private fun pt(lat: Double, t: String?) = "<trkpt lat=\"$lat\" lon=\"6.77\">${t?.let { "<time>$it</time>" } ?: ""}</trkpt>"
    private fun run(b: ByteArray) = GpxImport.parse(b, at.toEpochMilli()).let { it to GpxReceivedTimes.read(b, it, at) }

    @Test
    fun `heures recues conservees point par point, avec fuseau et fraction`() {
        val (routes, r) = run(gpx("<trk><trkseg>${pt(44.66, "2026-07-01T06:00:00Z")}${pt(44.661, "2026-07-01T08:00:30.5+02:00")}</trkseg>" +
            "<trkseg>${pt(44.67, "2026-07-01T06:10:00Z")}${pt(44.671, "2026-07-01T06:11:00Z")}</trkseg></trk>"))
        assertEquals(emptySet<Flag>(), r.flags)
        val t = r.forRoute(0, routes.single())!!
        assertEquals(listOf(Instant.parse("2026-07-01T06:00:00Z"), Instant.parse("2026-07-01T06:00:30.5Z")), t[0])
        assertEquals(2, t.size)
    }

    @Test
    fun `trace planifiee sans heure - aucune heure inventee, export sans horodatage de point`() {
        val (routes, r) = run(gpx("<trk><trkseg>${pt(44.66, null)}${pt(44.661, null)}</trkseg></trk>"))
        assertEquals(setOf(Flag.NONE_RECEIVED), r.flags)
        assertTrue(r.forRoute(0, routes.single())!!.flatten().all { it == null })
        assertTrue(!RouteExport.export(routes.single(), ExportOptions()).text.contains("<time>"))
    }

    @Test
    fun `geometrie modifiee - heures inapplicables`() {
        val (routes, r) = run(gpx("<trk><trkseg>${pt(44.66, "2026-07-01T06:00:00Z")}${pt(44.661, "2026-07-01T06:05:00Z")}</trkseg></trk>"))
        val edited = routes.single().let { it.copy(points = it.points.map { p -> p.copy(lat = p.lat + 1e-4) }, segments = it.segments.map { s -> s.map { p -> p.copy(lat = p.lat + 1e-4) } }) }
        assertNull(r.forRoute(0, edited))
    }

    @Test
    fun `contre-epreuves - sans fuseau, illisible, recul, futur, desalignement`() {
        val (_, local) = run(gpx("<trk><trkseg>${pt(44.66, "2026-07-01T06:00:00")}${pt(44.661, "hier")}</trkseg></trk>"))
        assertEquals(setOf(Flag.NO_TIMEZONE, Flag.UNPARSABLE, Flag.NONE_RECEIVED), local.flags)
        val (_, back) = run(gpx("<trk><trkseg>${pt(44.66, "2026-07-01T06:05:00Z")}${pt(44.661, "2026-07-01T06:00:00Z")}${pt(44.662, null)}</trkseg></trk>"))
        assertEquals(setOf(Flag.NON_MONOTONIC, Flag.PARTIAL), back.flags)
        val (_, fut) = run(gpx("<trk><trkseg>${pt(44.66, "2030-01-01T00:00:00Z")}${pt(44.661, "2030-01-01T00:01:00Z")}</trkseg></trk>"))
        assertTrue(Flag.FUTURE in fut.flags)
        val b = gpx("<trk><trkseg>${pt(44.66, "2026-07-01T06:00:00Z")}${pt(44.661, "2026-07-01T06:01:00Z")}</trkseg></trk>")
        val other = GpxImport.parse(gpx("<trk><trkseg>${pt(44.66, null)}${pt(44.661, null)}${pt(44.662, null)}</trkseg></trk>"), 0)
        val mis = GpxReceivedTimes.read(b, other, at)
        assertEquals(setOf(Flag.MISALIGNED), mis.flags); assertTrue(mis.times.isEmpty())
    }

    @Test
    fun `fuseaux du monde - meme instant quelle que soit l ecriture`() {
        val (routes, r) = run(gpx("<trk><trkseg>${pt(44.66, "2026-07-01T21:00:00+09:00")}${pt(44.661, "2026-07-01T00:00:00-12:00")}${pt(44.662, "2026-07-01T17:45:00+05:45")}</trkseg></trk>"))
        assertEquals(listOf("2026-07-01T12:00:00Z", "2026-07-01T12:00:00Z", "2026-07-01T12:00:00Z"), r.forRoute(0, routes.single())!![0].map { it.toString() })
        assertEquals(emptySet<Flag>(), r.flags)
    }
}
