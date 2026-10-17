# Fixture OSM publique — Ceillac (Hautes-Alpes)

- **Données** : © contributeurs OpenStreetMap, sous licence **ODbL 1.0** (https://www.openstreetmap.org/copyright). Attribution obligatoire en cas de réutilisation ; base dérivée partagée sous ODbL.
- **Source** : API OSM 0.6, requête unique en lecture `GET https://api.openstreetmap.org/api/0.6/map?bbox=6.776,44.664,6.781,44.668`, le 11/10/2026 vers 13 h 02 (Europe/Paris), générateur `openstreetmap-cgimap 2.1.0`. (Overpass API a renvoyé 504/500 à trois tentatives espacées : aucune insistance supplémentaire.)
- **Empreinte de la réponse XML brute** (non versionnée, 631 021 octets) : SHA-256 `7fa1ba69a4bbd517453d0d0098477ff3422fc3b5c08710169e2d5a525fc2c5d1`.
- **Conversion** : `osm-topology-lab/tools/osm-xml-to-overpass-shape.py` (déterministe) ; ne garde que les voies `highway=*` et les relations `route=hiking|foot`. Fichier `ceillac-2026-10-11.json` SHA-256 `5a963b7d985a77d03898e1d66d597e95dd38153f1895cfa0eab58aba7544a1bb`.
- **Portée** : extrait borné à une boîte de ~400 × 450 m ; il ne prouve ni l'exhaustivité du réseau, ni l'état actuel du terrain, ni une autorisation d'accès.
