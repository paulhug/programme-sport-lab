# Checkpoint 7 (Mistral SPORT) — alternance anatomique et progression des répétitions au poids du corps

Date : 11 octobre 2026 · Branche : `mistral/sport-2027` · Base : `f476247`.

## Chantier D — alternance anatomique des stations HYROX

Preuve d'absence : la sélection des stations (checkpoint 4) triait par fiabilité mais pouvait
enchaîner deux stations sollicitant la même dominante (deux « bas du corps » d'affilée),
alors que `AnatomicalLoad` sait déjà lire les zones et que l'alternance est la norme du
format hybride.

Correction : `anatomicallyInterleaved` — après le tri prioritaire, un réarrangement stable
sépare deux stations voisines de même dominante (haut/bas du corps, classification par les
zones de l'exercice, mêmes ensembles que `BodyLocation`) quand le pool contient une
candidate d'une autre dominante. Le tri par fiabilité est préservé : un échange n'a lieu que
dans le respect de l'ordre établi ; rien ne bouge si le pool est homogène.

## Chantier E — progression des répétitions au poids du corps

Preuve d'absence : `Progression.advise` exclut explicitement BODYWEIGHT (« répétitions à
suivre séparément ») — personne ne les suivait. Les stations au poids du corps reprenaient
indéfiniment la même cible, même après des semaines de réussites.

Correction : même discipline que `Progression` — **deux expositions complètes comparables**
(`WorkReference` vide, même charge/convention, deux activités distinctes) où la cible a été
atteinte avec la marge prévue (RIR ≥ 4) ouvrent **un seul pas borné (+2 répétitions)**, tracé
par `PrescriptionAdjustment` (« une seule variable à la fois »). Une seule séance, une
exposition partielle ou une reprise en cours (`blocksHardWork`) → cible conservée. Jamais de
double progression : charge ET répétitions ne bougent pas dans la même station (les branches
sont exclusives par `LoadKind`).

## Tests — 2 nouveaux (`HyroxProgramsTest` à 17)

- répétitions : une exposition complète → cible conservée sans adaptation ; deux → +2
  répétitions avec `PrescriptionAdjustment` et raison journalisée ;
- alternance : si le pool mêle haut et bas, aucune paire voisine de même dominante ne
  subsiste.

**Non-régression : engine-core 1 066 tests, 0 échec** (1 031 base + 35 nouveaux sur les
cycles 2-3), y compris tous les tests Hyrox/Grip/Coach/longitudinaux. `--dependency-verification=strict`.

## Cohérence vérifiée

- Le pas de +2 et le seuil RIR ≥ 4 sont des constantes de moteur, alignées sur la marge
  faible attendue par `WorkReference` (`maxOf(3, rir)`) — à recalibrer ensemble après recette.
- L'alternance ne change ni les doses, ni les charges, ni l'ordre fiabilité→fraîcheur ; elle
  n'est observable que sur l'ordre des étapes.
- `AdjustmentValidation` accepte les deux nouveaux `PrescriptionAdjustment` (`increase` avec
  baseline complète) — vérifié par `Validator` dans les tests existants.

## Suites identifiées (cycle suivant)

- Simulation longue durée avec objectifs suspendus/archivés en cours de route (le banc
  actuel ne couvre pas les changements de statut) ;
- aspiration des séances hybrides réalisées dans `Engine.replay` (la contribution de `hyrox`
  aux qualités passe déjà par `pack.sports`, à vérifier sur de vraies séances enregistrées) ;
- fenêtre glissante côté hôte pour journaux pluriannuels (contrat Work §5).
