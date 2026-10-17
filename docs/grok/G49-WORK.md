# Raccord Work — chaîne G47/G48

17 octobre 2026. Branche `grok/g49-chaine-portable`. Code `eb81e3a8db500c511a81ef56142df550c33fac31`. Base `d5c3f0d3b2730ddcbe3687cb676b8de731df9ba5`. Ne pas modifier `grok/outdoor-finalisation-2027`. Ne pas intégrer ce module dans la Preview 0.48. Ne pas produire d'APK pour ce lot.

Ce SHA n'hérite d'aucun verdict. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-8-G49.md`.

Les fichiers `G47-CURSOR.md` et `G48-CURSOR.md` décrivent encore le comportement. Le destinataire de l'assemblage est Work.

## Qui décide

| Question | Appel | Ce que ce n'est pas |
| --- | --- | --- |
| Le contrôleur a-t-il un résultat publiable ? | `OutingChain.offer(result, token)` | un calcul fait ici |
| Quel tracé est courant ? | `hold.current()` | `archivedPoints` |
| Que manque-t-il hors ligne ? | `OutingChain.assess` | un routage hors ligne |
| Enregistrer | `OutingCycle` après `confirmDeparture` | un GPS ouvert par cette chaîne |
| Reprendre les mesures | `OutingStore.recover` | `loadRecording().elapsedMs` |
| Relire un GPX | `GpxExchange.intake` | une activité réalisée |

`offer` reçoit le tracé du contrôleur produit. Cette chaîne n'appelle ni IGN ni BRouter. Elle ne remplace pas `RouteController`.

## Scénario démontré

`OutingChainScript.run` enchaîne, sur le run52 déjà fourni et le vélo `brouter-public-long-loop.json` :

1. Le tracé reçu est publié avec son jeton.
2. Déplacer une étape vers un autre point **déjà sur ce tracé** retire le parcours courant. Aucun nouveau tracé n'est calculé.
3. L'ancien jeton est refusé. Le même tracé est aussi refusé tant que la demande ne correspond plus.
4. Annuler l'édition rend le même tracé courant. `cancel` tue le jeton en vol sans le remplacer.
5. Le départ est confirmé avant `start`. Le recorder est encore `IDLE`.
6. Des positions du premier tronçon sont enregistrées. Un écart de 45 s est `GAP` et n'ajoute pas de mètres. Une position pendant la pause est `PAUSED` et n'ajoute pas de mètres.
7. Fermer et rouvrir le magasin garde l'identifiant, la distance et le journal.
8. L'export GPX relu est `FileOnly`. `realizedActivity` est faux. Un `RunningRoute` construit depuis ce fichier est `IMPORTED_NOT_RECALCULABLE`.
9. Monaco au zoom 14 ne couvre ni le run52 ni le vélo. Le badge reste éteint. Le recalcul reste `NEEDS_NETWORK`.

L'alignement n'a pas marqué `SIGNAL_GAP` : le point suivant reste sur le trait. L'absence de kilomètres vient du recorder, pas d'un raccourci détecté.

Les deux tronçons run52 restent séparés (`PlanAlignment`, 2 segments). Une boucle répétée quatre fois n'est vérifiée qu'une fois pour les tuiles.

## Reprise des mesures

| Grandeur | Source | Si elle manque |
| --- | --- | --- |
| Distance, temps de marche | fichier du résumé | non recalculés |
| Durée écoulée | marques `START` et `STOP` | null, jamais 0 affiché comme mesure |
| Vitesse moyenne, allure | quotient des deux valeurs du fichier, même règle que `ActivityRecorder` | null si le fichier ne les détermine pas |
| Vitesse instantanée | absente du journal | toujours inconnue |
| Dénivelé | rejeu des échantillons seulement s'il retrouve la même distance et le même temps de marche | null si une pause sans échantillon marqué rend le rejeu plus long |

`loadRecording` n'est pas modifié : `elapsedMs` y vaut 0 parce que le résumé ne stocke pas l'horloge. Ne pas l'afficher.

## Dépendances de compilation

La chaîne est dans `osm-topology-lab`. Ce module déclare :

- `api` `domain-model`
- `implementation` `engine-core` (`ItineraryHold`, `OfflineCoverage`, `RouteMath`)
- `api` `route-safety-v2` (le module, pas un appel de la chaîne)
- `implementation` `map-v2` (`TrackAlignment` est dans le labo ; map-v2 est une dépendance du module)
- `implementation` `route-export-v2` (le module, pas un appel de la chaîne)

`engine-core`, `map-v2`, `route-safety-v2` et `route-export-v2` dépendent de `domain-model`. `route-safety-v2` et `route-export-v2` dépendent de `map-v2`.

`outdoor-android-probe` est une bibliothèque Android, pas une application. Il dépend déjà de ces modules. Le test `OutingChainProbeTest` tourne en Robolectric SDK 34. Il n'ajoute pas de permission.

Aucun de ces fichiers n'est `RouteController`, `AppModel` ou MapLibre.

## Déjà là, ajouté, encore à faire

| Déjà dans le produit | Ajouté dans ce lot | Encore à la charge de Work |
| --- | --- | --- |
| Contrôleur, publication, écran, MapLibre, permissions, service | `OutingChain`, `OutingChainScript`, `RecordingRecovery`, marques | Brancher l'écran sur `offer`, `assess`, `recover` |
| Preview 0.48 sans ce module | Test Robolectric de la chaîne | Décider la prochaine Preview, pas la 0.48 |
| Téléchargement de tuiles côté service déjà existant | Liste des tuiles manquantes, sans téléchargement | Lancer le téléchargement seulement sur action de la personne |
| GPS du téléphone | Aucune position demandée ici | Consentement, permission, pas de trace de fond |

Le badge carte, les licences et l'absence de routage hors ligne restent ceux de G48. Ne pas afficher « carte prête » si `announceMapReady` est faux. Ne pas présenter Monaco comme la carte du run52 ou du vélo.
