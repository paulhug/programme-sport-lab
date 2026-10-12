# Checkpoint 1 (Mistral SPORT) — Build lab reproductible et suites vertes

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Session Mistral.

## Contexte de reprise

Erreur de coordination corrigée : la session avait reçu le prompt Grok Outdoor et travaillé sur
`grok/outdoor-2027` (2 commits publiés : `a588f00`, `b176c31`, non annulés, arbitrage
propriétaire). Travail local préservé dans `rescue/mistral-wrong-branch-2026-10-11` (poussée).
Retour sur `mistral/sport-2027`, HEAD local `334b444` = `origin/mistral/sport-2027`, upstream
configuré, arbre propre. Push toujours visé `origin HEAD:refs/heads/mistral/sport-2027`.

## Résultat

Six modules Kotlin/JVM, JDK 17 (Temurin 17.0.9+9), Gradle 9.6.0 officiel,
`--dependency-verification=strict`. Correctif minimal identique à celui validé sur l'autre
branche : un seul hash JAR (`error_prone_annotations-2.27.0.jar`) régénéré dans
`gradle/verification-metadata.xml` ; aucune désactivation de vérification.

| Module | Tests | Échecs |
| --- | ---: | ---: |
| domain-model | 96 | 0 |
| content | 3 | 0 |
| engine-core | 1031 | 0 |
| **Total (modules SPORT)** | **1130** | **0** |

Tests JVM de développement uniquement — aucune équivalence Android/Galaxy.

## Étape suivante

Phase A du mandat : cartographie courte des contrats remplis et des parcours incomplets dans
`Coach`, `RunningPrograms`, `GoalPrograms`, `GoalProgress`, `SessionReducer`, puis
développement substantiel (Phase B).
