# Recherche, placement, étape — contrat pour Cursor

12 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Ce document ne valide aucune carte sur un téléphone.

## Chaîne

1. `WorldPlaceSearch.search` (ou `OutdoorFacade.openPlaceSearch`). Une saisie vide ne interroge pas le fournisseur.
2. Afficher `titleFr` et `subtitleFr`. Si le code `PLACE_HOMONYM_COMMUNES` est présent, aucune ligne n'est choisie.
3. `PlacementFlow.Select` pose un repère provisoire et centre la carte. Ce n'est pas une étape.
4. `Browse` ne change ni le repère ni une confirmation.
5. `Confirm` est refusé pour une commune, un lieu-dit, une voie, un lac ou un cours d'eau. Il est accepté pour une adresse ou un lieu ponctuel (`FEATURE`).
6. Sinon `Place` (aiguille de la personne), puis `Confirm`.
7. `OutdoorFacade.placeAsWaypoint` seulement quand la phase est `CONFIRMED`.

## À ne pas faire

- Ne pas prendre `groups.first()`, le centre de carte, ou le GeoJSON `role=provisional` / `role=result` comme départ.
- Ne pas mettre deux hémisphères dans une emprise. Ce n'est pas ce lot (voir `OFFLINE-ANTIMERIDIAN.md`).
- Ne pas interpoler un numéro de rue absent. Le pack OSM propose la voie, précision `STREET`.
- Ne pas ajouter de permission, de fournisseur payant, ni de rendu MapLibre ici. Les rôles GeoJSON sont déjà dans `MapLibreData` : `confirmable=false` tant que la précision n'est pas `ADDRESS` ou `FEATURE`.

## Sources réellement dans les tests

| Source | Licence | Fraîcheur dans le labo | Couverture |
| --- | --- | --- | --- |
| IGN Géoplateforme, réponses enregistrées | Licence Ouverte 2.0 | 11 octobre 2026 | France. « Saas-Almagell » ne renvoie pas la commune suisse. |
| GeoNames, fixture dérivée (base + FR + FJ) | CC BY 4.0 | téléchargement du 11 octobre 2026, sous-ensemble | 3 211 lieux, pas toutes les adresses du monde. Ceillac absent de la base `cities500`, présent dans le pack FR. |
| OSM adresses | ODbL | extrait Monaco déjà mesuré | une partie des numéros seulement |

Aucune de ces réponses n'a été retéléchargée pour ce lot. Pas d'émulateur. Pas de Galaxy.
