# Checkpoint 3 — préférence IGN `importance` 6

Date : 12 octobre 2026, publié le 14 octobre 2026. Branche : `grok/outdoor-finalisation-2027`.

## Mission

Faire apparaître, quand le graphe le permet, des chemins et sentiers dans les itinéraires de marche et de trail vers Guillestre, Ceillac et le Queyras. Sans second moteur, sans interdire les routes, sans inventer de géométrie, sans APK ni fusion vers `main`.

## Produit

`RouteMath.footConstraints` n'envoie plus `prefer nature=sentier`. GetCapabilities `bdtopo-pgr` (lu le 12/10/2026) n'autorise `banned` que sur `nature`. Cette demande répond HTTP 400 et ne produit aucun tracé.

La marche hors mode route et le trail envoient une contrainte acceptée : `prefer` sur `importance` = 6 (nombre). La BD TOPO réserve 6 aux tronçons non carrossables. Ce n'est pas « sentier » seul, ni une garantie d'ouverture, ni un avis de sécurité. Le vélo BRouter n'est pas modifié. `RouteNetworkRank.substitutes` reste faux.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/RouteMath.kt`
- `engine-core/src/test/kotlin/com/programmesport/RouteNetworkRankTest.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/multisport/MultisportPlanner.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/topology/FootCorridorTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/topology/IgnFootPreferenceTest.kt`
- `osm-topology-lab/src/test/resources/routing/ign-ceillac-oneway-importance6-2026-10-12.json` et `.url`
- `osm-topology-lab/src/test/resources/routing/ign-guillestre-ceillac-shortest-2026-10-12.json` et `.url`
- `osm-topology-lab/src/test/resources/routing/ign-guillestre-ceillac-importance6-2026-10-12.json` et `.url`
- `osm-topology-lab/src/test/resources/routing/ign-guillestre-montdauphin-importance6-2026-10-12.url` (corps identique à l'aller-retour déjà versionné, non recopié)
- `docs/grok/G46-MAP-01-SUITE.md`, `docs/grok/ROUTE-NETWORK-CURSOR.md`, `HANDOFF.md`

Licence des corps IGN : Licence Ouverte 2.0, Géoplateforme, `bdtopo-pgr`.

## Tests exécutés

Commande, le 12 octobre 2026, JDK 17.0.20.1, Gradle `--offline` :

```
:engine-core:test --tests com.programmesport.RouteNetworkRankTest --tests com.programmesport.RouteMathTest
:osm-topology-lab:test --tests com.programmesport.topology.IgnFootPreferenceTest --tests com.programmesport.topology.FootCorridorTest
```

`FootCorridorTest` a d'abord échoué sur une assertion de chaîne trop stricte, puis a été relancé seul après correction de l'assertion. Résultat retenu : le second passage.

| Test | Heure UTC | Résultat |
| --- | --- | --- |
| `RouteMathTest` | 21:05 | 10/10 |
| `RouteNetworkRankTest` | 21:05 | 7/7 |
| `IgnFootPreferenceTest` | 21:05 | 3/3 |
| `FootCorridorTest` | 21:06 | 3/3 |

Mesures des réponses enregistrées, rejouées hors ligne :

| Corridor | Plus court | `importance` 6 |
| --- | --- | --- |
| Ceillac, aller public | 7 406,4 m, voirie 2 817,8 m, sentier+chemin 3 634,2 m | 7 607,5 m, voirie 1 146,6 m, sentier+chemin 5 589,3 m |
| Guillestre → Ceillac | 12 558,1 m, voirie 11 656,3 m, sentier+chemin 467,0 m | 12 976,8 m, voirie 2 844,3 m, sentier+chemin 8 863,5 m |
| Guillestre → Mont-Dauphin → Guillestre | 8 434,3 m | identique, condensé de coordonnées `7997c3d4efc6` |

## Tests non exécutés

- Suite Gradle complète : hors du périmètre de ce lot.
- Android, MapLibre, Galaxy : pas de téléphone, pas d'APK.
- BRouter en direct : l'URL vélo ne change pas ; aucun nouvel appel.
- Le corps de 24 714,4 m obtenu en interdisant `route_a_1_chaussee` sur Ceillac a été observé le 12/10/2026 (HTTP 200) puis écarté. Il n'est pas rejoué par un test. La boucle Guillestre avec la même interdiction a répondu HTTP 404 « No path found », sans corps conservé.

## Reste

G46 n'est pas clos. Là où BD TOPO n'a pas d'autre continuité, la route reste. C'est le cas de la boucle Guillestre → Mont-Dauphin. Importance 6 inclut aussi escaliers et pistes cyclables. L'extrait OSM du village de Ceillac (ODbL, ~400 × 450 m) ne prouve pas un sentier parallèle.

Prêt à qualifier : le changement d'URL et les trois comparaisons ci-dessus. Pas prêt à intégrer dans l'application tant que Mistral n'a pas nommé le SHA. Bloqué pour un sentier parallèle sur la boucle Guillestre : la source n'en a pas.

Dépendance : Cursor ne modifie pas cette branche. Il envoie l'URL actuelle de `RouteMath.routeUrl` et ne réécrit pas `prefer nature`. Contrat : `docs/grok/ROUTE-NETWORK-CURSOR.md` et `docs/grok/G46-MAP-01-SUITE.md`.

## SHA

- Code : `15d8b15ecab08b74e5a512d438eb3be7996a05d4`
- Nommé par : `73820a5cdb052669fedb4fa4831c632126c580b1`
- Fiche : L-GK-17, https://github.com/paulhug/programme-sport/pull/40
- PR de code : https://github.com/paulhug/programme-sport-lab/pull/7

Prochaine action : Mistral Audit qualifie `15d8b15`. Ne pas déclarer G46 clos.
