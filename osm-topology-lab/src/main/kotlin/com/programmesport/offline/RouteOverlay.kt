package com.programmesport.offline

import com.programmesport.RunningRoute
import com.programmesport.nav.LiveGuidance
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Surcouche GeoJSON (RFC 7946) d'un itinéraire pour MapLibre : un LineString PAR tronçon (jamais relié), départ, arrivée, étapes et
 * manœuvres mesurées par [LiveGuidance]. ±180° : le tronçon est coupé en MultiLineString (RFC 7946 §3.1.9). Coordonnées 6 décimales.
 */
object RouteOverlay {
    fun geoJson(route: RunningRoute): JsonObject {
        val g = LiveGuidance(route)
        fun c(lon: Double, lat: Double) = buildJsonArray { add(JsonPrimitive(Math.round(lon * 1e6) / 1e6)); add(JsonPrimitive(Math.round(lat * 1e6) / 1e6)) }
        val feats = mutableListOf<JsonObject>()
        route.segments.ifEmpty { listOf(route.points) }.forEachIndexed { i, seg ->
            val parts = mutableListOf(mutableListOf(seg.first()))
            seg.zipWithNext().forEach { (a, b) -> if (kotlin.math.abs(b.lon - a.lon) > 180) parts += mutableListOf(b) else parts.last() += b }
            feats += buildJsonObject { put("type", "Feature")
                putJsonObject("properties") { put("kind", "leg"); put("leg", i) }
                putJsonObject("geometry") {
                    if (parts.size == 1) { put("type", "LineString"); put("coordinates", JsonArray(parts[0].map { c(it.lon, it.lat) })) }
                    else { put("type", "MultiLineString"); put("coordinates", JsonArray(parts.map { p -> JsonArray(p.map { c(it.lon, it.lat) }) })) }
                } }
        }
        fun point(kind: String, lon: Double, lat: Double, props: Map<String, Any?> = emptyMap()) = buildJsonObject { put("type", "Feature")
            putJsonObject("properties") { put("kind", kind); props.forEach { (k, v) -> when (v) { is Number -> put(k, v); is String -> put(k, v); null -> {} } } }
            putJsonObject("geometry") { put("type", "Point"); put("coordinates", c(lon, lat)) } }
        val idx = com.programmesport.map.RouteIndex(route)
        idx.legs.firstOrNull()?.points?.firstOrNull()?.let { feats += point("start", it.lon, it.lat) }
        g.maneuvers.forEach { m -> idx.pointAt(m.atM.coerceAtMost(idx.lengthM))?.point?.let { p ->
            feats += point(if (m.kind == LiveGuidance.ManeuverKind.FINISH) "finish" else "maneuver", p.lon, p.lat,
                mapOf("maneuver" to m.kind.name, "atM" to Math.round(m.atM), "angleDeg" to m.angleDeg?.let { Math.round(it) }, "label" to m.label)) } }
        return buildJsonObject { put("type", "FeatureCollection"); put("features", JsonArray(feats))
            putJsonObject("properties") { put("routeKey", LiveGuidance.routeKey(route)); put("lengthM", Math.round(idx.lengthM)) } }
    }
}
