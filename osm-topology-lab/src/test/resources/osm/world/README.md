# Fixtures OSM mondiales (hors France) — 11/10/2026

Données : © contributeurs OpenStreetMap, **ODbL 1.0** (https://www.openstreetmap.org/copyright). Une requête en lecture par zone à l'API OSM 0.6 `/map` vers 13 h 45 (Europe/Paris), 2 s entre requêtes ; conversion par `osm-topology-lab/tools/osm-xml-to-overpass-shape.py`. Les XML bruts ne sont pas versionnés (empreintes ci-dessous).

| Fixture | Zone (bbox O,S,E,N) | Intérêt | XML brut SHA-256 (octets) | JSON SHA-256 (octets) |
|---|---|---|---|---|
| takao | 139.2420,35.6240,139.2460,35.6270 | Japon, noms japonais, sentiers et escaliers | 5649ce40…f8e4 (135 981) | a4290ef6…c5d8 (32 380) |
| tablemountain | 18.4000,-33.9640,18.4050,-33.9600 | Afrique du Sud, hémisphère sud, ravin raide | 6ea4459d…a762 (152 808) | 43376d81…29a0 (25 873) |
| taveuni | -179.9990,-16.8000,-179.9930,-16.7940 | Fidji, à moins de 0,01° de l'antiméridien | b116afbf…5ffd (173 454) | c8d54377…4d70 (10 782) |
| tromso | 18.9500,69.6460,18.9560,69.6490 | Norvège, 69,6° N (hors SRTM) | bafa56e8…8e63 (921 740) | 11ba3266…83d3 (72 606) |
| greenwich | -0.0020,51.4760,0.0015,51.4785 | Royaume-Uni, voies traversant le méridien 0° | 17a9399f…635c (549 935) | eeedf9d0…2807 (133 217) |
| lycabettus | 23.7420,37.9810,23.7460,37.9840 | Grèce, noms grecs | 2c311ff3…dfac (268 609) | 1fc7f2de…7391 (31 458) |

Les empreintes complètes des JSON sont vérifiées par `docs/grok/corpus/corpus.tsv`. Portée : extraits de quelques centaines de mètres ; ni exhaustivité du réseau, ni état actuel, ni autorisation d'accès.
