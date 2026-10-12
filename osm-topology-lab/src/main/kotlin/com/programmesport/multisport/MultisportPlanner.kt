package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RouteItinerary
import com.programmesport.RouteRequest
import com.programmesport.RouteWaypoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.compare.RouteComparison
import java.security.MessageDigest

/** Demande de géométrie d'un segment : départ, arrivée, passages (ordre conservé). */
data class SegmentRequest(val from: GeoPoint, val to: GeoPoint, val via: List<GeoPoint> = emptyList(), val mode: RunMode = RunMode.EASY) {
    init { require(from.valid() && to.valid() && via.all { it.valid() }) }
    val points: List<GeoPoint> get() = listOf(from) + via + to
}

/** Provenance d'une géométrie : fournisseur, clé de demande, empreinte de la réponse brute, instant d'obtention. */
data class Provenance(val provider: String, val requestKey: String, val responseSha256: String?, val obtainedAt: Long, val origin: GeometryOrigin)

/** Limites de service connues (tirées du code produit), par discipline. */
data class ServiceLimits(val provider: String, val pointsPerRequest: IntRange, val maxResponsePoints: Int, val maxDistanceM: Double, val timeoutMs: Long?, val notesFr: List<String>)

sealed interface RouteOutcome {
    data class Routed(val route: RunningRoute, val provenance: Provenance) : RouteOutcome
    /** Service non joignable (réseau, réponse non enregistrée en test) : rien n'est simulé. */
    data class Unreachable(val reasonFr: String) : RouteOutcome
    /** La discipline n'a pas de calcul d'itinéraire (eau, discipline libre). */
    data class Unsupported(val reasonFr: String) : RouteOutcome
    /** Réponse reçue mais refusée par les garde-fous du produit. */
    data class Failed(val reasonFr: String) : RouteOutcome
}

interface SegmentRouter {
    fun limits(d: Discipline): ServiceLimits?
    fun route(d: Discipline, req: SegmentRequest): RouteOutcome
}

/**
 * Adaptateur RÉEL vers les contrats de calcul existants du produit : URL `RouteMath.routeUrl` (IGN Géoplateforme piéton,
 * BRouter vélo) et analyse `RouteMath.parseRoute` / `BicycleRoutes.parse`, garde-fous inchangés. Le transport est injecté :
 * HTTP côté Work, rejeu de réponses réelles enregistrées côté tests. Aucun nouveau fournisseur.
 */
class ContractRouter(private val transport: (String) -> String?, private val clock: () -> Long = { 0L }) : SegmentRouter {
    override fun limits(d: Discipline): ServiceLimits? = when (d.travel) {
        TravelMode.BIKE -> ServiceLimits("BRouter (brouter.de)", 2..17, 20_000, RouteMath.maxCalculatedDistanceM(TravelMode.BIKE), 60_000,
            listOf("profil trekking/fastbike, sans escaliers, bacs ni autoroutes", "pas de pas > 1,5 km dans la réponse"))
        TravelMode.RUN, TravelMode.WALK -> ServiceLimits("IGN Géoplateforme itinéraire piéton (bdtopo-pgr)", 2..17, 20_000,
            RouteMath.maxCalculatedDistanceM(d.travel!!), 25_000, listOf(
                "profil piéton ; bacs et voies autoroutières refusés",
                "marche et trail : préférence importance 6 (non carrossable), routes non interdites",
                "course sur route : sentier, chemin et escalier exclus de la demande",
                "France seulement (BD TOPO)"))
        null -> null
    }

    override fun route(d: Discipline, req: SegmentRequest): RouteOutcome {
        val travel = d.travel ?: return RouteOutcome.Unsupported(if (d == Discipline.SWIM_OPEN_WATER || d == Discipline.PADDLE)
            "${d.fr} : jamais calculé sur routes ou sentiers ; importer ou tracer à la main" else "${d.fr} : pas de moteur de calcul, importer ou tracer")
        val lim = limits(d)!!
        if (req.points.size !in lim.pointsPerRequest) return RouteOutcome.Failed("Trop de points de passage (${req.points.size}) pour ${lim.provider}")
        // Demande produit « par étapes » : points et validations de RouteItinerary, géométrie vérifiée contre les étapes.
        val request = RouteRequest(req.from, mode = req.mode, travel = travel, shape = RouteShape.ORDERED,
            waypoints = (req.via + req.to).mapIndexed { i, p -> RouteWaypoint("e${i + 1}", "Étape ${i + 1}", p) })
        val points = try { RouteItinerary.points(request) } catch (e: IllegalArgumentException) { return RouteOutcome.Failed(e.message ?: "Demande refusée") }
        val url = RouteMath.routeUrl(points, req.mode, travel)
        val body = try { transport(url) } catch (e: Exception) { null } ?: return RouteOutcome.Unreachable("${lim.provider} injoignable")
        return try {
            val r = RouteMath.parseRoute(body, request, clock())
            RouteOutcome.Routed(r, Provenance(lim.provider, Planner.sha(url), Planner.sha(body), clock(), GeometryOrigin.ROUTED))
        } catch (e: IllegalArgumentException) { RouteOutcome.Failed(e.message ?: "Réponse refusée") }
          catch (e: RuntimeException) { RouteOutcome.Failed("Réponse illisible") }
    }
}

/** Transport de rejeu : seules des réponses RÉELLES enregistrées, par URL exacte ; tout le reste est injoignable. */
class ReplayTransport(private val recorded: Map<String, String>) : (String) -> String? {
    val calls = mutableListOf<String>()
    override fun invoke(url: String): String? { calls += url; return recorded[url] }
}

internal object Planner { fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } }

/**
 * Planification multisport : géométrie par discipline depuis les moteurs disponibles, assemblage SANS raccord inventé,
 * recalcul partiel (seuls les segments dont la demande a changé appellent le service), variantes, provenance.
 */
object MultisportPlanner {
    enum class State { ROUTED, REUSED, KEPT_MANUAL, KEPT_IMPORTED, WATER_TRACE_MISSING, NO_REQUEST, UNREACHABLE, UNSUPPORTED, FAILED }

    data class SegmentResult(val segmentId: String, val state: State, val requestKey: String?, val provenance: Provenance?, val messageFr: String?)

    data class Plan(
        /** Jeton de la demande complète : un résultat tardif dont le jeton n'est plus courant n'est jamais publié. */
        val token: String,
        val itinerary: Itinerary, val results: List<SegmentResult>, val report: Multisport.Report, val serviceCalls: Int,
    ) { val complete: Boolean get() = report.complete && results.none { it.state in FAILURES } }

    val FAILURES = setOf(State.WATER_TRACE_MISSING, State.NO_REQUEST, State.UNREACHABLE, State.UNSUPPORTED, State.FAILED)

    fun requestKey(d: Discipline, r: SegmentRequest) = Planner.sha("${d.name}|${r.mode}|" + r.points.joinToString(";") { "${it.lat},${it.lon}" })

    fun token(it: Itinerary, requests: Map<String, SegmentRequest>): String = Planner.sha(
        it.segments.joinToString("/") { s -> "${s.id}:${s.discipline}:${requests[s.id]?.let { r -> requestKey(s.discipline, r) }}:" +
            (if (s.origin == GeometryOrigin.MANUAL || s.origin == GeometryOrigin.IMPORTED) Multisport.segmentKey(s) else "") } +
            "#" + it.transitions.joinToString("/") { t -> "${t.id}@${t.location?.lat},${t.location?.lon}" })

    fun plan(it: Itinerary, requests: Map<String, SegmentRequest>, router: SegmentRouter, previous: Plan? = null, elevation: ElevationAdapter? = null): Plan {
        require(requests.keys.all { k -> it.segments.any { s -> s.id == k } }) { "demande pour un segment inconnu" }
        var calls = 0
        val prevResults = previous?.results?.associateBy { r -> r.segmentId }.orEmpty()
        val prevSegs = previous?.itinerary?.segments?.associateBy { s -> s.id }.orEmpty()
        val results = mutableListOf<SegmentResult>()
        val segs = it.segments.map { s ->
            val water = s.discipline == Discipline.SWIM_OPEN_WATER || s.discipline == Discipline.PADDLE
            val req = requests[s.id]
            when {
                s.origin == GeometryOrigin.MANUAL && s.geometry.isNotEmpty() -> { results += SegmentResult(s.id, State.KEPT_MANUAL, null, Provenance(s.source ?: "tracé à la main", Multisport.segmentKey(s), null, 0, GeometryOrigin.MANUAL), null); s }
                s.origin == GeometryOrigin.IMPORTED && s.geometry.isNotEmpty() -> { results += SegmentResult(s.id, State.KEPT_IMPORTED, null, Provenance(s.source ?: "fichier importé", Multisport.segmentKey(s), null, 0, GeometryOrigin.IMPORTED), null); s }
                water -> { results += SegmentResult(s.id, State.WATER_TRACE_MISSING, null, null, "${s.label} : tracer ou importer le parcours sur l'eau (jamais calculé)"); s.copy(geometry = emptyList(), origin = GeometryOrigin.NONE, elevationProfile = emptyList(), elevationSource = null) }
                req == null -> { results += SegmentResult(s.id, State.NO_REQUEST, null, null, "${s.label} : départ et arrivée à définir"); s.copy(geometry = emptyList(), origin = GeometryOrigin.NONE, elevationProfile = emptyList(), elevationSource = null) }
                else -> {
                    val key = requestKey(s.discipline, req)
                    val prev = prevResults[s.id]; val prevSeg = prevSegs[s.id]
                    if (prev != null && prev.requestKey == key && prev.state in setOf(State.ROUTED, State.REUSED) && prevSeg != null && prevSeg.geometry.isNotEmpty()) {
                        results += SegmentResult(s.id, State.REUSED, key, prev.provenance, null)
                        s.copy(geometry = prevSeg.geometry, origin = GeometryOrigin.ROUTED, source = prevSeg.source,
                            elevationProfile = prevSeg.elevationProfile, elevationSource = prevSeg.elevationSource)
                    } else {
                        calls++
                        when (val o = router.route(s.discipline, req)) {
                            is RouteOutcome.Routed -> { results += SegmentResult(s.id, State.ROUTED, key, o.provenance, null)
                                val geo = o.route.segments.ifEmpty { listOf(o.route.points) }
                                // Relief : seulement si la géométrie n'en porte pas ; profil réel ou rien (jamais interpolé).
                                val prof = if (s.discipline.reliefRelevant && geo.flatten().any { p -> p.elevation == null } && elevation != null) { calls++; elevation.profile(o.route) } else null
                                s.copy(geometry = geo, origin = GeometryOrigin.ROUTED, source = o.provenance.provider,
                                    elevationProfile = prof.orEmpty(), elevationSource = prof?.let { "IGN RGE ALTI (altimétrie Géoplateforme)" }) }
                            // Échec : l'ancienne géométrie (autre demande) n'est JAMAIS conservée comme courante.
                            is RouteOutcome.Unreachable -> { results += SegmentResult(s.id, State.UNREACHABLE, key, null, o.reasonFr); s.copy(geometry = emptyList(), origin = GeometryOrigin.NONE, source = null, elevationProfile = emptyList(), elevationSource = null) }
                            is RouteOutcome.Unsupported -> { results += SegmentResult(s.id, State.UNSUPPORTED, key, null, o.reasonFr); s.copy(geometry = emptyList(), origin = GeometryOrigin.NONE, source = null, elevationProfile = emptyList(), elevationSource = null) }
                            is RouteOutcome.Failed -> { results += SegmentResult(s.id, State.FAILED, key, null, o.reasonFr); s.copy(geometry = emptyList(), origin = GeometryOrigin.NONE, source = null, elevationProfile = emptyList(), elevationSource = null) }
                        }
                    }
                }
            }
        }
        val out = it.copy(segments = segs)
        return Plan(token(it, requests), out, results, Multisport.analyse(out), calls)
    }

    /** Publication d'un résultat arrivé tard : seulement si son jeton correspond encore à la demande courante. */
    fun publishable(late: Plan, current: Itinerary, currentRequests: Map<String, SegmentRequest>) = late.token == token(current, currentRequests)

    data class Variant(val label: String, val mode: RunMode, val outcome: RouteOutcome)
    data class Variants(val segmentId: String, val variants: List<Variant>, val comparison: RouteComparison.Comparison?)

    /** Variantes d'un segment selon les modes demandés ; comparaison factuelle des deux premières routées, sans recommandation. */
    fun variants(it: Itinerary, segmentId: String, base: SegmentRequest, modes: List<Pair<String, RunMode>>, router: SegmentRouter): Variants {
        val s = it.segments.single { x -> x.id == segmentId }
        val vs = modes.map { (label, m) -> Variant(label, m, router.route(s.discipline, base.copy(mode = m))) }
        val routed = vs.filter { v -> v.outcome is RouteOutcome.Routed }
        val cmp = if (routed.size >= 2) RouteComparison.compare(
            RouteComparison.Variant(routed[0].label, (routed[0].outcome as RouteOutcome.Routed).route, null),
            RouteComparison.Variant(routed[1].label, (routed[1].outcome as RouteOutcome.Routed).route, null)) else null
        return Variants(segmentId, vs, cmp)
    }
}

/**
 * Adaptateur RÉEL du relief IGN (RGE ALTI) avec les mêmes paramètres que `RouteService.withElevation` du produit :
 * échantillonnage `RouteMath.sampled` (≤ 180 points), analyse `RouteMath.parseElevation`. Injoignable ⇒ relief inconnu.
 */
class ElevationAdapter(private val transport: (String) -> String?) {
    fun url(route: RunningRoute): String {
        val samples = RouteMath.sampled(route.points)
        return "https://data.geopf.fr/altimetrie/1.0/calcul/alti/rest/elevation.json?" + RouteMath.query(linkedMapOf(
            "lon" to samples.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lon) },
            "lat" to samples.joinToString("|") { "%.6f".format(java.util.Locale.ROOT, it.lat) },
            "resource" to "ign_rge_alti_wld", "zonly" to "true", "indent" to "false", "delimiter" to "|"))
    }

    /** Profil d'altitude échantillonné ; null si le service ne répond pas ou si une valeur manque (jamais complété). */
    fun profile(route: RunningRoute): List<GeoPoint>? {
        val u = url(route)
        val body = try { transport(u) } catch (e: Exception) { null } ?: return null
        return try { RouteMath.parseElevation(body, RouteMath.sampled(route.points)) } catch (e: RuntimeException) { null }
    }
}
