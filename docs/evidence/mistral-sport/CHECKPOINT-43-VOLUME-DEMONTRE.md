# CHECKPOINT 43 — VOLUME DÉMONTRÉ, FAISABILITÉ ET COMPOSITION MULTIDISCIPLINAIRE

Suite du checkpoint 42. Requalification Cursor (paulhug/programme-sport, PR #66,
`3eb5e98348d43e6be08ac9564064bf51c970e74b`, rapport
`docs/evidence/cursor/SEANCE-A-DEMANDE-42-20261014.md`, contre-tests
`SessionOnDemandVolumeTest`) : 99 tests, 96 verts, 3 échecs — les 3 contre-épreuves
de qualification précédentes sont vertes ; les défauts restants sont le **volume
sportif**, le **complément ajouté après restriction** et le **minimum annoncé**.
Ce lot corrige la classe de problèmes, pas des plafonds.

## Politique de volume « démontré » (décision métier, le cœur du lot)

La durée demandée est une CONTRAINTE de planification, pas une obligation de remplir un
chronomètre. Trois notions distinctes : temps disponible ; volume/intensité adaptés aux
capacités **démontrées** et à la récupération ; contenu réellement constructible.

Par exercice principal, pour toute la plage 10..180 min :

- **Sans exposition comparable** (≤ 28 j, MAIN, technique non échouée, contexte
  normal) : la dose reste **exactement celle du catalogue**, en **un seul passage**.
  Une capacité inconnue n'autorise pas l'accumulation — et « aucune donnée » n'est
  ni un niveau débutant ni une permission (AthleteProfile respecté) ;
- **Avec E séries démontrées** : plafond de séries par passage `ceil(E × 1,5)`, borné
  par catalogue + 3 (modéré) / + 2 (difficile) — le supplément est justifiable par
  les faits, jamais par l'horloge ;
- **Passages multiples** (≤ 4) uniquement si **chaque** exercice principal a une
  exposition démontrée ; **étapes difficiles ≤ 2 passages** (prudence nerveuse : un
  exercice individuellement autorisé n'est pas un volume cumulé automatiquement sûr).

Doses réellement prescrites après correction (simulées exactement contre le pack) :

| contexte | 20' | 45' | 90' | 120' | 180' |
|---|---|---|---|---|---|
| sans historique | 20' (bridge/calf réduits à 1 série, dose ≤ catalogue) | 26' — dose catalogue exacte, compléments | 26' — idem, écart DIT | 26' — idem, écart DIT | 26' — idem, écart DIT |
| expositions partielles (pompes/tractions/squat) | — | 45' (caps démontrées, 1 passage) | 48' | 48' | 48' |
| expositions sur les 5 exercices | — | 45' (2 passages, hard bornés) | 89' (2 passages) | 98' | 98' |

Contre les 14 séries de squats / 208 mollets / 320 mollets du relevé Cursor : **dose
catalogue au maximum sans exposition** (2×6 pompes au mur, 2×8 squats, 2×10 ponts,
2×8 mollets/côté), quoi que demande le chronomètre.

## Corrections des trois défauts prouvés

### 1. Volume disproportionné (P0)
Refonte de `compose` : plafonds par exercice fondés sur `demonstratedSets` (nouveau :
séries MAIN validées de l'activité la plus récente de l'exercice) via `sessionCap`
(nouveau). Sans exposition → 1 passage, dose catalogue ; avec → plafonds démontrés,
rounds conditionnés, hard ≤ 2 passages. **Le contre-test Cursor « sans historique, pas
de dépassement du catalogue ni de répétition » est adopté tel quel** en test lab
(`volume never exceeds the demonstrated ceiling even at one hundred eighty minutes`)
et renforcé : la règle est une politique de prudence générale (capacité inconnue =
référence catalogue), pas une loi universelle — les plafonds démontrés × 1,5 en sont
la suite logique et motivée.

### 2. Complément réintroduit après douleur (P0)
Les compléments (`side_plank`, `thoracic`) sont maintenant **filtrés par les
restrictions vivantes AVANT insertion** (`respectsRestrictions` : douleur de zone,
matériel manquant, demande corps seul). Douleur d'épaule : les deux compléments sont
écartés silencieusement-sûrs, squat/pont/mollets restent proposés, la proposition ne
tombe plus. `stepSafetyErrors` et le validateur restent intacts — la sécurité finale
s'applique toujours, elle ne rattrape plus un défaut d'assemblage.

### 3. Minimum annoncé non faisable + instabilité des passages
- `firstFeasibleBudget` (nouveau) : le refus announce le **premier budget qui réussit
  réellement** (10 min → « demande 19 minutes », et 19 minutes produit une séance) ;
- la sélection de structure est **monotone dans le budget** : passages, puis séries,
  choisis gloutonnement ; une minute de plus ne retire jamais une structure (le défaut
  22'→2 passages / 23'→1 est structurellement impossible : sans historique il n'y a
  jamais de second passage, avec historique la sélection est croissante). Test
  `stability between neighbouring budgets never drops a structure` (16..60).

## Composition multidisciplinaire (exigence 7)

- **Course** : le volume principal est plafonné par la dernière sortie continue
  **démontrée** (× 1,25) ; sans sortie observée, volume prudent de **30 minutes** —
  plus de footing de 162 min inventé. L'allure reste celle des réglages ou la plage
  prudente dite comme telle ; l'écart long est DIT.
- **Mobilité** : dose du catalogue conservée (répéter des étirements n'ajoute rien) ;
  une demande longue reçoit la séance de référence avec l'écart DIT.
- **Calisthenics** : composition restreinte — les passages d'étapes difficiles sont
  exclus (contrainte technique et nerveuse), la dose démontrée reste la limite.

## Doses, critères et refus (exigence 11)

- Doses prescrites : tableaux ci-dessus ; critère : **capacité démontrée**, pas
  l'horloge. Échauffement (6 min) et retour au calme (5 min) restent proportionnés —
  jamais gonflés.
- Scénarios refusés : budget sous le minimum faisable (message chiffré vérifié par
  rejeu), discipline exclue, red flag, contexte live — inchangés.
- Aucune écriture au journal avant acceptation ; états PROPOSED/ACCEPTED/REFUSED ;
  objectifs permanents intacts — testés à chaque suite.

## Contrat — inchangé pour Cursor

`propose`/`accept`/`decline`, `SessionOnDemandRequest`, `filterHardWork` : mêmes
signatures. `compose`/`runTemplate` internes évoluent (`runTemplate` gagne un paramètre
`now` — interne, non appelé par le raccord). **Le raccord Android n'a rien à refaire** ;
la PR #66 reprend en remplaçant `SessionOnDemand.kt` et `SessionOnDemandTest.kt`.
Aucune protection commune (`Engine`, `Validator`, `CoachRecovery`,
`CoachPeriodization`, `AnatomicalLoad`, `PlateauResponse`) ni catalogue modifiés —
l'estimateur `Coach.estimateMinutes` est inchangé, aucun impact transversal.

## Diff exact

- `engine-core/src/main/kotlin/com/programmesport/SessionOnDemand.kt` : politique de
  volume (`demonstratedSets`, `sessionCap`, `compose` refondu, `respectsRestrictions`,
  `firstFeasibleBudget`), course plafonnée, calisthenics restreint, mobilité stable.
- `engine-core/src/test/kotlin/com/programmesport/SessionOnDemandTest.kt` : 39 tests
  (31 conservés + 8 nouveaux volume/stabilité/minimum/disciplines ; le test 90 min
  scindé en sans-historique/avec-expositions).

## Tests — exécutés / non exécutés

**Aucun test exécuté dans cette session** (aucun JDK : `java`/`javac` absents, pas de
sudo, installation réseau interdite). Aucun résultat Gradle n'est revendiqué. Chaque
scénario a été simulé numériquement (algorithme `compose` réimplémenté exactement,
relevés de doses, table de faisabilité 10..25, monotonie 16..60 vérifiées) — cela
prépare le vert, le rejeu Cursor le prouve : `SessionOnDemandTest` (39),
`SessionOnDemandQualificationTest` (3), `SessionOnDemandVolumeTest` (4 — les deux
rouges doivent passer), `SessionOnDemandBridgeTest`, `EngineTest`, `CoachCycle029Test`.

## Dépendances et risques

- Aucune dépendance nouvelle ; aucune extension de catalogue requise pour ce lot.
- Risque résiduel : écart simulation/Kotlin (arrondis, ordre de réduction) — le rejeu
  tranche. Arbitrage signalé : à très longue durée sans expositions sur tous les
  exercices, la séance reste volontairement courte avec écart DIT — c'est la décision
  métier demandée (« une séance plus courte dite honnêtement vaut mieux »).
- Décision UX pour Claude : l'affichage de l'écart durée demandée/estimée et de la
  mention « couverture incomplète » reste à arbitrer.

## Instructions de reprise

1. Cursor : remplacer les deux fichiers, rejouer les 6 suites ci-dessus.
2. Work : bouton « Changer ma séance » inchangé.
3. Direction : les doses du relevé `SessionOnDemandVolumeTest` doivent montrer dose
   catalogue sans historique et plafonds démontrés avec.
