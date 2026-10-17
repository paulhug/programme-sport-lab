# Checkpoint 4 (Mistral SPORT) — stations HYROX guidées par l'historique d'exposition

Date : 11 octobre 2026 · Branche : `mistral/sport-2027`. Suite directe du commentaire de
coordination du 11/10 (« Hyrox adapté à l'historique des stations »).

## Ce qui manquait (preuve)

`HyroxPrograms` (jalon 2) choisissait ses stations dans l'ordre fixe du catalogue, à dose
facile par défaut : l'historique d'exposition du sportif n'influençait ni le choix ni la
dose. Le moteur avait déjà la notion de **repère de travail fiable** (`WorkReference` :
prescription d'origine présente, toutes les séries faites, technique confirmée, dose
atteinte, effort cohérent) — elle n'était simplement pas branchée sur les stations.

## Ce qui change

`HyroxPrograms` (même fichier, même API `build`) :

1. **Sélection guidée** : les stations dont une exposition **complète** existe
   (`WorkReference.issues` vide, même charge et même convention) passent en tête, à
   l'exposition la plus récente d'abord ; les autres suivent à dose facile par défaut.
2. **Dose reprise du réalisé** : une station avec repère fiable reprend la dose de sa
   dernière exposition complète (répétitions ou durée réalisées, `reps`/`seconds`), avec la
   **provenance datée** dans les raisons (« dose reprise de la dernière exposition complète
   du 2026-10-09 (poids du corps) »). Sans repère : « dose facile par défaut, aucune
   référence de travail complète récente à cette charge » — la raison est dite.
3. **Garde-fou conservé** : une exposition **partielle** (séries manquantes) ou **sans
   prescription d'origine** ne devient jamais une dose — le maximum d'une série isolée
   (p. ex. 20 burpees en une série libre) n'est pas repris. Les stations passent toujours
   par `Engine.stepSafetyErrors` + `Validator` ; reprise après interruption inchangée.

## Bug trouvé et corrigé pendant le développement

Le premier tri « exposition la plus récente » était cassé par le tie-break sur l'identifiant
d'activité : à dates égales, une saisie libre sans prescription d'origine pouvait primer sur
l'exposition complète. Corrigé en filtrant **d'abord** sur la complétude
(`WorkReference.issues().isEmpty()`) puis en prenant la plus récente — testé par le cas
« partielle » (20 reps d'une série isolée → dose par défaut, jamais 20).

## Tests — 3 nouveaux (13 au total dans `HyroxProgramsTest`)

- dose reprise de la dernière exposition complète + provenance datée dans les raisons ;
- exposition partielle → dose facile par défaut, jamais le maximum d'une série isolée ;
- station avec référence complète placée en tête de l'alternance.

**Non-régression : engine-core 1 054 tests, 0 échec** (1 031 base + 13 Hyrox + 10 Grip,
tous les scenarii hérités inchangés). Tests JVM de développement — aucune équivalence
Android/Galaxy.

## Portage Work

Aucun changement d'API : `HyroxPrograms.build(pack, input, now, goalId?)` ; l'historique
vient d'`input.activities` déjà chargées par l'hôte. Rien à faire côté Work au-delà du
raccord déjà proposé au jalon 2.

## Limites connues

- Le tri n'utilise que la complétude et la fraîcheur ; l'alternance « haut/bas du corps »
  entre stations reste à la sélection du catalogue (suite possible).
- La dose reprise conserve les répétitions/durée de la meilleure série de l'exposition, pas
  une progression — `Progression.advise` (utilisée par `PrescriptionPlanning`) pourra la
  suivre au raccord `Coach`.

## Point de reprise (prochain chantier)

Raccord des trois générateurs (course `RunningPrograms`, hybride `HyroxPrograms`, préhension
`GripPrograms`) dans l'horizon commun de `Coach.build` : une trajectoire glissante
multi-objectifs qui présente les séances des trois familles dans le même ordre de priorité,
sans dette de séances — c'est l'axe « horizon glissant commun » du commentaire de
coordination.
