# Cartes vectorielles hors ligne gratuites : prototype mesuré (Grok, 11/10/2026 ~22:00 Paris)

Décision technique (chef de chantier) : **tuiles vectorielles OSM au format PMTiles v3**, générées hors appareil par un outil libre,
installées par pack versionné, lues localement. Aucun service payant, aucun serveur communautaire sollicité (extraits Geofabrik déjà
téléchargés une fois : Monaco, Andorre).

## Chaîne
`extrait .osm.pbf` → **tilemaker 3.0.0** (Debian, FTWPL ; schéma OpenMapTiles fourni par tilemaker, sans couches à fichiers de forme)
→ `.pmtiles` → `TilePackStore.install` (taille, SHA-256, archive entièrement validée, renommage atomique) → `PmTiles` (projection mémoire)
→ `TileCoverage.check` (couloir de l'itinéraire, ±180°). Reproduire : `docs/grok/tiles/build-tiles.sh <pbf> <sortie>`.

## Mesures (box 8 cœurs, 15 Go ; JVM hôte et Robolectric ; aucun appareil)
| Extrait | pbf | PMTiles z0–14 | z0–8 | z9–11 | z12–13 | z14 | Génération | Pic mémoire |
|---|---|---|---|---|---|---|---|---|
| Monaco | 0,69 Mo | 0,30 Mo (22 tuiles) | 2 Kio | 8 Kio | 60 Kio | 202 Kio | 1,6 s | 1,3 Go |
| Andorre (468 km²) | 3,5 Mo | 2,33 Mo (334 tuiles) | 16 Kio | 123 Kio | 759 Kio | 1 360 Kio | 2,6 s | 1,6 Go |

Lecture Kotlin : ouverture + validation complète Andorre 0,4 ms, lecture des 334 tuiles 1,3 ms (JVM hôte). Robolectric : installation
Monaco 12–21 ms, ouverture 2,6–3,0 ms. z14 ≈ 58 % du volume : un pack « randonnée » s'arrête utilement à z14 (MapLibre sur-zoome au-delà).
Extrapolation grossière (non mesurée, relief/urbanisation variables) : ~5 Ko/km² à z0–14 pour un territoire de montagne.
Le pic mémoire de tilemaker (~1,3 Go fixe) concerne la génération côté serveur/poste, jamais l'appareil. La sortie n'est pas
octet-identique d'une exécution à l'autre (ordre/métadonnées) : l'empreinte SHA-256 du pack publié fait foi, pas la reconstruction.

## Défaut de producteur trouvé et contenu
tilemaker 3.0.0 écrit dans l'en-tête une **longueur de zone de données négative** (débordement : −16 384). Le lecteur Python officiel
l'ignore ; le nôtre la borne à la fin du fichier, la signale (`warningsFr`) et continue à vérifier chaque tuile dans le fichier.
Les autres incohérences (signature, version ≠ 3, décalages hors fichier, zooms, emprise, compression inconnue, répertoires tronqués,
identifiants non croissants, décompression > 64 Mio, profondeur > 4) → `PmTiles.Invalid`. Fuzz 600 archives altérées : aucune autre
exception (un cas de débordement d'en-tête trouvé par le fuzz et corrigé avant publication).

## Vérification indépendante
Oracle : bibliothèque Python `pmtiles` 3.4.1 (protomaps) : SHA-256 de chaque tuile Monaco ; empreinte globale de 26 903 tuiles d'une
archive synthétique à répertoires feuilles, répétitions et colonnes de part et d'autre de 180° (aucun contenu OSM).

## Licences
- Données : © contributeurs OpenStreetMap, **ODbL 1.0**. Attribution visible obligatoire sur la carte (`OSM_ATTRIBUTION_FR`, refus
  d'installation sans licence/attribution ODbL). Les tuiles sont une « Produced Work » ; si on distribue la **base dérivée** (le pack lui-même
  est distribué aux appareils), elle doit rester sous ODbL et la source (extrait + config + script) doit pouvoir être fournie : config et
  script versionnés ici, extrait identifié par date Geofabrik.
- **Séparation** : magasin `TilePackStore` distinct de `PlaceIndexStore` (GeoNames CC BY 4.0) ; aucune donnée IGN dans ces packs.
- Outil : tilemaker (FTWPL). Schéma OpenMapTiles : **CC BY 4.0 (schéma)** — attribution « © OpenMapTiles » requise si le style ou le
  schéma OpenMapTiles est utilisé.
- Styles et polices (côté Work) : choisir un style sous licence libre compatible (ex. styles OpenMapTiles BSD/CC BY, ou style maison) ;
  polices en glyphes PBF : Noto (OFL 1.1) ou Open Sans (Apache 2.0), embarquées hors ligne. Aucun style ni police n'est fourni ici.

## MapLibre (pour Work)
MapLibre Native Android ≥ 11.x lit les PMTiles via la source `pmtiles://` (fichier local `pmtiles://file:///…`) — **à vérifier par Work
sur la version réellement embarquée** ; à défaut, servir les tuiles via `PmTiles.tile(z,x,y)` derrière un protocole local. Les tuiles
sont MVT gzip (`tileCompression=2`) : MapLibre les décompresse. Glyphes et sprites doivent aussi être hors ligne (`asset://`).

## Reste pour Work
Choix du style/polices, intégration MapLibre et rendu, téléchargement des packs (hébergement : propriétaire/Work ; aucun serveur
communautaire en production), quotas de stockage, mesure mémoire/énergie du rendu sur appareil, recette Galaxy.
