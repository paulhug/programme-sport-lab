package com.programmesport

/**
 * Causes stables d'une valeur géographique absente ou incertaine.
 * L'Experience lit l'énumération. Elle ne reconnaît pas une phrase du moteur.
 * Un texte français de secours vit à côté, dans `GeoFidelity` : ce n'est pas une seconde grammaire à analyser.
 */
enum class GeoCause {
    /** Allure (min/km) ou vitesse (km/h) de référence non saisie. La marche a déjà sa règle de 4 km/h : ce n'est pas cette cause. */
    PACE_OR_SPEED_ABSENT,

    /** Aucune altitude reçue. */
    ELEVATION_UNKNOWN,

    /** Des altitudes manquent. Le nombre, s'il existe, n'est pas le total. */
    ELEVATION_INCOMPLETE,

    /** La montée pèse trop pour une allure de plat. Aucune allure de montagne n'est inventée. */
    SLOPE_TOO_STEEP,

    /** Géométrie trop lâche ou trop courte pour l'estimation demandée. */
    GEOMETRY_INSUFFICIENT,

    /** Trou, corde trop longue, ou segments qui ne se touchent pas. Aucun raccord n'est ajouté. */
    GAP_OR_DISCONTINUITY,

    /** Une durée existe, mais le relief n'y entre pas (vélo, course sur route, allure de plat). */
    RELIEF_EXCLUDED,

    /** Profil absent, incomplet, ou deux reliefs qui ne se comparent pas. */
    RELIEF_NOT_COMPARABLE,

    /** Le tracé est connu. Les tuiles demandées n'ont pas été lues. */
    OFFLINE_MAP_ABSENT,

    /** L'heure d'étape ne repose pas que sur des durées justifiées. */
    ARRIVAL_NOT_RELIABLE,
}

/** D'où vient le nombre. Absent : [NONE]. Jamais une source inventée. */
enum class GeoSource {
    NONE,
    RECEIVED_GEOMETRY,
    RECEIVED_PROFILE,
    PROVIDER_TOTAL,
    WALK_RULE,
    ENTERED_PACE,
    ENTERED_SPEED,
}
