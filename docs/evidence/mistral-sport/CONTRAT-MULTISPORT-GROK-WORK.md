# Contrat multisport — phases enchaînées (Mistral SPORT, candidat pour Grok/Work/Claude)

Date : 11 octobre 2026 · Branche : `mistral/sport-2027`. **Document candidat** : Work décidera
du modèle canonique persistant, Claude de l'expérience, Grok de la géométrie. Ce contrat
décrit ce que le moteur SPORT lit et produit ; il n'impose ni schéma de stockage, ni
routage, ni UI.

## 1. Principe directeur

Une activité multisport (triathlon, duathlon, swimrun, bike-and-run, enchaînement
personnalisé) est **une seule activité** avec des **phases ordonnées**. Chaque phase garde sa
propre discipline, ses propres métriques et ses propres références ; aucune moyenne
« multisport » n'est fabriquée. Une transition est une phase distincte, de type `TRANSITION`,
qui ne porte une durée **que si** elle repose sur une référence, un objectif explicite ou une
estimation déclarée — sinon elle reste inconnue.

## 2. Le modèle (candidat) — `MultisportContract.kt` (engine-core, pur)

```
MultisportSession
├── sessionId            identité globale de l'activité (une seule)
├── sport                 "multi" (le sport de la séance, distinct des phases)
├── phases: List<Phase>   ordonnées, au moins 2 sports distincts
│   ├── phaseId           identité de la phase, stable
│   ├── discipline        "swim" | "bike" | "run" | "strength" | ... (sports du pack)
│   ├── order             1..N, plusieurs répétitions permises (swimrun : S,R,S,R…)
│   ├── prescription      Step existant (dose, charge+convention, allure/pace SI course,
│   │                     instruction, purpose) — inchangé, aucune refonte du moteur
│   ├── metrics           PhaseMetrics (voir §3) — métriques PROPRES à la discipline
│   └── realized          SetResult existants de cette phase, ou absence = non réalisé
└── transitions: entre phases adjacentes — durée prévue seulement si fondée,
    sinon null (inconnue dite)
```

**Règles d'or** (vérifiées par le moteur, pas seulement documentées) :
- l'identité globale appartient à la séance ; chaque phase a la sienne ; jamais de fusion ;
- les `SetResult` d'une phase portent le `phaseId` — pas de double comptage possible ;
- `Activity.targets` (prescription d'origine) reste **indispensable** pour qu'une phase
  réalisée devienne un repère complet (règle `WorkReference` inchangée) ;
- une activité importée tardivement garde sa **date de réalisation** (`at`), jamais la date
  d'import.

## 3. Métriques par discipline — `PhaseMetrics` (candidat)

| Discipline | Métrique de prescription | Métrique de référence | Interdit |
| --- | --- | --- | --- |
| run | allure min/km (`Step.paceLow/High`, existant) | test standardisé (5–42 km, Luc Léger, Cooper) | inventer une allure |
| swim | allure **min/100 m** (champ dédié, pas un pace/km) | temps sur distance mesurée déclarée | convertir en km de course |
| bike | vitesse **km/h** (champ dédié) ou puissance **watts** si la référence existe | sortie mesurée déclarée | moyenne « multisport » |
| strength | charge + convention + reps/RIR (existant) | expositions complètes | charge non confirmée |
| transition | durée prévue si fondée, sinon null | repère de transition déclaré | durée inventée |

**Aucun transfert de performance entre disciplines n'est déduit** : une phase swim
contribue aux qualités par les `transfers` du pack (swim → aerobic 4, pull 2), une phase
bike par les siens (aerobic 4, legs 2) — c'est le mécanisme existant de `Engine.replay`,
aucun coefficient physiologique supplémentaire n'est inventé.

## 4. Pré-fatigue des enchaînements (approche prudente, déclarée)

Le moteur ne prédit pas la dégradation. Il applique une **prudence déclarée** : une phase
qui suit une ou plusieurs phases longues (durée cumulée > 60 min) voit sa prescription
**bornée à l'endurance** (pas de travail `hard`, pas de fractionné) et la raison le dit
(« première exposition enchaînée : endurance seule, aucune intensité extrapolée »).
C'est une règle de prudence, pas un modèle physiologique ; elle sera recalibrée après recette.

## 5. Ce que Grok devra fournir / recevra

Grok (cartographie) fournit : géométries par phase (une trace par phase, points de
transition localisés), distances mesurées par phase. Le moteur SPORT n'en déduit **rien**
de plus que ces distances par phase ; il ne touche ni au routage ni aux tuiles.
Work reçoit : un `MultisportSession` sérialisable (phases + transitions + metrics) qu'il
peut mapper sur son stockage ; il décide du schéma canonique.
Claude reçoit : des structures lisibles (phase, discipline, métrique de la discipline,
référence, inconnues) — les textes du moteur restent des faits, pas des libellés produit.

## 6. Ce qui est interdit au moteur (auto-vérifié par tests)

- moyenne unique mêlant des disciplines ;
- allure natation dérivée d'une allure de course (ou inversement) ;
- durée de transition inventée ;
- double comptage d'une phase dans le journal (les `SetResult` portent le phaseId) ;
- écraser la date de réalisation d'une activité importée ;
- prédiction de performance enchaînée sans référence.
