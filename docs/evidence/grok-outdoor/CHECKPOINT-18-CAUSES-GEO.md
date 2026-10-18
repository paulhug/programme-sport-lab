# CHECKPOINT 18 — causes géographiques typées

18 octobre 2026. Branche `grok/causes-geo`. Dépôt `paulhug/programme-sport-lab`.

Parent : `40a80c39f6ce48f9a46b7b3372a29f3039979408` (docs des longs GPX, PR #25). Code : `5614f14da8a123452cde361c2fc17d72542ccf9b`. Ce SHA n'hérite d'aucun verdict. Ce n'est pas un cycle G56. `CONTRACT_VERSION` reste 9.

## Mission

Exposer des causes typées pour les décisions géographiques déjà prises, afin que l'Experience n'analyse plus une phrase. CV-MOTEURS-1, partie Grok. Les demandes Mistral du même paragraphe ne sont pas traitées.

## Produit

- `GeoCause` et `GeoFidelity`. `OutdoorFacade.geoRoute` appelle la même lecture. L'objet reçu n'est pas modifié.
- Une inconnue est `amount == null`. `deadlineAllowed` n'est vrai que pour une durée justifiée. `guaranteedSafe` est toujours faux.
- `stages` ne reprend pas une heure de roadbook si le temps n'est pas justifié. Le roadbook peut encore la calculer : ce n'est pas l'heure à afficher.
- `RouteDuration` ne décrit plus une allure ou une vitesse absente avec la phrase de succès.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/GeoCause.kt`
- `engine-core/src/main/kotlin/com/programmesport/RouteDuration.kt`
- `engine-core/src/main/kotlin/com/programmesport/OutingFigures.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/GeoFidelity.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/Roadbook.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outdoor/OutdoorFacade.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/GeoFidelityChainTest.kt`
- `docs/grok/CAUSES-GEO.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026, sur l'arbre du SHA de code ci-dessus.

| Classe | Résultat | XML |
| --- | --- | --- |
| `RouteDurationTest` | 10/10, 0 échec | `2026-10-18T20:40:59.686Z` |
| `OutingFiguresTest` | 5/5, 0 échec | `2026-10-18T20:40:59.576Z` |
| `GeoFidelityChainTest` | 3/3, 0 échec | `2026-10-18T20:42:50.586Z` |
| `MessagesContractTest` | 3/3, 0 échec | `2026-10-18T20:42:50.388Z` |
| `OutdoorFacadeContractTest` | 7/7, 0 échec | `2026-10-18T20:42:35.033Z` |
| `OutdoorPrepareTest` | 3/3, 0 échec | `2026-10-18T20:42:38.055Z` |
| `RoadbookTest` | 4/4, 0 échec | `2026-10-18T20:42:19.145Z` |
| `OutdoorUseTest` | 7/7, 0 échec | `2026-10-18T20:42:18.799Z` |
| `PlanFiguresTest` | 3/3, 0 échec | `2026-10-18T20:42:19.138Z` |

`GeoFidelityChainTest` rejoue les corps IGN Guillestre → Ceillac du 12 octobre 2026 et la boucle BRouter publique. L'archive Monaco z14 déjà dans le dépôt ne couvre pas Guillestre. Les autres tracés sont synthétiques. L'horloge n'est pas une heure de passage. Pas la suite complète. Pas de Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas d'appareil. Pas d'APK.
