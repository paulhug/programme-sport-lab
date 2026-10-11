# Altitudes SRTM (monde, hors France)

- Service : **OpenTopoData** public (https://www.opentopodata.org), jeu `srtm30m` = NASA SRTM GL1 v3 (1 seconde d'arc, couverture 60° S – 60° N). SRTM : **domaine public** (NASA/USGS). Service public limité (1 req/s, 100 points) : 3 requêtes le 11/10/2026 vers 13 h 47 (Europe/Paris).
- Points : sommets, dans l'ordre, de trois voies OSM des fixtures `osm/world` : takao 180825401, tablemountain 452727348 (Blinkwater Ravine), tromso 1193908180.
- **Tromsø (69,6° N) : le service renvoie `null` pour tous les points (hors couverture SRTM)**. Conservé tel quel : altitude inconnue, jamais remplacée.
- Altitudes entières (m) ; précision verticale SRTM de l'ordre de la dizaine de mètres, davantage en relief abrupt.
- Fichier `srtm30m-world-2026-10-11.json`, SHA-256 `4bb1eac4bdc86d8aee40f99dbe4cf0d3ce63c0f6cc71ff11a7fba0fb0747451e`.
