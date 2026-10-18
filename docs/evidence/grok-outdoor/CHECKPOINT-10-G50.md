# CHECKPOINT 10 — G50, pertinence sentier / chemin / route

18 octobre 2026. Branche `grok/g50-pertinence-sentier`. Dépôt `paulhug/programme-sport-lab`.

Code : `5d360ca2c9c079a686b6e94d1820d0addd697f50`. Parent : `50a70b138c669512699ecaf0592ea51582c1270b`. `grok/g49-chaine-portable` et `grok/outdoor-finalisation-2027` ne sont pas déplacés. Ce SHA n'hérite d'aucun verdict et ne remplace pas G47 `6b4558fb3452009b042eed250b8682d6d39f1955`, G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e` ni G49 `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba`.

## Mission

Dire, à partir des attributs déjà reçus, si un tracé de marche ou de trail est mené par un sentier, un chemin, une route carrossable, une autre nature, ou si la nature reste inconnue. Ne pas présenter une route automobile comme un sentier de montagne. Ne pas créer de géométrie.

## Produit

- `RouteNetworkRank.ground` sépare sentier, chemin, voie piétonne non distinguée (`path`, `footway`, `pedestrian`), route carrossable, route empierrée, escalier, autre, inconnu.
- `RouteNetworkRank.read` et `OutdoorUse.ground` posent `relevance` et `sentierLeads`.
- `RouteNetworkRank.rank` et `OutdoorUse.network` mettent devant la variante dont le sentier démontré gagne au moins 10 %, dans le plafond de détour déjà publié. Si la nature la plus longue n'est pas le sentier, le cas est `CHEMIN_NOT_SENTIER` ou `NOT_A_MOUNTAIN_TRAIL`.
- `trailShare` et l'URL `importance` 6 ne changent pas. `substitutes` reste faux.
- Durée et dénivelé restent `RouteDuration` et `OutdoorUse.plan`.

## Fichiers

- `engine-core/src/main/kotlin/com/programmesport/RouteNetworkRank.kt`
- `engine-core/src/test/kotlin/com/programmesport/RouteNetworkRankTest.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutdoorUseTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/topology/IgnFootPreferenceTest.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/topology/FootCorridorTest.kt`
- `docs/grok/G50-WORK.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict --no-daemon`, 18 octobre 2026. Les dépendances avaient été résolues plus tôt le même jour avec la même vérification stricte ; ce rejeu n'a rien téléchargé.

| Classe | Résultat | XML |
| --- | --- | --- |
| `RouteNetworkRankTest` | 10/10, 0 échec | `2026-10-18T09:51:04.370Z` |
| `RouteDurationTest` | 9/9, 0 échec | `2026-10-18T09:51:04.310Z` |
| `RouteTerrainTest` | 4/4, 0 échec | `2026-10-18T09:51:04.529Z` |
| `OutdoorUseTest` | 7/7, 0 échec | `2026-10-18T09:51:05.475Z` |
| `FootCorridorTest` | 3/3, 0 échec | `2026-10-18T09:51:06.016Z` |
| `IgnFootPreferenceTest` | 3/3, 0 échec | `2026-10-18T09:51:06.088Z` |

Les réponses Guillestre–Ceillac, Ceillac aller simple et Guillestre–Mont-Dauphin sont les fichiers déjà versionnés. Les trois cas « synthetic » de `RouteNetworkRankTest` annoncent des mètres posés, pas une mesure. Le run52 sans nature reste `NATURE_UNKNOWN` à 7 956 m. La fiche 81 km / 4 588 m en course facile reste sans durée. Le vélo long reste hors de la question sentier.

## Tests non exécutés

Suite complète du labo, Robolectric, instrumentation, émulateur, Galaxy, MapLibre, nouvel appel IGN ou BRouter. Aucune de ces absences n'est une validation.

## Risques

`sentierLeads` vrai ne veut pas dire sentier continu : Guillestre → Ceillac en importance 6 garde 2 844,3 m de voirie. La boucle Guillestre–Mont-Dauphin n'a toujours pas d'autre géométrie. Un `path` OSM n'est pas un sentier IGN.

## Prêt pour Work

Oui pour le raccord `docs/grok/G50-WORK.md`, sur cette branche seulement. Bloqué pour toute APK et pour la Preview 0.48.

## Suite

Work lit `sentierLeads` avant d'écrire « sentier ». Claude choisit les mots à l'écran. Ne pas fusionner cette branche dans la Preview 0.48.
