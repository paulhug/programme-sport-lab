# Contrat de raccord — boucle sportive de bout en bout (SportLoop) pour Cursor

> `SportLoop` (`engine-core/src/main/kotlin/com/programmesport/SportLoop.kt`, lab
> `mistral/sport-hardening-2027`) — assemblage des moteurs existants, AUCUN nouveau moteur.

## ⚠ FRONTIÈRE AVANT TOUT (sécurisation L-ML-06)

**`SportLoop` est un BANC de démonstration et de preuve — PAS un flux de production.**

- ❌ **NE PAS appeler `SportLoop.run` depuis l'application Android** pour exécuter une
  séance utilisateur. Le flux de production reste **Training2027 + SessionReducer +
  journal réel**, exactement comme aujourd'hui.
- ❌ Les activités/séries produites par `SportLoop.run` sont **SYNTHÉTIQUES** (source
  `SportLoop.SYNTHETIC_SOURCE` : « banc — données de démonstration, jamais utilisateur ») :
  ne jamais les écrire dans le journal utilisateur ni les interpréter comme ses réalisations.
- ✅ Usages légitimes : tests JVM (`SportLoopTest`), démonstration d'intégration,
  maquettes de vues avec données explicitement identifiées comme démonstration.
- ✅ Pour l'EXÉCUTION réelle d'une séance : conserver Training2027/SessionReducer.
  Pour l'AFFICHAGE de la trajectoire et des raisons : `Coach.build` (déjà consommé par
  les scènes Experience) reste l'API de production ; `SportLoop` ne fait que l'enchaîner.

## Si Cursor utilise SportLoop malgré tout (maquette/diagnostic uniquement)

Entrées : `pack`, `input` (journal réel en LECTURE SEULE), `tests`, `zone`, `turns`,
`startNow`, optionnels `interruptAt`/`abortAt`/`correctLoadTo`/`restDays`.

Sorties `LoopReport` — champ par champ :
- `turns[].proposed[]` : `CoachTrajectory` (séances, objectifs servis, `reasons`, priorité ≠ intensité) ;
- `turns[].executed?` : `stage` (dont `PAUSED`/`ABORTED`), `doneSets`/`plannedSets`/`completion?` (null = non calculable), `corrections`, `interruptions`, **`performedSession`** (true = réellement effectuée ; abandon sans série = commencée seulement), `deviationFr?` ;
- `turns[].qualities` : `Engine.replay` après enregistrement (lecture) ;
- `turns[].decisions[]` : `SportDecisions.SessionDecision` (causes, doses, digest de péremption) ;
- `turns[].loadAdvices[]` : conseil de charge fondé pour la prescription suivante ;
- `turns[].unknowns[]` : données manquantes DITES ;
- `summaryFr[]` : comptes distincts séances commencées / effectuées / abandonnées, aucune dette.

## Règles d'affichage

- Prévu / réalisé / inconnu : jamais confondus ; `completion == null` → « non calculable », jamais 0 % ;
- `ABORTED` : état final, afficher « abandonnée », aucun rattrapage (le moteur n'en crée pas) ;
- `performedSession == false` : séance commencée seulement — ne pas comptabiliser comme effectuée ;
- les libellés français (`reasons`, `deviationFr`, `summaryFr`) sont prêts — ne pas les réécrire ;
- aucune règle sportive dans le composable.

## Fixtures et contre-tests

`SportLoopTest` (lab) — 13 scénarios JVM : nominal 4 tours multi-objectifs, interrompue
(état PAUSED exact + effectuée), abandonnée (2 : immédiate = commencée-pas-effectuée ;
séries conservées), correction (convention charges externes), repos déclaré, test périmé
(refus du spécifique + notice « trop ancien »), import tardif (différence réelle de
qualités démontrée), objectif archivé, natation/club (contraintes : sans bassin aucune
séance swim ; avec bassin la trajectoire change), digest de péremption, données
synthétiques (source identifiable), vue interface. Données 100 % synthétiques.
