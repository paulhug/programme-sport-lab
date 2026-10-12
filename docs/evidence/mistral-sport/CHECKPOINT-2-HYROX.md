# Checkpoint 2 (Mistral SPORT) — HyroxPrograms : séances hybrides alternées

Date : 11 octobre 2026 · Branche : `mistral/sport-2027`.

## Lacune démontrée (Phase A)

Le catalogue déclare le sport `hyrox` (qualité `hybrid`, 107 exercices transfèrent vers cette
qualité, tests de force et de course présents), mais le moteur ne pouvait proposer **aucune
séance hybride** : `Engine.recommend` ne passe que par les 6 templates du pack, aucun n'est de
sport `hyrox` ; `RunningPrograms` ne couvre que la course pure. Le format du cross-training
hybride (course ↔ stations de force alternées) était absent, alors que la connaissance du
produit dit déjà : « un titre HYROX ne crée ni protocole officiel ni exercice spécialisé » —
c'est précisément la frontière respectée ici.

## Livrable (Phase B)

`engine-core/src/main/kotlin/com/programmesport/HyroxPrograms.kt` — générateur pur (aucune
horloge interne, aucun réseau, aucun journal écrit), calqué sur la discipline de
`RunningPrograms` :

- **Structure** : échauffement (marche, chevilles, trot, épaules) → alternance
  course/stations (course d'ouverture, stations de force entrecoupées de course,
  course de fermeture) → mobilité, tronc, retour au calme.
- **Allure** : uniquement l'`easyPace` déclaré (plage explicite `paceLow..paceHigh`,
  jamais extrapolée d'un test d'une autre distance) ; sans allure : **refus avec raison**.
- **Charges** : station au poids du corps → « poids du corps » (`Load.label()`), station
  chargée → charge **avec convention** (« 2 × 12 kg (12 kg/main) », « 16 kg », « kg ajoutés ·
  tare inconnue ») issue **uniquement** d'un matériel confirmé à valeur unique ; une plage non
  confirmée n'est jamais convertie en charge. Pas de matériel → stations au poids du corps.
- **Sécurité** : red flag, `no_run`/`no_impact`, séance en cours, discipline en pause →
  blocages explicites ; chaque station passe par `Engine.stepSafetyErrors` + `Validator`
  (matériel, fiches, doses, unilatéralité) ; stations faciles (RIR ≥ 4), jamais un test.
- **Reprise** : `CoachRecovery` plafonne le volume (70/80/90 %) et retire les stations
  chargées après interruption ; « aucune séance à rattraper » toujours dit.
- **Honnêteté HYROX** : la séance ne prétend jamais être un protocole officiel ; distances,
  charges et standards officiels explicitement non extrapolés (en `reasons`).

## Tests (Phase C) — 10, tous verts

`HyroxProgramsTest` : refus sans objectif hybride ; refus sans allure (jamais inventée) ;
séance valide (alternance réelle sans deux courses collées, allures chiffrées, blocs
complets, `Validator` propre) ; charges « poids du corps » ou convention explicite ; matériel
non confirmé → aucune charge fantôme ; red flag / `no_run` → blocage ; séance en cours /
discipline en pause → blocage ; reprise après 40 jours → réduction dite + aucun rattrapage +
volume ≤ version pleine ; déterminisme ; non-prétention de protocole officiel.

**Non-régression : engine-core 1 041 tests, 0 échec** (1 031 + 10). Tests JVM de
développement — aucune équivalence Android/Galaxy.

## Portage Work

Fichier unique, aucune dépendance nouvelle. Raccord : appeler
`HyroxPrograms.build(pack, input, now, goalId?)` hors fil principal quand un objectif actif
couvre la qualité `hybrid` (même moment que `RunningPrograms.build`) ; afficher `blockers`
comme propositions manquantes, `plan` via le flux de séance existant (`Plan` standard).
Libellés et surfaces : décision Claude.

## Limites connues

- La charge des stations chargées dépend d'un matériel confirmé avec valeur unique ; sans
  cela, seules les stations au poids du corps sont prescrites (dit dans les notes).
- Pas d'estimation des distances officielles HYROX ni de standards d'épreuve — volontaire.
- Les stations sont fixes (burpee, fente inverse, pompes, step-up + chargées si matériel) ;
  l'ajout d'une sélection guidée par l'historique d'exposition est une suite possible.
