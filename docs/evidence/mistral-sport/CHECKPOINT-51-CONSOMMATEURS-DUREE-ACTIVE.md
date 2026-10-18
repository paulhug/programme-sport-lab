# CHECKPOINT 51 — PROPAGER LES GARANTIES DE SPORT 50 AUX CONSOMMATEURS RESTANTS

Défaut corrigé : MultisportProgress.byDiscipline utilisait encore
`Activity.duration` brut pour les activités mono-discipline (risque de tendances
et volumes fondés sur un temps écoulé pauses comprises) ; CoachRecovery.review
comptait toute activité pertinente comme exposition sans examiner sa
qualification Sport 50.

## SHA et périmètre
- Base : `58a51731ab71507acc5ae2d9c1c6c35cdf4fbc3a` (Sport 50 vérifié).
- Branche indépendante `vibe/active-consumers-51-ef47ff`. Sport 48/49B/50 non
  retouchés (régression verte complète), aucune interface Android modifiée.

## Raccords livrés
1. **MultisportProgress.byDiscipline** (mono-discipline) : durée ADMISSIBLE
   (ActiveDuration.admissibleSeconds) — 60 min écoulées dont 20 de pauses avec
   40 mesurées comptent 40 min ; sorties REJECTED exclues des faits (consultables
   en journal, aucune tendance fabriquée) ; PAR_DEFAULT rétrocompatible exact ;
   phases multisport inchangées et distinctes (correction d'une phase sans
   toucher les autres, vérifié).
2. **CoachRecovery.review** : contre-épreuve — une sortie d'endurance REJECTED
   n'est pas une exposition démontrée (ne déclenche ni ne crédite une reprise) ;
   les activités prouvées par SÉRIES (musculation, phases multisport) gardent
   leur exposition (l'exposition y est dans les séries, pas dans une durée) ;
   les sorties admises et historiques restent des expositions légitimes.
3. **GoalProgress** : consomme MultisportProgress — le raccord amont garantit
   des progressions fondées uniquement sur des faits admissibles (vérifié).

## Tests — 1496 exécutés, 0 échec
`ActiveConsumersTest` (7 contre-épreuves : cas déterministe 60/20/40, DATA_GAPS
consultable sans tendance, rétrocompatibilité historique, phases distinctes avec
correction isolée, reprise créditée/décréditée selon le verdict, exposition par
séries intacte, GoalProgress sur faits admissibles) + régression complète
(`:engine-core:test :domain-model:test :content:test`).

## Contrat Work
`docs/contracts/SPORT51-CONSOMMATEURS-MISTRAL.md` — raccords décrits et
vérifiables par les tests listés ; invariants conservés.

## Limites
- Le verdict REJECTED reste une décision de RÉFÉRENCE : la sortie n'est ni
  supprimée ni modifiée dans le journal — elle n'entre simplement pas dans les
  calculs d'admissibilité.
- Les sports d'endurance concernés par la contre-épreuve CoachRecovery sont
  listés explicitement (run, bike, walk, swim, ruck, hike) ; un nouveau sport
  d'endurance devra y être ajouté.
