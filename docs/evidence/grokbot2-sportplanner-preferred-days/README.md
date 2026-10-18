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

## B. Les 10 scénarios du propriétaire (`SportPlannerPreferredDaysTest`, API antérieure, exécutés tels quels sur la base puis sur la branche)

| Propriétaire | Test(s) | Base `242401a` | Branche |
|---|---|---|---|
| 1. Historique suffisant et cohérent → préférence appliquée | S1 | ÉCHEC (dimanche 15:00) | OK (mardi 17/11 15:00) |
| 2. Séance unique isolée → pas d'habitude | S2 | OK | OK |
| 3. AUCUN historique → comportement identique à avant | S3 (plan attendu figé = sortie de la base ; plan identique avec un historique uniquement non admissible ou non pertinent) | OK | OK |
| 4. Cours du club sur le jour habituel → autre créneau libre | S4a (cours de 15:00 à 16:30 le mardi → mardi 16:30) | ÉCHEC (dimanche 15:00) | OK |
|  | S4b (mardi et jeudi entièrement pris → repli, sans mention d'historique) | OK | OK |
| 5. Plusieurs objectifs simultanés → pas de doublon ni de séance en plus | S5 | ÉCHEC (course dimanche) | OK |
| 6. Activité corrigée, supprimée ou non admissible → préférence recalculée | S6a (non admissibles) | OK | OK |
|  | S6b (journal : corrigées, supprimées) | ÉCHEC (dimanche) | OK (mardi) |
|  | S6c (non pertinentes) | OK | OK |
| 7. Longue interruption → reprise prudente, sans dette | S7 | OK | OK |
| 8. Horizon de 14 jours traversant un changement d'heure → heures exactes | S8a (14 jours, du 19/10 au 01/11, cours et propositions exacts, séance privilégiée le 25/10 à 15:00) | ÉCHEC (lundi 19/10) | OK |
|  | S8b (dimanche du 25/10, horizon de 7 jours) | ÉCHEC (samedi 24/10) | OK |
| 9. Deux calculs avec les mêmes données → déterministe | S9 (y compris journal dans l'ordre inverse) | OK | OK |
| 10. Aucune séance admissible → refus explicite, rien d'inventé | S10a (horizon entièrement pris) | OK | OK |
|  | S10b (seuls des créneaux passés restent → la raison doit dire « déjà passés ») | **ÉCHEC** (raison fausse : « les engagements couvrent les disponibilités ») | OK (après correctif) |
|  | S10c (seulement des activités non admissibles, aucun créneau) | OK | OK |
| Cas limites | X1 (fuseau de la séance : New York) | ÉCHEC | OK |
|  | X2 (créneaux passés d'un jour privilégié) | ÉCHEC | OK |

**Base : 18 tests, 9 échecs** (worktree propre de `242401a`). **Branche : 18, 0 échec.**
Les scénarios déjà verts sur la base sont les gardes « ne rien inventer » et « comportement inchangé ».

**Correctif révélé par S10b**, dans le périmètre : quand plus aucun créneau n'est libre parce que les créneaux de l'horizon sont **déjà passés** (filtre
de #28), le refus disait à tort « les engagements et vos fenêtres horaires couvrent les disponibilités ». Le refus dit maintenant « les créneaux de vos
fenêtres horaires sont déjà passés ou couverts par vos engagements ; élargissez l'horizon ou les fenêtres ». Le message historique est conservé quand
aucun créneau passé n'a été écarté.

`SportPlannerPreferredDaysEvidenceTest` (nouvelle API, 11 tests, 0 échec) couvre :
- les données structurées exactes ;
- l'absence de données quand il n'y a pas de préférence ;
- le repli ;
- chaque seuil (moins de 4 séances, 3 sur 4, part d'un tiers à 3/10 et à 3/9, récence, deux séances le même jour) ;
- le refus du Coach ;
- les heures ambiguës ;
- la non-persistance et le déterminisme.

## C. Résultats

- **Tests exécutés (JVM, `--rerun-tasks`)** : engine-core 1532 (base 1503, +29), domain-model 96, content 3, **0 échec**.
- Les 25 tests DST (#27) et les 14 tests de #28 sont verts, avec un diff vide.
- **Compilation** : la recompilation complète (`--rerun-tasks`) passe. Aucun nouvel avertissement (seul subsiste `SportPlannerTest.kt:243`, préexistant).
- **Vérifications statiques** : le dépôt n'a pas de linter. Le diff est vide sur `CivilInstant.kt`, sur les tests de #27 et #28, et sur `domain-model`.
  Le diff total touche 2 fichiers de production (`SportPlanner.kt`, `CoachRecovery.kt` : visibilité seulement).
- **Non exécuté** : `:sport-android-probe:test` (pas de SDK Android), Robolectric, instrumentation, appareil.

Contrat de portage : `docs/contracts/SPORTPLANNER-JOURS-PRIVILEGIES-PORTAGE-ANDROID.md`.
