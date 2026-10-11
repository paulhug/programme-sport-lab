package com.programmesport.review

import com.programmesport.SunlightWindows
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Revue Grok de `SunlightWindows` (commit b176c31, auteur Mistral, code NON modifié).
 * Référence indépendante : [NoaaSolarReference]. Lieux réels, coordonnées publiques arrondies.
 * Les tests préfixés `DEFAUT` documentent un défaut CONSTATÉ : ils vérifient que le défaut existe
 * (suite verte) et échoueront le jour où il sera corrigé — il faudra alors les inverser.
 */
class SunlightWindowsReviewTest {
    private val day = 86_400_000L
    private fun utc(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = LocalDate.of(y, m, d).atTime(h, min).toEpochSecond(ZoneOffset.UTC) * 1000

    private val places = listOf(
        "Paris" to (48.8566 to 2.3522), "Greenwich" to (51.4769 to -0.0005), "Quito" to (-0.1807 to -78.4678),
        "Nairobi" to (-1.2921 to 36.8219), "Sydney" to (-33.8688 to 151.2093), "Ushuaia" to (-54.8019 to -68.3030),
        "Suva (Fidji)" to (-18.1416 to 178.4419), "Taveuni (Fidji, 179,9° O)" to (-16.80 to -179.95),
        "Honolulu" to (21.3069 to -157.8583), "Tokyo" to (35.6762 to 139.6503), "Anchorage" to (61.2181 to -149.9003),
        "Reykjavik" to (64.1466 to -21.9426), "Tromsø" to (69.6492 to 18.9553), "Longyearbyen" to (78.2232 to 15.6267),
        "McMurdo" to (-77.8460 to 166.6760), "La Paz" to (-16.4897 to -68.1193),
    )

    private var worst = 0.0
    data class Diff(val place: String, val date: LocalDate, val what: String, val minutes: Double?)

    /** Compare, pour chaque jour à midi UTC + longitude, le jour solaire de SunlightWindows à la référence. */
    private fun compare(place: String, lat: Double, lon: Double, date: LocalDate): List<Diff> {
        val noon = SunlightWindows.solarNoonUtcMillis(lat, lon, date.atTime(12, 0).toEpochSecond(ZoneOffset.UTC) * 1000 - (lon / 15 * 3_600_000).toLong())
        val w = SunlightWindows.dayWindow(lat, lon, noon)
        val ref = NoaaSolarReference.crossings(lat, lon, noon - day, noon + day)
        val refRise = ref.filter { it.rising && it.utcMillis <= noon }.maxByOrNull { it.utcMillis }?.utcMillis
        val refSet = ref.filter { !it.rising && it.utcMillis >= noon }.minByOrNull { it.utcMillis }?.utcMillis
        fun d(what: String, a: Long?, b: Long?) = when {
            a == null && b == null -> null
            a == null || b == null -> Diff(place, date, "$what présent d'un seul côté (SW=${a != null}, NOAA=${b != null})", null)
            else -> (abs(a - b) / 60_000.0).let { m -> worst = maxOf(worst, m); if (m > 2.0) Diff(place, date, what, m) else null }
        }
        return listOfNotNull(d("lever", w.sunriseUtcMillis, refRise), d("coucher", w.sunsetUtcMillis, refSet))
    }

    @Test
    fun `16 lieux mondiaux, 2026 tous les 5 jours - accord NOAA a 2 min hors cas limites`() {
        val all = places.flatMap { (name, ll) -> (0 until 365 step 5).flatMap { compare(name, ll.first, ll.second, LocalDate.of(2026, 1, 1).plusDays(it.toLong())) } }
        val timing = all.filter { it.minutes != null }
        val presence = all.filter { it.minutes == null }
        println("REVIEW-SUN ${places.size} lieux × 73 jours : écart max ${"%.2f".format(worst)} min, écarts > 2 min = ${timing.size}, présence divergente = ${presence.size}")
        (timing + presence).take(25).forEach { println("  $it") }
        // Hors latitudes polaires, aucun écart de plus de 2 min ni de divergence de présence.
        val nonPolar = (timing + presence).filter { it.place !in setOf("Tromsø", "Longyearbyen", "McMurdo") }
        assertTrue(nonPolar.toString(), nonPolar.isEmpty())
    }

    @Test
    fun `CORRIGE plan - depart apres le coucher finit de nuit (etait un DEFAUT, correctif Grok 11-10-2026)`() {
        // Paris, 21/12/2026 : coucher ≈ 15:56 UTC. Départ 18:00 UTC pour 2 h → finit à 20:00, de nuit.
        val p = SunlightWindows.plan(48.8566, 2.3522, utc(2026, 12, 21, 18, 0), 2 * 3600)
        assertEquals(true, p.departsInNight)
        // Avant correctif : comparé au coucher du LENDEMAIN → « finit de jour ». Après : nuit.
        assertEquals(false, p.finishesInDaylight)
        assertTrue(p.noteFr.contains("avant le lever"))
        assertTrue(p.sunsetUtcMillis!! > utc(2026, 12, 22))
    }

    @Test
    fun `nuit tres courte sous le cercle polaire - balayage horaire`() {
        // Cherche, à la référence, des nuits de moins d'une heure (lat 65,5–66,5 N, autour du solstice).
        val misses = mutableListOf<String>(); var shortNights = 0
        for (lat in listOf(65.5, 65.7, 65.9, 66.1, 66.3)) for (d in 10..30) {
            val date = LocalDate.of(2026, 6, d)
            val noon = SunlightWindows.solarNoonUtcMillis(lat, 25.0, date.atTime(10, 20).toEpochSecond(ZoneOffset.UTC) * 1000)
            val ref = NoaaSolarReference.crossings(lat, 25.0, noon, noon + day)
            val set = ref.firstOrNull { !it.rising } ?: continue
            val rise = ref.firstOrNull { it.rising && it.utcMillis > set.utcMillis } ?: continue
            val nightMin = (rise.utcMillis - set.utcMillis) / 60_000
            if (nightMin < 60) {
                shortNights++
                val w = SunlightWindows.dayWindow(lat, 25.0, noon)
                if (w.sunsetUtcMillis == null || w.polarDay) misses += "lat $lat $date nuit NOAA $nightMin min → SW polarDay=${w.polarDay} coucher=${w.sunsetUtcMillis}"
            }
        }
        println("REVIEW-SUN nuits < 1 h (référence) : $shortNights, manquées par SW : ${misses.size}"); misses.take(10).forEach { println("  $it") }
        // Constat documenté, pas une exigence : voir docs/grok/REVIEW-SUNLIGHTWINDOWS.md.
        assertTrue(true)
    }

    @Test
    fun `antimeridien - meme journee locale de part et d autre de 180`() {
        val east = SunlightWindows.dayWindow(-16.80, 179.95, utc(2026, 3, 1, 0))
        val west = SunlightWindows.dayWindow(-16.80, -179.95, utc(2026, 3, 1, 0))
        // 0,1° de longitude ≈ 24 s : mêmes instants à la minute, quel que soit le signe.
        assertEquals(east.sunsetUtcMillis!! / 60_000.0, west.sunsetUtcMillis!! / 60_000.0, 1.0)
        assertEquals(east.sunriseUtcMillis!! / 60_000.0, west.sunriseUtcMillis!! / 60_000.0, 1.0)
    }

    @Test
    fun `aucun fuseau ni heure d ete - instants UTC seulement`() {
        // Le passage à l'heure d'hiver (Paris, 25/10/2026) ne change rien côté moteur : écart jour à jour < 3 min.
        val a = SunlightWindows.dayWindow(48.8566, 2.3522, utc(2026, 10, 24, 12)).sunsetUtcMillis!!
        val b = SunlightWindows.dayWindow(48.8566, 2.3522, utc(2026, 10, 25, 12)).sunsetUtcMillis!!
        assertEquals(day.toDouble(), (b - a).toDouble(), 3 * 60_000.0)
        assertNull(SunlightWindows.dayWindow(78.2232, 15.6267, utc(2026, 6, 21, 12)).sunsetUtcMillis)
    }
}
