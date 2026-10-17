# Ressources MapLibre prêtes à brancher (Grok, candidat — visuel à valider par Claude)

- `outdoor-style.json` : style MapLibre v8 pour NOS packs PMTiles (schéma OpenMapTiles écrit par tilemaker 3.0.0). Couches outdoor :
  sentiers (`class=path`), pistes (`class=track`), voies cyclables (`bicycle=designated` : tilemaker n'écrit pas `subclass`, vérifié dans
  les tuiles), sommets avec altitude, eau, végétation, routes, limites. Courbes de niveau : couche `contours` réservée, **désactivée**.
  Remplacer `{PACK_FILE_URI}` (ex. `file:///data/.../packs/AD/3.pmtiles`) ; `{CONTOURS_FILE_URI}` seulement si un pack relief existe.
  Sans icônes (pas de sprite) : aucune licence d'icônes à gérer. Style : CC0.
- Validation automatique : `MapStyleTest` (chaque `source-layer` et chaque champ utilisé existent dans les métadonnées de nos archives ;
  `path` et `track` présents dans les tuiles réelles d'Andorre ; valeurs de filtres connues du schéma).
- `sample-route-overlay.geojson` : surcouche générée par `RouteOverlay` (façade `routeOverlay`) depuis run52 (IGN, étapes 1–2) :
  un LineString par tronçon, départ, arrivée, manœuvres mesurées. Ajouter comme source `geojson` au-dessus du style.

## Attribution à afficher
« © les contributeurs d'OpenStreetMap (ODbL) · © OpenMapTiles » (+ attribution du relief si activé, + GeoNames CC BY 4.0 si la recherche
hors ligne est affichée). MapLibre affiche l'attribution des sources ; ne pas la masquer.

## Polices (ne PAS versionner les jeux complets ici)
`glyphs: asset://fonts/{fontstack}/{range}.pbf`, piles « Noto Sans Regular » et « Noto Sans Bold » (Noto : SIL OFL 1.1). Alternative :
Open Sans (Apache 2.0). Génération des glyphes PBF par Work à partir des TTF officiels (outil libre `font-maker` de protomaps ou
`build_pbf_glyphs`), limitée aux plages utiles (latin, latin étendu, grec, cyrillique ≈ 0–1279 + ponctuation) pour rester sous ~2 Mo ;
copier le texte de licence OFL à côté des fichiers dans l'APK.

## Compatibilité
MapLibre Native Android : source `pmtiles://` à confirmer par Work sur la version embarquée ; sinon servir `PmTiles.tile(z,x,y)` via un
protocole local. Tuiles MVT gzip. Expressions utilisées : `get`, `==`, `!=`, `in`+`literal`, `any`, `all`, `coalesce`, `interpolate`,
`format`, `to-string` (toutes MapLibre style spec v8).
