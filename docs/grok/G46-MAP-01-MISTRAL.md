# Pour Mistral Audit — G46-MAP-01, préférence de réseau

Dépôt `paulhug/programme-sport-lab`.
Branche `grok/outdoor-finalisation-2027`.
Base de la PR #7 : `grok/outdoor-2027`, non réécrite.
Ce document est une fiche de preuves JVM. Il ne reprend pas le verdict du cycle 5 (`50c70cfc`). Un descendant n'hérite pas du mot de son ancêtre.
Le SHA métier de ce lot est `5bafb27f366c2f9781a5a2c29fde27311bb986c1`. Le commit documentaire qui le nomme n'étend pas un verdict d'audit. Lire `git rev-parse HEAD` avant de qualifier.

## À contrôler

1. Guillestre aller-retour : l'URL course facile reste celle du fichier `.url` enregistré. L'URL trail ne contient plus `chemin_rural` et n'est pas l'ancienne URL. Les deux JSON enregistrés ont la même géométrie (8 434,3 m). Cas `IDENTICAL`. `substitutes` est faux.
2. Ceillac aller simple public : sentier 2 103,8 m + chemin 1 530,4 m, voirie 2 817,8 m, route empierrée 954,5 m. `trailShare` ≈ 0,491, plus 0,620. La note de majorité de chemins est présente. Une seule géométrie : cas `ONLY_ONE`.
3. Une route empierrée substituée à « Sentier » dans la boucle publique donne `trailShare` 0.
4. Marche et trail demandent `prefer` nature `sentier` et `chemin`, sans `banned`. La course `ROAD` bannit sentier, chemin et escalier. La course `EASY` / `HILLS` n'ajoute pas `constraints`. Le vélo n'envoie pas de contrainte IGN.
5. Variantes synthétiques aux mêmes extrémités : 2 400 m de sentier contre 2 000 m de route → sentier en premier ; 4 000 m → `DETOUR_TOO_LONG` et la route reste devant. Accès restreint ou nature inconnue : pas de promotion. Mode route : voirie devant, sans la déclarer sûre.
6. Extrait OSM Ceillac : après exclusion des voies résidentielles collées au tracé, `FootCorridor` répond `NO_OTHER_LINK`. Un chemin proche sans nœud partagé n'est pas un raccord. `foot=private` est restreint. `path` sans `foot` est non prouvé.

## Preuve exécutée

JDK 17.0.20.1. 12 octobre 2026, vers 18:19 UTC. Gradle 9.6.0, `--offline`.

| Test | Résultat |
| --- | --- |
| `RouteNetworkRankTest` | 7/7 |
| `RouteMathTest` | 10/10 |
| `RouteTerrainUnknownRecipeTest` | 1/1 |
| `TravelModeTest` | 9/9 |
| `FootCorridorTest` | 3/3 |
| `MultisportPlannerTest` | 5/5 |
| `MultisportPropertyTest` | 5/5 |

40 tests, 0 échec. Sorties utiles : `CEILLAC aller simple : part à pied 0.491 (avant, avec route empierrée 0.620), voirie 2817.8 m` ; `GUILLESTRE identiques 8434.3 m, voirie 2932.2 m, sentier ou chemin 5235.8 m, empierrée 266.2 m` ; `CEILLAC corridor NO_OTHER_LINK`.

```text
gradle :engine-core:test --tests com.programmesport.RouteNetworkRankTest --tests com.programmesport.RouteMathTest --tests com.programmesport.RouteTerrainUnknownRecipeTest --tests com.programmesport.TravelModeTest :osm-topology-lab:test --tests com.programmesport.topology.FootCorridorTest --tests com.programmesport.multisport.MultisportPlannerTest --tests com.programmesport.multisport.MultisportPropertyTest --offline
```

## Non exécuté

Suite JVM complète, Robolectric, tests instrumentés, émulateur, Galaxy. Aucun appel IGN, BRouter ou OSM pendant cette passe. La nouvelle URL trail n'a pas de corps enregistré : le planificateur la laisse `UNREACHABLE` et ne conserve pas l'ancienne géométrie.

## Limites

Pas de substitution automatique. Pas d'avis de sécurité. Pas de preuve qu'un sentier parallèle existe à Guillestre ou dans le village de Ceillac. L'optimisation reste le plus court. `prefer` peut être ignoré par le service. Le classeur Work `RouteService.sorted` n'est pas ce lot.
