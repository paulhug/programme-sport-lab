# Raccord Cursor — préparer une sortie hors connexion

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Code `34ef9bac97463df57afb0164596f0a2a3ae6a68e`.

Ce document ne remplace pas `docs/grok/G47-CURSOR.md`. La bêta qui modifie un itinéraire, suit une sortie et ferme un enregistrement prend `6b4558fb3452009b042eed250b8682d6d39f1955`. L-GK-18 reste le contrat de durée. `OutdoorFacade.CONTRACT_VERSION` reste 9 : ne pas y ajouter cet appel.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-7-G48.md`. Ce SHA n'hérite d'aucun verdict. Pas une carte Galaxy. Pas un routage hors ligne.

## Quel objet

Appeler `OfflinePreparation.assess`. Ne pas recréer `OfflineRouteController`, `OfflineMapService` ou `OutdoorPreparation`.

Le téléchargement, l'hébergement, le rendu MapLibre et les styles restent ici. Ce moteur ne les lance pas.

## Badge « carte prête »

L'afficher seulement si `announceMapReady` est vrai.

Cela exige les trois :

1. `trace == ON_DEVICE` — la géométrie passée est le `ItineraryHold.current()`, ou il n'y a pas de hold.
2. `map == VERIFIED` — `TileCoverage` a lu les tuiles du zoom, aucune ne manque.
3. `integrity == VALID` — pas périmé, pas corrompu, pas mélangé, pas absent.

Ne pas l'afficher si :

- le hold n'est plus `CURRENT` (`archivedPoints` n'est pas le parcours) ;
- le zoom demandé dépasse l'archive (zoom 15 sur Monaco z14) ;
- le fichier est là mais corrompu ;
- seule l'emprise dirait couvert (`boundsWouldSayCovered`, y compris vrai) ;
- le pack est périmé, même si `map` reste VERIFIED ;
- des tuiles manquent.

Montrer les autres statuts à part. Ne pas les fondre dans le badge.

## Les huit réponses

| Question | Champ |
| --- | --- |
| Le tracé courant est-il sur l'appareil ? | `trace` |
| Les tuiles du zoom sont-elles lues ? | `map`, `tileFraction`, `retrieval.requiredTiles` |
| Que manque-t-il ? | `retrieval.missingTileCount` et `missingTilesSample` (32 au plus ; le compte est complet) |
| Un index de lieux local s'ouvre-t-il ? | `places` |
| Le suivi moteur contacte-t-il le réseau ? | `gps` |
| Peut-on recalculer sans IGN ou BRouter ? | `recalc` — jamais |
| Les fichiers sont-ils sains ? | `integrity` |
| L'ancienne préparation couvre-t-elle le nouveau trait ? | `reuseBounds`, `unusedBounds`, `fetchParts`, puis un nouvel `assess` |

`gps.engineWithoutNetwork` dit que l'enregistrement et le suivi du moteur ne contactent pas le réseau. `permissionVerified` et `providerVerified` sont faux ici. Les vérifier sur l'appareil. Ne pas écrire que le GPS du téléphone est prêt.

`recalc` :

| Valeur | Afficher |
| --- | --- |
| `NEEDS_NETWORK` | le calcul d'un nouvel itinéraire exige encore IGN ou BRouter |
| `IMPORTED_NOT_RECALCULABLE` | le GPX n'est pas un itinéraire recalculable ; la carte peut quand même être prête |
| `REQUEST_IMPOSSIBLE` | la demande est refusée ; ne pas tracer de droite |
| `SOURCE_UNAVAILABLE` | l'appelant a déclaré qu'il n'a pas de graphe |

Un hold `recalculable()` vrai ne veut pas dire hors ligne.

## Récupérer, réutiliser, ne pas effacer

Passer `today` (les tests utilisent 2026-10-17). Ne pas laisser l'horloge implicite si l'écran doit être reproductible.

Défauts : zoom 14, marge de tuile 300 m, pas 50 m. Le dire. Ce n'est pas chaque pixel.

S'il manque des tuiles, télécharger les identifiants manquants, pas les tuiles déjà lues, pas tout le couloir une seconde fois. `fetchParts` est un contexte géographique. Il est vide si les tuiles sont complètes, ou si `previousBounds` couvre déjà le trait. Dans ce dernier cas, la liste de tuiles reste la consigne.

`unusedBounds` : proposer à la personne. `assess` ne supprime pas le fichier.

`corridorRefused` : le plafond de 500 km² a refusé au moins un tronçon. Ne pas inventer une emprise mondiale ni une emprise de remplacement.

Boucle : passer `OfflinePreparation.storedOnce(plan)`, pas la géométrie répétée par `PlanAlignment.view`. Passer `repeats` pour le texte. `checkedLengthM` est la longueur stockée.

GPX : `GpxExchange.intake` reste un fichier (`realizedActivity` faux). Construire la route avec `imported = true`. Ne pas en faire une activité.

## Licences

Afficher `osmAttributionsFr` avec la carte et `placeAttributionsFr` avec les lieux. Ne pas les mélanger. Ne pas ajouter « OpenStreetMap » si la liste OSM est vide : une archive ouverte hors magasin, dont le fichier synthétique d'antiméridien, n'a pas reçu de licence inventée.

Le magasin de tuiles refuse une installation sans ODbL et sans la mention OpenStreetMap. Ne pas contourner ça pour faire entrer un autre fond.

## Ce qui reste en ligne ou sur l'appareil

- Recalcul d'itinéraire : IGN ou BRouter.
- Téléchargement des tuiles manquantes : `OfflineMapService`.
- Rendu : l'écran déjà tenu par Cursor.
- Permission et fournisseur GPS : Android. Non mesurés dans ce SHA.
