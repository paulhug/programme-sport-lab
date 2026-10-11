package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.GeoPoint
import com.programmesport.offline.PmTiles
import com.programmesport.offline.TilePackStore
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.outdoor.OutdoorFacade.Outcome
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Façade v5 sur runtime Android (Robolectric) : pack PMTiles Monaco (tilemaker, ODbL) installé, projeté, couverture d'un trajet. Aucun rendu de carte. */
@RunWith(AndroidJUnit4::class)
class TilePackProbeTest {
    @Test fun pack_pmtiles_monaco() {
        val bytes = Env.assetBytes("tiles/monaco-z14.pmtiles")
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        val store = OutdoorFacade.tileStorage(Files.createTempDirectory("tp").toFile())
        val meta = TilePackStore.PackMeta("MC", 1, sha, bytes.size.toLong(), LocalDate.parse("2026-10-11"), "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "openmaptiles")
        assertTrue(Env.measure("install PMTiles Monaco") { store.install(bytes.inputStream(), meta) } is TilePackStore.Install.Installed)
        val opened = Env.measure("open PMTiles Monaco") { store.open() }
        assertEquals(TilePackStore.Health.OK, opened.health["MC"])
        val t: PmTiles = opened.archives.getValue("MC")
        assertEquals(22L, t.zoomStats().sumOf { it.tiles })
        val r = Env.run52().let { it.copy(points = listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.7410, 7.4300)), segments = listOf(listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.7410, 7.4300)))) }
        val cov = (OutdoorFacade.tileCoverage(r, opened.archives.values, 14, 100.0) as Outcome.Ok).value
        assertTrue(cov.noticeFr, cov.missingTiles.isEmpty())
        assertTrue(opened.attributionsFr.single().contains("OpenStreetMap"))
    }
}
