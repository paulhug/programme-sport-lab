package com.programmesport.outing

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.OutingFigures
import com.programmesport.RouteDuration
import com.programmesport.RouteMath
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.TilePackStore
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La surface Work lit les moteurs existants.
 * Les points synthétiques et les fixtures versionnées ne sont pas une promesse sur un autre itinéraire.
 */
class OutdoorUseTest {
    private val p = GeoPoint(44.66, 6.77)
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun sheet(travel: TravelMode, mode: RunMode, gain: Double?) =
        RunningRoute("SYNTHETIC", "fiche", p, listOf(p, p), 81_000.0, null, 29_160,
            ascentM = gain, mode = mode, computedAt = 0, travel = travel)

    @Test
    fun `81 km et 4588 m - la course facile n a pas 29160 s, la marche ne reprend pas cette allure`() {
        val easy = RouteDuration.apply(
            sheet(TravelMode.RUN, RunMode.EASY, 4588.0),
            RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360),
        )
        val read = OutdoorUse.plan(easy)
        assertNull(easy.durationEstimateSeconds)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, read.duration.kind)
        assertNull(read.duration.value)
        val walk = RouteDuration.apply(
            sheet(TravelMode.WALK, RunMode.TRAIL, 4588.0),
            RouteRequest(p, mode = RunMode.TRAIL, travel = TravelMode.WALK),
        )
        assertEquals(100_428, walk.durationEstimateSeconds)
        assertEquals(100_428.0, OutdoorUse.plan(walk).duration.value!!, 0.0)
        assertEquals(OutingFigures.Kind.UNCERTAIN, OutdoorUse.plan(walk).duration.kind)
        val road = RouteDuration.apply(
            sheet(TravelMode.RUN, RunMode.ROAD, 4588.0),
            RouteRequest(p, mode = RunMode.ROAD, travel = TravelMode.RUN, paceSecondsPerKm = 360),
        )
        assertEquals(29_160, road.durationEstimateSeconds)
        assertEquals(OutingFigures.Kind.UNCERTAIN, OutdoorUse.plan(road).duration.kind)
    }

    @Test
    fun `quinze kilometres prevus ne sont pas les metres enregistres`() {
        val start = Instant.parse("2026-10-17T09:00:00Z")
        val store = OutingStore(java.nio.file.Files.createTempDirectory("use").toFile())
        val session = OutdoorUse.Session("sortie", OutdoorKind.HIKE, 15_000.0, store)
        assertEquals(RecorderPhase.IDLE, session.phase)
        session.start(start)
        assertEquals(RecorderPhase.RECORDING, session.phase)
        session.accept(45.0, 6.0, start, 5.0, 1000.0)
        session.accept(45.0004, 6.0, start.plusSeconds(20), 8.0, 1010.0)
        val jump = session.accept(45.02, 6.0, start.plusSeconds(30), 8.0, 1100.0)
        assertEquals(SampleUse.JUMP, jump.use)
        session.pause(start.plusSeconds(40))
        assertEquals(RecorderPhase.PAUSED, session.phase)
        val paused = session.accept(45.0005, 6.0, start.plusSeconds(50), 8.0, 1020.0)
        assertEquals(SampleUse.PAUSED, paused.use)
        session.resume(start.plusSeconds(80))
        session.accept(45.0008, 6.0, start.plusSeconds(100), 8.0, 1012.0)
        val view = session.stop(start.plusSeconds(102))
        assertEquals(RecorderPhase.STOPPED, session.phase)
        assertTrue(view.recordedM in 30.0..80.0)
        assertEquals(15_000.0, view.plannedM!!, 0.0)
        assertTrue(view.recordedM != view.plannedM)
        assertEquals(1, view.sampleUses[SampleUse.JUMP])
        assertEquals(1, view.sampleUses[SampleUse.PAUSED])
        assertEquals(102_000L, view.elapsedMs)
        assertTrue(view.movingMs < 40_000)
        assertTrue(RecordingRecovery.Gap.INSTANT_SPEED_NOT_IN_JOURNAL in view.gaps)
        val file = store.loadRecording("sortie")!!
        assertEquals(0L, file.elapsedMs)
        assertEquals(view.recordedM, file.distanceM, 0.01)
        val again = store.recover("sortie")!!
        assertEquals(view.recordedM, again.distanceM, 0.01)
        assertEquals(102_000L, again.elapsedMs)
        assertNull(again.instantSpeedMps)
        assertEquals(view.ascentM, again.ascentM)
    }

    @Test
    fun `boucle et aller-retour comptent sans recopier la geometrie`() {
        val ring = listOf(
            GeoPoint(43.7384, 7.4246), GeoPoint(43.7396, 7.4270),
            GeoPoint(43.7410, 7.4300), GeoPoint(43.7384, 7.4246),
        )
        val loop = CoursePlan("b", "b", OutdoorKind.RUN, listOf(Stage("s", StageRole.LOOP, ring, repeats = 3)))
        val once = ring.zipWithNext().sumOf { (a, b) -> CoursePlan.metres(a, b) }
        assertEquals(4, loop.stages.single().geometry.size)
        assertEquals(once * 3, OutdoorUse.plan(loop).distance.value!!, 1.0)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, OutdoorUse.plan(loop).duration.kind)
        val out = CoursePlan("a", "a", OutdoorKind.HIKE, listOf(Stage("s", StageRole.OUT_AND_BACK, ring.take(3), repeats = 1)))
        val leg = ring.take(3).zipWithNext().sumOf { (a, b) -> CoursePlan.metres(a, b) }
        assertEquals(3, out.stages.single().geometry.size)
        assertEquals(leg * 2, OutdoorUse.plan(out).distance.value!!, 1.0)
    }

    @Test
    fun `run52 garde 7956 m sans duree plate et le velo long reste hors relief`() {
        val route = run52()
        val read = OutdoorUse.plan(route)
        assertEquals(7956.0, read.distance.value!!, 0.0)
        assertEquals(OutingFigures.Kind.MEASURED, read.distance.kind)
        val gain = route.segments.sumOf { RouteMath.ascent(it)!! }
        assertEquals(gain, read.ascent.value!!, 0.01)
        assertTrue(gain > 0.0)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, read.duration.kind)
        assertNull(read.duration.value)
        val ground = OutdoorUse.ground(route)
        assertEquals(RouteNetworkRank.Relevance.NATURE_UNKNOWN, ground.relevance)
        assertFalse(ground.sentierLeads)
        assertEquals(7956.0, OutdoorUse.plan(route).distance.value!!, 0.0)
        val bike = bike()
        val bikeRead = OutdoorUse.plan(bike)
        assertEquals(bike.distanceM, bikeRead.distance.value!!, 0.01)
        assertTrue(bike.distanceM > 200_000.0)
        assertEquals(bike.durationEstimateSeconds!!.toDouble(), bikeRead.duration.value!!, 0.0)
        assertEquals(OutingFigures.Kind.UNCERTAIN, bikeRead.duration.kind)
        assertTrue(bikeRead.duration.value != 29_160.0)
        assertEquals(RouteNetworkRank.Relevance.NOT_THIS_QUESTION, OutdoorUse.ground(bike).relevance)
        assertFalse(OutdoorUse.ground(bike).sentierLeads)
    }

    @Test
    fun `guillestre ceillac conserve - la route seule n est pas un sentier`() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        fun parse(name: String, mode: RunMode) = RouteMath.parseRoute(
            File(root, "osm-topology-lab/src/test/resources/routing/$name").readText(),
            RouteRequest(origin, mode = mode, travel = TravelMode.WALK, shape = RouteShape.POINT_TO_POINT,
                waypoints = listOf(RouteWaypoint("b", "Ceillac", dest))),
            0,
        )
        val short = parse("ign-guillestre-ceillac-shortest-2026-10-12.json", RunMode.EASY)
        val pref = parse("ign-guillestre-ceillac-importance6-2026-10-12.json", RunMode.TRAIL)
        val alone = OutdoorUse.ground(short.copy(travel = TravelMode.WALK, mode = RunMode.TRAIL))
        assertEquals(RouteNetworkRank.Relevance.CARRIAGE_LEADING, alone.relevance)
        assertFalse(alone.sentierLeads)
        val ranked = OutdoorUse.network(
            listOf(RouteNetworkRank.Named("plus court", short), RouteNetworkRank.Named("importance 6", pref)),
            TravelMode.WALK, RunMode.TRAIL,
        )
        assertEquals(RouteNetworkRank.Case.FOOT_VARIANT_RANKED_FIRST, ranked.case)
        assertEquals("importance 6", ranked.order.first())
        assertTrue(ranked.sentierLeads)
        assertFalse(ranked.substitutes)
        val sheet = RouteDuration.apply(
            sheet(TravelMode.RUN, RunMode.EASY, 4588.0),
            RouteRequest(p, mode = RunMode.EASY, travel = TravelMode.RUN, paceSecondsPerKm = 360),
        )
        assertEquals(RouteNetworkRank.Relevance.NOT_THIS_QUESTION, OutdoorUse.ground(sheet).relevance)
        assertNull(OutdoorUse.plan(sheet).duration.value)
        assertEquals(OutingFigures.Kind.NOT_CALCULABLE, OutdoorUse.plan(sheet).duration.kind)
    }

    @Test
    fun `gpx refuse, gpx incomplet, gpx relu, carte absente presente ou cassee`() {
        assertTrue(OutdoorUse.intake("<gpx></gpx>") is GpxIntake.Rejected)
        assertTrue(OutdoorUse.intake("<!DOCTYPE gpx [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><gpx></gpx>") is GpxIntake.Rejected)
        assertTrue(OutdoorUse.intake("""<gpx><trkpt lon="7.4246"></trkpt></gpx>""") is GpxIntake.Rejected)
        assertTrue(OutdoorUse.intake("""<gpx><trkpt lat="99" lon="7.4246"></trkpt></gpx>""") is GpxIntake.Rejected)
        val barePoint = OutdoorUse.intake(
            """<gpx><trk><trkseg><trkpt lat="43.7384" lon="7.4246"><time>2026-10-17T09:00:00Z</time></trkpt></trkseg></trk></gpx>""",
        ) as GpxIntake.FileOnly
        assertFalse(barePoint.realizedActivity)
        assertNull(barePoint.track.points.single().elevation)
        val xml = OutdoorUse.export(listOf(
            GpsSample(43.7384, 7.4246, 0, 5.0, null, SampleUse.ACCEPTED),
            GpsSample(43.7396, 7.4270, 20_000, 5.0, 10.0, SampleUse.ACCEPTED),
        ))
        val back = OutdoorUse.intake(xml) as GpxIntake.FileOnly
        assertFalse(back.realizedActivity)
        assertEquals(2, back.track.points.size)
        assertEquals(10.0, back.track.points[1].elevation!!, 0.0)

        val line = RunningRoute(
            "m", "m", GeoPoint(43.7384, 7.4246),
            listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.7396, 7.4270)),
            300.0, null, null, mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK,
        )
        val bare = OutdoorUse.offline(line)
        assertFalse(bare.announceMapReady)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, bare.map)
        assertEquals(OfflinePreparation.Recalc.NEEDS_NETWORK, bare.recalc)
        assertFalse(bare.gps.permissionVerified)

        val store = installMonaco()
        val covered = OutdoorUse.offline(line, tiles = store)
        assertEquals(OfflinePreparation.MapTiles.VERIFIED, covered.map)
        assertEquals(OfflinePreparation.Integrity.VALID, covered.integrity)
        assertTrue(covered.announceMapReady)
        val away = RunningRoute(
            "q", "q", GeoPoint(44.66, 6.77),
            listOf(GeoPoint(44.66, 6.77), GeoPoint(44.67, 6.78)),
            1_500.0, null, null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK,
        )
        val missing = OutdoorUse.offline(away, tiles = store)
        assertFalse(missing.announceMapReady)
        assertTrue(missing.map == OfflinePreparation.MapTiles.NOT_INSTALLED || missing.map == OfflinePreparation.MapTiles.PARTIAL)
        val partial = OutdoorUse.offline(RunningRoute(
            "leave", "leave", GeoPoint(43.7384, 7.4246),
            listOf(GeoPoint(43.7384, 7.4246), GeoPoint(43.80, 7.55)),
            12_000.0, null, null, mode = RunMode.EASY, computedAt = 0, travel = TravelMode.WALK,
        ), tiles = store)
        assertEquals(OfflinePreparation.MapTiles.PARTIAL, partial.map)
        assertTrue(partial.retrieval.presentTiles > 0)
        assertTrue(partial.retrieval.missingTileCount > 0)
        assertFalse(partial.announceMapReady)

        val brokenRoot = java.nio.file.Files.createTempDirectory("broken").toFile()
        val brokenStore = installMonaco(brokenRoot)
        val pack = File(brokenRoot, "packs/MC/1.pmtiles")
        val size = pack.length()
        val bytes = pack.readBytes()
        bytes[64] = (bytes[64].toInt() xor 0x5a).toByte()
        pack.writeBytes(bytes)
        val corrupt = OutdoorUse.offline(line, tiles = brokenStore)
        assertEquals(OfflinePreparation.MapTiles.UNUSABLE, corrupt.map)
        assertEquals(OfflinePreparation.Integrity.CORRUPT, corrupt.integrity)
        assertFalse(corrupt.announceMapReady)
        assertTrue(pack.isFile)
        assertEquals(size, pack.length())
    }

    @Test
    fun `les modes n envoient pas un prefer sur nature et le velo ne bannit pas un sentier ici`() {
        val modes = OutdoorUse.modes()
        assertEquals(5, modes.size)
        assertTrue(modes.single { it.travel == TravelMode.WALK }.constraints.single().contains("importance"))
        assertFalse(modes.single { it.mode == RunMode.ROAD && it.travel == TravelMode.RUN }.constraints.any { it.contains("prefer") })
        assertTrue(modes.single { it.travel == TravelMode.BIKE }.constraints.isEmpty())
        assertTrue(modes.none { it.constraints.any { c -> c.contains("nature") && c.contains("prefer") } })
    }

    private fun coords(text: String) = Json.parseToJsonElement(text).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }

    private fun run52(): RunningRoute {
        val legs = (1..2).map { i ->
            val line = coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$i.json").readText())
            val heights = Json.parseToJsonElement(File(root, "map-v2/src/test/resources/rge-alti/run52-legs-1-2-2026-10-11.json").readText())
                .jsonObject["legs"]!!.jsonObject["$i"]!!.jsonArray.map { it.jsonPrimitive.double }
            line.zip(heights) { point, height -> point.copy(elevation = height) }
        }
        return RunningRoute(
            "run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null,
            mode = RunMode.TRAIL, computedAt = 0, segments = legs, travel = TravelMode.WALK,
            closed = false, shape = RouteShape.ORDERED, source = "IGN",
            waypoints = listOf(
                RouteWaypoint("jonction", "fin du premier tronçon", legs[0].last()),
                RouteWaypoint("arrivee", "dernier point reçu", legs[1].last()),
            ),
        )
    }

    private fun bike() = BicycleRoutes.parse(
        File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
        RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
        0,
    )

    private fun installMonaco(dir: File = java.nio.file.Files.createTempDirectory("tiles").toFile()): TilePackStore {
        val bytes = javaClass.getResource("/tiles/monaco-z14.pmtiles")!!.readBytes()
        val store = TilePackStore(dir)
        val meta = TilePackStore.PackMeta(
            "MC", 1, sha(bytes), bytes.size.toLong(), LocalDate.parse("2026-10-11"),
            "ODbL 1.0", TilePackStore.OSM_ATTRIBUTION_FR, "openmaptiles/tilemaker-3.0.0",
        )
        val installed = store.install(ByteArrayInputStream(bytes), meta)
        assertTrue(installed.toString(), installed is TilePackStore.Install.Installed)
        return store
    }

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(Locale.ROOT, it) }
}
