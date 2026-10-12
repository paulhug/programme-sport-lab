# HANDOFF — FINALISATION UI MISTRAL LAB → Cursor (après Mistral Audit)

## Références exactes

- Dépôt : `paulhug/programme-sport-lab` · Branche : `mistral/sport-hardening-2027`
- SHA de ce lot : voir `git log -1` (commits R2/R4/R5/R7/R15/R23/R25/R27/R28 + R1)
- PR du lab : #6 · Kit appliqué : `docs/design/DESIGN-UX-HANDOFF-2027.md` v1.1,
  Claude, SHA `637c6d5` (branche `claude/youthful-faraday-jfif52`) — lu intégralement,
  §12 respecté, signatures des composants vérifiées contre `Forms.kt` réel.
- Contrainte : le sandbox ne pousse pas vers `paulhug/programme-sport` — les écrans
  sont des **patchs isolés** dans `docs/ui-deliverables/` du lab.

## Instructions de raccordement (par écran)

Chaque écran est `internal fun <Nom>2027(scene, callbacks…)` : aucun accès `AppModel`,
aucune règle sportive, jetons uniquement. Raccords :

1. **Journal2027** (R23) — `JournalScenes.journal(input, now, zone)` ;
   `onOpen(activityId)` ouvre l'activité réelle. Destination : `adaptive/Journal2027.kt`.
2. **DataManagement2027** (R27) — `DataGuardScenes.backupStatus(lastVerify,
   lastBackupAt, entries, now, zone)` ; restauration : `restoreReview(DataGuard.restorePlan(backup, local, now), now, zone)` ;
   effacement : `eraseRequest(DataGuard.erasePlan(entity, entries, now))`. Les actions
   (`onBackup/onVerify/onRestore/onErase`) appellent `DataGuard`/`EncryptedBackup`
   existants — le reçu s'affiche APRÈS effet réel.
3. **Consents2027** (R28) — `DataGuardScenes.consents(états du journal)` ;
   `onToggle` écrit dans le journal (l'écran n'écrit jamais directement).
4. **GoalForm2027** (R2) — `GoalFormScenes.runForm/exerciseForm(pack, draft, now, zone)` ;
   à la soumission, l'hôte enregistre le `Goal` via le flux existant puis affiche
   `GoalFormScenes.receipt(goal, zone, now)` APRÈS l'écriture réelle.
5. **Equipment2027** (R7) — `EquipmentScenes.equipment(pack, input)` ; `onEdit` ouvre
   le flux d'inventaire existant.
6. **Sources2027** (R15) — `SourcesScenes.sources(ConnectorRegistry.all, consented, zone)` ;
   `onOpenConsent` ouvre le consentement (R28).
7. **RunTestScenes** (R4/R5) — fiche protocole avant chrono (`protocol(pack, id)`),
   résultat après enregistrement (`result(pack, test, zone)`), zones FC en séance
   (`hrZones(maxHrMeasured)` — teinte Cardio côté écran, plage chiffrée + mot).
   Le chrono plein écran : variant du modèle « Séance vivante » (§9 du kit).
8. **Trajectory2027** (R1) — scene `TrajectoryScene` EXISTANTE de Claude via
   `TrajectoryExplainer.of(CoachDecisions.of(Coach.build(...), now, zone), …)` ;
   `onOpenPlan` ouvre l'aperçu de séance existant, `onPendingAction` ouvre l'action
   (`PendingAction` de la scène), jamais d'action d'effort sur signal d'alerte.

## Tests à exécuter (JVM — sandbox Mistral sans JDK/Gradle)

```
./gradlew :engine-core:test --tests "com.programmesport.JournalScenesTest" \
  --tests "com.programmesport.DataGuardScenesTest" \
  --tests "com.programmesport.GoalFormScenesTest" \
  --tests "com.programmesport.EquipmentSourcesScenesTest" \
  --tests "com.programmesport.RunTestScenesTest"
./gradlew :engine-core:test        # non-régression complète
```
Banc desktop (`compose-check.sh types/journeys/render 360dp×200% + sombre) : sur TA
base (RV-11 : reprendre `tools/v2` de la référence). Robolectric/ART/Galaxy : toi.

## Points à vérifier par Cursor

- Signatures : j'ai vérifié `Field`/`Choose`/`FormDialog` contre `Forms.kt` à `637c6d5`
  — revalider à ton HEAD (les composants évoluent avec le kit).
- `SportIcons.history/equipment/training` : noms utilisés dans les patchs — ajuster aux
  icônes réelles si différent.
- Les écrans n'ajoutent AUCUN paramètre aux composants partagés (aucune modification
  d'hôte requise de la part de Claude/Work).

## Décisions Claude attendues (écrans NON commencés, §14.2)

D1 (R8/R9 partition), D2 (R14 douleur), D4 (R17 une main), D5 (R19 calendrier).
Arbitrages mineurs soumis : position des badges R25, ordre des sections du journal,
raccord du chrono R4.
