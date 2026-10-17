# CHECKPOINT 6 — G47, itinéraire modifiable, suivi, cycle d'enregistrement

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Dépôt `paulhug/programme-sport-lab`.

Code : `6b4558fb3452009b042eed250b8682d6d39f1955`. Les tests ci-dessous ont été exécutés sur cet arbre, avant le commit qui ne fait que nommer ce SHA. Ce SHA n'hérite d'aucun verdict.

## Mission

Relier les composants déjà livrés pour modifier un itinéraire, suivre une sortie réelle et fermer un enregistrement. Ne pas les reconstruire. Ne pas inventer de géométrie, de position ou de progression.

## Produit

- `ItineraryHold` tient la demande. Les éditions passent par `RouteWaypointEdits`. `RouteItinerary.points` dit seulement si la demande est calculable : ce n'est pas un trait. `offer` exige le `revision` capturé au lancement **et** l'empreinte `RouteFreshness`. `cancel` et `undo` invalident le jeton même si l'empreinte redevient identique. `current()` est null dès que l'ancien trait ne correspond plus. Une géométrie importée n'est pas remplacée.
- `OutingCycle` confirme le départ, puis seulement démarre `ActivityRecorder`. `followUp` sépare les mètres enregistrés de la progression `TrackAlignment`. `reachedEnd` est faux si l'extrémité n'est atteinte que par un raccourci ou un trou. `PlanAlignment` répète la géométrie reçue et ne relie pas deux tronçons distants de plus d'un mètre.
- `CourseFollow` ne termine plus le tour suivant sur le point commun, et un aller-retour rebrousse le chemin fourni. Ce n'est pas le suivi d'une sortie réelle : Cursor lit `followUp`.
- `GpxExchange.intake` rend `FileOnly`. `realizedActivity` est faux. Ce n'est pas une `RecordingSummary`.
- `ActivityRecorder.restore` ne compte plus la corde après un `GAP` ou un `PAUSED`. `loadRecording` ne restaure toujours pas durée écoulée, allure ni dénivelé.

L-GK-18 n'est pas modifié. `importance=6` n'est pas modifié. Aucune recherche Guillestre–Mont-Dauphin.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/ItineraryHold.kt`
- `engine-core/src/test/kotlin/com/programmesport/ItineraryHoldTest.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutingCycle.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/PlanAlignment.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/CourseFollow.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/ActivityRecorder.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/GpxExchange.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutingCycleTest.kt`
- `docs/grok/G47-CURSOR.md`
- `docs/grok/outing/CONTRACT.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`. XML du 17 octobre 2026.

| Test | Résultat | XML |
| --- | --- | --- |
| `ItineraryHoldTest` | 4/4, 0 échec | 14:05:56Z |
| `RouteFreshnessTest` | 5/5, 0 échec | 14:05:56Z |
| `OutingCycleTest` | 5/5, 0 échec | 14:06:03Z |
| `OutingTest` | 15/15, 0 échec | 14:06:04Z |

`OutingCycleTest` rejoue des géométries déjà enregistrées, sans nouvel appel réseau :

- Vélo BRouter, 8 400 points observés, 210 354 m, 211 ms, couverture alignée 209 961 m. Altitude absente, allure vélo absente. L'import GPX n'est pas une activité.
- Randonnée run52, jambes 1 et 2 déjà enregistrées, 621 points source, 7 955 m, 9 ms. Deux tronçons restent séparés (écart 3,42 m, seuil 1 m). La droite entre les extrémités est plus courte de plus de 1 km et n'est pas le parcours. Distance enregistrée à moins de 5 % de 7 955 m, dénivelé non inventé.
- Boucle répétée : le second passage au point commun ne finit pas le second tour. Le croisement ne marque pas l'arrivée. Les mètres enregistrés ne sont pas la progression.
- Pause : aucun mètre ajouté. Reprise : la corde n'est pas comptée. Trou de 108 s sur un chemin coudé : `SIGNAL_GAP`, arrivée non déclarée, distance inchangée. Journal rejoué à la même distance.
- Aller-retour : le retour suit les mêmes points, le plan n'est pas rallongé d'un autre couloir.

## Tests non exécutés

La suite JVM des 1 545 tests et les 48 Robolectric de L-GK-18 ne sont pas rejoués : ce lot ne touche ni `RouteDuration`, ni `OutingFigures`, ni le routage, ni la sonde Android. Instrumentation, émulateur et Galaxy non lancés : pas d'image, pas d'appareil. Aucune recherche de graphe.

## Limites

- `SOURCE_INSUFFICIENT` dit ce que l'appelant déclare. Le hold ne va pas chercher un graphe.
- `loadRecording` ne rend pas la durée, l'allure ni le dénivelé. La reprise fidèle est le journal.
- Un trou le long d'une droite, dont la corde égale le trait, n'est pas un `SIGNAL_GAP` : `TrackAlignment` ne le distingue pas d'un déplacement. L'enregistreur, lui, ne compte pas au-delà de 30 s.
- Pas de durée de course en montagne. L-GK-18 inchangé.
- La boucle Guillestre–Mont-Dauphin n'a toujours pas d'autre chemin dans la source déjà lue.
- Ce SHA n'hérite pas de `50c70cfc`, ni de `847f90a`, ni de L-GK-18.

## Prêt à raccorder

`ItineraryHold`, `OutingCycle`, `GpxExchange.intake`, `PlanAlignment.view`. Contrat : `docs/grok/G47-CURSOR.md`.

Pas prêt : écran Claude, GPS Android, permission, fond de carte, calcul réseau (l'offre vient du service déjà branché par Cursor), audit Mistral de ce SHA.

## Dépendances

Cursor raccorde sans fusionner. Claude ne change pas d'écran ici. Mistral n'a pas à requalifier les nombres de L-GK-18 pour ce lot. Aucune fusion, aucune APK, aucune Release.

## Suite

Cursor lit `docs/grok/G47-CURSOR.md` sur le SHA publié. Il ne montre pas l'ancien trait après une édition. Il ne démarre pas l'enregistrement au premier point. Il n'importe pas un GPX comme une sortie faite.
