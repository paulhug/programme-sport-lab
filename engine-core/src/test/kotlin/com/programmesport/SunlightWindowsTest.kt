package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import com.programmesport.SunlightWindows.DAY_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SunlightWindows : coucher/lever astronomiques. Les valeurs attendues viennent du calculateur
 * NOAA (gml.noaa.gov/grad/solcalc), le même modèle, réimplémenté indépendamment en Python pour
 * produire ces nombres avant d'écrire le test. Précision visée ±4 min (contrat OUTDOOR-2027 §7).
 * Aucune prétention météo : « finir de jour » est astronomique.
 */
class SunlightWindowsTest {
    private fun utc(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        Instant.ofEpochSecond(LocalDate.of(year, month, day).atTime(hour, minute).toEpochSecond(ZoneOffset.UTC)).toEpochMilli()

    private fun utcMinutes(millis: Long): Double = millis / 60_000.0

    private fun assertCloseMinutes(actual: Long?, expectedMinutesFromMidnightUtc: Double, date: Long, toleranceMin: Double = 4.0) {
        assertNotNull("attendu un événement", actual)
        val expected = date + (expectedMinutesFromMidnightUtc * 60_000).toLong()
        val diffMin = abs(actual!! - expected) / 60_000.0
        assertTrue("écart de $diffMin min > $toleranceMin", diffMin <= toleranceMin)
    }

    @Test
    fun `paris - solstice d'ete et d'hiver aux valeurs NOAA a 4 min pres`() {
        val summer = utc(2026, 6, 21)
        val w = SunlightWindows.dayWindow(48.8566, 2.3522, summer + 12 * 3_600_000L)
        assertCloseMinutes(w.sunriseUtcMillis, 3.0 * 60 + 46.0, summer)
        assertCloseMinutes(w.sunsetUtcMillis, 19.0 * 60 + 57.0, summer)
        val winter = utc(2026, 12, 21)
        val w2 = SunlightWindows.dayWindow(48.8566, 2.3522, winter + 12 * 3_600_000L)
        assertCloseMinutes(w2.sunriseUtcMillis, 7.0 * 60 + 41.0, winter)
        assertCloseMinutes(w2.sunsetUtcMillis, 15.0 * 60 + 56.0, winter)
    }

    @Test
    fun `equateur etequinoxe - jour proche de 12 h`() {
        val d = utc(2026, 3, 20)
        val w = SunlightWindows.dayWindow(0.0, 0.0, d + 12 * 3_600_000L)
        assertCloseMinutes(w.sunriseUtcMillis, 6.0 * 60 + 4.0, d)
        assertCloseMinutes(w.sunsetUtcMillis, 18.0 * 60 + 10.0, d)
    }

    @Test
    fun `guillestre point de depart du trek public - 15 juillet 2026`() {
        val d = utc(2026, 7, 15)
        val w = SunlightWindows.dayWindow(44.660287, 6.651105, d + 12 * 3_600_000L)
        assertCloseMinutes(w.sunriseUtcMillis, 4.0 * 60 + 2.0, d)
        assertCloseMinutes(w.sunsetUtcMillis, 19.0 * 60 + 16.0, d)
    }

    @Test
    fun `antimeridien - evenements traversent minuit UTC sans erreur de jour`() {
        // Fidji (lon 178°E) : journée LOCALE du 21 juin — le lever traverse minuit UTC (18:37 la
        // veille civile UTC) et le coucher reste le 21 (05:41). Ce sont des instants UTC, pas des dates.
        val d = utc(2026, 6, 21)
        val w = SunlightWindows.dayWindow(-17.7, 178.0, d)
        assertNotNull(w.sunriseUtcMillis)
        assertNotNull(w.sunsetUtcMillis)
        assertCloseMinutes(w.sunsetUtcMillis, 5.0 * 60 + 41.0, d)
        assertTrue(w.sunriseUtcMillis!! < d)
        assertTrue(d - w.sunriseUtcMillis!! < DAY_MILLIS)
    }

    @Test
    fun `jour polaire et nuit polaire - dits, jamais inventes`() {
        val summer = utc(2026, 6, 21)
        val polarDay = SunlightWindows.dayWindow(78.22, 15.65, summer + 12 * 3_600_000L)
        assertTrue(polarDay.polarDay)
        assertNull(polarDay.sunriseUtcMillis)
        assertNull(polarDay.sunsetUtcMillis)
        val winter = utc(2026, 12, 21)
        val polarNight = SunlightWindows.dayWindow(78.22, 15.65, winter + 12 * 3_600_000L)
        assertTrue(polarNight.polarNight)
        assertNull(polarNight.sunriseUtcMillis)
        assertNull(polarNight.sunsetUtcMillis)
    }

    @Test
    fun `plan - partez avant la borne pour finir de jour, et les cas honnetes`() {
        // Guillestre, 15 juillet : coucher 19:17 UTC. Sortie de 4 h partie à 14:00 → finit de jour.
        val depart = utc(2026, 7, 15, 14, 0)
        val ok = SunlightWindows.plan(44.660287, 6.651105, depart, durationSeconds = 4 * 3600)
        assertEquals(true, ok.finishesInDaylight)
        assertEquals(false, ok.departsInNight)
        assertNotNull(ok.latestDepartureUtcMillis)
        assertCloseMinutes(ok.latestDepartureUtcMillis, 15.0 * 60 + 17.0, utc(2026, 7, 15))
        assertTrue(ok.noteFr.contains("avant le coucher"))
        // Partie à 18:30 pour 4 h : finit de nuit, et « il fallait partir avant ».
        val late = SunlightWindows.plan(44.660287, 6.651105, utc(2026, 7, 15, 18, 30), 4 * 3600)
        assertEquals(false, late.finishesInDaylight)
        assertTrue(late.noteFr.contains("de nuit"))
        // Sans durée : rien n'est conclu.
        val unknown = SunlightWindows.plan(44.660287, 6.651105, depart, null)
        assertNull(unknown.finishesInDaylight)
        assertNull(unknown.latestDepartureUtcMillis)
        assertTrue(unknown.noteFr.contains("Durée non estimée"))
    }

    @Test
    fun `plan - depart de nuit et jour polaire dis`() {
        // Paris en hiver, départ 6:00 UTC (avant le lever 7:41) : départ de nuit dit.
        val night = SunlightWindows.plan(48.8566, 2.3522, utc(2026, 12, 21, 6, 0), 2 * 3600)
        assertEquals(true, night.departsInNight)
        // Jour polaire : pas de borne de fin de jour, dit tel quel, pas d'invention.
        val polar = SunlightWindows.plan(78.22, 15.65, utc(2026, 6, 21, 12, 0), 2 * 3600)
        assertTrue(polar.polarDay)
        assertNull(polar.sunsetUtcMillis)
        assertTrue(polar.noteFr.contains("jour polaire"))
        val polarNightPlan = SunlightWindows.plan(78.22, 15.65, utc(2026, 12, 21, 12, 0), 2 * 3600)
        assertTrue(polarNightPlan.polarNight)
        assertTrue(polarNightPlan.noteFr.contains("Nuit polaire"))
    }

    @Test
    fun `determinisme - meme entree, meme sortie, aucun etat interne`() {
        val d = utc(2026, 10, 11)
        val a = SunlightWindows.dayWindow(44.660287, 6.651105, d + 12 * 3_600_000L)
        val b = SunlightWindows.dayWindow(44.660287, 6.651105, d)
        assertEquals(a, b)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `latitude ou duree invalide - refuse`() {
        SunlightWindows.dayWindow(91.0, 0.0, utc(2026, 6, 21))
    }
}
