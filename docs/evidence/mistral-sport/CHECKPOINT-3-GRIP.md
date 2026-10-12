# Checkpoint 3 (Mistral SPORT) — GripPrograms : préhension fondée sur le test standardisé

Date : 11 octobre 2026 · Branche : `mistral/sport-2027`.

## Lacune démontrée (preuve d'absence)

Le parcours « objectif grip → référence mesurée → prescription » était **interrompu au dernier
maillon** : le catalogue définit la qualité `grip` (35 exercices transfèrent), l'objectif
d'exercice `dead_hang` (mesure SECONDS) et le test standardisé `hang_max` (HOLD, secondes,
`GoalProgress` l'exploite déjà pour la comparaison). Mais **aucun moteur ne produisait de
séance de travail de préhension** : `RunningPrograms` ne couvre que la course ; `Engine.recommend`
ne passe que par les 6 templates du pack (aucun ne cible `grip`) ; le spécifique de `Coach`
n'existe que pour la course. Le test seul ne donne pas de prescription — exactement le trou
visé par le mandat §3 et par le commentaire de coordination du 11/10 (« grip/tractions »).

## Livrable

`engine-core/src/main/kotlin/com/programmesport/GripPrograms.kt` — générateur pur (aucune
horloge interne, aucun réseau, aucun journal écrit), même discipline que `RunningPrograms` :

- **Dose fondée uniquement sur le dernier test `hang_max` standardisé éligible de moins de
  28 jours** : séries de suspension sous-maximales à 50 % du temps mesuré (10–120 s, bornées),
  3 séries, repos 90 s ; la provenance et la **date du test** sont dans les raisons.
- **Sans test récent : refus avec raison** (« repère récent nécessaire », « aucune dose
  n'est extrapolée d'un ancien résultat ») ; un test `free` ou avec déviation ne compte jamais.
- **La cible de l'objectif ne produit jamais la dose** — dit explicitement en `reasons`.
- **« Poids du corps »** écrit en toutes lettres (`dead_hang` n'accepte aucune charge externe) ;
  une série de travail n'est jamais convertie en score de test (dit).
- **Restrictions** : douleur active poignet/coude/épaule (`zone`) ou `no_heavy`, red flag,
  séance en cours, musculation en pause → blocages ; la barre `pullbar` doit être confirmée.
- **Reprise** : `CoachRecovery` — première séance ou interruption → 2 séries prudentes,
  note honnête (« Référence à construire », « aucune séance à rattraper ») ; volume plafonné
  70/80/90 % selon l'épisode.
- Échauffement détaillé (marche, épaules au mur, poignets, activation scapulaire suspendue),
  mobilité des avant-bras et retour au calme.

## Tests — 10, tous verts (`GripProgramsTest`)

Refus sans objectif grip ; refus sans test (aucune extrapolation d'un ancien record) ; test
obsolète (> 28 j) → dose indisponible avec raison ; test récent → séance sous-maximale à 50 %
de la mesure, « poids du corps », `Validator` propre, jamais `hard` ; la cible ne produit pas
la dose ; restriction poignet/red flag → blocage ; barre non confirmée → blocage ; test `free`
ou dévié → jamais un repère ; reprise après 20 jours → 2 séries + réduction dite + aucun
rattrapage ; déterminisme.

**Non-régression : engine-core 1 051 tests, 0 échec** (1 041 + 10). Tests JVM de
développement — aucune équivalence Android/Galaxy.

## Portage Work

Fichier unique, aucune dépendance nouvelle. Raccord : appeler
`GripPrograms.build(pack, input, tests, now, goalId?)` hors fil principal quand un objectif
actif a la qualité `grip` ou cible `dead_hang` (même moment que `RunningPrograms.build`, avec
la liste des `TestResult` déjà chargée par les écrans de tests). `blockers` affichés comme
propositions manquantes (« Passer le test »), `plan` via le flux de séance existant.
Libellés : Claude.

## Limites connues

- Une seule famille de test (`hang_max`) fonde la dose ; un test de tractions ne déclenche pas
  de dose de préhension (aucune extrapolation inter-protocoles — volontaire).
- `WORK_PERCENT = 50` et `rest = 90 s` : constantes de moteur, à recalibrer après recette
  terrain (comme les seuils de `ROUTE-SAFETY` pour l'Outdoor).
- Pas de programmation pluri-hebdomadaire : une séance par appel, l'alternance reste à
  l'horizon `Coach` (voir suite possible ci-dessous).

## Suite possible (prochain chantier du même mandat)

Sélection des stations HYROX **guidée par l'historique d'exposition**
(`ExerciseProgress.exposures` + `WorkReference.issues`) : les stations dont la référence de
travail est complète et récente sont privilégiées, les autres restent faciles ou absentes,
avec la raison — puis raccord dans `Coach.build` pour un horizon glissant commun course +
force + hybride sans dette de séances.
