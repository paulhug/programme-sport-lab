package com.programmesport.outing

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chaîne G47/G48 sur les fixtures déjà versionnées. Aucun recalcul, aucun téléchargement. */
class OutingChainScriptTest {
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun coords(text: String) = Json.parseToJsonElement(text).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }

    private fun run52(): RunningRoute {
        val legs = (1..2).map { i ->
            val line = coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText())
            val heights = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText())
                .jsonObject["legs"]!!.jsonObject["$i"]!!.jsonArray.map { it.jsonPrimitive.double }
            line.zip(heights) { point, height -> point.copy(elevation = height) }
        }
        val stops = listOf(
            RouteWaypoint("jonction", "fin du premier tronçon", legs[0].last()),
            RouteWaypoint("arrivee", "dernier point reçu", legs[1].last()),
        )
        return RunningRoute(
            "run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null,
            mode = RunMode.TRAIL, computedAt = 0, segments = legs, travel = TravelMode.WALK,
            closed = false, shape = RouteShape.ORDERED, waypoints = stops, source = "IGN",
        )
    }

    private fun bike() = BicycleRoutes.parse(
        File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
        RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
        0,
    )

    @Test
    fun `itineraire recu, edition, enregistrement, reprise, gpx et tuiles`() {
        val dir = java.nio.file.Files.createTempDirectory("chain").toFile()
        val archive = PmTiles.open(File(javaClass.getResource("/tiles/monaco-z14.pmtiles")!!.toURI()))
        val route = run52()
        val loop = bike()
        val result = OutingChainScript.run(dir, route, loop, listOf(archive))
        println("G49 chaîne : segments ${result.planSegments}, enregistré ${"%.1f".format(result.followRecordedM)} m, journal ${result.journalSamples}, alignement trou ${result.signalGap}, vélo ${result.bikeMillis} ms, tuiles ${result.bikeOffline.retrieval.missingTileCount}/${result.bikeOffline.retrieval.requiredTiles}")
        assertTrue(result.editLeftNoCurrentTrace)
        assertTrue(result.staleTokenRejected)
        assertTrue(result.sameRouteRejectedWhileEdited)
        assertTrue(result.sameTraceAfterUndo)
        assertTrue(result.cancelKeepsTraceAndKillsToken)
        assertTrue(result.confirmedBeforeStart)
        assertTrue(result.gapKeptDistance)
        assertTrue(result.pauseKeptDistance)
        assertFalse(result.reachedEnd)
        assertTrue(result.planSegments >= 2)
        assertEquals(result.savedId, result.reloadedId)
        assertEquals(result.followRecordedM, result.reloadedDistanceM, 0.05)
        assertTrue(result.journalSamples > 0)
        assertEquals(0L, result.fileElapsedMs)
        assertEquals(result.liveElapsedMs, result.recovery.elapsedMs)
        assertTrue(result.liveElapsedMs > 0)
        assertEquals(result.liveAscentM, result.recovery.ascentM)
        assertEquals(result.livePace, result.recovery.paceSecondsPerKm)
        assertTrue(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL in result.recovery.gaps)
        assertTrue(RecordingRecovery.Gap.ELAPSED_NOT_IN_JOURNAL !in result.recovery.gaps)
        assertTrue(RecordingRecovery.Gap.CLIMB_REPLAY_DISAGREES !in result.recovery.gaps)
        assertTrue(result.gpxFileOnly)
        assertFalse(result.gpxRealized)
        assertTrue(result.importedNotRecalculable)
        assertFalse(result.offline.announceMapReady)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, result.offline.recalc)
        assertTrue(result.offline.gps.engineWithoutNetwork)
        assertFalse(result.offline.gps.permissionVerified)
        assertFalse(result.offline.gps.providerVerified)
        assertFalse(result.bikeOffline.announceMapReady)
        assertTrue(result.bikeOffline.retrieval.missingTileCount > 0 || result.bikeOffline.map != OfflinePreparation.MapTiles.VERIFIED)
        assertTrue(loop.distanceM > 200_000)
        assertTrue("vélo ${result.bikeMillis} ms", result.bikeMillis < 60_000)
        assertTrue(result.loopCountedM!! > result.loopCheckedM * 3)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, result.offline.trace)
    }
}
