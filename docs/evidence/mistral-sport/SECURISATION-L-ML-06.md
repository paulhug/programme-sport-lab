# SÉCURISATION L-ML-06 — frontière banc/production et vérifications fonctionnelles

**Date :** 12 octobre 2026 · **Base :** `3d87993` (aucune réécriture, corrections ciblées).

## Anomalies réellement reproduites et corrigées

1. **Contradiction contrat/rapport (confirmée par lecture)** :
   `BOUCLE-SPORTIVE-RACCORD-ANDROID.md` suggérait « Appeler SportLoop.run » alors que le
   rapport dit banc de démonstration. **Corrigé** : le contrat porte désormais un
   avertissement de frontière en tête (NE PAS appeler depuis Android pour une séance
   utilisateur ; flux de production = Training2027 + SessionReducer ; activités
   synthétiques jamais interprétables comme réalisations utilisateur, source
   `SportLoop.SYNTHETIC_SOURCE` identifiable dans toute sortie).
2. **Séance abandonnée : séries réellement effectuées perdues des volumes (confirmée par
   lecture du code)** : l'abandon produisait une Activity `CANCELLED` → les séries
   RÉELLEMENT validées avant l'abandon n'alimentaient AUCUN volume (faits perdus).
   **Corrigé** : l'activité reste `COMPLETED` (seules les séries émises par le réducteur
   sont enregistrées — aucune fiction), et la distinction séance effectuée vs
   commencée/abandonnée est portée par le nouveau champ `performedSession`
   (abandon sans série = commencée, pas effectuée ; interrompue avec réalisé = effectuée).
3. **Comptage non discriminant (confirmée)** : le résumé ne distinguait pas séances
   commencées / réellement effectuées / abandonnées. **Corrigé** : `summaryFr` compte les
   trois séparément.

## Assertions trop permissives remplacées par des tests discriminants

- Test ancien périmé : exigeait « refus OU avertissement » de façon permissive →
  **désormais** : (a) aucune séance course SPÉCIFIQUE sans test valide (le spécifique est
  refusé), (b) la notice « trop ancien / repère récent nécessaire » présente, (c)
  l'easyPlan avoue l'absence de référence mesurée dans ses raisons.
- Import tardif : « qualités non vides » (permissif) → **désormais** : les qualités
  DIFFÈRENT réellement avec/sans l'import (différence démontrée, pas juste présence).
- Natation/club : « toute séance a ses raisons » (trop faible) → **désormais** : sans
  bassin confirmé, AUCUNE séance de natation (contrainte planifiée, pas un nom), et avec
  bassin la trajectoire CHANGE (la contrainte pilote la planification).
- Interrompue : état exact `PAUSED` exigé + `performedSession == true`.
- Abandonnée : `performedSession == false` quand aucune série (commencée seulement),
  comptée « 1 abandonnée » dans le résumé.
- Nouveau test : données synthétiques toujours identifiables (source du banc).

## Tests exécutés (JVM, JDK Temurin 17.0.9+9, Gradle 9.6.0, --no-daemon)

`./gradlew :engine-core:test :domain-model:test :content:test` → **1 527 tests, 0 échec**.
Nouveaux/durcis : `SportLoopTest` 13 scénarios (11 d'origine dont 5 assertions durcies +
2 nouveaux abandon/efforcée et synthétique). Hérités rejoués verts — aucune régression.

## Ce qui N'est PAS changé

Moteurs de production (Coach, SessionReducer, Engine, SportHistory, Progression,
SportDecisions) : aucune modification ; les corrections sont dans `SportLoop` (banc) et
les tests. L-ML-06 n'est pas réécrit : corrections ciblées uniquement.

## Limites

- SportLoop reste un banc : les tests prouvent la boucle sur données synthétiques ;
  la validation Android/Galaxy reste à Cursor.
