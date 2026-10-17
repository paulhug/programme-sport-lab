# Altitudes réelles IGN RGE ALTI — trek public run52, tronçons 1 et 2

- **Données** : IGN, RGE ALTI® via le service d'altimétrie de la Géoplateforme (`resource=ign_rge_alti_wld`).
  Licence : **Licence Ouverte / Open Licence 2.0 (Etalab)** — réutilisation libre avec mention « Source : IGN ».
- **Requêtes** : `GET https://data.geopf.fr/altimetrie/1.0/calcul/alti/rest/elevation.json?lon=…&lat=…&resource=ign_rge_alti_wld&zonly=false`,
  par lots de 50 sommets, le 11/10/2026 vers 13 h 10 (Europe/Paris) ; 13 requêtes au total.
- **Points** : exactement les sommets, dans l'ordre, de `connectors/src/test/resources/run52-public-trek/leg-1.json`
  (Ceillac → Lac Miroir, 350 sommets) et `leg-2.json` (Lac Miroir → Lac Sainte-Anne, 271 sommets).
- **Fichier** : `run52-legs-1-2-2026-10-11.json`, SHA-256 `5a1758e2001f9da29281f1aef88f490dd2c181c6db8e4849a4ebc164aad166d3`.
- **Limites** : précision « variable suivant la source de mesure » (réponse du service) ; altitude du modèle au
  sommet de la géométrie, pas mesure GPS ; ne dit rien de l'état du terrain ni de sa sûreté.
