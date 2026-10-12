# BOUCLE SPORTIVE DE BOUT EN BOUT — démonstration (L-ML-06)

**Date :** 12 octobre 2026 · **Branche :** `mistral/sport-hardening-2027` · **Module :** `SportLoop` (NOUVEAU, assemblage uniquement).

## Parcours réellement démontré

`SportLoop.run` enchaîne, tour après tour, SANS aucun nouveau moteur :
**objectifs → références réelles → arbitrage (`Coach.build`) → prescription complète →
séance réalisée (`SessionReducer`, avec interruption/abandon/correction paramétrables) →
enregistrement/correction (Activity + targets = prescription d'origine) → progression
évaluée (`Engine.replay`, `SportHistory`, `Progression.advise`) → nouvelle prescription
justifiée (`SportDecisions.of` avec digest de péremption).**

## Scénarios éprouvés (SportLoopTest, 11 tests, tous verts)

1. Nominale — 4 tours, objectifs course+force simultanés, prescription suivante fondée, aucune dette.
2. Séance interrompue — réalisé seul compté, completion < 100 % dite, jamais inventée.
3. Séance abandonnée — stage ABORTED, « seul le réalisé compte, rien à rattraper ».
4. Correction de charge — convention respectée : correction uniquement aux charges externes (foundation au poids du corps = honnêtement aucune correction applicable).
5. Jour de repos déclaré — aucune séance, raison dite, aucune dette.
6. Test ancien (40 j) — inconnu dit, jamais de référence inventée.
7. Import tardif (100 j) — la prescription tient compte du réalisé importé.
8. Objectif archivé — la trajectoire ne le sert plus.
9. Natation/club (objectif hybride) — arbitré avec les autres, toute séance a ses raisons.
10. Digest de péremption — une nouvelle activité change l'empreinte de la décision.
11. Vue interface — prochaine séance, raisons, inconnus transportés.

## Défaut réel corrigé pendant la démonstration (trouvé PAR les tests)

`SportLoop` (version initiale de ce cycle, jamais publiée avant correction) : la boucle
d'exécution comptait `totalSets` sur les seules étapes MAIN — un plan de tête sans
MAIN (ex. course sans test récent) produisait une boucle vide : aucune interruption
possible, aucun fait. Corrigé : toutes les étapes exécutables comptées. Prouvé par le
test « séance interrompue » (rouge avant, vert après).

## Tests exécutés (environnement propre, JDK 17 + Gradle 9.6.0, --no-daemon)

`./gradlew :engine-core:test :domain-model:test :content:test :map-v2:test
:route-export-v2:test :route-safety-v2:test` → **1 560 tests, 0 échec**.

Distinction : **11 nouveaux** (`SportLoopTest`) + 1 549 hérités rejoués verts (dont les
suites du verdict `2e6cba8`/L-ML-05 — aucune régression).

## Contrat prêt à raccorder

`docs/contracts/BOUCLE-SPORTIVE-RACCORD-ANDROID.md` — entrées, sorties par champ,
ce que l'écran affiche (prévu/réalisé/inconnu), ce qui reste à Cursor (raccord uniquement),
fixtures disponibles.

## Limites

- `SportLoop` est un banc et un adaptateur de démonstration : l'app Android n'a PAS à
  l'appeler en production pour exécuter une séance (le flux réel reste
  Training2027 + SessionReducer) ; il sert de preuve de bout en bout et de contrat de vues.
- Corrections de charge : convention moteur (charges externes uniquement) — un écran
  de correction libre du poids du corps reste un sujet Claude/Cursor.
- Aucun test Android exécuté (Robolectric/instrumentés/Galaxy : Cursor).
