package com.programmesport.pipeline

import com.programmesport.GpxImport
import com.programmesport.OfflineCoverage
import com.programmesport.OfflineMapManifest
import com.programmesport.RouteFreshness
import com.programmesport.RunningRoute
import com.programmesport.export.ExportOptions
import com.programmesport.export.RouteExport
import com.programmesport.map.GradeSections
import com.programmesport.map.RouteIndex
import com.programmesport.map.RouteProfile
import com.programmesport.relief.ElevationQuality
import com.programmesport.safety.EvidenceSources
import com.programmesport.safety.SafetyMode
import com.programmesport.safety.SegmentConfidence
import com.programmesport.safety.SegmentVerdict
import com.programmesport.track.GpxReceivedTimes
import com.programmesport.track.TrackAnomalies
import java.time.Instant

/**
 * Exemple de raccord de bout en bout, pur et sans réseau, pour Work : import GPX → contrôles de trace → profil
 * et pentes → qualité du relief → praticabilité (sources fournies) → export → réimport → couverture hors ligne.
 * Ne remplace pas `RouteController` (autorité Work) : il montre l'ordre des appels et la forme des données
 * à afficher (Claude décide de l'affichage). Aucune géométrie n'est modifiée ; tout écart est rapporté.
 */
object OutdoorPipeline {
    data class Input(
        val gpx: ByteArray,
        val importedAt: Instant,
        val reliefSource: ElevationQuality.Source,
        /** Mode choisi par la personne : un GPX ne le porte pas (`GpxImport` rend une trace en mode par défaut du modèle (`RUN`, course ; corrigé jalon 8 : pas « marche »)). */
        val travel: com.programmesport.TravelMode? = null,
        val evidence: (RunningRoute) -> List<EvidenceSources.Placed> = { emptyList() },
        val offline: OfflineMapManifest? = null,
    )

    /** Forme de données proposée à Claude : faits, inconnus et messages ; aucune couleur ni hiérarchie imposée. */
    data class Report(
        val name: String,
        val lengthM: Double,
        val legs: Int,
        val fingerprint: String,
        val geometryKey: String,
        val slopeZones: List<SlopeZone>,
        val reliefGaps: List<Portion>,
        val reliefCoverage: Double,
        val ascentBandM: ClosedFloatingPointRange<Double>?,
        val durationReliable: Boolean,
        val practicability: List<PracticabilityZone>,
        val practicabilityCoverage: Double?,
        val anomalies: List<TrackAnomalies.Finding>,
        val receivedTimeFlags: Set<GpxReceivedTimes.Flag>,
        val exportRoundTripStable: Boolean,
        /** Non nul si l'export brut ne se relit pas : version allégée proposée (Work/Claude décident de l'offrir). */
        val exportAdaptation: ExportAdaptation?,
        val offline: OfflineCoverage.Result?,
        val noticesFr: List<String>,
    ) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(noticesFr)
    }
    data class ExportAdaptation(val pointsBefore: Int, val pointsAfter: Int, val maxDeviationM: Double, val rereadable: Boolean, val noteFr: String,
                                val ascentBeforeM: Double?, val ascentAfterM: Double?)
    data class SlopeZone(val leg: Int, val fromM: Double, val toM: Double, val up: Boolean, val steepestPercent: Double, val probableArtefact: Boolean)
    data class Portion(val leg: Int, val fromM: Double, val toM: Double, val reason: String)
    data class PracticabilityZone(val fromM: Double, val toM: Double, val verdict: SegmentVerdict, val reasonCodes: List<String>)

    fun run(input: Input): List<Report> {
        val routes = GpxImport.parse(input.gpx, input.importedAt.toEpochMilli())
        val times = GpxReceivedTimes.read(input.gpx, routes, input.importedAt)
        return routes.map { route -> report(input.travel?.let { route.copy(travel = it) } ?: route, times.flags, input) }
    }

    fun report(route: RunningRoute, timeFlags: Set<GpxReceivedTimes.Flag>, input: Input): Report {
        val index = RouteIndex(route)
        val profile = RouteProfile(index)
        val grades = GradeSections.analyse(profile)
        val quality = ElevationQuality.assess(profile, input.reliefSource, grades)
        val artefactKeys = quality.artefacts.map { it.leg to it.startM }.toSet()
        val placed = input.evidence(route)
        val assessment = if (placed.isEmpty()) null else SegmentConfidence().assess(SegmentConfidence.Input(route, SafetyMode(route.travel), placed))
        // Export puis réimport : la géométrie et les altitudes doivent revenir identiques.
        val exported = RouteExport.export(route, ExportOptions())
        val back = try { GpxImport.parse(exported.bytes, input.importedAt.toEpochMilli()) } catch (e: IllegalArgumentException) { emptyList() }
        // Relecture refusée (limites GpxImport) : proposer un export allégé MESURÉ, jamais substitué en silence.
        val adapted = if (back.isEmpty() && route.points.size > com.programmesport.multisport.GpxFormatAdapt.MAX_POINTS) {
            val (light, sim) = com.programmesport.multisport.GpxFormatAdapt.simplifyRoute(route)
            val ok = sim.withinLimit && runCatching { GpxImport.parse(RouteExport.export(light, ExportOptions()).bytes, 0) }.isSuccess
            ExportAdaptation(sim.pointsBefore, sim.pointsAfter, sim.maxDeviationM, ok, sim.noteFr!!, sim.ascentBefore["s1"], sim.ascentAfter["s1"])
        } else null
        val stable = back.size == 1 && OfflineCoverage.geometryKey(back.single()) == OfflineCoverage.geometryKey(route) &&
            back.single().points.map { it.elevation } == route.points.map { it.elevation }
        val notices = quality.noticesFr.toMutableList()
        if (!stable) notices += "L'export GPX ne restitue pas exactement ce tracé : ne pas l'utiliser comme référence."
        adapted?.let { a ->
            notices += when {
                a.rereadable -> "Export proposé en version allégée : " + a.noteFr
                a.noteFr.startsWith("Allègement insuffisant") -> a.noteFr
                else -> "Allègement insuffisant pour rester relisible : " + a.noteFr
            }
        }
        if (assessment == null) notices += "Praticabilité non évaluée : aucune source d'attributs de voie fournie."
        return Report(
            name = route.name, lengthM = index.lengthM, legs = index.legs.size,
            fingerprint = RouteFreshness.fingerprint(RouteFreshness.Request.of(route)),
            geometryKey = OfflineCoverage.geometryKey(route),
            slopeZones = grades.sections.map { SlopeZone(it.leg, it.startM, it.endM, it.direction == GradeSections.Direction.UP, it.steepestWindowPercent, (it.leg to it.startM) in artefactKeys) },
            reliefGaps = grades.gaps.filter { it.endM - it.startM > 1e-6 }.map { Portion(it.leg, it.startM, it.endM, it.reason.name) },
            reliefCoverage = grades.coverage,
            ascentBandM = quality.bands?.let { b -> b.last().ascentM..b.first().ascentM },
            durationReliable = quality.durationReliable,
            practicability = assessment?.segments?.map { PracticabilityZone(it.fromM, it.toM, it.verdict, it.reasons.map { r -> r.code }) } ?: emptyList(),
            practicabilityCoverage = assessment?.coverage,
            anomalies = TrackAnomalies.check(route),
            receivedTimeFlags = timeFlags,
            exportRoundTripStable = stable,
            exportAdaptation = adapted,
            offline = input.offline?.let { OfflineCoverage.check(it, route) },
            noticesFr = notices,
        )
    }
}
