# CHECKPOINT 7 — G48, préparer une sortie hors connexion

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Dépôt `paulhug/programme-sport-lab`.

Code : `34ef9bac97463df57afb0164596f0a2a3ae6a68e`. Les tests ci-dessous ont été exécutés sur cet arbre, avant le commit qui ne fait que nommer ce SHA. Ce SHA n'hérite d'aucun verdict. Il ne remplace pas G47 `6b4558fb3452009b042eed250b8682d6d39f1955` ni L-GK-18.

## Mission

Savoir, avant de partir, ce qui fonctionnera sans réseau et ce qu'il faut encore récupérer. Ne pas prétendre que le routage, le téléphone ou une emprise suffisent.

## Produit

`OfflinePreparation.assess` est en lecture seule. Il ne télécharge rien, n'efface aucun pack, n'ajoute rien à `OutdoorFacade` (`CONTRACT_VERSION` reste 9) et ne crée pas de second `OfflineMapService`.

| Axe | Résultat | Ce que ce n'est pas |
| --- | --- | --- |
| Tracé sur l'appareil | `trace` ON_DEVICE seulement si la géométrie a au moins deux points et, s'il y a un `ItineraryHold`, si `current()` a la même clé | `archivedPoints` après une édition |
| Carte | `map` VERIFIED seulement si les tuiles du zoom ont été lues et qu'aucune ne manque | un fichier présent, une emprise, un zoom plus fin que l'archive |
| Partiel | `map` PARTIAL, `missingTileCount`, échantillon borné à 32 | une fraction d'emprise |
| Lieux | `places` : index ouvrable, absent, ou illisible | la garantie que chaque étape est dans l'index |
| GPS | `gps.engineWithoutNetwork` vrai ; permission et fournisseur faux | un Galaxy, une permission Android |
| Recalcul | `NEEDS_NETWORK`, import, demande impossible, ou source absente | un routage hors ligne |
| Intégrité | VALID, STALE, MISSING, CORRUPT, MIXED, NONE | un badge unique |
| Après édition | `current()` null → pas de badge ; `reuseBounds` / `unusedBounds` | l'effacement des anciens packs |

`announceMapReady` n'est vrai que si le tracé est celui de la demande, les tuiles demandées sont toutes lues, et l'intégrité est VALID. Un pack périmé peut rester VERIFIED pour les tuiles et garder le badge éteint. `boundsWouldSayCovered` ne l'allume pas.

Les répétitions passent par `storedOnce` : la longueur vérifiée est la géométrie stockée, pas `CoursePlan.distanceM`. Le pas est 50 m, la marge de tuile 300 m, le zoom 14, la marge de couloir 250 m. Ce n'est pas une garantie au pixel.

S'il manque des tuiles, la liste qui compte est `missingTileCount` / `missingTilesSample`. `fetchParts` est vide quand les tuiles sont complètes, ou quand les anciennes emprises couvrent déjà le trait. `unusedBounds` est une liste, pas une suppression. Si `OfflineCorridor.plan` refuse un tronçon (plafond 500 km²), `corridorRefused` est vrai : aucune emprise n'est inventée.

Les attributions OSM viennent du magasin de tuiles. Les attributions GeoNames viennent du magasin de lieux. Une archive ouverte par l'appelant, dont l'archive synthétique d'antiméridien, ne reçoit pas une licence OSM inventée.

## Fichiers

- `osm-topology-lab/src/main/kotlin/com/programmesport/offline/OfflinePreparation.kt`
- `osm-topology-lab/src/test/kotlin/com/programmesport/offline/OfflinePreparationTest.kt`
- `docs/grok/G48-CURSOR.md`
- `docs/grok/outing/CONTRACT.md`
- `HANDOFF.md`

## Tests exécutés

Gradle 9.6.0, JDK 17.0.20.1, `--offline --dependency-verification=strict`.

`OfflinePreparationTest` : 11 tests, 0 échec, 0 ignoré. XML `2026-10-17T14:46:19.946Z`, 0,849 s.

| Cas | Résultat mesuré |
| --- | --- |
| Urbain Monaco, zoom 14, marge 300 m | tuiles lues, badge possible, recalcul encore réseau |
| Même tracé, zoom 15 | tuiles manquantes, badge éteint, emprise seule non retenue |
| Emprise sans archive | `boundsWouldSayCovered` vrai, carte non installée |
| Sortie de Monaco | tuiles présentes et manquantes, PARTIAL |
| Fichier corrompu | UNUSABLE, CORRUPT, fichier conservé |
| Pack daté 2024-01-01, lu le 2026-10-17 | tuiles VERIFIED, intégrité STALE, badge éteint |
| Index absent | INDEX_ABSENT, le badge carte peut rester vrai |
| Index GeoNames FR | INDEX_USABLE, attributions séparées |
| Index daté 2024-01-01 | index ouvrable, badge éteint |
| Étape déplacée | ancien trait plus courant, pack non effacé, nouveau trait non prêt |
| Boucle répétée 4 fois | longueur vérifiée = un tour |
| GPX | `FileOnly`, `realizedActivity` faux, pas recalculable |
| run52, deux tronçons | carte non installée, longueur des tronçons sans la jonction |
| Vélo | 6 555 points, 210 354 m, 5 emprises, 205 tuiles demandées, 205 manquantes, 230 ms, badge éteint |
| Antiméridien synthétique, zoom 8 | tuiles lues, aucune attribution OSM, couloir court coupé en deux côtés |
| Sans réseau | moteur local, permission et fournisseur non vérifiés, source absente et demande impossible distinguées |

Andorre : `~/data/osm/andorra-z14.pmtiles` absent. Non téléchargée. Le trail n'est donc pas annoncé couvert.

## Tests non exécutés

- Suite JVM complète (1 545 tests au 17 octobre sur `c083cf7` seulement). Ce SHA n'en hérite pas.
- Robolectric.
- Android instrumenté.
- Galaxy. Aucune permission réelle, aucun fournisseur de positions.
- Téléchargement de tuiles. Aucun serveur lancé.

## Risques

- Le pas de 50 m et la marge de 300 m ne prouvent pas chaque pixel.
- `ItineraryHold.recalculable()` peut être vrai alors que le recalcul exige encore IGN ou BRouter.
- Une archive passée déjà ouverte n'a pas de date : l'intégrité VALID ne veut pas dire qu'un magasin versionné l'a installée.
- Le couloir de la trace Fiji longue est refusé par le plafond existant de 500 km². Les tuiles, elles, ont été lues. Ce n'est pas un nouveau découpage.

## Prêt ou bloqué

Le contrat d'évaluation est prêt pour l'intégrateur, sur `34ef9bac97463df57afb0164596f0a2a3ae6a68e`. Le rendu, le téléchargement et le téléphone ne le sont pas. G47 et L-GK-18 ne sont pas remplacés.

## Dépendances

- **Cursor** raccorde G47 pour la bêta : `6b4558fb3452009b042eed250b8682d6d39f1955`, `docs/grok/G47-CURSOR.md`. G48 est un contrat séparé : `docs/grok/G48-CURSOR.md`. Il ne dessine pas la carte.
- **Mistral** qualifie encore la durée : `847f90a2db771c81fbc4766bbe2a223704f00577`, fiche L-GK-18. Ce checkpoint ne la renomme pas.
- **Claude** garde l'interface. Ce lot n'ajoute pas d'écran.

## Prochaine action

Cursor intègre d'abord G47. Il peut ensuite lire G48 sans l'afficher comme une carte déjà sur le téléphone, et sans éteindre le travail L-GK-18.
