# Recherche de lieux — normalisation, regroupement, classement, placement (candidat)

Code : `osm-topology-lab/src/main/kotlin/com/programmesport/place/` (`PlaceSearch.kt`, `PlacementFlow.kt`).
Fixtures : 6 réponses **réelles** du géocodage IGN Géoplateforme (11/10/2026, Licence Ouverte 2.0), `resources/geocoding/`.

## Constats sur le code actuel (`RouteGeography`, `RouteMath.parsePlaces`, propriété Work) — `RouteGeographyFindingsTest`
1. Autocomplétion « Paris » : la commune et le département ont le **même libellé** « Paris — France ».
2. Recherche « Saint-Martin » : les 4 communes homonymes (32, 54, 65, 67) ont le même libellé « Saint-Martin, France ».
3. La nature du lieu est perdue (`kind` = `poi` pour commune, sommet, site de vol libre).
4. « France » est ajouté à tout résultat : à revoir pour l'international.

## Modèle proposé
- `Candidate(name, category, precision, point, communeName, communeCode, postcode, countryCode, rawCategories, source, score)`
- `Category` : COMMUNE, ADMIN_AREA, LOCALITY (lieu-dit), SPORT_SITE (liste fermée de catégories IGN), NATURAL, WATER, STREET,
  ADDRESS, POI. `Precision` : AREA, LOCALITY, STREET, ADDRESS, FEATURE.
- Normalisation : casse, accents **latins**, tirets/apostrophes, `St`/`Ste` ; les autres écritures (CJK, grec, cyrillique)
  conservées.
- Regroupement : même nom normalisé + même commune (code INSEE, sinon nom de commune) + même famille ; la commune, le lieu-dit
  homonyme de sa commune et l'adresse « municipality » = une entité. Garde-fous : jamais à plus de 20 km, jamais entre deux
  départements. Les homonymes distincts restent séparés et leur sous-titre porte le département.
- Classement : exact > préfixe > contient ; si une commune correspond exactement, les communes d'abord puis les natures
  (département, lieu-dit, site sportif, relief/eau, voie, adresse, lieu) ; puis proximité (`around`) ; puis score source.
- Affichage (Claude) : `titleFr` + `subtitleFr`, ex. « Paris — Commune · (75) », « Paris — Département · (75) »,
  « Paris — Voie · Saint-Caprais-de-Bordeaux (33) », « Ceillac 1 — Site de vol libre · Ceillac (05) ».
- International : `countryCode` porté par le candidat, aucun pays supposé ; `coverageNoteFr` dit quand le fournisseur ne
  couvre pas le pays (IGN = France) au lieu de proposer un résultat français approchant. Aucun nouveau fournisseur.

## Parcours de placement (`PlacementFlow`, réducteur pur)
`IDLE → RESULTS → LOCATED (repère provisoire) → ADJUSTING (placement par la personne) → CONFIRMED`.
- `Browse` (déplacer la carte) ne change ni repère ni confirmation.
- `Confirm` depuis un résultat AREA/LOCALITY/STREET est **refusé** (« placez le point précisément ») ; accepté pour une
  adresse ou un lieu ponctuel (`FEATURE` : site, sommet, source) (`PRECISE_RESULT`) ou après placement (`USER_PLACED`).
  Un lac, un étang ou un cours d'eau est `AREA`, pas `FEATURE` : son point fournisseur ne devient pas une étape.
- `PlaceRoutePoint` / `OutdoorFacade.placeAsWaypoint` est le seul passage vers une `RouteWaypoint`. Phase `CONFIRMED`
  obligatoire. Le centre de carte et le repère provisoire sont refusés. Aucune géométrie de parcours n'est créée.
- `confirmed` est la seule valeur à enregistrer ; elle survit à une nouvelle recherche et à `Cancel`.

## Tests
`PlaceSearchTest` (7) et `RouteGeographyFindingsTest` (2) sur JVM ; `MultisportPlaceProbeTest` (Robolectric SDK 34/36).

## Pour Work
Brancher `PlaceSearch` derrière `RouteService.search` (garder les 2 requêtes IGN existantes), conserver `citycode`/`category`
dans `PlaceResult` (migration du modèle = Work), relier `PlacementFlow` au repère MapLibre (appui long/glisser).
