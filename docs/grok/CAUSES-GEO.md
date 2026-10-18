# Raccord — causes géographiques typées

18 octobre 2026. Branche `grok/causes-geo`. Code `5614f14da8a123452cde361c2fc17d72542ccf9b`. Parent `40a80c39f6ce48f9a46b7b3372a29f3039979408` (docs des longs GPX, PR #25). Cette branche ne reprend pas G50–G55, ni la préparation, ni la chaîne GPX longue. Elle ne modifie pas les dépôts ni les branches de Codex, Claude, Work, Mistral ou Grok Bot, y compris `grok/outdoor-android-2027` (PR #102).

Ce n'est pas un cycle G56. `CONTRACT_VERSION` reste 9. Pas de second GPS, pas de second calculateur, pas de second journal, pas d'APK. Aucun corpus sous licence n'a été téléchargé.

Demande Experience : CV-MOTEURS-1, partie Grok, relais CW-ENGINES-002, dans `docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md` de Claude (`programme-sport`, branche `claude/youthful-faraday-jfif52`, non modifiée). Les neuf demandes adressées à Mistral dans le même paragraphe ne sont pas faites ici.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-18-CAUSES-GEO.md`.

## Ce que l'Experience lit

`GeoCause` et `GeoFidelity`. L'énumération est le contrat. `plainFr` est un secours stable, pas une grammaire à analyser. Les phrases historiques (`OutingFigures.textFr`, notes de `RouteDuration`, `limitsFr` du roadbook) restent pour le diagnostic. Ne pas en déduire une cause.

| Question | Champ | Ne pas faire |
| --- | --- | --- |
| Afficher une durée | `duration.canDisplay` | traiter null comme 0 |
| Mesurée, estimée, inconnue | `duration.display` : `MEASURED`, `ESTIMATED`, `UNKNOWN` | lire `textFr` |
| Pourquoi elle manque | `duration.causes` | deviner depuis « discontinu », « plat », « hystérésis » |
| Fiable pour une heure limite | `deadlineAllowed` | dire « partez avant » si c'est faux |
| Relief utilisable | `reliefUsable` | prendre un dénivelé incertain pour un levé |
| Relief dans la durée | `reliefInDuration` | croire qu'une vitesse vélo contient la montée |
| Carte hors ligne réellement là | `offlineMapReady`, qui est `announceMapReady` | conclure depuis la géométrie sur l'appareil |
| Deux segments continus | `segmentsContinuous` ou `GeoFidelity.continuous` | tracer une droite dans le trou |
| Horaire d'étape justifié | `GeoFidelity.stages` : `justified` et `arriveUtcMillis` | afficher `PointRow.arriveUtcMillis` seul |
| Ordre des variantes | `WeightReading` | `guaranteedSafe` est toujours faux ; `recommended` reste null ; l'ordre n'est pas un choix |

Une valeur `UNKNOWN` a `amount == null`. Un zéro n'est admis que s'il est un nombre affiché (`MEASURED` ou `ESTIMATED`), jamais à la place d'une inconnue.

## Causes

| Code | Fait |
| --- | --- |
| `PACE_OR_SPEED_ABSENT` | Course ou vélo sans allure ni vitesse saisie. La marche a déjà la règle de 4 km/h : ce n'est pas cette cause. |
| `ELEVATION_UNKNOWN` | Aucune altitude reçue. |
| `ELEVATION_INCOMPLETE` | Des altitudes manquent. Le nombre, s'il existe, n'est pas le total. |
| `SLOPE_TOO_STEEP` | La montée pèse trop pour une allure de plat. Aucune allure de montagne n'est inventée. |
| `GEOMETRY_INSUFFICIENT` | Corde à pied au-delà de 500 m, ou altitudes espacées de plus de 250 m. |
| `GAP_OR_DISCONTINUITY` | Corde ou écart d'altitudes au-delà de 2 km, ou jonction de tronçons au-delà de 10 m. Aucun raccord n'est ajouté. |
| `RELIEF_EXCLUDED` | La durée existe (vélo, course sur route, allure de plat) et le relief n'y entre pas. |
| `RELIEF_NOT_COMPARABLE` | Dénivelé sans profil, ou deux variantes dont l'une n'a pas de dénivelé. |
| `OFFLINE_MAP_ABSENT` | Tracé sur l'appareil, tuiles demandées non lues. |
| `ARRIVAL_NOT_RELIABLE` | L'heure d'étape ne repose pas que sur des durées justifiées. |

`GeoSource` dit d'où vient le nombre : `WALK_RULE`, `ENTERED_PACE`, `ENTERED_SPEED`, `RECEIVED_GEOMETRY`, `RECEIVED_PROFILE`, `PROVIDER_TOTAL`, ou `NONE`.

## Appeler

`OutdoorFacade.geoRoute(route, request, offline)` ou `GeoFidelity.route`. Même lecture. `CONTRACT_VERSION` reste 9.

- Avec `RouteRequest`, `RouteDuration.apply` est appelé sur une copie. Le tracé reçu n'est pas modifié. La formule n'est pas dupliquée : `RouteDuration.decide` est la même décision, avec les causes.
- Sans `RouteRequest`, la durée déjà portée par le tracé est lue. Elle n'est pas recalculée. Une absence que le moteur n'a pas classée reste `UNKNOWN` et une liste de causes éventuellement vide, jamais zéro.
- `GeoFidelity.stages(sheet)` après `OutdoorUse.roadbookSheet`. Le roadbook peut encore enchaîner une heure sur un temps vélo incertain : ce champ brut n'est pas une arrivée. La lecture met `arriveUtcMillis` à null tant que `justified` est faux.
- `GeoFidelity.weighing(OutdoorUse.weigh(...))`. Le plus court et « importance 6 » ne deviennent pas sûrs.
- `GeoFidelity.continuous(avant, après)` reprend le seuil déjà utilisé (10 m). Il ne crée pas de géométrie.

Ne pas ouvrir `OutdoorFollow` dans le démarrage de l'enregistrement. Ne pas écrire ces lectures dans `OutingStore`. L'export d'une sortie faite reste `RecordedGpx.write`.

## Défaut corrigé

Sans allure de course, ou sans vitesse vélo, `RouteDuration` posait quand même la phrase de succès (« Repère d'allure », « Repère de vitesse ») sur une durée nulle. La durée reste nulle. La note dit maintenant qu'il n'y a pas de référence. Les phrases déjà couvertes (relief inconnu, discontinuité, montée trop forte, règle de marche) ne changent pas.

## Ce que ce lot ne fait pas

- Les demandes Mistral de CV-MOTEURS-1 (séance, HYROX, randonnée au Coach, budget, continuité déclarée).
- Un nouveau modèle de durée, de pente ou de carte.
- Réécrire l'horloge du roadbook. La lecture typée suffit pour ne pas l'afficher comme justifiée.
- La PR #102, le GPS, le journal chiffré, les cartes par sections de la PR #95.
