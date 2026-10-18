# Raccord Work — annonces de guidage

18 octobre 2026. Branche `grok/g53-annonces-guidage`. Code `798355748ce96c6767d8c206bb0208beacf1fff9`. Parent `30bdfc55d40fe33cdcde9927e98948c202c1c377` (G52, PR #16). Cette branche ne reprend pas les temps GPS, les variantes IGN, ni le classement des sentiers.

`OutdoorFacade` n'est pas modifié. `CONTRACT_VERSION` reste 9. Pas de second GPS. Pas de second curseur. `CourseCues` lit un `LiveGuidance.Update` déjà produit. `ActivityRecorder` n'est pas réécrit. Pas d'APK. Pas de synthèse vocale, pas de vibreur : Codex les raccorde.

Preuve : `docs/evidence/grok-outdoor/CHECKPOINT-13-G53.md`.

## Appeler

| Besoin | Appel | Ne pas faire |
| --- | --- | --- |
| Ouvrir les annonces | `OutdoorUse.guidanceCues(guidance)` puis `start()` | parler à chaque position à partir de `Update.next` seul |
| Entendre | `CourseCues.hear(update, accuracyM)` | inventer une rue, un sens, une intersection, un chemin de retour |
| Arrêter | `CourseCues.stop()` | relire les annonces déjà faites |
| Pause sur le parcours | `LiveGuidance.hold()`, puis le `hear` du fix suivant | compter cette pause comme du mouvement (G52) |
| Reprendre après un processus tué | `LiveGuidance.restore` et `guidanceCues(g, store.loadCues())` | recréer une session vide si l'instantané d'annonces existe |
| Persister | `ResumeSnapshotStore.save(snapshot, cues.snapshot())` | y écrire une coordonnée ou le texte déjà dit |
| Arrivée et mètres | `Update.eta`, `Update.motion` | les recalculer dans la phrase ; recopier `movingM` dans l'activité |

`start()` est le lancement volontaire. Sans lui, `hear` reste vide. La phrase « Guidage lancé » part au premier fix sur le parcours, pas avant : une position encore hors du tracé ne dit pas qu'on le suit.

`hear` renvoie **zéro ou une** annonce. `quietFr` dit pourquoi, seulement quand il n'y a rien à dire. Codex lit `textFr`. Il ne reconstruit pas une phrase à partir de `maneuver`.

## Quand ça parle

| Situation | Phrase | Priorité | Canaux |
| --- | --- | --- | --- |
| Premier fix sur le parcours | « Guidage lancé. Suivez l'itinéraire. » | normale | écran, voix |
| Virage à moins de 150 m, au-dessus de 30 m | « Dans N mètres, tournez à gauche. » (le verbe vient de l'angle déjà mesuré) | normale | écran, voix, `TICK` |
| À 30 m ou moins, précision ≤ 20 m et écart au fil ≤ 30 m | « Tournez à gauche maintenant. » | haute | écran, voix, `CONFIRM` |
| Étape à moins de 300 m | « Prochaine étape à N mètres. » Le libellé n'est ajouté que s'il est déjà dans la manœuvre | normale | écran, voix, `TICK` |
| Alerte `WAYPOINT_REACHED` | « Étape atteinte. » ou « Étape {libellé}. » | haute | écran, voix, `CONFIRM` |
| Alerte `OFF_ROUTE` | « Vous vous éloignez du parcours. » | critique | écran, voix, `WARN` |
| `BACK_ON_ROUTE` ou `REJOINED` | « Vous avez retrouvé votre itinéraire. » | haute | écran, voix, `CONFIRM` |
| Tronçon non relié à moins de 150 m | « Le tronçon suivant n'est pas relié. Aucun chemin n'est inventé. » | haute | écran, voix |
| Alerte `PAUSED` | « Guidage en pause. » | haute | écran, voix |
| Alerte `RESUMED` | « Guidage repris. » | haute | écran, voix |
| Arrivée à moins de 150 m | « Arrivée dans N mètres. » | normale | écran, voix, `TICK` |
| `FINISHED` | « Vous êtes arrivé. » | critique | écran, voix, `ARRIVE` |
| `stop()` | « Guidage arrêté. » puis silence | haute | écran, voix |
| Précision > 20 m dans la zone « maintenant », ou écart au fil > 30 m, ou précision > 35 m dans la zone d'approche | « Position trop imprécise pour annoncer la manœuvre. » une fois. Pas de flèche | haute | écran, voix |

N est la distance du fix, arrondie à 10 m. Elle n'est pas réécrite tant qu'on reste dans la zone : la clé est déjà dite.

Ordre si plusieurs choses sont vraies en même temps : arrivée, écart, retour, pause, reprise, étape atteinte, tronçon coupé, incertitude, maintenant, approche, départ. Une alerte perdante attend la position suivante. Les virages déjà dépassés ne sont pas mis en file.

Hors parcours, aucune manœuvre. `ReturnToStart` reste sur l'`Update` pour l'écran. Il n'est pas lu comme un itinéraire de remplacement. La ligne droite n'est pas un chemin.

Une position refusée (`FIX_IGNORED_*`) ne déclenche rien et ne consomme pas la prochaine annonce.

## Ce qui ne change pas

`Update.eta` reste `MEASURED` ou `PLANNED_SPEED`, ou null avec `etaWhyNotFr`. `Update.motion` reste la lecture G52. `alongM` reste le curseur. Une coupure, une immobilité ou un saut ne deviennent pas une vitesse dans la phrase : la phrase ne porte pas l'heure d'arrivée.

Boucle, demi-tour, croisement : la manœuvre annoncée est `Update.next`, déjà choisie par la progression. Un second passage a une autre distance `atM`. La clé inclut cette distance. On ne rattache pas l'annonce au premier passage.

## Instantané

`CourseCues.Snapshot` garde `started`, `stopped`, les clés déjà dites et `alongM`. Pas de latitude, pas de texte. `ResumeSnapshotStore.save(snapshot, cues)` les met dans `resume.json`, clé `cues`. Un ancien fichier sans cette clé reste lisible : `loadCues()` vaut null. `load()` du guidage ne change pas. À l'arrivée, le fichier est purgé comme avant.

Sans clés d'annonces, `guidanceCues` sur un guidage déjà en pause appelle `continueFrom` : le départ n'est pas redit, les manœuvres déjà dépassées non plus. La fenêtre encore devant peut être dite une fois.

## Jeu d'essai

Synthétique. Polylignes et horloges posées dans le test. Aucune réponse IGN ou BRouter. Aucune trace de terrain.

`CourseCuesTest` couvre le silence avant le lancement, l'arrêt, l'approche dite une fois, la précision insuffisante, l'écart latéral, la position refusée, la ligne droite, le tronçon coupé, le demi-tour, deux tours d'un carré, deux alertes sur le même fix, la reprise JSON, et une sortie complète : départ, deux virages, étape Fontaine, écart, retour, pause, reprise, arrivée. Un test séparé vérifie que l'allure mesurée G52 est toujours `MEASURED` et n'est pas remplacée.

`LiveGuidanceTest` 14/14 reste vert.

## Limites

- Une seule phrase par position. La seconde alerte du même fix attend la position d'après.
- Le pas qui saute toute la fenêtre des 30 m peut ne pas dire « maintenant » pour une manœuvre déjà dépassée.
- `accuracyM` null est traité comme utilisable. Work doit passer la précision du fix.
- Le plafond d'imprécision (20 m / 35 m) et les distances 150 / 300 / 30 sont ceux de cette session, pas une nouvelle règle de `LiveGuidance`.
- `hold` parle au fix suivant. `stop` parle tout de suite.
- Pas de nom de rue. Un libellé d'étape n'est répété que s'il est dans la manœuvre.
- Pas une voix, pas un retour haptique joué, pas une carte. Codex et Experience font ce raccord.
- Pas une sortie réelle.

## Hors de cette question

Réseau, recalcul, MapLibre, enregistrement, variantes IGN, classement des sentiers, APK.
