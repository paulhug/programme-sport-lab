# Preuves — budgets hebdomadaires déclarés dans SportPlanner.plan (P2)

Base : `3c0bea3f730603d002bed63be39de3f4027b30aa` (PR #29). Données 100 % synthétiques.
JDK 17, Gradle wrapper, `--dependency-verification=strict`, `--rerun-tasks`.

**Méthode avant/après.** La base n'a aucun paramètre de budget : les mêmes assertions (`SportPlannerWeeklyBudgetsTest`) sont exécutées via `WeeklyBudgetPlannerAdapter`. Sur la base, l'adaptateur (`avant/WeeklyBudgetPlannerAdapter.base.kt`) appelle l'API historique et ignore les budgets, ce qui est exactement le comportement réel de la base. Sur la branche, il transmet les budgets.

Référence moteur **mesurée** (`SessionOnDemand.propose`, même jeu) :
- course à 20 min → refus « Budget de 20 minutes insuffisant » ; plus petite séance complète observée : 24 min à 25 min de budget ;
- renforcement à 20 min → séance complète de 20 min (`reduceToFit` existant).

| Contre-épreuve | Avant (base #29) | Après |
|---|---|---|
| B1 mar 20 / mer 20 / jeu 60, course | ÉCHEC : course mardi 15:00, 45 min | OK : jeudi 15:00, ≤ 60 min |
| B2 budget inconnu (null, vide, hors horizon) = historique | OK | OK (plan strictement identique) |
| B2b seul mardi déclaré → mercredi inconnu, pas indisponible | ÉCHEC : mardi 45 min | OK : mercredi 15:00, 45 min |
| B3 jour privilégié (#29) mardi + budget mardi 20 | ÉCHEC : mardi | OK : dimanche 15:00, préférence non revendiquée |
| B4a séance adaptable (renfo, 20 min) | ÉCHEC : 45 min demandées | OK : 20 min, raison « ajustée à votre budget déclaré » |
| B4b non raccourcissable (course, 20 min) | ÉCHEC : course de 45 min proposée | OK : aucune séance, refus citant budget + refus moteur |
| B5 cours de club présent / annulé / déplacé | ÉCHEC : course mardi | OK : refus / jeudi 15:00 / jeudi sans chevauchement, 1 occurrence |
| B6 jour UTC ≠ jour civil Paris (mar 00:30 = lun 23:30 UTC) | ÉCHEC : course proposée | OK : budget du mardi appliqué (refus) ; miroir mardi 60 → mardi 00:30 |
| B7a 25/10/2026 (sam 20, dim 60) | ÉCHEC : samedi 15:00 | OK : dim 15:00 = 14:00Z |
| B7b 28/03/2027, fenêtre 00:00–04:00 | ÉCHEC : budget non porté | OK : dim 00:00 = sam 23:00Z, budget du dimanche ; miroir refusé |
| B8 plusieurs objectifs, aucune dette | ÉCHEC : course mardi | OK : renfo mardi 20 min, course jeudi ; aucun rattrapage le lendemain |
| B9 créneaux passés prioritaires | OK | OK (refus « déjà passés ») |

Fichiers :
- `avant/resultats.txt` + XML JUnit : 12 tests, 10 échecs ;
- `apres/resultats.txt` + XML : 12/12, et `StructuredAvailabilityZoneTest` 1/1 (overload zoné, absent de la base donc non exécutable avant) ;
- `suites-jvm.txt` : suites complètes et suites préservées.
