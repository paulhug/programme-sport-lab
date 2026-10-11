# Fixtures OSM mondiales (hors France) — 11/10/2026

Deuxième série (sept zones, Amériques, Asie, Océanie, Moyen-Orient) : mêmes conditions, requêtes vers 13 h 36 (Europe/Paris).

Données : © contributeurs OpenStreetMap, **ODbL 1.0** (https://www.openstreetmap.org/copyright). Une requête en lecture par zone à l'API OSM 0.6 `/map` vers 13 h 45 (Europe/Paris), 2 s entre requêtes ; conversion par `osm-topology-lab/tools/osm-xml-to-overpass-shape.py`. Les XML bruts ne sont pas versionnés (empreintes ci-dessous).

| Fixture | Zone (bbox O,S,E,N) | Intérêt | XML brut SHA-256 (octets) | JSON SHA-256 (octets) |
|---|---|---|---|---|
| takao | 139.2420,35.6240,139.2460,35.6270 | Japon, noms japonais, sentiers et escaliers | 5649ce40…f8e4 (135 981) | a4290ef6…c5d8 (32 380) |
| tablemountain | 18.4000,-33.9640,18.4050,-33.9600 | Afrique du Sud, hémisphère sud, ravin raide | 6ea4459d…a762 (152 808) | 43376d81…29a0 (25 873) |
| taveuni | -179.9990,-16.8000,-179.9930,-16.7940 | Fidji, à moins de 0,01° de l'antiméridien | b116afbf…5ffd (173 454) | c8d54377…4d70 (10 782) |
| tromso | 18.9500,69.6460,18.9560,69.6490 | Norvège, 69,6° N (hors SRTM) | bafa56e8…8e63 (921 740) | 11ba3266…83d3 (72 606) |
| greenwich | -0.0020,51.4760,0.0015,51.4785 | Royaume-Uni, voies traversant le méridien 0° | 17a9399f…635c (549 935) | eeedf9d0…2807 (133 217) |
| lycabettus | 23.7420,37.9810,23.7460,37.9840 | Grèce, noms grecs | 2c311ff3…dfac (268 609) | 1fc7f2de…7391 (31 458) |
| hongkong | 114.2400,22.2300,114.2440,22.2330 | Chine (Hong Kong), noms chinois+anglais, Dragon's Back | c70006f1…f1d4 (453 010) | a3fb267e…f23d (32 873) |
| tongariro | 175.6400,-39.1400,175.6480,-39.1350 | Nouvelle-Zélande, volcan, bicycle=no (1re requête 175.655–175.660 vide, élargie) | 63cdbed7…37c6 (50 392) | b9f51d90…7e95 (18 876) |
| rio | -43.1660,-22.9550,-43.1620,-22.9520 | Brésil, hémisphère sud ouest, noms portugais | b967b353…209c (1 219 937) | e293d2de…dded7 (13 399) |
| yosemite | -119.5480,37.7250,-119.5430,37.7280 | États-Unis, Mist Trail (600 marches) et John Muir Trail | 0fbdfc88…e77f (1 232 469) | 5cfdc049…02fcf (35 728) |
| kathmandu | 85.2880,27.7140,85.2920,27.7160 | Népal, noms en devanagari, escaliers | 4c17719e…093e (320 073) | 3717064d…6c83 (21 192) |
| amman | 35.9320,31.9530,35.9370,31.9560 | Jordanie, noms arabes (écriture de droite à gauche) | 092dcaf6…ac13 (500 851) | ceb93e2f…b33a (31 579) |
| adak | -176.6600,51.8700,-176.6500,51.8780 | États-Unis (Aléoutiennes), 3,4° à l'est de l'antiméridien | e8a9b88e…a3c (81 910) | 5c2c9042…6d (8 463) |
| longyearbyen | 15.6200,78.2150,15.6400,78.2220 | Svalbard (Norvège), 78,2° N, hors SRTM ; requête vers 15 h 05 (Europe/Paris) | 9498ee7d…f7c5 (460 313) | 70e38609…81ef (35 545) |

Les empreintes complètes des JSON sont vérifiées par `docs/grok/corpus/corpus.tsv`. Portée : extraits de quelques centaines de mètres ; ni exhaustivité du réseau, ni état actuel, ni autorisation d'accès.
