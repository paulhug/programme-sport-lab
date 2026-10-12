# Raccord Cursor — choix de réseau par mode

12 octobre 2026. Branche `grok/outdoor-finalisation-2027`, SHA `5bafb27f366c2f9781a5a2c29fde27311bb986c1`. Ne pas modifier cette branche. Ne pas fusionner. Pas d'écran dans ce dépôt.

## Appeler

1. Construire l'URL avec `RouteMath.routeUrl(points, mode, travel)`. Les contraintes sont `RouteMath.footConstraints`. Ne pas réécrire `chemin_rural`.
2. Ne garder une géométrie que si le transport a renvoyé le corps de **cette** URL. `Unreachable` n'est pas l'ancien aller-retour Guillestre.
3. Lire `RunningRoute.trailShare` : sentier et chemin seulement, null si la nature connue couvre moins de 80 % de la distance. La route empierrée n'y entre plus.
4. Quand plusieurs `RunningRoute` existent déjà, appeler `RouteNetworkRank.rank`. Afficher `order` et `linesFr`. Ne jamais lire `substitutes` comme un remplacement : il est toujours faux.
5. `FootCorridor.probe` peut expliquer qu'un extrait OSM déjà chargé ne prouve pas d'autre passage. Ne pas dessiner `witnessWayIds` comme un itinéraire.

## Modes

| Pratique | `TravelMode` + `RunMode` | Demande | Présentation si plusieurs géométries |
| --- | --- | --- | --- |
| Randonnée | `WALK`, pas `ROAD` | `prefer` `importance` = 6 (nombre, pas une chaîne) | une autre géométrie seulement si le service en renvoie une |
| Trail | `RUN` + `TRAIL` | idem | idem |
| Course sur route | `ROAD` | banned sentier, chemin, escalier | la moins à pied d'abord ; pas « route sûre » |
| Course facile, côtes, intervalles, navette | `RUN` + ces modes | aucune contrainte | pas de réordre par nature |
| Vélo de route | `BIKE` + `ROAD` | profil BRouter `fastbike-verylowtraffic` | la moins à pied d'abord |
| Autre vélo | `BIKE` autre | profil `trekking` | longueurs seulement, ordre de distance |

Les plafonds (gain 0,10, détour 35 % ou 400 m, extrémités 50 m) sont des seuils d'affichage. Les dire comme tels. Ne pas écrire « sûr », « praticable » ou « interdit » si le cas est `FOOT_SHARE_UNKNOWN`, `ONLY_ONE` ou `IDENTICAL`.

## À ne pas faire

- Ne pas classer avec `RouteService.sorted` de `docs/source/platform/RouteService.kt`. Cet instantané n'est pas compilé sur cette branche et compte encore `trailShare` sans séparer la route empierrée, les accès et le détour.
- Ne pas bannir les routes pour la marche ou le trail.
- Ne pas inventer un attribut OSM, une restriction, ni une seconde géométrie quand le service ne répond pas.
- Ne pas traiter un `path` sans `foot=yes|designated|permissive` comme un sentier ouvert.
- Ne pas lancer IGN, BRouter ou un téléchargement OSM depuis ce raccord.
- Les lots L-GK-12 et L-GK-13 ne sont pas ce contrat. Ne pas les refaire.
