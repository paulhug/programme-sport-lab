package com.programmesport

import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Entrées GPX hostiles ou dégradées : refus propre (IllegalArgumentException) ou résultat sain, jamais d'autre exception. */
class GpxAdversarialTest {
    private val head = "<?xml version=\"1.0\"?><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\">"
    private val trk = "<trk><trkseg><trkpt lat=\"44.66\" lon=\"6.77\"/><trkpt lat=\"44.661\" lon=\"6.771\"/></trkseg></trk>"
    private fun outcome(body: String): String = try {
        val r = GpxImport.parse((head + body + "</gpx>").toByteArray(), 0)
        r.forEach { route -> assertTrue(route.points.all { it.valid() }); route.waypoints.forEach { assertTrue(it.point.valid()) } }
        "ok ${r.size}"
    } catch (e: IllegalArgumentException) { "refus" } catch (e: Throwable) { fail("${e::class.simpleName}: ${e.message} pour $body"); "" }

    @Test
    fun `valeurs hostiles - refus propre ou resultat valide`() {
        val cases = listOf(
            "<trk><trkseg><trkpt lat=\"NaN\" lon=\"6\"/><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"Infinity\" lon=\"6\"/><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"91\" lon=\"6\"/><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"44\" lon=\"181\"/><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"44\" lon=\"6\"><ele>NaN</ele></trkpt><trkpt lat=\"44.1\" lon=\"6\"/></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"44\" lon=\"6\"><ele>99999</ele></trkpt><trkpt lat=\"44.1\" lon=\"6\"/></trkseg></trk>",
            "<wpt lat=\"NaN\" lon=\"6\"/>$trk",
            "<wpt lat=\"44\" lon=\"6\"><ele>abc</ele></wpt>$trk",
            "<wpt lat=\"44\" lon=\"6\"><name>${"x".repeat(100_000)}</name></wpt>$trk",
            "<wpt lat=\"44\" lon=\"6\"><wpt lat=\"45\" lon=\"6\"/></wpt>$trk",
            (1..17).joinToString("") { "<wpt lat=\"44.$it\" lon=\"6\"/>" } + trk,
            "<wpt lat=\"44\" lon=\"6\"/>",
            "<trk><trkseg></trkseg></trk>",
            "<trk><trkseg><trkpt lat=\"44\" lon=\"6\"/></trkseg></trk>",
            "<trk><name>\u202Eevil\u202C</name><trkseg><trkpt lat=\"44\" lon=\"6\"/><trkpt lat=\"44.1\" lon=\"6\"/></trkseg></trk>",
            "<rte><rtept lat=\"44\" lon=\"6\"/><rtept lat=\"44.1\" lon=\"6\"/></rte>",
            "<trk><trkseg><trkpt lat=\" 44.0 \" lon=\"6\"/><trkpt lat=\"4.4e1\" lon=\"6\"/></trkseg></trk>",
        )
        val res = cases.map { outcome(it) }
        cases.zip(res).forEach { (c, r) -> println("GPXADV ${r.padEnd(6)} ${c.take(90)}") }
        // Constats (jalon 6) : nom de 100 000 caractères → fichier refusé entier (sûr) ; `wpt` imbriqué ignoré ;
        // contrôle bidi U+202E conservé dans le nom (affichage : Claude) ; " 44.0 " refusé alors que xsd:decimal
        // admet les espaces (sévère mais sûr) ; « 4.4e1 » refusé (xsd:decimal l'interdit, correct).
        val expected = listOf("refus", "refus", "refus", "refus", "refus", "refus", "refus", "refus", "refus", "refus", "refus",
            "ok 1", "ok 1", "refus", "refus", "refus", "ok 1", "ok 1", "refus")
        org.junit.Assert.assertEquals(expected, res)
        val nested = GpxImport.parse((head + cases[11] + "</gpx>").toByteArray(), 0).single()
        org.junit.Assert.assertEquals(listOf(GeoPoint(44.0, 6.0)), nested.waypoints.map { it.point })
        val many = GpxImport.parse((head + cases[12] + "</gpx>").toByteArray(), 0).single()
        assertTrue(many.waypoints.isEmpty() && many.notes.any { it.contains("16") || it.contains("points") })
    }

    @Test
    fun `entites et DTD - toujours refuses`() {
        val bomb = "<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY a \"aaaaaaaaaa\"><!ENTITY b \"&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;\">]><gpx version=\"1.1\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>&b;</name></trk></gpx>"
        val xxe = "<?xml version=\"1.0\"?><!DOCTYPE gpx SYSTEM \"file:///etc/passwd\"><gpx/>"
        listOf(bomb, xxe, "<?xml version=\"1.0\"?><!doctype gpx><gpx/>").forEach { x ->
            try { GpxImport.parse(x.toByteArray(), 0); fail("accepté : $x") } catch (_: IllegalArgumentException) {}
        }
    }
}
