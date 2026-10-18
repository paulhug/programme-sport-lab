# Raccord Work — mouvement mesuré du guidage

18 octobre 2026. Branche `grok/g52-mesures-guidage`. Code `7a6c6a5d6bce6cee08cdf79b7284545da443955f`. Parent `417dac210f0ab40a269198387213b499179598a6` (G51, PR #14). Cette branche ne refait pas les variantes IGN, le classement des sentiers, ni l'enregistreur.

`OutdoorFacade` n'est pas modifié. `CONTRACT_VERSION` reste 9. Pas de second GPS. Pas de second curseur. `CourseFollow` ne porte pas d'horloge : il n'est pas appelé ici. `ActivityRecorder` n'est pas réécrit. Pas d'APK.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-12-G52.md`.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Lire le mouvement après une position | `LiveGuidance.feed` puis `Update.motion` ou `motion()` | additionner le temps entre deux fixes ; traiter `alongM` comme des mètres parcourus |
| Pause demandée | `LiveGuidance.hold` | compter le temps jusqu'à l'ancienne alerte des 60 s |
| Reprendre après un processus tué | `LiveGuidance.restore` | créditer l'écart entre `lastTimeMs` et la position suivante |
| Estimer l'arrivée | `Update.eta` ou `OutdoorUse.guidanceArrival` | mélanger l'allure mesurée et l'allure prévue ; inventer une vitesse si `eta` est null |
| Mètres du journal | `OutdoorUse.activity` / `ActivityRecorder` | recopier `motion.movingM` dans l'activité |

`Update.movingM` et `Update.movingS` sont la même lecture que `motion`. `alongM` reste la position sur le parcours. Il peut avancer après une coupure. Ce n'est pas la distance mesurée.

## Ce qui est mesuré

`GuidanceMotion` décide. Les bornes reprennent l'enregistreur, sans nouvelle physiologie.

| Borne | Valeur | Effet |
| --- | --- | --- |
| Silence | plus de 30 s | `GAP`, comme `SampleUse.GAP`. Ni le temps ni la distance retrouvée |
| Coupure encore courte | 30 s inclus | comptée si le pas est admissible |
| Plancher | 3 m et 0,4 m/s | en dessous, le pas n'est pas flushé seul |
| Arrêt tenu | 8 s sans cette vitesse et sans 3 m | le temps est écarté, il n'est pas collé au pas suivant |
| Plafond | `Options.maxSpeedMps`, 30 m/s par défaut | au-dessus, `JUMP`. Ni temps ni distance |
| Arrivée mesurée | 500 m et 120 s | `EtaSource.MEASURED` |
| Arrivée prévue | `plannedSpeedMps` seulement si la mesure ne suffit pas | `EtaSource.PLANNED_SPEED` |

Une vitesse déjà mesurée reste utilisable après une coupure. La distance de la coupure n'entre pas dans cette vitesse. S'il n'y a ni mesure suffisante ni allure prévue, `eta` est null et `etaWhyNotFr` dit pourquoi.

## Lectures

| `Span` | Fait | Distance |
| --- | --- | --- |
| `MEASURED` | intervalle continu, vitesse admissible | comptée avec sa durée |
| `STILL` | pas de déplacement démontré, y compris avant l'alerte de pause | non comptée |
| `GAP` | silence trop long | `recoveredUnmeasuredM`, pas `movingM` |
| `JUMP` | au-dessus du plafond | idem |
| `DISCONTINUOUS` | hors parcours, ou retour ailleurs que la continuité | la corde n'est pas parcourue |
| `ANCHOR` | première position, reprise, ancre cassée par `hold` ou `restore` | l'intervalle précédent n'est pas mesuré |

`mountainTrail` n'est pas cette question. `sentierLeads` ne change pas.

## Instantané

`Snapshot` gagne `recoveredUnmeasuredM` et `gapCount`, avec défaut 0. Un ancien `resume.json` sans ces clés reste lisible. `restore` casse l'ancre : le trou de processus n'est pas du mouvement, même s'il dure deux secondes.

## Jeu d'essai

Synthétique. Aucune coordonnée de terrain, aucune réponse IGN ou BRouter.

`GuidanceMotionTest` pose des mètres et des horloges. `LiveGuidanceMotionTest` pose des polylignes. Ils couvrent l'arrêt avant la pause, la pause détectée, la pause demandée, la coupure courte, les cinq minutes, le saut, la précision refusée, le retour après un écart, l'aller-retour, la boucle, la restauration et les deux sources d'arrivée.

`LiveGuidanceTest` 14/14 reste vert : le curseur, les manœuvres et l'allure prévue ne sont pas un second moteur.

## Limites

- Un arrêt de moins de 8 s, collé à un déplacement, reste dans le même seau.
- Le pas qui chevauche `hold`, `restore` ou un retour hors continuité n'est pas découpé. Il n'est pas mesuré.
- Sous 3 m et 0,4 m/s, ces mètres ne vont ni dans `movingM` ni dans `recoveredUnmeasuredM`.
- Le plafond de 30 m/s est celui du guidage, pas une allure de marche.
- Un demi-tour sur une ligne qui n'est pas un aller-retour géométrisé peut recompter la portion refaite. L'aller-retour et la boucle suivent le curseur.
- `ActivityRecorder` ne ré-ancre pas après un `GAP`. Ce lot ne le change pas. Le guidage, lui, mesure à nouveau les pas d'après.
- Pas une trace GPS réelle. Pas une heure d'arrivée sur le terrain.

## Hors de cette question

Réseau, cycle de vie Android, MapLibre, enregistrement, variantes IGN, classement des sentiers, APK.
