# G46 — ce qui est clos, et ce qui ne l'est pas

17 octobre 2026. Code de durée `847f90a2db771c81fbc4766bbe2a223704f00577`. Code de réseau inchangé : `15d8b15ecab08b74e5a512d438eb3be7996a05d4`. Aucune nouvelle requête IGN, OSM ou BRouter.

`importance` 6 n'est pas un sentier, ni une autorisation, ni une praticabilité.

## Clos, avec preuve

| Cas | Nature | Preuve |
| --- | --- | --- |
| `prefer nature=sentier` ne renvoie aucun tracé | paramètre refusé par le service | GetCapabilities lu le 12/10/2026 : `nature` n'accepte que `banned`. HTTP 400. `docs/evidence/grok-outdoor/CHECKPOINT-3-IMPORTANCE6.md` |
| Marche et trail demandent une préférence acceptée | paramètre corrigé | `RouteMath.footConstraints` envoie `prefer importance=6`, valeur numérique. `IgnFootPreferenceTest` 3/3, rejoué le 17/10/2026 à 12:27 UTC |
| Ceillac, aller public : une autre géométrie existait et le plus court la laissait de côté | sélection | 7 406,4 m → 7 607,5 m. Voirie 2 817,8 m → 1 146,6 m. Sentier+chemin 3 634,2 m → 5 589,3 m. Fixture `ign-ceillac-oneway-importance6-2026-10-12.json`, Licence Ouverte 2.0 |
| Guillestre → Ceillac : même lecture | sélection | 12 558,1 m → 12 976,8 m. Voirie 11 656,3 m → 2 844,3 m. Sentier+chemin 467,0 m → 8 863,5 m. Fixture `ign-guillestre-ceillac-importance6-2026-10-12.json` |
| Le moteur ne fabrique pas de continuité | limite tenue | `RouteNetworkRank.substitutes` est faux. `FootCorridor` ne crée pas d'arête. Extrait OSM du village de Ceillac : `NO_OTHER_LINK` une fois les voies routières retirées |

Ces deux corridors sont des réponses du service, pas une garantie d'ouverture. Importance 6 inclut aussi escalier et piste cyclable.

## Non clos — refus explicite

| Cas | Nature | Décision |
| --- | --- | --- |
| Boucle Guillestre → Mont-Dauphin → Guillestre | connectivité du graphe source | 8 434,3 m, condensé `7997c3d4efc6`, identique avec ou sans la préférence. Interdire `route_a_1_chaussee` a répondu HTTP 404, sans corps. Il n'y a pas d'autre itinéraire à classer. On n'en cherche plus un en inventant un lien |
| Sentier parallèle hors du graphe BD TOPO | donnée source absente | Aucun fichier de ce dépôt ne le contient. Pas de nouveau téléchargement |
| Extrait OSM trop petit pour le corridor Guillestre → Ceillac | donnée insuffisante | ~400 × 450 m, ODbL, 11/10/2026. Il ne prouve ni l'absence ni la présence d'un sentier sur les 13 km |
| Carte, symboles, commandes superposées | présentation | Claude et Cursor. Pas ce dépôt |
| Écart visuel d'environ 200 m annoncé à 4 m | autre lot, G46-MAP-02 | `PositionFidelity` ne réécrit pas le GPS. Protocole : `docs/grok/POSITION-CURSOR.md`. Non rouvert ici |

## Durée et relief — autre défaut, corrigé à part

Ce n'est pas un défaut de graphe. Une course facile de 81 km et 4 588 m de D+ recevait 29 160 s, soit 6 min/km sur le plat. `RouteDuration` ne rend plus ce nombre. Détail : `docs/grok/OUTING-FIGURES-CURSOR.md`.

La marche sur un profil dense reste la règle déjà écrite : 4 km/h, plus 1 min par 10 m. Ceillac → lac Sainte-Anne, corpus public, passe encore. La course sur route et le vélo gardent leur repère, classé incertain parce qu'il ignore le relief.
