package com.programmesport.outing

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.OutingFigures
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteShape
import com.programmesport.RouteVariantSearch
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.messages.OutdoorMessage
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import com.programmesport.outdoor.OutdoorFacade
import com.programmesport.place.GeoNamesIndex
import com.programmesport.place.PlaceSearch
import com.programmesport.place.PlacementFlow
import com.programmesport.place.WorldPlaceSearch
import com.programmesport.track.GpxReceivedTimes
import com.programmesport.track.GpxSalvage
import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Préparation sur des réponses déjà enregistrées. Aucun lieu, aucun tracé et aucune heure ne sont inventés.
 * L'horloge du test n'est pas une heure de passage. Aucun calcul automobile n'est dans ce corpus.
 */
class OutdoorPrepareTest {
    private val day = LocalDate.of(2026, 10, 18)
    private val root = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }
    private val routing = File(root, "osm-topology-lab/src/test/resources/routing")
    private val geocoding = File(root, "osm-topology-lab/src/test/resources/geocoding")

    @Test fun `lieux - sans source, homonymes, commune non retenue`() {
        val none = WorldPlaceSearch(emptyList<GeoNamesIndex>(), null).search("Ceillac")
        assertEquals(WorldPlaceSearch.Mode.NO_SOURCE, none.mode)
        assertTrue(none.groups.isEmpty())
        assertTrue(none.manualPlacementOffered)
        assertTrue(OutdoorMessage.PLACE_NO_SOURCE in none.codes)
        assertFalse(none.notesFr.any { it.contains("France en ligne") || it.contains("hors ligne seulement") })

        val lost = WorldPlaceSearch(emptyList<GeoNamesIndex>(), ign = { _: String -> throw java.io.IOException("réseau") }).search("Ceillac")
        assertEquals(WorldPlaceSearch.Mode.NO_SOURCE, lost.mode)
        assertTrue(lost.groups.isEmpty())

        val ceillac = WorldPlaceSearch(emptyList<GeoNamesIndex>(), ign = { q: String ->
            if (q == "Ceillac") File(geocoding, "search-ceillac.json").readText() else null
        }).search("Ceillac")
        assertEquals(WorldPlaceSearch.Mode.ONLINE_FR_AND_OFFLINE, ceillac.mode)
        assertTrue(OutdoorMessage.PLACE_NO_OFFLINE_INDEX in ceillac.codes)
        assertEquals("05026", ceillac.groups.first().representative.communeCode)
        var state = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Ceillac", ceillac.groups)).state
        assertTrue(OutdoorFacade.placeAsWaypoint(state, "depart") is OutdoorFacade.Outcome.Refused)
        state = PlacementFlow.reduce(state, PlacementFlow.Event.Select(ceillac.groups.first().id)).state
        assertNotNull(PlacementFlow.reduce(state, PlacementFlow.Event.Confirm).refusalFr)

        val homonyms = WorldPlaceSearch(emptyList<GeoNamesIndex>(), ign = { q: String ->
            if (q == "Saint-Martin") File(geocoding, "search-saint-martin.json").readText() else null
        }).search("Saint-Martin")
        val communes = homonyms.groups.filter { group ->
            group.representative.category == PlaceSearch.Category.COMMUNE &&
                group.match == PlaceSearch.Match.EXACT
        }
        assertTrue(communes.size >= 2)
        assertEquals(communes.size, communes.map { it.subtitleFr }.toSet().size)
        assertTrue(OutdoorMessage.PLACE_HOMONYM_COMMUNES in homonyms.codes)
        val unselected = PlacementFlow.reduce(PlacementFlow.State(), PlacementFlow.Event.Results("Saint-Martin", homonyms.groups)).state
        assertTrue(OutdoorFacade.placeAsWaypoint(unselected, "depart") is OutdoorFacade.Outcome.Refused)
    }

    @Test fun `guillestre - pesee, carte absente, export tronque, heures non transportees`() {
        val origin = GeoPoint(44.660355, 6.651146)
        val dest = GeoPoint(44.670282, 6.774186)
        val request = RouteRequest(
            origin,
            mode = RunMode.TRAIL,
            travel = TravelMode.WALK,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "arrivée", dest)),
        )
        val probes = OutdoorUse.variantPlan(request, listOf(origin, dest))
        assertEquals(2, probes.probes.size)
        assertEquals(RouteVariantSearch.Stop.CANCELLED, (OutdoorUse.variantNext(probes, emptyList(), 0, cancelled = true) as RouteVariantSearch.Next.Halt).stop)
        val read = OutdoorUse.variantRead(
            request,
            probes,
            listOf(
                RouteVariantSearch.Raw(probes.probes[0].kind, 200, File(routing, "ign-guillestre-ceillac-shortest-2026-10-12.json").readText(), 100),
                RouteVariantSearch.Raw(probes.probes[1].kind, 200, File(routing, "ign-guillestre-ceillac-importance6-2026-10-12.json").readText(), 100),
            ),
            0,
            RouteVariantSearch.Stop.COMPLETE,
        )
        val named = read.kept.map { RouteNetworkRank.Named(it.label, it.route) }
        val hike = OutdoorUse.weigh(named, TravelMode.WALK, RunMode.TRAIL)
        val road = OutdoorUse.weigh(named, TravelMode.BIKE, RunMode.ROAD)
        assertEquals("importance 6", hike.shownFirst)
        assertFalse(hike.shorterIsFirst)
        assertTrue(hike.rank.sentierLeads)
        assertFalse(hike.rank.substitutes)
        assertNull(hike.comparison!!.recommended)
        assertTrue(hike.linesFr.any { it.contains("plus courte") && it.contains("pas le plus pertinent") })
        assertTrue(hike.linesFr.any { it.contains("ne démontre pas la sécurité") })
        assertTrue(hike.comparison.unknownsFr.any { it.contains("relief inconnu") })
        assertFalse(road.rank.sentierLeads)
        assertTrue(road.shorterIsFirst)
        assertTrue(road.linesFr.any { it.contains("ne démontre pas la sécurité") })
        assertTrue(road.shownFirst != hike.shownFirst)
        val shown = checkNotNull(read.display).route
        assertTrue(shown.points.size > 100)
        assertTrue(shown.distanceM > 10_000)
        assertNull(shown.ascentM)
        assertFalse(OutdoorUse.plan(shown).duration.kind == OutingFigures.Kind.JUSTIFIED_ESTIMATE)

        val archive = PmTiles.open(File(javaClass.getResource("/tiles/monaco-z14.pmtiles")!!.toURI()))
        val offline = OutdoorUse.offline(shown, archives = listOf(archive), today = day)
        assertEquals(OfflinePreparation.Trace.ON_DEVICE, offline.trace)
        assertFalse(offline.announceMapReady)
        assertTrue(offline.map == OfflinePreparation.MapTiles.NOT_INSTALLED || offline.map == OfflinePreparation.MapTiles.PARTIAL)
        assertEquals(OfflinePreparation.Places.INDEX_ABSENT, offline.places)
        assertTrue(offline.noticeFr.isNotBlank())

        val exported = RouteExport.export(shown, ExportOptions(exportedAtMillis = Instant.parse("2026-10-18T08:00:00Z").toEpochMilli()))
        assertTrue(exported.text.contains("non réalisé"))
        assertFalse(exported.text.substringAfter("<trk>").contains("<time>"))
        val imported = GpxImport.parse(exported.bytes, 0)
        val received = GpxReceivedTimes.read(exported.bytes, imported, Instant.parse("2026-10-18T12:00:00Z"))
        assertTrue(GpxReceivedTimes.Flag.NONE_RECEIVED in received.flags)
        val timed = exported.text.replaceFirst("</trkpt>", "<time>2026-10-18T08:00:00Z</time></trkpt>")
        val timedRoutes = GpxImport.parse(timed.toByteArray(), 0)
        val partial = GpxReceivedTimes.read(timed.toByteArray(), timedRoutes, Instant.parse("2026-10-18T12:00:00Z"))
        assertTrue(GpxReceivedTimes.Flag.PARTIAL in partial.flags)
        assertNotNull(partial.forRoute(0, timedRoutes[0]))
        val moved = timedRoutes[0].let { route ->
            val legs = com.programmesport.RouteMath.segments(route).mapIndexed { i, leg ->
                if (i != 0) leg else leg.mapIndexed { j, p -> if (j == 0) p.copy(lat = p.lat + 0.01) else p }
            }
            route.copy(points = legs.flatten(), segments = legs)
        }
        assertNull(partial.forRoute(0, moved))

        val ends = Regex("</trkpt>").findAll(exported.text).map { it.range.last }.toList()
        assertTrue(ends.size > 40)
        val broken = exported.text.substring(0, ends[ends.size / 5] + 1) + "<trkpt lat=\"44.660000\" lon=\""
        val salvaged = OutdoorFacade.salvageGpx(broken.toByteArray(), Instant.parse("2026-10-18T12:00:00Z")) as OutdoorFacade.Outcome.Ok
        val kept = salvaged.value as GpxSalvage.Outcome.Salvaged
        assertTrue(kept.loss.pointsKept >= 2)
        assertTrue(kept.loss.pointsKept < ends.size)
        assertTrue(kept.loss.truncatedAtLine != null || kept.loss.reasonFr.any { it.contains("interrompu") || it.contains("abîmé") })
        assertEquals(kept.routes.single().points.first().lat, shown.points.first().lat, 1e-4)
    }

    @Test fun `boucle velo longue - une seule geometrie, pas de variante dessinee`() {
        val loop = BicycleRoutes.parse(
            File(root, "engine-core/src/test/resources/brouter-public-long-loop.json").readText(),
            RouteRequest(GeoPoint(48.8674, 2.3637), mode = RunMode.ROAD, distanceM = 200_000.0, travel = TravelMode.BIKE, speedKmh = 20.0),
            0,
        )
        val one = OutdoorUse.weigh(listOf(RouteNetworkRank.Named("boucle reçue", loop)), TravelMode.BIKE, RunMode.ROAD)
        assertTrue(loop.distanceM > 200_000)
        assertTrue(loop.points.size > 1_000)
        assertEquals(RouteNetworkRank.Case.ONLY_ONE, one.rank.case)
        assertTrue(one.shorterIsFirst)
        assertNull(one.comparison)
        assertFalse(one.rank.substitutes)
        assertFalse(one.rank.sentierLeads)
        val offline = OutdoorUse.offline(loop, today = day)
        assertEquals(OfflinePreparation.MapTiles.NOT_INSTALLED, offline.map)
        assertFalse(offline.announceMapReady)
    }
}
