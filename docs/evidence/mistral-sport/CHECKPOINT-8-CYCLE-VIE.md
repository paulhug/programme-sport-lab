# Checkpoint 8 (Mistral SPORT) — cycle de vie des objectifs éprouvé en simulation

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base : `69c425b`.

## Ce qui manquait (preuve)

Le banc longitudinal du checkpoint 6 simule un entraînement régulier, mais aucun test
n'éprouvait les **transitions de statut en cours de programmation** — pause, archivage,
réactivation, complétion, abandon — pourtant exigées par le mandat §4D (« objectifs
modifiés, abandonnés ou suspendus… aucun rattrapage »). La couverture reposait sur les
tests unitaires de cycle de vie, pas sur le moteur complet.

## Test ajouté (`LongitudinalRobustnessTest`, 5 au total)

Un même journal (footings + test `hang_max` récent) traverse cinq états, `Coach.build`
rejoué à chaque transition :

1. course + préhension actives → les deux familles servies dans la même trajectoire ;
2. **pause** de la préhension → plus aucune séance grip, la course reste, rien d'effacé ;
3. **archivage** → plus de séance grip ; **réactivation** → la séance revient, l'historique
   intact ;
4. **complétion** → plus de séance spécifique, aucune dette ni rattrapage annoncé ;
5. **tout inactif** (abandon + pause) → trajectoire générale, aucune séance familiale
   inventée pour « couvrir ».

Tous les invariants tiennent : aucune prescription illégitime pour un objectif inactif,
aucune perte d'historique, aucun rattrapage.

**Non-régression : engine-core 1 067 tests, 0 échec** (1 031 base + 36 nouveaux sur les
cycles 2-3). `--dependency-verification=strict`.

## Portage Work

Rien de nouveau : le test documente le comportement attendu du raccord existant
(`Coach.build` avec `goals` à statuts variables). Utile comme scénario de recette pour la
synchronisation des statuts depuis l'UI (Claude) vers le moteur.

## Suites identifiées (cycle suivant)

- Vérification de la contribution d'une séance hybride **réellement enregistrée** aux
  qualités (`Engine.replay` lit `pack.sports`, à éprouver avec une vraie séance) ;
- fuseaux horaires et changement d'heure dans les échéances (partiellement couvert par
  `GoalLifecycleTest.FrenchDatesAreStrictAndCalendarBasedAcrossDst`, à étendre au banc) ;
- fenêtre glissante hôte pour journaux pluriannuels (contrat Work §5).
