package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxWaypointImportTest {
    private fun gpx(body: String) = """<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1" creator="t" xmlns="http://www.topografix.com/GPX/1/1">$body</gpx>""".encodeToByteArray()
    private val trk = """<trk><name>T</name><trkseg><trkpt lat="44.66" lon="6.77"/><trkpt lat="44.67" lon="6.78"/></trkseg></trk>"""

    @Test
    fun `wpt deviennent des etapes, dans l ordre, sans liaison au trace`() {
        val r = GpxImport.parse(gpx("""<wpt lat="44.6655" lon="6.7790"><ele>1640.5</ele><name>Ceillac &amp; église</name></wpt><wpt lat="44.6600" lon="6.7700"/>$trk"""), 0).single()
        assertEquals(listOf("Ceillac & église", "Point 2"), r.waypoints.map { it.label })
        assertEquals(listOf("gpx-wpt-1", "gpx-wpt-2"), r.waypoints.map { it.id })
        assertEquals(1640.5, r.waypoints[0].point.elevation!!, 0.0)
        assertNull(r.waypoints[1].point.elevation)
        assertEquals(2, r.points.size) // aucun point ajouté au tracé
        assertTrue(r.notes.any { "sans liaison" in it })
        RouteWaypointEdits.validate(r.waypoints)
    }

    @Test
    fun `wpt apres la trace aussi, plusieurs traces - non rattaches et dit`() {
        assertEquals(1, GpxImport.parse(gpx(trk + """<wpt lat="44.66" lon="6.77"><name>A</name></wpt>"""), 0).single().waypoints.size)
        val two = GpxImport.parse(gpx("""<wpt lat="44.66" lon="6.77"/>$trk$trk"""), 0)
        assertTrue(two.all { it.waypoints.isEmpty() && it.notes.any { n -> "non repris" in n } })
        val many = (1..17).joinToString("") { """<wpt lat="44.66" lon="6.77"/>""" }
        assertTrue(GpxImport.parse(gpx(many + trk), 0).single().let { it.waypoints.isEmpty() && it.notes.any { n -> "plus de 16" in n } })
    }

    @Test
    fun `wpt seuls ou invalides - refuses`() {
        assertThrows(IllegalArgumentException::class.java) { GpxImport.parse(gpx("""<wpt lat="44.66" lon="6.77"/>"""), 0) }
        assertThrows(IllegalArgumentException::class.java) { GpxImport.parse(gpx("""<wpt lat="95" lon="6.77"/>$trk"""), 0) }
        assertThrows(IllegalArgumentException::class.java) { GpxImport.parse(gpx("""<wpt lat="44" lon="6"><ele>99999</ele></wpt>$trk"""), 0) }
    }
}
