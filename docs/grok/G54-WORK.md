# Raccord Work — roadbook outdoor

18 octobre 2026. Branche `grok/g54-roadbook`. Code `39244b14e31d2845e54781d7bdc16d57bf0b566e`. Parent `f2ab17333200aee5ec53be4f768bc667519a2c9a` (G53, PR #18). Cette branche ne reprend pas les annonces, les temps GPS, les variantes IGN, ni le classement des sentiers.

`OutdoorFacade` n'est pas modifié. `CONTRACT_VERSION` reste 9. Pas de second calculateur. Pas de second GPS. Pas de second curseur. Le roadbook lit une `RunningRoute` ou un `CoursePlan` déjà tenu, puis un `LiveGuidance.Update` déjà produit. Il n'écrit pas `ActivityStore`. Pas d'APK.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-14-G54.md`.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Ouvrir | `OutdoorUse.roadbook(route, kind, id)` | recalculer un itinéraire |
| Ouvrir depuis un plan | `OutdoorUse.roadbook(plan)` | relier les tronçons par une ligne droite ; `null` s'il n'y a pas de géométrie |
| Nommer un point | `declare`, `replace`, `remove` | modifier `RunningRoute` ou `CoursePlan` ; présenter l'annotation comme un commerce, une fontaine ou un refuge ouvert |
| Départ et allure | `depart(utcMillis)`, `effort(mode, m/s)`, `clearEffort()` | déduire le sport de l'allure ; prendre une vitesse vélo pour une marche |
| Fiche | `OutdoorUse.roadbookSheet(route, book, today)` | omettre `today` ; traiter la géométrie comme une carte |
| Pendant la sortie | `OutdoorUse.roadbookFollow(sheet).observe(update, atMs)` | confirmer une étape sur un saut, un raccourci ou une coupure ; recopier `movingM` dans le journal |
| Éditer sans perdre le constaté | reconstruire la fiche, puis `retarget(sheet)` | garder une confirmation dont le point a disparu ou dont la distance a bougé de plus de 15 m |
| Reprendre | `ResumeSnapshotStore.save(snapshot, cues, follow.snapshot())` puis `follow.restore(loadRoadbook())` | écrire une latitude dans `resume.json` ; si `loadRoadbook()` est null, inventer les franchissements |

Le roadbook prévu (noms, notes, coordonnées de rattachement) reste avec l'itinéraire que l'application détient déjà. `resume.json` ne garde que l'état confirmé : identifiants, distance sur le tracé, heures. Un ancien fichier sans clé `roadbook` reste lisible. `loadRoadbook()` vaut null. Aucune étape n'est alors marquée atteinte.

`toString()` d'un point masque la position. Codex ne journalise pas `Point.lat` ni `Point.lon`.

## Fiche

`RoadbookSheet.Sheet` porte les points, les tronçons, `trace`, `mapTiles`, `mapsFr` et `refusedFr`.

Chaque point déclaré dit : « Annotation personnelle. Aucune ressource de terrain n'a été vérifiée. » Le départ et l'arrivée du tracé, s'ils n'ont pas été déclarés dans la tolérance de rattachement, sont ajoutés comme extrémités. Ce ne sont pas des ressources.

Rattachement : `RouteIndex.locate`, 40 m par défaut, borné de 5 à 80 m. Au-delà, le point est hors tracé. L'écart, s'il est encore lisible à 2 km, est cité seulement pour dire que ce n'est pas un chemin. Aucun raccord n'est ajouté. Un point qui se projette en arrière du précédent de plus de 15 m casse l'ordre : le tronçon n'a pas de distance.

Chaque tronçon, quand les deux bouts sont sur le tracé et dans l'ordre :

- distance sur le parcours, puis cumulée, jusqu'au premier trou ;
- dénivelé positif et négatif par l'hystérésis de 3 m sur les altitudes brutes du profil, entre les deux distances ;
- temps seulement si l'allure est déclarée et de la même famille que la sortie ;
- pause si elle a une durée ; une pause sans durée arrête les heures suivantes ;
- heure d'arrivée = départ déclaré, plus les temps de marche déjà tenus, plus les pauses déjà tenues. Un maillon manquant arrête l'horloge. L'heure n'est pas inventée.

Familles : `BIKE` et `MTB` seulement avec `TravelMode.BIKE`. `RUN` seulement avec `RUN`. `WALK`, `HIKE`, `TRAIL`, `LONG_DISTANCE` seulement avec `WALK`. Sinon `NOT_CALCULABLE`, valeur nulle. Une vitesse de vélo n'est pas une durée de marche. Une allure de marche ou de course n'est pas une durée de vélo.

Marche : le temps n'est publié que si le relief du tronçon est `JUSTIFIED_ESTIMATE` (écarts d'altitude d'au plus 250 m, pas 2 km). Secondes = distance / allure + montée × 6. Le texte cite l'allure déclarée et 1 min par 10 m montés, puis rappelle que pauses, descente, terrain, météo et charge ne sont pas modélisés. Relief absent, lâche ou cassé : pas de durée de montagne. « Allure déclarée sur le plat » n'est pas une durée.

Vélo, famille respectée : distance / vitesse, `UNCERTAIN`, hors relief. Ce n'est pas une durée de marche ni de montagne.

Course, famille respectée : seulement si le relief est connu et la montée du tronçon est d'au plus 30 m. Au-delà, pas de durée. La règle de marche n'est pas appliquée.

Lumière : `SunlightWindows.dayWindow` au point rattaché et à l'heure prévue. Sans heure, le jour et la nuit ne sont pas conclus. La phrase rappelle : prévision astronomique seulement, ni visibilité, ni météo, ni sécurité en montagne.

Cartes : `OfflinePreparation.assess(route, today = today)`. La phrase sépare la géométrie sur l'appareil et les tuiles. L'une ne prouve pas l'autre. Aucun recalcul hors ligne n'est fait. Sans tuile, `MapTiles.NOT_INSTALLED`.

## Pendant la sortie

`RoadbookFollow.observe` lit `Update.alongM` et `Update.motion.span`.

| Span | Effet |
| --- | --- |
| `MEASURED` | une étape dont la distance est dans la fenêtre continue est confirmée, avec l'heure du fix |
| `STILL`, `ANCHOR` | pareil seulement si l'avance sur le tracé depuis la dernière confirmation est d'au plus 25 m |
| `GAP`, `JUMP`, `DISCONTINUOUS` | les étapes strictement dépassées sont non confirmées. L'heure constatée n'est pas inventée. Le curseur confirmé avance quand même |

`remainingFr` est la distance sur le tracé prévu jusqu'à la prochaine étape encore à venir. Ce n'est pas la distance du journal. L'écart d'horaire n'existe que si l'heure prévue et l'heure constatée existent toutes les deux. `balanceFr` compte confirmées, non confirmées et à venir, puis dit que le journal n'est pas modifié.

## Jeu d'essai

Synthétique. Polylignes et horloges posées dans le test. Aucune réponse IGN ou BRouter. Aucune trace de terrain.

`RoadbookTest` : randonnée d'environ 8 km avec relief, col, pause de 20 min puis 40 min, annotation « bouteille emportée », refuge imaginé hors tracé, vitesse vélo refusée comme durée de marche, progression jusqu'au col, saut qui dépasse la pause et le ravitaillement sans les confirmer, reprise du même état. Un second cas refuse une durée de montagne sans relief et un retour en arrière. Un troisième refuse de combler le trou entre deux tronçons d'un `CoursePlan`. Un quatrième rejoue l'état confirmé depuis `resume.json` sans latitude et sans marquer l'arrivée.

## Limites

- 32 points déclarés. Les identifiants `trace-start` et `trace-finish` sont réservés.
- La fiche exige la même clé de géométrie que le roadbook. Un autre tracé est refusé, pas recalculé.
- `accuracyM` n'est pas relu ici. Le span G52 décide. Une position déjà admise comme `MEASURED` peut confirmer l'étape.
- Un pas qui saute une étape sans span continu la laisse non confirmée, même si le curseur est plus loin.
- La descente n'entre pas dans le temps. Une allure plate ne devient pas une durée de montagne.
- Le lever et le coucher ne certifient ni la visibilité, ni la météo, ni la sécurité.
- Les tuiles ne sont pas téléchargées. La fiche dit seulement ce que `OfflinePreparation` constate.
- Pas une voix, pas une carte, pas un journal. Codex affiche la fiche et appelle `observe` avec l'`Update` déjà produit.
