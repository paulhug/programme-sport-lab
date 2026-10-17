# G46-MAP-01 — préférence de réseau, pas un second moteur

12 octobre 2026, suite le soir : `prefer` sur `nature=sentier` est rejeté par le service (HTTP 400). Ce n'est pas une préférence honorée. La demande qui change réellement certains tracés est `prefer importance=6`. Voir `docs/grok/G46-MAP-01-SUITE.md`. Le texte ci-dessous décrit le lot `5bafb27`, pas cette correction.

12 octobre 2026. Branche `grok/outdoor-finalisation-2027`. SHA métier `5bafb27f366c2f9781a5a2c29fde27311bb986c1`. JVM seulement.
Ce lot ne répond pas à l'écran Claude (ruban WC-G46-MAP-01 dans `docs/contracts/OUTDOOR-2027.md` §7). Il ne promet aucun itinéraire sûr et n'interdit pas les routes par principe.

Trois lectures, jamais confondues :

1. Le moteur demande une route alors qu'un sentier utilisable est déjà connu.
2. Les données ne prouvent pas que le sentier est utilisable.
3. Le plus court, ou la voirie, reste devant à cause d'une contrainte réelle du mode (détour, course sur route, vélo de route).

La géométrie reçue, la praticabilité indiquée et la sécurité ne sont pas la même chose. `route-safety-v2` n'est pas modifié.

## Ce qui était faux, et mesuré

La préférence trail envoyée à IGN était `prefer` sur `cpx_classement_administratif=chemin_rural`. Sur Guillestre → Mont-Dauphin → Guillestre (réponses enregistrées du 11 octobre 2026, Licence Ouverte), le tracé avec cette contrainte est identique au plus court sans contrainte : 8 434,3 m. La clé est un no-op sur ce corridor. Elle n'est plus envoyée.

`trailShare` comptait la route empierrée comme un sentier. `IgnOsmMatcher` classe déjà cette nature en voirie (piste / route), pas en sentier. La marche (`TravelMode.WALK`) partait sur la même URL que la course facile : aucune préférence de nature.

| Cas | Avant | Après | Lecture |
| --- | --- | --- | --- |
| Ceillac, aller simple public, 7 406,4 m | part « chemin » 0,620 en comptant 954,5 m de route empierrée | part sentier+chemin 0,491 ; voirie 2 817,8 m ; empierrée 954,5 m à part | la note « majorité de chemins non confirmée » s'affiche pour le trail |
| Guillestre, aller-retour enregistré | deux géométries identiques malgré `chemin_rural` | classées `IDENTICAL` ; voirie 2 932,2 m ; sentier+chemin 5 235,8 m ; empierrée 266,2 m ; part 0,621 | la préférence n'a pas produit un autre tracé |
| Ceillac village, extrait OSM `ceillac-2026-10-11.json` | — | nœuds 2225837214 → 7726457440, voies 234955711, 237240697, 316793524 exclues : `NO_OTHER_LINK` | la continuité prouvée dans cet extrait est la route, pas un sentier parallèle |
| Variante synthétique, mêmes extrémités | — | 2 000 m de route contre 2 400 m de sentier : sentier présenté d'abord ; 4 000 m : détour trop long | présentation seulement, `substitutes` reste faux |

Le chemin OSM 212770316 (surface dirt, pas de `foot`) touche la route de Sainte-Anne à un nœud. Ce n'est pas un parallèle : la proximité ne relie pas deux voies. L'appartenance à une relation de randonnée n'est pas un accès.

## Ce qui change dans le moteur existant

`RouteMath.footConstraints` :

- vélo : aucune contrainte IGN (les profils BRouter `fastbike-verylowtraffic` / `trekking` restent ceux de `BicycleRoutes`) ;
- course ou marche `ROAD` : `banned` sur nature `sentier`, `chemin`, `escalier` ;
- `TRAIL`, ou marche qui n'est pas `ROAD` : `prefer` nature `sentier` et nature `chemin`, routes non exclues ;
- course `EASY`, `HILLS`, `INTERVALS`, `SHUTTLE` : aucune contrainte, pour que les URL enregistrées restent rejouables.

L'optimisation reste `shortest`. `prefer` est une préférence molle : le service peut renvoyer une route. La note de parse le dit. Une nature inconnue ne devient pas un sentier. Un accès vide n'est ni libre ni interdit.

`RouteNetworkRank` classe des variantes déjà calculées. Il ne crée pas de géométrie. `Report.substitutes` est toujours faux. Plafonds de présentation, pas de sécurité : gain de part sentier+chemin 0,10 ; détour 35 % ou 400 m ; extrémités à 50 m. La route empierrée et `track` sont du gravier, pas du sentier. `escalier` / `steps` ne comptent pas comme sentier.

`FootCorridor.probe` est un témoin sur un extrait OSM déjà en mémoire. `footway|pedestrian|steps` est ouvert sauf `foot`/`access` = `no|private`. `path|track|bridleway` n'est prouvé qu'avec `foot=yes|designated|permissive`. Sinon le lien est non prouvé, ou restreint si l'interdiction est écrite. Aucune géométrie à suivre n'est rendue.

## Ce qui n'est pas démontré

- Aucune nouvelle réponse IGN pour l'URL `prefer` nature sentier/chemin. Rejouer cette URL sans corps enregistré est `Unreachable`. L'ancien tracé n'est pas une réponse à la nouvelle demande.
- Pas d'extrait OSM du corridor Guillestre → Mont-Dauphin. Un sentier parallèle meilleur n'y est pas prouvé (problème 2, plus une préférence qui ne changeait rien).
- Dans le village de Ceillac, l'extrait ne prouve pas d'alternative à la Route de Sainte-Anne. Rester sur la route n'est pas une erreur du moteur sur ce tronçon.
- `docs/source/platform/RouteService.kt` est un instantané Work, non compilé ici. Son `sorted` classe encore par `trailShare` brut. Ce n'est pas le classeur de ce lot.
- Pas d'appel IGN, BRouter ou OSM en direct. Pas de Galaxy. Pas de téléphone. La difficulté technique d'un sentier n'est pas évaluée : la source ne la donne pas.
