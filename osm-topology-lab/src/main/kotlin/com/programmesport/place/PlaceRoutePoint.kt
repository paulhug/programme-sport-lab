package com.programmesport.place

import com.programmesport.RouteWaypoint
import com.programmesport.RouteWaypointChange
import com.programmesport.RouteWaypointEdits

/**
 * Dernier maillon : une confirmation devient une étape de parcours.
 * Le centre de carte, le repère provisoire et un résultat seulement choisi ne sont jamais copiés.
 * Aucune coordonnée n'est inventée : le point est celui de [PlacementFlow.Confirmed], altitude comprise (souvent absente).
 * [RouteWaypoint] ne porte pas la provenance : elle reste dans [Stop], à conserver à côté de l'étape.
 */
object PlaceRoutePoint {
    data class Stop(
        val waypoint: RouteWaypoint,
        val basis: PlacementFlow.Basis,
        val precision: PlaceSearch.Precision,
        val fromGroup: String?,
    )

    data class Inserted(val change: RouteWaypointChange, val stop: Stop)

    fun adopt(state: PlacementFlow.State, id: String): Stop {
        require(id.isNotBlank() && id.length <= 100) { "Identifiant d'étape invalide" }
        val c = state.confirmed
        if (state.phase != PlacementFlow.Phase.CONFIRMED || c == null)
            throw IllegalArgumentException("Point non confirmé : le centre de la carte, le repère provisoire et un résultat seulement choisi ne deviennent pas un point de parcours.")
        if (!c.point.valid()) throw IllegalArgumentException("Point invalide")
        if (c.basis == PlacementFlow.Basis.PRECISE_RESULT &&
            c.precision !in setOf(PlaceSearch.Precision.ADDRESS, PlaceSearch.Precision.FEATURE))
            throw IllegalArgumentException("Résultat approché : placez le point sur la carte avant de l'utiliser.")
        val label = c.labelFr.trim().take(240).ifBlank { "Point placé sur la carte" }
        return Stop(RouteWaypoint(id, label, c.point), c.basis, c.precision, c.fromGroup)
    }

    fun insert(stops: List<RouteWaypoint>, at: Int, state: PlacementFlow.State, id: String): Inserted {
        val stop = adopt(state, id)
        return Inserted(RouteWaypointEdits.insert(stops, at, stop.waypoint), stop)
    }
}
