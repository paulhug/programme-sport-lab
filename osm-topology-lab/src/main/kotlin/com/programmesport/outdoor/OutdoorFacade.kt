package com.programmesport.outdoor

import com.programmesport.GpxImport
import com.programmesport.MapBounds
import com.programmesport.OfflineCoverage
import com.programmesport.RouteFreshness
import com.programmesport.RouteRequest
import com.programmesport.RunningRoute
import com.programmesport.multisport.GpxFormatAdapt
import com.programmesport.multisport.Itinerary
import com.programmesport.multisport.MultisportGpx
import com.programmesport.offline.OfflineCorridor
import com.programmesport.offline.OfflinePreparation
import com.programmesport.outing.GeoFidelity
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.place.GeoNamesIndex
import com.programmesport.place.OsmAddressPack
import com.programmesport.place.PlaceIndexStore
import com.programmesport.place.WorldPlaceSearch
import com.programmesport.track.GpxReceivedTimes
import java.io.File
import java.time.Instant

/**
 * Point d'entrée UNIQUE proposé à Work (contrat docs/grok/CONTRACT-WORK-OUTDOOR.md, version [CONTRACT_VERSION]).
 *
 * Règles communes à toutes les fonctions :
 * - pures et BLOQUANTES, sans état global, sans réseau propre : appeler hors du thread principal
 *   (ex. `withContext(Dispatchers.Default/IO)` côté Work) ; aucune dépendance coroutines/Android ici ;
 * - erreurs attendues (fichier refusé, limite) rendues comme [Outcome.Refused] (texte FR prêt à afficher) ; une exception
 *   restante est un défaut à signaler ;
 * - annulation COOPÉRATIVE : [Cancellation] interrogée aux frontières d'étape ; une étape commencée va à son terme
 *   (bornée par les limites ci-dessous) et son résultat est alors jeté → [Outcome.Cancelled]. La publication reste à la
 *   génération de `RouteController` (Work) : ce contrat ne publie rien.
 * - limites : GPX ≤ [GpxImport.MAX_BYTES] octets, ≤ 50 traces, ≤ 20 000 points (mêmes bornes que `GpxImport` produit).
 */
object OutdoorFacade {
    /** v8 : activités. v9 : un point de parcours ne sort que d'une confirmation ([placeAsWaypoint]). */
    const val CONTRACT_VERSION = 9

    sealed interface Outcome<out T> {
        data class Ok<T>(val value: T) : Outcome<T>
        data class Refused(val reasonFr: String) : Outcome<Nothing>
        data object Cancelled : Outcome<Nothing>
    }

    fun interface Cancellation { fun isCancelled(): Boolean }
    val NEVER = Cancellation { false }

    private inline fun <T> guarded(cancel: Cancellation, block: () -> T): Outcome<T> {
        if (cancel.isCancelled()) return Outcome.Cancelled
        val v = try { block() } catch (e: IllegalArgumentException) { return Outcome.Refused(e.message ?: "Entrée refusée") }
        catch (e: org.xml.sax.SAXException) { return Outcome.Refused("GPX illisible") }
        catch (e: CharacterCodingException) { return Outcome.Refused("GPX illisible : encodage invalide") }
        return if (cancel.isCancelled()) Outcome.Cancelled else Outcome.Ok(v)
    }

    /** Import GPX : traces du parseur produit + heures reçues rattachées seulement à une géométrie vérifiée identique. */
    data class GpxImported(val routes: List<RunningRoute>, val receivedTimes: GpxReceivedTimes.Received, val geometryKeys: List<String>)

    fun importGpx(bytes: ByteArray, importedAt: Instant, cancel: Cancellation = NEVER): Outcome<GpxImported> = guarded(cancel) {
        val routes = GpxImport.parse(bytes, importedAt.toEpochMilli())
        GpxImported(routes, GpxReceivedTimes.read(bytes, routes, importedAt), routes.map(OfflineCoverage::geometryKey))
    }

    /** Chaîne complète profil → relief → anomalies → topologie → couverture hors ligne → export (voir [OutdoorPipeline]). */
    fun analyse(input: OutdoorPipeline.Input, cancel: Cancellation = NEVER): Outcome<List<OutdoorPipeline.Report>> = guarded(cancel) { OutdoorPipeline.run(input) }

    /** Paquets hors ligne : plan initial, puis mise à jour sélective après édition (garder / obsolètes / à ajouter). */
    fun offlinePlan(route: RunningRoute, marginM: Int, cancel: Cancellation = NEVER) = guarded(cancel) { OfflineCorridor.plan(route, marginM) }
    fun offlineUpdate(route: RunningRoute, existing: List<MapBounds>, marginM: Int, cancel: Cancellation = NEVER) =
        guarded(cancel) { OfflineCorridor.update(route, existing, marginM) }

    /** Multisport : lecture d'un GPX (un ou plusieurs fichiers d'un même lot) et export découpé aux limites produit. */
    fun importMultisport(files: List<ByteArray>, at: Instant, cancel: Cancellation = NEVER) = guarded(cancel) {
        require(files.isNotEmpty()) { "Aucun fichier" }
        val single = if (files.size == 1) MultisportGpx.read(files[0], at.toEpochMilli()) else null
        // Fichier simple (sans métadonnées de partie) : lu tel quel. Partie(s) d'un lot : assemblage vérifié ou rien.
        if (single != null && single.part == null) GpxFormatAdapt.Rejoined(single.itinerary, single.noticesFr)
        else GpxFormatAdapt.readParts(files, at.toEpochMilli())
    }
    fun exportMultisport(it: Itinerary, cancel: Cancellation = NEVER) = guarded(cancel) { GpxFormatAdapt.writeParts(it) }

    /**
     * Itinéraire long : découpage sans perte si chaque segment tient dans les limites, sinon proposition
     * d'allègement mesurée. Le résultat relu n'est pas une activité réalisée. `CONTRACT_VERSION` reste 9.
     */
    fun exportLong(it: Itinerary, cancel: Cancellation = NEVER) = guarded(cancel) { GpxFormatAdapt.exchange(it) }

    /**
     * Causes typées d'une durée, d'un relief et d'une continuité déjà décidés.
     * N'invente ni heure, ni altitude, ni sécurité. `CONTRACT_VERSION` reste 9.
     * [request] nul : la durée déjà portée par le tracé est lue, elle n'est pas recalculée.
     */
    fun geoRoute(
        route: RunningRoute,
        request: RouteRequest? = null,
        offline: OfflinePreparation.Report? = null,
        cancel: Cancellation = NEVER,
    ) = guarded(cancel) { GeoFidelity.route(route, request, offline) }

    /**
     * Recherche de lieux hors ligne d'abord : index installés (projetés par défaut : tas ≈ 0), IGN France facultatif
     * (`ign` = transport fourni par Work, soumis à son consentement réseau ; null = hors ligne strict).
     */
    fun openPlaceSearch(storeRoot: File, ign: ((String) -> String?)? = null, addressPacks: List<OsmAddressPack> = emptyList(), mapped: Boolean = true): Pair<WorldPlaceSearch, PlaceIndexStore.Opened> {
        val opened = PlaceIndexStore(storeRoot).open(verify = true, mapped = mapped)
        return WorldPlaceSearch(opened.indexes.values.toList(), ign, addressPacks) to opened
    }

    /**
     * v9 — Étape de parcours depuis une confirmation seulement. Refus si la phase n'est pas CONFIRMED,
     * si le point est invalide, ou si un résultat approché a été marqué précis. N'ajoute aucune géométrie.
     */
    fun placeAsWaypoint(state: com.programmesport.place.PlacementFlow.State, id: String,
                        into: List<com.programmesport.RouteWaypoint> = emptyList(), at: Int = into.size,
                        cancel: Cancellation = NEVER) =
        guarded(cancel) { com.programmesport.place.PlaceRoutePoint.insert(into, at, state, id) }

    /**
     * v2 — Récupération proposée d'un GPX refusé par [importGpx] : points valides seulement, tronçon coupé à chaque point
     * écarté, rapport de pertes. Le fichier ORIGINAL reste celui de la personne (Work le conserve tel quel) ; à proposer,
     * jamais appliquer en silence.
     */
    fun salvageGpx(bytes: ByteArray, importedAt: Instant, cancel: Cancellation = NEVER) =
        guarded(cancel) { com.programmesport.track.GpxSalvage.salvage(bytes, importedAt.toEpochMilli()) }

    /** v2 — Alignement par continuité d'une trace observée sur l'itinéraire (circuits à tours, allers-retours, huit). */
    fun alignTrack(planned: RunningRoute, observed: List<com.programmesport.GeoPoint>, cancel: Cancellation = NEVER,
                   receivedTimes: List<Instant?>? = null) =
        guarded(cancel) { com.programmesport.track.TrackAlignment.align(planned, observed, times = receivedTimes) }

    /** v6 — Défauts vie privée minimaux et réversibles (§13), en attente de confirmation propriétaire/Work et de l'interface Claude. */
    fun receivedTimesStore(root: java.io.File) = com.programmesport.privacy.ReceivedTimesStore(root)
    fun resumeStore(root: java.io.File, clock: () -> Instant = Instant::now) = com.programmesport.privacy.ResumeSnapshotStore(root, clock)
    /** v8 : activités enregistrées volontairement, locales, jusqu'à suppression par la personne. */
    fun activityStore(root: java.io.File) = com.programmesport.privacy.ActivityStore(root)
    /** v8 : session = activité et/ou guidage lancé volontairement. */
    fun locationDecision(session: com.programmesport.privacy.LocationPolicy.Session, appInForeground: Boolean, permission: com.programmesport.privacy.LocationPolicy.Permission) =
        com.programmesport.privacy.LocationPolicy.decide(session, appInForeground, permission)
    @Deprecated("v8 : utiliser locationDecision(Session, …)")
    fun locationDecision(guidanceSessionActive: Boolean, appInForeground: Boolean, permission: com.programmesport.privacy.LocationPolicy.Permission) =
        @Suppress("DEPRECATION") com.programmesport.privacy.LocationPolicy.decide(guidanceSessionActive, appInForeground, permission)
    /** v6 — Surcouche GeoJSON d'un itinéraire pour MapLibre (tronçons, départ, arrivée, manœuvres). */
    fun routeOverlay(route: RunningRoute, cancel: Cancellation = NEVER) = guarded(cancel) { com.programmesport.offline.RouteOverlay.geoJson(route).toString() }

    /** v5 — Magasin de cartes vectorielles PMTiles (ODbL, distinct des index de lieux), mêmes garanties que le magasin d'index (§12). */
    fun tileStorage(root: java.io.File) = com.programmesport.offline.TilePackStore(root)

    /** v5 — Couverture d'un itinéraire par les cartes installées, à un zoom donné (couloir ±marginM, ±180° pris en charge). */
    fun tileCoverage(route: RunningRoute, archives: Collection<com.programmesport.offline.PmTiles>, zoom: Int, marginM: Double = 300.0, cancel: Cancellation = NEVER) =
        guarded(cancel) { require(zoom in 0..20) { "Zoom invalide" }; com.programmesport.offline.TileCoverage.check(route, archives.toList(), zoom, marginM) }

    /**
     * v4 — Session de guidage le long d'un itinéraire (§11). Construction seulement (index + manœuvres) ; `feed` est ensuite
     * appelé par Work à chaque position, sur UN fil (objet non partagé). Aucune position, aucun son, aucune carte ici.
     */
    fun startGuidance(route: RunningRoute, options: com.programmesport.nav.LiveGuidance.Options = com.programmesport.nav.LiveGuidance.Options(),
                      resumeFrom: com.programmesport.nav.LiveGuidance.Snapshot? = null, cancel: Cancellation = NEVER) =
        guarded(cancel) {
            if (resumeFrom != null) com.programmesport.nav.LiveGuidance.restore(route, resumeFrom, options)
                ?: throw IllegalArgumentException("Itinéraire modifié depuis l'interruption : reprise refusée")
            else com.programmesport.nav.LiveGuidance(route, options)
        }

    /**
     * v9, ajout : suivi déjà tracé (guidage, annonces, roadbook). Pas un second enregistrement.
     * Refus si la fiche ou l'instantané ne sont plus ceux du tracé. [CONTRACT_VERSION] reste 9.
     */
    fun openFollow(
        route: RunningRoute,
        sheet: com.programmesport.outing.RoadbookSheet.Sheet,
        guidance: com.programmesport.nav.LiveGuidance.Snapshot? = null,
        cues: com.programmesport.nav.CourseCues.Snapshot? = null,
        roadbook: com.programmesport.outing.RoadbookFollow.Snapshot? = null,
        options: com.programmesport.nav.LiveGuidance.Options = com.programmesport.nav.LiveGuidance.Options(),
        cancel: Cancellation = NEVER,
    ) = guarded(cancel) {
        com.programmesport.outing.OutdoorFollow.open(route, sheet, guidance, cues, roadbook, options)
            ?: throw IllegalArgumentException("Reprise refusée : l'itinéraire ou le roadbook ne correspond plus.")
    }

    /** v2 — Écarts planifié / calculé / observé expliqués par composantes mesurées. */
    fun explainDistance(planned: RunningRoute, observed: List<com.programmesport.GeoPoint>?, declaredM: Double? = null, cancel: Cancellation = NEVER) =
        guarded(cancel) { com.programmesport.track.DistanceExplain.explain(planned, observed, declaredM) }

    /** Clés stables (indépendantes de la locale) pour cache/persistance Work. */
    fun requestFingerprint(r: RouteFreshness.Request): String = RouteFreshness.fingerprint(r)
    fun geometryKey(r: RunningRoute): String = OfflineCoverage.geometryKey(r)
    fun indexStorage(i: GeoNamesIndex) = i.storage
}
