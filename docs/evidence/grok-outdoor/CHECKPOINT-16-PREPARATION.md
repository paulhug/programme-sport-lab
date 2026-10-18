# CHECKPOINT 16 — préparation de sortie

18 octobre 2026. Branche `grok/preparation-sortie`. Dépôt `paulhug/programme-sport-lab`.

Parent : `381f4a59e342632b384e4ce37445b735ade4ab74` (docs G55). Code : `f742a22b65fc0b6b2eb99274f44d8014927d91b3`. Ce SHA n'hérite d'aucun verdict et ne remplace pas G55. Ce n'est pas un cycle G56.

## Mission

Fermer un parcours de préparation sur les briques déjà là : chercher un lieu sans en inventer, peser des géométries déjà reçues sans choisir à la place de la personne, dire si la carte est réellement lisible, exporter et relire sans transformer un fichier en activité. Corriger deux mensonges : une recherche sans aucune source qui parlait encore de la France en ligne, et un segment multisport vide qui cachait l'écart entre deux traces reçues.

## Produit

- `WorldPlaceSearch` : `NO_SOURCE` et `PLACE_NO_SOURCE` quand il n'y a ni index de noms, ni pack d'adresses, ni réponse en ligne. Un pack d'adresses seul est une source locale. `PLACE_NO_OFFLINE_INDEX` seulement si une réponse en ligne a été obtenue.
- `OutdoorUse.weigh` pose `RouteNetworkRank` et `RouteComparison` côte à côte. `recommended` reste null. `substitutes` reste faux. La phrase de sécurité est toujours là. Pas de méthode de façade : `CONTRACT_VERSION` reste 9.
- `Multisport.analyse` signale une seule fois le trou au départ d'un segment sans point, jusqu'à la géométrie connue suivante. L'export ne trace pas de ligne droite.
- Le suivi G55, le journal Android, les cartes par sections de la PR #95 et la PR #102 ne sont pas repris.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/place/WorldPlaceSearch.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutdoorUse.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/multisport/Multisport.kt`
- `osm-topology-lab/src/main/kotlin/com/programmesport/messages/OutdoorMessage.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutdoorPrepareTest.kt`
- `docs/grok/PREPARATION-SORTIE.md`
- `docs/grok/MESSAGES-CLAUDE.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`, 18 octobre 2026, sur le SHA de code ci-dessus.

| Classe | Résultat | XML |
| --- | --- | --- |
| `OutdoorPrepareTest` | 3/3, 0 échec | `2026-10-18T16:13:02.941Z` |
| `MessagesContractTest` | 3/3, 0 échec | `2026-10-18T16:13:01.614Z` |
| `MultisportTest` | 9/9, 0 échec | `2026-10-18T16:13:01.847Z` |
| `OsmAddressPackTest` | 5/5, 0 échec | `2026-10-18T16:13:03.372Z` |
| `PlaceChainTest` | 7/7, 0 échec | `2026-10-18T16:13:03.891Z` |
| `WorldPlaceSearchTest` | 6/6, 0 échec | `2026-10-18T16:13:04.377Z` |

`OutdoorPrepareTest` rejoue les corps IGN Guillestre → Ceillac du 12 octobre 2026, le géocodage enregistré, l'archive PMTiles Monaco z14 déjà dans le dépôt, et la boucle BRouter publique d'environ 210 km. L'horloge n'est pas une heure de passage. Le décalage de 0,01° sur le premier sommet est un changement de clé déclaré, pas un déplacement mesuré. La coupure du GPX est une coupure déclarée du fichier exporté. Pas la suite complète. Pas de Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas d'appareil. Pas d'APK.
