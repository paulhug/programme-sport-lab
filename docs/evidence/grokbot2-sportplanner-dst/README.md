# Preuves — correctif P1 heure civile / changement d'heure de SportPlanner

- Branche : `grokbot2/sportplanner-dst-fix` (laboratoire `paulhug/programme-sport-lab`)
- Base : `e6723468d2a4f09cd6f97594fe8530c761b0877b` (`vibe/free-run-goals-ef47ff`, PR #24, HEAD vérifié le 18/10/2026)
- Contexte : relais Codex `docs/evidence/codex/convergence-android-20261018/RELAIS-MISTRAL.md` (PR Android #106 à
  `cd425a95737c34c7a2990cdc692a62f3d9359cc5`, lu en lecture seule), reprise de la correction laissée orpheline par Mistral.
- Environnement : box Linux, OpenJDK 17.0.20.1, Gradle 9.6.0 (wrapper avec SHA), `--dependency-verification=strict`
  (`gradle/verification-metadata.xml`). Le mode hors ligne a échoué (cache incomplet pour le plugin Android), donc les dépendances ont été
  résolues en ligne avec une vérification stricte des sommes.

## Contre-épreuve : avant / après (exécutée contre `SportPlanner.plan`)

`SportPlannerDstTest` (17 tests) n'utilise que l'API antérieure au correctif. Il a été exécuté tel quel sur la source de base,
puis sur la correction.

| | Base `e672346` | Correctif |
|---|---|---|
| `SportPlannerDstTest` | **17 tests, 15 échecs** (`avant/`) | **17 tests, 0 échec** (`apres/`) |
| `SportPlannerCivilTimePolicyTest` | n/a (nouvelle API) | 8 tests, 0 échec |
| `SportPlannerTest` (historique) | 13 tests, 0 échec | 13 tests, 0 échec |

Exemples d'échecs observés sur la base (messages JUnit dans `avant/TEST-…xml`) :
- Cours hebdomadaire à 18:00 le dimanche 25/10/2026 : **17:00** obtenu. Le dimanche 28/03/2027 : **19:00** obtenu.
- Cours à 03:30 le 25/10/2026 : 02:30 obtenu. Ponctuel à 18:00 les deux dimanches : faux.
- Déplacement vers le 25/10 à 18:00 : **17:00** obtenu. Origine à 18:00 le 25/10, déplacée au 26/10 : origine à 17:00 obtenue. Cours du 28/03 à 18:00 déplacé à 19:30 le même jour : origine à 19:00 obtenue (première assertion en échec).
- Séance proposée « à 15:00 » le 25/10 : instant réel **14:00**. Une séance a même été placée à 15:30 réelles, **en chevauchement** d'un cours de 15:00 à 16:30.
- Fenêtre de 01:00 à 04:00 : 180 min obtenues au lieu de **240** (25/10) et **120** (28/03).
- Cours à Paris à 18:00 et cours à New York à 13:00 le 25/10 (même instant réel) : **conflit non détecté**.
- Cours déplacé : faux conflit sur le créneau quitté, vrai conflit sur le nouveau créneau manqué (jour ordinaire).
- Club à Auckland : l'occurrence du dimanche 18/10 à 21:00 à Paris, **déjà passée et hors horizon**, est exposée. Celle du 25/10 à 20:00 dans l'horizon est perdue.
- Heure ambiguë à 02:30 le 25/10 : **02:30 CEST choisie en silence**. Heure inexistante à 02:30 le 28/03 : **03:30 inventée en silence**.
Deux tests passaient déjà sur la base : la semaine ordinaire (préservation) et New York à 20:00, où le calcul était juste par hasard faute de transition à New York ce jour-là.

## Suites JVM complètes (tests exécutés)

`./gradlew --dependency-verification=strict :engine-core:test :domain-model:test :content:test`

| Module | Base | Correctif |
|---|---|---|
| engine-core | 1464 tests, 0 échec | 1489 tests, 0 échec (+25 nouveaux) |
| domain-model | 96, 0 échec | 96, 0 échec |
| content | 3, 0 échec | 3, 0 échec |

Ventilation séparée :
- **Tests exécutés** : JVM uniquement (JUnit 4), voir ci-dessus.
- **Compilation** : `:engine-core:compileKotlin :engine-core:compileTestKotlin --rerun-tasks` passe. Aucun nouvel avertissement Kotlin
  dans les fichiers touchés (seul l'avertissement `!!` préexistant de `SportPlannerTest.kt:243` subsiste).
- **Vérifications statiques** : le dépôt n'a ni lint, ni detekt, ni ktlint. Un `grep` confirme que `SportPlanner.kt` ne contient plus aucune
  addition `minuit + minutes`. Les `* 60_000L` restants sont des durées écoulées. `Model.kt` n'a pas de diff (aucune structure persistée modifiée).
- **Non exécuté** : `:sport-android-probe:test` (SDK Android absent du box ; le module ne référence pas SportPlanner), Robolectric,
  instrumentation, appareil, Galaxy. Aucun APK.

## Reprise

Pour reproduire : `git checkout e6723468 -- engine-core/src/main/kotlin/com/programmesport/SportPlanner.kt`, retirer temporairement `SportPlannerCivilTimePolicyTest.kt` (il utilise la nouvelle API), garder `SportPlannerDstTest.kt`, puis
`./gradlew --dependency-verification=strict :engine-core:test --tests 'com.programmesport.SportPlannerDstTest'` (15 échecs).
Restaurer ensuite le correctif (0 échec). Le contrat de portage est dans `docs/contracts/SPORTPLANNER-HEURE-CIVILE-PORTAGE-ANDROID.md`.
`HANDOFF.md` (lignée Mistral) n'est volontairement pas modifié, pour éviter des conflits avec la branche Sport propriétaire.
