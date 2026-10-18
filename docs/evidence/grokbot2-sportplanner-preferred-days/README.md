# Preuves — jours privilégiés par l'historique réalisé (P2)

- Branche : `grokbot2/sportplanner-preferred-days`. Base : `242401a9d71365a77a285488b99072c724b1c2f3` (PR #28, vérifiée).
- OpenJDK 17.0.20.1, Gradle 9.6.0, `--dependency-verification=strict`. Données **synthétiques** uniquement (`synthetic-*`).

## A. Capacités existantes vérifiées avant d'écrire du code

| Besoin | Capacité existante | Utilisée ? |
|---|---|---|
| Valeur actuelle après correction ou suppression | `Journal.visible` (dernière version par entité, suppressions retirées), donc `Input.activities` | oui (scénario S4 sur `Entry` canoniques) |
| Activité réalisée | `ActivityState.COMPLETED` (filtre commun à tout le moteur) | oui |
| Pertinence objectif ↔ activité | `CoachRecovery.relevant` (privée → `internal`) ; doublon `ProgressionStates.relevantToGoal` sans le rejet de durée | oui, la règle du Coach (la plus stricte) |
| GPX ou sortie sans preuve d'effort | `ActiveDuration.verdict == REJECTED`, déjà appliqué par `CoachRecovery.relevant` | oui |
| Estimé | `Origin.ESTIMATED` | oui (filtre) |
| En attente de revue, conflit | `ReviewState.TO_REVIEW`, `Activity.conflicts` | oui (filtres) |
| Préférence de jour existante | aucune : `preferredDays` renvoyait `emptyList()`, et la logique de sélection et la phrase de raison existaient déjà | sélection réutilisée telle quelle |

## B. Scénarios (`SportPlannerPreferredDaysTest`, API antérieure, exécutés tels quels sur la base puis sur la branche)

| # | Scénario | Base `242401a` | Branche |
|---|---|---|---|
| S1 | Mardi + jeudi réguliers sur 6 semaines → mardi | ÉCHEC (dimanche 15:00) | OK (mardi 17/11 15:00) |
| S2 | Une seule séance → aucune préférence | OK | OK |
| S3 | Activités prévues, annulées, estimées, à revoir, en conflit, GPX sans durée → ne comptent pas | OK | OK |
| S4 | Journal : corrections → valeur actuelle (mardi), suppressions ignorées | ÉCHEC (dimanche) | OK (mardi) |
| S5 | Activités non pertinentes (natation pour un objectif 5 km) | OK | OK |
| S6 | Longue interruption → aucune préférence, aucun rattrapage | OK | OK |
| S7 | Jours privilégiés pris par le club → repli, sans mention d'historique | OK | OK |
| S8 | Deux objectifs : aucun ajout, une séance par jour | ÉCHEC (course placée dimanche) | OK |
| S9 | Fuseau : lundi 21:00 à New York (= mardi à Paris) → lundi | ÉCHEC (dimanche) | OK (lundi 16/11) |
| S10 | Dimanche privilégié le 25/10/2026 (25 h) → 15:00 locale exacte | ÉCHEC (samedi 24/10) | OK |
| S11 | Créneaux passés d'un jour privilégié jamais proposés | ÉCHEC (mercredi 18/11) | OK (jeudi 19/11) |

**Base : 11 tests, 6 échecs** (reproduits sur un worktree propre). **Branche : 11, 0 échec.**
Les 5 scénarios déjà verts sur la base sont des gardes « ne pas inventer de préférence ». Ils fixent le comportement à conserver.

`SportPlannerPreferredDaysEvidenceTest` (nouvelle API, 11 tests, 0 échec) couvre :
- les données structurées exactes ;
- l'absence de données quand il n'y a pas de préférence ;
- le repli ;
- chaque seuil (moins de 4 séances, 3 sur 4, part d'un tiers à 3/10 et à 3/9, récence, deux séances le même jour) ;
- le refus du Coach ;
- les heures ambiguës ;
- la non-persistance et le déterminisme.

## C. Résultats

- **Tests exécutés (JVM, `--rerun-tasks`)** : engine-core 1525 (base 1503, +22), domain-model 96, content 3, **0 échec**.
- Les 25 tests DST (#27) et les 14 tests de #28 sont verts, avec un diff vide.
- **Compilation** : la recompilation complète (`--rerun-tasks`) passe. Aucun nouvel avertissement (seul subsiste `SportPlannerTest.kt:243`, préexistant).
- **Vérifications statiques** : le dépôt n'a pas de linter. Le diff est vide sur `CivilInstant.kt`, sur les tests de #27 et #28, et sur `domain-model`.
  Le diff total touche 2 fichiers de production.
- **Non exécuté** : `:sport-android-probe:test` (pas de SDK Android), Robolectric, instrumentation, appareil.

Contrat de portage : `docs/contracts/SPORTPLANNER-JOURS-PRIVILEGIES-PORTAGE-ANDROID.md`.
