# Raccord Work — pertinence sentier, chemin, route

18 octobre 2026. Branche `grok/g50-pertinence-sentier`. Code `5d360ca2c9c079a686b6e94d1820d0addd697f50`. Parent `50a70b138c669512699ecaf0592ea51582c1270b` (PR #9). Cette branche ne déplace pas `grok/g49-chaine-portable` ni `grok/outdoor-finalisation-2027`. PR brouillon, non fusionnée. Pas d'APK. Pas la Preview 0.48.

Ce SHA n'hérite d'aucun verdict. Il ne remplace pas G47 `6b4558fb3452009b042eed250b8682d6d39f1955`, G48 `34ef9bac97463df57afb0164596f0a2a3ae6a68e`, ni G49 `fedf3ae7c0e6829b8ddfecf8a31e69c3900f35ba`. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-10-G50.md`.

`OutdoorFacade` n'est pas modifié. `CONTRACT_VERSION` reste 9. Pas de second moteur : `RouteNetworkRank` lit des tracés déjà calculés, `RouteDuration` et `OutdoorUse.plan` ne sont pas recalculés ici.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Un tracé déjà parsé, marche ou trail | `OutdoorUse.ground(route)` | intituler « sentier » si `sentierLeads` est faux |
| Plusieurs géométries déjà reçues | `OutdoorUse.network(variantes, travel, mode)` | lire `order` seul ; lire `case`, `relevance` et `sentierLeads` |
| Distance, dénivelé, durée | `OutdoorUse.plan` | les déduire de `ground` : cette lecture ne les calcule pas |
| Demande IGN | `RouteMath.routeUrl` inchangée | renvoyer `prefer` sur `nature` ; l'importance 6 n'est pas un sentier |

`Report.substitutes` reste faux. Aucune géométrie n'est créée.

## Ce que les mots veulent dire

Seuils d'affichage, pas des seuils de sécurité. La nature connue doit couvrir au moins 80 % de la distance, comme `trailShare`.

| `Relevance` | Fait démontré | Affichage |
| --- | --- | --- |
| `SENTIER_LEADING` | le libellé `sentier` est strictement la nature la plus longue | dire les mètres de sentier **et** la voirie restante. Ce n'est pas un sentier continu |
| `CHEMIN_LEADING` | `chemin` le plus long | dire chemin. Ne pas dire sentier |
| `CARRIAGE_LEADING` | route carrossable la plus longue (`Route à 1 chaussée`, `Route à 2 chaussées`, ou `highway` OSM de voirie) | ne pas présenter ce tracé comme un sentier de montagne |
| `GRAVEL_LEADING` | `Route empierrée` ou `track` | ni sentier ni chemin |
| `STEPS_LEADING` | escalier | l'importance 6 peut être un escalier |
| `UNSPECIFIED_FOOT_LEADING` | `path`, `footway` ou `pedestrian` | la source ne distingue pas sentier et chemin |
| `TIED` | deux natures à égalité | ne pas trancher |
| `NATURE_UNKNOWN` | moins de 80 % renseigné, ou nature absente | ne rien conclure |
| `NOT_THIS_QUESTION` | course sur route, vélo, course facile, côtes, intervalles, navette | ne pas poser la question du sentier de montagne |

`sentierLeads` n'est vrai que pour `SENTIER_LEADING` sans mètre d'accès restreint indiqué. Un accès vide n'est pas un accès libre. `Libre` n'est pas restreint.

`WayClass.FOOT` reste sentier + chemin + voie non distinguée. `trailShare` ne change pas de définition. Le classement, lui, ne compte plus le chemin comme un sentier.

Pour la marche et le trail, si le gain de part de sentier atteint 10 % et que le détour reste sous le plafond déjà publié (35 % ou 400 m), la variante la plus à sentier passe devant. Si cette variante n'a pas le sentier comme nature la plus longue, le cas est `CHEMIN_NOT_SENTIER` ou `NOT_A_MOUNTAIN_TRAIL`, pas `FOOT_VARIANT_RANKED_FIRST`.

L'importance 6 n'est pas modifiée dans l'URL. Elle ne garantit pas un sentier. Les routes ne sont pas interdites.

La difficulté technique n'est pas vérifiée. Aucune cote n'est inventée.

## Réponses déjà enregistrées

Fichiers du 12 octobre 2026, non modifiés. Les mètres sont les sommes des `distance` de pas dont la `nature` est celle indiquée.

| Fichier | Distance | Sentier | Chemin | Voirie | Lecture |
| --- | --- | --- | --- | --- | --- |
| `ign-guillestre-ceillac-shortest-2026-10-12.json` | 12 558,1 m | 185,4 m | 281,6 m | > 11 000 m | `CARRIAGE_LEADING`, pas un sentier |
| `ign-guillestre-ceillac-importance6-2026-10-12.json` | 12 976,8 m | 7 027,0 m | 1 836,5 m | 2 844,3 m | `SENTIER_LEADING`, voirie restante dite, pas un sentier continu |
| `ign-ceillac-oneway-public.json` | 7 406,4 m | 2 103,8 m | 1 530,4 m | 2 817,8 m | une seule géométrie, `CARRIAGE_LEADING` |
| `ign-guillestre-montdauphin-aller-retour.json` | 8 434,3 m | 3 693,4 m | 1 542,4 m | 2 932,2 m | tracé identique avec l'autre réponse. Le sentier mène, la préférence n'a pas créé d'autre géométrie |

Guillestre → Ceillac : `OutdoorUse.network` met `importance 6` devant `plus court`, cas `FOOT_VARIANT_RANKED_FIRST`, `sentierLeads` vrai, `substitutes` faux. Le plus court seul n'est pas un sentier.

## Hors de cette question

- La fiche synthétique 81 km et 4 588 m de D+ en course facile reste sans durée (`NOT_CALCULABLE`). `ground` sur cette fiche de course facile est `NOT_THIS_QUESTION`.
- run52, 7 956 m, sans attributs de nature dans l'objet relu : `NATURE_UNKNOWN`. La distance et le D+ de `plan` ne changent pas. Le nom du lieu n'est pas une nature de voie.
- Le vélo long (`brouter-public-long-loop.json`, plus de 200 km) reste `NOT_THIS_QUESTION`. Sa durée reste `UNCERTAIN`.
- Boucles, étapes, aller-retour, GPX : non modifiés.

## Jeux synthétiques, déclarés comme tels

Dans `RouteNetworkRankTest`, les mètres ne viennent d'aucun fournisseur :

- 2 000 m de chemin contre 2 300 m de sentier : le sentier passe devant.
- 2 000 m de route contre 2 400 m de chemin : cas `CHEMIN_NOT_SENTIER`.
- 2 000 m de route contre 1 800 m de route + 500 m de sentier : cas `NOT_A_MOUNTAIN_TRAIL`.
- Escalier majoritaire : `STEPS_LEADING`. `path` OSM seul : `UNSPECIFIED_FOOT_LEADING`. Nature absente : `NATURE_UNKNOWN`.

## Encore ouvert

Pas d'appareil, pas d'émulateur, pas de MapLibre, pas d'appel IGN ou BRouter nouveau. Une demande que le service ne peut pas garantir continue d'échouer chez le contrôleur, pas ici.
