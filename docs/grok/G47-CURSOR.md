# Raccord Cursor — modifier, suivre, enregistrer

17 octobre 2026. Branche `grok/outdoor-finalisation-2027`. Code `6b4558fb3452009b042eed250b8682d6d39f1955`. Ne pas modifier cette branche. Ne pas créer un second moteur. Ne pas redessiner les écrans Claude. L-GK-18 reste le contrat de durée : ce document ne le remplace pas.

Ce SHA n'hérite d'aucun verdict d'audit. Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-6-G47.md`.

## Quel objet

| Question | Fonction | Ce que ce n'est pas |
| --- | --- | --- |
| La demande a-t-elle encore le tracé tenu ? | `ItineraryHold.status` | un nouveau calcul |
| Quel tracé montrer comme l'itinéraire demandé ? | `ItineraryHold.current` | `archivedPoints` |
| Un résultat réseau peut-il remplacer l'écran ? | `ItineraryHold.offer(result, token)` | `RouteFreshness.publishable` seul |
| Distance réellement enregistrée | `ActivityRecorder` / `FollowUp.recordedM` | `FollowUp.alongM` |
| Progression sur le parcours | `OutingCycle.followUp` | `CourseFollow` pour une boucle répétée, un croisement ou un aller-retour |
| Fichier GPX relu | `GpxExchange.intake` → `FileOnly` | une `RecordingSummary` |

`RouteWaypointEdits`, `RouteFreshness`, `RouteItinerary`, `CoursePlan`, `TrackAlignment`, `OutingStore`, `LiveGuidance` ne sont pas réécrits. `ItineraryHold` et `OutingCycle` les appellent.

## Modifier un itinéraire

Capturer `revision` au moment où le calcul part. Le repasser à `offer`.

`insert`, `remove`, `move`, `replace`, `setShape`, `setTravel`, `setOrigin` (au-delà de 5 m) et `cancel` incrémentent `revision`. `undo` aussi. Un jeton capturé avant est mort, même si l'empreinte redevient la même. `RouteFreshness.publishable` peut encore répondre oui : ne pas publier sans `offer`.

| `status()` | Afficher | Ne pas faire |
| --- | --- | --- |
| `CURRENT` | `current()` | lancer un calcul pour rien |
| `NEEDS_RECALC` | la demande, pas l'ancien trait | présenter `archivedPoints` comme le nouveau parcours |
| `RECALC_IMPOSSIBLE` | la demande refusée | tracer une droite entre les étapes |
| `IMPORTED_NOT_RECALCULABLE` | le fichier comme archive | remplacer sa géométrie, y compris par `offer` |
| `SOURCE_INSUFFICIENT` | l'absence de graphe déclarée par l'appelant | inventer une source ou un itinéraire |

`setSourceAvailable(false)` est une déclaration de l'appelant. Le hold n'interroge pas IGN ni BRouter.

`recalculable()` est faux pour un import, une demande refusée, ou une source absente.

Une géométrie routée déjà aller-retour se range dans `CoursePlan` en `LINK`. `OUT_AND_BACK` compte deux fois un chemin **déjà fourni**. Ne pas appliquer les deux.

`CIRCUIT`, `OUT_AND_BACK` et `ORDERED` sont des demandes. `RouteItinerary.points` ne devient pas le trait.

## Suivre une sortie

`OutingCycle.confirmDeparture` puis `start`. Le premier point GPS ne confirme pas le départ et ne démarre pas l'enregistrement. `LiveGuidance.WAITING_START` reste le guidage : ce n'est pas le bouton d'enregistrement.

`followUp()` :

- `recordedM` : mètres acceptés par l'enregistreur. Une pause, un `GAP` (> 30 s) ou un échantillon refusé n'en ajoute pas. La reprise ne relie pas le trou.
- `alongM` : position alignée par continuité (`TrackAlignment`), ou null hors tolérance.
- `coveredM` : partie observée dans l'ordre. Un raccourci et un trou n'y entrent pas.
- `skipped`, `signalGap`, `offRoute`, `ambiguous`, `backtrack` : signaux. Ils ne corrigent pas `recordedM`.
- `reachedEnd` : faux si l'extrémité n'est atteinte que par `SKIPPED` ou `SIGNAL_GAP`.

`PlanAlignment.view` répète la géométrie reçue. Deux morceaux à plus d'un mètre restent deux `segments`. Ne pas les relier à l'écran. `points` n'est pas le parcours complet quand `segments` a plusieurs tronçons.

`CourseFollow` ne termine plus le tour suivant parce que le départ et l'arrivée sont le même point, et un aller-retour rebrousse le chemin fourni. Pour une sortie réelle avec tours, croisement ou retour, lire `followUp`, pas `CourseFollow`.

## Enregistrer

`pause` / `resume` / `stop` / `save`. `exportGpx` après `stop`. `intake` relit le fichier : `realizedActivity` est faux. `FamilyLink.alreadyImported` évite un second import de la même empreinte. Altitude absente et heure absente restent absentes.

Fermeture inattendue : rejouer `restoreJournal`. Le journal brut conserve les échantillons. Un `GAP` ou un `PAUSED` casse l'ancre : la reprise ne compte pas la corde. `OutingStore.loadRecording` ne restaure pas la durée écoulée, l'allure ni le dénivelé du résumé. Ne pas les afficher comme mesurés après un simple `loadRecording`.

## Déjà acquis, à ne pas rouvrir

- Marche et trail : `importance=6`. Pas un sentier, pas une autorisation.
- Pas de raccord inventé. La boucle Guillestre–Mont-Dauphin n'a pas d'autre chemin dans la source déjà lue. Ne pas relancer la même recherche.
- Durée : `docs/grok/OUTING-FIGURES-CURSOR.md`. Ne pas afficher 29 160 s pour 81 km et 4 588 m de D+ en course facile.

## Non fait ici

Pas d'APK, pas de Release, pas de fusion, pas de Galaxy, pas d'instrumentation. Le graphe n'est pas interrogé par ce lot.
