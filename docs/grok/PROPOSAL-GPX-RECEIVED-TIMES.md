# Proposition candidate — heures GPX effectivement reçues (décision Work / Claude)

Mandat §3.C : « préserver […] temps effectivement reçus » ; « un itinéraire prévu n'est pas une activité réalisée et ne doit pas recevoir une fausse heure de passage ». Constat : `GpxImport` ignore `<time>` et `GeoPoint` n'a pas de champ temps.

## Ce que le labo fournit (sans migration)
`osm-topology-lab/.../track/GpxReceivedTimes.kt` : lecture des `<time>` alignée point par point sur l'import, rattachée à l'empreinte de géométrie (`OfflineCoverage.geometryKey`). Drapeaux : `NONE_RECEIVED`, `PARTIAL`, `NO_TIMEZONE` (jamais supposé UTC), `UNPARSABLE`, `NON_MONOTONIC`, `FUTURE`, `MISALIGNED` (aucune heure rattachée). `forRoute` refuse toute géométrie modifiée. Tests : `GpxReceivedTimesTest` (5).

## Options de migration (Work tranche)
- **A. Table annexe** `RunningRoute.receivedTimes: List<List<Long?>>?` + `receivedTimesGeometryKey: String?`, `@Serializable` avec valeurs par défaut nulles : rétro-compatible, aucun objet existant modifié. Recommandée par le labo (les heures ne se propagent pas par erreur dans `copy` de points).
- **B. Champ** `GeoPoint.time: Long?` : plus simple, mais chaque transformation de points (rééchantillonnage, édition) le transporte silencieusement → risque de fausse heure ; à éviter sans audit de tous les `copy`.

## Règles d'export proposées (route-export-v2, Claude/Work)
1. Heures de point exportées seulement si reçues ET empreinte de géométrie identique.
2. Jamais pour un tracé calculé ou modifié ; jamais d'interpolation.
3. Heures sans fuseau : non exportées (on ne sait pas les convertir).
Contre-épreuves à reprendre côté Work : export d'un tracé prévu sans `<time>` de point (déjà couvert par `RouteExportTest`), géométrie éditée → heures retirées, désalignement → aucune heure.
