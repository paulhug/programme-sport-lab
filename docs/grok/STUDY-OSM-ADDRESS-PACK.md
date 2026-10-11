# Étude — pack d'adresses OSM régional hors ligne (cycle G5, 11/10/2026)

## Mesure réelle (un seul téléchargement, une petite région)
- Extrait : Geofabrik `europe/monaco-latest.osm.pbf`, 691 626 o, SHA-256 `91d6f25d…7444`, MD5 Geofabrik vérifié ; données au 2026-10-08 20:21 UTC. Aucun autre téléchargement.
- Dérivation (`tools/osm-address-derive.py`, pyosmium dans un venv hors build) : 0,3 s ; **437 adresses + 312 rues**, TSV 49,6 Ko (15,0 Ko gzip).
- **Complétude mesurée :** 1 594 bâtiments, dont 206 portent un numéro (13 %) ; 164 adresses sans code postal. Un pack OSM n'est donc PAS un annuaire exhaustif d'adresses.
- Extrapolation **non mesurée** (ordre de grandeur seulement) : la taille suit le nombre de `addr:*` dans OSM, très variable selon les pays ; mesurer pays par pays avant toute promesse.

## Licence ODbL — conséquences pratiques
- Le TSV/l'index dérivé est une **base de données dérivée** : s'il est distribué (pack téléchargeable par l'app), il doit l'être sous ODbL (ou avec offre de la base dérivée), avec mention « © contributeurs OpenStreetMap ».
- Les résultats affichés sont une **œuvre produite** : attribution visible obligatoire (`OsmAddressPack.ATTRIBUTION_FR`), renvoyée par `WorldPlaceSearch.attributionsFr`.
- Mélanger avec GeoNames (CC BY 4.0) ou IGN (Licence Ouverte) dans un MÊME fichier dérivé rend l'ensemble soumis à l'ODbL : garder les packs **séparés** (c'est le cas : un pack par source).
- Ne pas télécharger depuis Geofabrik à chaque utilisateur : packs préparés une fois et hébergés (décision et coût = propriétaire/Work ; un hébergement statique gratuit est possible mais non décidé).

## Composant
`place/OsmAddressPack` : « numéro + rue » exact → précision ADRESSE (confirmable) ; numéro absent → la RUE (précision rue, placement manuel exigé par `PlacementFlow`), **jamais de numéro interpolé**. Branché dans `WorldPlaceSearch(…, addressPacks)`. Tests : `OsmAddressPackTest` (4, données réelles Monaco).

## Impossible gratuitement / non fait
- Adresses mondiales complètes : n'existent pas en données ouvertes homogènes.
- Interpolation de numéros (`addr:interpolation`) : non faite (risque de faux point).

## Deuxième mesure — Andorre (cycle G6, un seul fichier)
- Geofabrik `europe/andorra-latest.osm.pbf`, 3 488 553 o, SHA-256 `777b4b8a…33f1`, données au 2026-10-08 20:21 UTC.
- **379 adresses + 929 rues** ; TSV 87,6 Ko (28,1 Ko gzip) ; 136 adresses sans code postal.
- **Complétude : 134 bâtiments numérotés sur 7 513 (1,8 %)**, contre 13 % à Monaco. La couverture des numéros OSM varie d'un ordre de grandeur entre deux micro-États voisins : aucune promesse « adresse précise » n'est possible par pays sans mesure. Le repli « rue + placement manuel » est la norme, pas l'exception.
- Revue contradictoire : numéro APRÈS la rue (« Avinguda Meritxell 20 », usage ca/es/de) et abréviations (« av. », « bd ») n'étaient pas compris → défaut reproduit (`OsmAddressReviewTest`) puis corrigé.
