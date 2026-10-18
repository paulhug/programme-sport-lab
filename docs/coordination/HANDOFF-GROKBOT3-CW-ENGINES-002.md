# HANDOFF — Grok Bot 3 · CW-ENGINES-002 (causes typées des moteurs Sport)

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

## État
- [x] Base vérifiée, branche créée.
- [x] Matrice de non-régression `CwEngines002Scenarios` + enregistrement historique à la base
  (`engine-core/src/test/resources/cw-engines-002/golden-base-e6723468.txt.gz`, 2314 scénarios).
- [ ] Types `SportReasons` et émission à la source (4 moteurs).
- [ ] Prescriptions typées par étape.
- [ ] HYROX → chaîne (forme `ChainedPlan`).
- [ ] Points D (randonnée, continuité déclarée, occurrence/dose).
- [ ] Contrats Codex / Claude, PR.
