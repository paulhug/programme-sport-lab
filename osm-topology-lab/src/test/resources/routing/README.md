# Réponses réelles de calcul d'itinéraire et de relief (11/10/2026)

Rejouées par `ReplayTransport` à l'URL EXACTE construite par le code produit (`RouteMath.routeUrl`, `ElevationAdapter`) ;
chaque `*.json.url` contient l'URL demandée. Toute autre demande est « injoignable » : rien n'est simulé.

| Fichier | Service | Licence |
|---|---|---|
| brouter-lac-sainte-anne-guillestre.json | BRouter, profil trekking | ODbL (données OpenStreetMap) |
| ign-guillestre-montdauphin-aller-retour.json | IGN Géoplateforme itinéraire piéton | Licence Ouverte 2.0 |
| ign-guillestre-montdauphin-aller-retour-trail.json | idem, préférence chemin rural (réponse identique) | Licence Ouverte 2.0 |
| ign-ceillac-oneway-importance6-2026-10-12.json | idem, Ceillac → fin de l'aller public, `prefer importance=6`, resourceVersion 2026-10-07 | Licence Ouverte 2.0 |
| ign-guillestre-ceillac-shortest-2026-10-12.json | idem, Guillestre → Ceillac, plus court, resourceVersion 2026-10-08 | Licence Ouverte 2.0 |
| ign-guillestre-ceillac-importance6-2026-10-12.json | idem, même couple, `prefer importance=6`, resourceVersion 2026-10-09 | Licence Ouverte 2.0 |
| ign-guillestre-montdauphin-importance6-2026-10-12.url | URL `prefer importance=6` ; le corps du 12/10/2026 est identique à l'aller-retour sans contrainte (8 434,3 m) | — |
| ign-alti-guillestre-montdauphin.json | IGN altimétrie RGE ALTI, 180 échantillons | Licence Ouverte 2.0 |
