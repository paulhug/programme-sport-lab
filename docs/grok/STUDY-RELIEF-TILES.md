# Courbes de niveau et ombrage hors ligne : faisabilité (Grok, 11/10/2026 ~22:00 Paris, sans téléchargement massif)

| MNT | Résolution | Licence | Remarques |
|---|---|---|---|
| Copernicus DEM GLO-30 | 30 m, mondial | Licence Copernicus DEM (libre, attribution « produced using Copernicus WorldDEM-30 © DLR e.V. 2010–2014 and © Airbus Defence and Space GmbH 2014–2018 provided under COPERNICUS by the European Union and ESA ») ; redistribution autorisée | Meilleur choix mondial ; quelques tuiles exclues (Arménie/Azerbaïdjan) en 30 m |
| SRTM GL1 (NASA) | 30 m, 60° N–56° S | Domaine public (USGS) | Vides en montagne, pas de hautes latitudes |
| IGN RGE ALTI | 1–5 m, France | Licence Ouverte 2.0 | Déjà utilisé dans le labo (relief/) ; pour les courbes FR très fines |

Chaîne proposée (libre) : tuiles DEM → courbes avec `gdal_contour` (GDAL, MIT) → `tippecanoe` ou tilemaker → pack PMTiles `contours`
(couche `contour`, attribut `ele`) ; ombrage : tuiles raster-dem Terrarium/Mapbox RGB (`rio-rgbify`, BSD) → PMTiles raster →
source `raster-dem` + couche `hillshade` MapLibre (rendu sur appareil, pas d'image d'ombrage précalculée).
Ordre de grandeur (à mesurer, non mesuré ici) : courbes 20 m pour une zone de montagne ≈ volume comparable aux tuiles OSM z12–14 ;
raster-dem z12 ≈ 0,1–0,3 Mo/100 km² selon compression. Mesure prévue sur une seule tuile GLO-30 1°×1° (≈ 25 Mo) au prochain lot si utile.
Décision : valeur réelle pour randonnée/vélo, coût moyen ; **non bloquant** pour la famille 06 (les altitudes, D+ et pentes viennent déjà
du moteur). Le style réserve la couche `contours` désactivée.
