package com.programmesport.map

import com.programmesport.GeoPoint
import kotlin.math.abs

/**
 * Compare une position déjà reçue et un point déjà affiché. Ne lit pas le GPS, ne crée pas de
 * coordonnée, ne déplace pas un symbole. La précision annoncée est un rayon fourni, pas une
 * exactitude réelle. Un écart visuel qui n'est pas dans ces deux points n'est pas inventé ici.
 */
object PositionFidelity {
    enum class Kind {
        /** Les deux points sont le même endroit numérique. */
        SAME_COORDINATES,
        /** Écart géographique au plus égal au rayon annoncé. Ce rayon ne prouve pas le terrain. */
        INSIDE_REPORTED_RADIUS,
        /** Écart géographique plus grand que le rayon annoncé. Ce rayon ne l'explique pas. */
        OUTSIDE_REPORTED_RADIUS,
        /** L'écart au sol correspond à un décalage d'écran annoncé, à ce zoom et cette taille de tuile. */
        CONSISTENT_WITH_SCREEN_OFFSET,
        /** Lire le point affiché en inversant latitude et longitude le ramène sur le fix. */
        AXES_SWAPPED,
        INVALID,
    }

    data class Report(
        val kind: Kind,
        val separationM: Double?,
        val accuracyM: Double?,
        /** Vrai seulement si l'écart mesuré tient dans le rayon annoncé. Jamais une garantie de terrain. */
        val insideReportedRadius: Boolean,
        val linesFr: List<String>,
    )

    /** Résidu sol d'un aller-retour Web Mercator (affichage), pas un contrôle de tuile ni de GPU. */
    fun roundTripM(point: GeoPoint): Double {
        require(point.valid())
        val back = GeoPoint(
            CameraPlanner.latOf(CameraPlanner.mercY(point.lat)),
            GeoWrap.normalizeLon(CameraPlanner.lonOf(CameraPlanner.mercX(point.lon))),
        )
        return RouteIndex.haversine(point, back)
    }

    /**
     * Mètres au sol d'un décalage d'écran, au centre de la vue. `tileSize` 512 = zoom MapLibre,
     * 256 = ancien canevas. Les deux conventions ne se mélangent pas : le même nombre de pixels
     * vaut deux fois plus de mètres avec 256.
     */
    fun screenOffsetGroundM(pixels: Double, zoom: Double, latitude: Double, tileSize: Double): Double {
        require(pixels.isFinite() && pixels >= 0.0 && zoom.isFinite() && latitude.isFinite() && tileSize > 0.0)
        return pixels * CameraPlanner.metersPerPixel(zoom, latitude, tileSize)
    }

    fun classify(
        fix: GeoPoint,
        shown: GeoPoint,
        accuracyM: Double?,
        zoom: Double? = null,
        screenOffsetPx: Double? = null,
        tileSize: Double = 512.0,
        ageMillis: Long? = null,
    ): Report {
        if (!fix.valid() || !shown.valid()) {
            return Report(Kind.INVALID, null, accuracyM?.takeIf { it.isFinite() && it >= 0.0 }, false,
                listOf("Point invalide : aucune position de remplacement n'est calculée."))
        }
        val swapped = GeoPoint(shown.lon, shown.lat)
        val direct = RouteIndex.haversine(fix, shown)
        val swappedM = if (swapped.valid()) RouteIndex.haversine(fix, swapped) else Double.POSITIVE_INFINITY
        val accuracy = accuracyM?.takeIf { it.isFinite() && it >= 0.0 }
        val lines = mutableListOf<String>()
        if (accuracy != null) {
            lines += "Rayon annoncé ${m(accuracy)}. Ce n'est pas une exactitude réelle, ni la position d'un symbole à l'écran."
        } else {
            lines += "Aucun rayon annoncé. L'absence de précision n'est pas un écart de zéro."
        }
        if (ageMillis != null) {
            lines += "Âge ${ageMillis} ms. Une précision courte ne situe pas un point ancien."
        }
        if (swappedM <= SAME_M && direct > 1_000.0) {
            lines += "Latitude et longitude semblent inversées : l'écart direct est ${m(direct)}, l'ordre inverse revient sur le point."
            return Report(Kind.AXES_SWAPPED, direct, accuracy, false, lines)
        }
        if (direct <= SAME_M) {
            lines += "Coordonnées identiques à ${m(direct)} près. Un écart visuel, s'il existe, n'est pas dans ces nombres : caméra, pixels du symbole, ou fond de carte."
            return Report(Kind.SAME_COORDINATES, direct, accuracy, true, lines)
        }
        val expected = if (zoom != null && screenOffsetPx != null && zoom.isFinite() && screenOffsetPx.isFinite() && screenOffsetPx >= 0.0)
            screenOffsetGroundM(screenOffsetPx, zoom, fix.lat, tileSize) else null
        if (expected != null && expected >= 1.0 && abs(direct - expected) <= expected * SCREEN_TOLERANCE) {
            lines += "Écart au sol ${m(direct)}, proche de ${m(expected)} pour ${screenOffsetPx} px au zoom $zoom, tuile ${tileSize.toInt()}."
            lines += "Un décalage d'écran change avec le zoom. Ce n'est pas un défaut de datum tant que la distance suit 1/2^zoom."
            val inside = accuracy != null && direct <= accuracy
            return Report(Kind.CONSISTENT_WITH_SCREEN_OFFSET, direct, accuracy, inside, lines)
        }
        val inside = accuracy != null && direct <= accuracy
        lines += "Écart géographique ${m(direct)}."
        lines += if (inside) "Il tient dans le rayon annoncé, sans prouver que le terrain est là."
        else if (accuracy != null) "Il dépasse le rayon annoncé. Ce rayon ne l'explique pas."
        else "Sans rayon, l'écart n'est pas classé comme une erreur de capteur."
        return Report(if (inside) Kind.INSIDE_REPORTED_RADIUS else Kind.OUTSIDE_REPORTED_RADIUS, direct, accuracy, inside, lines)
    }

    private fun m(v: Double) = "%.1f m".format(java.util.Locale.ROOT, v)

    private const val SAME_M = 0.05
    private const val SCREEN_TOLERANCE = 0.20
}
