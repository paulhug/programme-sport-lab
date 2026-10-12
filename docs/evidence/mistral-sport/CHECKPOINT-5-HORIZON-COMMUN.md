# Checkpoint 5 (Mistral SPORT) — horizon glissant commun : les trois familles raccordées à Coach

Date : 11 octobre 2026 · Branche : `mistral/sport-2027`. Dernier chantier de la session.

## Ce qui manquait (preuve)

`Coach.build` — l'horizon glissant multi-objectifs du produit — n'intégrait que la course
(`RunningPrograms`) : un objectif hybride ou préhension actif ne recevait **aucune séance dans
la trajectoire commune**, alors que ses générateurs existaient depuis les jalons précédents.
La trajectoire « plusieurs objectifs simultanés » du mandat §3 était donc incomplète : le
moteur laissait des objectifs actifs sans proposition, sans même le dire.

## Ce qui change

`Coach.kt` — correction compatible, même signature `build(pack, input, tests, now, …)` :

- pour chaque objectif actif de **qualité hybride** (couverte par le sport `hyrox`) :
  `HyroxPrograms.build` ; pour chaque objectif **grip** (qualité `grip` ou cible
  `dead_hang`) : `GripPrograms.build` — exactement comme la course appelle
  `RunningPrograms.build` par objectif ;
- les **blocages** de chaque famille deviennent des notices lisibles préfixées du nom de
  l'objectif (« Préhension : le travail attend un résultat standardisé… ») — plus aucun
  objectif silencieusement ignoré ;
- les **plans valides** entrent dans le même pool : mêmes garde-fous (équipement, sécurité
  par étape, `Validator`, `AnatomicalLoad`, récupération, échéances, budget temps, préférence
  personnelle), même scoring de l'horizon glissant, même plafond de créneaux. Aucune
  priorité artificielle aux nouvelles familles : leur `specific` bonus reste celui de la
  course ; l'arbitration reste fondée sur les priorités et échéances de la personne.

## Tests — 4 nouveaux (`CoachTrajectoryFamiliesTest`)

- objectifs course + hybride + préhension actifs → la trajectoire sert les **trois
  familles** (une séance `custom-running-*`, une `custom-hyrox-*`, une `custom-grip-*`),
  sans dette de séances ;
- objectif grip sans test récent → séance grip absente, **notice dit pourquoi**, la course
  reste disponible (aucune invention pour couvrir) ;
- objectif hybride sans matériel chargé → proposition hybride honnête au poids du corps ;
- aucun objectif actif → aucune proposition des nouvelles familles.

**Non-régression : engine-core 1 058 tests, 0 échec** — dont tous les scénarios hérités de
`Coach` (`CoachCycle029Test`, `CoachExtensionTest`, `GoalLifecycleTest`, recalibrages…), qui
rejouent `Coach.build` sur de vrais journaux : le raccord n'a changé aucun verdict existant.
Tests JVM de développement — aucune équivalence Android/Galaxy.

## Portage Work

Changement interne à `Coach.build` : **aucune API nouvelle**. L'hôte qui appelle déjà
`Coach.build` obtient les séances hybrides et préhension dans la même trajectoire, sans
modification. Les notices supplémentaires s'affichent par le flux existant. Libellés :
Claude.

## Limites connues

- Un objectif hybride/grip dont la séance est bloquée reste sans proposition tant que le
  blocage n'est pas levé (test à passer, matériel à confirmer…) — c'est la doctrine, pas un
  manque ; la notice le dit.
- Le scoring ne donne pas de bonus « spécifique » aux familles hybride/préhension (seule la
  course en a un) ; à recalibrer après recette si les séances hybrides sortent trop tard
  dans l'horizon.

## Point de reprise

Le programme SPORT dispose désormais du parcours complet exigé par le mandat §3 :
objectif → référence mesurée (tests standardisés, expositions complètes) → prescription
chiffrée honnête → séance dans la trajectoire multi-objectifs → réalisation → progression
(`GoalProgress` inchangé). Suites candidates : suivi de progression des doses de stations
(`Progression.advise` au raccord `PrescriptionPlanning`), sélection anatomique alternée
des stations, banc de charge sur longs journaux.
