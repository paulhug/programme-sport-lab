# Preuves — déplacements entrant dans l'horizon et créneaux passés (limites §8 de #27)

- Branche : `grokbot2/sportplanner-horizon-past-slots`. Base : `0197fd07f7931dfbc8e5689aa5c4072e7514c7c4` (PR #27, vérifiée).
- Environnement : OpenJDK 17.0.20.1, Gradle 9.6.0, `--dependency-verification=strict`.

## Contre-épreuves (`SportPlannerHorizonPastSlotsTest`, 14 tests, exécutées contre `SportPlanner.plan`)

| | Base `0197fd0` | Branche |
|---|---|---|
| `SportPlannerHorizonPastSlotsTest` | **14 tests, 13 échecs** (`avant/`), reproduits une 2e fois sur un worktree propre | **14, 0 échec** (`apres/`) |
| `SportPlannerDstTest` + `SportPlannerCivilTimePolicyTest` (25 tests de #27, inchangés) | 25, 0 échec | 25, 0 échec |
| `SportPlannerTest` (historique) | 13, 0 échec | 13, 0 échec |

Les deux contre-épreuves principales échouent sur la base :
- **Déplacement depuis la semaine suivante** : le cours du 02/11 à 18:00 est déplacé au 01/11 à 10:00, avec un horizon de 14 jours. Sur la base, il est absent
  (`expected:<1> but was:<0>`).
- **Créneau passé** : à 17:10, le créneau de **15:00** était proposé.

Défaut lié : le déplacement exact (15:00) d'une origine ambiguë n'occupait pas son créneau, et une séance y était proposée.
Cas limites qui échouent aussi sur la base : changement de jour (une séance était proposée à 15:00 le jour même alors qu'il est 22:50), bord de
l'horizon, déplacement depuis la semaine précédente, club de New York pendant la transition US du 01/11, jour de transition du 25/10, cible ambiguë,
conflit masqué, doublon d'exceptions, cible passée conservée.
Seul cas déjà correct sur la base : engagement suspendu, validité dépassée ou mauvais jour (rien ne doit apparaître).

## Non-régression (tests exécutés)

`./gradlew --dependency-verification=strict :engine-core:test :domain-model:test :content:test` (voir `suites-jvm.txt`) :
- engine-core : 1489 tests sur la base, 1503 sur la branche (+14), 0 échec.
- domain-model : 96 tests, 0 échec.
- content : 3 tests, 0 échec.

- **Compilation** : `compileKotlin` et `compileTestKotlin --rerun-tasks` passent. Aucun nouvel avertissement (seul subsiste celui, préexistant,
  de `SportPlannerTest.kt:243`).
- **Vérifications statiques** : le dépôt n'a pas de linter. `git diff 0197fd0` est vide sur `CivilInstant.kt`, sur les deux tests DST et sur
  `domain-model` (aucune structure persistée modifiée).
- **Non exécuté** : `:sport-android-probe:test` (pas de SDK Android ; le module n'utilise pas SportPlanner), Robolectric, instrumentation, appareil.

Relais de portage : `docs/contracts/SPORTPLANNER-HORIZON-CRENEAUX-PASSES-RELAIS-CODEX.md`.
