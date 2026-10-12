# L-ML-11 — Fidélité statistique du journal : une séance partielle n'est jamais une séance terminée

- Identifiant : L-ML-11
- Date : 2026-10-13
- Agent : Mistral Lab
- Famille : 13 Analyse (journal, statistiques) + écran candidat R23
- Fonctionnalité ou anomalie : correction des défauts M1 et M2 (constats de Claude, L-CL-13, PR #42 du dépôt produit) — les agrégats de `SportHistory` et le titre de `JournalScenes` comptaient une séance PARTIAL comme une séance terminée ; examen et correction des constats M3–M6 sur le candidat `docs/ui-deliverables/ActivityJournal2027.kt`.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : mistral/sport-hardening-2027
- SHA : voir `git log -1` (ce lot)
- PR : #6 (lab)
- Dépendances : lab `525746d` (L-ML-08/09/10, qualifié cycle 10) — ce lot en est le descendant direct ; constats M1–M6 de `docs/cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md` (Claude, L-CL-13, SHA `b688db1`, kit v1.9).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/SportHistory.kt` | compteurs de séances terminées (Volume, WeekVolume, comparePeriods) + nouveau champ `partialSessions` |
| `engine-core/src/main/kotlin/com/programmesport/JournalScenes.kt` | titre « N réalisées » sur COMPLETED seul + ligne « M partielles » explicite |
| `engine-core/src/main/kotlin/com/programmesport/AssistantSportBridges.kt` | fait assistant : « terminée(s) » + partielles dites à part |
| `docs/ui-deliverables/ActivityJournal2027.kt` | candidat R23 corrigé (M3–M6, signatures du kit v1.9) |
| `engine-core/src/test/kotlin/com/programmesport/JournalFidelityPartialSessionsTest.kt` | contre-épreuve (7 tests) |

## Reproduction (tests ROUGES avant correction, sur le code qualifié 525746d)

Cas minimal reproduit : une COMPLETED (strength, séries réelles), une PARTIAL avec séries réelles (run, 30 min effectuées), une ABANDONED sans réalisation (run, il y a 2 semaines), sur 3 semaines et une comparaison 21 jours.

`JournalFidelityPartialSessionsTest` écrit PUIS exécuté AVANT correction — 4 échecs démontrés :

| Test | Constat rouge sur 525746d |
| --- | --- |
| M1 global/par sport | `global.sessions = 2` (COMPLETED + PARTIAL) au lieu de 1 ; `run.sessions = 1` au lieu de 0 |
| M1 weeklyVolumes | semaine courante `sessions = 2` au lieu de 1 |
| M1 comparaison de périodes | `currentSessions = 2` au lieu de 1 |
| M2 JournalScenes | titre « 2 activités réalisées sur la période » présentant la PARTIAL comme réalisée |

Cause racine : `SportHistory.realizedActivities` inclut correctement COMPLETED ∪ PARTIAL (observations), mais `volume()` posait `sessions = rows.size`, `weeklyVolumes` comptait `rows.size`, `comparePeriods` comptait `current.size`/`previous.size` — aucun de ces agrégats n'imposait le prédicat `ActivityFacts.isCompleted`. L-ML-10 testait le prédicat mais pas les agrégats de `SportHistory.report` : il manquait la contre-épreuve.

## Correction

- `SportHistory.Volume.sessions` = `rows.count { ActivityFacts.isCompleted(it) }` — seules les COMPLETED sont des séances terminées.
- Nouveau champ `SportHistory.Volume.partialSessions` (défaut `0`, rétro-compatible) : les PARTIAL restent visibles et comptées à part.
- `WeekVolume.sessions` = COMPLETED de la semaine ; nouveau `WeekVolume.partialSessions` (défaut `0`).
- `PeriodComparison.currentSessions`/`previousSessions` = COMPLETED des fenêtres.
- Les VOLUMES (durées, distances, séries, tonnages, records) restent calculés sur COMPLETED ∪ PARTIAL : les séries réellement effectuées d'une séance partielle ne sont jamais perdues (invariant L-ML-09 conservé, `ActivityFacts` inchangé — pas un seul mot de `domain-model/src/main/kotlin/com/programmesport/ActivityFacts.kt` modifié).
- `JournalScenes.journal` : le titre « N activités réalisées » repose sur `sessions` (COMPLETED) ; si des partielles existent, une ligne dédiée les dit : « M séance(s) partiellement réalisée(s) : faits conservés (séries, volumes), non comptée(s) comme terminée(s) ».
- `AssistantSportBridges.journalFacts` : « N séance(s) terminée(s) » + partielles dites à part.
- ABANDONED sans réalisation : exclue par `realizedActivities` (isObserved) — ne contribue ni aux séances ni aux volumes, comportement inchangé et désormais prouvé par test.

## Examen M3–M6 (constats de Claude sur le candidat R23)

Vérifiés contre le kit v1.9 à `b688db1` (`DESIGN-UX-HANDOFF-2027.md`, `DesignSystem.kt`, `SportIcons.kt`, `MainActivity.kt` du dépôt produit, branche `claude/youthful-faraday-jfif52`) :

| # | Constat de Claude | Vérification | Statut |
| --- | --- | --- | --- |
| M3 | `ListRow(title=, supporting=, badge=)`, `EmptyState(phrase=)`, `SportIcons.history` inexistants | confirmé : signatures réelles `ListRow(glyph, title, subtitle, modifier, icon, onClick)`, `EmptyState(icon, title, body, actionLabel, onAction)`, `SportIcons.Archive` (aucun `history`) | défaut du CANDIDAT, corrigé dans le lab |
| M4 | `LazyColumn` dans `Page` déjà défilante | confirmé : `Page` est `verticalScroll(scrollState)` — un `LazyColumn` imbriqué lève une exception de mesure | défaut du CANDIDAT, corrigé (forEach dans la colonne) |
| M5 | badges de provenance/correction invisibles | confirmé : `row.badges` n'était jamais lu ; `stateFr` apparaissait deux fois | défaut du CANDIDAT, corrigé (badges R25 toujours dits sous la ligne) |
| M6 | écran vide sans action | confirmé : `EmptyState` sans `actionLabel`/`onAction` | défaut du CANDIDAT, corrigé (action « Enregistrer une activité », raccord `onRecordActivity`) |

Distinguo demandé par la mission : ces quatre défauts résident dans le FICHIER CANDIDAT du lab (`docs/ui-deliverables/ActivityJournal2027.kt`, patch isolé, jamais compilé dans l'application). Ce ne sont PAS des régressions intégrées : le contrat d'intégration (`docs/ui-deliverables/R23-JOURNAL-CONTRAT-INTEGRATION.md`) documente déjà que la compilation Compose/Android est à la charge de Cursor. La correction rend le candidat conforme aux signatures réelles du kit v1.9 (vérifiées ligne par ligne) sans créer de second design system et sans toucher la branche de Claude. Le candidat reste non compilé côté lab (pas d'environnement Compose/Android dans ce sandbox — invariant de transport documenté).

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `JournalFidelityPartialSessionsTest` (7 : M1 global/sport, faits PARTIAL conservés, semaines, comparaison, M2 titre, records, compatibilité COMPLETED seules) | oui | oui, AVANT correction (rouge : 4 échecs) PUIS après | 7 / 7 vert |
| Non-régression ciblée : `SportHistoryTest`, `JournalScenesTest`, `ActivityTraceabilityTest`, `SportLoopTest` | hérités | oui | verts |
| Non-régression `:engine-core:test` complète | hérités | oui | 1 469 / 1 469, 0 échec |
| Non-régression `:domain-model:test` + `:content:test` (modèle sérializable inchangé) | hérités | oui | 99 / 99, 0 échec |
| Compilation du candidat R23 (Compose/Android) | — | non exécuté (sandbox sans Android) | à Cursor, contre le kit v1.9 à jour |

Commande : `JAVA_HOME=<jdk17> ./gradlew :engine-core:test :domain-model:test :content:test` — environnement : JDK 17 Temurin, Gradle 9.6. Les tests complets n'ont PAS été relancés sur les modules non concernés (map-v2, route-*, outdoor), conformément à la contrainte mémoire documentée.

## Compatibilité et garanties conservées

- **Historique immuable** : le lot qualifié `525746d` n'est pas réécrit ; ce lot en est un descendant, il n'hérite d'aucun verdict du cycle 10.
- **`ActivityFacts` inchangé** : sémantique unique L-ML-09 préservée mot pour mot (`isCompleted`, `setsAreFacts`, `isObserved`, `isIntent`).
- **Nouveaux champs** : `Volume.partialSessions` et `WeekVolume.partialSessions` ont des valeurs par défaut Kotlin (`0`) — les constructions positionnelles existantes (tests, sauvegardes, imports, consommateurs Android) compilent sans modification ; les données sérialisées ne sont pas concernées (ces agrégats sont calculés, jamais stockés).
- **Sauvegardes/imports** : `EncryptedBackup`, `ActivityFusion`, `SessionReducer` non modifiés ; les 6 contre-tests de compatibilité L-ML-10 restent verts (inclus dans les 1 469).
- **Effet sur les statistiques existantes** : pour un journal sans séance PARTIAL, tous les compteurs sont inchangés (prouvé par le test de compatibilité). Pour un journal contenant des PARTIAL, les compteurs de séances BAISSENT (c'est la correction : ils surestimaient), les volumes ne changent pas.
- **Interfaces consommatrices** : `JournalScenes` (R23), `AssistantSportBridges` (assistant) mis à jour ; `AssistantSelectedContext` comptait déjà via `isObserved` avec distinction explicite réalisées/non réalisées — inchangé, correct.

## Statut d'audit

non audité — **transmission indépendante demandée à Mistral Audit** (la qualification du cycle 10 sur `525746d` ne couvre pas ce SHA).

## Prochaine action

- Mistral Audit : qualifier L-ML-11 (rejeu : tests rouges ci-dessus puis `./gradlew :engine-core:test`).
- Cursor : contrat de reprise différentiel minimal ci-dessous.
