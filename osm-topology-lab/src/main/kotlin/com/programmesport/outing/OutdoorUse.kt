package com.programmesport.outing

import com.programmesport.GeoCause
import com.programmesport.GeoPoint
import com.programmesport.ItineraryHold
import com.programmesport.OutingFigures
import com.programmesport.RouteMath
import com.programmesport.RouteNetworkRank
import com.programmesport.RouteRequest
import com.programmesport.RouteVariantSearch
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.compare.RouteComparison
import com.programmesport.nav.CourseCues
import com.programmesport.nav.GuidanceMotion
import com.programmesport.nav.LiveGuidance
import com.programmesport.offline.OfflinePreparation
import com.programmesport.offline.PmTiles
import com.programmesport.offline.TilePackStore
import com.programmesport.place.PlaceIndexStore
import java.time.Instant
import java.time.LocalDate

/**
 * Lecture pour Work. Aucun routage, aucun GPS, aucun téléchargement.
 * [Plan] et [Activity] sont deux types : les mètres prévus ne deviennent pas les mètres parcourus.
 * La durée n'est pas inventée ici : elle est celle déjà portée par le tracé, ou indisponible.
 */
object OutdoorUse {
    data class Plan(
        val distance: OutingFigures.Figure,
        val ascent: OutingFigures.Figure,
        val duration: OutingFigures.Figure,
    )

    data class Activity(
        val recordedM: Double,
        val movingMs: Long,
        val elapsedMs: Long?,
        val ascentM: Double?,
        val elevationPartial: Boolean?,
        val paceSecondsPerKm: Double?,
        val averageSpeedMps: Double?,
        val gaps: Set<RecordingRecovery.Gap>,
        val sampleUses: Map<SampleUse, Int>,
        /** Affiché à côté, jamais recopié dans [recordedM]. */
        val plannedM: Double?,
    )

    data class Mode(
        val travel: TravelMode,
        val mode: RunMode,
        val constraints: List<String>,
        val durationFr: String,
    )

    /**
     * Enregistrement volontaire. Les marques partent avec les changements d'état.
     * [plannedM] reste à côté du résultat. Le magasin, s'il est fourni, est celui de [OutingStore] :
     * le fichier relu par [OutingStore.loadRecording] garde une durée écoulée à 0.
     */
    class Session(
        val id: String,
        val kind: OutdoorKind,
        val plannedM: Double?,
        private val journal: OutingStore? = null,
    ) {
        private val recorder = ActivityRecorder(id, kind)
        private val marks = ArrayList<OutingMark>()
        val phase: RecorderPhase get() = recorder.phase

        /** Même lecture que la session Android : la trace déjà tenue, pas un second journal. */
        fun summary(): RecordingSummary = recorder.summary()

        fun start(at: Instant) {
            recorder.start(at)
            mark(OutingMarkKind.START, at)
        }

        fun pause(at: Instant) {
            recorder.pause(at)
            mark(OutingMarkKind.PAUSE, at)
        }

        fun resume(at: Instant) {
            recorder.resume(at)
            mark(OutingMarkKind.RESUME, at)
        }

        fun accept(lat: Double, lon: Double, time: Instant, accuracyM: Double?, elevationM: Double?): GpsSample {
            val sample = recorder.accept(lat, lon, time, accuracyM, elevationM)
            journal?.appendJournal(id, sample)
            return sample
        }

        /** Si l'arrêt arrive pendant une pause, le recorder ferme l'horloge sans marque RESUME inventée. */
        fun stop(at: Instant): Activity {
            val saved = recorder.stop(at)
            mark(OutingMarkKind.STOP, at)
            journal?.saveRecording(saved)
            return activity(saved, marks.toList(), plannedM)
        }

        private fun mark(kind: OutingMarkKind, at: Instant) {
            val written = OutingMark(kind, at.toEpochMilli())
            marks += written
            journal?.appendMark(id, written)
        }
    }

    fun plan(route: RunningRoute): Plan {
        val report = OutingFigures.assess(route.withAscentFromProfile())
        return Plan(report.distance, report.ascent, report.duration)
    }

    fun plan(course: CoursePlan): Plan = Plan(
        lift(PlanFigures.distance(course)),
        lift(PlanFigures.ascent(course)),
        OutingFigures.Figure(
            OutingFigures.Kind.NOT_CALCULABLE, null,
            "Ce plan n'a pas de durée. Aucune allure de plat n'est appliquée.",
            listOf(GeoCause.PACE_OR_SPEED_ABSENT),
        ),
    )

    fun activity(saved: RecordingSummary, marks: List<OutingMark> = emptyList(), plannedM: Double? = null): Activity {
        val recovered = RecordingRecovery.from(saved, marks)
        return Activity(
            recovered.distanceM,
            recovered.movingMs,
            recovered.elapsedMs,
            recovered.ascentM,
            recovered.elevationPartial,
            recovered.paceSecondsPerKm,
            recovered.averageSpeedMps,
            recovered.gaps,
            saved.samples.groupingBy { it.use }.eachCount(),
            plannedM,
        )
    }

    fun intake(xml: String): GpxIntake = GpxExchange.intake(xml)

    fun export(samples: List<GpsSample>): String = GpxExchange.write(samples)

    fun offline(
        geometry: RunningRoute?,
        archives: List<PmTiles> = emptyList(),
        tiles: TilePackStore? = null,
        places: PlaceIndexStore? = null,
        hold: ItineraryHold? = null,
        today: LocalDate = LocalDate.parse("2026-10-17"),
    ): OfflinePreparation.Report = OfflinePreparation.assess(
        geometry,
        hold = hold,
        tiles = tiles,
        places = places,
        openedArchives = archives,
        today = today,
    )

    /** Modes dont la durée et la demande IGN existent déjà. Ce n'est pas un calcul d'itinéraire. */
    fun modes(): List<Mode> = listOf(
        Mode(TravelMode.WALK, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.WALK),
            "Marche : 4 km/h ou allure saisie, plus 1 min par 10 m, seulement si le dénivelé est connu et la géométrie n'est pas trop lâche."),
        Mode(TravelMode.RUN, RunMode.TRAIL, RouteMath.footConstraints(RunMode.TRAIL, TravelMode.RUN),
            "Trail : pas de durée d'allure plate dès que le relief est inconnu ou important."),
        Mode(TravelMode.RUN, RunMode.EASY, RouteMath.footConstraints(RunMode.EASY, TravelMode.RUN),
            "Course facile : allure saisie. Refusée quand la montée pèse au moins la moitié du temps de plat."),
        Mode(TravelMode.RUN, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.RUN),
            "Course sur route : repère hors relief. La demande bannit sentier, chemin et escalier."),
        Mode(TravelMode.BIKE, RunMode.ROAD, RouteMath.footConstraints(RunMode.ROAD, TravelMode.BIKE),
            "Vélo : distance × vitesse, hors relief. Aucune contrainte piétonne."),
    )

    /**
     * Nature déjà portée par le tracé. Pas un routage.
     * [RouteNetworkRank.Reading.sentierLeads] faux : ne pas intituler le tracé sentier de montagne.
     * La durée et le dénivelé restent [plan].
     */
    fun ground(route: RunningRoute): RouteNetworkRank.Reading = RouteNetworkRank.read(route)

    /** Classement de géométries déjà reçues. [RouteNetworkRank.Report.substitutes] reste faux. */
    fun network(variants: List<RouteNetworkRank.Named>, travel: TravelMode, mode: RunMode): RouteNetworkRank.Report =
        RouteNetworkRank.rank(variants, travel, mode)

    /**
     * Pesée de géométries déjà reçues. Le classement de nature de voie et la comparaison de longueurs
     * restent côte à côte. Aucune variante n'est choisie à la place de la personne. Le plus court n'est
     * pas déclaré pertinent pour une autre pratique. Rien ici n'est une preuve de sécurité.
     */
    data class Weighing(
        val rank: RouteNetworkRank.Report,
        val comparison: RouteComparison.Comparison?,
        val shortestLabel: String,
        val shownFirst: String,
        val shorterIsFirst: Boolean,
        val linesFr: List<String>,
    )

    fun weigh(variants: List<RouteNetworkRank.Named>, travel: TravelMode, mode: RunMode): Weighing {
        val rank = network(variants, travel, mode)
        val shortest = variants.minBy { it.route.distanceM }
        val first = variants.first { it.label == rank.order.first() }
        val other = variants.firstOrNull { it.label != first.label }
        val comparison = if (other == null) null else {
            val second = if (shortest.label != first.label) shortest else other
            RouteComparison.compare(
                RouteComparison.Variant(first.label, first.route, null),
                RouteComparison.Variant(second.label, second.route, null),
            )
        }
        val lines = ArrayList<String>()
        lines += when {
            other == null -> "Une seule géométrie reçue. Aucune autre n'est dessinée."
            shortest.label == first.label ->
                "La géométrie mise devant est aussi la plus courte. Cela n'en fait pas la plus pertinente pour une autre pratique, ni une preuve de sécurité."
            else ->
                "« ${first.label} » est mise devant « ${shortest.label} », qui est plus courte. Le plus court n'est pas le plus pertinent pour cette pratique."
        }
        lines += "Cette lecture décrit des natures de voie déjà reçues. Elle ne démontre pas la sécurité, l'ouverture du jour, ni un chemin qui n'a pas été reçu."
        if (comparison != null) lines += "La comparaison chiffre les écarts. Elle ne choisit pas à la place de la personne."
        return Weighing(rank, comparison, shortest.label, first.label, shortest.label == first.label, lines)
    }

    /**
     * Sondes à envoyer, dans l'ordre, sans réseau. Work exécute [RouteVariantSearch.Plan.probes],
     * s'arrête sur [variantNext], puis lit [variantRead]. Au plus deux demandes, jamais une ligne droite de remplacement.
     */
    fun variantPlan(request: RouteRequest, points: List<GeoPoint>, legCount: Int = 1): RouteVariantSearch.Plan =
        RouteVariantSearch.plan(request, points, legCount)

    fun variantNext(
        plan: RouteVariantSearch.Plan,
        replies: List<RouteVariantSearch.Raw>,
        elapsedMs: Long,
        cancelled: Boolean = false,
    ): RouteVariantSearch.Next = RouteVariantSearch.next(plan, replies, elapsedMs, cancelled)

    fun variantRead(
        request: RouteRequest,
        plan: RouteVariantSearch.Plan,
        replies: List<RouteVariantSearch.Raw>,
        at: Long,
        stop: RouteVariantSearch.Stop,
    ): RouteVariantSearch.Outcome = RouteVariantSearch.interpret(request, plan, replies, at, stop)

    /**
     * Arrivée à partir d'une lecture de guidage déjà tenue.
     * [plannedSpeedMps] n'est utilisé que si le mouvement mesuré ne suffit pas, et la source le dit.
     * Ce n'est pas la distance de [activity].
     */
    fun guidanceArrival(
        remainingM: Double?,
        reading: GuidanceMotion.Reading,
        plannedSpeedMps: Double?,
        minMovingM: Double = 500.0,
        minMovingS: Long = 120,
        finished: Boolean = false,
    ): GuidanceMotion.Arrival = GuidanceMotion.arrival(remainingM, reading, plannedSpeedMps, minMovingM, minMovingS, finished)

    /**
     * Session d'annonces pour un guidage déjà ouvert. Ne relit pas le GPS et ne recalcule pas l'itinéraire.
     * [resumed] est [CourseCues.snapshot], y compris après un processus tué.
     * Sans cet instantané, un guidage déjà en pause ne redit pas le départ ni les manœuvres dépassées.
     * Work appelle [CourseCues.start] seulement pour un guidage neuf, puis [CourseCues.hear] à chaque [LiveGuidance.Update].
     */
    fun guidanceCues(
        guidance: LiveGuidance,
        resumed: CourseCues.Snapshot? = null,
        options: CourseCues.Options = CourseCues.Options(),
    ): CourseCues {
        val cues = CourseCues(guidance.maneuvers, options)
        val snap = guidance.snapshot()
        when {
            resumed != null -> cues.restore(resumed)
            snap.alongM != null && snap.state == LiveGuidance.State.PAUSED -> cues.continueFrom(snap.alongM)
        }
        return cues
    }

    /**
     * Roadbook sur un itinéraire déjà calculé ou importé. Ne recalcule pas le tracé.
     * La fiche se construit avec [roadbookSheet]. La progression s'observe avec [RoadbookFollow],
     * à partir d'un [LiveGuidance.Update] : elle n'écrit pas le journal.
     */
    fun roadbook(route: RunningRoute, kind: OutdoorKind, id: String = route.id): Roadbook = Roadbook.open(route, kind, id)

    /** Même géométrie stockée que la préparation hors ligne. Null s'il n'y a pas de tracé. */
    fun roadbook(plan: CoursePlan): Pair<RunningRoute, Roadbook>? = Roadbook.open(plan)

    /** [today] date la fraîcheur des cartes. Sans tuile installée, la géométrie n'est pas présentée comme une carte. */
    fun roadbookSheet(route: RunningRoute, book: Roadbook, today: LocalDate): RoadbookSheet.Sheet =
        RoadbookSheet.build(route, book, today)

    fun roadbookFollow(sheet: RoadbookSheet.Sheet): RoadbookFollow = RoadbookFollow(sheet)

    /**
     * Guidage, annonces et roadbook d'un tracé déjà tenu.
     * Null si la fiche ou l'instantané ne correspondent pas. N'ouvre pas de journal.
     */
    fun follow(
        route: RunningRoute,
        sheet: RoadbookSheet.Sheet,
        guidance: LiveGuidance.Snapshot? = null,
        cues: CourseCues.Snapshot? = null,
        roadbook: RoadbookFollow.Snapshot? = null,
        options: LiveGuidance.Options = LiveGuidance.Options(),
    ): OutdoorFollow? = OutdoorFollow.open(route, sheet, guidance, cues, roadbook, options)

    private fun lift(figure: PlanFigures.Figure) =
        OutingFigures.Figure(OutingFigures.Kind.valueOf(figure.kind.name), figure.value, figure.textFr)
}

/** Dénivelé déjà calculable par [RouteMath.ascent]. Un profil incomplet reste absent. */
internal fun RunningRoute.withAscentFromProfile(): RunningRoute {
    if (ascentM != null) return this
    val legs = segments.filter { it.size >= 2 }.ifEmpty { listOf(points) }
    val gains = legs.map { RouteMath.ascent(it) }
    if (gains.isEmpty() || gains.any { it == null }) return this
    return copy(ascentM = gains.sumOf { it!! })
}
