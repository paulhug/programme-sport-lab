package com.programmesport.review

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OfflineCoverage
import com.programmesport.RouteFreshness
import com.programmesport.RouteShape
import com.programmesport.SunlightWindows
import com.programmesport.TravelMode
import com.programmesport.track.GpxReceivedTimes
import java.time.Instant
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les quatre contre-exemples de Work (PR #3, commentaire 6109796362, 11/10/2026 ; fixture Work
 * tools/lab-compatibility/OutdoorCounterexamples.kt @ f25c2bf), repris tels quels.
 */
class WorkCounterexamplesTest {
    private val at = Instant.parse("2026-10-11T22:00:00Z")
    private fun xml(lat: Int, lon: Int) = """<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1"><trk><trkseg><trkpt lat="$lat" lon="$lon"><time>2026-10-11T12:00:00.123456789Z</time></trkpt><trkpt lat="${lat}.001" lon="${lon}.001"><time>2026-10-11T12:00:01Z</time></trkpt></trkseg></trk></gpx>""".toByteArray()

    @Test fun `CE1 - heures du fichier A jamais rattachees a la geometrie B`() {
        val a = GpxImport.parse(xml(45, 6), at.toEpochMilli()); val b = GpxImport.parse(xml(46, 7), at.toEpochMilli())
        assertEquals(Instant.parse("2026-10-11T12:00:00.123456789Z"), GpxReceivedTimes.read(xml(45, 6), a, at).forRoute(0, a.single())!!.first().first())
        val mismatched = GpxReceivedTimes.read(xml(45, 6), b, at)
        assertNull(mismatched.forRoute(0, b.single()))
        assertTrue(GpxReceivedTimes.Flag.MISALIGNED in mismatched.flags)
        assertNull("lecture A/A puis demande pour B", GpxReceivedTimes.read(xml(45, 6), a, at).forRoute(0, b.single()))
    }

    private fun <T> underLocales(f: () -> T): List<T> {
        val old = Locale.getDefault()
        try { return listOf("en-US", "ar-EG", "fa-IR", "hi-IN-u-nu-deva", "th-TH-u-nu-thai", "fr-FR").map { Locale.setDefault(Locale.forLanguageTag(it)); f() } }
        finally { Locale.setDefault(old) }
    }

    @Test fun `CE2 et CE3 - empreinte de demande et cle geometrique independantes de la locale`() {
        val req = RouteFreshness.Request(GeoPoint(45.0, 6.0), emptyList(), RouteShape.ORDERED, TravelMode.WALK)
        val route = GpxImport.parse(xml(45, 6), at.toEpochMilli()).single()
        assertEquals(1, underLocales { RouteFreshness.fingerprint(req) }.toSet().size)
        assertEquals(1, underLocales { OfflineCoverage.geometryKey(route) }.toSet().size)
        assertTrue(underLocales { OfflineCoverage.geometryKey(route) }.first().matches(Regex("[0-9a-f]{64}")))
    }

    @Test fun `cle geometrique - texte canonique inchange apres optimisation (cles stockees valides)`() {
        val r = GpxImport.parse(xml(45, 6), at.toEpochMilli()).single()
        val old = com.programmesport.RouteMath.segments(r).joinToString("/") { s -> s.joinToString(";") { "%d,%d".format(Locale.ROOT, Math.round(it.lat * 1e6), Math.round(it.lon * 1e6)) } }
        val hex = java.security.MessageDigest.getInstance("SHA-256").digest(old.encodeToByteArray()).joinToString("") { "%02x".format(Locale.ROOT, it) }
        assertEquals(hex, OfflineCoverage.geometryKey(r))
    }

    @Test fun `messages et cles du labo stables sous locale arabe`() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val r = com.programmesport.place.WorldPlaceSearch(GeoNamesHolder.idx, null).search("Genève")
            assertTrue(r.groups.isNotEmpty())
            val txt = r.groups.joinToString { it.subtitleFr + it.id }
            assertTrue("chiffres non latins dans les sorties : $txt", txt.none { it in '\u0660'..'\u0669' })
        } finally { Locale.setDefault(old) }
    }

    /**
     * CE4 - SunlightWindows (code Mistral b176c31, conservé sur instruction du propriétaire ; non modifié par Grok).
     * TÉMOIN du défaut : départ de nuit à Paris 22:00 UTC, 30 min, déclaré « finit de jour ». Échouera quand l'autorité
     * désignée corrigera : alors inverser l'assertion.
     */
    @Test fun `CE4 temoin - SunlightWindows declare de jour une arrivee nocturne (defaut conserve, non corrige par Grok)`() {
        val night = SunlightWindows.plan(48.8566, 2.3522, at.toEpochMilli(), 30 * 60)
        assertTrue(night.departsInNight == true && night.finishesInDaylight == true)
    }
}

private object GeoNamesHolder { val idx by lazy { com.programmesport.place.GeoNamesIndexTest.all } }
