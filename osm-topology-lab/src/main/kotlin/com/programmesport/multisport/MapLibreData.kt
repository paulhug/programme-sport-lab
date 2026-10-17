package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch
import com.programmesport.place.PlacementFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Adaptateur DONNÉES pour MapLibre (candidat Work) : GeoJSON des résultats de recherche, du repère provisoire/confirmé et
 * de l'itinéraire multisport. Aucune UI, aucun style imposé (Claude) : seulement des propriétés à styliser.
 * Règles : une lacune n'est JAMAIS une ligne (deux points `gap_end`/`gap_start`) ; longitudes « déroulées » à ±180°
 * pour qu'une ligne traversant l'antiméridien ne fasse pas le tour du monde.
 */
object MapLibreData {
    private fun coords(points: List<GeoPoint>): JsonArray = buildJsonArray {
        var prev: Double? = null; var shift = 0.0
        points.forEach { p ->
            prev?.let { q -> val d = p.lon - q; if (d > 180) shift -= 360 else if (d < -180) shift += 360 }
            prev = p.lon
            addJsonArray { add(p.lon + shift); add(p.lat) }
        }
    }
    private fun point(p: GeoPoint, props: JsonObject.() -> Unit = {}) = buildJsonObject {
        put("type", "Feature"); putJsonObject("geometry") { put("type", "Point"); putJsonArray("coordinates") { add(p.lon); add(p.lat) } }
    }

    private fun feature(geom: JsonObject, props: Map<String, Any?>) = buildJsonObject {
        put("type", "Feature"); put("geometry", geom)
        putJsonObject("properties") { props.forEach { (k, v) -> when (v) { null -> Unit; is Number -> put(k, v); is Boolean -> put(k, v); else -> put(k, v.toString()) } } }
    }
    private fun pt(p: GeoPoint) = buildJsonObject { put("type", "Point"); putJsonArray("coordinates") { add(p.lon); add(p.lat) } }
    private fun fc(fs: List<JsonObject>) = buildJsonObject { put("type", "FeatureCollection"); put("features", JsonArray(fs)) }

    fun searchResults(groups: List<PlaceSearch.Group>): JsonObject = fc(groups.mapIndexed { i, g -> feature(pt(g.representative.point), mapOf(
        "role" to "result", "id" to g.id, "rank" to i, "title" to g.titleFr, "subtitle" to g.subtitleFr, "category" to g.representative.category.name,
        "precision" to g.representative.precision.name, "approx_radius_m" to g.representative.precision.approxRadiusM, "match" to g.match.name)) })

    /** Repère provisoire (non enregistrable) et/ou point confirmé (seule valeur à enregistrer), distingués par `role`. */
    fun placement(s: PlacementFlow.State): JsonObject = fc(listOfNotNull(
        s.provisional?.let { p -> feature(pt(p.point), mapOf("role" to "provisional", "precision" to p.precision.name, "approx_radius_m" to p.precision.approxRadiusM, "confirmable" to (p.precision in setOf(PlaceSearch.Precision.ADDRESS, PlaceSearch.Precision.FEATURE)))) },
        s.userPoint?.let { p -> feature(pt(p), mapOf("role" to "user_placed_unconfirmed")) },
        s.confirmed?.let { c -> feature(pt(c.point), mapOf("role" to "confirmed", "basis" to c.basis.name, "label" to c.labelFr)) },
    ))

    fun itinerary(r: Multisport.Report, it: Itinerary): JsonObject {
        val fs = mutableListOf<JsonObject>()
        it.segments.forEachIndexed { i, s -> s.geometry.forEachIndexed { k, part -> if (part.size >= 2)
            fs += feature(buildJsonObject { put("type", "LineString"); put("coordinates", coords(part)) }, mapOf(
                "role" to "segment", "segment_id" to s.id, "position" to i, "discipline" to s.discipline.name, "label" to s.label,
                "origin" to s.origin.name, "part" to k, "water" to (s.discipline == Discipline.SWIM_OPEN_WATER || s.discipline == Discipline.PADDLE))) } }
        r.transitions.forEach { t -> t.location?.let { p -> fs += feature(pt(p), mapOf("role" to "transition", "transition_id" to t.id, "label" to t.label, "user_duration_s" to t.userDurationS)) } }
        // Lacunes : extrémités seulement, jamais de segment qui les relie.
        it.segments.forEachIndexed { i, s ->
            s.geometry.zipWithNext().forEach { (a, b) -> if (a.isNotEmpty() && b.isNotEmpty()) {
                fs += feature(pt(a.last()), mapOf("role" to "gap_end", "segment_id" to s.id)); fs += feature(pt(b.first()), mapOf("role" to "gap_start", "segment_id" to s.id)) } }
        }
        r.findings.filter { f -> f.kind == Multisport.Kind.GAP_INCOMPLETE }.forEach { f ->
            fs += feature(buildJsonObject { put("type", "Point"); putJsonArray("coordinates") {} }.let { _ ->
                val seg = it.segments.firstOrNull { s -> s.id == f.segmentId }
                val t = r.transitions.first { t -> t.id == f.transitionId }
                pt(seg?.let { s -> if (s.id == t.between.first) s.geometry.lastOrNull { g -> g.isNotEmpty() }?.last() else s.geometry.firstOrNull { g -> g.isNotEmpty() }?.first() } ?: t.location ?: return@forEach)
            }, mapOf("role" to "gap_marker", "transition_id" to f.transitionId, "distance_m" to f.distanceM, "text" to f.detailFr))
        }
        return fc(fs)
    }

    /** Emprise [ouest, sud, est, nord] ; est > 180 si l'itinéraire traverse l'antiméridien (convention MapLibre). */
    fun bounds(it: Itinerary): DoubleArray? {
        val parts = it.segments.flatMap { s -> s.geometry }.filter { p -> p.isNotEmpty() }
        if (parts.isEmpty()) return null
        // Déroulé GLOBAL sur toute la suite de points (défaut corrigé : par tronçon, deux tronçons de part et d'autre
        // de ±180° donnaient une emprise de 360°).
        val lons = coords(parts.flatten()).map { c -> (c as JsonArray)[0].toString().toDouble() }
        val lats = parts.flatten().map { p -> p.lat }
        return doubleArrayOf(lons.min(), lats.min(), lons.max(), lats.max())
    }
}
