# Checkpoint 5 — suite maximale sur l'arbre déjà publié

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Arbre exécuté : `c083cf70916658571d40fa4398ad7d60e846bb53`. Le code est celui de `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d`. Aucun fichier de production n'est modifié par ce rejeu. Aucun appel IGN, OSM, BRouter, GeoNames ou SRTM.

## Commandes

Gradle 9.6.0. `--offline`. `--dependency-verification=strict`.

```text
:domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test :osm-topology-lab:test
```

JDK 17.0.20.1. `BUILD SUCCESSFUL in 6m 9s`.

```text
JAVA_HOME=JDK 21.0.12.1 :outdoor-android-probe:testDebugUnitTest
JAVA_HOME=JDK 21.0.12.1 :outdoor-android-probe:compileDebugAndroidTestKotlin
```

Robolectric : `BUILD SUCCESSFUL in 54s`. Compilation instrumentée : `BUILD SUCCESSFUL in 6s`.

## Comptes

| Module | Classes | Tests | Échecs | Erreurs | Ignorés | Dernier XML UTC |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| domain-model | 9 | 96 | 0 | 0 | 0 | 13:03:39 |
| engine-core | 124 | 1 093 | 0 | 0 | 0 | 13:03:36 |
| content | 2 | 3 | 0 | 0 | 0 | 13:03:42 |
| map-v2 | 6 | 36 | 0 | 0 | 0 | 13:03:41 |
| route-safety-v2 | 1 | 8 | 0 | 0 | 0 | 13:03:44 |
| route-export-v2 | 1 | 15 | 0 | 0 | 0 | 13:03:47 |
| osm-topology-lab | 63 | 294 | 0 | 0 | 3 | 13:09:22 |
| Total JVM | 206 | 1 545 | 0 | 0 | 3 |  |
| outdoor-android-probe, Robolectric | 12 | 48 | 0 | 0 | 0 | 13:10:56 |

Les trois ignorés sont des `assume`, pas des échecs :

- `GeoNamesBench.mesures` et `GeoNamesRelevanceBench.pertinence` : `~/data/geonames` absent. Pas de téléchargement.
- `MapStyleTest` : `~/data/osm/andorra-z14.pmtiles` absent. Les trois autres cas de cette classe passent. L'audit avait 4/4 sur `50c70cfc` avec l'archive. Ce rejeu ne reprend pas ce 4/4.

## Cas du lot durée, rejoués dans la suite

| Test | XML UTC | Résultat |
| --- | --- | --- |
| `RouteDurationTest` | 13:03:34 | 9/9 |
| `OutingFiguresTest` | 13:03:27 | 5/5 |
| `PlanFiguresTest` | 13:06:27 | 3/3 |
| `RecordedOtherDataTest` | 13:03:51 | 4/4 |
| `IgnFootPreferenceTest` | 13:09:19 | 3/3 |
| `TrackAlignmentTest` | 13:09:21 | 12/12 |
| `PositionFidelityTest` | 13:03:41 | 8/8 |
| `LiveGuidanceTest` | 13:06:17 | 14/14 |

Le détail métier reste `docs/evidence/grok-outdoor/CHECKPOINT-4-DUREE.md` et `docs/grok/G46-MAP-01-CLOTURE.md`. Cette suite ne change aucun chiffre de ces documents.

## Non exécuté

- Instrumentation. `adb devices` vide. `/dev/kvm` présent. Pas de binaire `emulator`, pas d'image système. Aucune image téléchargée. La compilation des sources instrumentées a réussi. Ce n'est pas une exécution.
- Galaxy.
- Bancs GeoNames complets et tuiles Andorre.

Robolectric n'est pas un téléphone. Une suite verte n'est pas une navigation, ni un sentier de la boucle Guillestre, ni une heure d'arrivée.

## Statut

Le lot durée est prêt à être qualifié. Il n'est pas audité. Outdoor n'est pas terminé. G46 Guillestre → Mont-Dauphin reste sans autre chemin dans la source. La fiche de contrôle est L-GK-18 : https://github.com/paulhug/programme-sport/pull/85. Le SHA de la suite est `4bbe37ee058ebb18790ca154e121b911fc04ab8d`.
