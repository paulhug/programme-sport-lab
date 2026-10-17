package com.programmesport.offline

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.ItineraryHold
import com.programmesport.MapBounds
import com.programmesport.OfflineMapManifest
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.CoursePlan
import com.programmesport.outing.GpxExchange
import com.programmesport.outing.GpxIntake
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Stage
import com.programmesport.outing.StageRole
import com.programmesport.place.GeoNamesIndexTest
import com.programmesport.place.PlaceIndexStore
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Préparation hors ligne sur les fixtures déjà dans le dépôt.
 * Monaco z14 et l'archive synthétique d'antiméridien sont lus. Andorre n'est pas téléchargée.
 * Aucune de ces assertions n'est une carte sur un téléphone.
 */
class OfflinePreparationTest {
    private val day = LocalDate.parse("2026-10-17")
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private val monaco = listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.7396, 7.4270), GeoPoint(43.7410, 7.4300))
    private val leaving = listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.80, 7.55))
    private val fiji = listOf(
        GeoPoint(-16.9, 179.3), GeoPoint(-16.95, 179.95), GeoPoint(-17.0, -179.6), GeoPoint(-17.1, -179.0),
    )

    @Test
    fun `urbain - tuiles Monaco lues au zoom 14, pas au zoom 15, emprise seule refusee`() {
        val dir = tmp()
        val store = installMonaco(dir)
        val route = routeOf(monaco)
        val hold = holdCurrent(route)
        val pack = File(dir, "packs/MC/1.pmtiles")
        val ready = OfflinePreparation.assess(route, hold, store, today = day)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, ready.trace)
        assertEquals(OfflinePreparation.MapTiles.VERIFIED, ready.map)
        assertEquals(OfflinePreparation.Integrity.VALID, ready.integrity)
        assertTrue(ready.announceMapReady)
        assertEquals(0, ready.retrieval.missingTileCount)
        assertTrue(ready.retrieval.fetchParts.isEmpty())
        assertTrue(ready.osmAttributionsFr.single().contains("OpenStreetMap"))
        assertTrue(ready.placeAttributionsFr.isEmpty())
        assertEquals(OfflinePreparation.Places.INDEX_ABSENT, ready.places)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, ready.recalc)
        assertTrue(hold.recalculable())
        assertTrue(pack.isFile)

        val manifest = manifestOf(route)
        val boundsOnly = OfflinePreparation.assess(route, boundsManifest = manifest, today = day)
        assertEquals(true, boundsOnly.boundsWouldSayCovered)
        assertFalse(boundsOnly.announceMapReady)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, boundsOnly.map)
        assertTrue(boundsOnly.noticeFr.contains("emprise"))

        val tooFine = OfflinePreparation.assess(route, hold, store, zoom = 15, today = day, boundsManifest = manifest)
        assertTrue(tooFine.retrieval.missingTileCount > 0)
        assertFalse(tooFine.announceMapReady)
        assertTrue(tooFine.map != OfflinePreparation.MapTiles.VERIFIED)
        assertEquals(true, tooFine.boundsWouldSayCovered)
        assertTrue(pack.isFile)
    }

    @Test
    fun `couverture partielle - une tuile lue ne couvre pas la sortie de Monaco`() {
        val store = installMonaco()
        val report = OfflinePreparation.assess(routeOf(leaving), tiles = store, today = day)
        assertTrue(report.retrieval.presentTiles > 0)
        assertTrue(report.retrieval.missingTileCount > 0)
        assertEquals(OfflinePreparation.MapTiles.PARTIAL, report.map)
        assertFalse(report.announceMapReady)
        assertTrue(report.retrieval.missingTilesSample.isNotEmpty())
        assertTrue(report.retrieval.missingTilesSample.size <= OfflinePreparation.TILE_SAMPLE)
        assertTrue(report.noticeFr.contains("pas celles déjà lues"))
    }

    @Test
    fun `fichier corrompu ou perime - le badge reste eteint et le fichier n est pas efface`() {
        val rootDir = tmp()
        val store = installMonaco(rootDir)
        val pack = File(rootDir, "packs/MC/1.pmtiles")
        val size = pack.length()
        val broken = pack.readBytes()
        broken[64] = (broken[64].toInt() xor 0x5a).toByte()
        pack.writeBytes(broken)
        val corrupt = OfflinePreparation.assess(routeOf(monaco), tiles = store, today = day)
        assertEquals(OfflinePreparation.MapTiles.UNUSABLE, corrupt.map)
        assertEquals(OfflinePreparation.Integrity.CORRUPT, corrupt.integrity)
        assertFalse(corrupt.announceMapReady)
        assertTrue(pack.isFile)
        assertEquals(size, pack.length())

        val staleRoot = tmp()
        val stale = installMonaco(staleRoot, "2024-01-01")
        val aged = OfflinePreparation.assess(routeOf(monaco), tiles = stale, today = day)
        assertEquals(OfflinePreparation.MapTiles.VERIFIED, aged.map)
        assertEquals(OfflinePreparation.Integrity.STALE, aged.integrity)
        assertFalse(aged.announceMapReady)
        assertTrue(aged.noticeFr.contains("périmé"))
        assertTrue(File(staleRoot, "packs/MC/1.pmtiles").isFile)
    }

    @Test
    fun `index de lieux - absent, utilisable, perime, attributions non melangees`() {
        val tiles = installMonaco()
        val empty = PlaceIndexStore(tmp())
        val absent = OfflinePreparation.assess(routeOf(monaco), tiles = tiles, places = empty, today = day)
        assertEquals(OfflinePreparation.Places.INDEX_ABSENT, absent.places)
        assertTrue(absent.announceMapReady)
        assertTrue(absent.osmAttributionsFr.none { it.contains("GeoNames") })

        val placeRoot = tmp()
        val places = PlaceIndexStore(placeRoot)
        val bytes = GeoNamesIndexTest.bytes("FR")
        val meta = PlaceIndexStore.PackMeta(
            "FR", 1, PlaceIndexStore.sha256(bytes), bytes.size.toLong(), day,
            "9c6c6ea1", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR,
        )
        assertTrue(places.install(ByteArrayInputStream(bytes), meta) is PlaceIndexStore.Install.Installed)
        val usable = OfflinePreparation.assess(routeOf(monaco), tiles = tiles, places = places, today = day)
        assertEquals(OfflinePreparation.Places.INDEX_USABLE, usable.places)
        assertTrue(usable.placeAttributionsFr.single().contains("GeoNames"))
        assertTrue(usable.osmAttributionsFr.single().contains("OpenStreetMap"))
        assertTrue(usable.placeAttributionsFr.none { it.contains("OpenStreetMap") })
        assertTrue(usable.osmAttributionsFr.none { it.contains("GeoNames") })
        assertTrue(usable.announceMapReady)

        val oldRoot = tmp()
        val old = PlaceIndexStore(oldRoot)
        val oldMeta = meta.copy(dataDate = LocalDate.parse("2024-01-01"))
        assertTrue(old.install(ByteArrayInputStream(bytes), oldMeta) is PlaceIndexStore.Install.Installed)
        val aged = OfflinePreparation.assess(routeOf(monaco), tiles = tiles, places = old, today = day)
        assertEquals(OfflinePreparation.Places.INDEX_USABLE, aged.places)
        assertEquals(OfflinePreparation.MapTiles.VERIFIED, aged.map)
        assertEquals(OfflinePreparation.Integrity.STALE, aged.integrity)
        assertFalse(aged.announceMapReady)
    }

    @Test
    fun `modification d etape - l ancien trait n est plus pret, les packs restent`() {
        val rootDir = tmp()
        val store = installMonaco(rootDir)
        val pack = File(rootDir, "packs/MC/1.pmtiles")
        val before = pack.length()
        val route = routeOf(monaco)
        val hold = holdCurrent(route)
        val ready = OfflinePreparation.assess(route, hold, store, today = day)
        assertTrue(ready.announceMapReady)
        val kept = ready.retrieval.corridor.parts.map { it.bounds }
        assertTrue(kept.isNotEmpty())

        hold.replace("s1", "dehors", leaving.last())
        assertNull(hold.current())
        val stale = OfflinePreparation.assess(route, hold, store, today = day, previousBounds = kept)
        assertEquals(OfflinePreparation.Trace.NOT_CURRENT, stale.trace)
        assertFalse(stale.announceMapReady)
        assertEquals(before, pack.length())

        val nextStops = listOf(RouteWaypoint("s0", "e0", monaco[1]), RouteWaypoint("s1", "dehors", leaving.last()))
        val next = route.copy(points = leaving, waypoints = nextStops, origin = leaving.first())
        assertNotNull(hold.offer(next, hold.revision))
        val again = OfflinePreparation.assess(next, hold, store, today = day, previousBounds = kept)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, again.trace)
        assertFalse(again.announceMapReady)
        assertTrue(again.retrieval.missingTileCount > 0)
        assertTrue(again.retrieval.reuseBounds.isNotEmpty())
        assertEquals(before, pack.length())
        assertTrue(again.noticeFr.contains("Ne pas afficher"))
    }

    @Test
    fun `boucle repetee - la geometrie stockee n est verifiee qu une fois`() {
        val plan = CoursePlan(
            "loop", "boucle", OutdoorKind.RUN,
            listOf(Stage("s", StageRole.LOOP, monaco, repeats = 4)),
        )
        val once = OfflinePreparation.storedOnce(plan)!!
        assertEquals(1, once.segments.size)
        val report = OfflinePreparation.assess(once, tiles = installMonaco(), repeats = 4, today = day)
        val base = monaco.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }
        assertEquals(base, report.checkedLengthM, 0.01)
        assertTrue(plan.distanceM!! > report.checkedLengthM * 3)
        assertEquals(4, report.repeatFactor)
        assertTrue(report.announceMapReady)
        assertTrue(report.noticeFr.contains("4 répétitions"))
        val expanded = routeOf(monaco + monaco.drop(1) + monaco.drop(1) + monaco.drop(1))
        val longer = OfflinePreparation.assess(expanded, tiles = installMonaco(), today = day)
        assertTrue(longer.checkedLengthM > report.checkedLengthM * 3)
    }

    @Test
    fun `gpx importe - fichier seulement, pas une activite, pas recalculable`() {
        val gpx = gpxOf(monaco)
        val intake = GpxExchange.intake(gpx)
        assertTrue(intake is GpxIntake.FileOnly)
        val file = intake as GpxIntake.FileOnly
        assertFalse(file.realizedActivity)
        val route = routeOf(file.track.points, imported = true)
        val hold = holdImported(route)
        assertTrue(!hold.recalculable())
        val report = OfflinePreparation.assess(route, hold, installMonaco(), today = day)
        assertEquals(OfflinePreparation.Recalc.IMPORTED_NOT_RECALCULABLE, report.recalc)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, report.trace)
        assertTrue(report.announceMapReady)
        assertTrue(report.noticeFr.contains("importé"))
        hold.remove("s0")
        val after = OfflinePreparation.assess(route, hold, installMonaco(), today = day)
        assertNull(hold.current())
        assertEquals(OfflinePreparation.Trace.NOT_CURRENT, after.trace)
        assertEquals(OfflinePreparation.Recalc.IMPORTED_NOT_RECALCULABLE, after.recalc)
        assertFalse(after.announceMapReady)
        assertEquals(route.points, hold.archivedPoints)
    }

    @Test
    fun `trail montagne - pas de tuile locale, Andorre non telechargee`() {
        val legs = (1..2).map { coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$it.json").readText()) }
        val plan = CoursePlan(
            "run52", "Ceillac", OutdoorKind.HIKE,
            legs.mapIndexed { i, leg -> Stage("leg-$i", StageRole.LINK, leg) },
        )
        val route = OfflinePreparation.storedOnce(plan)!!
        assertEquals(2, route.segments.size)
        val base = legs.sumOf { leg -> leg.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } }
        val gap = RouteMath.distance(legs[0].last(), legs[1].first())
        assertTrue(gap > 1.0)
        val report = OfflinePreparation.assess(route, today = day)
        assertEquals(base, report.checkedLengthM, 0.01)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, report.map)
        assertFalse(report.announceMapReady)
        assertEquals(OfflinePreparation.Integrity.NONE, report.integrity)
        assertTrue(report.retrieval.corridor.parts.isNotEmpty())
        val andorra = File(System.getProperty("user.home"), "data/osm/andorra-z14.pmtiles")
        if (andorra.isFile) {
            val opened = OfflinePreparation.assess(route, openedArchives = listOf(PmTiles.open(andorra)), today = day)
            assertFalse(opened.announceMapReady)
            assertTrue(opened.retrieval.missingTileCount > 0)
            assertTrue(opened.osmAttributionsFr.isEmpty())
        }
    }

    @Test
    fun `velo 210 km - Monaco ne couvre pas la boucle, duree mesuree`() {
        val bike = BicycleRoutes.parse(
            File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        val started = System.nanoTime()
        val report = OfflinePreparation.assess(bike, tiles = installMonaco(), today = day)
        val ms = (System.nanoTime() - started) / 1_000_000
        println("G48 vélo ${bike.points.size} points, ${"%.0f".format(bike.distanceM)} m, ${report.retrieval.corridor.parts.size} emprises, ${report.retrieval.requiredTiles} tuiles, ${report.retrieval.missingTileCount} manquantes, ${ms} ms")
        assertTrue(bike.distanceM > 200_000)
        assertFalse(report.announceMapReady)
        assertTrue(report.map == OfflinePreparation.MapTiles.NOT_INSTALLED || report.tileFraction == 0.0)
        assertTrue(report.retrieval.corridor.parts.size >= 2)
        assertTrue("préparation trop lente : ${ms} ms", ms < 60_000)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, report.recalc)
    }

    @Test
    fun `antimeridien - tuiles lues des deux cotes, aucune licence OSM inventee`() {
        val archive = PmTiles.open(res("synthetic-leaves-antimeridian.pmtiles"))
        val route = routeOf(fiji, imported = true)
        val report = OfflinePreparation.assess(route, openedArchives = listOf(archive), zoom = 8, marginM = 500.0, today = day)
        assertEquals(OfflinePreparation.MapTiles.VERIFIED, report.map)
        assertEquals(0, report.retrieval.missingTileCount)
        assertTrue(report.announceMapReady)
        assertTrue(report.osmAttributionsFr.isEmpty())
        assertEquals(OfflinePreparation.Recalc.IMPORTED_NOT_RECALCULABLE, report.recalc)
        if (report.retrieval.corridor.parts.isEmpty()) assertTrue(report.retrieval.corridorRefused)
        val short = routeOf(
            listOf(GeoPoint(-16.8, 179.95), GeoPoint(-16.8, 179.99), GeoPoint(-16.8, -179.99), GeoPoint(-16.8, -179.95)),
            imported = true,
        )
        val split = OfflinePreparation.assess(short, openedArchives = listOf(archive), zoom = 8, marginM = 500.0, today = day)
        assertFalse(split.retrieval.corridorRefused)
        assertTrue(split.retrieval.corridor.parts.none { it.bounds.west < -170 && it.bounds.east > 170 })
        assertTrue(split.retrieval.corridor.parts.any { it.bounds.west > 170 })
        assertTrue(split.retrieval.corridor.parts.any { it.bounds.east < -170 })
        assertTrue(split.osmAttributionsFr.isEmpty())
        val far = OfflinePreparation.assess(
            routeOf(listOf(GeoPoint(-17.0, 170.0), GeoPoint(-17.0, 170.5))),
            openedArchives = listOf(archive), zoom = 8, today = day,
        )
        assertTrue(far.retrieval.missingTileCount > 0)
        assertFalse(far.announceMapReady)
    }

    @Test
    fun `sans reseau - suivi moteur local, recalcul non, telephone non verifie`() {
        val route = routeOf(monaco)
        val hold = holdCurrent(route)
        val report = OfflinePreparation.assess(route, hold, installMonaco(), today = day)
        assertTrue(report.gps.engineWithoutNetwork)
        assertFalse(report.gps.permissionVerified)
        assertFalse(report.gps.providerVerified)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, report.recalc)
        assertTrue(report.noticeFr.contains("permission"))
        assertTrue(report.noticeFr.contains("IGN") || report.noticeFr.contains("BRouter"))

        hold.setSourceAvailable(false)
        hold.remove("s1")
        val noSource = OfflinePreparation.assess(route, hold, today = day)
        assertEquals(ItineraryHold.Status.SOURCE_INSUFFICIENT, hold.status())
        assertEquals(OfflinePreparation.Recalc.SOURCE_UNAVAILABLE, noSource.recalc)
        assertFalse(noSource.announceMapReady)

        val origin = monaco.first()
        val stop = RouteWaypoint("a", "a", monaco[1])
        val impossible = ItineraryHold(origin, listOf(stop), RouteShape.ORDERED, TravelMode.WALK)
        impossible.insert(1, RouteWaypoint("dup", "double", monaco[1]))
        val refused = OfflinePreparation.assess(route, impossible, today = day)
        assertEquals(ItineraryHold.Status.RECALC_IMPOSSIBLE, impossible.status())
        assertEquals(OfflinePreparation.Recalc.REQUEST_IMPOSSIBLE, refused.recalc)
        assertEquals(OfflinePreparation.Trace.NOT_CURRENT, refused.trace)
        assertFalse(refused.announceMapReady)
    }

    private fun routeOf(pts: List<GeoPoint>, imported: Boolean = false): RunningRoute {
        val stops = pts.drop(1).mapIndexed { i, p -> RouteWaypoint("s$i", "e$i", p) }
        val meters = pts.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) }.coerceAtLeast(1.0)
        return RunningRoute(
            "r", "r", pts.first(), pts, meters, null, null,
            mode = RunMode.EASY, computedAt = 0, waypoints = stops, imported = imported,
            closed = false, travel = TravelMode.WALK, shape = RouteShape.ORDERED,
        )
    }

    private fun holdCurrent(route: RunningRoute): ItineraryHold {
        val hold = ItineraryHold(route.origin, route.waypoints, route.shape, route.travel)
        assertNotNull(hold.offer(route, hold.revision))
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        return hold
    }

    private fun holdImported(route: RunningRoute): ItineraryHold {
        val hold = ItineraryHold(route.origin, route.waypoints, route.shape, route.travel, route = route)
        assertEquals(ItineraryHold.Status.CURRENT, hold.status())
        return hold
    }

    private fun manifestOf(route: RunningRoute) = OfflineMapManifest(
        1, route, MapBounds(7.40, 43.72, 7.45, 43.76), 250, emptyList(), emptyMap(), 0L, 0L,
    )

    private fun res(name: String) = File(javaClass.getResource("/tiles/$name")!!.toURI())

    private fun tmp() = java.nio.file.Files.createTempDirectory("g48").toFile()

    private val monacoBytes by lazy { res("monaco-z14.pmtiles").readBytes() }

    private fun installMonaco(dir: File = tmp(), date: String = "2026-10-11"): TilePackStore {
        val store = TilePackStore(dir)
        val meta = TilePackStore.PackMeta(
            "MC", 1, sha(monacoBytes), monacoBytes.size.toLong(), LocalDate.parse(date),
            "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "openmaptiles/tilemaker-3.0.0",
        )
        val installed = store.install(ByteArrayInputStream(monacoBytes), meta)
        assertTrue(installed.toString(), installed is TilePackStore.Install.Installed)
        return store
    }

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(Locale.ROOT, it) }

    private fun gpxOf(pts: List<GeoPoint>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1"><trk><trkseg>""")
        pts.forEach { append("""<trkpt lat="${it.lat}" lon="${it.lon}"></trkpt>""") }
        append("</trkseg></trk></gpx>")
    }

    private fun coords(text: String) = Json.parseToJsonElement(text).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }
}
