# HANDOFF — Grok Bot 3 · CW-ENGINES-002 (causes typées des moteurs Sport)

> Suite : consolidation canonique → `docs/coordination/HANDOFF-GROKBOT3-SPORT-CANONICAL.md`.

**Point de reprise.** Mis à jour à chaque commit de la branche `grokbot3/cw-engines-002-typed-reasons`.

## Identité, base, frontières
- Dépôt : `paulhug/programme-sport-lab` ; branche exclusive : `grokbot3/cw-engines-002-typed-reasons`.
- Base : `e6723468d2a4f09cd6f97594fe8530c761b0877b` (HEAD réel de `vibe/free-run-goals-ef47ff`, PR #24, vérifié
  le 18/10/2026 23:25 heure de Paris = HEAD historique annoncé). Justification : PR #24 est la dernière source Sport
  qualifiée ; elle contient intégralement `4244cb1` (PR #22, `vibe/sport-reception-ef47ff`, aucun commit propre à #22
  au-delà de `4244cb1`).
- Demande : `paulhug/programme-sport`, branche `claude/youthful-faraday-jfif52` (`06429c10`), seul emplacement où existent
  `docs/contracts/CONVERGENCE-EXPERIENCE-20261018.md` (§3.8 CV-MOTEURS-1) et `docs/contracts/CLAUDE-WORK-RELAYS.md`
  (CW-ENGINES-002, « À TRANSMETTRE ») ; absents de `main` (`b468ff3e`).
- Interdits respectés : `SportPlanner.kt`, ses tests et contrats horaires (Grok Bot 2) non touchés ; aucune autre branche
  modifiée ; aucune fusion, APK, Release, secret. Pas d'émulateur : builds/tests JVM uniquement.

## Environnement reproductible
- JDK 17 (`/home/box/tools/jdk17`), Gradle 9.6.0 (`/home/box/tools/gradle-9.6.0`), en ligne (le mode `--offline`
  échoue : dépendances AGP absentes du cache).
- `gradle :engine-core:test` à la base : **1464 tests, 0 échec** (150 classes), 58 s.

## État (livré)
- [x] Base vérifiée, branche créée.
- [x] Matrice de non-régression `CwEngines002Scenarios` + sortie historique enregistrée à la base
  (`engine-core/src/test/resources/cw-engines-002/golden-base-e6723468.txt.gz`, 2314 scénarios).
- [x] `SportReasons` (77 codes, faits, alternatives) émis à la source dans les 4 moteurs ; API `explain` / `proposeExplained`.
- [x] `StepPrescriptions` : rôle, effort, type, dose, allure et sa base, charge et convention, charge portée.
- [x] `HyroxChain` (forme `ChainedPlan`, validée contre `ChainedSession.kt` verbatim) ; `HyroxPrograms.eligibility`.
- [x] Points D : `MultisportOnDemand.volumeReference`, `RunSessionsOnDemand.longRunGate`, `CoachRecovery.relevance/occurrences`,
  `SessionDurations.compare`.
- [x] Défauts a, b, c, d, f corrigés (commit séparé, écarts nommés dans `CwEngines002GoldenTest.Corrections`).
- [x] Contrat : `docs/contracts/CW-ENGINES-002-TYPED-REASONS.md` ; preuves : `docs/evidence/cw-engines-002/`.
- [x] Code final testé : `02fe9a6d199ef08e447ff82310bc4b6ba3f199e8` (les commits suivants ne touchent que `docs/`).
- [x] PR **brouillon** indépendante, non fusionnée, ouverte le 19/10/2026 (la tentative précédente du 18/10 n'avait
  créé aucune PR : formulaire non validé). PR **#30** : https://github.com/paulhug/programme-sport-lab/pull/30 (brouillon, base `vibe/free-run-goals-ef47ff`).

## Reprise
- Relancer : `gradle :engine-core:test` (attendu : 1484 tests, 0 échec, dont 20 tests CW-ENGINES-002).
- Ne **jamais** réenregistrer le golden (`CWENGINES_RECORD=true`) hors de la base `e6723468` : c'est la preuve historique.
- Laissé à d'autres : libellés finaux (Claude, dont FirstAssessment « non strictes déclarées ») ; intégration Android et
  sérialisation (Codex) ; toute modification de règle (continuité de la sortie longue, durées) = décision produit.
