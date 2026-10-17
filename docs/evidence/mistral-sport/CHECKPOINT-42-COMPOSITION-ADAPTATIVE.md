# CHECKPOINT 42 — COMPOSITION ADAPTATIVE DES SÉANCES À LA DEMANDE

Suite du checkpoint 41. Requalification Cursor réelle (paulhug/programme-sport, PR #66,
`d85b477043f99a5c69d7c03680312c1b757912bd`, rapport
`docs/evidence/cursor/SEANCE-A-DEMANDE-41-20261014.md`, contre-tests
`SessionOnDemandQualificationTest`) : 23/23 + 3/3 + 37/37 + 21/21 verts, mais **3
contre-épreuves de qualification rouges** — le moteur compile et ne tient pas le
contrat attendu. Ce lot corrige les trois et traite la classe de problèmes entière
(durée comme intention de planification, composition réellement variable).

## Mission et périmètre

Refondre la composition interne de `SessionOnDemand` (et uniquement ce module + ses
tests) pour : viser réellement la durée demandée sur toute la plage 10..180, composer
variablement (passages, séries plafonnées, compléments), corriger les trois défauts
prouvés par Cursor. Aucune protection commune modifiée, aucun catalogue touché.

## Les trois corrections prouvées par Cursor

### A. `filterHardWork` retirait trop large
**Défaut** : `Coach.serves(pack, base, goal)` évalué sur le PLAN ENTIER retirait des
pompes pour un objectif jambes suspendu (le plan contient un squat qui sert jambes).
**Correctif** : `Coach.serves` est évalué sur un **plan réduit à l'étape examinée** —
`Coach.serves(pack, base.copy(steps = listOf(step)), g)`. Une étape interdite reste
interdite ; une étape indépendante reste. Contre-épreuves Cursor 1 et 2 reproduites
dans la suite lab (tests `filterHardWork removes only the hard step…` et
`a suspended legs goal keeps a recent pushup beside a moderate squat`).

### B. Durée de 23 minutes non dite sur un budget de 45
**Défaut** : `estimated < budget / 2` avec division entière (`23 < 22` = faux) tuait la
notice ; la composition elle-même ne visait pas le budget.
**Correctif double** :
1. la notice d'écart est émise dès que `estimated < budget` et dit **les deux nombres**
   (« Durée estimée 23 min pour un budget de 45 min… ») ;
2. la composition cherche désormais réellement le budget (voir ci-dessous) : le cas
   45 min sans historique produit **45 min** (séries portées au plafond prudent +
   compléments), le cas 23 min ne survient plus que lorsqu'aucune dose sûre ne permet
   de l'éviter — et il est alors nommé.
Contre-épreuve Cursor 3 reproduite (`full body 45 without history states a shorter
session honestly with both numbers`).

### C. Notices sans action réelle
**Défaut** : « les étapes difficiles ont été retirées » alors qu'aucune étape difficile
n'existait dans la séance sans historique.
**Correctif** : la notice de retrait n'est émise QUE dans `filterHardWork` lorsqu'une
étape a réellement été retirée ; la notice générale de suspension (« reste suspendu
jusqu'à une exposition réelle compatible ») ne prétend plus aucun retrait. Test
`recovery notice appears only when a hard step was actually removed`.

## Composition adaptative (le cœur du lot)

`compose` (force uniquement — la course porte son volume calibré dans son template,
la mobilité reste le template du catalogue) cherche la séance la plus proche du budget,
INFÉRIEURE OU ÉGALE, en jouant uniquement sur des leviers du catalogue :

- **passages** des exercices principaux : 1..4, identifiants uniques (`od-r2-…`),
  jamais de doublon d'ID (Validator) ;
- **séries** par exercice : plafond prudent = dose du catalogue + 3 (modéré) ou + 2
  (difficile) — jamais de volume dangereux ;
- **compléments** réels du catalogue (side_plank, thoracic) quand le budget dépasse
  40 min et que les MAIN plafonnés ne suffisent pas — proportionnés, jamais gonflés ;
- **réduction fine** en dépassement : derniers passages d'abord (le premier passage
  garde la dose la plus complète), puis premier passage, puis tronc — jamais un bloc
  obligatoire ;
- échauffement/retour au calme inchangés du catalogue : jamais gonflés pour occuper
  le temps (exigence 3 respectée).

Simulation exacte de l'algorithme contre le pack réel (durées obtenues / demandées) :
20→20, 30→30, 45→45 (avec ou sans historique), 90→90, 120→119 (écart d'une minute DIT),
180→179 (idem), 10→refus honnête avec minimum réel (16 min).

## Couverture musculaire honnête (exigence 4)

Vérification catalogue : **aucun exercice de tirage modéré sans matériel n'existe**
dans `base-fr.json` (aucun `transfers.pull > 0` sans `equipment`). Sans exposition de
tractions ni barre confirmée, la séance n'a donc pas de tirage — le moteur le DIT :
« Couverture incomplète assumée : aucun mouvement de tirage ne peut être travaillé de
façon sûre dans ce contexte… ne se présente pas comme équilibrée en tirage. » Avec
exposition + barre : « Couverture complète : poussée, tirage, jambes, chaîne
postérieure et gainage sont tous présents. » Rien n'est inventé pour combler.

## Règles métier conservées

- `Engine.stepSafetyErrors`, `Validator`, `CoachRecovery`, `CoachPeriodization`,
  `AnatomicalLoad`, `PlateauResponse`, catalogue : **aucune modification**.
- Contrat public inchangé pour Cursor : `propose`/`accept`/`decline`,
  `SessionOnDemandRequest`, `filterHardWork` (même signature que le test de
  qualification). `compose` est interne. **Le raccord Android n'a rien à refaire.**
- Pure fonction (aucune écriture de journal), états PROPOSED/ACCEPTED/REFUSED,
  charges fondées sur les expositions réelles, « poids du corps » + méthode RIR
  explicites, allures de course en min/km des réglages ou plage prudente dite,
  l'absence de références n'est jamais traitée comme débutant (AthleteProfile
  respecté : le déclaratif oriente la présentation, ne démontre aucune capacité).

## Diff exact

- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt` : refonte de la
  composition (compose/reduceToFit/describe/minimalMinutes), `filterHardWork` à
  l'étape, notice d'écart à deux nombres, notices de couverture, refus 10 min avec
  minimum réel. Sélection (squelette, expositions), douleurs tous blocs, matériel,
  charges : conservés du checkpoint 41.
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt` : 29 tests
  (23 conservés/adaptés + 3 contre-épreuves Cursor + tests durées 20/90/120 +
  échantillonnage 15..180 + matériel restreint + notice-sans-action). Aucune
  assertion affaiblie : `assertStrengthInvariant` vérifie qualité, pas existence.

## Tests réellement exécutés — aucun

Environnement toujours sans JDK (`java`/`javac` absents, pas de sudo, installation
réseau interdite). **Aucun test exécuté ici, aucun présenté comme tel.** Chaque scénario
a été simulé numériquement contre le pack réel (algorithme de `compose` reimplementé en
Python, valeurs attendues des tests dérivées de cette simulation) — cela prépare le
vert, cela ne le prouve pas.

## Anomalies restantes et risques connus

- Risque résiduel d'écart simulation/Kotlin (rounding, ordre de tri de la réduction) :
  le rejeu tranche.
- Choix signalé pour arbitrage : à très longue durée (120–180) avec catalogue limité,
  l'écart est de 1 à 2 minutes au maximum sûr — dit en notice, jamais comblé.

## Prêt / à vérifier / bloqué

- **Prêt après exécution** : moteur + 29 tests.
- **À vérifier** : rejeu Cursor complet — `SessionOnDemandTest` (29),
  `SessionOnDemandQualificationTest` (3 contre-épreuves DOIVENT passer),
  `SessionOnDemandBridgeTest`, `EngineTest`, `CoachCycle029Test`.
- **Bloqué** : rien côté moteur. Contrat Android inchangé — reprise de la PR #66 sans
  refaire le raccord.

## Instructions de reprise pour Cursor et Work

1. Cursor : remplacer `SessionOnDemand.kt` et `SessionOnDemandTest.kt` par ce lot,
   rejouer les 3 suites de qualification. Aucun changement de signature publique.
2. Work : bouton « Changer ma séance » inchangé.
3. Claude : le texte des notices (écart de durée, couverture incomplète) est prêt à
   afficher ; arbitrage UX de leur emplacement.

## SHA

- Commit du lot : HEAD de `mistral/sport-2027` publiant ce checkpoint (SHA complet
  annoncé dans la PR #4, section Checkpoint 42 — un commit ne peut contenir son SHA).
