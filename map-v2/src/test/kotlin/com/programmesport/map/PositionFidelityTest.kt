package com.programmesport.map

import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contre-tests géométriques. La latitude 44,660355 est celle d'une réponse IGN déjà enregistrée
 * (Guillestre, 11 octobre 2026). Ce n'est pas un lever de terrain, ni la position d'un téléphone.
 */
class PositionFidelityTest {
    private val recorded = GeoPoint(44.660355, 6.651146)

    @Test fun mercatorRoundTripStaysUnderACentimetre() {
        assertTrue(PositionFidelity.roundTripM(recorded) < 0.01)
        assertTrue(PositionFidelity.roundTripM(GeoPoint(0.0, 0.0)) < 0.01)
        assertTrue(PositionFidelity.roundTripM(GeoPoint(60.0, 179.9)) < 0.01)
        assertTrue(PositionFidelity.roundTripM(GeoPoint(-44.660355, -179.9)) < 0.01)
    }

    @Test fun fourMetreRadiusDoesNotExplainTwoHundredMetres() {
        val shown = GeoPoint(recorded.lat + 0.0018, recorded.lon)
        val gap = RouteIndex.haversine(recorded, shown)
        assertTrue("0,0018° de latitude vaut environ 200 m, pas 4 m", gap in 195.0..205.0)
        val report = PositionFidelity.classify(recorded, shown, accuracyM = 4.0, ageMillis = 1_200)
        assertEquals(PositionFidelity.Kind.OUTSIDE_REPORTED_RADIUS, report.kind)
        assertFalse(report.insideReportedRadius)
        assertTrue(report.linesFr.any { it.contains("pas une exactitude réelle") })
        assertTrue(report.linesFr.any { it.contains("point ancien") })
    }

    @Test fun identicalCoordinatesLeaveAVisualGapUnexplained() {
        val report = PositionFidelity.classify(recorded, recorded, accuracyM = 4.0)
        assertEquals(PositionFidelity.Kind.SAME_COORDINATES, report.kind)
        assertTrue(report.separationM!! < 0.05)
        assertTrue(report.linesFr.any { it.contains("n'est pas dans ces nombres") })
    }

    @Test fun swappedAxesAreNotATwoHundredMetreError() {
        val swapped = GeoPoint(recorded.lon, recorded.lat)
        val report = PositionFidelity.classify(recorded, swapped, accuracyM = 4.0)
        assertEquals(PositionFidelity.Kind.AXES_SWAPPED, report.kind)
        assertTrue(report.separationM!! > 1_000_000.0)
    }

    @Test fun eightPixelsNearZoomTwelveCanLookLikeTwoHundredMetresAndDependsOnTileSize() {
        val at256 = PositionFidelity.screenOffsetGroundM(8.0, zoom = 12.0, recorded.lat, tileSize = 256.0)
        val at512 = PositionFidelity.screenOffsetGroundM(8.0, zoom = 12.0, recorded.lat, tileSize = 512.0)
        assertTrue("tuile 256, zoom 12 : 8 px ≈ 200 m", at256 in 190.0..240.0)
        assertEquals(at256 / 2.0, at512, 0.01)
        val at16 = PositionFidelity.screenOffsetGroundM(8.0, zoom = 16.0, recorded.lat, tileSize = 256.0)
        assertTrue("le même décalage d'écran rétrécit au zoom 16", at16 < 20.0)
        val shown = GeoPoint(recorded.lat + at256 / (RouteIndex.EARTH_M * Math.PI / 180.0), recorded.lon)
        val asPixels = PositionFidelity.classify(recorded, shown, 4.0, zoom = 12.0, screenOffsetPx = 8.0, tileSize = 256.0)
        assertEquals(PositionFidelity.Kind.CONSISTENT_WITH_SCREEN_OFFSET, asPixels.kind)
        val wrongZoom = PositionFidelity.classify(recorded, shown, 4.0, zoom = 16.0, screenOffsetPx = 8.0, tileSize = 256.0)
        assertEquals(PositionFidelity.Kind.OUTSIDE_REPORTED_RADIUS, wrongZoom.kind)
    }

    @Test fun bearingAndPitchDoNotMoveTheGeographicAnchor() {
        val still = CameraState(recorded, zoom = 15.0, bearing = 90.0, pitch = 40.0)
        assertEquals(recorded.lat, still.center.lat, 0.0)
        assertEquals(recorded.lon, still.center.lon, 0.0)
        assertEquals(0.0, PositionFidelity.roundTripM(still.center), 0.01)
    }

    @Test fun asymmetricInsetMovesTheCameraNotTheFix() {
        val bounds = MapBounds(recorded.lon - 0.01, recorded.lat - 0.01, recorded.lon + 0.01, recorded.lat + 0.01)
        val cam = CameraPlanner.fit(bounds, Viewport(1080, 2000, 1f), Insets(bottom = 400), maxZoom = 16.0, tileSize = 256.0)
        val shift = RouteIndex.haversine(GeoPoint((bounds.south + bounds.north) / 2, (bounds.west + bounds.east) / 2), cam.center)
        assertTrue("une feuille basse déplace le centre écran, pas les coordonnées du fix", shift > 50.0)
        val fix = PositionFidelity.classify(recorded, recorded, 4.0)
        assertEquals(PositionFidelity.Kind.SAME_COORDINATES, fix.kind)
    }

    @Test fun invalidPointIsNotReplaced() {
        val bad = GeoPoint(95.0, 6.0)
        val report = PositionFidelity.classify(bad, recorded, 4.0)
        assertEquals(PositionFidelity.Kind.INVALID, report.kind)
        assertEquals(null, report.separationM)
    }
}
