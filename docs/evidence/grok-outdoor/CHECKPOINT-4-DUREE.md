# Checkpoint 4 — durée et clôture partielle de G46

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`.

## Mission

Clore G46 sans inventer de sentier là où le graphe n'en a pas. Empêcher qu'une allure de plat devienne la durée d'une sortie de montagne. Distinguer mesure, estimation justifiée, estimation incertaine et valeur non calculable.

## Produit

- `RouteDuration` : 81 km, 4 588 m de D+, course facile, 6 min/km → plus de durée (avant : 29 160 s). La course sur route garde 29 160 s, classée incertaine. Une petite côte de 30 m sur 10 km garde 3 600 s. Une marche dont deux altitudes sont à plus de 2 km n'a plus de durée.
- `OutingFigures` : classe distance, dénivelé et durée déjà produits. Ne crée rien.
- `PlanFigures` : un D+ partiel de `CoursePlan` reste le nombre connu, classe `UNCERTAIN`.
- `RouteSegments.join` ne dit plus que les durées ont été additionnées quand l'une manque.
- Le réseau IGN n'est pas modifié. `importance` 6 n'est pas requalifié en sentier.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/RouteDuration.kt`
- `engine-core/src/main/kotlin/com/programmesport/OutingFigures.kt`
- `engine-core/src/main/kotlin/com/programmesport/RouteSegments.kt`
- `engine-core/src/test/kotlin/com/programmesport/RouteDurationTest.kt`
- `engine-core/src/test/kotlin/com/programmesport/OutingFiguresTest.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/PlanFigures.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/PlanFiguresTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/multisport/CrossEngineChainTest.kt` (sélecteur de fixture, complément)
- `docs/grok/G46-MAP-01-CLOTURE.md`
- `docs/grok/OUTING-FIGURES-CURSOR.md`

## Tests exécutés

JDK 17.0.20.1, Gradle 9.6.0, `--offline`, 17 octobre 2026.

| Test | Heure UTC | Résultat |
| --- | --- | --- |
| `RouteDurationTest` | 12:27:05 | 9/9 |
| `OutingFiguresTest` | 12:27:05 | 5/5 |
| `RouteMathTest` | 12:27:05 | 10/10 |
| `TravelModeTest` | 12:27:50 | 9/9, vélo long inchangé |
| `OutdoorCorpusTest` | 12:27:33 | 4/4, Ceillac → lac Sainte-Anne toujours chronométré par la règle de marche |
| `OutingTest` | 12:27:35 | 15/15 |
| `PlanFiguresTest` | 12:27:35 | 3/3 |
| `IgnFootPreferenceTest` | 12:27:35 | 3/3, rejeu des fixtures, aucun appel réseau |

## Tests non exécutés

- Suite Gradle complète.
- Android, MapLibre, Galaxy.
- Nouvel appel IGN, BRouter ou OSM. La limite Guillestre est déjà démontrée.

## Reste

G46 n'est pas clos pour la boucle Guillestre → Mont-Dauphin : pas d'autre chemin dans la source. Importance 6 n'ouvre pas un passage. La règle de marche n'est pas une heure d'arrivée. Aucune durée de course en montagne n'est proposée à la place : il n'y a pas de modèle justifié.

Prêt à qualifier : le refus de l'allure de plat sur la montée de 4 588 m, et le classement `OutingFigures`. Pas prêt à afficher tant que Cursor n'a pas lu `docs/grok/OUTING-FIGURES-CURSOR.md`.

Dépendance : Cursor ne modifie pas cette branche. Claude garde les écrans.

## SHA

- Code : `847f90a2db771c81fbc4766bbe2a223704f00577`
- Réseau, non repris : `15d8b15ecab08b74e5a512d438eb3be7996a05d4`
- PR : https://github.com/paulhug/programme-sport-lab/pull/7

Prochaine action : Mistral qualifie `847f90a`. Ne pas relancer la boucle Guillestre.

## Complément, même jour, 12:46 UTC

Rejeu des fixtures déjà versionnées. Aucun fichier ajouté, aucun appel réseau.

`CrossEngineChainTest` échouait : deux réponses IGN sans contrainte (Guillestre → Mont-Dauphin et Guillestre → Ceillac) et le test en exigeait une seule. Il lit maintenant l'URL réellement demandée par le rejeu. Les corps restent ceux du 11 et du 12 octobre 2026.

| Test | Heure UTC | Résultat |
| --- | --- | --- |
| `CrossEngineChainTest` | 12:46:13 | 2/2 |
| `GradeSectionsTest` | 12:45:51 | 9/9 |
| `GradeSectionsRealTerrainTest` | 12:45:51 | 3/3 |
| `RouteProfileOutAndBackTest` | 12:45:52 | 1/1 |
| `MapEngineTest` | 12:45:52 | 11/11 |
| `ElevationQualityTest` | 12:44:13 | 4/4 |
| `WorldFixturesTest` | 12:44:13 | 10/10 |
| `OutdoorPipelineTest` | 12:44:09 | 4/4 |
| `PlanningScenariosTest` | 12:44:09 | 5/5 |
| `MultisportTest` | 12:44:09 | 8/8 |
| `MultisportPlannerTest` | 12:44:09 | 5/5 |
| `FootCorridorTest` | 12:44:13 | 3/3 |
| `EndToEndQualifTest` | 12:44:11 | 2/2 |
| `GpxFormatAdaptTest` | 12:41:45 | 4/4 |
| `GpxImportTest` | 12:41:41 | 9/9 |
| `GpxExportTest` | 12:41:41 | 2/2 |
| `RouteTerrainTest` | 12:41:41 | 4/4 |
| `RouteNetworkRankTest` | 12:41:41 | 7/7 |

Le code de durée reste `847f90a2db771c81fbc4766bbe2a223704f00577`. Ce complément ne change que le choix de la réponse déjà enregistrée.

## Complément, autres données déjà enregistrées

17 octobre 2026, 12:58 UTC. Aucun point inventé, aucun appel réseau. La logique de durée n'est pas modifiée.

Test : `osm-topology-lab/src/test/kotlin/com/programmesport/corpus/RecordedOtherDataTest.kt`. SHA `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d`.

| Jeu déjà au dépôt | Distance | Dénivelé | Durée |
| --- | --- | --- | --- |
| Paris, `ign-public-loop.json`, course facile | 2 590 m, `MEASURED` | absent, `NOT_CALCULABLE` | 932 s, `UNCERTAIN`. Le champ IGN 2 330,6 s n'est pas repris |
| Paris, marche | 2 590 m, `MEASURED` | absent, `NOT_CALCULABLE` | `NOT_CALCULABLE` |
| BRouter 210 354 m, 20 km/h | `MEASURED` | 1 351 m, `UNCERTAIN` (altitudes espacées, pas le « filtered ascend » 944) | 37 864 s, `UNCERTAIN`. Le `total-time` BRouter 39 377 s n'est pas repris |
| run52 tronçons 0, 3, 4, sans RGE ALTI | `MEASURED` | `NOT_CALCULABLE`, pas de 0 | marche et trail `NOT_CALCULABLE`. Course facile : 4 521 s, 6 824 s, 4 436 s, `UNCERTAIN`, pas les horloges IGN |
| SRTM Takao, Table Mountain, Yosemite, Tongariro, Hong Kong, Katmandou | `MEASURED` | `JUSTIFIED_ESTIMATE` (hystérésis 3 m) | marche `JUSTIFIED_ESTIMATE`. Trail sans durée dès que le D+ est positif. Course facile sans durée, sauf Hong Kong (6 m, 261 s, `UNCERTAIN`) |
| SRTM Tromsø, 25 altitudes nulles | 262 m, `MEASURED` | `NOT_CALCULABLE` | `NOT_CALCULABLE`. Les nulles restent nulles |

Exécuté : JDK 17.0.20.1, Gradle 9.6.0 `--offline`, `RecordedOtherDataTest` 4/4, horodatage XML `2026-10-17T12:58:42.563Z`, 0 échec.

Non exécuté : suite Gradle complète, Android, Galaxy, nouvel appel IGN, OSM, BRouter ou SRTM.

Reste : sans altitude, la course facile garde un repère de plat, classé incertain. Ce n'est pas une durée de montagne. G46 Guillestre → Mont-Dauphin n'est pas rouvert. `1921ccb` n'hérite pas de la qualification de `847f90a`.

## Suite du descendant

17 octobre 2026, arbre `c083cf7`, code inchangé. Suite JVM 1 545 tests, 0 échec, 3 ignorés. Robolectric 48/48. Détail : `docs/evidence/grok-outdoor/CHECKPOINT-5-SUITE.md`.


