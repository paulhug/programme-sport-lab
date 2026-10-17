package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import com.programmesport.outing.OutingChainScript
import com.programmesport.outing.RecordingRecovery
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Même chaîne que la JVM, exécutée dans le module Android de test.
 * Robolectric ne valide ni un GPS physique ni MapLibre.
 */
@RunWith(AndroidJUnit4::class)
class OutingChainProbeTest {
    @Test
    fun chaine_g47_g48_sous_robolectric_sans_gps_ni_carte() {
        Env.log("environnement : ${Env.label}")
        val route = Env.run52().copy(
            waypoints = listOf(
                RouteWaypoint("jonction", "fin du premier tronçon", Env.run52().segments[0].last()),
                RouteWaypoint("arrivee", "dernier point reçu", Env.run52().segments[1].last()),
            ),
            shape = RouteShape.ORDERED,
            travel = TravelMode.WALK,
        )
        val bike = BicycleRoutes.parse(
            Env.asset("brouter-public-long-loop.json"),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        val monaco = File(Env.targetContext.cacheDir, "monaco-z14.pmtiles")
        monaco.writeBytes(Env.assetBytes("tiles/monaco-z14.pmtiles"))
        val result = Env.measure("OutingChainScript run52 + vélo 210 km") {
            OutingChainScript.run(File(Env.targetContext.cacheDir, "chain"), route, bike, listOf(PmTiles.open(monaco)))
        }
        assertTrue(result.editLeftNoCurrentTrace && result.staleTokenRejected && result.sameRouteRejectedWhileEdited)
        assertTrue(result.sameTraceAfterUndo && result.cancelKeepsTraceAndKillsToken && result.confirmedBeforeStart)
        assertTrue(result.gapKeptDistance && result.pauseKeptDistance)
        assertFalse(result.reachedEnd)
        assertTrue(result.planSegments >= 2)
        assertEquals(result.savedId, result.reloadedId)
        assertEquals(0L, result.fileElapsedMs)
        assertEquals(result.liveElapsedMs, result.recovery.elapsedMs)
        assertTrue(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL in result.recovery.gaps)
        assertTrue(result.gpxFileOnly && !result.gpxRealized && result.importedNotRecalculable)
        assertFalse(result.offline.announceMapReady)
        assertFalse(result.offline.gps.permissionVerified)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, result.offline.recalc)
        assertFalse(result.bikeOffline.announceMapReady)
        assertTrue(result.loopCountedM!! > result.loopCheckedM * 3)
        Env.log("Robolectric ne couvre pas un téléphone : ${Env.label}")
    }
}
