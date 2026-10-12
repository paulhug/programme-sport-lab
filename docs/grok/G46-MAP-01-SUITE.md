# G46-MAP-01 — pourquoi le sentier n'apparaît pas

12 octobre 2026. Code `15d8b15ecab08b74e5a512d438eb3be7996a05d4`. Même moteur IGN `bdtopo-pgr`, profil piéton, optimisation shortest. Pas un second moteur. G46 n'est pas clos : certains corridors n'ont pas d'autre tracé.

## Cause

GetCapabilities de `https://data.geopf.fr/navigation/getCapabilities`, lu le 12/10/2026. Sur `bdtopo-pgr`, la clé `nature` n'accepte que `banned`. `prefer` n'est pas une valeur autorisée. L'URL marche/trail du lot `5bafb27` (`prefer nature=sentier` et `prefer nature=chemin`) répond **HTTP 400** : `constraintType is not available`. Aucun itinéraire n'en sort.

Les clés qui acceptent `prefer` sont `importance`, `itineraire_vert` et `cpx_classement_administratif`. `itineraire_vert=vrai` et `chemin_rural` ne changent pas Guillestre (8 434,3 m). `importance=6` est la valeur que la BD TOPO réserve aux tronçons non carrossables. Ce n'est pas « sentier » seul : escalier et piste cyclable y sont aussi. Ce n'est pas une sécurité.

## Trois cas, mesurés

Source : IGN Géoplateforme, réponses `bdtopo-pgr`, Licence Ouverte 2.0. resourceVersion dans chaque fichier.

| Corridor | Lecture | Plus court | `prefer importance=6` |
| --- | --- | --- | --- |
| Guillestre → Mont-Dauphin → Guillestre | sentier non connecté en alternative. `banned nature=route_a_1_chaussee` : HTTP 404, « No path found » | 8 434,3 m, voirie 2 932,2 m, sentier+chemin 5 235,8 m. Condensé des coordonnées `7997c3d4efc6` | même distance, même condensé. Pas de second fichier |
| Ceillac, aller public | alternative présente, plus courte mal choisie par le plus court | 7 406,4 m, voirie 2 817,8 m, sentier+chemin 3 634,2 m | 7 607,5 m (+201 m), voirie 1 146,6 m, sentier+chemin 5 589,3 m. resourceVersion 2026-10-07 |
| Guillestre → Ceillac | même lecture | 12 558,1 m, voirie 11 656,3 m, sentier+chemin 467,0 m. resourceVersion 2026-10-08 | 12 976,8 m (+419 m), voirie 2 844,3 m, sentier+chemin 8 863,5 m. resourceVersion 2026-10-09 |

Interdire aussi la route empierrée sur Ceillac : aucun chemin (404). Interdire seulement `route_a_1_chaussee` : 24 714,4 m, surtout du sentier. Détour de 3,3 fois. Ce tracé n'est pas demandé et n'est pas substitué.

Paris, couple de l'exemple Géoplateforme (2,337 / 48,849 → 2,368 / 48,853) : 2 510,7 m identiques avec ou sans la préférence. Pas de fixture conservée.

Vélo : l'URL BRouter ne reçoit pas cette contrainte. Inchangée.

Extrait OSM du village de Ceillac (~400 × 450 m, ODbL, 11/10/2026) : toujours aucun autre lien à pied une fois les trois voies routières retirées. Cet extrait ne couvre pas le corridor Guillestre → Ceillac.

## Ce que le code fait

`RouteMath.footConstraints` envoie une seule contrainte supportée pour la marche hors mode route et pour le trail : `prefer importance=6`, valeur numérique. La course sur route continue d'exclure sentier, chemin et escalier (`banned`, autorisé). `RouteNetworkRank` classe les deux géométries déjà reçues : les deux corridors qui changent sont `FOOT_VARIANT_RANKED_FIRST`. `substitutes` reste faux. Le produit n'émet qu'une demande : la marche et le trail reçoivent directement la géométrie préférée, pas un classement après coup.

## Limite

Là où le graphe n'a pas d'autre continuité, la route reste. Importance 6 n'est pas un sentier prouvé, ni une ouverture, ni une difficulté. Aucun relief ni aucune durée n'a été ajouté.
