package com.programmesport.place

import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Banc de pertinence hors France sur l'index COMPLET cities500 (~/data/geonames, hors git ; ignoré si absent).
 * Requêtes et pays attendus fixés le 11/10/2026 AVANT toute exécution ; les échecs sont publiés, pas retirés.
 */
class GeoNamesRelevanceBench {
    private val cases = listOf(
        "London" to "GB", "Sydney" to "AU", "Cairo" to "EG", "Lagos" to "NG", "Lima" to "PE", "Santiago" to "CL",
        "Córdoba" to "AR", "Valencia" to "ES", "Hamburg" to "DE", "München" to "DE", "Munich" to "DE", "Wien" to "AT",
        "Vienna" to "AT", "Praha" to "CZ", "Warszawa" to "PL", "Kraków" to "PL", "İstanbul" to "TR", "Istanbul" to "TR",
        "Mumbai" to "IN", "Bombay" to "IN", "Beijing" to "CN", "北京" to "CN", "Seoul" to "KR", "서울" to "KR",
        "Ho Chi Minh City" to "VN", "Reykjavík" to "IS", "Nuuk" to "GL", "Anchorage" to "US", "Honolulu" to "US",
        "Nairobi" to "KE", "Kathmandu" to "NP", "Chamonix" to "FR", "Zermatt" to "CH", "Queenstown" to "NZ",
    )
    @Test fun pertinence() {
        val f = File(System.getProperty("user.home"), "data/geonames/index-base.gnx")
        assumeTrue(f.isFile)
        val idx = f.inputStream().buffered().use { GeoNamesIndex.load(it) }
        var top1 = 0; var top3 = 0
        cases.forEach { (q, cc) ->
            val r = idx.find(q, 10)
            val pos = r.indexOfFirst { it.countryCode == cc }
            if (pos == 0) top1++; if (pos in 0..2) top3++
            println("PERT « $q » attendu $cc → rang ${if (pos < 0) "absent" else pos + 1} ; top3 = ${r.take(3).map { "${it.name}/${it.countryCode}/${it.population}" }}")
        }
        println("PERT top-1 $top1/${cases.size}, top-3 $top3/${cases.size}")
        assertTrue("régression de pertinence", top3 >= cases.size * 0.8)
    }
}
