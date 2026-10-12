# TRAÇABILITÉ DES ACTIVITÉS (L-ML-09)

**Date :** 13 octobre 2026 · **Base :** `68316e9` (L-ML-08, aucune réécriture).

## Défaut démontré avant correction

`SessionReducer.activity()` produisait TOUJOURS `state = COMPLETED`, y compris pour
une séance **abandonnée**. La séance abandonnée comptait alors comme « réalisée »
dans tous les moteurs : statistiques, compteurs de séances, profil, progression,
triage douleur, contexte assistant — seule une note libre (« Arrêtée : … ») la
distinguait, jamais lue par les consommateurs. Le banc SportLoop avait le même
défaut. La sécurisation L-ML-06 exigeait précisément que la séance abandonnée
« ne soit pas comptée comme réussie » : le modèle ne permettait pas de le tenir.

## Correction

1. **`ActivityState` étendu** (`domain-model/Model.kt`) :
   `PLANNED, PROPOSED, STARTED, COMPLETED, PARTIAL, ABANDONED, CANCELLED` —
   les 7 états de traçabilité demandés (prévu, proposé, commencé, réalisé,
   partiellement réalisé, abandonné, annulé).
2. **`Activity.corrected: Boolean = false`** (additif, sérialisation rétro-compatible :
   le JSON legacy sans le champ décode avec `false`, prouvé par test).
3. **Sémantique unique `ActivityFacts`** (`domain-model/ActivityFacts.kt`) :
   - `isCompleted` : compte comme séance réussie (COMPLETED seul) ;
   - `setsAreFacts` : les séries alimentent les volumes (COMPLETED + PARTIAL) ;
   - `isObserved` : ligne de journal réalisé/volumes (COMPLETED + PARTIAL) ;
   - `isIntent` : PLANNED + PROPOSED, jamais un fait.
   Une PARTIAL = abandon AVEC séries réelles : les séries restent des faits
   (volumes), la séance ne compte pas comme réussie. Une ABANDONED (sans série)
   n'alimente rien : aucun volume, aucune dette, aucun rattrapage.
4. **Producteurs** : `SessionReducer.activity()` (ABORTED+séries→PARTIAL,
   ABORTED→ABANDONED, sinon COMPLETED ; `corrected = corrections.isNotEmpty()`)
   ; banc SportLoop aligné sur le même contrat.
5. **Consommateurs migrés vers `ActivityFacts`** : ExerciseProgress,
   EnduranceProgress, MultisportProgress, ProgressionStates,
   LongDistanceCalibration, PainTriage, AthleteProfile, CapabilityStates,
   AssistantNotices, AssistantSelectedContext, AssistantOrchestrator,
   PersonalAnalysis, JournalLookup, SportHistory (volumes/observations),
   JournalScenes (libellés des 7 états, badge « corrigée »).

## Frontières

- `SportLoop` reste un banc de simulation : aucun flux de production ne l'appelle.
- Aucune activité existante ne change d'état : les producteurs historiques
  émettent COMPLETED/PLANNED/CANCELLED comme avant ; les nouveaux états ne
  proviennent que de la traçabilité réelle (abandon/correction).
- Aucun second moteur d'exécution.

## Tests (7 nouveaux, `ActivityTraceabilityTest`)

1. Terminée → COMPLETED, non corrigée.
2. Abandon avec séries → PARTIAL : séries comptées, séance pas réussie.
3. Abandon sans série → ABANDONED : rien compté.
4. Correction de série → `corrected=true`, état inchangé, réalisé remplacé.
5. Volumes : PARTIAL alimente les expositions pas les compteurs ; ABANDONED rien.
6. Journal : 7 libellés distincts ; PARTIAL tracée avec explication exacte.
7. Sérialisation : nouveaux états + `corrected` survivent au JSON ; JSON legacy
   décode avec COMPLETED/false (compatibilité Cursor).

## Exécution réelle

`./gradlew :domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test --rerun-tasks`
→ **1 586 tests, 0 échec, 0 erreur** (7 nouveaux + 1 579 hérités).
Module Android non exécuté (SDK absent) — validation Android/Galaxy reste à Cursor.

## Conséquences contrats

- `Activity` : +`corrected` (optionnel, défaut false), `ActivityState` +4 valeurs —
  **sérialisation rétro-compatible**, prouvé par test 7. Les consommateurs qui
  filtraient `COMPLETED` doivent décider : volumes → `ActivityFacts.setsAreFacts`,
  compteurs de séances → `isCompleted`, lignes de journal → `isObserved`.
- `PlannedVsActual.status` : +4 libellés (« Proposée », « Commencée »,
  « Partiellement réalisée », « Abandonnée »).

## Statut

**Qualification indépendante en attente.** Aucun verdict auto-attribué.
